package com.zyntro.api.product.seed;

import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductKeyFeatureGroup;
import com.zyntro.api.product.domain.ProductMediaItem;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.domain.ProductWarranty;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.domain.VariantOption;
import com.zyntro.api.product.domain.WarrantyType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Builds 160 realistic bilingual (EN/AR) electronics products (20 per each of the 8 spec-template tracks)
 * adhering strictly to Western digits (0-9) and English tech terms inside Arabic copy, with zero hex swatches.
 */
public final class ProductSeedCatalog {

    private ProductSeedCatalog() {
    }

    public record SeedProductEntry(
            String track,
            String brandName,
            String specHighlight,
            ProductDocument product
    ) {
    }

    public static List<SeedProductEntry> buildAll160(
            Map<String, CategoryDocument> categoriesBySlug,
            Map<String, BrandDocument> brandsBySlug,
            Map<String, SpecTemplateDocument> templatesBySlug,
            Function<String, String> urlBuilder,
            Instant now
    ) {
        CatalogCtx ctx = new CatalogCtx(categoriesBySlug, brandsBySlug, templatesBySlug, urlBuilder, now);
        List<SeedProductEntry> all = new ArrayList<>(160);
        SeedProductBlueprintsA.appendTracks1To4(all, ctx);
        SeedProductBlueprintsB.appendTracks5To8(all, ctx);
        return all;
    }

    record CatalogCtx(
            Map<String, CategoryDocument> categoriesBySlug,
            Map<String, BrandDocument> brandsBySlug,
            Map<String, SpecTemplateDocument> templatesBySlug,
            Function<String, String> urlBuilder,
            Instant now
    ) {
    }

    record SpecVar(
            String sku,
            String labelEn,
            String labelAr,
            List<VariantOption> options,
            BigDecimal price,
            BigDecimal compareAtPrice,
            int stockQuantity,
            boolean defaultVariant
    ) {
    }

    static VariantOption opt(String nameEn, String nameAr, String valueEn, String valueAr) {
        return VariantOption.builder()
                .nameEn(nameEn)
                .nameAr(nameAr)
                .valueEn(valueEn)
                .valueAr(valueAr)
                .build();
    }

    static ProductKeyFeatureGroup kf(String titleEn, String titleAr, List<String> bulletsEn, List<String> bulletsAr) {
        return ProductKeyFeatureGroup.builder()
                .titleEn(titleEn)
                .titleAr(titleAr)
                .bulletsEn(bulletsEn)
                .bulletsAr(bulletsAr)
                .build();
    }

    static SpecVar var(
            String sku, String labelEn, String labelAr, List<VariantOption> options,
            int price, Integer compareAt, int stock, boolean isDefault
    ) {
        return new SpecVar(
                sku.toUpperCase(Locale.ROOT),
                labelEn,
                labelAr,
                options,
                BigDecimal.valueOf(price).setScale(2, RoundingMode.HALF_UP),
                compareAt == null ? null : BigDecimal.valueOf(compareAt).setScale(2, RoundingMode.HALF_UP),
                stock,
                isDefault
        );
    }

    static ProductWarranty officialWarranty(int months, String brandEn, String brandAr) {
        return ProductWarranty.builder()
                .durationMonths(months)
                .type(months >= 36 ? WarrantyType.EXTENDED : WarrantyType.MANUFACTURER)
                .providerEn(brandEn + " Egypt Official Authorized Service")
                .providerAr("الوكيل الرسمي المعتمد لـ " + brandEn + " في مصر")
                .notesEn(months + " months official hardware coverage including parts and authorized labor.")
                .notesAr("ضمان رسمي لمدة " + months + " شهرا يشمل قطع الغيار الأصلية والصيانة المعتمدة.")
                .build();
    }

    static ProductWarranty distributorWarranty(int months) {
        return ProductWarranty.builder()
                .durationMonths(months)
                .type(WarrantyType.DISTRIBUTOR)
                .providerEn("Zyntro Certified Warranty Center")
                .providerAr("مركز ضمان Zyntro المعتمد")
                .notesEn(months + " months distributor replacement and repair coverage against manufacturing defects.")
                .notesAr("ضمان الوكيل لمدة " + months + " شهرا ضد عيوب الصناعة مع استبدال أو صيانة سريعة.")
                .build();
    }

    static SeedProductEntry buildProduct(
            CatalogCtx ctx,
            String track,
            String slug,
            String categorySlug,
            String brandSlug,
            String modelNumber,
            String nameEn,
            String nameAr,
            String shortDescEn,
            String shortDescAr,
            String descEn,
            String descAr,
            boolean featured,
            String specHighlight,
            Map<String, Object> specs,
            List<ProductKeyFeatureGroup> keyFeatures,
            ProductWarranty warranty,
            List<SpecVar> variantSpecs
    ) {
        CategoryDocument category = ctx.categoriesBySlug().get(categorySlug);
        BrandDocument brand = ctx.brandsBySlug().get(brandSlug);
        SpecTemplateDocument template = resolveTemplate(ctx, category);

        if (category == null) {
            throw new IllegalStateException("Missing seeded category slug: " + categorySlug);
        }
        if (brand == null) {
            throw new IllegalStateException("Missing seeded brand slug: " + brandSlug);
        }

        List<String> catPath = new ArrayList<>();
        if (category.getAncestors() != null) {
            catPath.addAll(category.getAncestors());
        }
        catPath.add(category.getId());

        String key1 = "products/seed/" + track + "/" + slug + "-1.png";
        String key2 = "products/seed/" + track + "/" + slug + "-2.png";
        List<ProductMediaItem> gallery = List.of(
                ProductMediaItem.builder()
                        .objectKey(key1)
                        .url(ctx.urlBuilder().apply(key1))
                        .altEn(nameEn + " front studio view")
                        .altAr(nameAr + " صورة أمامية")
                        .sortOrder(0)
                        .primary(true)
                        .build(),
                ProductMediaItem.builder()
                        .objectKey(key2)
                        .url(ctx.urlBuilder().apply(key2))
                        .altEn(nameEn + " technical profile view")
                        .altAr(nameAr + " عرض التفاصيل والمواصفات")
                        .sortOrder(1)
                        .primary(false)
                        .build()
        );

        List<ProductVariant> variants = new ArrayList<>(variantSpecs.size());
        for (SpecVar sv : variantSpecs) {
            variants.add(ProductVariant.builder()
                    .id(detUuid("var-" + sv.sku()))
                    .sku(sv.sku())
                    .labelEn(sv.labelEn())
                    .labelAr(sv.labelAr())
                    .options(sv.options())
                    .price(sv.price())
                    .compareAtPrice(sv.compareAtPrice())
                    .stockQuantity(sv.stockQuantity())
                    .active(true)
                    .defaultVariant(sv.defaultVariant())
                    .imageKeys(List.of(key1))
                    .build());
        }

        BigDecimal minPrice = variants.stream().map(ProductVariant::getPrice).min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        BigDecimal maxPrice = variants.stream().map(ProductVariant::getPrice).max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        boolean hasDiscount = variants.stream().anyMatch(v ->
                v.getCompareAtPrice() != null && v.getCompareAtPrice().compareTo(v.getPrice()) > 0
        );
        boolean inStock = variants.stream().anyMatch(v -> v.getStockQuantity() > 0);

        ProductDocument doc = ProductDocument.builder()
                .id(detUuid("prod-" + slug))
                .slug(slug)
                .previousSlugs(List.of())
                .categoryId(category.getId())
                .categoryPathIds(catPath)
                .brandId(brand.getId())
                .modelNumber(modelNumber)
                .nameEn(nameEn)
                .nameAr(nameAr)
                .shortDescriptionEn(shortDescEn)
                .shortDescriptionAr(shortDescAr)
                .descriptionEn(descEn)
                .descriptionAr(descAr)
                .status(ProductStatus.PUBLISHED)
                .featured(featured)
                .gallery(gallery)
                .variants(variants)
                .minPrice(minPrice)
                .maxPrice(maxPrice)
                .hasDiscount(hasDiscount)
                .inStock(inStock)
                .specTemplateId(template == null ? null : template.getId())
                .specTemplateVersion(template == null ? null : template.getSchemaVersion())
                .specs(new LinkedHashMap<>(specs))
                .keyFeatures(keyFeatures == null ? new ArrayList<>() : new ArrayList<>(keyFeatures))
                .warranty(warranty)
                .ratingSummary(RatingSummary.empty())
                .createdAt(ctx.now())
                .updatedAt(ctx.now())
                .build();

        return new SeedProductEntry(track, brand.getNameEn(), specHighlight, doc);
    }

    private static SpecTemplateDocument resolveTemplate(CatalogCtx ctx, CategoryDocument category) {
        if (category == null) {
            return null;
        }
        if (category.getSpecTemplateId() != null) {
            for (SpecTemplateDocument t : ctx.templatesBySlug().values()) {
                if (category.getSpecTemplateId().equals(t.getId())) {
                    return t;
                }
            }
        }
        String parentTemplateSlug = switch (category.getSlug()) {
            case "5g-flagships", "flagship-phones" -> "smartphone-specs";
            case "smartwatches" -> "smartwatch-specs";
            case "apple-silicon", "ultrabooks", "gaming-laptops" -> "laptop-specs";
            case "65-inch-oled", "oled-tvs", "qled-tvs" -> "tv-specs";
            case "inverter-fridges", "refrigerators" -> "refrigerator-specs";
            case "microwaves" -> "microwave-specs";
            case "anc-earbuds", "wireless-earbuds", "smart-speakers" -> "audio-specs";
            case "ps5-bundles", "consoles", "controllers" -> "gaming-specs";
            default -> null;
        };
        return parentTemplateSlug == null ? null : ctx.templatesBySlug().get(parentTemplateSlug);
    }

    static String detUuid(String seedKey) {
        return UUID.nameUUIDFromBytes(seedKey.getBytes(StandardCharsets.UTF_8)).toString();
    }
}
