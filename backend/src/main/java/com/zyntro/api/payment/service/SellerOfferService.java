package com.zyntro.api.payment.service;

import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.inventory.domain.SkuInventory;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.inventory.sync.InventorySyncService;
import com.zyntro.api.payment.domain.ProductSellerOffer;
import com.zyntro.api.payment.dto.PaymentDtos.ProductSellerOfferDto;
import com.zyntro.api.payment.dto.PaymentDtos.ProductSellerOffersResponseDto;
import com.zyntro.api.payment.repository.ProductSellerOfferRepository;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.repository.ProductRepository;
import com.zyntro.api.product.service.ProductProjectionSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SellerOfferService {

    private final ProductSellerOfferRepository sellerOfferRepository;
    private final SkuInventoryRepository skuInventoryRepository;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;

    @Transactional(readOnly = true)
    public ProductSellerOffersResponseDto getOffersForProduct(String slug, String rawBaseSku, String rawLocale) {
        InstallmentCalculatorService.validateProductSlug(slug);
        boolean arabic = "ar".equals(CatalogValidationSupport.normalizeLocale(rawLocale));

        ProductDocument product = productRepository.findBySlug(slug)
                .orElseThrow(() -> new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND));
        if (product.getStatus() != ProductStatus.PUBLISHED
                || product.getBrandId() == null || product.getCategoryId() == null) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }
        BrandDocument brand = brandRepository.findById(product.getBrandId()).orElse(null);
        if (brand == null || !brand.isActive()) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }
        Map<String, CategoryDocument> categoryMap = ProductProjectionSupport.loadCategoryMapWithAncestors(
                categoryRepository, Set.of(product.getCategoryId())
        );
        if (!ProductProjectionSupport.isCategoryHierarchyActive(categoryMap.get(product.getCategoryId()), categoryMap)) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }

        List<ProductVariant> activeVariants = ProductProjectionSupport.activeVariantsOf(product);
        if (activeVariants.isEmpty()) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }

        String resolvedBaseSku;
        if (rawBaseSku != null && !rawBaseSku.isBlank()) {
            String normalized = InventorySyncService.normalizeSku(rawBaseSku);
            resolvedBaseSku = activeVariants.stream()
                    .map(v -> InventorySyncService.normalizeSku(v.getSku()))
                    .filter(normalized::equals)
                    .findFirst()
                    .orElseThrow(() -> new AppException("SKU_NOT_FOUND", "Variant SKU not found.", HttpStatus.NOT_FOUND));
        } else {
            resolvedBaseSku = activeVariants.stream()
                    .filter(ProductVariant::isDefaultVariant)
                    .map(v -> InventorySyncService.normalizeSku(v.getSku()))
                    .findFirst()
                    .orElse(InventorySyncService.normalizeSku(activeVariants.get(0).getSku()));
        }

        UUID productId = UUID.fromString(product.getId());
        List<ProductSellerOffer> offers = sellerOfferRepository
                .findByProductIdAndBaseSkuAndActiveTrue(productId, resolvedBaseSku);
        if (offers.isEmpty()) {
            return new ProductSellerOffersResponseDto(
                    productId, product.getSlug(), resolvedBaseSku, "EGP", 0, null, List.of()
            );
        }

        List<String> offerSkus = offers.stream().map(ProductSellerOffer::getOfferSku).toList();
        Map<String, SkuInventory> invBySku = new HashMap<>();
        skuInventoryRepository.findBySkuIn(offerSkus)
                .forEach(r -> invBySku.put(InventorySyncService.normalizeSku(r.getSku()), r));

        List<ProductSellerOfferDto> dtos = new ArrayList<>();
        BigDecimal lowestPrice = null;
        for (ProductSellerOffer offer : offers) {
            SkuInventory inv = invBySku.get(InventorySyncService.normalizeSku(offer.getOfferSku()));
            if (inv == null || !inv.isActive()) {
                continue;
            }
            BigDecimal price = inv.getPrice().setScale(2, RoundingMode.HALF_UP);
            int qty = Math.max(0, inv.getAvailableQty());
            boolean inStock = qty > 0;
            String sellerName = arabic
                    ? CatalogValidationSupport.fallbackText(offer.getSellerNameAr(), offer.getSellerNameEn())
                    : offer.getSellerNameEn();

            dtos.add(new ProductSellerOfferDto(
                    offer.getId(),
                    offer.getOfferSku(),
                    offer.getBaseSku(),
                    offer.getSellerCode(),
                    sellerName,
                    offer.getSellerRating(),
                    offer.getSellerReviewCount(),
                    price,
                    qty,
                    inStock,
                    offer.getWarrantyMonths(),
                    offer.isFulfilledByZyntro()
            ));
            if (inStock && (lowestPrice == null || price.compareTo(lowestPrice) < 0)) {
                lowestPrice = price;
            }
        }
        dtos.sort(Comparator.comparing(ProductSellerOfferDto::inStock).reversed()
                .thenComparing(ProductSellerOfferDto::price));

        return new ProductSellerOffersResponseDto(
                productId,
                product.getSlug(),
                resolvedBaseSku,
                "EGP",
                dtos.size(),
                lowestPrice,
                dtos
        );
    }
}
