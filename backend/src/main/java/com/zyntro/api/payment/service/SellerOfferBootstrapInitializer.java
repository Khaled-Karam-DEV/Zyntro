package com.zyntro.api.payment.service;

import com.zyntro.api.inventory.domain.SkuInventory;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.inventory.sync.InventorySyncService;
import com.zyntro.api.payment.domain.ProductSellerOffer;
import com.zyntro.api.payment.repository.ProductSellerOfferRepository;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Seeds curated partner seller offers (Cairo Digital, TechMart Egypt, SmartHome Hub) on top
 * flagship products idempotently after InventoryBootstrapInitializer (@Order(25)).
 */
@Slf4j
@Component
@Order(28)
@RequiredArgsConstructor
@ConditionalOnProperty(name = "zyntro.payment.offers-bootstrap-enabled", havingValue = "true", matchIfMissing = true)
public class SellerOfferBootstrapInitializer implements ApplicationRunner {

    private record SellerTemplate(
            String code,
            String nameEn,
            String nameAr,
            BigDecimal rating,
            int reviewCount,
            int warrantyMonths,
            boolean fulfilledByZyntro,
            BigDecimal priceMultiplier,
            int stockQty
    ) {
    }

    private static final List<SellerTemplate> PARTNERS = List.of(
            new SellerTemplate("TECHMART", "TechMart Egypt", "تك مارت مصر", new BigDecimal("4.80"), 342, 12, true, new BigDecimal("1.015"), 6),
            new SellerTemplate("CAIRO_DIGITAL", "Cairo Digital", "كايرو ديجيتال", new BigDecimal("4.65"), 189, 24, true, new BigDecimal("0.985"), 4),
            new SellerTemplate("SMARTHOME", "SmartHome Hub", "سمارت هوم هب", new BigDecimal("4.50"), 124, 12, false, new BigDecimal("1.030"), 8)
    );

    private static final int MAX_FLAGSHIP_PRODUCTS = 16;

    private final ProductRepository productRepository;
    private final SkuInventoryRepository skuInventoryRepository;
    private final ProductSellerOfferRepository sellerOfferRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        try {
            int seeded = seedOffers();
            if (seeded > 0) {
                log.info("Bootstrapped {} partner seller offers into product_seller_offers & sku_inventory.", seeded);
            }
        } catch (RuntimeException ex) {
            log.warn("Seller offers bootstrap skipped or failed: {}", ex.getMessage());
        }
    }

    int seedOffers() {
        List<ProductDocument> flagships = productRepository.findAll().stream()
                .filter(p -> p.getStatus() == ProductStatus.PUBLISHED)
                .filter(p -> p.getSlug() != null && p.getVariants() != null && !p.getVariants().isEmpty())
                .sorted(Comparator.comparing(ProductDocument::isFeatured).reversed()
                        .thenComparing(ProductDocument::getSlug))
                .limit(MAX_FLAGSHIP_PRODUCTS)
                .toList();

        int inserted = 0;
        int prodIdx = 0;
        for (ProductDocument product : flagships) {
            UUID productId;
            try {
                productId = UUID.fromString(product.getId());
            } catch (IllegalArgumentException | NullPointerException ex) {
                continue;
            }
            ProductVariant targetVariant = product.getVariants().stream()
                    .filter(ProductVariant::isActive)
                    .filter(ProductVariant::isDefaultVariant)
                    .findFirst()
                    .orElse(product.getVariants().stream().filter(ProductVariant::isActive).findFirst().orElse(null));
            if (targetVariant == null || targetVariant.getSku() == null || targetVariant.getSku().isBlank()) {
                continue;
            }

            String baseSku = InventorySyncService.normalizeSku(targetVariant.getSku());
            if (sellerOfferRepository.countByProductIdAndBaseSku(productId, baseSku) > 0) {
                prodIdx++;
                continue;
            }
            BigDecimal basePrice = skuInventoryRepository.findById(baseSku)
                    .map(SkuInventory::getPrice)
                    .orElse(targetVariant.getPrice());
            if (basePrice == null || basePrice.compareTo(BigDecimal.ZERO) <= 0) {
                prodIdx++;
                continue;
            }

            int offerLimit = (prodIdx % 2 == 0) ? 3 : 2;
            for (int i = 0; i < offerLimit; i++) {
                SellerTemplate tpl = PARTNERS.get(i);
                String offerSku = baseSku + ProductSellerOffer.OFFER_SKU_MARKER + tpl.code();
                if (offerSku.length() > 100 || sellerOfferRepository.existsByOfferSku(offerSku)) {
                    continue;
                }
                BigDecimal offerPrice = basePrice.multiply(tpl.priceMultiplier())
                        .setScale(0, RoundingMode.HALF_UP)
                        .setScale(2, RoundingMode.HALF_UP);

                if (!skuInventoryRepository.existsById(offerSku)) {
                    SkuInventory inv = new SkuInventory();
                    inv.setSku(offerSku);
                    inv.setProductId(productId);
                    inv.setPrice(offerPrice);
                    inv.setCompareAtPrice(targetVariant.getCompareAtPrice());
                    inv.setAvailableQty(tpl.stockQty());
                    inv.setReservedQty(0);
                    inv.setActive(true);
                    skuInventoryRepository.save(inv);
                }

                ProductSellerOffer offer = new ProductSellerOffer();
                offer.setOfferSku(offerSku);
                offer.setProductId(productId);
                offer.setBaseSku(baseSku);
                offer.setSellerCode(tpl.code());
                offer.setSellerNameEn(tpl.nameEn());
                offer.setSellerNameAr(tpl.nameAr());
                offer.setSellerRating(tpl.rating());
                offer.setSellerReviewCount(tpl.reviewCount());
                offer.setWarrantyMonths(tpl.warrantyMonths());
                offer.setFulfilledByZyntro(tpl.fulfilledByZyntro());
                offer.setActive(true);
                sellerOfferRepository.save(offer);
                inserted++;
            }
            prodIdx++;
        }
        return inserted;
    }
}
