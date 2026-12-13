package com.zyntro.api.catalog.seed;

import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.domain.SpecOption;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.catalog.repository.SpecTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Idempotently seeds MongoDB spec_templates, 3-level categories, and official brands on startup. */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "zyntro.catalog.seed-enabled", havingValue = "true", matchIfMissing = true)
public class CatalogDataInitializer implements ApplicationRunner {

    private final SpecTemplateRepository specTemplateRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;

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
        if (specTemplateRepository.count() == 0) {
            Instant now = Instant.now();
            List<SpecTemplateDocument> templates = buildSpecTemplates(now);
            specTemplateRepository.saveAll(templates);
            templates.forEach(t -> idsBySlug.put(t.getSlug(), t.getId()));
            log.info("Seeded {} MongoDB spec templates.", templates.size());
        } else {
            specTemplateRepository.findAll().forEach(t -> idsBySlug.put(t.getSlug(), t.getId()));
        }
        return idsBySlug;
    }

    private void seedCategoriesIfEmpty(Map<String, String> templateIdsBySlug) {
        if (categoryRepository.count() > 0) {
            return;
        }
        Instant now = Instant.now();
        List<CategoryDocument> categories = buildCategories(templateIdsBySlug, now);
        categoryRepository.saveAll(categories);
        log.info("Seeded {} MongoDB categories across 3 levels.", categories.size());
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
                        "Display, chipset memory, battery, and 5G connectivity fields.", "حقول الشاشة والذاكرة والبطارية وشبكات 5G.", now, List.of(
                                num("screen_size_inch", "Screen size", "حجم الشاشة", "Display", "الشاشة", "in", "بوصة", true, true, true, "4.0", "8.5", 1),
                                enm("display_type", "Panel type", "نوع الشاشة", "Display", "الشاشة", true, true, true, 2,
                                        opt("OLED", "OLED / AMOLED", "OLED / AMOLED"),
                                        opt("LTPO_OLED", "LTPO OLED", "LTPO OLED"),
                                        opt("IPS_LCD", "IPS LCD", "IPS LCD")),
                                enm("refresh_rate_hz", "Refresh rate", "معدل التحديث", "Display", "الشاشة", false, true, true, 3,
                                        opt("60", "60 Hz", "60 هرتز"), opt("90", "90 Hz", "90 هرتز"),
                                        opt("120", "120 Hz", "120 هرتز"), opt("144", "144 Hz", "144 هرتز")),
                                num("ram_gb", "RAM memory", "الذاكرة العشوائية", "Performance", "الأداء", "GB", "جيجابايت", true, true, true, "2", "32", 4),
                                num("storage_gb", "Internal storage", "مساحة التخزين", "Performance", "الأداء", "GB", "جيجابايت", true, true, true, "32", "2048", 5),
                                bool("network_5g", "5G support", "دعم 5G", "Connectivity", "الاتصال", false, true, true, 6),
                                num("battery_mah", "Battery capacity", "سعة البطارية", "Power", "الطاقة", "mAh", "مللي أمبير", true, false, true, "1500", "10000", 7),
                                num("camera_mp", "Main camera", "الكاميرا الرئيسية", "Camera", "الكاميرا", "MP", "ميجابكسل", false, false, true, "8", "250", 8),
                                bool("dual_sim", "Dual SIM", "شريحتي اتصال", "Connectivity", "الاتصال", false, true, false, 9)
                        )),
                template("smartwatch-specs", "Smartwatch specifications", "مواصفات الساعات الذكية",
                        "Wearable case size, battery endurance, and sensors.", "حجم الهيكل وعمر البطارية والمستشعرات.", now, List.of(
                                num("case_size_mm", "Case size", "مقاس الهيكل", "Design", "التصميم", "mm", "مم", true, true, true, "36", "55", 1),
                                num("water_resistance_atm", "Water resistance", "مقاومة الماء", "Durability", "المتانة", "ATM", "ضغط جوي", true, true, true, "1", "20", 2),
                                bool("gps_dual_band", "Dual-band GPS", "نظام GPS مزدوج", "Sensors", "المستشعرات", false, true, true, 3),
                                num("battery_days", "Battery life", "عمر البطارية", "Power", "الطاقة", "days", "أيام", true, true, true, "1", "30", 4),
                                enm("strap_material", "Strap material", "خامة السوار", "Design", "التصميم", false, true, false, 5,
                                        opt("TITANIUM", "Titanium", "تيتانيوم"),
                                        opt("FLUOROELASTOMER", "Sport Fluoroelastomer", "مطاط رياضي"),
                                        opt("LEATHER", "Leather", "جلد طبيعي"))
                        )),
                template("laptop-specs", "Laptop specifications", "مواصفات اللابتوب",
                        "Processor, memory, SSD, graphics tier, and panel specs.", "المعالج والذاكرة وكرت الشاشة والشاشة.", now, List.of(
                                enm("cpu_family", "Processor family", "عائلة المعالج", "Performance", "الأداء", true, true, true, 1,
                                        opt("APPLE_M", "Apple Silicon (M-Series)", "معالجات Apple M"),
                                        opt("INTEL_CORE_ULTRA", "Intel Core Ultra / i-Series", "Intel Core"),
                                        opt("AMD_RYZEN", "AMD Ryzen", "AMD Ryzen")),
                                num("ram_gb", "RAM memory", "الذاكرة العشوائية", "Performance", "الأداء", "GB", "جيجابايت", true, true, true, "4", "192", 2),
                                num("storage_gb", "NVMe SSD storage", "سعة SSD", "Storage", "التخزين", "GB", "جيجابايت", true, true, true, "128", "8192", 3),
                                num("screen_size_inch", "Display size", "حجم الشاشة", "Display", "الشاشة", "in", "بوصة", true, true, true, "11", "18.5", 4),
                                enm("gpu_tier", "Graphics tier", "معالج الرسوميات", "Graphics", "الرسوميات", true, true, true, 5,
                                        opt("INTEGRATED", "Integrated GPU", "كرت مدمج"),
                                        opt("RTX_4060", "NVIDIA RTX 4060", "RTX 4060"),
                                        opt("RTX_4070", "NVIDIA RTX 4070", "RTX 4070"),
                                        opt("RTX_4080_PLUS", "NVIDIA RTX 4080 / 4090", "RTX 4080+")),
                                enm("refresh_rate_hz", "Refresh rate", "معدل التحديث", "Display", "الشاشة", false, true, true, 6,
                                        opt("60", "60 Hz", "60 هرتز"), opt("120", "120 Hz", "120 هرتز"),
                                        opt("165", "165 Hz", "165 هرتز"), opt("240", "240 Hz", "240 هرتز")),
                                num("battery_hours", "Battery runtime", "عمر البطارية", "Power", "الطاقة", "hrs", "ساعات", false, false, true, "2", "30", 7)
                        )),
                template("tv-specs", "4K & OLED TV specifications", "مواصفات شاشات التلفزيون",
                        "Panel technology, HDR formats, HDMI 2.1, and smart OS.", "نوع اللوحة وتقنيات HDR ومنافذ HDMI.", now, List.of(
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
                                multi("hdr_formats", "HDR formats", "تنسيقات HDR", "Picture", "الصورة", false, true, true, 5,
                                        opt("DOLBY_VISION", "Dolby Vision", "دولبي فيجن"),
                                        opt("HDR10_PLUS", "HDR10+", "HDR10+"),
                                        opt("HLG", "HLG", "HLG")),
                                num("hdmi_2_1_ports", "HDMI 2.1 ports", "منافذ HDMI 2.1", "Connectivity", "الاتصال", null, null, false, true, true, "0", "4", 6),
                                txt("smart_os", "Smart TV platform", "نظام التشغيل الذكي", "Software", "النظام", false, false, true, 7)
                        )),
                template("refrigerator-specs", "Refrigerator specifications", "مواصفات الثلاجات",
                        "Liter capacity, inverter compressor, no-frost, and energy rating.", "السعة باللتر وكمبريسور الإنفرتر وكفاءة الطاقة.", now, List.of(
                                num("capacity_liters", "Total capacity", "السعة الإجمالية", "Capacity", "السعة", "L", "لتر", true, true, true, "100", "900", 1),
                                bool("no_frost", "No-Frost cooling", "تبريد نوفروست", "Cooling", "التبريد", true, true, true, 2),
                                bool("inverter_compressor", "Digital inverter compressor", "كمبريسور إنفرتر", "Efficiency", "الكفاءة", true, true, true, 3),
                                enm("energy_class", "Energy efficiency class", "فئة كفاءة الطاقة", "Efficiency", "الكفاءة", true, true, true, 4,
                                        opt("A_PLUS_PLUS", "A++", "A++"),
                                        opt("A_PLUS", "A+", "A+"),
                                        opt("A", "A", "A"),
                                        opt("B", "B", "B")),
                                enm("door_style", "Door configuration", "تصميم الأبواب", "Design", "التصميم", false, true, true, 5,
                                        opt("TOP_FREEZER", "Top freezer", "فريزر علوي"),
                                        opt("BOTTOM_FREEZER", "Bottom freezer", "فريزر سفلي"),
                                        opt("SIDE_BY_SIDE", "Side-by-side", "بابين متجاورين"),
                                        opt("FRENCH_DOOR", "Multi-door / French", "متعدد الأبواب"))
                        )),
                template("microwave-specs", "Microwave & oven specifications", "مواصفات الميكروويف والأفران",
                        "Cavity capacity, wattage, grill function, and control style.", "السعة والقوة الكهربائية والشواية ولوحة التحكم.", now, List.of(
                                num("capacity_liters", "Chamber capacity", "السعة الداخلية", "Capacity", "السعة", "L", "لتر", true, true, true, "15", "80", 1),
                                num("power_watts", "Output power", "القدرة الكهربائية", "Performance", "الأداء", "W", "وات", true, true, true, "600", "3500", 2),
                                bool("has_grill", "Built-in grill", "شواية مدمجة", "Features", "المزايا", false, true, true, 3),
                                enm("control_type", "Control panel", "لوحة التحكم", "Design", "التصميم", true, true, false, 4,
                                        opt("DIGITAL_TOUCH", "Digital touch", "شاشة لمس رقمية"),
                                        opt("DIAL_DIGITAL", "Dial + Digital", "أقراص وشاشة رقمية"),
                                        opt("MECHANICAL", "Mechanical dials", "ميكانيكي"))
                        )),
                template("audio-specs", "Audio & earbud specifications", "مواصفات الصوتيات والسماعات",
                        "Form factor, ANC support, wireless standard, and playtime.", "نوع التصميم وعزل الضوضاء والبلوتوث وعمر البطارية.", now, List.of(
                                enm("form_factor", "Form factor", "نوع التصميم", "Design", "التصميم", true, true, true, 1,
                                        opt("IN_EAR_TWS", "True wireless earbuds", "سماعة أذن لاسلكية"),
                                        opt("OVER_EAR", "Over-ear headphones", "سماعة رأس"),
                                        opt("SMART_SPEAKER", "Wi-Fi / Smart speaker", "مكبر صوت ذكي"),
                                        opt("SOUNDBAR", "TV Soundbar", "ساوند بار")),
                                bool("active_noise_cancelling", "Active noise cancelling (ANC)", "عزل ضوضاء نشط", "Audio", "الصوت", true, true, true, 2),
                                num("battery_hours", "Total playtime", "ساعات التشغيل", "Power", "الطاقة", "hrs", "ساعات", false, true, true, "3", "120", 3),
                                txt("bluetooth_version", "Wireless / Bluetooth version", "إصدار الاتصال", "Connectivity", "الاتصال", false, false, true, 4),
                                enm("water_resistance", "Water / sweat rating", "مقاومة الماء والعرق", "Durability", "المتانة", false, true, false, 5,
                                        opt("NONE", "None", "لا يوجد"),
                                        opt("IPX4", "IPX4 Splash resistant", "IPX4 مقاوم للرذاذ"),
                                        opt("IPX7", "IPX7 Waterproof", "IPX7 مقاوم للماء"))
                        )),
                template("gaming-specs", "Gaming hardware specifications", "مواصفات أجهزة الألعاب",
                        "Platform ecosystem, internal SSD storage, video output, and wireless.", "المنصة ومساحة التخزين ودقة العرض والتوصيل.", now, List.of(
                                enm("platform", "Gaming platform", "منصة الألعاب", "Platform", "المنصة", true, true, true, 1,
                                        opt("PS5", "PlayStation 5", "بلايستيشن 5"),
                                        opt("XBOX_SERIES", "Xbox Series X/S", "إكس بوكس"),
                                        opt("NINTENDO", "Nintendo Switch", "نينتندو سويتش"),
                                        opt("PC_MULTI", "PC / Multi-platform", "كمبيوتر ومنصات متعددة")),
                                num("storage_gb", "Built-in storage", "مساحة التخزين", "Storage", "التخزين", "GB", "جيجابايت", false, true, true, "0", "4096", 2),
                                enm("max_output_resolution", "Max video output", "أقصى دقة عرض", "Display", "العرض", false, true, true, 3,
                                        opt("1080P", "1080p Full HD", "1080p"),
                                        opt("4K_120HZ", "4K 120Hz HDR", "4K 120Hz"),
                                        opt("8K_SUPPORT", "8K Output Capable", "8K")),
                                bool("wireless_connectivity", "Wireless / Wi-Fi / Bluetooth", "اتصال لاسلكي", "Connectivity", "الاتصال", false, true, false, 4)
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
                        "5G Android & iOS flagships, wearables, and official accessories.", "هواتف 5G رائدة وساعات ذكية بضمان رسمي.",
                        "smartphone", tIds.get("smartphone-specs"), 1, now),
                cat(laptopsId, "laptops", null, List.of(), 1, "Laptops and PCs", "لابتوب وكمبيوتر",
                        "Ultrabooks, creator notebooks, and RTX gaming laptops.", "أجهزة ألترابوك ولابتوب للألعاب والأعمال.",
                        "laptop", tIds.get("laptop-specs"), 2, now),
                cat(tvsId, "tvs", null, List.of(), 1, "4K OLED TVs", "شاشات 4K OLED",
                        "Cinema-grade 4K OLED, QD-OLED, and Neo QLED smart televisions.", "شاشات سينمائية بدقة 4K OLED وNeo QLED.",
                        "tv", tIds.get("tv-specs"), 3, now),
                cat(appliancesId, "appliances", null, List.of(), 1, "Home appliances", "الأجهزة المنزلية",
                        "Inverter refrigerators, microwaves, and built-in kitchen tech.", "ثلاجات إنفرتر وميكروويف وأجهزة مطبخ حديثة.",
                        "appliance", null, 4, now),
                cat(audioId, "audio", null, List.of(), 1, "Audio and earbuds", "السماعات والصوتيات",
                        "Noise-cancelling earbuds, spatial speakers, and home audio.", "سماعات عزل ضوضاء ومكبرات صوت ذكية.",
                        "audio", tIds.get("audio-specs"), 5, now),
                cat(gamingId, "gaming", null, List.of(), 1, "Gaming hardware", "أجهزة الألعاب",
                        "Next-gen consoles, bundles, and pro wireless controllers.", "منصات ألعاب الجيل الجديد وأذرع التحكم.",
                        "gaming", tIds.get("gaming-specs"), 6, now),

                // Level 2 Categories (inheriting unless overridden)
                cat(flagshipPhonesId, "flagship-phones", phonesId, List.of(phonesId), 2, "Flagship phones", "هواتف رائدة",
                        "Pro-camera flagship devices from Apple, Samsung, and Xiaomi.", "أقوى هواتف الفئة الرائدة بضمان الوكيل.",
                        "smartphone", null, 1, now),
                cat(uuid("cat-smartwatches"), "smartwatches", phonesId, List.of(phonesId), 2, "Smartwatches", "ساعات ذكية",
                        "Rugged GPS & cellular wearables for fitness and daily productivity.", "ساعات ذكية رياضية ومقاومة للماء.",
                        "smartwatch", tIds.get("smartwatch-specs"), 2, now),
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
