package com.zyntro.api.catalog.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.dto.AdminSpecTemplateDto;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.catalog.dto.SpecTemplateDto;
import com.zyntro.api.catalog.dto.SpecTemplateRequest;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.search.sync.SearchSyncEvents.SpecTemplateSearchSyncEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class SpecTemplateService {

    private final SpecTemplateRepository specTemplateRepository;
    private final CategoryRepository categoryRepository;
    private final SpecValidationService specValidationService;
    private final CatalogCacheService cacheService;
    private final ApplicationEventPublisher eventPublisher;

    public SpecTemplateService(
            SpecTemplateRepository specTemplateRepository,
            CategoryRepository categoryRepository,
            SpecValidationService specValidationService,
            CatalogCacheService cacheService
    ) {
        this(specTemplateRepository, categoryRepository, specValidationService, cacheService, null);
    }

    @Autowired
    public SpecTemplateService(
            SpecTemplateRepository specTemplateRepository,
            CategoryRepository categoryRepository,
            SpecValidationService specValidationService,
            CatalogCacheService cacheService,
            @Autowired(required = false) ApplicationEventPublisher eventPublisher
    ) {
        this.specTemplateRepository = specTemplateRepository;
        this.categoryRepository = categoryRepository;
        this.specValidationService = specValidationService;
        this.cacheService = cacheService;
        this.eventPublisher = eventPublisher;
    }

    public List<SpecTemplateDto> getActiveTemplates(String rawLocale) {
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);
        return cacheService.getOrLoad(
                "templates:" + locale,
                new TypeReference<List<SpecTemplateDto>>() {},
                () -> specTemplateRepository.findAllByActiveTrueOrderByNameEnAsc().stream()
                        .map(doc -> SpecTemplateDto.from(doc, arabic))
                        .toList()
        );
    }

    public SpecTemplateDto getActiveTemplateBySlug(String rawSlug, String rawLocale) {
        String slug = CatalogValidationSupport.normalizeSlug(rawSlug);
        String locale = CatalogValidationSupport.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);
        return cacheService.getOrLoad(
                "template:" + slug + ":" + locale,
                new TypeReference<SpecTemplateDto>() {},
                () -> {
                    SpecTemplateDocument doc = specTemplateRepository.findBySlug(slug)
                            .filter(SpecTemplateDocument::isActive)
                            .orElseThrow(() -> new AppException(
                                    "SPEC_TEMPLATE_NOT_FOUND",
                                    "Spec template not found.",
                                    HttpStatus.NOT_FOUND
                            ));
                    return SpecTemplateDto.from(doc, arabic);
                }
        );
    }

    public List<AdminSpecTemplateDto> listAllAdmin() {
        return specTemplateRepository.findAllByOrderByNameEnAsc().stream()
                .map(AdminSpecTemplateDto::from)
                .toList();
    }

    public AdminSpecTemplateDto createTemplate(SpecTemplateRequest request) {
        String slug = CatalogValidationSupport.normalizeSlug(request.slug());
        if (specTemplateRepository.existsBySlug(slug)) {
            throw new AppException("SLUG_IN_USE", "Spec template slug already exists.", HttpStatus.CONFLICT);
        }

        List<SpecFieldDefinition> normalizedFields = specValidationService.validateTemplateDefinition(request.fields());
        Instant now = Instant.now();

        SpecTemplateDocument doc = SpecTemplateDocument.builder()
                .id(UUID.randomUUID().toString())
                .slug(slug)
                .nameEn(request.nameEn().trim())
                .nameAr(request.nameAr().trim())
                .descriptionEn(CatalogValidationSupport.cleanOptionalText(request.descriptionEn()))
                .descriptionAr(CatalogValidationSupport.cleanOptionalText(request.descriptionAr()))
                .schemaVersion(1)
                .active(request.active())
                .fields(normalizedFields)
                .createdAt(now)
                .updatedAt(now)
                .build();

        SpecTemplateDocument saved = specTemplateRepository.save(doc);
        cacheService.evictAll();
        return AdminSpecTemplateDto.from(saved);
    }

    public AdminSpecTemplateDto updateTemplate(String id, SpecTemplateRequest request) {
        SpecTemplateDocument existing = specTemplateRepository.findById(id)
                .orElseThrow(() -> new AppException("SPEC_TEMPLATE_NOT_FOUND", "Spec template not found.", HttpStatus.NOT_FOUND));

        CatalogValidationSupport.verifyOptimisticVersion(request.version(), existing.getVersion());

        String slug = CatalogValidationSupport.normalizeSlug(request.slug());
        if (!slug.equals(existing.getSlug()) && specTemplateRepository.existsBySlug(slug)) {
            throw new AppException("SLUG_IN_USE", "Spec template slug already exists.", HttpStatus.CONFLICT);
        }

        List<SpecFieldDefinition> normalizedFields = specValidationService.validateTemplateDefinition(request.fields());
        boolean inUse = categoryRepository.existsBySpecTemplateId(id);
        if (inUse) {
            if (!request.active()) {
                throw new AppException(
                        "TEMPLATE_IN_USE",
                        "Cannot deactivate spec template while it is assigned to one or more categories.",
                        HttpStatus.CONFLICT
                );
            }
            specValidationService.validateCompatibilityOnInUseUpdate(existing, normalizedFields);
        }

        boolean fieldsModified = specValidationService.fieldsChanged(existing.getFields(), normalizedFields);

        existing.setSlug(slug);
        existing.setNameEn(request.nameEn().trim());
        existing.setNameAr(request.nameAr().trim());
        existing.setDescriptionEn(CatalogValidationSupport.cleanOptionalText(request.descriptionEn()));
        existing.setDescriptionAr(CatalogValidationSupport.cleanOptionalText(request.descriptionAr()));
        existing.setActive(request.active());
        if (fieldsModified) {
            existing.setSchemaVersion(existing.getSchemaVersion() + 1);
            existing.setFields(normalizedFields);
        }
        existing.setUpdatedAt(Instant.now());

        SpecTemplateDocument saved = specTemplateRepository.save(existing);
        cacheService.evictAll();
        if (fieldsModified && eventPublisher != null) {
            eventPublisher.publishEvent(new SpecTemplateSearchSyncEvent(saved.getId()));
        }
        return AdminSpecTemplateDto.from(saved);
    }

    public void deleteTemplate(String id) {
        SpecTemplateDocument existing = specTemplateRepository.findById(id)
                .orElseThrow(() -> new AppException("SPEC_TEMPLATE_NOT_FOUND", "Spec template not found.", HttpStatus.NOT_FOUND));

        if (categoryRepository.existsBySpecTemplateId(id)) {
            throw new AppException(
                    "TEMPLATE_IN_USE",
                    "Cannot delete spec template while it is assigned to one or more categories.",
                    HttpStatus.CONFLICT
            );
        }

        specTemplateRepository.delete(existing);
        cacheService.evictAll();
    }
}
