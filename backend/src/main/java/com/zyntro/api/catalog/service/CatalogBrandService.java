package com.zyntro.api.catalog.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.dto.AdminBrandDto;
import com.zyntro.api.catalog.dto.BrandDto;
import com.zyntro.api.catalog.dto.BrandRequest;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.search.sync.SearchSyncEvents.BrandSearchSyncEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class CatalogBrandService {

    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;
    private final CatalogCacheService cacheService;
    private final CatalogProductUsageChecker productUsageChecker;
    private final ApplicationEventPublisher eventPublisher;

    public CatalogBrandService(
            BrandRepository brandRepository,
            CategoryRepository categoryRepository,
            CatalogCacheService cacheService,
            CatalogProductUsageChecker productUsageChecker
    ) {
        this(brandRepository, categoryRepository, cacheService, productUsageChecker, null);
    }

    @Autowired
    public CatalogBrandService(
            BrandRepository brandRepository,
            CategoryRepository categoryRepository,
            CatalogCacheService cacheService,
            CatalogProductUsageChecker productUsageChecker,
            @Autowired(required = false) ApplicationEventPublisher eventPublisher
    ) {
        this.brandRepository = brandRepository;
        this.categoryRepository = categoryRepository;
        this.cacheService = cacheService;
        this.productUsageChecker = productUsageChecker;
        this.eventPublisher = eventPublisher;
    }

    public List<BrandDto> getActiveBrands(String rawCategorySlug, String rawLocale) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        String cleanSlug = CatalogValidationSupport.cleanOptionalText(rawCategorySlug);
        String targetCategory = (cleanSlug == null || "all".equalsIgnoreCase(cleanSlug))
                ? "all"
                : CatalogValidationSupport.normalizeSlug(cleanSlug);

        if ("all".equals(targetCategory)) {
            return getAllActiveBrands(locale);
        }

        Set<String> targetSlugs = resolveCategoryAndAncestorSlugs(targetCategory);
        return getActiveBrandsForLineageSlugs(targetSlugs, locale);
    }

    public List<BrandDto> getActiveBrandsForLineageSlugs(Set<String> lineageSlugs, String rawLocale) {
        if (lineageSlugs == null || lineageSlugs.isEmpty()) {
            return List.of();
        }
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        return getAllActiveBrands(locale).stream()
                .filter(brand -> brand.categorySlugs() != null
                        && brand.categorySlugs().stream().anyMatch(lineageSlugs::contains))
                .toList();
    }

    private List<BrandDto> getAllActiveBrands(String locale) {
        boolean arabic = "ar".equals(locale);
        return cacheService.getOrLoad(
                "brands:" + locale + ":all",
                new TypeReference<List<BrandDto>>() {},
                () -> brandRepository.findAllByActiveTrueOrderByFeaturedDescSortOrderAscNameEnAsc().stream()
                        .map(b -> BrandDto.from(b, arabic))
                        .toList()
        );
    }

    public List<AdminBrandDto> listAllAdmin() {
        return brandRepository.findAllByOrderBySortOrderAscNameEnAsc().stream()
                .map(AdminBrandDto::from)
                .toList();
    }

    public AdminBrandDto createBrand(BrandRequest request) {
        String slug = CatalogValidationSupport.normalizeSlug(request.slug());
        if (brandRepository.existsBySlug(slug)) {
            throw new AppException("SLUG_IN_USE", "Brand slug '" + slug + "' already exists.", HttpStatus.CONFLICT);
        }

        List<String> categorySlugs = normalizeCategorySlugs(request.categorySlugs());
        Instant now = Instant.now();

        BrandDocument doc = BrandDocument.builder()
                .id(UUID.randomUUID().toString())
                .slug(slug)
                .nameEn(request.nameEn().trim())
                .nameAr(request.nameAr().trim())
                .logoUrl(CatalogValidationSupport.cleanOptionalText(request.logoUrl()))
                .countryOfOrigin(CatalogValidationSupport.cleanOptionalText(request.countryOfOrigin()))
                .officialWarrantyEn(CatalogValidationSupport.cleanOptionalText(request.officialWarrantyEn()))
                .officialWarrantyAr(CatalogValidationSupport.cleanOptionalText(request.officialWarrantyAr()))
                .categorySlugs(categorySlugs)
                .productCount(0)
                .featured(request.featured())
                .sortOrder(request.sortOrder())
                .active(request.active())
                .createdAt(now)
                .updatedAt(now)
                .build();

        BrandDocument saved = brandRepository.save(doc);
        cacheService.evictAll();
        return AdminBrandDto.from(saved);
    }

    public AdminBrandDto updateBrand(String id, BrandRequest request) {
        BrandDocument existing = brandRepository.findById(id)
                .orElseThrow(() -> new AppException("BRAND_NOT_FOUND", "Brand not found.", HttpStatus.NOT_FOUND));

        CatalogValidationSupport.verifyOptimisticVersion(request.version(), existing.getVersion());

        String slug = CatalogValidationSupport.normalizeSlug(request.slug());
        if (!slug.equals(existing.getSlug()) && brandRepository.existsBySlug(slug)) {
            throw new AppException("SLUG_IN_USE", "Brand slug '" + slug + "' already exists.", HttpStatus.CONFLICT);
        }

        existing.setSlug(slug);
        existing.setNameEn(request.nameEn().trim());
        existing.setNameAr(request.nameAr().trim());
        existing.setLogoUrl(CatalogValidationSupport.cleanOptionalText(request.logoUrl()));
        existing.setCountryOfOrigin(CatalogValidationSupport.cleanOptionalText(request.countryOfOrigin()));
        existing.setOfficialWarrantyEn(CatalogValidationSupport.cleanOptionalText(request.officialWarrantyEn()));
        existing.setOfficialWarrantyAr(CatalogValidationSupport.cleanOptionalText(request.officialWarrantyAr()));
        existing.setCategorySlugs(normalizeCategorySlugs(request.categorySlugs()));
        existing.setFeatured(request.featured());
        existing.setSortOrder(request.sortOrder());
        existing.setActive(request.active());
        existing.setUpdatedAt(Instant.now());

        BrandDocument saved = brandRepository.save(existing);
        cacheService.evictAll();
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new BrandSearchSyncEvent(saved.getId()));
        }
        return AdminBrandDto.from(saved);
    }

    public void deleteBrand(String id) {
        BrandDocument existing = brandRepository.findById(id)
                .orElseThrow(() -> new AppException("BRAND_NOT_FOUND", "Brand not found.", HttpStatus.NOT_FOUND));

        if (existing.getProductCount() > 0
                || productUsageChecker.hasProductsForBrand(id)
                || (existing.getCategorySlugs() != null && !existing.getCategorySlugs().isEmpty())) {
            throw new AppException(
                    "BRAND_IN_USE",
                    "Cannot delete brand while products or categories are linked to it. Clear linked categories or deactivate instead.",
                    HttpStatus.CONFLICT
            );
        }

        brandRepository.delete(existing);
        cacheService.evictAll();
    }

    private Set<String> resolveCategoryAndAncestorSlugs(String categorySlug) {
        CategoryDocument cat = categoryRepository.findBySlug(categorySlug)
                .or(() -> categoryRepository.findByPreviousSlugsContaining(categorySlug))
                .orElse(null);
        if (cat == null || !cat.isActive()) {
            return Set.of();
        }

        Set<String> slugs = new LinkedHashSet<>();
        slugs.add(cat.getSlug());
        if (cat.getAncestors() != null && !cat.getAncestors().isEmpty()) {
            Map<String, CategoryDocument> ancestorsById = new HashMap<>();
            for (CategoryDocument anc : categoryRepository.findAllByIdIn(cat.getAncestors())) {
                ancestorsById.put(anc.getId(), anc);
            }
            for (String ancId : cat.getAncestors()) {
                CategoryDocument anc = ancestorsById.get(ancId);
                if (anc == null || !anc.isActive()) {
                    return Set.of();
                }
                slugs.add(anc.getSlug());
            }
        }
        return slugs;
    }

    private List<String> normalizeCategorySlugs(List<String> rawSlugs) {
        if (rawSlugs == null || rawSlugs.isEmpty()) {
            return List.of();
        }
        Set<String> deduped = new LinkedHashSet<>();
        for (String raw : rawSlugs) {
            deduped.add(CatalogValidationSupport.normalizeSlug(raw));
        }
        return List.copyOf(deduped);
    }
}
