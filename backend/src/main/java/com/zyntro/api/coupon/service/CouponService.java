package com.zyntro.api.coupon.service;

import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.coupon.domain.Coupon;
import com.zyntro.api.coupon.domain.CouponRedemption;
import com.zyntro.api.coupon.domain.DiscountType;
import com.zyntro.api.coupon.dto.CouponDtos.AdminCouponDto;
import com.zyntro.api.coupon.dto.CouponDtos.CouponEvaluation;
import com.zyntro.api.coupon.dto.CouponDtos.CouponItemInput;
import com.zyntro.api.coupon.dto.CouponDtos.CouponRequest;
import com.zyntro.api.coupon.repository.CouponRedemptionRepository;
import com.zyntro.api.coupon.repository.CouponRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class CouponService {

    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Z0-9_-]{3,50}$");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final CouponRepository couponRepository;
    private final CouponRedemptionRepository redemptionRepository;

    @Transactional(readOnly = true)
    public CouponEvaluation evaluate(
            String rawCode,
            UUID userId,
            List<CouponItemInput> items,
            BigDecimal cartSubtotal,
            boolean arabic
    ) {
        String code = normalizeCode(rawCode);
        if (code == null) {
            return CouponEvaluation.invalid(null, "INVALID_COUPON", arabic ? "كود الخصم غير صالح." : "Invalid promo code.");
        }
        Coupon coupon = couponRepository.findByCodeIgnoreCase(code).orElse(null);
        if (coupon == null || !coupon.isActive()) {
            return CouponEvaluation.invalid(
                    code,
                    "COUPON_NOT_FOUND",
                    arabic ? "كود الخصم غير موجود أو غير مفعل." : "Promo code not found or inactive."
            );
        }

        Instant now = Instant.now();
        if (coupon.getStartsAt() != null && now.isBefore(coupon.getStartsAt())) {
            return CouponEvaluation.invalid(
                    code,
                    "COUPON_NOT_STARTED",
                    arabic ? "لم يبدأ صلاحية كود الخصم بعد." : "This promo code is not active yet."
            );
        }
        if (coupon.getExpiresAt() != null && now.isAfter(coupon.getExpiresAt())) {
            return CouponEvaluation.invalid(
                    code,
                    "COUPON_EXPIRED",
                    arabic ? "انتهت صلاحية كود الخصم." : "This promo code has expired."
            );
        }
        if (coupon.getUsageLimit() != null && coupon.getUsedCount() >= coupon.getUsageLimit()) {
            return CouponEvaluation.invalid(
                    code,
                    "COUPON_LIMIT_REACHED",
                    arabic ? "تم استنفاد عدد مرات استخدام هذا الكود." : "This promo code has reached its usage limit."
            );
        }
        if (userId != null) {
            long userUses = redemptionRepository.countByCouponIdAndUserIdAndReleasedFalse(coupon.getId(), userId);
            if (userUses >= coupon.getPerUserLimit()) {
                return CouponEvaluation.invalid(
                        code,
                        "COUPON_USER_LIMIT_REACHED",
                        arabic ? "لقد استخدمت هذا الكود بالحد الأقصى المسموح به." : "You have already reached the usage limit for this promo code."
                );
            }
        }

        BigDecimal eligibleSubtotal = computeEligibleSubtotal(coupon, items, cartSubtotal);
        if (eligibleSubtotal.compareTo(ZERO_MONEY) <= 0) {
            return CouponEvaluation.invalid(
                    code,
                    "COUPON_NOT_APPLICABLE",
                    arabic ? "هذا الكود لا ينطبق على المنتجات الموجودة في السلة." : "This promo code does not apply to items in your cart."
            );
        }

        BigDecimal minOrder = scaleMoney(coupon.getMinOrderSubtotal());
        if (eligibleSubtotal.compareTo(minOrder) < 0) {
            return CouponEvaluation.invalid(
                    code,
                    "COUPON_MIN_SUBTOTAL",
                    arabic
                            ? "الحد الأدنى للطلب المؤهل لهذا الكود هو " + minOrder.toPlainString() + " ج.م."
                            : "Minimum eligible subtotal for this promo code is " + minOrder.toPlainString() + " EGP."
            );
        }

        BigDecimal discount;
        if (coupon.getDiscountType() == DiscountType.PERCENTAGE) {
            discount = eligibleSubtotal.multiply(coupon.getDiscountValue())
                    .divide(HUNDRED, 2, RoundingMode.HALF_UP);
            if (coupon.getMaxDiscountAmount() != null) {
                discount = discount.min(scaleMoney(coupon.getMaxDiscountAmount()));
            }
        } else {
            discount = scaleMoney(coupon.getDiscountValue());
        }
        discount = discount.min(eligibleSubtotal).max(ZERO_MONEY);

        return new CouponEvaluation(
                true,
                coupon.getId(),
                coupon.getCode(),
                arabic ? coupon.getDescriptionAr() : coupon.getDescriptionEn(),
                discount,
                null,
                null
        );
    }

    @Transactional
    public void redeemAtomically(UUID couponId, UUID orderId, UUID userId, BigDecimal discountAmount) {
        // S1: Acquire exclusive row lock on coupons FIRST so concurrent checkouts serialize before counting per-user uses.
        int updated = couponRepository.incrementUsedCount(couponId);
        if (updated == 0) {
            throw new AppException("COUPON_LIMIT_REACHED", "Promo code is no longer available.", HttpStatus.CONFLICT);
        }
        Coupon coupon = couponRepository.findById(couponId)
                .orElseThrow(() -> new AppException("COUPON_NOT_FOUND", "Promo code not found.", HttpStatus.BAD_REQUEST));
        long userUses = redemptionRepository.countByCouponIdAndUserIdAndReleasedFalse(couponId, userId);
        if (userUses >= coupon.getPerUserLimit()) {
            throw new AppException("COUPON_USER_LIMIT_REACHED", "You have already used this promo code.", HttpStatus.CONFLICT);
        }
        CouponRedemption redemption = new CouponRedemption();
        redemption.setCouponId(couponId);
        redemption.setOrderId(orderId);
        redemption.setUserId(userId);
        redemption.setDiscountAmount(scaleMoney(discountAmount));
        redemption.setReleased(false);
        redemptionRepository.save(redemption);
    }

    @Transactional
    public void releaseRedemptionsForOrder(UUID orderId) {
        List<CouponRedemption> activeRedemptions = redemptionRepository.findByOrderIdAndReleasedFalse(orderId);
        for (CouponRedemption redemption : activeRedemptions) {
            redemption.setReleased(true);
            redemptionRepository.save(redemption);
            couponRepository.decrementUsedCount(redemption.getCouponId());
        }
    }

    @Transactional(readOnly = true)
    public List<AdminCouponDto> listAllAdmin() {
        return couponRepository.findAllByOrderByCreatedAtDesc().stream().map(AdminCouponDto::from).toList();
    }

    @Transactional
    public AdminCouponDto createAdmin(CouponRequest request) {
        String code = requireValidCode(request.code());
        if (couponRepository.existsByCodeIgnoreCase(code)) {
            throw new AppException("COUPON_EXISTS", "A promo code with this name already exists.", HttpStatus.CONFLICT);
        }
        validateCouponRequest(request);
        Coupon coupon = new Coupon();
        applyRequest(coupon, code, request);
        return AdminCouponDto.from(couponRepository.save(coupon));
    }

    @Transactional
    public AdminCouponDto updateAdmin(UUID id, CouponRequest request) {
        Coupon coupon = couponRepository.findById(id)
                .orElseThrow(() -> new AppException("COUPON_NOT_FOUND", "Promo code not found.", HttpStatus.NOT_FOUND));
        if (request.version() != null) {
            CatalogValidationSupport.verifyOptimisticVersion(request.version(), coupon.getVersion());
        }
        String code = requireValidCode(request.code());
        if (!code.equalsIgnoreCase(coupon.getCode()) && couponRepository.existsByCodeIgnoreCase(code)) {
            throw new AppException("COUPON_EXISTS", "A promo code with this name already exists.", HttpStatus.CONFLICT);
        }
        validateCouponRequest(request);
        applyRequest(coupon, code, request);
        return AdminCouponDto.from(couponRepository.save(coupon));
    }

    @Transactional
    public AdminCouponDto setActiveAdmin(UUID id, boolean active) {
        Coupon coupon = couponRepository.findById(id)
                .orElseThrow(() -> new AppException("COUPON_NOT_FOUND", "Promo code not found.", HttpStatus.NOT_FOUND));
        coupon.setActive(active);
        return AdminCouponDto.from(couponRepository.save(coupon));
    }

    private BigDecimal computeEligibleSubtotal(Coupon coupon, List<CouponItemInput> items, BigDecimal cartSubtotal) {
        String targetCat = normalizeSlug(coupon.getCategorySlug());
        String targetBrand = normalizeSlug(coupon.getBrandSlug());
        if (targetCat == null && targetBrand == null) {
            return scaleMoney(cartSubtotal);
        }
        BigDecimal total = ZERO_MONEY;
        for (CouponItemInput item : items) {
            boolean catMatch = targetCat == null
                    || targetCat.equals(normalizeSlug(item.categorySlug()))
                    || (item.categoryAncestors() != null && item.categoryAncestors().contains(targetCat));
            boolean brandMatch = targetBrand == null || targetBrand.equals(normalizeSlug(item.brandSlug()));
            if (catMatch && brandMatch) {
                total = total.add(scaleMoney(item.lineTotal()));
            }
        }
        return total;
    }

    private static void validateCouponRequest(CouponRequest req) {
        if (req.discountType() == DiscountType.PERCENTAGE && req.discountValue().compareTo(HUNDRED) > 0) {
            throw new AppException("INVALID_DISCOUNT", "Percentage discount cannot exceed 100%.", HttpStatus.BAD_REQUEST);
        }
        if (req.startsAt() != null && req.expiresAt() != null && req.expiresAt().isBefore(req.startsAt())) {
            throw new AppException("INVALID_DATE_RANGE", "Coupon expiration must be after start date.", HttpStatus.BAD_REQUEST);
        }
    }

    private static void applyRequest(Coupon coupon, String code, CouponRequest req) {
        coupon.setCode(code);
        coupon.setDescriptionEn(req.descriptionEn().trim());
        coupon.setDescriptionAr(req.descriptionAr().trim());
        coupon.setDiscountType(req.discountType());
        coupon.setDiscountValue(scaleMoney(req.discountValue()));
        coupon.setMinOrderSubtotal(scaleMoney(req.minOrderSubtotal()));
        coupon.setMaxDiscountAmount(req.maxDiscountAmount() != null ? scaleMoney(req.maxDiscountAmount()) : null);
        coupon.setCategorySlug(normalizeSlug(req.categorySlug()));
        coupon.setBrandSlug(normalizeSlug(req.brandSlug()));
        coupon.setStartsAt(req.startsAt());
        coupon.setExpiresAt(req.expiresAt());
        coupon.setUsageLimit(req.usageLimit());
        coupon.setPerUserLimit(req.perUserLimit() == null ? 1 : req.perUserLimit());
        coupon.setActive(req.active());
    }

    public static String normalizeCode(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        return CODE_PATTERN.matcher(normalized).matches() ? normalized : null;
    }

    private static String requireValidCode(String raw) {
        String code = normalizeCode(raw);
        if (code == null) {
            throw new AppException("INVALID_COUPON", "Coupon code must be 3-50 uppercase alphanumeric characters.", HttpStatus.BAD_REQUEST);
        }
        return code;
    }

    private static String normalizeSlug(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    private static BigDecimal scaleMoney(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}
