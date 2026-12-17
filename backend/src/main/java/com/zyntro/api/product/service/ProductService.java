package com.zyntro.api.product.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.domain.SpecOption;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.catalog.dto.SpecValidationResultDto;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.catalog.service.CatalogCategoryService;
import com.zyntro.api.catalog.service.SpecValidationService;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.media.service.ReferencedMediaKeyProvider;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductKeyFeatureGroup;
import com.zyntro.api.product.domain.ProductMediaItem;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.domain.ProductWarranty;
import com.zyntro.api.product.domain.RatingSummary;
import com.zyntro.api.product.domain.VariantOption;
import com.zyntro.api.product.dto.AdminProductDto;
import com.zyntro.api.product.dto.AdminProductSummaryDto;
import com.zyntro.api.product.dto.ProductCardDto;
import com.zyntro.api.product.dto.ProductDetailDto;
import com.zyntro.api.product.dto.ProductDetailDto.BrandSummaryDto;
import com.zyntro.api.product.dto.ProductDetailDto.CategoryBreadcrumbDto;
import com.zyntro.api.product.dto.ProductDetailDto.KeyFeatureGroupDto;
import com.zyntro.api.product.dto.ProductDetailDto.ProductMediaDto;
import com.zyntro.api.product.dto.ProductDetailDto.ProductSpecEntryDto;
import com.zyntro.api.product.dto.ProductDetailDto.ProductSpecGroupDto;
import com.zyntro.api.product.dto.ProductDetailDto.ProductVariantDto;
import com.zyntro.api.product.dto.ProductDetailDto.ProductWarrantyDto;
import com.zyntro.api.product.dto.ProductDetailDto.RatingSummaryDto;
import com.zyntro.api.product.dto.ProductDetailDto.VariantOptionDto;
import com.zyntro.api.product.dto.ProductMediaRequest;
import com.zyntro.api.product.dto.ProductRequest;
import com.zyntro.api.product.dto.ProductStatusRequest;
import com.zyntro.api.product.dto.ProductVariantRequest;
import com.zyntro.api.product.dto.ProductWarrantyRequest;
import com.zyntro.api.product.dto.VariantOptionRequest;
import com.zyntro.api.product.repository.ProductRepository;
import com.zyntro.api.search.sync.SearchSyncEvents.ProductSearchSyncEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class ProductService {

    private static final int MAX_PAGE = 500;
    private static final int DEFAULT_PAGE_SIZE = 12;
    private static final int MAX_PAGE_SIZE = 48;
    private static final int MAX_PREVIOUS_SLUGS = 10;
    private static final Pattern SKU_PATTERN = Pattern.compile("^[A-Z0-9][A-Z0-9._-]{1,63}$");

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final SpecTemplateRepository specTemplateRepository;
    private final CatalogCategoryService categoryService;
    private final SpecValidationService specValidationService;
    private final MediaStorageService mediaStorageService;
    private final CatalogCacheService cacheService;
    private final ReferencedMediaKeyProvider referencedMediaKeyProvider;
    private final MongoTemplate mongoTemplate;
    private final ApplicationEventPublisher eventPublisher;

    public ProductService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            BrandRepository brandRepository,
            SpecTemplateRepository specTemplateRepository,
            CatalogCategoryService categoryService,
            SpecValidationService specValidationService,
            MediaStorageService mediaStorageService,
            CatalogCacheService cacheService,
            ReferencedMediaKeyProvider referencedMediaKeyProvider,
            MongoTemplate mongoTemplate
    ) {
        this(
                productRepository,
                categoryRepository,
                brandRepository,
                specTemplateRepository,
                categoryService,
                specValidationService,
                mediaStorageService,
                cacheService,
                referencedMediaKeyProvider,
                mongoTemplate,
                null
        );
    }

    @Autowired
    public ProductService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            BrandRepository brandRepository,
            SpecTemplateRepository specTemplateRepository,
            CatalogCategoryService categoryService,
            SpecValidationService specValidationService,
            MediaStorageService mediaStorageService,
            CatalogCacheService cacheService,
            ReferencedMediaKeyProvider referencedMediaKeyProvider,
            MongoTemplate mongoTemplate,
            @Autowired(required = false) ApplicationEventPublisher eventPublisher
    ) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.specTemplateRepository = specTemplateRepository;
        this.categoryService = categoryService;
        this.specValidationService = specValidationService;
        this.mediaStorageService = mediaStorageService;
        this.cacheService = cacheService;
        this.referencedMediaKeyProvider = referencedMediaKeyProvider;
        this.mongoTemplate = mongoTemplate;
        this.eventPublisher = eventPublisher;
    }

    public boolean existsById(String id) {
        return id != null && productRepository.existsById(id);
    }

    public PagedResponse<ProductCardDto> listPublishedProducts(
            String rawCategorySlug,
            String rawBrandSlug,
            Boolean featured,
            Boolean discounted,
            String rawSort,
            String rawLocale,
            int rawPage,
            int rawSize
    ) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        String categorySlug = normalizeOptionalSlugParam(rawCategorySlug);
        String brandSlug = normalizeOptionalSlugParam(rawBrandSlug);
        String sortKey = normalizeSortKey(rawSort);
        int page = Math.max(0, Math.min(rawPage, MAX_PAGE));
        int size = rawSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(rawSize, MAX_PAGE_SIZE);

        boolean knownCategory = categorySlug == null
                || categoryRepository.findBySlug(categorySlug)
                        .or(() -> categoryRepository.findByPreviousSlugsContaining(categorySlug))
                        .map(CategoryDocument::isActive)
                        .orElse(false);
        if (!knownCategory) {
            return new PagedResponse<>(List.of(), page, size, 0L, 0, false, false);
        }

        boolean knownBrand = brandSlug == null || brandRepository.existsBySlug(brandSlug);
        if (!knownBrand) {
            return new PagedResponse<>(List.of(), page, size, 0L, 0, false, false);
        }

        boolean cacheableWindow = page < 5 && (size == 8 || size == DEFAULT_PAGE_SIZE || size == 24);
        if (!cacheableWindow) {
            return loadPublishedProducts(categorySlug, brandSlug, featured, discounted, sortKey, locale, page, size);
        }

        String cacheKey = "products:" + locale
                + ":list:" + (categorySlug == null ? "all" : categorySlug)
                + ":" + (brandSlug == null ? "all" : brandSlug)
                + ":" + (featured != null && featured ? "f1" : "f0")
                + ":" + (discounted != null && discounted ? "d1" : "d0")
                + ":" + sortKey + ":" + page + ":" + size;

        return cacheService.getOrLoad(
                cacheKey,
                new TypeReference<PagedResponse<ProductCardDto>>() {},
                () -> loadPublishedProducts(categorySlug, brandSlug, featured, discounted, sortKey, locale, page, size)
        );
    }

    public ProductDetailDto getPublishedProductBySlug(String rawSlug, String rawLocale) {
        String requestedSlug = CatalogValidationSupport.normalizeSlug(rawSlug);
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        return cacheService.getOrLoad(
                "products:" + locale + ":detail:" + requestedSlug,
                new TypeReference<ProductDetailDto>() {},
                () -> loadPublishedProductDetail(requestedSlug, "ar".equals(locale))
        );
    }

    public ProductDocument requirePublishedProductBySlug(String rawSlug) {
        return loadPublishedProductBundle(CatalogValidationSupport.normalizeSlug(rawSlug)).product();
    }

    private PublishedProductBundle loadPublishedProductBundle(String normalizedSlug) {
        ProductDocument product = productRepository.findBySlug(normalizedSlug)
                .or(() -> productRepository.findByPreviousSlugsContaining(normalizedSlug))
                .orElseThrow(() -> new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND));

        if (product.getStatus() != ProductStatus.PUBLISHED) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }
        BrandDocument brand = brandRepository.findById(product.getBrandId()).orElse(null);
        if (brand == null || !brand.isActive()) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }
        CategoryDocument category = categoryRepository.findById(product.getCategoryId()).orElse(null);
        Map<String, CategoryDocument> ancestorsById =
                category == null ? Map.of() : categoryService.loadAncestorsMap(category);
        if (!isCategoryHierarchyActive(category, ancestorsById)) {
            throw new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND);
        }
        return new PublishedProductBundle(product, brand, category, ancestorsById);
    }

    public PagedResponse<AdminProductSummaryDto> listAdminProducts(
            ProductStatus status,
            String categoryId,
            String brandId,
            String searchQuery,
            int rawPage,
            int rawSize
    ) {
        int page = Math.max(0, Math.min(rawPage, MAX_PAGE));
        int size = rawSize <= 0 ? 20 : Math.min(rawSize, MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt"));

        List<Criteria> criteriaList = new ArrayList<>();
        if (status != null) {
            criteriaList.add(Criteria.where("status").is(status));
        }
        String cleanCat = CatalogValidationSupport.cleanOptionalText(categoryId);
        if (cleanCat != null) {
            criteriaList.add(Criteria.where("categoryPathIds").is(cleanCat));
        }
        String cleanBrand = CatalogValidationSupport.cleanOptionalText(brandId);
        if (cleanBrand != null) {
            criteriaList.add(Criteria.where("brandId").is(cleanBrand));
        }
        String cleanQuery = CatalogValidationSupport.cleanOptionalText(searchQuery);
        if (cleanQuery != null) {
            String escaped = Pattern.quote(cleanQuery.length() > 80 ? cleanQuery.substring(0, 80) : cleanQuery);
            criteriaList.add(new Criteria().orOperator(
                    Criteria.where("nameEn").regex(escaped, "i"),
                    Criteria.where("nameAr").regex(escaped, "i"),
                    Criteria.where("slug").regex(escaped, "i"),
                    Criteria.where("modelNumber").regex(escaped, "i"),
                    Criteria.where("variants.sku").regex(escaped, "i")
            ));
        }

        Query query = new Query();
        if (!criteriaList.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(criteriaList));
        }
        long total = mongoTemplate.count(query, ProductDocument.class);
        query.with(pageable);
        List<ProductDocument> docs = mongoTemplate.find(query, ProductDocument.class);

        Map<String, CategoryDocument> categoryMap = loadCategoryMapByIds(
                docs.stream().map(ProductDocument::getCategoryId).collect(Collectors.toSet())
        );
        Map<String, BrandDocument> brandMap = loadBrandMapByIds(
                docs.stream().map(ProductDocument::getBrandId).collect(Collectors.toSet())
        );

        Page<ProductDocument> docPage = new PageImpl<>(docs, pageable, total);
        return PagedResponse.from(docPage, doc -> {
            CategoryDocument cat = categoryMap.get(doc.getCategoryId());
            BrandDocument brand = brandMap.get(doc.getBrandId());
            return AdminProductSummaryDto.from(
                    doc,
                    cat == null ? doc.getCategoryId() : cat.getNameEn(),
                    brand == null ? doc.getBrandId() : brand.getNameEn(),
                    resolvePrimaryImageUrl(doc)
            );
        });
    }

    public AdminProductDto getAdminProduct(String id) {
        ProductDocument doc = productRepository.findById(id)
                .orElseThrow(() -> new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND));
        return AdminProductDto.from(doc);
    }

    public AdminProductDto createProduct(ProductRequest request) {
        String slug = CatalogValidationSupport.normalizeSlug(request.slug());
        ensureSlugAvailable(slug, null);

        ProductStatus targetStatus = request.status() == null ? ProductStatus.DRAFT : request.status();
        CategoryDocument category = requireCategory(request.categoryId());
        BrandDocument brand = requireBrand(request.brandId());
        Map<String, CategoryDocument> ancestorsById = categoryService.loadAncestorsMap(category);

        List<ProductMediaItem> gallery = normalizeAndVerifyGallery(request.gallery());
        Set<String> galleryKeys = gallery.stream().map(ProductMediaItem::getObjectKey).collect(Collectors.toSet());
        List<ProductVariant> variants = normalizeVariants(request.variants(), galleryKeys, null, targetStatus);
        SpecSnapshot specSnapshot = validateSpecsForStatus(category, ancestorsById, request.specs(), targetStatus);
        List<ProductKeyFeatureGroup> keyFeatures = normalizeKeyFeatures(request.keyFeatures());
        ProductWarranty warranty = normalizeWarranty(request.warranty());

        PriceSummary priceSummary = summarizePricingAndStock(variants);
        Instant now = Instant.now();

        ProductDocument doc = ProductDocument.builder()
                .id(UUID.randomUUID().toString())
                .slug(slug)
                .previousSlugs(new ArrayList<>())
                .categoryId(category.getId())
                .categoryPathIds(buildCategoryPathIds(category))
                .brandId(brand.getId())
                .modelNumber(CatalogValidationSupport.cleanOptionalText(request.modelNumber()))
                .nameEn(request.nameEn().trim())
                .nameAr(request.nameAr().trim())
                .shortDescriptionEn(CatalogValidationSupport.cleanOptionalText(request.shortDescriptionEn()))
                .shortDescriptionAr(CatalogValidationSupport.cleanOptionalText(request.shortDescriptionAr()))
                .descriptionEn(CatalogValidationSupport.cleanOptionalText(request.descriptionEn()))
                .descriptionAr(CatalogValidationSupport.cleanOptionalText(request.descriptionAr()))
                .status(targetStatus)
                .featured(request.featured())
                .gallery(gallery)
                .variants(variants)
                .minPrice(priceSummary.minPrice())
                .maxPrice(priceSummary.maxPrice())
                .hasDiscount(priceSummary.hasDiscount())
                .inStock(priceSummary.inStock())
                .specTemplateId(specSnapshot.templateId())
                .specTemplateVersion(specSnapshot.templateVersion())
                .specs(specSnapshot.specs())
                .keyFeatures(keyFeatures)
                .warranty(warranty)
                .ratingSummary(RatingSummary.empty())
                .createdAt(now)
                .updatedAt(now)
                .build();

        ProductDocument saved = productRepository.save(doc);
        refreshAffectedProductCounts(Set.of(category.getId()), Set.of(brand.getId()));
        cacheService.evictAll();
        if (saved.getStatus() == ProductStatus.PUBLISHED) {
            publishProductSearchSyncEvent(saved.getId());
        }
        return AdminProductDto.from(saved);
    }

    public AdminProductDto updateProduct(String id, ProductRequest request) {
        ProductDocument existing = productRepository.findById(id)
                .orElseThrow(() -> new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND));

        CatalogValidationSupport.verifyOptimisticVersion(request.version(), existing.getVersion());

        String nextSlug = CatalogValidationSupport.normalizeSlug(request.slug());
        if (!nextSlug.equals(existing.getSlug())) {
            ensureSlugAvailable(nextSlug, existing.getId());
            existing.setPreviousSlugs(CatalogValidationSupport.appendPreviousSlug(
                    existing.getPreviousSlugs(), existing.getSlug(), nextSlug, MAX_PREVIOUS_SLUGS
            ));
            existing.setSlug(nextSlug);
        }

        ProductStatus targetStatus = request.status() == null ? existing.getStatus() : request.status();
        CategoryDocument category = requireCategory(request.categoryId());
        BrandDocument brand = requireBrand(request.brandId());
        Map<String, CategoryDocument> ancestorsById = categoryService.loadAncestorsMap(category);

        Set<String> previousKeys = extractMediaKeys(existing);
        List<ProductMediaItem> gallery = normalizeAndVerifyGallery(request.gallery());
        Set<String> galleryKeys = gallery.stream().map(ProductMediaItem::getObjectKey).collect(Collectors.toSet());
        List<ProductVariant> variants = normalizeVariants(request.variants(), galleryKeys, existing.getId(), targetStatus);
        SpecSnapshot specSnapshot = validateSpecsForStatus(category, ancestorsById, request.specs(), targetStatus);
        List<ProductKeyFeatureGroup> keyFeatures = normalizeKeyFeatures(request.keyFeatures());
        ProductWarranty warranty = normalizeWarranty(request.warranty());
        PriceSummary priceSummary = summarizePricingAndStock(variants);

        String oldCategoryId = existing.getCategoryId();
        String oldBrandId = existing.getBrandId();

        existing.setCategoryId(category.getId());
        existing.setCategoryPathIds(buildCategoryPathIds(category));
        existing.setBrandId(brand.getId());
        existing.setModelNumber(CatalogValidationSupport.cleanOptionalText(request.modelNumber()));
        existing.setNameEn(request.nameEn().trim());
        existing.setNameAr(request.nameAr().trim());
        existing.setShortDescriptionEn(CatalogValidationSupport.cleanOptionalText(request.shortDescriptionEn()));
        existing.setShortDescriptionAr(CatalogValidationSupport.cleanOptionalText(request.shortDescriptionAr()));
        existing.setDescriptionEn(CatalogValidationSupport.cleanOptionalText(request.descriptionEn()));
        existing.setDescriptionAr(CatalogValidationSupport.cleanOptionalText(request.descriptionAr()));
        existing.setStatus(targetStatus);
        existing.setFeatured(request.featured());
        existing.setGallery(gallery);
        existing.setVariants(variants);
        existing.setMinPrice(priceSummary.minPrice());
        existing.setMaxPrice(priceSummary.maxPrice());
        existing.setHasDiscount(priceSummary.hasDiscount());
        existing.setInStock(priceSummary.inStock());
        existing.setSpecTemplateId(specSnapshot.templateId());
        existing.setSpecTemplateVersion(specSnapshot.templateVersion());
        existing.setSpecs(specSnapshot.specs());
        existing.setKeyFeatures(keyFeatures);
        existing.setWarranty(warranty);
        existing.setUpdatedAt(Instant.now());

        ProductDocument saved = productRepository.save(existing);

        Set<String> removedKeys = new HashSet<>(previousKeys);
        removedKeys.removeAll(galleryKeys);
        cleanupUnreferencedUploadKeys(removedKeys);

        Set<String> affectedCats = new LinkedHashSet<>();
        affectedCats.add(oldCategoryId);
        affectedCats.add(category.getId());
        Set<String> affectedBrands = new LinkedHashSet<>();
        affectedBrands.add(oldBrandId);
        affectedBrands.add(brand.getId());
        refreshAffectedProductCounts(affectedCats, affectedBrands);

        cacheService.evictAll();
        publishProductSearchSyncEvent(saved.getId());
        return AdminProductDto.from(saved);
    }

    public AdminProductDto updateProductStatus(String id, ProductStatusRequest request) {
        ProductDocument existing = productRepository.findById(id)
                .orElseThrow(() -> new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND));

        CatalogValidationSupport.verifyOptimisticVersion(request.version(), existing.getVersion());

        if (request.status() == ProductStatus.PUBLISHED) {
            boolean hasActiveVariant = existing.getVariants() != null
                    && existing.getVariants().stream().anyMatch(ProductVariant::isActive);
            if (!hasActiveVariant) {
                throw new AppException(
                        "NO_ACTIVE_VARIANTS",
                        "A published product must have at least one active SKU variant.",
                        HttpStatus.BAD_REQUEST
                );
            }
            CategoryDocument category = requireCategory(existing.getCategoryId());
            Map<String, CategoryDocument> ancestorsById = categoryService.loadAncestorsMap(category);
            SpecSnapshot specSnapshot = validateSpecsForStatus(
                    category, ancestorsById, existing.getSpecs(), ProductStatus.PUBLISHED
            );
            existing.setSpecTemplateId(specSnapshot.templateId());
            existing.setSpecTemplateVersion(specSnapshot.templateVersion());
            existing.setSpecs(specSnapshot.specs());
        }

        existing.setStatus(request.status());
        existing.setUpdatedAt(Instant.now());
        ProductDocument saved = productRepository.save(existing);

        refreshAffectedProductCounts(Set.of(existing.getCategoryId()), Set.of(existing.getBrandId()));
        cacheService.evictAll();
        publishProductSearchSyncEvent(saved.getId());
        return AdminProductDto.from(saved);
    }

    public void deleteProduct(String id) {
        ProductDocument existing = productRepository.findById(id)
                .orElseThrow(() -> new AppException("PRODUCT_NOT_FOUND", "Product not found.", HttpStatus.NOT_FOUND));

        Set<String> mediaKeys = extractMediaKeys(existing);
        productRepository.delete(existing);
        cleanupUnreferencedUploadKeys(mediaKeys);
        publishDeletedProductEvent(existing.getId());
        refreshAffectedProductCounts(Set.of(existing.getCategoryId()), Set.of(existing.getBrandId()));
        cacheService.evictAll();
    }

    private void publishDeletedProductEvent(String productId) {
        if (eventPublisher == null || productId == null) {
            return;
        }
        try {
            eventPublisher.publishEvent(new ProductDeletedEvent(UUID.fromString(productId)));
        } catch (IllegalArgumentException ignored) {
            // Skip non-UUID test IDs gracefully.
        }
    }

    private void publishProductSearchSyncEvent(String productId) {
        if (eventPublisher == null || productId == null) {
            return;
        }
        eventPublisher.publishEvent(new ProductSearchSyncEvent(productId));
    }

    public void updateRatingSummaryAtomically(String productId, RatingSummary summary) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(productId)),
                new Update().set("ratingSummary", summary == null ? RatingSummary.empty() : summary),
                ProductDocument.class
        );
        cacheService.evictAll();
        publishProductSearchSyncEvent(productId);
    }

    private PagedResponse<ProductCardDto> loadPublishedProducts(
            String categorySlug,
            String brandSlug,
            Boolean featured,
            Boolean discounted,
            String sortKey,
            String locale,
            int page,
            int size
    ) {
        boolean arabic = "ar".equals(locale);
        List<CategoryDocument> allCategories = categoryRepository.findAll();
        Map<String, CategoryDocument> allCategoriesById = allCategories.stream()
                .collect(Collectors.toMap(CategoryDocument::getId, c -> c));
        Set<String> activeCategoryIds = allCategories.stream()
                .filter(cat -> isCategoryHierarchyActive(cat, allCategoriesById))
                .map(CategoryDocument::getId)
                .collect(Collectors.toSet());

        List<BrandDocument> activeBrands = brandRepository.findAllByActiveTrueOrderByFeaturedDescSortOrderAscNameEnAsc();
        Map<String, BrandDocument> activeBrandsById = activeBrands.stream()
                .collect(Collectors.toMap(BrandDocument::getId, b -> b));

        Pageable pageable = PageRequest.of(page, size, resolveSort(sortKey));
        if (activeCategoryIds.isEmpty() || activeBrandsById.isEmpty()) {
            return new PagedResponse<>(List.of(), page, size, 0L, 0, false, false);
        }

        List<Criteria> criteria = new ArrayList<>();
        criteria.add(Criteria.where("status").is(ProductStatus.PUBLISHED));
        criteria.add(Criteria.where("categoryId").in(activeCategoryIds));
        criteria.add(Criteria.where("brandId").in(activeBrandsById.keySet()));

        if (categorySlug != null) {
            CategoryDocument requestedCat = allCategories.stream()
                    .filter(c -> categorySlug.equals(c.getSlug()))
                    .findFirst()
                    .or(() -> allCategories.stream()
                            .filter(c -> c.getPreviousSlugs() != null && c.getPreviousSlugs().contains(categorySlug))
                            .findFirst())
                    .orElse(null);
            if (requestedCat == null || !activeCategoryIds.contains(requestedCat.getId())) {
                return new PagedResponse<>(List.of(), page, size, 0L, 0, false, false);
            }
            criteria.add(Criteria.where("categoryPathIds").is(requestedCat.getId()));
        }

        if (brandSlug != null) {
            BrandDocument requestedBrand = activeBrands.stream()
                    .filter(b -> brandSlug.equals(b.getSlug()))
                    .findFirst()
                    .orElse(null);
            if (requestedBrand == null) {
                return new PagedResponse<>(List.of(), page, size, 0L, 0, false, false);
            }
            criteria.add(Criteria.where("brandId").is(requestedBrand.getId()));
        }

        if (Boolean.TRUE.equals(featured)) {
            criteria.add(Criteria.where("featured").is(true));
        }
        if (Boolean.TRUE.equals(discounted)) {
            criteria.add(Criteria.where("hasDiscount").is(true));
        }

        Query query = new Query(new Criteria().andOperator(criteria));
        long total = mongoTemplate.count(query, ProductDocument.class);
        query.with(pageable);
        List<ProductDocument> docs = mongoTemplate.find(query, ProductDocument.class);

        Page<ProductDocument> docPage = new PageImpl<>(docs, pageable, total);
        return PagedResponse.from(docPage, doc -> toCardDto(doc, arabic, allCategoriesById, activeBrandsById));
    }

    private ProductDetailDto loadPublishedProductDetail(String requestedSlug, boolean arabic) {
        PublishedProductBundle bundle = loadPublishedProductBundle(requestedSlug);
        ProductDocument product = bundle.product();
        BrandDocument brand = bundle.brand();
        CategoryDocument category = bundle.category();
        Map<String, CategoryDocument> ancestorsById = bundle.ancestorsById();

        List<CategoryBreadcrumbDto> breadcrumbs = buildBreadcrumbs(category, ancestorsById, arabic);
        List<ProductMediaDto> gallery = buildGalleryDtos(product, arabic);
        List<ProductVariantDto> variants = buildVariantDtos(product, arabic);
        String defaultSelectedVariantId = resolveDefaultSelectedVariantId(variants);
        List<ProductSpecGroupDto> specGroups = buildSpecGroups(product, category, ancestorsById, arabic);
        List<KeyFeatureGroupDto> keyFeatures = buildKeyFeatureDtos(product, arabic);
        ProductWarrantyDto warrantyDto = buildWarrantyDto(product.getWarranty(), arabic);
        RatingSummaryDto ratingDto = buildRatingSummaryDto(product.getRatingSummary());

        return new ProductDetailDto(
                product.getId(),
                requestedSlug,
                product.getSlug(),
                arabic ? product.getNameAr() : product.getNameEn(),
                arabic ? fallbackText(product.getShortDescriptionAr(), product.getShortDescriptionEn()) : product.getShortDescriptionEn(),
                arabic ? fallbackText(product.getDescriptionAr(), product.getDescriptionEn()) : product.getDescriptionEn(),
                product.getModelNumber(),
                new BrandSummaryDto(
                        brand.getId(),
                        brand.getSlug(),
                        arabic ? brand.getNameAr() : brand.getNameEn(),
                        brand.getLogoUrl()
                ),
                breadcrumbs,
                gallery,
                variants,
                defaultSelectedVariantId,
                specGroups,
                keyFeatures,
                warrantyDto,
                ratingDto,
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }

    private ProductCardDto toCardDto(
            ProductDocument doc,
            boolean arabic,
            Map<String, CategoryDocument> categoryMap,
            Map<String, BrandDocument> brandMap
    ) {
        CategoryDocument cat = categoryMap.get(doc.getCategoryId());
        BrandDocument brand = brandMap.get(doc.getBrandId());

        List<ProductVariant> activeVariants = doc.getVariants() == null ? List.of() : doc.getVariants().stream()
                .filter(ProductVariant::isActive)
                .toList();

        ProductVariant headlineVariant = activeVariants.stream()
                .filter(v -> v.isDefaultVariant() && v.getStockQuantity() > 0)
                .findFirst()
                .or(() -> activeVariants.stream().filter(v -> v.getStockQuantity() > 0).findFirst())
                .or(() -> activeVariants.stream().filter(ProductVariant::isDefaultVariant).findFirst())
                .or(() -> activeVariants.isEmpty() ? Optional.empty() : Optional.of(activeVariants.get(0)))
                .orElse(null);

        BigDecimal compareAt = headlineVariant != null ? headlineVariant.getCompareAtPrice() : null;
        Integer discountPct = computeDiscountPercent(
                headlineVariant != null ? headlineVariant.getPrice() : doc.getMinPrice(),
                compareAt
        );
        if (discountPct == null) {
            for (ProductVariant variant : activeVariants) {
                Integer candidatePct = computeDiscountPercent(variant.getPrice(), variant.getCompareAtPrice());
                if (candidatePct != null && (discountPct == null || candidatePct > discountPct)) {
                    discountPct = candidatePct;
                    compareAt = variant.getCompareAtPrice();
                }
            }
        }

        RatingSummary summary = doc.getRatingSummary() == null ? RatingSummary.empty() : doc.getRatingSummary();
        return new ProductCardDto(
                doc.getId(),
                doc.getSlug(),
                arabic ? doc.getNameAr() : doc.getNameEn(),
                arabic ? fallbackText(doc.getShortDescriptionAr(), doc.getShortDescriptionEn()) : doc.getShortDescriptionEn(),
                doc.getModelNumber(),
                brand == null ? "" : (arabic ? brand.getNameAr() : brand.getNameEn()),
                brand == null ? "" : brand.getSlug(),
                cat == null ? "" : (arabic ? cat.getNameAr() : cat.getNameEn()),
                cat == null ? "" : cat.getSlug(),
                resolvePrimaryImageUrl(doc),
                doc.getMinPrice(),
                doc.getMaxPrice(),
                compareAt,
                discountPct,
                doc.isInStock(),
                activeVariants.size() > 1,
                doc.getWarranty() != null,
                doc.isFeatured(),
                summary.getAverageRating(),
                summary.getReviewCount()
        );
    }

    private List<CategoryBreadcrumbDto> buildBreadcrumbs(
            CategoryDocument leaf,
            Map<String, CategoryDocument> ancestorsById,
            boolean arabic
    ) {
        List<CategoryBreadcrumbDto> crumbs = new ArrayList<>();
        if (leaf.getAncestors() != null) {
            for (String ancId : leaf.getAncestors()) {
                CategoryDocument anc = ancestorsById.get(ancId);
                if (anc != null) {
                    crumbs.add(new CategoryBreadcrumbDto(anc.getId(), anc.getSlug(), arabic ? anc.getNameAr() : anc.getNameEn()));
                }
            }
        }
        crumbs.add(new CategoryBreadcrumbDto(leaf.getId(), leaf.getSlug(), arabic ? leaf.getNameAr() : leaf.getNameEn()));
        return crumbs;
    }

    private List<ProductMediaDto> buildGalleryDtos(ProductDocument doc, boolean arabic) {
        if (doc.getGallery() == null || doc.getGallery().isEmpty()) {
            return List.of();
        }
        return doc.getGallery().stream()
                .sorted(Comparator.comparing(ProductMediaItem::isPrimary).reversed()
                        .thenComparingInt(ProductMediaItem::getSortOrder))
                .map(item -> {
                    String resolvedUrl = (item.getObjectKey() != null && !item.getObjectKey().isBlank())
                            ? mediaStorageService.buildPublicUrl(item.getObjectKey())
                            : item.getUrl();
                    String alt = arabic ? fallbackText(item.getAltAr(), item.getAltEn()) : fallbackText(item.getAltEn(), doc.getNameEn());
                    return new ProductMediaDto(item.getObjectKey(), resolvedUrl, alt, item.getSortOrder(), item.isPrimary());
                })
                .toList();
    }

    private List<ProductVariantDto> buildVariantDtos(ProductDocument doc, boolean arabic) {
        if (doc.getVariants() == null) {
            return List.of();
        }
        return doc.getVariants().stream()
                .filter(ProductVariant::isActive)
                .map(v -> {
                    List<VariantOptionDto> options = v.getOptions() == null ? List.of() : v.getOptions().stream()
                            .map(opt -> new VariantOptionDto(
                                    arabic ? opt.getNameAr() : opt.getNameEn(),
                                    arabic ? opt.getValueAr() : opt.getValueEn()
                            ))
                            .toList();
                    String label = arabic ? fallbackText(v.getLabelAr(), v.getLabelEn()) : v.getLabelEn();
                    return new ProductVariantDto(
                            v.getId(),
                            v.getSku(),
                            label,
                            options,
                            v.getPrice(),
                            v.getCompareAtPrice(),
                            computeDiscountPercent(v.getPrice(), v.getCompareAtPrice()),
                            v.getStockQuantity(),
                            v.getStockQuantity() > 0,
                            v.isDefaultVariant(),
                            v.getImageKeys() == null ? List.of() : v.getImageKeys()
                    );
                })
                .toList();
    }

    private String resolveDefaultSelectedVariantId(List<ProductVariantDto> variants) {
        if (variants.isEmpty()) {
            return null;
        }
        return variants.stream()
                .filter(v -> v.defaultVariant() && v.inStock())
                .findFirst()
                .or(() -> variants.stream().filter(ProductVariantDto::inStock).findFirst())
                .or(() -> variants.stream().filter(ProductVariantDto::defaultVariant).findFirst())
                .orElse(variants.get(0))
                .id();
    }

    private List<ProductSpecGroupDto> buildSpecGroups(
            ProductDocument product,
            CategoryDocument category,
            Map<String, CategoryDocument> ancestorsById,
            boolean arabic
    ) {
        Map<String, Object> specs = product.getSpecs();
        if (specs == null || specs.isEmpty()) {
            return List.of();
        }

        SpecTemplateDocument template = resolveTemplateForDisplay(product.getSpecTemplateId(), category, ancestorsById);
        Map<String, List<ProductSpecEntryDto>> grouped = new LinkedHashMap<>();
        Set<String> renderedKeys = new HashSet<>();

        if (template != null && template.getFields() != null) {
            List<SpecFieldDefinition> orderedFields = template.getFields().stream()
                    .sorted(Comparator.comparingInt(SpecFieldDefinition::getSortOrder))
                    .toList();
            for (SpecFieldDefinition field : orderedFields) {
                Object raw = specs.get(field.getKey());
                if (raw == null) {
                    continue;
                }
                renderedKeys.add(field.getKey());
                String groupName = arabic ? fallbackText(field.getGroupAr(), field.getGroupEn()) : field.getGroupEn();
                String label = arabic ? fallbackText(field.getLabelAr(), field.getLabelEn()) : field.getLabelEn();
                String unit = field.getUnitEn();
                String displayVal = formatSpecDisplayValue(field, raw, arabic);
                grouped.computeIfAbsent(groupName, k -> new ArrayList<>())
                        .add(new ProductSpecEntryDto(field.getKey(), label, displayVal, raw, unit, field.isComparable()));
            }
        }

        String otherGroup = arabic ? "مواصفات إضافية" : "Additional Specs";
        for (Map.Entry<String, Object> entry : specs.entrySet()) {
            if (renderedKeys.contains(entry.getKey()) || entry.getValue() == null) {
                continue;
            }
            grouped.computeIfAbsent(otherGroup, k -> new ArrayList<>())
                    .add(new ProductSpecEntryDto(entry.getKey(), entry.getKey(), String.valueOf(entry.getValue()), entry.getValue(), null, false));
        }

        return grouped.entrySet().stream()
                .map(e -> new ProductSpecGroupDto(e.getKey(), e.getValue()))
                .toList();
    }

    private List<KeyFeatureGroupDto> buildKeyFeatureDtos(ProductDocument product, boolean arabic) {
        if (product.getKeyFeatures() == null || product.getKeyFeatures().isEmpty()) {
            return List.of();
        }
        List<KeyFeatureGroupDto> result = new ArrayList<>();
        for (ProductKeyFeatureGroup group : product.getKeyFeatures()) {
            if (group == null) {
                continue;
            }
            String title = arabic
                    ? fallbackText(group.getTitleAr(), group.getTitleEn())
                    : fallbackText(group.getTitleEn(), group.getTitleAr());
            List<String> primaryBullets = arabic ? group.getBulletsAr() : group.getBulletsEn();
            List<String> secondaryBullets = arabic ? group.getBulletsEn() : group.getBulletsAr();
            List<String> chosen = (primaryBullets != null && !primaryBullets.isEmpty())
                    ? primaryBullets
                    : secondaryBullets;
            List<String> cleanBullets = chosen == null
                    ? List.of()
                    : chosen.stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
            if ((title == null || title.isBlank()) && cleanBullets.isEmpty()) {
                continue;
            }
            result.add(new KeyFeatureGroupDto(title == null ? "" : title.trim(), cleanBullets));
        }
        return result;
    }

    private SpecTemplateDocument resolveTemplateForDisplay(
            String templateId,
            CategoryDocument category,
            Map<String, CategoryDocument> ancestorsById
    ) {
        if (templateId != null && !templateId.isBlank()) {
            Optional<SpecTemplateDocument> direct = specTemplateRepository.findById(templateId);
            if (direct.isPresent()) {
                return direct.get();
            }
        }
        return categoryService.resolveEffectiveTemplateForCategory(category, ancestorsById)
                .map(CatalogCategoryService.ResolvedSpecTemplate::template)
                .orElse(null);
    }

    private String formatSpecDisplayValue(SpecFieldDefinition field, Object raw, boolean arabic) {
        if (field.getDataType() == SpecFieldType.BOOLEAN && raw instanceof Boolean b) {
            return b ? (arabic ? "نعم" : "Yes") : (arabic ? "لا" : "No");
        }
        if (field.getDataType() == SpecFieldType.ENUM && raw instanceof String val) {
            return findOptionLabel(field, val, arabic);
        }
        if (field.getDataType() == SpecFieldType.MULTI_ENUM && raw instanceof List<?> list) {
            return list.stream()
                    .map(item -> findOptionLabel(field, String.valueOf(item), arabic))
                    .collect(Collectors.joining(", "));
        }
        if (field.getDataType() == SpecFieldType.NUMBER) {
            String numStr = String.valueOf(raw);
            return field.getUnitEn() != null && !field.getUnitEn().isBlank()
                    ? numStr + " " + field.getUnitEn()
                    : numStr;
        }
        return String.valueOf(raw);
    }

    private String findOptionLabel(SpecFieldDefinition field, String optionVal, boolean arabic) {
        if (field.getAllowedValues() != null) {
            for (SpecOption opt : field.getAllowedValues()) {
                if (Objects.equals(opt.getValue(), optionVal)) {
                    return arabic ? fallbackText(opt.getLabelAr(), opt.getLabelEn()) : opt.getLabelEn();
                }
            }
        }
        return optionVal;
    }

    private ProductWarrantyDto buildWarrantyDto(ProductWarranty warranty, boolean arabic) {
        if (warranty == null) {
            return null;
        }
        return new ProductWarrantyDto(
                warranty.getDurationMonths() == null ? 0 : warranty.getDurationMonths(),
                warranty.getType(),
                arabic ? fallbackText(warranty.getProviderAr(), warranty.getProviderEn()) : warranty.getProviderEn(),
                arabic ? fallbackText(warranty.getNotesAr(), warranty.getNotesEn()) : warranty.getNotesEn()
        );
    }

    private RatingSummaryDto buildRatingSummaryDto(RatingSummary summary) {
        return RatingSummaryDto.from(summary);
    }

    private List<ProductMediaItem> normalizeAndVerifyGallery(List<ProductMediaRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return List.of();
        }
        Set<String> seenKeys = new LinkedHashSet<>();
        List<ProductMediaItem> items = new ArrayList<>(requests.size());
        boolean hasPrimary = false;
        for (ProductMediaRequest req : requests) {
            if (req == null) {
                throw new AppException("INVALID_MEDIA_KEY", "Gallery entry cannot be null.", HttpStatus.BAD_REQUEST);
            }
            String key = mediaStorageService.normalizeAndValidateKey(req.objectKey());
            if (!seenKeys.add(key)) {
                throw new AppException("DUPLICATE_MEDIA_KEY", "Duplicate media objectKey '" + key + "'.", HttpStatus.BAD_REQUEST);
            }
            mediaStorageService.verifyUploadedObject(key);
            boolean primary = req.primary() && !hasPrimary;
            if (primary) {
                hasPrimary = true;
            }
            items.add(ProductMediaItem.builder()
                    .objectKey(key)
                    .url(mediaStorageService.buildPublicUrl(key))
                    .altEn(CatalogValidationSupport.cleanOptionalText(req.altEn()))
                    .altAr(CatalogValidationSupport.cleanOptionalText(req.altAr()))
                    .sortOrder(req.sortOrder())
                    .primary(primary)
                    .build());
        }
        items.sort(Comparator.comparingInt(ProductMediaItem::getSortOrder));
        if (!hasPrimary && !items.isEmpty()) {
            items.get(0).setPrimary(true);
        }
        return items;
    }

    private List<ProductVariant> normalizeVariants(
            List<ProductVariantRequest> requests,
            Set<String> galleryKeys,
            String existingProductId,
            ProductStatus targetStatus
    ) {
        if (requests == null || requests.isEmpty()) {
            throw new AppException("VARIANT_REQUIRED", "At least one variant/SKU is required.", HttpStatus.BAD_REQUEST);
        }

        Set<String> seenSkus = new LinkedHashSet<>();
        Set<String> seenVariantIds = new HashSet<>();
        List<ProductVariant> variants = new ArrayList<>(requests.size());
        int activeCount = 0;

        for (ProductVariantRequest req : requests) {
            if (req == null) {
                throw new AppException("INVALID_VARIANT", "Variant entry cannot be null.", HttpStatus.BAD_REQUEST);
            }
            String sku = normalizeAndValidateSku(req.sku());
            if (!seenSkus.add(sku)) {
                throw new AppException("DUPLICATE_SKU", "Duplicate SKU '" + sku + "' in request.", HttpStatus.CONFLICT);
            }

            BigDecimal price = req.price().setScale(2, RoundingMode.HALF_UP);
            if (price.compareTo(new BigDecimal("0.01")) < 0) {
                throw new AppException("INVALID_PRICING", "Variant price must be at least 0.01.", HttpStatus.BAD_REQUEST);
            }
            BigDecimal compareAt = null;
            if (req.compareAtPrice() != null) {
                compareAt = req.compareAtPrice().setScale(2, RoundingMode.HALF_UP);
                if (compareAt.compareTo(price) <= 0) {
                    throw new AppException(
                            "INVALID_PRICING",
                            "compareAtPrice must be strictly greater than price for SKU '" + sku + "'.",
                            HttpStatus.BAD_REQUEST
                    );
                }
            }
            if (req.stockQuantity() < 0) {
                throw new AppException("INVALID_STOCK", "Stock quantity cannot be negative.", HttpStatus.BAD_REQUEST);
            }

            List<String> normalizedImageKeys = new ArrayList<>();
            if (req.imageKeys() != null) {
                for (String rawImgKey : req.imageKeys()) {
                    String imgKey = mediaStorageService.normalizeAndValidateKey(rawImgKey);
                    if (!galleryKeys.contains(imgKey)) {
                        throw new AppException(
                                "INVALID_VARIANT_IMAGE",
                                "Variant imageKey '" + imgKey + "' must belong to the product gallery.",
                                HttpStatus.BAD_REQUEST
                        );
                    }
                    normalizedImageKeys.add(imgKey);
                }
            }

            List<VariantOption> options = new ArrayList<>();
            if (req.options() != null) {
                for (VariantOptionRequest opt : req.options()) {
                    if (opt == null) {
                        throw new AppException("INVALID_VARIANT", "Variant option cannot be null.", HttpStatus.BAD_REQUEST);
                    }
                    options.add(VariantOption.builder()
                            .nameEn(opt.nameEn().trim())
                            .nameAr(opt.nameAr().trim())
                            .valueEn(opt.valueEn().trim())
                            .valueAr(opt.valueAr().trim())
                            .build());
                }
            }

            if (req.active()) {
                activeCount++;
            }

            String variantId = CatalogValidationSupport.cleanOptionalText(req.id());
            if (variantId != null && !seenVariantIds.add(variantId)) {
                throw new AppException(
                        "DUPLICATE_VARIANT_ID",
                        "Duplicate variant ID '" + variantId + "' in request.",
                        HttpStatus.BAD_REQUEST
                );
            }
            variants.add(ProductVariant.builder()
                    .id(variantId == null ? UUID.randomUUID().toString() : variantId)
                    .sku(sku)
                    .labelEn(CatalogValidationSupport.cleanOptionalText(req.labelEn()))
                    .labelAr(CatalogValidationSupport.cleanOptionalText(req.labelAr()))
                    .options(options)
                    .price(price)
                    .compareAtPrice(compareAt)
                    .stockQuantity(req.stockQuantity())
                    .active(req.active())
                    .defaultVariant(req.defaultVariant())
                    .imageKeys(normalizedImageKeys)
                    .build());
        }

        if (targetStatus == ProductStatus.PUBLISHED && activeCount == 0) {
            throw new AppException(
                    "NO_ACTIVE_VARIANTS",
                    "Published products require at least one active variant.",
                    HttpStatus.BAD_REQUEST
            );
        }

        ensureSkusUnusedInDb(seenSkus, existingProductId);
        ensureSingleDefaultVariant(variants);
        return variants;
    }

    private void ensureSkusUnusedInDb(Set<String> skus, String existingProductId) {
        if (skus.size() == 1) {
            String singleSku = skus.iterator().next();
            boolean existsInDb = existingProductId == null
                    ? productRepository.existsByVariantsSku(singleSku)
                    : productRepository.existsByVariantsSkuAndIdNot(singleSku, existingProductId);
            if (existsInDb) {
                throw new AppException(
                        "DUPLICATE_SKU",
                        "SKU '" + singleSku + "' is already assigned to another product.",
                        HttpStatus.CONFLICT
                );
            }
            return;
        }
        List<ProductDocument> conflictingDocs = existingProductId == null
                ? productRepository.findByVariantsSkuIn(skus)
                : productRepository.findByVariantsSkuInAndIdNot(skus, existingProductId);
        for (ProductDocument doc : conflictingDocs) {
            if (doc.getVariants() == null) {
                continue;
            }
            for (ProductVariant v : doc.getVariants()) {
                if (v.getSku() != null && skus.contains(v.getSku())) {
                    throw new AppException(
                            "DUPLICATE_SKU",
                            "SKU '" + v.getSku() + "' is already assigned to another product.",
                            HttpStatus.CONFLICT
                    );
                }
            }
        }
    }

    private void ensureSingleDefaultVariant(List<ProductVariant> variants) {
        String chosenId = variants.stream()
                .filter(v -> v.isDefaultVariant() && v.isActive())
                .map(ProductVariant::getId)
                .findFirst()
                .or(() -> variants.stream().filter(ProductVariant::isActive).map(ProductVariant::getId).findFirst())
                .orElse(variants.get(0).getId());
        for (ProductVariant v : variants) {
            v.setDefaultVariant(Objects.equals(v.getId(), chosenId));
        }
    }

    private SpecSnapshot validateSpecsForStatus(
            CategoryDocument category,
            Map<String, CategoryDocument> ancestorsById,
            Map<String, Object> rawSpecs,
            ProductStatus status
    ) {
        Map<String, Object> cleanSpecs = boundSpecsPayload(rawSpecs);
        Optional<CatalogCategoryService.ResolvedSpecTemplate> resolvedOpt =
                categoryService.resolveEffectiveTemplateForCategory(category, ancestorsById);

        if (resolvedOpt.isEmpty()) {
            return new SpecSnapshot(null, null, cleanSpecs);
        }

        CatalogCategoryService.ResolvedSpecTemplate resolved = resolvedOpt.get();
        SpecTemplateDocument template = resolved.template();
        boolean published = status == ProductStatus.PUBLISHED;
        SpecValidationResultDto result = specValidationService.validateSpecs(
                template,
                category.getSlug(),
                resolved.inheritedFromCategorySlug(),
                cleanSpecs,
                published,
                published
        );

        if (!result.valid()) {
            String msg = result.fieldErrors().entrySet().stream()
                    .map(e -> e.getKey() + ": " + e.getValue())
                    .collect(Collectors.joining("; "));
            throw new AppException("INVALID_PRODUCT_SPECS", msg, HttpStatus.BAD_REQUEST);
        }
        return new SpecSnapshot(template.getId(), template.getSchemaVersion(), cleanSpecs);
    }

    private Map<String, Object> boundSpecsPayload(Map<String, Object> rawSpecs) {
        if (rawSpecs == null || rawSpecs.isEmpty()) {
            return new LinkedHashMap<>();
        }
        if (rawSpecs.size() > 60) {
            throw new AppException("INVALID_PRODUCT_SPECS", "Specifications map must not exceed 60 entries.", HttpStatus.BAD_REQUEST);
        }
        Map<String, Object> bounded = new LinkedHashMap<>(rawSpecs.size());
        for (Map.Entry<String, Object> entry : rawSpecs.entrySet()) {
            String key = CatalogValidationSupport.cleanOptionalText(entry.getKey());
            if (key == null || key.length() > 64) {
                throw new AppException("INVALID_PRODUCT_SPECS", "Spec key must be between 1 and 64 characters.", HttpStatus.BAD_REQUEST);
            }
            Object val = entry.getValue();
            if (val == null || val instanceof Boolean || val instanceof Number) {
                bounded.put(key, val);
            } else if (val instanceof String s) {
                if (s.length() > 500) {
                    throw new AppException("INVALID_PRODUCT_SPECS", "Spec value for '" + key + "' exceeds 500 characters.", HttpStatus.BAD_REQUEST);
                }
                bounded.put(key, s);
            } else if (val instanceof Iterable<?> iterable) {
                List<Object> list = new ArrayList<>();
                for (Object item : iterable) {
                    if (list.size() >= 30) {
                        throw new AppException("INVALID_PRODUCT_SPECS", "Spec list '" + key + "' exceeds 30 entries.", HttpStatus.BAD_REQUEST);
                    }
                    if (item instanceof String str && str.length() <= 120) {
                        list.add(str);
                    } else if (item instanceof Number || item instanceof Boolean) {
                        list.add(item);
                    } else {
                        throw new AppException("INVALID_PRODUCT_SPECS", "Spec list '" + key + "' contains an invalid item.", HttpStatus.BAD_REQUEST);
                    }
                }
                bounded.put(key, list);
            } else {
                throw new AppException("INVALID_PRODUCT_SPECS", "Spec '" + key + "' has an unsupported value type.", HttpStatus.BAD_REQUEST);
            }
        }
        return bounded;
    }

    private List<ProductKeyFeatureGroup> normalizeKeyFeatures(List<ProductKeyFeatureGroup> rawGroups) {
        if (rawGroups == null || rawGroups.isEmpty()) {
            return new ArrayList<>();
        }
        List<ProductKeyFeatureGroup> normalized = new ArrayList<>(rawGroups.size());
        for (ProductKeyFeatureGroup group : rawGroups) {
            if (group == null) {
                continue;
            }
            String titleEn = CatalogValidationSupport.cleanOptionalText(group.getTitleEn());
            String titleAr = CatalogValidationSupport.cleanOptionalText(group.getTitleAr());
            List<String> bulletsEn = cleanBulletList(group.getBulletsEn());
            List<String> bulletsAr = cleanBulletList(group.getBulletsAr());
            if (titleEn == null && titleAr == null && bulletsEn.isEmpty() && bulletsAr.isEmpty()) {
                continue;
            }
            normalized.add(ProductKeyFeatureGroup.builder()
                    .titleEn(titleEn)
                    .titleAr(titleAr)
                    .bulletsEn(bulletsEn)
                    .bulletsAr(bulletsAr)
                    .build());
        }
        return normalized;
    }

    private List<String> cleanBulletList(List<String> rawBullets) {
        if (rawBullets == null || rawBullets.isEmpty()) {
            return new ArrayList<>();
        }
        List<String> cleaned = new ArrayList<>(rawBullets.size());
        for (String bullet : rawBullets) {
            String trimmed = CatalogValidationSupport.cleanOptionalText(bullet);
            if (trimmed != null) {
                cleaned.add(trimmed);
            }
        }
        return cleaned;
    }

    private ProductWarranty normalizeWarranty(ProductWarrantyRequest req) {
        if (req == null) {
            return null;
        }
        return ProductWarranty.builder()
                .durationMonths(req.durationMonths())
                .type(req.type())
                .providerEn(req.providerEn().trim())
                .providerAr(req.providerAr().trim())
                .notesEn(CatalogValidationSupport.cleanOptionalText(req.notesEn()))
                .notesAr(CatalogValidationSupport.cleanOptionalText(req.notesAr()))
                .build();
    }

    public static PriceSummary summarizePricingAndStock(List<ProductVariant> variants) {
        List<ProductVariant> pool = variants.stream().filter(ProductVariant::isActive).toList();
        if (pool.isEmpty()) {
            pool = variants;
        }
        BigDecimal min = pool.stream().map(ProductVariant::getPrice).min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        BigDecimal max = pool.stream().map(ProductVariant::getPrice).max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        boolean hasDiscount = pool.stream().anyMatch(v ->
                v.getCompareAtPrice() != null && v.getCompareAtPrice().compareTo(v.getPrice()) > 0
        );
        boolean inStock = pool.stream().anyMatch(v -> v.isActive() && v.getStockQuantity() > 0);
        return new PriceSummary(min, max, hasDiscount, inStock);
    }

    private String normalizeAndValidateSku(String rawSku) {
        if (rawSku == null || rawSku.isBlank()) {
            throw new AppException("INVALID_SKU", "SKU is required.", HttpStatus.BAD_REQUEST);
        }
        String normalized = rawSku.trim().toUpperCase(Locale.ROOT);
        if (!SKU_PATTERN.matcher(normalized).matches()) {
            throw new AppException(
                    "INVALID_SKU",
                    "SKU '" + normalized + "' must start with alphanumeric and use A-Z, 0-9, '.', '_', or '-' only.",
                    HttpStatus.BAD_REQUEST
            );
        }
        return normalized;
    }

    private void ensureSlugAvailable(String slug, String selfId) {
        productRepository.findBySlug(slug).ifPresent(existing -> {
            if (!existing.getId().equals(selfId)) {
                throw new AppException("SLUG_IN_USE", "Product slug '" + slug + "' already exists.", HttpStatus.CONFLICT);
            }
        });
        productRepository.findByPreviousSlugsContaining(slug).ifPresent(existing -> {
            if (!existing.getId().equals(selfId)) {
                throw new AppException(
                        "SLUG_IN_USE",
                        "Product slug '" + slug + "' is reserved as a historical slug.",
                        HttpStatus.CONFLICT
                );
            }
        });
    }

    private CategoryDocument requireCategory(String categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new AppException("CATEGORY_NOT_FOUND", "Category not found.", HttpStatus.NOT_FOUND));
    }

    private BrandDocument requireBrand(String brandId) {
        return brandRepository.findById(brandId)
                .orElseThrow(() -> new AppException("BRAND_NOT_FOUND", "Brand not found.", HttpStatus.NOT_FOUND));
    }

    public static List<String> buildCategoryPathIds(CategoryDocument category) {
        List<String> path = new ArrayList<>();
        if (category.getAncestors() != null) {
            path.addAll(category.getAncestors());
        }
        path.add(category.getId());
        return path;
    }

    private boolean isCategoryHierarchyActive(CategoryDocument category) {
        if (category == null || !category.isActive()) {
            return false;
        }
        Map<String, CategoryDocument> ancestorsById = categoryService.loadAncestorsMap(category);
        return isCategoryHierarchyActive(category, ancestorsById);
    }

    private boolean isCategoryHierarchyActive(CategoryDocument category, Map<String, CategoryDocument> byId) {
        if (category == null || !category.isActive()) {
            return false;
        }
        if (category.getAncestors() != null) {
            for (String ancId : category.getAncestors()) {
                CategoryDocument anc = byId.get(ancId);
                if (anc == null || !anc.isActive()) {
                    return false;
                }
            }
        }
        return true;
    }

    public void refreshAffectedProductCounts(Set<String> categoryIds, Set<String> brandIds) {
        Set<String> lineageIds = new LinkedHashSet<>();
        for (String catId : categoryIds) {
            if (catId == null || catId.isBlank()) {
                continue;
            }
            lineageIds.add(catId);
            categoryRepository.findById(catId).ifPresent(cat -> {
                if (cat.getAncestors() != null) {
                    lineageIds.addAll(cat.getAncestors());
                }
            });
        }
        recomputeCategoryAndBrandCounts(productRepository, mongoTemplate, lineageIds, brandIds);
    }

    public static void recomputeCategoryAndBrandCounts(
            ProductRepository productRepository,
            MongoTemplate mongoTemplate,
            Set<String> categoryIds,
            Set<String> brandIds
    ) {
        for (String targetCatId : categoryIds) {
            if (targetCatId == null || targetCatId.isBlank()) {
                continue;
            }
            long count = productRepository.countByCategoryPathIdsContainingAndStatus(targetCatId, ProductStatus.PUBLISHED);
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id").is(targetCatId)),
                    new Update().set("productCount", count),
                    CategoryDocument.class
            );
        }
        for (String brandId : brandIds) {
            if (brandId == null || brandId.isBlank()) {
                continue;
            }
            long count = productRepository.countByBrandIdAndStatus(brandId, ProductStatus.PUBLISHED);
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id").is(brandId)),
                    new Update().set("productCount", count),
                    BrandDocument.class
            );
        }
    }

    private Set<String> extractMediaKeys(ProductDocument doc) {
        Set<String> keys = new HashSet<>();
        if (doc.getGallery() != null) {
            doc.getGallery().forEach(item -> {
                if (item.getObjectKey() != null && !item.getObjectKey().isBlank()) {
                    keys.add(item.getObjectKey());
                }
            });
        }
        return keys;
    }

    private void cleanupUnreferencedUploadKeys(Set<String> candidateKeys) {
        if (candidateKeys.isEmpty()) {
            return;
        }
        Set<String> uploadKeys = candidateKeys.stream()
                .filter(k -> k != null && k.startsWith("products/uploads/"))
                .collect(Collectors.toSet());
        if (uploadKeys.isEmpty()) {
            return;
        }
        Set<String> stillReferenced = referencedMediaKeyProvider.findReferencedMediaKeysIn(uploadKeys);
        for (String key : uploadKeys) {
            if (!stillReferenced.contains(key)) {
                mediaStorageService.deleteObjectQuietly(key);
            }
        }
    }

    private String resolvePrimaryImageUrl(ProductDocument doc) {
        if (doc.getGallery() == null || doc.getGallery().isEmpty()) {
            return null;
        }
        ProductMediaItem item = doc.getGallery().stream()
                .filter(ProductMediaItem::isPrimary)
                .findFirst()
                .orElse(doc.getGallery().get(0));
        if (item.getObjectKey() != null && !item.getObjectKey().isBlank()) {
            return mediaStorageService.buildPublicUrl(item.getObjectKey());
        }
        return item.getUrl();
    }

    private Integer computeDiscountPercent(BigDecimal price, BigDecimal compareAtPrice) {
        if (price == null || compareAtPrice == null || compareAtPrice.compareTo(price) <= 0) {
            return null;
        }
        BigDecimal savings = compareAtPrice.subtract(price);
        return savings.multiply(BigDecimal.valueOf(100))
                .divide(compareAtPrice, 0, RoundingMode.HALF_UP)
                .intValue();
    }

    private String normalizeOptionalSlugParam(String raw) {
        String clean = CatalogValidationSupport.cleanOptionalText(raw);
        if (clean == null || "all".equalsIgnoreCase(clean)) {
            return null;
        }
        return CatalogValidationSupport.normalizeSlug(clean);
    }

    private String normalizeSortKey(String rawSort) {
        if (rawSort == null) {
            return "featured";
        }
        return switch (rawSort.trim().toLowerCase(Locale.ROOT)) {
            case "newest", "price_asc", "price_desc", "rating_desc" -> rawSort.trim().toLowerCase(Locale.ROOT);
            default -> "featured";
        };
    }

    private Sort resolveSort(String sortKey) {
        return switch (sortKey) {
            case "newest" -> Sort.by(Sort.Direction.DESC, "createdAt");
            case "price_asc" -> Sort.by(Sort.Order.asc("minPrice"), Sort.Order.desc("featured"));
            case "price_desc" -> Sort.by(Sort.Order.desc("minPrice"), Sort.Order.desc("featured"));
            case "rating_desc" -> Sort.by(Sort.Order.desc("ratingSummary.averageRating"), Sort.Order.desc("ratingSummary.reviewCount"));
            default -> Sort.by(Sort.Order.desc("featured"), Sort.Order.desc("createdAt"));
        };
    }

    private Map<String, CategoryDocument> loadCategoryMapByIds(Set<String> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<String, CategoryDocument> map = new HashMap<>();
        categoryRepository.findAllByIdIn(List.copyOf(ids)).forEach(c -> map.put(c.getId(), c));
        return map;
    }

    private Map<String, BrandDocument> loadBrandMapByIds(Set<String> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<String, BrandDocument> map = new HashMap<>();
        brandRepository.findAllById(ids).forEach(b -> map.put(b.getId(), b));
        return map;
    }

    private String fallbackText(String primary, String secondary) {
        return (primary != null && !primary.isBlank()) ? primary : secondary;
    }

    public record PriceSummary(BigDecimal minPrice, BigDecimal maxPrice, boolean hasDiscount, boolean inStock) {
    }

    private record PublishedProductBundle(
            ProductDocument product,
            BrandDocument brand,
            CategoryDocument category,
            Map<String, CategoryDocument> ancestorsById
    ) {
    }

    private record SpecSnapshot(String templateId, Integer templateVersion, Map<String, Object> specs) {
    }
}
