package com.zyntro.api.catalog.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.dto.AdminCategoryDto;
import com.zyntro.api.catalog.dto.BrandDto;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.catalog.dto.CategoryDetailDto;
import com.zyntro.api.catalog.dto.CategoryMoveRequest;
import com.zyntro.api.catalog.dto.CategoryRequest;
import com.zyntro.api.catalog.dto.CategoryTreeNodeDto;
import com.zyntro.api.catalog.dto.SpecTemplateDto;
import com.zyntro.api.catalog.dto.SpecValidationRequest;
import com.zyntro.api.catalog.dto.SpecValidationResultDto;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.search.sync.SearchSyncEvents.CategorySearchSyncEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class CatalogCategoryService {

    private static final int MAX_DEPTH = 3;

    private final CategoryRepository categoryRepository;
    private final SpecTemplateRepository specTemplateRepository;
    private final CatalogBrandService brandService;
    private final SpecValidationService specValidationService;
    private final CatalogCacheService cacheService;
    private final CatalogProductUsageChecker productUsageChecker;
    private final ApplicationEventPublisher eventPublisher;

    public CatalogCategoryService(
            CategoryRepository categoryRepository,
            SpecTemplateRepository specTemplateRepository,
            CatalogBrandService brandService,
            SpecValidationService specValidationService,
            CatalogCacheService cacheService,
            CatalogProductUsageChecker productUsageChecker
    ) {
        this(
                categoryRepository,
                specTemplateRepository,
                brandService,
                specValidationService,
                cacheService,
                productUsageChecker,
                null
        );
    }

    @Autowired
    public CatalogCategoryService(
            CategoryRepository categoryRepository,
            SpecTemplateRepository specTemplateRepository,
            CatalogBrandService brandService,
            SpecValidationService specValidationService,
            CatalogCacheService cacheService,
            CatalogProductUsageChecker productUsageChecker,
            @Autowired(required = false) ApplicationEventPublisher eventPublisher
    ) {
        this.categoryRepository = categoryRepository;
        this.specTemplateRepository = specTemplateRepository;
        this.brandService = brandService;
        this.specValidationService = specValidationService;
        this.cacheService = cacheService;
        this.productUsageChecker = productUsageChecker;
        this.eventPublisher = eventPublisher;
    }

    public List<CategoryTreeNodeDto> getCategoryTree(String rawLocale) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);
        return cacheService.getOrLoad(
                "tree:" + locale,
                new TypeReference<List<CategoryTreeNodeDto>>() {},
                () -> buildActiveTree(arabic)
        );
    }

    public CategoryDetailDto getCategoryDetail(String rawSlug, String rawLocale) {
        String slug = CatalogValidationSupport.normalizeSlug(rawSlug);
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);

        return cacheService.getOrLoad(
                "cat:" + slug + ":" + locale,
                new TypeReference<CategoryDetailDto>() {},
                () -> loadCategoryDetail(slug, arabic)
        );
    }

    public List<AdminCategoryDto> listAllAdmin() {
        return categoryRepository.findAllByOrderByLevelAscSortOrderAscNameEnAsc().stream()
                .map(AdminCategoryDto::from)
                .toList();
    }

    public AdminCategoryDto createCategory(CategoryRequest request) {
        String slug = CatalogValidationSupport.normalizeSlug(request.slug());
        ensureSlugAvailable(slug, null);

        String parentId = CatalogValidationSupport.cleanOptionalText(request.parentId());
        String templateId = validateOptionalTemplateId(request.specTemplateId());

        int level = 1;
        List<String> ancestors = List.of();
        if (parentId != null) {
            CategoryDocument parent = categoryRepository.findById(parentId)
                    .orElseThrow(() -> new AppException(
                            "PARENT_CATEGORY_NOT_FOUND",
                            "Parent category does not exist.",
                            HttpStatus.NOT_FOUND
                    ));
            if (parent.getLevel() >= MAX_DEPTH) {
                throw new AppException(
                        "MAX_DEPTH_EXCEEDED",
                        "Catalog category tree supports at most " + MAX_DEPTH + " levels.",
                        HttpStatus.BAD_REQUEST
                );
            }
            level = parent.getLevel() + 1;
            ancestors = new ArrayList<>(parent.getAncestors());
            ancestors.add(parent.getId());
        }

        Instant now = Instant.now();
        CategoryDocument doc = CategoryDocument.builder()
                .id(UUID.randomUUID().toString())
                .slug(slug)
                .previousSlugs(new ArrayList<>())
                .parentId(parentId)
                .ancestors(ancestors)
                .level(level)
                .nameEn(request.nameEn().trim())
                .nameAr(request.nameAr().trim())
                .descriptionEn(CatalogValidationSupport.cleanOptionalText(request.descriptionEn()))
                .descriptionAr(CatalogValidationSupport.cleanOptionalText(request.descriptionAr()))
                .iconKey(request.iconKey().trim())
                .imageUrl(CatalogValidationSupport.cleanOptionalText(request.imageUrl()))
                .specTemplateId(templateId)
                .productCount(0)
                .sortOrder(request.sortOrder())
                .active(request.active())
                .createdAt(now)
                .updatedAt(now)
                .build();

        CategoryDocument saved = categoryRepository.save(doc);
        cacheService.evictAll();
        return AdminCategoryDto.from(saved);
    }

    public AdminCategoryDto updateCategory(String id, CategoryRequest request) {
        CategoryDocument existing = categoryRepository.findById(id)
                .orElseThrow(() -> new AppException("CATEGORY_NOT_FOUND", "Category not found.", HttpStatus.NOT_FOUND));

        CatalogValidationSupport.verifyOptimisticVersion(request.version(), existing.getVersion());

        String nextSlug = CatalogValidationSupport.normalizeSlug(request.slug());
        if (!nextSlug.equals(existing.getSlug())) {
            ensureSlugAvailable(nextSlug, existing.getId());
            existing.setPreviousSlugs(CatalogValidationSupport.appendPreviousSlug(
                    existing.getPreviousSlugs(), existing.getSlug(), nextSlug, 10
            ));
            existing.setSlug(nextSlug);
        }

        String templateId = validateOptionalTemplateId(request.specTemplateId());
        existing.setNameEn(request.nameEn().trim());
        existing.setNameAr(request.nameAr().trim());
        existing.setDescriptionEn(CatalogValidationSupport.cleanOptionalText(request.descriptionEn()));
        existing.setDescriptionAr(CatalogValidationSupport.cleanOptionalText(request.descriptionAr()));
        existing.setIconKey(request.iconKey().trim());
        existing.setImageUrl(CatalogValidationSupport.cleanOptionalText(request.imageUrl()));
        existing.setSpecTemplateId(templateId);
        existing.setSortOrder(request.sortOrder());
        existing.setActive(request.active());
        existing.setUpdatedAt(Instant.now());

        List<CategoryDocument> movedDescendants = List.of();
        Set<String> affectedAncestorIds = new LinkedHashSet<>();
        boolean reparented = false;
        String nextParentId = CatalogValidationSupport.cleanOptionalText(request.parentId());
        if (!Objects.equals(nextParentId, existing.getParentId())) {
            reparented = true;
            if (existing.getAncestors() != null) {
                affectedAncestorIds.addAll(existing.getAncestors());
            }
            movedDescendants = reparentNode(existing, nextParentId);
            if (existing.getAncestors() != null) {
                affectedAncestorIds.addAll(existing.getAncestors());
            }
        }

        return saveWithDescendantsAndEvict(existing, movedDescendants, reparented, affectedAncestorIds);
    }

    public AdminCategoryDto moveCategory(String id, CategoryMoveRequest request) {
        CategoryDocument node = categoryRepository.findById(id)
                .orElseThrow(() -> new AppException("CATEGORY_NOT_FOUND", "Category not found.", HttpStatus.NOT_FOUND));

        CatalogValidationSupport.verifyOptimisticVersion(request.version(), node.getVersion());

        String nextParentId = CatalogValidationSupport.cleanOptionalText(request.newParentId());
        List<CategoryDocument> movedDescendants = List.of();
        Set<String> affectedAncestorIds = new LinkedHashSet<>();
        boolean reparented = false;
        if (!Objects.equals(nextParentId, node.getParentId())) {
            reparented = true;
            if (node.getAncestors() != null) {
                affectedAncestorIds.addAll(node.getAncestors());
            }
            movedDescendants = reparentNode(node, nextParentId);
            if (node.getAncestors() != null) {
                affectedAncestorIds.addAll(node.getAncestors());
            }
        }
        if (request.sortOrder() != null) {
            node.setSortOrder(request.sortOrder());
        }
        node.setUpdatedAt(Instant.now());

        return saveWithDescendantsAndEvict(node, movedDescendants, reparented, affectedAncestorIds);
    }

    private AdminCategoryDto saveWithDescendantsAndEvict(
            CategoryDocument node,
            List<CategoryDocument> movedDescendants,
            boolean reparented,
            Set<String> affectedAncestorIds
    ) {
        CategoryDocument saved;
        if (movedDescendants.isEmpty()) {
            saved = categoryRepository.save(node);
        } else {
            List<CategoryDocument> batch = new ArrayList<>(movedDescendants.size() + 1);
            batch.add(node);
            batch.addAll(movedDescendants);
            List<CategoryDocument> savedAll = categoryRepository.saveAll(batch);
            saved = savedAll.stream()
                    .filter(doc -> node.getId().equals(doc.getId()))
                    .findFirst()
                    .orElse(node);
        }
        if (reparented) {
            productUsageChecker.onCategoryReparented(saved.getId(), affectedAncestorIds);
        }
        cacheService.evictAll();
        publishCategorySearchSyncEvent(saved.getId());
        return AdminCategoryDto.from(saved);
    }

    public AdminCategoryDto setActive(String id, boolean active, boolean cascade, Long version) {
        CategoryDocument node = categoryRepository.findById(id)
                .orElseThrow(() -> new AppException("CATEGORY_NOT_FOUND", "Category not found.", HttpStatus.NOT_FOUND));

        CatalogValidationSupport.verifyOptimisticVersion(version, node.getVersion());

        Instant now = Instant.now();
        node.setActive(active);
        node.setUpdatedAt(now);
        CategoryDocument saved = categoryRepository.save(node);

        if (!active && cascade) {
            List<CategoryDocument> descendants = categoryRepository.findAllByAncestorsContaining(id);
            if (!descendants.isEmpty()) {
                for (CategoryDocument desc : descendants) {
                    desc.setActive(false);
                    desc.setUpdatedAt(now);
                }
                categoryRepository.saveAll(descendants);
            }
        }

        cacheService.evictAll();
        publishCategorySearchSyncEvent(saved.getId());
        return AdminCategoryDto.from(saved);
    }

    private void publishCategorySearchSyncEvent(String categoryId) {
        if (eventPublisher != null && categoryId != null) {
            eventPublisher.publishEvent(new CategorySearchSyncEvent(categoryId));
        }
    }

    public void deleteCategory(String id) {
        CategoryDocument existing = categoryRepository.findById(id)
                .orElseThrow(() -> new AppException("CATEGORY_NOT_FOUND", "Category not found.", HttpStatus.NOT_FOUND));

        if (categoryRepository.existsByParentId(id)) {
            throw new AppException(
                    "CATEGORY_HAS_CHILDREN",
                    "Cannot delete category while subcategories depend on it. Move or delete child categories first.",
                    HttpStatus.CONFLICT
            );
        }
        if (existing.getProductCount() > 0 || productUsageChecker.hasProductsInCategory(id)) {
            throw new AppException(
                    "CATEGORY_HAS_PRODUCTS",
                    "Cannot delete category with active products. Reassign products or deactivate the category instead.",
                    HttpStatus.CONFLICT
            );
        }

        categoryRepository.delete(existing);
        cacheService.evictAll();
    }

    public SpecValidationResultDto validateCategorySpecs(String id, SpecValidationRequest request) {
        CategoryDocument category = categoryRepository.findById(id)
                .orElseThrow(() -> new AppException("CATEGORY_NOT_FOUND", "Category not found.", HttpStatus.NOT_FOUND));

        Map<String, CategoryDocument> ancestorsById = loadAncestorsMap(category);
        ResolvedSpecTemplate resolved = resolveEffectiveTemplateForCategory(category, ancestorsById)
                .orElseThrow(() -> new AppException(
                        "NO_SPEC_TEMPLATE",
                        "Category '" + category.getSlug() + "' and its ancestors have no active spec template.",
                        HttpStatus.BAD_REQUEST
                ));

        boolean strict = request.strict() == null || request.strict();
        return specValidationService.validateSpecs(
                resolved.template(),
                category.getSlug(),
                resolved.inheritedFromCategorySlug(),
                request.specs(),
                strict
        );
    }

    private CategoryDetailDto loadCategoryDetail(String slug, boolean arabic) {
        CategoryDocument category = categoryRepository.findBySlug(slug)
                .or(() -> categoryRepository.findByPreviousSlugsContaining(slug))
                .orElseThrow(() -> new AppException("CATEGORY_NOT_FOUND", "Category not found.", HttpStatus.NOT_FOUND));

        if (!category.isActive()) {
            throw new AppException("CATEGORY_NOT_FOUND", "Category not found.", HttpStatus.NOT_FOUND);
        }

        Map<String, CategoryDocument> ancestorsById = loadAncestorsMap(category);
        for (String ancestorId : category.getAncestors()) {
            CategoryDocument anc = ancestorsById.get(ancestorId);
            if (anc == null || !anc.isActive()) {
                throw new AppException("CATEGORY_NOT_FOUND", "Category not found.", HttpStatus.NOT_FOUND);
            }
        }

        ResolvedSpecTemplate resolved = resolveEffectiveTemplateForCategory(category, ancestorsById).orElse(null);
        SpecTemplateDto templateDto = resolved == null ? null : SpecTemplateDto.from(resolved.template(), arabic);
        String inheritedFromSlug = resolved == null ? null : resolved.inheritedFromCategorySlug();

        Set<String> lookupBrandSlugs = collectLineageSlugs(category, ancestorsById);
        List<BrandDto> brands = brandService.getActiveBrandsForLineageSlugs(
                lookupBrandSlugs, arabic ? "ar" : "en"
        );

        List<CategoryDocument> descendants = categoryRepository
                .findAllByAncestorsContainingAndActiveTrueOrderBySortOrderAscNameEnAsc(category.getId());
        Map<String, List<CategoryDocument>> childrenByParent = groupByParent(descendants);
        List<CategoryTreeNodeDto> childDtos = childrenByParent.getOrDefault(category.getId(), List.of()).stream()
                .map(child -> toTreeDto(child, arabic, childrenByParent))
                .toList();

        return new CategoryDetailDto(
                category.getId(),
                slug,
                category.getSlug(),
                category.getParentId(),
                category.getLevel(),
                arabic ? category.getNameAr() : category.getNameEn(),
                arabic ? category.getDescriptionAr() : category.getDescriptionEn(),
                category.getIconKey(),
                category.getImageUrl(),
                category.getProductCount(),
                templateDto,
                inheritedFromSlug,
                brands,
                childDtos
        );
    }

    private List<CategoryTreeNodeDto> buildActiveTree(boolean arabic) {
        List<CategoryDocument> activeNodes = categoryRepository.findAllByActiveTrueOrderBySortOrderAscNameEnAsc();
        Map<String, List<CategoryDocument>> childrenByParent = groupByParent(activeNodes);
        return childrenByParent.getOrDefault(null, List.of()).stream()
                .map(root -> toTreeDto(root, arabic, childrenByParent))
                .toList();
    }

    private Map<String, List<CategoryDocument>> groupByParent(List<CategoryDocument> nodes) {
        Map<String, List<CategoryDocument>> grouped = new HashMap<>();
        for (CategoryDocument node : nodes) {
            grouped.computeIfAbsent(node.getParentId(), k -> new ArrayList<>()).add(node);
        }
        return grouped;
    }

    private CategoryTreeNodeDto toTreeDto(
            CategoryDocument node,
            boolean arabic,
            Map<String, List<CategoryDocument>> childrenByParent
    ) {
        List<CategoryTreeNodeDto> children = childrenByParent.getOrDefault(node.getId(), List.of()).stream()
                .map(child -> toTreeDto(child, arabic, childrenByParent))
                .toList();
        return CategoryTreeNodeDto.from(node, arabic, children);
    }

    private List<CategoryDocument> reparentNode(CategoryDocument node, String newParentId) {
        if (node.getId().equals(newParentId)) {
            throw new AppException("CATEGORY_CYCLE", "A category cannot be its own parent.", HttpStatus.BAD_REQUEST);
        }

        List<CategoryDocument> descendants = categoryRepository.findAllByAncestorsContaining(node.getId());
        for (CategoryDocument desc : descendants) {
            if (desc.getId().equals(newParentId)) {
                throw new AppException(
                        "CATEGORY_CYCLE",
                        "Cannot move a category under one of its descendants.",
                        HttpStatus.BAD_REQUEST
                );
            }
        }

        int newLevel = 1;
        List<String> newAncestors = new ArrayList<>();
        if (newParentId != null) {
            CategoryDocument newParent = categoryRepository.findById(newParentId)
                    .orElseThrow(() -> new AppException(
                            "PARENT_CATEGORY_NOT_FOUND",
                            "Parent category does not exist.",
                            HttpStatus.NOT_FOUND
                    ));
            newLevel = newParent.getLevel() + 1;
            newAncestors.addAll(newParent.getAncestors());
            newAncestors.add(newParent.getId());
        }

        int maxDescendantOffset = descendants.stream()
                .mapToInt(d -> Math.max(0, d.getLevel() - node.getLevel()))
                .max()
                .orElse(0);
        if (newLevel + maxDescendantOffset > MAX_DEPTH) {
            throw new AppException(
                    "MAX_DEPTH_EXCEEDED",
                    "Moving this subtree would exceed the maximum tree depth of " + MAX_DEPTH + ".",
                    HttpStatus.BAD_REQUEST
            );
        }

        int oldPrefixLength = node.getAncestors().size() + 1;
        node.setParentId(newParentId);
        node.setAncestors(newAncestors);
        node.setLevel(newLevel);

        Instant now = Instant.now();
        for (CategoryDocument desc : descendants) {
            List<String> currentAncestors = desc.getAncestors();
            List<String> updatedAncestors = new ArrayList<>(newAncestors);
            updatedAncestors.add(node.getId());
            if (currentAncestors.size() > oldPrefixLength) {
                updatedAncestors.addAll(currentAncestors.subList(oldPrefixLength, currentAncestors.size()));
            }
            desc.setAncestors(updatedAncestors);
            desc.setLevel(updatedAncestors.size() + 1);
            desc.setUpdatedAt(now);
        }
        return descendants;
    }

    private void ensureSlugAvailable(String slug, String selfId) {
        categoryRepository.findBySlug(slug).ifPresent(existing -> {
            if (!existing.getId().equals(selfId)) {
                throw new AppException("SLUG_IN_USE", "Category slug '" + slug + "' already exists.", HttpStatus.CONFLICT);
            }
        });
        categoryRepository.findByPreviousSlugsContaining(slug).ifPresent(existing -> {
            if (!existing.getId().equals(selfId)) {
                throw new AppException(
                        "SLUG_IN_USE",
                        "Category slug '" + slug + "' is already reserved as a historical slug.",
                        HttpStatus.CONFLICT
                );
            }
        });
    }

    private String validateOptionalTemplateId(String rawTemplateId) {
        String clean = CatalogValidationSupport.cleanOptionalText(rawTemplateId);
        if (clean != null && !specTemplateRepository.existsById(clean)) {
            throw new AppException("SPEC_TEMPLATE_NOT_FOUND", "Referenced spec template does not exist.", HttpStatus.NOT_FOUND);
        }
        return clean;
    }

    public Map<String, CategoryDocument> loadAncestorsMap(CategoryDocument category) {
        if (category.getAncestors() == null || category.getAncestors().isEmpty()) {
            return Map.of();
        }
        Map<String, CategoryDocument> byId = new HashMap<>();
        for (CategoryDocument anc : categoryRepository.findAllByIdIn(category.getAncestors())) {
            byId.put(anc.getId(), anc);
        }
        return byId;
    }

    public Optional<ResolvedSpecTemplate> resolveEffectiveTemplateForCategory(
            CategoryDocument category,
            Map<String, CategoryDocument> ancestorsById
    ) {
        if (category.getSpecTemplateId() != null && !category.getSpecTemplateId().isBlank()) {
            SpecTemplateDocument own = specTemplateRepository.findById(category.getSpecTemplateId())
                    .filter(SpecTemplateDocument::isActive)
                    .orElse(null);
            if (own != null) {
                return Optional.of(new ResolvedSpecTemplate(own, null));
            }
        }

        List<String> ancestors = category.getAncestors();
        if (ancestors != null) {
            for (int i = ancestors.size() - 1; i >= 0; i--) {
                CategoryDocument anc = ancestorsById.get(ancestors.get(i));
                if (anc != null && anc.isActive() && anc.getSpecTemplateId() != null && !anc.getSpecTemplateId().isBlank()) {
                    SpecTemplateDocument ancTemplate = specTemplateRepository.findById(anc.getSpecTemplateId())
                            .filter(SpecTemplateDocument::isActive)
                            .orElse(null);
                    if (ancTemplate != null) {
                        return Optional.of(new ResolvedSpecTemplate(ancTemplate, anc.getSlug()));
                    }
                }
            }
        }
        return Optional.empty();
    }

    public record ResolvedSpecTemplate(SpecTemplateDocument template, String inheritedFromCategorySlug) {
    }

    private Set<String> collectLineageSlugs(CategoryDocument category, Map<String, CategoryDocument> ancestorsById) {
        Set<String> slugs = new LinkedHashSet<>();
        slugs.add(category.getSlug());
        if (category.getAncestors() != null) {
            for (String ancId : category.getAncestors()) {
                CategoryDocument anc = ancestorsById.get(ancId);
                if (anc != null) {
                    slugs.add(anc.getSlug());
                }
            }
        }
        return slugs;
    }
}
