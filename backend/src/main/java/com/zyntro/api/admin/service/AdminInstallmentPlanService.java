package com.zyntro.api.admin.service;

import com.zyntro.api.admin.dto.AdminDtos.AdminInstallmentPlanDto;
import com.zyntro.api.admin.dto.AdminDtos.AdminInstallmentPlanRequest;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.payment.domain.InstallmentPlan;
import com.zyntro.api.payment.repository.InstallmentPlanRepository;
import com.zyntro.api.payment.service.InstallmentCalculatorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminInstallmentPlanService {

    private static final BigDecimal DEFAULT_MAX_AMOUNT = new BigDecimal("500000.00");
    private static final Set<String> ALLOWED_PROVIDER_TYPES = Set.of("BANK", "BNPL");

    private final InstallmentPlanRepository planRepository;
    private final InstallmentCalculatorService calculatorService;
    private final AdminAuditService adminAuditService;

    @Transactional(readOnly = true)
    public List<AdminInstallmentPlanDto> listAll() {
        return planRepository.findAllByOrderBySortOrderAscTenureMonthsAsc().stream()
                .map(AdminInstallmentPlanDto::from)
                .toList();
    }

    @Transactional
    public AdminInstallmentPlanDto create(AdminInstallmentPlanRequest request, ZyntroPrincipal principal) {
        String providerCode = request.providerCode().trim().toUpperCase(Locale.ROOT);
        String planCode = resolvePlanCode(request.planCode(), providerCode, request.months());
        if (planRepository.existsByPlanCodeIgnoreCase(planCode)) {
            throw new AppException("DUPLICATE_PLAN_CODE", "An installment plan with this code already exists.", HttpStatus.CONFLICT);
        }

        InstallmentPlan plan = new InstallmentPlan();
        plan.setPlanCode(planCode);
        applyRequest(plan, request, providerCode);
        InstallmentPlan saved = planRepository.save(plan);
        evictPlansCacheAfterCommit();

        AdminInstallmentPlanDto afterDto = AdminInstallmentPlanDto.from(saved);
        adminAuditService.record(principal, "INSTALLMENT_PLAN_CREATE", "INSTALLMENT_PLAN", saved.getId().toString(), null, afterDto);
        return afterDto;
    }

    @Transactional
    public AdminInstallmentPlanDto update(UUID id, AdminInstallmentPlanRequest request, ZyntroPrincipal principal) {
        InstallmentPlan plan = planRepository.findById(id)
                .orElseThrow(() -> new AppException("INSTALLMENT_PLAN_NOT_FOUND", "Installment plan not found.", HttpStatus.NOT_FOUND));

        AdminInstallmentPlanDto beforeDto = AdminInstallmentPlanDto.from(plan);
        String providerCode = request.providerCode().trim().toUpperCase(Locale.ROOT);
        if (request.planCode() != null && !request.planCode().isBlank()) {
            String nextCode = request.planCode().trim().toUpperCase(Locale.ROOT);
            if (!nextCode.equalsIgnoreCase(plan.getPlanCode()) && planRepository.existsByPlanCodeIgnoreCase(nextCode)) {
                throw new AppException("DUPLICATE_PLAN_CODE", "An installment plan with this code already exists.", HttpStatus.CONFLICT);
            }
            plan.setPlanCode(nextCode);
        }
        applyRequest(plan, request, providerCode);
        InstallmentPlan saved = planRepository.save(plan);
        evictPlansCacheAfterCommit();

        AdminInstallmentPlanDto afterDto = AdminInstallmentPlanDto.from(saved);
        adminAuditService.record(principal, "INSTALLMENT_PLAN_UPDATE", "INSTALLMENT_PLAN", saved.getId().toString(), beforeDto, afterDto);
        return afterDto;
    }

    @Transactional
    public AdminInstallmentPlanDto setActive(UUID id, boolean active, ZyntroPrincipal principal) {
        InstallmentPlan plan = planRepository.findById(id)
                .orElseThrow(() -> new AppException("INSTALLMENT_PLAN_NOT_FOUND", "Installment plan not found.", HttpStatus.NOT_FOUND));

        AdminInstallmentPlanDto beforeDto = AdminInstallmentPlanDto.from(plan);
        plan.setActive(active);
        InstallmentPlan saved = planRepository.save(plan);
        evictPlansCacheAfterCommit();

        AdminInstallmentPlanDto afterDto = AdminInstallmentPlanDto.from(saved);
        adminAuditService.record(principal, "INSTALLMENT_PLAN_UPDATE", "INSTALLMENT_PLAN", saved.getId().toString(), beforeDto, afterDto);
        return afterDto;
    }

    private void evictPlansCacheAfterCommit() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    calculatorService.evictPlansCache();
                }
            });
        } else {
            calculatorService.evictPlansCache();
        }
    }

    private static void applyRequest(InstallmentPlan plan, AdminInstallmentPlanRequest req, String providerCode) {
        String providerType = req.providerType() == null || req.providerType().isBlank()
                ? (plan.getProviderType() != null ? plan.getProviderType() : "BANK")
                : req.providerType().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_PROVIDER_TYPES.contains(providerType)) {
            throw new AppException("INVALID_PROVIDER_TYPE", "providerType must be BANK or BNPL.", HttpStatus.BAD_REQUEST);
        }

        BigDecimal minAmount = req.minOrderAmountEgp().setScale(2, RoundingMode.HALF_UP);
        BigDecimal maxAmount = req.maxOrderAmountEgp() != null
                ? req.maxOrderAmountEgp().setScale(2, RoundingMode.HALF_UP)
                : (plan.getMaxAmount() != null ? plan.getMaxAmount() : DEFAULT_MAX_AMOUNT);
        if (maxAmount.compareTo(minAmount) < 0) {
            throw new AppException("INVALID_AMOUNT_RANGE", "maxOrderAmountEgp must be >= minOrderAmountEgp.", HttpStatus.BAD_REQUEST);
        }

        plan.setProviderCode(providerCode);
        plan.setProviderNameEn(req.providerNameEn().trim());
        plan.setProviderNameAr(req.providerNameAr().trim());
        plan.setProviderType(providerType);
        plan.setTenureMonths(req.months());
        plan.setAnnualInterestRate(req.interestRatePercent().setScale(3, RoundingMode.HALF_UP));
        plan.setAdminFeePct(req.adminFeePercent().setScale(2, RoundingMode.HALF_UP));
        plan.setDownPaymentPct(req.downPaymentPercent() != null
                ? req.downPaymentPercent().setScale(2, RoundingMode.HALF_UP)
                : (plan.getDownPaymentPct() != null ? plan.getDownPaymentPct() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)));
        plan.setMinAmount(minAmount);
        plan.setMaxAmount(maxAmount);
        if (req.featured() != null) {
            plan.setFeatured(req.featured());
        }
        plan.setActive(req.active());
        plan.setSortOrder(req.sortOrder());
    }

    private static String resolvePlanCode(String rawCode, String providerCode, int months) {
        if (rawCode != null && !rawCode.isBlank()) {
            return rawCode.trim().toUpperCase(Locale.ROOT);
        }
        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
        String candidate = providerCode + "_" + months + "M_" + suffix;
        return candidate.length() > 64 ? candidate.substring(0, 64) : candidate;
    }
}
