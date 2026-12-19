package com.zyntro.api.catalog.seed;

import com.zyntro.api.catalog.cache.CatalogCacheService;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.domain.SpecOption;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import com.zyntro.api.search.sync.SearchSyncEvents.CategorySearchSyncEvent;
import com.zyntro.api.storefront.cache.StorefrontCacheService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Idempotently seeds MongoDB spec_templates, 3-level categories, and official brands on startup. */
@Slf4j
@Component
@Order(10)
@ConditionalOnProperty(name = "zyntro.catalog.seed-enabled", havingValue = "true", matchIfMissing = true)
public class CatalogDataInitializer implements ApplicationRunner {

    private final SpecTemplateRepository specTemplateRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final CatalogCacheService cacheService;
    private final MongoTemplate mongoTemplate;
    private final ApplicationEventPublisher eventPublisher;
    private final StorefrontCacheService storefrontCacheService;

    public CatalogDataInitializer(
            SpecTemplateRepository specTemplateRepository,
            CategoryRepository categoryRepository,
            BrandRepository brandRepository
    ) {
        this(specTemplateRepository, categoryRepository, brandRepository, null, null, null, null);
    }

    @Autowired
    public CatalogDataInitializer(
            SpecTemplateRepository specTemplateRepository,
            CategoryRepository categoryRepository,
            BrandRepository brandRepository,
            @Autowired(required = false) CatalogCacheService cacheService,
            @Autowired(required = false) MongoTemplate mongoTemplate,
            @Autowired(required = false) ApplicationEventPublisher eventPublisher,
            @Autowired(required = false) StorefrontCacheService storefrontCacheService
    ) {
        this.specTemplateRepository = specTemplateRepository;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.cacheService = cacheService;
        this.mongoTemplate = mongoTemplate;
        this.eventPublisher = eventPublisher;
        this.storefrontCacheService = storefrontCacheService;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            Map<String, String> templateIdsBySlug = seedSpecTemplatesIfEmpty();
            seedCategoriesIfEmpty(templateIdsBySlug);
            seedBrandsIfEmpty();
        } catch (RuntimeException ex) {
            log.warn("Catalog MongoDB seed skipped or failed: {}", ex.getMessage());
        }
    }

    private Map<String, String> seedSpecTemplatesIfEmpty() {
        Map<String, String> idsBySlug = new HashMap<>();
        Instant now = Instant.now();
        List<SpecTemplateDocument> builtTemplates = buildSpecTemplates(now);
        if (specTemplateRepository.count() == 0) {
            specTemplateRepository.saveAll(builtTemplates);
            builtTemplates.forEach(t -> idsBySlug.put(t.getSlug(), t.getId()));
            log.info("Seeded {} MongoDB spec templates.", builtTemplates.size());
        } else {
            List<SpecTemplateDocument> existing = specTemplateRepository.findAll();
            Map<String, SpecTemplateDocument> existingBySlug = new HashMap<>();
            for (SpecTemplateDocument dbTmpl : existing) {
                existingBySlug.put(dbTmpl.getSlug(), dbTmpl);
                idsBySlug.put(dbTmpl.getSlug(), dbTmpl.getId());
            }
            List<SpecTemplateDocument> toSave = new ArrayList<>();
            for (SpecTemplateDocument built : builtTemplates) {
                SpecTemplateDocument dbTmpl = existingBySlug.get(built.getSlug());
                if (dbTmpl == null) {
                    toSave.add(built);
                    idsBySlug.put(built.getSlug(), built.getId());
                } else {
                    List<SpecFieldDefinition> merged = new ArrayList<>(
                            dbTmpl.getFields() == null ? List.of() : dbTmpl.getFields()
                    );
                    Set<String> existingKeys = new LinkedHashSet<>();
                    merged.forEach(f -> existingKeys.add(f.getKey()));
                    boolean addedNewField = false;
                    if (built.getFields() != null) {
                        for (SpecFieldDefinition field : built.getFields()) {
                            if (existingKeys.add(field.getKey())) {
                                merged.add(field);
                                addedNewField = true;
                            }
                        }
                    }
                    if (addedNewField) {
                        merged.sort(Comparator.comparingInt(SpecFieldDefinition::getSortOrder));
                        dbTmpl.setFields(merged);
                        dbTmpl.setSchemaVersion(dbTmpl.getSchemaVersion() + 1);
                        dbTmpl.setUpdatedAt(now);
                        toSave.add(dbTmpl);
                    }
                    idsBySlug.put(dbTmpl.getSlug(), dbTmpl.getId());
                }
            }
            if (!toSave.isEmpty()) {
                specTemplateRepository.saveAll(toSave);
                if (cacheService != null) {
                    cacheService.evictAll();
                }
                log.info("Upgraded {} MongoDB spec template(s) with expanded fields.", toSave.size());
            }
        }
        return idsBySlug;
    }

    private void seedCategoriesIfEmpty(Map<String, String> templateIdsBySlug) {
        if (categoryRepository.count() > 0) {
            promoteSmartwatchesCategoryIfNested();
            return;
        }
        Instant now = Instant.now();
        List<CategoryDocument> categories = buildCategories(templateIdsBySlug, now);
        categoryRepository.saveAll(categories);
        log.info("Seeded {} MongoDB categories across 3 levels.", categories.size());
    }

    private void promoteSmartwatchesCategoryIfNested() {
        List<CategoryDocument> all = categoryRepository.findAll();
        CategoryDocument smartwatches = all.stream()
                .filter(c -> "smartwatches".equals(c.getSlug()))
                .findFirst()
                .orElse(null);
        if (smartwatches == null) {
            return;
        }
        boolean nested = smartwatches.getParentId() != null
                || smartwatches.getLevel() != 1
                || (smartwatches.getAncestors() != null && !smartwatches.getAncestors().isEmpty());
        if (!nested) {
            reconcilePhonesProductCountIfStale(all);
            return;
        }

        Instant now = Instant.now();
        List<CategoryDocument> toSave = new ArrayList<>();
        smartwatches.setParentId(null);
        smartwatches.setAncestors(List.of());
        smartwatches.setLevel(1);
        smartwatches.setSortOrder(2);
        smartwatches.setUpdatedAt(now);
        toSave.add(smartwatches);

        Map<String, Integer> rootOrder = Map.of(
                "phones", 1,
                "laptops", 3,
                "tvs", 4,
                "appliances", 5,
                "audio", 6,
                "gaming", 7
        );
        for (CategoryDocument cat : all) {
            if ("phones".equals(cat.getSlug())) {
                cat.setDescriptionEn("5G Android & iOS flagships and official accessories.");
                cat.setDescriptionAr("هواتف 5G رائدة بضمان رسمي.");
                cat.setSortOrder(1);
                cat.setUpdatedAt(now);
                toSave.add(cat);
            } else if (cat.getParentId() == null && rootOrder.containsKey(cat.getSlug())) {
                int targetOrder = rootOrder.get(cat.getSlug());
                if (cat.getSortOrder() != targetOrder) {
                    cat.setSortOrder(targetOrder);
                    cat.setUpdatedAt(now);
                    toSave.add(cat);
                }
            }
        }
        categoryRepository.saveAll(toSave);

        if (mongoTemplate != null) {
            mongoTemplate.updateMulti(
                    Query.query(Criteria.where("categoryId").is(smartwatches.getId())),
                    new Update()
                            .set("categoryPathIds", List.of(smartwatches.getId()))
                            .set("updatedAt", now),
                    "products"
            );
        }
        reconcilePhonesProductCountIfStale(all);
        if (cacheService != null) {
            cacheService.evictAll();
        }
        if (storefrontCacheService != null) {
            storefrontCacheService.evictAll();
        }
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new CategorySearchSyncEvent(smartwatches.getId()));
        }
        log.info("Promoted 'smartwatches' to Level 1 root department and synced product paths.");
    }

    private void reconcilePhonesProductCountIfStale(List<CategoryDocument> all) {
        if (mongoTemplate == null) {
            return;
        }
        CategoryDocument phones = all.stream()
                .filter(c -> "phones".equals(c.getSlug()))
                .findFirst()
                .orElse(null);
        if (phones == null) {
            return;
        }
        long actualCount = mongoTemplate.count(
                Query.query(Criteria.where("categoryPathIds").is(phones.getId()).and("status").is("PUBLISHED")),
                "products"
        );
        if (actualCount > 0 && phones.getProductCount() != (int) actualCount) {
            phones.setProductCount((int) actualCount);
            phones.setUpdatedAt(Instant.now());
            categoryRepository.save(phones);
            if (cacheService != null) {
                cacheService.evictAll();
            }
            log.info("Reconciled 'phones' category productCount to {}.", actualCount);
        }
    }

    private void seedBrandsIfEmpty() {
        if (brandRepository.count() > 0) {
            return;
        }
        Instant now = Instant.now();
        List<BrandDocument> brands = buildBrands(now);
        brandRepository.saveAll(brands);
        log.info("Seeded {} MongoDB electronics brands.", brands.size());
    }

    private List<SpecTemplateDocument> buildSpecTemplates(Instant now) {
        return List.of(
                template("smartphone-specs", "Smartphone specifications", "مواصفات الهواتف الذكية",
                        "Display, chipset memory, camera, battery, and 5G connectivity fields.", "حقول الشاشة والمعالج والذاكرة والكاميرا والبطارية وشبكات 5G.", now, List.of(
                                num("screen_size_inch", "Screen size", "حجم الشاشة", "Display", "الشاشة", "in", "بوصة", true, true, true, "4.0", "8.5", 1),
                                enm("display_type", "Panel type", "نوع الشاشة", "Display", "الشاشة", true, true, true, 2,
                                        opt("OLED", "OLED / AMOLED", "OLED / AMOLED"),
                                        opt("LTPO_OLED", "LTPO OLED", "LTPO OLED"),
                                        opt("IPS_LCD", "IPS LCD", "IPS LCD")),
                                txt("display_resolution", "Display Resolution", "دقة الشاشة", "Display", "الشاشة", false, false, true, 3),
                                enm("refresh_rate_hz", "Refresh rate", "معدل التحديث", "Display", "الشاشة", false, true, true, 4,
                                        opt("60", "60 Hz", "60 هرتز"), opt("90", "90 Hz", "90 هرتز"),
                                        opt("120", "120 Hz", "120 هرتز"), opt("144", "144 Hz", "144 هرتز")),
                                txt("operating_system", "Operating System Type", "نظام التشغيل", "Performance", "الأداء", false, false, true, 5),
                                txt("chipset", "Chipset / Processor", "المعالج", "Performance", "الأداء", false, false, true, 6),
                                num("ram_gb", "RAM memory", "الذاكرة العشوائية", "Performance", "الأداء", "GB", "جيجابايت", true, true, true, "2", "32", 7),
                                num("storage_gb", "Internal storage", "مساحة التخزين", "Performance", "الأداء", "GB", "جيجابايت", true, true, true, "32", "2048", 8),
                                num("camera_mp", "Main camera", "الكاميرا الرئيسية", "Camera", "الكاميرا", "MP", "ميجابكسل", false, false, true, "8", "250", 9),
                                txt("primary_camera_detail", "Primary Camera", "الكاميرا الخلفية", "Camera", "الكاميرا", false, false, true, 10),
                                txt("front_camera", "Front Camera", "الكاميرا الأمامية", "Camera", "الكاميرا", false, false, true, 11),
                                txt("zoom_capability", "Zoom Capability", "قدرة التقريب", "Camera", "الكاميرا", false, false, true, 12),
                                txt("video_capture", "Video Capture Format", "تنسيق تصوير الفيديو", "Camera", "الكاميرا", false, false, true, 13),
                                num("battery_mah", "Battery capacity", "سعة البطارية", "Power", "الطاقة", "mAh", "مللي أمبير", true, false, true, "1500", "10000", 14),
                                txt("charging_type", "Charging Type", "نوع الشحن", "Power", "الطاقة", false, false, true, 15),
                                bool("network_5g", "5G support", "دعم 5G", "Connectivity", "الاتصال", false, true, true, 16),
                                txt("network", "Network", "الشبكة", "Connectivity", "الاتصال", false, false, true, 17),
                                bool("dual_sim", "Dual SIM", "شريحتي اتصال", "Connectivity", "الاتصال", false, true, false, 18),
                                txt("sim_type", "SIM Type", "نوع الشريحة", "Connectivity", "الاتصال", false, false, true, 19),
                                txt("number_of_sim", "Number of SIM", "عدد الشرائح", "Connectivity", "الاتصال", false, false, true, 20),
                                txt("port_type", "Port Type", "نوع المنفذ", "Connectivity", "الاتصال", false, false, true, 21),
                                txt("connectivity", "Connectivity", "الاتصال", "Connectivity", "الاتصال", false, false, true, 22),
                                txt("dimensions", "Dimensions", "الأبعاد", "Design", "التصميم", false, false, true, 23)
                        )),
                template("smartwatch-specs", "Smartwatch specifications", "مواصفات الساعات الذكية",
                        "Wearable case size, display, battery endurance, and sensors.", "حجم الهيكل والشاشة وعمر البطارية والمستشعرات.", now, List.of(
                                num("case_size_mm", "Case size", "مقاس الهيكل", "Design", "التصميم", "mm", "مم", true, true, true, "36", "55", 1),
                                enm("strap_material", "Strap material", "خامة السوار", "Design", "التصميم", false, true, false, 2,
                                        opt("TITANIUM", "Titanium", "تيتانيوم"),
                                        opt("FLUOROELASTOMER", "Sport Fluoroelastomer", "مطاط رياضي"),
                                        opt("LEATHER", "Leather", "جلد طبيعي")),
                                txt("dimensions", "Dimensions", "الأبعاد", "Design", "التصميم", false, false, true, 3),
                                txt("display_type", "Display Type", "نوع الشاشة", "Display", "الشاشة", false, false, true, 4),
                                txt("display_resolution", "Display Resolution", "دقة الشاشة", "Display", "الشاشة", false, false, true, 5),
                                num("water_resistance_atm", "Water resistance", "مقاومة الماء", "Durability", "المتانة", "ATM", "ضغط جوي", true, true, true, "1", "20", 6),
                                bool("gps_dual_band", "Dual-band GPS", "نظام GPS مزدوج", "Sensors", "المستشعرات", false, true, true, 7),
                                txt("sensors", "Sensors", "المستشعرات", "Sensors", "المستشعرات", false, false, true, 8),
                                num("battery_days", "Battery life", "عمر البطارية", "Power", "الطاقة", "days", "أيام", true, true, true, "1", "30", 9),
                                txt("charging_type", "Charging Type", "نوع الشحن", "Power", "الطاقة", false, false, true, 10),
                                txt("operating_system", "Operating System", "نظام التشغيل", "Software", "النظام", false, false, true, 11),
                                txt("connectivity", "Connectivity", "الاتصال", "Connectivity", "الاتصال", false, false, true, 12)
                        )),
                template("laptop-specs", "Laptop specifications", "مواصفات اللابتوب",
                        "Processor, memory, SSD, graphics tier, connectivity, and panel specs.", "المعالج والذاكرة وكرت الشاشة والمنافذ والشاشة.", now, List.of(
                                enm("cpu_family", "Processor family", "عائلة المعالج", "Performance", "الأداء", true, true, true, 1,
                                        opt("APPLE_M", "Apple Silicon (M-Series)", "معالجات Apple M"),
                                        opt("INTEL_CORE_ULTRA", "Intel Core Ultra / i-Series", "Intel Core"),
                                        opt("AMD_RYZEN", "AMD Ryzen", "AMD Ryzen")),
                                txt("processor_model", "Processor Model", "طراز المعالج", "Performance", "الأداء", false, false, true, 2),
                                num("ram_gb", "RAM memory", "الذاكرة العشوائية", "Performance", "الأداء", "GB", "جيجابايت", true, true, true, "4", "192", 3),
                                num("storage_gb", "NVMe SSD storage", "سعة SSD", "Storage", "التخزين", "GB", "جيجابايت", true, true, true, "128", "8192", 4),
                                enm("gpu_tier", "Graphics tier", "معالج الرسوميات", "Graphics", "الرسوميات", true, true, true, 5,
                                        opt("INTEGRATED", "Integrated GPU", "كرت مدمج"),
                                        opt("RTX_4060", "NVIDIA RTX 4060", "RTX 4060"),
                                        opt("RTX_4070", "NVIDIA RTX 4070", "RTX 4070"),
                                        opt("RTX_4080_PLUS", "NVIDIA RTX 4080 / 4090", "RTX 4080+")),
                                num("screen_size_inch", "Display size", "حجم الشاشة", "Display", "الشاشة", "in", "بوصة", true, true, true, "11", "18.5", 6),
                                txt("display_type", "Display Type", "نوع الشاشة", "Display", "الشاشة", false, false, true, 7),
                                txt("display_resolution", "Display Resolution", "دقة الشاشة", "Display", "الشاشة", false, false, true, 8),
                                enm("refresh_rate_hz", "Refresh rate", "معدل التحديث", "Display", "الشاشة", false, true, true, 9,
                                        opt("60", "60 Hz", "60 هرتز"), opt("120", "120 Hz", "120 هرتز"),
                                        opt("165", "165 Hz", "165 هرتز"), opt("240", "240 Hz", "240 هرتز")),
                                txt("operating_system", "Operating System", "نظام التشغيل", "Software", "النظام", false, false, true, 10),
                                txt("port_type", "Port Type", "المنافذ والتوصيل", "Connectivity", "الاتصال", false, false, true, 11),
                                txt("connectivity", "Connectivity", "الاتصال اللاسلكي", "Connectivity", "الاتصال", false, false, true, 12),
                                num("battery_hours", "Battery runtime", "عمر البطارية", "Power", "الطاقة", "hrs", "ساعات", false, false, true, "2", "30", 13),
                                txt("charging_type", "Charging Type", "الشاحن والطاقة", "Power", "الطاقة", false, false, true, 14),
                                num("weight_kg", "Weight", "الوزن", "Design", "التصميم", "kg", "kg", false, false, true, "0.5", "6.0", 15),
                                txt("dimensions", "Dimensions", "الأبعاد", "Design", "التصميم", false, false, true, 16)
                        )),
                template("tv-specs", "4K & OLED TV specifications", "مواصفات شاشات التلفزيون",
                        "Panel technology, HDR formats, audio output, HDMI 2.1, and smart OS.", "نوع اللوحة وتقنيات HDR والصوت ومنافذ HDMI.", now, List.of(
                                num("screen_size_inch", "Screen size", "مقاس الشاشة", "Display", "الشاشة", "in", "بوصة", true, true, true, "32", "115", 1),
                                enm("panel_type", "Panel technology", "تقنية اللوحة", "Display", "الشاشة", true, true, true, 2,
                                        opt("OLED", "OLED Evo / QD-OLED", "OLED"),
                                        opt("NEO_QLED", "Neo QLED / Mini-LED", "Neo QLED"),
                                        opt("QLED", "QLED", "QLED"),
                                        opt("LED", "4K Direct LED", "LED")),
                                enm("resolution", "Resolution", "دقة العرض", "Display", "الشاشة", true, true, true, 3,
                                        opt("4K_UHD", "4K UHD (3840x2160)", "4K UHD"),
                                        opt("8K_UHD", "8K UHD (7680x4320)", "8K UHD")),
                                enm("refresh_rate_hz", "Native refresh rate", "معدل التحديث", "Gaming", "الألعاب", true, true, true, 4,
                                        opt("60", "60 Hz", "60 هرتز"), opt("120", "120 Hz", "120 هرتز"), opt("144", "144 Hz", "144 هرتز")),
                                txt("processor", "Picture Processor", "معالج الصورة", "Picture", "الصورة", false, false, true, 5),
                                multi("hdr_formats", "HDR formats", "تنسيقات HDR", "Picture", "الصورة", false, true, true, 6,
                                        opt("DOLBY_VISION", "Dolby Vision", "دولبي فيجن"),
                                        opt("HDR10_PLUS", "HDR10+", "HDR10+"),
                                        opt("HLG", "HLG", "HLG")),
                                txt("audio_output", "Audio Output", "قدرة الصوت", "Audio", "الصوت", false, false, true, 7),
                                num("hdmi_2_1_ports", "HDMI 2.1 ports", "منافذ HDMI 2.1", "Connectivity", "الاتصال", null, null, false, true, true, "0", "4", 8),
                                txt("port_type", "Ports & Inputs", "المنافذ والمداخل", "Connectivity", "الاتصال", false, false, true, 9),
                                txt("connectivity", "Connectivity", "الاتصال اللاسلكي", "Connectivity", "الاتصال", false, false, true, 10),
                                txt("smart_os", "Smart TV platform", "نظام التشغيل الذكي", "Software", "النظام", false, false, true, 11),
                                txt("dimensions", "Dimensions", "الأبعاد", "Design", "التصميم", false, false, true, 12),
                                txt("mounting_vesa", "VESA Mount", "مقاس التثبيت VESA", "Design", "التصميم", false, false, true, 13)
                        )),
                template("refrigerator-specs", "Refrigerator specifications", "مواصفات الثلاجات",
                        "Liter capacity, cooling system, inverter compressor, and energy rating.", "السعة باللتر ونظام التبريد وكمبريسور الإنفرتر وكفاءة الطاقة.", now, List.of(
                                num("capacity_liters", "Total capacity", "السعة الإجمالية", "Capacity", "السعة", "L", "لتر", true, true, true, "100", "900", 1),
                                bool("no_frost", "No-Frost cooling", "تبريد نوفروست", "Cooling", "التبريد", true, true, true, 2),
                                txt("cooling_system", "Cooling System", "نظام التبريد", "Cooling", "التبريد", false, false, true, 3),
                                bool("inverter_compressor", "Digital inverter compressor", "كمبريسور إنفرتر", "Efficiency", "الكفاءة", true, true, true, 4),
                                enm("energy_class", "Energy efficiency class", "فئة كفاءة الطاقة", "Efficiency", "الكفاءة", true, true, true, 5,
                                        opt("A_PLUS_PLUS", "A++", "A++"),
                                        opt("A_PLUS", "A+", "A+"),
                                        opt("A", "A", "A"),
                                        opt("B", "B", "B")),
                                num("noise_level_db", "Noise Level", "مستوى الضوضاء", "Efficiency", "الكفاءة", "dB", "dB", false, false, true, "20", "65", 6),
                                txt("dispenser_type", "Dispenser Type", "موزع المياه والثلج", "Features", "المزايا", false, false, true, 7),
                                enm("door_style", "Door configuration", "تصميم الأبواب", "Design", "التصميم", false, true, true, 8,
                                        opt("TOP_FREEZER", "Top freezer", "فريزر علوي"),
                                        opt("BOTTOM_FREEZER", "Bottom freezer", "فريزر سفلي"),
                                        opt("SIDE_BY_SIDE", "Side-by-side", "بابين متجاورين"),
                                        opt("FRENCH_DOOR", "Multi-door / French", "متعدد الأبواب")),
                                txt("color_finish", "Color & Finish", "اللون والتشطيب", "Design", "التصميم", false, false, true, 9),
                                txt("dimensions", "Dimensions", "الأبعاد", "Design", "التصميم", false, false, true, 10),
                                txt("compressor_warranty", "Compressor Warranty", "ضمان الضاغط", "Warranty", "الضمان", false, false, true, 11)
                        )),
                template("microwave-specs", "Microwave & oven specifications", "مواصفات الميكروويف والأفران",
                        "Cavity capacity, wattage, grill function, safety, and control style.", "السعة والقوة الكهربائية والشواية والأمان ولوحة التحكم.", now, List.of(
                                num("capacity_liters", "Chamber capacity", "السعة الداخلية", "Capacity", "السعة", "L", "لتر", true, true, true, "15", "80", 1),
                                txt("turntable_size", "Turntable Size", "مقاس القرص الدوار", "Capacity", "السعة", false, false, true, 2),
                                num("power_watts", "Output power", "القدرة الكهربائية", "Performance", "الأداء", "W", "وات", true, true, true, "600", "3500", 3),
                                bool("has_grill", "Built-in grill", "شواية مدمجة", "Features", "المزايا", false, true, true, 4),
                                txt("cooking_programs", "Cooking Programs", "برامج الطهي", "Features", "المزايا", false, false, true, 5),
                                bool("child_lock", "Child Safety Lock", "قفل أمان للأطفال", "Features", "المزايا", false, false, true, 6),
                                enm("control_type", "Control panel", "لوحة التحكم", "Design", "التصميم", true, true, false, 7,
                                        opt("DIGITAL_TOUCH", "Digital touch", "شاشة لمس رقمية"),
                                        opt("DIAL_DIGITAL", "Dial + Digital", "أقراص وشاشة رقمية"),
                                        opt("MECHANICAL", "Mechanical dials", "ميكانيكي")),
                                txt("cavity_material", "Cavity Material", "خامة التجويف الداخلي", "Design", "التصميم", false, false, true, 8),
                                txt("color_finish", "Color & Finish", "اللون والتشطيب", "Design", "التصميم", false, false, true, 9),
                                txt("dimensions", "Dimensions", "الأبعاد", "Design", "التصميم", false, false, true, 10)
                        )),
                template("audio-specs", "Audio & earbud specifications", "مواصفات الصوتيات والسماعات",
                        "Form factor, ANC support, drivers, codecs, wireless standard, and playtime.", "نوع التصميم وعزل الضوضاء والترميزات والبلوتوث وعمر البطارية.", now, List.of(
                                enm("form_factor", "Form factor", "نوع التصميم", "Design", "التصميم", true, true, true, 1,
                                        opt("IN_EAR_TWS", "True wireless earbuds", "سماعة أذن لاسلكية"),
                                        opt("OVER_EAR", "Over-ear headphones", "سماعة رأس"),
                                        opt("SMART_SPEAKER", "Wi-Fi / Smart speaker", "مكبر صوت ذكي"),
                                        opt("SOUNDBAR", "TV Soundbar", "ساوند بار")),
                                num("weight_g", "Weight", "الوزن", "Design", "التصميم", "g", "g", false, false, true, "2", "15000", 2),
                                bool("active_noise_cancelling", "Active noise cancelling (ANC)", "عزل ضوضاء نشط", "Audio", "الصوت", true, true, true, 3),
                                txt("driver_size", "Driver Size", "حجم وحدة الصوت", "Audio", "الصوت", false, false, true, 4),
                                txt("codec_support", "Codec Support", "الترميزات الصوتية", "Audio", "الصوت", false, false, true, 5),
                                txt("microphones", "Microphones", "الميكروفونات", "Audio", "الصوت", false, false, true, 6),
                                num("battery_hours", "Total playtime", "ساعات التشغيل", "Power", "الطاقة", "hrs", "ساعات", false, true, true, "3", "120", 7),
                                txt("charging_type", "Charging Type", "نوع الشحن", "Power", "الطاقة", false, false, true, 8),
                                txt("bluetooth_version", "Wireless / Bluetooth version", "إصدار الاتصال", "Connectivity", "الاتصال", false, false, true, 9),
                                txt("port_type", "Port Type", "نوع المنفذ", "Connectivity", "الاتصال", false, false, true, 10),
                                enm("water_resistance", "Water / sweat rating", "مقاومة الماء والعرق", "Durability", "المتانة", false, true, false, 11,
                                        opt("NONE", "None", "لا يوجد"),
                                        opt("IPX4", "IPX4 Splash resistant", "IPX4 مقاوم للرذاذ"),
                                        opt("IPX7", "IPX7 Waterproof", "IPX7 مقاوم للماء"))
                        )),
                template("gaming-specs", "Gaming hardware specifications", "مواصفات أجهزة الألعاب",
                        "Platform ecosystem, processor, SSD storage, video output, and wireless.", "المنصة والمعالج ومساحة التخزين ودقة العرض والتوصيل.", now, List.of(
                                enm("platform", "Gaming platform", "منصة الألعاب", "Platform", "المنصة", true, true, true, 1,
                                        opt("PS5", "PlayStation 5", "بلايستيشن 5"),
                                        opt("XBOX_SERIES", "Xbox Series X/S", "إكس بوكس"),
                                        opt("NINTENDO", "Nintendo Switch", "نينتندو سويتش"),
                                        opt("PC_MULTI", "PC / Multi-platform", "كمبيوتر ومنصات متعددة")),
                                txt("processor", "Processor & GPU", "المعالج والرسوميات", "Performance", "الأداء", false, false, true, 2),
                                num("storage_gb", "Built-in storage", "مساحة التخزين", "Storage", "التخزين", "GB", "جيجابايت", false, true, true, "0", "4096", 3),
                                enm("max_output_resolution", "Max video output", "أقصى دقة عرض", "Display", "العرض", false, true, true, 4,
                                        opt("1080P", "1080p Full HD", "1080p"),
                                        opt("4K_120HZ", "4K 120Hz HDR", "4K 120Hz"),
                                        opt("8K_SUPPORT", "8K Output Capable", "8K")),
                                txt("audio_tech", "Audio Technology", "تقنية الصوت", "Audio", "الصوت", false, false, true, 5),
                                bool("wireless_connectivity", "Wireless / Wi-Fi / Bluetooth", "اتصال لاسلكي", "Connectivity", "الاتصال", false, true, false, 6),
                                txt("port_type", "Port Type", "المنافذ والتوصيل", "Connectivity", "الاتصال", false, false, true, 7),
                                txt("connectivity", "Connectivity", "الاتصال اللاسلكي", "Connectivity", "الاتصال", false, false, true, 8),
                                txt("dimensions", "Dimensions", "الأبعاد", "Design", "التصميم", false, false, true, 9),
                                txt("included_accessories", "Included Accessories", "محتويات العلبة", "Box Contents", "المحتويات", false, false, true, 10)
                        ))
        );
    }

    private List<CategoryDocument> buildCategories(Map<String, String> tIds, Instant now) {
        String phonesId = uuid("cat-phones");
        String laptopsId = uuid("cat-laptops");
        String tvsId = uuid("cat-tvs");
        String appliancesId = uuid("cat-appliances");
        String audioId = uuid("cat-audio");
        String gamingId = uuid("cat-gaming");

        String flagshipPhonesId = uuid("cat-flagship-phones");
        String ultrabooksId = uuid("cat-ultrabooks");
        String oledTvsId = uuid("cat-oled-tvs");
        String fridgesId = uuid("cat-refrigerators");
        String earbudsId = uuid("cat-wireless-earbuds");
        String consolesId = uuid("cat-consoles");

        return List.of(
                // Level 1 Departments
                cat(phonesId, "phones", null, List.of(), 1, "Smartphones", "الهواتف الذكية",
                        "5G Android & iOS flagships and official accessories.", "هواتف 5G رائدة بضمان رسمي.",
                        "smartphone", tIds.get("smartphone-specs"), 1, now),
                cat(uuid("cat-smartwatches"), "smartwatches", null, List.of(), 1, "Smartwatches", "ساعات ذكية",
                        "Rugged GPS & cellular wearables for fitness and daily productivity.", "ساعات ذكية رياضية ومقاومة للماء.",
                        "smartwatch", tIds.get("smartwatch-specs"), 2, now),
                cat(laptopsId, "laptops", null, List.of(), 1, "Laptops and PCs", "لابتوب وكمبيوتر",
                        "Ultrabooks, creator notebooks, and RTX gaming laptops.", "أجهزة ألترابوك ولابتوب للألعاب والأعمال.",
                        "laptop", tIds.get("laptop-specs"), 3, now),
                cat(tvsId, "tvs", null, List.of(), 1, "4K OLED TVs", "شاشات 4K OLED",
                        "Cinema-grade 4K OLED, QD-OLED, and Neo QLED smart televisions.", "شاشات سينمائية بدقة 4K OLED وNeo QLED.",
                        "tv", tIds.get("tv-specs"), 4, now),
                cat(appliancesId, "appliances", null, List.of(), 1, "Home appliances", "الأجهزة المنزلية",
                        "Inverter refrigerators, microwaves, and built-in kitchen tech.", "ثلاجات إنفرتر وميكروويف وأجهزة مطبخ حديثة.",
                        "appliance", null, 5, now),
                cat(audioId, "audio", null, List.of(), 1, "Audio and earbuds", "السماعات والصوتيات",
                        "Noise-cancelling earbuds, spatial speakers, and home audio.", "سماعات عزل ضوضاء ومكبرات صوت ذكية.",
                        "audio", tIds.get("audio-specs"), 6, now),
                cat(gamingId, "gaming", null, List.of(), 1, "Gaming hardware", "أجهزة الألعاب",
                        "Next-gen consoles, bundles, and pro wireless controllers.", "منصات ألعاب الجيل الجديد وأذرع التحكم.",
                        "gaming", tIds.get("gaming-specs"), 7, now),

                // Level 2 Categories (inheriting unless overridden)
                cat(flagshipPhonesId, "flagship-phones", phonesId, List.of(phonesId), 2, "Flagship phones", "هواتف رائدة",
                        "Pro-camera flagship devices from Apple, Samsung, and Xiaomi.", "أقوى هواتف الفئة الرائدة بضمان الوكيل.",
                        "smartphone", null, 1, now),
                cat(ultrabooksId, "ultrabooks", laptopsId, List.of(laptopsId), 2, "Ultrabooks", "ألترابوك",
                        "Thin, fanless, all-day battery laptops for work and study.", "أجهزة نحيفة وخفيفة بعمر بطارية طويل.",
                        "laptop", null, 1, now),
                cat(uuid("cat-gaming-laptops"), "gaming-laptops", laptopsId, List.of(laptopsId), 2, "Gaming laptops", "لابتوب للألعاب",
                        "High-refresh OLED & RTX GPUs tuned for competitive gaming.", "أجهزة ألعاب بمعالجات RTX وشاشات سريعة.",
                        "laptop", null, 2, now),
                cat(oledTvsId, "oled-tvs", tvsId, List.of(tvsId), 2, "OLED TVs", "شاشات OLED",
                        "Self-lit pixel contrast with Dolby Vision IQ and 4x HDMI 2.1.", "شاشات بتباين لا نهائي ودعم دولبي فيجن.",
                        "tv", null, 1, now),
                cat(uuid("cat-qled-tvs"), "qled-tvs", tvsId, List.of(tvsId), 2, "QLED and Mini-LED", "شاشات QLED",
                        "High-brightness Quantum Dot panels built for bright living rooms.", "إضاءة فائقة وتقنية Mini-LED للغرف المضيئة.",
                        "tv", null, 2, now),
                cat(fridgesId, "refrigerators", appliancesId, List.of(appliancesId), 2, "Refrigerators", "ثلاجات",
                        "Multi-door and digital inverter refrigerators with A++ efficiency.", "ثلاجات ديجيتال إنفرتر بتوفير عالٍ للطاقة.",
                        "appliance", tIds.get("refrigerator-specs"), 1, now),
                cat(uuid("cat-microwaves"), "microwaves", appliancesId, List.of(appliancesId), 2, "Microwaves and ovens", "ميكروويف وأفران",
                        "Solo, inverter grill, and convection kitchen microwaves.", "أفران وميكروويف ديجيتال بشواية إنفرتر.",
                        "appliance", tIds.get("microwave-specs"), 2, now),
                cat(earbudsId, "wireless-earbuds", audioId, List.of(audioId), 2, "Wireless earbuds", "سماعات لاسلكية",
                        "Pocketable true-wireless ANC earbuds with spatial audio.", "سماعات أذن لاسلكية بعزل الضوضاء النشط.",
                        "audio", null, 1, now),
                cat(uuid("cat-smart-speakers"), "smart-speakers", audioId, List.of(audioId), 2, "Smart speakers", "مكبرات صوت ذكية",
                        "Multi-room Wi-Fi 6 and Dolby Atmos speakers.", "مكبرات صوت ذكية بدعم Dolby Atmos.",
                        "speaker", null, 2, now),
                cat(consolesId, "consoles", gamingId, List.of(gamingId), 2, "Consoles", "منصات ألعاب",
                        "PlayStation 5 & Xbox home consoles with official local warranty.", "أجهزة بلايستيشن وإكس بوكس بضمان رسمي.",
                        "gaming", null, 1, now),
                cat(uuid("cat-controllers"), "controllers", gamingId, List.of(gamingId), 2, "Controllers and gear", "أذرع تحكم وإكسسوارات",
                        "Pro wireless controllers, racing wheels, and charging docks.", "أذرع تحكم احترافية وملحقات الألعاب.",
                        "gaming", null, 2, now),

                // Level 3 Subcategories (all resolve templates via nearest ancestor)
                cat(uuid("cat-5g-flagships"), "5g-flagships", flagshipPhonesId, List.of(phonesId, flagshipPhonesId), 3,
                        "5G Android and iOS", "هواتف 5G", "5G flagship models ready for eSIM and ultra-fast data.", "هواتف الجيل الخامس الرائدة.",
                        "smartphone", null, 1, now),
                cat(uuid("cat-apple-silicon"), "apple-silicon", ultrabooksId, List.of(laptopsId, ultrabooksId), 3,
                        "M-series notebooks", "أجهزة M-series", "Apple Silicon laptops engineered for silent all-day efficiency.", "أجهزة ماك بوك بمعالجات Apple M.",
                        "laptop", null, 1, now),
                cat(uuid("cat-65-inch-oled"), "65-inch-oled", oledTvsId, List.of(tvsId, oledTvsId), 3,
                        "65-inch 120Hz OLED", "شاشات 65 بوصة 120Hz", "65-inch 4K 120Hz panels for cinema and PS5 gaming.", "شاشات 65 بوصة بتردد 120 هرتز.",
                        "tv", null, 1, now),
                cat(uuid("cat-inverter-fridges"), "inverter-fridges", fridgesId, List.of(appliancesId, fridgesId), 3,
                        "Inverter no-frost", "ثلاجات إنفرتر نوفروست", "Whisper-quiet variable-speed inverter no-frost refrigeration.", "ثلاجات نوفروست بضاغط إنفرتر هادئ.",
                        "appliance", null, 1, now),
                cat(uuid("cat-anc-earbuds"), "anc-earbuds", earbudsId, List.of(audioId, earbudsId), 3,
                        "Active noise cancelling", "عزل ضوضاء نشط", "Adaptive hybrid ANC earbuds for travel and focus.", "سماعات بعزل ضوضاء تكيفي للسفر والعمل.",
                        "audio", null, 1, now),
                cat(uuid("cat-ps5-bundles"), "ps5-bundles", consolesId, List.of(gamingId, consolesId), 3,
                        "PS5 consoles and bundles", "بلايستيشن 5", "PS5 Slim and Pro bundles with extra DualSense controllers.", "أجهزة وباقات بلايستيشن 5 الرسمية.",
                        "gaming", null, 1, now)
        );
    }

    private List<BrandDocument> buildBrands(Instant now) {
        return List.of(
                brand("samsung", "Samsung", "سامسونج", "South Korea", "1-year official Samsung Egypt warranty", "ضمان سامسونج مصر الرسمي لمدة عام",
                        List.of("phones", "smartwatches", "tvs", "appliances"), true, 1, now),
                brand("apple", "Apple", "أبل", "United States", "1-year official Apple authorized warranty", "ضمان أبل المعتمد لمدة عام",
                        List.of("phones", "smartwatches", "laptops", "audio"), true, 2, now),
                brand("lg", "LG", "إل جي", "South Korea", "2-year official LG Egypt warranty", "ضمان إل جي مصر الرسمي لمدة عامين",
                        List.of("tvs", "appliances"), true, 3, now),
                brand("sony", "Sony", "سوني", "Japan", "1-year official Sony World Egypt warranty", "ضمان سوني الرسمي لمدة عام",
                        List.of("gaming", "tvs", "audio"), true, 4, now),
                brand("asus", "ASUS", "أسوس", "Taiwan", "2-year official ASUS Egypt warranty", "ضمان أسوس مصر الرسمي لمدة عامين",
                        List.of("laptops", "gaming"), true, 5, now),
                brand("xiaomi", "Xiaomi", "شاومي", "China", "1-year official Xiaomi Egypt warranty", "ضمان شاومي مصر الرسمي لمدة عام",
                        List.of("phones", "smartwatches", "audio"), true, 6, now),
                brand("tornado", "Tornado", "تورنيدو", "Egypt", "3-year ElAraby official warranty", "ضمان العربي الرسمي لمدة 3 سنوات",
                        List.of("appliances", "tvs"), false, 7, now),
                brand("sonos", "Sonos", "سونوس", "United States", "2-year official distributor warranty", "ضمان الوكيل المعتمد لمدة عامين",
                        List.of("audio"), false, 8, now),
                brand("bosch", "Bosch", "بوش", "Germany", "5-year official Bosch Egypt warranty", "ضمان بوش مصر الرسمي لمدة 5 سنوات",
                        List.of("appliances"), false, 9, now),
                brand("hp", "HP", "إتش بي", "United States", "1-year HP official Egypt warranty", "ضمان إتش بي الرسمي لمدة عام",
                        List.of("laptops"), false, 10, now)
        );
    }

    private SpecTemplateDocument template(
            String slug, String nameEn, String nameAr, String descEn, String descAr,
            Instant now, List<SpecFieldDefinition> fields
    ) {
        return SpecTemplateDocument.builder()
                .id(uuid("tmpl-" + slug))
                .slug(slug)
                .nameEn(nameEn)
                .nameAr(nameAr)
                .descriptionEn(descEn)
                .descriptionAr(descAr)
                .schemaVersion(1)
                .active(true)
                .fields(fields)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private CategoryDocument cat(
            String id, String slug, String parentId, List<String> ancestors, int level,
            String nameEn, String nameAr, String descEn, String descAr,
            String iconKey, String specTemplateId, int sortOrder, Instant now
    ) {
        return CategoryDocument.builder()
                .id(id)
                .slug(slug)
                .previousSlugs(List.of())
                .parentId(parentId)
                .ancestors(ancestors)
                .level(level)
                .nameEn(nameEn)
                .nameAr(nameAr)
                .descriptionEn(descEn)
                .descriptionAr(descAr)
                .iconKey(iconKey)
                .imageUrl(null)
                .specTemplateId(specTemplateId)
                .productCount(0)
                .sortOrder(sortOrder)
                .active(true)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private BrandDocument brand(
            String slug, String nameEn, String nameAr, String country,
            String warrantyEn, String warrantyAr, List<String> categorySlugs,
            boolean featured, int sortOrder, Instant now
    ) {
        return BrandDocument.builder()
                .id(uuid("brand-" + slug))
                .slug(slug)
                .nameEn(nameEn)
                .nameAr(nameAr)
                .logoUrl(null)
                .countryOfOrigin(country)
                .officialWarrantyEn(warrantyEn)
                .officialWarrantyAr(warrantyAr)
                .categorySlugs(categorySlugs)
                .productCount(0)
                .featured(featured)
                .sortOrder(sortOrder)
                .active(true)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private SpecFieldDefinition txt(
            String key, String labelEn, String labelAr, String groupEn, String groupAr,
            boolean required, boolean filterable, boolean comparable, int sortOrder
    ) {
        return SpecFieldDefinition.builder()
                .key(key).labelEn(labelEn).labelAr(labelAr).groupEn(groupEn).groupAr(groupAr)
                .dataType(SpecFieldType.TEXT).required(required).filterable(filterable).comparable(comparable)
                .sortOrder(sortOrder).build();
    }

    private SpecFieldDefinition bool(
            String key, String labelEn, String labelAr, String groupEn, String groupAr,
            boolean required, boolean filterable, boolean comparable, int sortOrder
    ) {
        return SpecFieldDefinition.builder()
                .key(key).labelEn(labelEn).labelAr(labelAr).groupEn(groupEn).groupAr(groupAr)
                .dataType(SpecFieldType.BOOLEAN).required(required).filterable(filterable).comparable(comparable)
                .sortOrder(sortOrder).build();
    }

    private SpecFieldDefinition num(
            String key, String labelEn, String labelAr, String groupEn, String groupAr,
            String unitEn, String unitAr, boolean required, boolean filterable, boolean comparable,
            String min, String max, int sortOrder
    ) {
        return SpecFieldDefinition.builder()
                .key(key).labelEn(labelEn).labelAr(labelAr).groupEn(groupEn).groupAr(groupAr)
                .dataType(SpecFieldType.NUMBER).unitEn(unitEn).unitAr(unitAr)
                .required(required).filterable(filterable).comparable(comparable)
                .minValue(new BigDecimal(min)).maxValue(new BigDecimal(max))
                .sortOrder(sortOrder).build();
    }

    private SpecFieldDefinition enm(
            String key, String labelEn, String labelAr, String groupEn, String groupAr,
            boolean required, boolean filterable, boolean comparable, int sortOrder, SpecOption... options
    ) {
        return SpecFieldDefinition.builder()
                .key(key).labelEn(labelEn).labelAr(labelAr).groupEn(groupEn).groupAr(groupAr)
                .dataType(SpecFieldType.ENUM).required(required).filterable(filterable).comparable(comparable)
                .allowedValues(List.of(options)).sortOrder(sortOrder).build();
    }

    private SpecFieldDefinition multi(
            String key, String labelEn, String labelAr, String groupEn, String groupAr,
            boolean required, boolean filterable, boolean comparable, int sortOrder, SpecOption... options
    ) {
        return SpecFieldDefinition.builder()
                .key(key).labelEn(labelEn).labelAr(labelAr).groupEn(groupEn).groupAr(groupAr)
                .dataType(SpecFieldType.MULTI_ENUM).required(required).filterable(filterable).comparable(comparable)
                .allowedValues(List.of(options)).sortOrder(sortOrder).build();
    }

    private SpecOption opt(String value, String labelEn, String labelAr) {
        return SpecOption.builder().value(value).labelEn(labelEn).labelAr(labelAr).deprecated(false).build();
    }

    private String uuid(String key) {
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString();
    }
}
