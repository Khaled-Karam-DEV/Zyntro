package com.zyntro.api.product.seed;

import com.zyntro.api.product.domain.ProductKeyFeatureGroup;
import com.zyntro.api.product.domain.ProductWarranty;
import com.zyntro.api.product.seed.ProductSeedCatalog.CatalogCtx;
import com.zyntro.api.product.seed.ProductSeedCatalog.SeedProductEntry;
import com.zyntro.api.product.seed.ProductSeedCatalog.SpecVar;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.zyntro.api.product.seed.ProductSeedCatalog.buildProduct;
import static com.zyntro.api.product.seed.ProductSeedCatalog.distributorWarranty;
import static com.zyntro.api.product.seed.ProductSeedCatalog.kf;
import static com.zyntro.api.product.seed.ProductSeedCatalog.officialWarranty;
import static com.zyntro.api.product.seed.ProductSeedCatalog.opt;
import static com.zyntro.api.product.seed.ProductSeedCatalog.var;

/** Realistic 2026 Egypt catalog definitions for Tracks 1-4: Smartphones (20), Smartwatches (20), Laptops (20), TVs (20). */
final class SeedProductBlueprintsA {

    private SeedProductBlueprintsA() {
    }

    static void appendTracks1To4(List<SeedProductEntry> out, CatalogCtx ctx) {
        addPhones(out, ctx);
        addSmartwatches(out, ctx);
        addLaptops(out, ctx);
        addTvs(out, ctx);
    }

    private record ColorOpt(String code, String en, String ar) {}

    private record PhoneSpec(
            String slug, String cat, String brand, String model, String nameEn, String nameAr,
            String shortEn, String shortAr, boolean featured,
            double screen, String panel, String resolution, String hz,
            String os, String chipset, int ram, int storage,
            int camMp, String rearCam, String frontCam, String zoom, String video,
            int batt, String charging, boolean is5g, boolean dualSim, String simType,
            String portType, String connectivity, String dimensions,
            String extraEn, String extraAr,
            int basePrice, Integer comparePrice, String varMode, boolean hasWarranty
    ) {}

    private static void addPhones(List<SeedProductEntry> out, CatalogCtx ctx) {
        List<PhoneSpec> rows = new ArrayList<>(20);
        rows.addAll(buildPhoneBatch1());
        rows.addAll(buildPhoneBatch2());

        for (int i = 0; i < rows.size(); i++) {
            PhoneSpec p = rows.get(i);
            String brandEn = capitalizeBrand(p.brand());
            ProductWarranty w = p.hasWarranty()
                    ? (i % 5 == 4 ? distributorWarranty(12) : officialWarranty(12, brandEn, brandEn))
                    : null;

            List<SpecVar> vars = buildPhoneVariants(p, i);

            Map<String, Object> specs = new LinkedHashMap<>();
            specs.put("screen_size_inch", p.screen());
            specs.put("display_type", p.panel());
            specs.put("display_resolution", p.resolution());
            specs.put("refresh_rate_hz", p.hz());
            specs.put("operating_system", p.os());
            specs.put("chipset", p.chipset());
            specs.put("ram_gb", p.ram());
            specs.put("storage_gb", p.storage());
            specs.put("camera_mp", p.camMp());
            specs.put("primary_camera_detail", p.rearCam());
            specs.put("front_camera", p.frontCam());
            specs.put("zoom_capability", p.zoom());
            specs.put("video_capture", p.video());
            specs.put("battery_mah", p.batt());
            specs.put("charging_type", p.charging());
            specs.put("network_5g", p.is5g());
            specs.put("network", p.is5g() ? "5G" : "4G LTE");
            specs.put("dual_sim", p.dualSim());
            specs.put("sim_type", p.simType());
            specs.put("number_of_sim", p.dualSim() ? "Dual-SIM" : "Single-SIM");
            specs.put("port_type", p.portType());
            specs.put("connectivity", p.connectivity());
            specs.put("dimensions", p.dimensions());

            List<ProductKeyFeatureGroup> features = List.of(
                    kf("Display", "الشاشة",
                            List.of(
                                    p.screen() + "\" " + formatPanelName(p.panel()) + " (" + p.resolution() + ")",
                                    p.hz() + " Hz refresh rate with crisp outdoor HDR visibility"
                            ),
                            List.of(
                                    "شاشة " + p.screen() + "\" بتقنية " + formatPanelName(p.panel()) + " ودقة " + p.resolution(),
                                    "معدل تحديث " + p.hz() + " Hz لعرض سلس وواضح تحت أشعة الشمس"
                            )),
                    kf("Processor", "المعالج والأداء",
                            List.of(
                                    p.chipset() + " flagship architecture",
                                    p.ram() + " GB RAM + " + formatStorage(p.storage()) + " fast internal storage",
                                    p.os() + " with optimized thermal management"
                            ),
                            List.of(
                                    "معالج " + p.chipset() + " عالي الأداء",
                                    "ذاكرة " + p.ram() + " GB RAM مع سعة تخزين " + formatStorage(p.storage()),
                                    "نظام التشغيل " + p.os() + " بأداء مستقر وسلس"
                            )),
                    kf("Rear Camera", "الكاميرا الخلفية",
                            List.of(
                                    p.rearCam(),
                                    "Zoom: " + p.zoom(),
                                    "Video: " + p.video()
                            ),
                            List.of(
                                    "نظام الكاميرا الخلفية: " + p.rearCam(),
                                    "التقريب: " + p.zoom(),
                                    "تصوير الفيديو: " + p.video()
                            )),
                    kf("Front Camera", "الكاميرا الأمامية",
                            List.of(p.frontCam() + " selfie camera with portrait HDR"),
                            List.of("كاميرا أمامية " + p.frontCam() + " لصور سيلفي واضحة ومكالمات الفيديو")),
                    kf("Battery Capacity", "البطارية والشحن",
                            List.of(
                                    p.batt() + " mAh all-day battery capacity",
                                    "Charging: " + p.charging()
                            ),
                            List.of(
                                    "بطارية بسعة " + p.batt() + " mAh تدوم طوال اليوم",
                                    "الشحن: " + p.charging()
                            )),
                    kf("Connectivity", "الاتصال والشبكات",
                            List.of(
                                    (p.is5g() ? "5G high-speed cellular" : "4G LTE cellular") + " with " + (p.dualSim() ? "Dual-SIM (" + p.simType() + ")" : p.simType()),
                                    p.connectivity() + " via " + p.portType()
                            ),
                            List.of(
                                    "دعم " + (p.is5g() ? "شبكات 5G" : "شبكات 4G LTE") + " مع " + (p.dualSim() ? "شريحتي اتصال " : "شريحة ") + p.simType(),
                                    p.connectivity() + " عبر منفذ " + p.portType()
                            )),
                    kf("Other Features", "مزايا إضافية",
                            List.of(p.extraEn(), "Dimensions: " + p.dimensions()),
                            List.of(p.extraAr(), "الأبعاد: " + p.dimensions()))
            );

            String descEn = p.shortEn() + " Powered by " + p.chipset() + ", " + p.os() + ", and " + p.charging()
                    + " charging in a precision " + p.dimensions() + " chassis.";
            String descAr = p.shortAr() + " يعمل بمعالج " + p.chipset() + " ونظام " + p.os()
                    + " مع بطارية " + p.batt() + " mAh وشحن " + p.charging() + ".";

            out.add(buildProduct(ctx, "phones", p.slug(), p.cat(), p.brand(), p.model(),
                    p.nameEn(), p.nameAr(), p.shortEn(), p.shortAr(), descEn, descAr, p.featured(),
                    p.screen() + "\" · " + p.ram() + " GB RAM · " + formatStorage(p.storage()) + " · " + p.hz() + " Hz",
                    specs, features, w, vars));
        }
    }

    private static List<PhoneSpec> buildPhoneBatch1() {
        return List.of(
                new PhoneSpec("samsung-galaxy-s26-ultra", "5g-flagships", "samsung", "SM-S948B",
                        "Samsung Galaxy S26 Ultra 5G", "هاتف Samsung Galaxy S26 Ultra 5G",
                        "6.9\" QHD+ Dynamic AMOLED 2X 120 Hz, Snapdragon 8 Elite Gen 5, 200 MP Quad Camera & S Pen.",
                        "شاشة QHD+ Dynamic AMOLED 2X مقاس 6.9 بوصة 120 Hz ومعالج Snapdragon 8 Elite Gen 5 وكاميرا 200 MP وقلم S Pen.",
                        true, 6.9, "LTPO_OLED", "3120x1440", "120",
                        "Android 16", "Snapdragon 8 Elite Gen 5 Octa-Core", 12, 512,
                        200, "Quad 200 MP + 50 MP + 50 MP + 10 MP, OIS", "12 MP, F2.2",
                        "3x & 5x Optical, Digital up to 100x", "UHD 8K @30fps",
                        5000, "Wired 60W + Wireless 25W", true, true, "Nano-SIM", "Type-C",
                        "Wi-Fi 7, Bluetooth 6.0, NFC, USB Type-C 3.2 Gen 1", "163.6 x 78.1 x 7.9 mm",
                        "Built-in S Pen, hardware Privacy Display, Ultrasonic fingerprint sensor, and IP68 resistance",
                        "قلم S Pen مدمج وميزة Privacy Display لحماية الخصوصية وبصمة Ultrasonic ومقاومة ماء IP68",
                        72799, 85999, "S26_ULTRA", true),
                new PhoneSpec("iphone-16-pro-max", "5g-flagships", "apple", "A3296",
                        "Apple iPhone 16 Pro Max 5G", "هاتف Apple iPhone 16 Pro Max 5G",
                        "6.9\" Super Retina XDR LTPO OLED 120 Hz, A18 Pro chip, 48 MP Fusion + 5x Telephoto.",
                        "شاشة Super Retina XDR 6.9 بوصة 120 Hz ومعالج A18 Pro وكاميرا 48 MP وتقريب بصري 5x.",
                        true, 6.9, "LTPO_OLED", "2868x1320", "120",
                        "iOS 18", "Apple A18 Pro (3nm 6-Core)", 8, 256,
                        48, "Triple 48 MP Fusion + 48 MP Ultra-Wide + 12 MP 5x Telephoto, OIS", "12 MP TrueDepth, F1.9",
                        "5x Optical, Digital up to 25x", "4K Dolby Vision @120fps",
                        4685, "Wired 30W PD + MagSafe 25W Wireless", true, true, "Nano-SIM + eSIM", "Type-C",
                        "Wi-Fi 7, Bluetooth 5.3, NFC, UWB Gen 2, USB 3.2 Gen 2", "163.0 x 77.6 x 8.25 mm",
                        "Grade 5 Titanium frame, Camera Control button, Face ID, and IP68 water resistance",
                        "هيكل Grade 5 Titanium وزر Camera Control ومستشعر Face ID ومقاومة ماء IP68",
                        107999, 112999, "SINGLE_RAM_256_512", true),
                new PhoneSpec("iphone-16-pro", "5g-flagships", "apple", "A3293",
                        "Apple iPhone 16 Pro 5G", "هاتف Apple iPhone 16 Pro 5G",
                        "6.3\" LTPO OLED 120 Hz, A18 Pro chip, Grade 5 Titanium & 4K 120fps Dolby Vision.",
                        "شاشة LTPO OLED 6.3 بوصة 120 Hz ومعالج A18 Pro وتصميم Titanium وتصوير 4K 120fps.",
                        true, 6.3, "LTPO_OLED", "2622x1206", "120",
                        "iOS 18", "Apple A18 Pro (3nm 6-Core)", 8, 256,
                        48, "Triple 48 MP Fusion + 48 MP Ultra-Wide + 12 MP 5x Telephoto, OIS", "12 MP TrueDepth, F1.9",
                        "5x Optical, Digital up to 25x", "4K Dolby Vision @120fps",
                        3582, "Wired 30W PD + MagSafe 25W Wireless", true, true, "Nano-SIM + eSIM", "Type-C",
                        "Wi-Fi 7, Bluetooth 5.3, NFC, UWB Gen 2, USB 3.2 Gen 2", "149.6 x 71.5 x 8.25 mm",
                        "Camera Control capacitive button, Studio-quality 4-mic array, and IP68 protection",
                        "زر Camera Control للتحكم السريع بالكاميرا و4 ميكروفونات استوديو ومقاومة IP68",
                        86999, 99999, "SINGLE_RAM_128_256", true),
                new PhoneSpec("iphone-16-plus", "5g-flagships", "apple", "A3290",
                        "Apple iPhone 16 Plus 5G", "هاتف Apple iPhone 16 Plus 5G",
                        "6.7\" Super Retina XDR OLED, A18 chip, Action button & all-day 4674 mAh battery.",
                        "شاشة Super Retina XDR 6.7 بوصة ومعالج A18 وبطارية 4674 mAh تدوم طوال اليوم.",
                        false, 6.7, "OLED", "2796x1290", "60",
                        "iOS 18", "Apple A18 (3nm 6-Core)", 8, 128,
                        48, "Dual 48 MP Fusion + 12 MP Ultra-Wide, OIS", "12 MP TrueDepth, F1.9",
                        "2x Optical-Quality, Digital up to 10x", "4K Dolby Vision @60fps",
                        4674, "Wired 25W PD + MagSafe 25W Wireless", true, true, "Nano-SIM + eSIM", "Type-C",
                        "Wi-Fi 7, Bluetooth 5.3, NFC, UWB Gen 2, USB-C 2.0", "160.9 x 77.8 x 7.8 mm",
                        "Aerospace-grade aluminum chassis, Camera Control, Ceramic Shield front, IP68",
                        "هيكل ألومنيوم متين وزجاج Ceramic Shield وزر Camera Control ومقاومة IP68",
                        58999, 69499, "SINGLE_RAM_128_256", true),
                new PhoneSpec("iphone-16-128gb", "5g-flagships", "apple", "A3287",
                        "Apple iPhone 16 128 GB 5G", "هاتف Apple iPhone 16 128 GB 5G",
                        "6.1\" Super Retina XDR OLED, A18 chip, Camera Control & 48 MP Fusion camera.",
                        "شاشة OLED 6.1 بوصة مع معالج A18 وكاميرا 48 MP Fusion وسعة 128 GB.",
                        false, 6.1, "OLED", "2556x1179", "60",
                        "iOS 18", "Apple A18 (3nm 6-Core)", 8, 128,
                        48, "Dual 48 MP Fusion + 12 MP Ultra-Wide, OIS", "12 MP TrueDepth, F1.9",
                        "2x Optical-Quality, Digital up to 10x", "4K Dolby Vision @60fps",
                        3561, "Wired 25W PD + MagSafe 25W Wireless", true, true, "Nano-SIM + eSIM", "Type-C",
                        "Wi-Fi 7, Bluetooth 5.3, NFC, UWB Gen 2, USB-C 2.0", "147.6 x 71.6 x 7.8 mm",
                        "Dynamic Island, Action button, Apple Intelligence ready, and IP68 water resistance",
                        "شاشة Dynamic Island وزر Action button ودعم Apple Intelligence ومقاومة IP68",
                        51999, 54999, "SINGLE_CONFIG", true),
                new PhoneSpec("iphone-15-pro-max-clearance", "flagship-phones", "apple", "A3106",
                        "Apple iPhone 15 Pro Max 256 GB", "هاتف Apple iPhone 15 Pro Max 256 GB",
                        "6.7\" LTPO OLED 120 Hz, A17 Pro chip, 5x Tetraprism telephoto & Titanium body.",
                        "شاشة LTPO OLED 6.7 بوصة 120 Hz ومعالج A17 Pro وتقريب بصري 5x وهيكل Titanium.",
                        false, 6.7, "LTPO_OLED", "2796x1290", "120",
                        "iOS 18", "Apple A17 Pro (3nm)", 8, 256,
                        48, "Triple 48 MP Main + 12 MP 5x Telephoto + 12 MP Ultra-Wide, OIS", "12 MP TrueDepth, F1.9",
                        "5x Optical, Digital up to 25x", "4K ProRes Log @60fps",
                        4441, "Wired 27W PD + MagSafe 15W Wireless", true, true, "Nano-SIM + eSIM", "Type-C",
                        "Wi-Fi 6E, Bluetooth 5.3, NFC, USB 3.2 Gen 2 (10 Gbps)", "159.9 x 76.7 x 8.25 mm",
                        "Customizable Action button, ProRes external USB-C recording, IP68 protection",
                        "زر Action button قابل للتخصيص وتسجيل ProRes عبر USB-C ومقاومة IP68",
                        79999, 89999, "SINGLE_CONFIG", false),
                new PhoneSpec("iphone-15-5g", "5g-flagships", "apple", "A3090",
                        "Apple iPhone 15 5G", "هاتف Apple iPhone 15 5G",
                        "6.1\" Dynamic Island Super Retina OLED, A16 Bionic, 48 MP main camera & USB-C.",
                        "شاشة Dynamic Island OLED 6.1 بوصة مع معالج A16 Bionic وكاميرا 48 MP ومنفذ USB-C.",
                        false, 6.1, "OLED", "2556x1179", "60",
                        "iOS 18", "Apple A16 Bionic (4nm)", 6, 128,
                        48, "Dual 48 MP Main + 12 MP Ultra-Wide, Sensor-Shift OIS", "12 MP TrueDepth, F1.9",
                        "2x Optical-Quality, Digital up to 10x", "4K HDR @60fps",
                        3349, "Wired 20W PD + MagSafe 15W Wireless", true, true, "Nano-SIM + eSIM", "Type-C",
                        "Wi-Fi 6, Bluetooth 5.3, NFC, UWB Gen 2, USB-C 2.0", "147.6 x 71.6 x 7.8 mm",
                        "Color-infused back glass, Ceramic Shield, Face ID, and IP68 protection",
                        "زجاج خلفي ملون مدمج وطبقة Ceramic Shield ومستشعر Face ID ومقاومة IP68",
                        42999, 45999, "SINGLE_RAM_128_256", true),
                new PhoneSpec("iphone-14-128gb", "flagship-phones", "apple", "A2882",
                        "Apple iPhone 14 128 GB 5G", "هاتف Apple iPhone 14 128 GB 5G",
                        "6.1\" Super Retina XDR OLED, A15 Bionic, Photonic Engine & Crash Detection.",
                        "شاشة OLED 6.1 بوصة ومعالج A15 Bionic ومحرك Photonic Engine وسعة 128 GB.",
                        false, 6.1, "OLED", "2532x1170", "60",
                        "iOS 18", "Apple A15 Bionic (5-Core GPU)", 6, 128,
                        12, "Dual 12 MP Wide + 12 MP Ultra-Wide, Sensor-Shift OIS", "12 MP TrueDepth, F1.9",
                        "2x Optical Zoom Out, Digital up to 5x", "4K Dolby Vision @60fps",
                        3279, "Wired 20W PD + MagSafe 15W Wireless", true, true, "Nano-SIM + eSIM", "Lightning",
                        "Wi-Fi 6, Bluetooth 5.3, NFC, Lightning", "146.7 x 71.5 x 7.8 mm",
                        "Action Mode video stabilization, Ceramic Shield, and IP68 water resistance",
                        "تثبيت فيديو Action Mode وزجاج Ceramic Shield ومقاومة الماء IP68",
                        33999, null, "SINGLE_CONFIG", false),
                new PhoneSpec("samsung-galaxy-s24-ultra", "5g-flagships", "samsung", "SM-S928B",
                        "Samsung Galaxy S24 Ultra 5G", "هاتف Samsung Galaxy S24 Ultra 5G",
                        "6.8\" QHD+ LTPO AMOLED 120 Hz, Snapdragon 8 Gen 3, S Pen & 200 MP camera.",
                        "شاشة QHD+ LTPO AMOLED 6.8 بوصة 120 Hz ومعالج Snapdragon 8 Gen 3 وقلم S Pen وكاميرا 200 MP.",
                        true, 6.8, "LTPO_OLED", "3120x1440", "120",
                        "Android 15", "Snapdragon 8 Gen 3 for Galaxy Octa-Core", 12, 256,
                        200, "Quad 200 MP + 50 MP 5x + 10 MP 3x + 12 MP Ultra-Wide, OIS", "12 MP Dual Pixel, F2.2",
                        "3x & 5x Optical, Digital up to 100x", "UHD 8K @30fps",
                        5000, "Wired 45W + Wireless 15W", true, true, "Nano-SIM + eSIM", "Type-C",
                        "Wi-Fi 7, Bluetooth 5.3, NFC, UWB, USB Type-C 3.2", "162.3 x 79.0 x 8.6 mm",
                        "Titanium armor frame, Gorilla Glass Armor, integrated S Pen, Galaxy AI & IP68",
                        "إطار Titanium وزجاج Gorilla Armor وقلم S Pen مدمج وGalaxy AI ومقاومة IP68",
                        64999, 71999, "SINGLE_RAM_256_512", true),
                new PhoneSpec("samsung-galaxy-s24-plus", "5g-flagships", "samsung", "SM-S926B",
                        "Samsung Galaxy S24+ 5G", "هاتف Samsung Galaxy S24+ 5G",
                        "6.7\" QHD+ LTPO AMOLED 120 Hz with 12 GB RAM, Galaxy AI & 4900 mAh battery.",
                        "شاشة QHD+ 6.7 بوصة 120 Hz مع 12 GB RAM ومزايا Galaxy AI وبطارية 4900 mAh.",
                        false, 6.7, "LTPO_OLED", "3120x1440", "120",
                        "Android 15", "Exynos 2400 Deca-Core", 12, 256,
                        50, "Triple 50 MP Wide OIS + 10 MP 3x Telephoto + 12 MP Ultra-Wide", "12 MP Dual Pixel, F2.2",
                        "3x Optical, Digital up to 30x", "UHD 8K @30fps",
                        4900, "Wired 45W + Wireless 15W", true, true, "Nano-SIM + eSIM", "Type-C",
                        "Wi-Fi 6E, Bluetooth 5.3, NFC, USB Type-C 3.2", "158.5 x 75.9 x 7.7 mm",
                        "Armor Aluminum frame, Ultrasonic fingerprint, Circle to Search, and IP68 rating",
                        "إطار Armor Aluminum وبصمة Ultrasonic وميزة Circle to Search ومقاومة IP68",
                        45999, null, "SINGLE_RAM_256_512", true)
        );
    }

    private static List<PhoneSpec> buildPhoneBatch2() {
        return List.of(
                new PhoneSpec("samsung-galaxy-s24", "5g-flagships", "samsung", "SM-S921B",
                        "Samsung Galaxy S24 5G", "هاتف Samsung Galaxy S24 5G",
                        "Compact 6.2\" FHD+ LTPO AMOLED 120 Hz flagship with 50 MP triple camera.",
                        "تصميم مدمج 6.2 بوصة LTPO AMOLED 120 Hz مع كاميرا ثلاثية 50 MP و5G.",
                        false, 6.2, "LTPO_OLED", "2340x1080", "120",
                        "Android 15", "Exynos 2400 Deca-Core", 8, 256,
                        50, "Triple 50 MP Wide OIS + 10 MP 3x Telephoto + 12 MP Ultra-Wide", "12 MP Dual Pixel, F2.2",
                        "3x Optical, Digital up to 30x", "UHD 8K @30fps",
                        4000, "Wired 25W + Wireless 15W", true, true, "Nano-SIM + eSIM", "Type-C",
                        "Wi-Fi 6E, Bluetooth 5.3, NFC, USB Type-C 3.2", "147.0 x 70.6 x 7.6 mm",
                        "2600-nit peak display, Ultrasonic fingerprint, Galaxy AI Live Translate, IP68",
                        "سطوع حتى 2600 nits وبصمة Ultrasonic وترجمة فورية Galaxy AI ومقاومة IP68",
                        36999, 39999, "SINGLE_RAM_128_256", true),
                new PhoneSpec("samsung-galaxy-z-fold6", "flagship-phones", "samsung", "SM-F956B",
                        "Samsung Galaxy Z Fold6 5G", "هاتف Samsung Galaxy Z Fold6 5G",
                        "7.6\" foldable Dynamic AMOLED 2X 120 Hz dual-screen powerhouse with Snapdragon 8 Gen 3.",
                        "شاشة قابلة للطي 7.6 بوصة 120 Hz مع معالج Snapdragon 8 Gen 3 وذاكرة 12 GB RAM.",
                        true, 7.6, "LTPO_OLED", "2160x1856", "120",
                        "Android 15", "Snapdragon 8 Gen 3 for Galaxy Octa-Core", 12, 512,
                        50, "Triple 50 MP Wide OIS + 10 MP 3x Telephoto + 12 MP Ultra-Wide", "10 MP Cover + 4 MP Under-Display",
                        "3x Optical, Digital up to 30x", "UHD 8K @30fps",
                        4400, "Wired 25W + Wireless 15W", true, true, "Nano-SIM + eSIM", "Type-C",
                        "Wi-Fi 6E, Bluetooth 5.3, NFC, UWB, USB Type-C 3.2", "153.5 x 132.6 x 5.6 mm",
                        "Armor Aluminum Flex Hinge, S Pen Fold Edition support, and IP48 rating",
                        "مفصل Flex Hinge متين من Armor Aluminum ودعم قلم S Pen ومقاومة IP48",
                        82999, 96999, "SINGLE_RAM_256_512_OOS", true),
                new PhoneSpec("samsung-galaxy-z-flip6", "flagship-phones", "samsung", "SM-F741B",
                        "Samsung Galaxy Z Flip6 5G", "هاتف Samsung Galaxy Z Flip6 5G",
                        "6.7\" foldable LTPO AMOLED 120 Hz pocket flagship with 50 MP sensor & 12 GB RAM.",
                        "هاتف قابل للطي 6.7 بوصة 120 Hz مع 12 GB RAM وكاميرا رئيسية 50 MP.",
                        false, 6.7, "LTPO_OLED", "2640x1080", "120",
                        "Android 15", "Snapdragon 8 Gen 3 for Galaxy Octa-Core", 12, 256,
                        50, "Dual 50 MP Wide OIS + 12 MP Ultra-Wide", "10 MP, F2.2",
                        "2x Optical-Quality, Digital up to 10x", "4K UHD @60fps",
                        4000, "Wired 25W + Wireless 15W", true, true, "Nano-SIM + eSIM", "Type-C",
                        "Wi-Fi 6E, Bluetooth 5.3, NFC, USB Type-C 3.2", "165.1 x 71.9 x 6.9 mm",
                        "3.4\" Super AMOLED FlexWindow cover screen, vapor chamber cooling, IP48",
                        "شاشة خارجية FlexWindow مقاس 3.4 بوصة وتبريد بغرفة البخار ومقاومة IP48",
                        51999, 56499, "SINGLE_CONFIG", true),
                new PhoneSpec("samsung-galaxy-a55-5g", "5g-flagships", "samsung", "SM-A556E",
                        "Samsung Galaxy A55 5G", "هاتف Samsung Galaxy A55 5G",
                        "6.6\" Super AMOLED 120 Hz metal-frame 5G smartphone with 50 MP OIS camera.",
                        "شاشة Super AMOLED 6.6 بوصة 120 Hz وإطار معدني وكاميرا 50 MP OIS وبطارية 5000 mAh.",
                        false, 6.6, "OLED", "2340x1080", "120",
                        "Android 15", "Exynos 1480 Octa-Core", 8, 256,
                        50, "Triple 50 MP OIS + 12 MP Ultra-Wide + 5 MP Macro", "32 MP, F2.2",
                        "Digital Zoom up to 10x", "4K UHD @30fps",
                        5000, "Wired 25W Super Fast Charging", true, true, "Nano-SIM", "Type-C",
                        "Wi-Fi 6, Bluetooth 5.3, NFC, USB Type-C 2.0", "161.1 x 77.4 x 8.2 mm",
                        "Brushed metal frame, Gorilla Glass Victus+, Knox Vault, IP67 resistance",
                        "إطار معدني أنيق وزجاج Gorilla Glass Victus+ وحماية Knox Vault ومقاومة IP67",
                        20499, 24999, "SINGLE_RAM_128_256", true),
                new PhoneSpec("samsung-galaxy-a35-5g", "5g-flagships", "samsung", "SM-A356E",
                        "Samsung Galaxy A35 5G", "هاتف Samsung Galaxy A35 5G",
                        "6.6\" 120 Hz Super AMOLED display, IP67 protection, 50 MP OIS & 5000 mAh.",
                        "شاشة Super AMOLED 6.6 بوصة 120 Hz ومقاومة IP67 وكاميرا 50 MP OIS وبطارية 5000 mAh.",
                        false, 6.6, "OLED", "2340x1080", "120",
                        "Android 15", "Exynos 1380 Octa-Core", 8, 128,
                        50, "Triple 50 MP OIS + 8 MP Ultra-Wide + 5 MP Macro", "13 MP, F2.2",
                        "Digital Zoom up to 10x", "4K UHD @30fps",
                        5000, "Wired 25W Super Fast Charging", true, true, "Nano-SIM", "Type-C",
                        "Wi-Fi 6, Bluetooth 5.3, NFC, USB Type-C 2.0", "161.7 x 78.0 x 8.2 mm",
                        "Gorilla Glass Victus+ front, stereo Dolby Atmos speakers, IP67 waterproof",
                        "زجاج Gorilla Glass Victus+ وسماعات ستيريو Dolby Atmos ومقاومة IP67",
                        16499, null, "SINGLE_CONFIG", false),
                new PhoneSpec("xiaomi-14-ultra-5g", "flagship-phones", "xiaomi", "24030PN60G",
                        "Xiaomi 14 Ultra 5G Leica Optics", "هاتف Xiaomi 14 Ultra 5G",
                        "6.73\" WQHD+ LTPO AMOLED 120 Hz, Leica Quad 50 MP variable-aperture optics.",
                        "شاشة WQHD+ LTPO AMOLED 6.73 بوصة 120 Hz وعدسات Leica رباعية 50 MP.",
                        true, 6.73, "LTPO_OLED", "3200x1440", "120",
                        "Android 15 (HyperOS)", "Snapdragon 8 Gen 3 Octa-Core", 16, 512,
                        50, "Leica Quad 50 MP 1-inch Variable Aperture + 5x + 3.2x + Ultra-Wide, OIS", "32 MP, F2.0",
                        "3.2x & 5x Optical, Digital up to 120x", "8K @30fps & 4K @120fps",
                        5000, "Wired 90W HyperCharge + 80W Wireless", true, true, "Nano-SIM", "Type-C",
                        "Wi-Fi 7, Bluetooth 5.4, NFC, IR Blaster, USB Type-C 3.2 Gen 2", "161.4 x 75.3 x 9.2 mm",
                        "Xiaomi Shield Glass, vegan leather back, stepless F1.63-F4.0 aperture, IP68",
                        "زجاج Xiaomi Shield وظهر جلد نباتي وفتحة عدسة متغيرة F1.63-F4.0 ومقاومة IP68",
                        56999, 65999, "MULTI_RAM_XIAOMI_14U", true),
                new PhoneSpec("xiaomi-14-5g", "5g-flagships", "xiaomi", "23127PN0CG",
                        "Xiaomi 14 5G Compact Flagship", "هاتف Xiaomi 14 5G",
                        "6.36\" 1.5K LTPO OLED 120 Hz, Snapdragon 8 Gen 3, Leica 50 MP & 90W HyperCharge.",
                        "شاشة LTPO OLED 6.36 بوصة 120 Hz مع Snapdragon 8 Gen 3 وشحن 90W HyperCharge.",
                        false, 6.36, "LTPO_OLED", "2670x1200", "120",
                        "Android 15 (HyperOS)", "Snapdragon 8 Gen 3 Octa-Core", 12, 512,
                        50, "Leica Triple 50 MP Light Fusion 900 OIS + 50 MP 3.2x + 50 MP Ultra-Wide", "32 MP, F2.0",
                        "3.2x Optical, Digital up to 60x", "8K @24fps & 4K @60fps HDR10+",
                        4610, "Wired 90W HyperCharge + 50W Wireless", true, true, "Nano-SIM + eSIM", "Type-C",
                        "Wi-Fi 7, Bluetooth 5.4, NFC, IR Blaster, USB Type-C 3.2 Gen 1", "152.8 x 71.5 x 8.2 mm",
                        "Compact one-handed flagship grip, IceLoop cooling, IP68 water resistance",
                        "تصميم مدمج مريح لليد مع تبريد IceLoop ومقاومة الماء والغبار IP68",
                        41999, null, "SINGLE_CONFIG", true),
                new PhoneSpec("xiaomi-14t-pro-5g", "5g-flagships", "xiaomi", "2407FPN8EG",
                        "Xiaomi 14T Pro 144 Hz 5G", "هاتف Xiaomi 14T Pro 144 Hz 5G",
                        "6.67\" 144 Hz CrystalRes AMOLED, Dimensity 9300+, Leica 50 MP & 120W HyperCharge.",
                        "شاشة AMOLED بتردد 144 Hz ومعالج Dimensity 9300+ وعدسات Leica وشحن 120W.",
                        false, 6.67, "OLED", "2712x1220", "144",
                        "Android 15 (HyperOS)", "MediaTek Dimensity 9300+ (4nm)", 12, 512,
                        50, "Leica Triple 50 MP Light Fusion 900 OIS + 50 MP Telephoto + 12 MP Ultra-Wide", "32 MP, F2.0",
                        "2.6x Optical, Digital up to 30x", "8K @30fps & 4K @60fps",
                        5000, "Wired 120W HyperCharge + 50W Wireless", true, true, "Nano-SIM + eSIM", "Type-C",
                        "Wi-Fi 7, Bluetooth 5.4, NFC, IR Blaster, USB Type-C 2.0", "160.4 x 75.1 x 8.39 mm",
                        "4000-nit peak AI display, titanium-inspired aluminum alloy frame, IP68",
                        "سطوع يصل إلى 4000 nits وإطار معدني متين ومقاومة الماء IP68",
                        32999, 37999, "MULTI_RAM_14T_PRO", true),
                new PhoneSpec("xiaomi-redmi-note-13-pro-plus", "flagship-phones", "xiaomi", "23090RA98G",
                        "Xiaomi Redmi Note 13 Pro+ 5G", "هاتف Xiaomi Redmi Note 13 Pro+ 5G",
                        "6.67\" curved 1.5K 120 Hz AMOLED, 200 MP OIS camera & 120W charger in box.",
                        "شاشة AMOLED منحنية 6.67 بوصة 120 Hz وكاميرا 200 MP OIS وشاحن 120W بالعلبة.",
                        false, 6.67, "OLED", "2712x1220", "120",
                        "Android 14 (HyperOS)", "MediaTek Dimensity 7200-Ultra (4nm)", 12, 512,
                        200, "Triple 200 MP OIS + 8 MP Ultra-Wide + 2 MP Macro", "16 MP, F2.4",
                        "4x In-Sensor Lossless Zoom, Digital up to 10x", "4K UHD @30fps",
                        5000, "Wired 120W HyperCharge (Full in 19 mins)", true, true, "Nano-SIM + eSIM", "Type-C",
                        "Wi-Fi 6, Bluetooth 5.3, NFC, IR Blaster, USB Type-C 2.0", "161.4 x 74.2 x 8.9 mm",
                        "Gorilla Glass Victus, dual stereo Dolby Atmos speakers, IP68 resistance",
                        "زجاج Gorilla Glass Victus وسماعات ستيريو Dolby Atmos ومقاومة IP68",
                        19999, 24500, "SINGLE_RAM_256_512", false),
                new PhoneSpec("xiaomi-poco-f6-pro-5g", "flagship-phones", "xiaomi", "23113RKC6G",
                        "Xiaomi POCO F6 Pro 5G", "هاتف Xiaomi POCO F6 Pro 5G",
                        "6.67\" WQHD+ 120 Hz Flow AMOLED gaming flagship with Snapdragon 8 Gen 2 & 120W charge.",
                        "شاشة WQHD+ 120 Hz للألعاب مع معالج Snapdragon 8 Gen 2 وشحن سريع 120W.",
                        false, 6.67, "OLED", "3200x1440", "120",
                        "Android 14 (HyperOS)", "Snapdragon 8 Gen 2 (4nm)", 16, 1024,
                        50, "Triple 50 MP Light Fusion 800 OIS + 8 MP Ultra-Wide + 2 MP Macro", "16 MP, F2.4",
                        "2x In-Sensor Zoom, Digital up to 10x", "8K @24fps & 4K @60fps",
                        5000, "Wired 120W HyperCharge", true, true, "Nano-SIM", "Type-C",
                        "Wi-Fi 7, Bluetooth 5.3, NFC, IR Blaster, USB Type-C 2.0", "160.9 x 75.0 x 8.21 mm",
                        "LiquidCool 4.0 IceLoop thermal system, 4000-nit peak AMOLED, 3840 Hz PWM",
                        "نظام تبريد LiquidCool 4.0 وشاشة ساطعة حتى 4000 nits بتردد PWM 3840 Hz",
                        26499, null, "MULTI_RAM_POCO_F6P", true)
        );
    }

    private static List<SpecVar> buildPhoneVariants(PhoneSpec p, int idx) {
        return switch (p.varMode()) {
            case "S26_ULTRA" -> {
                List<ColorOpt> colors = List.of(
                        new ColorOpt("BLK", "Black", "أسود"),
                        new ColorOpt("WHT", "White", "أبيض"),
                        new ColorOpt("VIO", "Cobalt Violet", "بنفسجي كوبالت"),
                        new ColorOpt("SKY", "Sky Blue", "أزرق سماوي")
                );
                List<SpecVar> list = new ArrayList<>();
                int[] stock256 = {9, 12, 6, 7};
                int[] stock512 = {11, 14, 8, 9};
                for (int c = 0; c < colors.size(); c++) {
                    ColorOpt col = colors.get(c);
                    list.add(var(p.model() + "-256-12-" + col.code(),
                            col.en() + " / 12 GB / 256 GB", col.ar() + " / 12 GB / 256 GB",
                            List.of(
                                    opt("Color", "اللون", col.en(), col.ar()),
                                    opt("RAM Size", "الذاكرة العشوائية", "12 GB", "12 GB"),
                                    opt("Storage Capacity", "سعة التخزين", "256 GB", "256 GB")
                            ), 72799, null, stock256[c], false));
                }
                for (int c = 0; c < colors.size(); c++) {
                    ColorOpt col = colors.get(c);
                    boolean isDefault = "WHT".equals(col.code());
                    list.add(var(p.model() + "-512-12-" + col.code(),
                            col.en() + " / 12 GB / 512 GB", col.ar() + " / 12 GB / 512 GB",
                            List.of(
                                    opt("Color", "اللون", col.en(), col.ar()),
                                    opt("RAM Size", "الذاكرة العشوائية", "12 GB", "12 GB"),
                                    opt("Storage Capacity", "سعة التخزين", "512 GB", "512 GB")
                            ), 84399, 85999, stock512[c], isDefault));
                }
                for (ColorOpt col : colors) {
                    list.add(var(p.model() + "-1TB-16-" + col.code(),
                            col.en() + " / 16 GB / 1 TB", col.ar() + " / 16 GB / 1 TB",
                            List.of(
                                    opt("Color", "اللون", col.en(), col.ar()),
                                    opt("RAM Size", "الذاكرة العشوائية", "16 GB", "16 GB"),
                                    opt("Storage Capacity", "سعة التخزين", "1 TB", "1 TB")
                            ), 104999, null, 0, false));
                }
                yield list;
            }
            case "MULTI_RAM_XIAOMI_14U" -> buildMultiRamPhoneVars(p.model(),
                    List.of(new ColorOpt("BLK", "Black", "أسود"), new ColorOpt("WHT", "White", "أبيض")),
                    "12 GB", "256 GB", 56999, null, 8,
                    "16 GB", "512 GB", 61999, 65999, 6);
            case "MULTI_RAM_14T_PRO" -> List.of(
                    var(p.model() + "-256-12-BLK", "Titan Black / 12 GB / 256 GB", "أسود تيتان / 12 GB / 256 GB",
                            List.of(opt("Color", "اللون", "Titan Black", "أسود تيتان"),
                                    opt("RAM Size", "الذاكرة العشوائية", "12 GB", "12 GB"),
                                    opt("Storage Capacity", "سعة التخزين", "256 GB", "256 GB")),
                            32999, null, 10, false),
                    var(p.model() + "-512-12-GRY", "Titan Gray / 12 GB / 512 GB", "رمادي تيتان / 12 GB / 512 GB",
                            List.of(opt("Color", "اللون", "Titan Gray", "رمادي تيتان"),
                                    opt("RAM Size", "الذاكرة العشوائية", "12 GB", "12 GB"),
                                    opt("Storage Capacity", "سعة التخزين", "512 GB", "512 GB")),
                            35499, 37999, 12, true),
                    var(p.model() + "-512-12-BLU", "Titan Blue / 12 GB / 512 GB", "أزرق تيتان / 12 GB / 512 GB",
                            List.of(opt("Color", "اللون", "Titan Blue", "أزرق تيتان"),
                                    opt("RAM Size", "الذاكرة العشوائية", "12 GB", "12 GB"),
                                    opt("Storage Capacity", "سعة التخزين", "512 GB", "512 GB")),
                            35499, 37999, 7, false),
                    var(p.model() + "-1TB-16-BLK", "Titan Black / 16 GB / 1 TB", "أسود تيتان / 16 GB / 1 TB",
                            List.of(opt("Color", "اللون", "Titan Black", "أسود تيتان"),
                                    opt("RAM Size", "الذاكرة العشوائية", "16 GB", "16 GB"),
                                    opt("Storage Capacity", "سعة التخزين", "1 TB", "1 TB")),
                            39999, null, 0, false)
            );
            case "MULTI_RAM_POCO_F6P" -> buildMultiRamPhoneVars(p.model(),
                    List.of(new ColorOpt("BLK", "Black", "أسود"), new ColorOpt("WHT", "White", "أبيض")),
                    "12 GB", "512 GB", 26499, null, 11,
                    "16 GB", "1 TB", 29999, null, 5);
            case "SINGLE_RAM_256_512" -> buildSingleRamPhoneVars(p.model(), resolvePhoneColors(p.slug()),
                    "256 GB", p.basePrice(), p.comparePrice(), 12,
                    "512 GB", p.basePrice() + (p.brand().equals("apple") ? 15000 : 7500),
                    p.comparePrice() == null ? null : p.comparePrice() + (p.brand().equals("apple") ? 16000 : 7000),
                    (idx % 5 == 0 ? 0 : 7));
            case "SINGLE_RAM_256_512_OOS" -> buildSingleRamPhoneVars(p.model(), resolvePhoneColors(p.slug()),
                    "256 GB", p.basePrice(), null, 8,
                    "512 GB", 91999, 96999, 0);
            case "SINGLE_RAM_128_256" -> buildSingleRamPhoneVars(p.model(), resolvePhoneColors(p.slug()),
                    "128 GB", p.basePrice(), p.comparePrice(), 14,
                    "256 GB", p.basePrice() + (p.brand().equals("apple") ? 7000 : 3000),
                    p.comparePrice() == null ? null : p.comparePrice() + (p.brand().equals("apple") ? 7000 : 3000),
                    8);
            default -> List.of(
                    var(p.model() + "-STD", "Standard Edition", "الإصدار القياسي",
                            List.of(), p.basePrice(), p.comparePrice(), 12, true)
            );
        };
    }

    private static List<SpecVar> buildMultiRamPhoneVars(
            String model, List<ColorOpt> colors,
            String ram1, String sto1, int price1, Integer cmp1, int stock1,
            String ram2, String sto2, int price2, Integer cmp2, int stock2
    ) {
        List<SpecVar> list = new ArrayList<>();
        for (int i = 0; i < colors.size(); i++) {
            ColorOpt c = colors.get(i);
            list.add(var(model + "-" + sto1.replace(" ", "") + "-" + c.code(),
                    c.en() + " / " + ram1 + " / " + sto1,
                    c.ar() + " / " + ram1 + " / " + sto1,
                    List.of(
                            opt("Color", "اللون", c.en(), c.ar()),
                            opt("RAM Size", "الذاكرة العشوائية", ram1, ram1),
                            opt("Storage Capacity", "سعة التخزين", sto1, sto1)
                    ), price1, cmp1, stock1, i == 0));
            list.add(var(model + "-" + sto2.replace(" ", "") + "-" + c.code(),
                    c.en() + " / " + ram2 + " / " + sto2,
                    c.ar() + " / " + ram2 + " / " + sto2,
                    List.of(
                            opt("Color", "اللون", c.en(), c.ar()),
                            opt("RAM Size", "الذاكرة العشوائية", ram2, ram2),
                            opt("Storage Capacity", "سعة التخزين", sto2, sto2)
                    ), price2, cmp2, stock2, false));
        }
        return list;
    }

    private static List<SpecVar> buildSingleRamPhoneVars(
            String model, List<ColorOpt> colors,
            String sto1, int price1, Integer cmp1, int stock1,
            String sto2, int price2, Integer cmp2, int stock2
    ) {
        List<SpecVar> list = new ArrayList<>();
        for (int i = 0; i < colors.size(); i++) {
            ColorOpt c = colors.get(i);
            list.add(var(model + "-" + sto1.replace(" ", "") + "-" + c.code(),
                    c.en() + " / " + sto1, c.ar() + " / " + sto1,
                    List.of(
                            opt("Color", "اللون", c.en(), c.ar()),
                            opt("Storage Capacity", "سعة التخزين", sto1, sto1)
                    ), price1, cmp1, stock1, i == 0));
            list.add(var(model + "-" + sto2.replace(" ", "") + "-" + c.code(),
                    c.en() + " / " + sto2, c.ar() + " / " + sto2,
                    List.of(
                            opt("Color", "اللون", c.en(), c.ar()),
                            opt("Storage Capacity", "سعة التخزين", sto2, sto2)
                    ), price2, cmp2, stock2, false));
        }
        return list;
    }

    private static List<ColorOpt> resolvePhoneColors(String slug) {
        return switch (slug) {
            case "iphone-16-pro-max" -> List.of(
                    new ColorOpt("DST", "Desert Titanium", "تيتانيوم صحراوي"),
                    new ColorOpt("NAT", "Natural Titanium", "تيتانيوم طبيعي"),
                    new ColorOpt("BLK", "Black Titanium", "تيتانيوم أسود")
            );
            case "iphone-16-pro" -> List.of(
                    new ColorOpt("NAT", "Natural Titanium", "تيتانيوم طبيعي"),
                    new ColorOpt("DST", "Desert Titanium", "تيتانيوم صحراوي"),
                    new ColorOpt("BLK", "Black Titanium", "تيتانيوم أسود")
            );
            case "iphone-16-plus" -> List.of(
                    new ColorOpt("ULT", "Ultramarine", "أزرق فائق"),
                    new ColorOpt("TEL", "Teal", "أخضر فيروزي"),
                    new ColorOpt("BLK", "Black", "أسود")
            );
            case "iphone-15-5g" -> List.of(
                    new ColorOpt("BLK", "Black", "أسود"),
                    new ColorOpt("BLU", "Blue", "أزرق"),
                    new ColorOpt("PNK", "Pink", "وردي")
            );
            case "samsung-galaxy-s24-ultra" -> List.of(
                    new ColorOpt("GRY", "Titanium Gray", "رمادي تيتانيوم"),
                    new ColorOpt("BLK", "Titanium Black", "أسود تيتانيوم"),
                    new ColorOpt("VIO", "Titanium Violet", "بنفسجي تيتانيوم")
            );
            case "samsung-galaxy-s24-plus" -> List.of(
                    new ColorOpt("BLK", "Onyx Black", "أسود أونيكس"),
                    new ColorOpt("VIO", "Cobalt Violet", "بنفسجي كوبالت")
            );
            case "samsung-galaxy-s24" -> List.of(
                    new ColorOpt("BLK", "Onyx Black", "أسود أونيكس"),
                    new ColorOpt("GRY", "Marble Gray", "رمادي رخامي"),
                    new ColorOpt("YLW", "Amber Yellow", "أصفر كهرماني")
            );
            case "samsung-galaxy-z-fold6" -> List.of(
                    new ColorOpt("SLV", "Silver Shadow", "فضي داكن"),
                    new ColorOpt("NVY", "Navy", "كحلي")
            );
            case "samsung-galaxy-a55-5g" -> List.of(
                    new ColorOpt("NVY", "Awesome Navy", "كحلي"),
                    new ColorOpt("ICE", "Awesome Iceblue", "أزرق ثلجي"),
                    new ColorOpt("LIL", "Awesome Lilac", "ليلكي")
            );
            default -> List.of(
                    new ColorOpt("BLK", "Midnight Black", "أسود منتصف الليل"),
                    new ColorOpt("WHT", "Moonlight White", "أبيض قمري"),
                    new ColorOpt("PRP", "Aurora Purple", "بنفسجي أورورا")
            );
        };
    }

    private record WatchSpec(
            String slug, String brand, String model, String nameEn, String nameAr,
            String shortEn, String shortAr, boolean featured, int caseMm, int atm,
            boolean dualGps, int battDays, String strap,
            String displayType, String displayRes, String os, String connectivity,
            String charging, String sensors, String dimensions,
            int price, Integer compareAt, boolean multiVar, boolean hasWarranty
    ) {}

    private static void addSmartwatches(List<SeedProductEntry> out, CatalogCtx ctx) {
        List<WatchSpec> rows = new ArrayList<>(20);
        rows.addAll(buildWatchBatch1());
        rows.addAll(buildWatchBatch2());

        for (int i = 0; i < rows.size(); i++) {
            WatchSpec wSpec = rows.get(i);
            String brandEn = capitalizeBrand(wSpec.brand());
            ProductWarranty w = wSpec.hasWarranty() ? officialWarranty(12, brandEn, brandEn) : null;
            List<SpecVar> vars = wSpec.multiVar()
                    ? List.of(
                    var(wSpec.model() + "-BLK", "Obsidian Black / " + wSpec.caseMm() + " mm",
                            "أسود أوبسيديان / " + wSpec.caseMm() + " mm",
                            List.of(opt("Color", "اللون", "Obsidian Black", "أسود أوبسيديان")),
                            wSpec.price(), wSpec.compareAt(), 11, true),
                    var(wSpec.model() + "-SLV", "Natural Titanium / " + wSpec.caseMm() + " mm",
                            "تيتانيوم طبيعي / " + wSpec.caseMm() + " mm",
                            List.of(opt("Color", "اللون", "Natural Titanium", "تيتانيوم طبيعي")),
                            wSpec.price() + 800, wSpec.compareAt() == null ? null : wSpec.compareAt() + 800,
                            (i % 4 == 0 ? 0 : 6), false)
            )
                    : List.of(var(wSpec.model() + "-STD", wSpec.caseMm() + " mm Standard", wSpec.caseMm() + " mm قياسي",
                            List.of(), wSpec.price(), wSpec.compareAt(), 9, true));

            Map<String, Object> specs = new LinkedHashMap<>();
            specs.put("case_size_mm", wSpec.caseMm());
            specs.put("strap_material", wSpec.strap());
            specs.put("dimensions", wSpec.dimensions());
            specs.put("display_type", wSpec.displayType());
            specs.put("display_resolution", wSpec.displayRes());
            specs.put("water_resistance_atm", wSpec.atm());
            specs.put("gps_dual_band", wSpec.dualGps());
            specs.put("sensors", wSpec.sensors());
            specs.put("battery_days", wSpec.battDays());
            specs.put("charging_type", wSpec.charging());
            specs.put("operating_system", wSpec.os());
            specs.put("connectivity", wSpec.connectivity());

            List<ProductKeyFeatureGroup> features = List.of(
                    kf("Display & Design", "الشاشة والتصميم",
                            List.of(wSpec.caseMm() + " mm case with " + wSpec.displayType() + " (" + wSpec.displayRes() + ")",
                                    "Dimensions: " + wSpec.dimensions()),
                            List.of("هيكل مقاس " + wSpec.caseMm() + " mm بشاشة " + wSpec.displayType() + " بدقة " + wSpec.displayRes(),
                                    "الأبعاد: " + wSpec.dimensions())),
                    kf("Health & Fitness Sensors", "مستشعرات الصحة واللياقة",
                            List.of(wSpec.sensors(), (wSpec.dualGps() ? "Dual-band L1+L5 precision GPS tracking" : "Built-in GNSS workout route tracking")),
                            List.of("المستشعرات: " + wSpec.sensors(), (wSpec.dualGps() ? "نظام GPS ثنائي التردد عالي الدقة" : "نظام تتبع GPS مدمج للتمارين"))),
                    kf("Battery & Charging", "البطارية والشحن",
                            List.of("Up to " + wSpec.battDays() + " days typical battery endurance", "Charging: " + wSpec.charging()),
                            List.of("عمر بطارية يصل إلى " + wSpec.battDays() + " أيام", "الشحن: " + wSpec.charging())),
                    kf("Connectivity & OS", "الاتصال ونظام التشغيل",
                            List.of("OS: " + wSpec.os(), "Connectivity: " + wSpec.connectivity(), "Water resistance: " + wSpec.atm() + " ATM"),
                            List.of("النظام: " + wSpec.os(), "الاتصال: " + wSpec.connectivity(), "مقاومة الماء: " + wSpec.atm() + " ATM"))
            );

            out.add(buildProduct(ctx, "smartwatches", wSpec.slug(), "smartwatches", wSpec.brand(), wSpec.model(),
                    wSpec.nameEn(), wSpec.nameAr(), wSpec.shortEn(), wSpec.shortAr(),
                    wSpec.shortEn() + " Runs " + wSpec.os() + " with " + wSpec.atm() + " ATM water protection and " + wSpec.charging() + ".",
                    wSpec.shortAr() + " تعمل بنظام " + wSpec.os() + " مع مقاومة ماء " + wSpec.atm() + " ATM وبطارية حتى " + wSpec.battDays() + " أيام.",
                    wSpec.featured(),
                    wSpec.caseMm() + " mm · " + wSpec.atm() + " ATM · " + wSpec.battDays() + "d Battery",
                    specs, features, w, vars));
        }
    }

    private static List<WatchSpec> buildWatchBatch1() {
        return List.of(
                new WatchSpec("apple-watch-ultra-2-49mm", "apple", "A2986", "Apple Watch Ultra 2 GPS + Cellular",
                        "ساعة Apple Watch Ultra 2 49 mm", "49 mm Aerospace Titanium, 10 ATM dive-ready, 3-day battery.",
                        "هيكل Titanium مقاس 49 mm ومقاومة ماء 10 ATM وبطارية حتى 3 أيام.", true,
                        49, 10, true, 3, "TITANIUM", "Always-On Retina LTPO2 OLED (3000 nits)", "410x502",
                        "watchOS 11", "LTE Cellular, Wi-Fi 4, Bluetooth 5.3, Dual-Band GPS, UWB", "Magnetic Fast Charge USB-C",
                        "ECG, Blood Oxygen, Skin Temp, Depth Gauge, Siren 86 dB", "49 x 44 x 14.4 mm",
                        44999, 47999, true, true),
                new WatchSpec("apple-watch-series-10-46mm", "apple", "A2999", "Apple Watch Series 10 46 mm",
                        "ساعة Apple Watch Series 10 46 mm", "46 mm thin wide-angle OLED watch with ECG & depth gauge.",
                        "شاشة OLED مقاس 46 mm مع مستشعر ECG ومقاومة 5 ATM.", true,
                        46, 5, false, 2, "FLUOROELASTOMER", "Wide-Angle LTPO3 OLED (2000 nits)", "416x496",
                        "watchOS 11", "Wi-Fi 4, Bluetooth 5.3, GPS, UWB Gen 2", "Magnetic Fast Charge (80% in 30 mins)",
                        "ECG, Heart Rate, Sleep Apnea, Water Temp, Depth 6m", "46 x 39 x 9.7 mm",
                        24499, null, true, true),
                new WatchSpec("apple-watch-series-10-42mm", "apple", "A2997", "Apple Watch Series 10 42 mm",
                        "ساعة Apple Watch Series 10 42 mm", "Compact 42 mm aluminum case with sleep apnea & workout tracking.",
                        "تصميم مدمج مقاس 42 mm لمتابعة اللياقة والنوم بدقة.", false,
                        42, 5, false, 2, "FLUOROELASTOMER", "Wide-Angle LTPO3 OLED (2000 nits)", "374x446",
                        "watchOS 11", "Wi-Fi 4, Bluetooth 5.3, GPS, UWB Gen 2", "Magnetic Fast Charge USB-C",
                        "ECG, Heart Rate, Sleep Apnea, Accelerometer, Altimeter", "42 x 36 x 9.7 mm",
                        22499, 23999, true, true),
                new WatchSpec("apple-watch-series-9-45mm", "apple", "A2980", "Apple Watch Series 9 45 mm GPS",
                        "ساعة Apple Watch Series 9 45 mm", "S9 SiP Double Tap gesture, 2000-nit Always-On Retina OLED.",
                        "معالج S9 وإيماءة Double Tap وشاشة مقاس 45 mm.", false,
                        45, 5, false, 2, "FLUOROELASTOMER", "Always-On Retina LTPO OLED", "396x484",
                        "watchOS 11", "Wi-Fi 4, Bluetooth 5.3, GPS, UWB Gen 2", "Magnetic Fast Charge USB-C",
                        "ECG, Optical Heart Rate, Temperature, Crash Detection", "45 x 38 x 10.7 mm",
                        19499, 21299, false, false),
                new WatchSpec("apple-watch-se-2-44mm", "apple", "A2723", "Apple Watch SE 2nd Gen 44 mm",
                        "ساعة Apple Watch SE 44 mm", "Essential Apple fitness & crash-detection watch at 44 mm.",
                        "ساعة ذكية عملية مقاس 44 mm بمقاومة 5 ATM.", false,
                        44, 5, false, 2, "FLUOROELASTOMER", "Retina LTPO OLED (1000 nits)", "368x448",
                        "watchOS 11", "Wi-Fi 4, Bluetooth 5.3, GPS", "Magnetic USB-C Cable",
                        "Optical Heart Rate, Fall & Crash Detection, Compass", "44 x 38 x 10.7 mm",
                        14499, null, true, true),
                new WatchSpec("apple-watch-se-2-40mm", "apple", "A2722", "Apple Watch SE 2nd Gen 40 mm",
                        "ساعة Apple Watch SE 40 mm", "Lightweight 40 mm swim-proof watch with heart rate alerts.",
                        "ساعة خفيفة مقاس 40 mm مقاومة للسباحة حتى 5 ATM.", false,
                        40, 5, false, 2, "FLUOROELASTOMER", "Retina LTPO OLED (1000 nits)", "324x394",
                        "watchOS 11", "Wi-Fi 4, Bluetooth 5.3, GPS", "Magnetic USB-C Cable",
                        "Optical Heart Rate, Sleep Tracking, Altimeter", "40 x 34 x 10.7 mm",
                        12999, 13999, false, false),
                new WatchSpec("apple-watch-hermes-s10-46mm", "apple", "A3003", "Apple Watch Series 10 Titanium Leather",
                        "ساعة Apple Watch Series 10 Leather 46 mm", "Polished 46 mm titanium edition paired with stitched leather band.",
                        "إصدار Titanium مقاس 46 mm بسوار Leather فاخر.", false,
                        46, 5, true, 2, "LEATHER", "Sapphire Wide-Angle LTPO3 OLED", "416x496",
                        "watchOS 11", "LTE Cellular, Wi-Fi 4, Bluetooth 5.3, GPS", "Magnetic Fast Charge USB-C",
                        "ECG, Sleep Apnea, Depth Gauge, Water Temp Sensor", "46 x 39 x 9.7 mm",
                        41999, null, false, true),
                new WatchSpec("samsung-galaxy-watch-ultra-47mm", "samsung", "SM-L705F", "Samsung Galaxy Watch Ultra 47 mm",
                        "ساعة Samsung Galaxy Watch Ultra 47 mm", "47 mm Grade 4 Titanium, 10 ATM waterproof, dual-frequency GPS.",
                        "هيكل Titanium مقاس 47 mm ومقاومة 10 ATM ونظام Dual GPS.", true,
                        47, 10, true, 4, "TITANIUM", "Sapphire Super AMOLED (3000 nits)", "480x480",
                        "Wear OS 5 (One UI 6 Watch)", "LTE, Wi-Fi 5, Bluetooth 5.3, NFC, Dual-Band GPS", "Wireless Fast Charging 15W",
                        "BioActive Sensor (ECG, BIA, SpO2, HR), Skin Temp, Siren", "47.4 x 47.4 x 12.1 mm",
                        28999, 31999, true, true),
                new WatchSpec("samsung-galaxy-watch7-44mm", "samsung", "SM-L310N", "Samsung Galaxy Watch7 44 mm",
                        "ساعة Samsung Galaxy Watch7 44 mm", "3nm Exynos W1000 processor, BioActive sensor, dual-band GPS.",
                        "معالج 3nm مع نظام Dual GPS ومقاس 44 mm و5 ATM.", false,
                        44, 5, true, 2, "FLUOROELASTOMER", "Sapphire Super AMOLED", "480x480",
                        "Wear OS 5 (One UI 6 Watch)", "Wi-Fi 5, Bluetooth 5.3, NFC, Dual-Band GPS", "Wireless Fast Charging 10W",
                        "BioActive Sensor (AGEs, BIA, ECG, HR, SpO2)", "44.4 x 44.4 x 9.7 mm",
                        14499, 15999, true, true),
                new WatchSpec("samsung-galaxy-watch7-40mm", "samsung", "SM-L300N", "Samsung Galaxy Watch7 40 mm",
                        "ساعة Samsung Galaxy Watch7 40 mm", "40 mm Sapphire Crystal AMOLED with Galaxy AI wellness score.",
                        "زجاج Sapphire وشاشة AMOLED مقاس 40 mm وتحليل صحي ذكي.", false,
                        40, 5, true, 2, "FLUOROELASTOMER", "Sapphire Super AMOLED", "432x432",
                        "Wear OS 5 (One UI 6 Watch)", "Wi-Fi 5, Bluetooth 5.3, NFC, Dual-Band GPS", "Wireless Fast Charging 10W",
                        "BioActive Sensor, Sleep Apnea, Energy Score AI", "40.4 x 40.4 x 9.7 mm",
                        12999, null, true, true)
        );
    }

    private static List<WatchSpec> buildWatchBatch2() {
        return List.of(
                new WatchSpec("samsung-galaxy-watch6-classic-47mm", "samsung", "SM-R960", "Samsung Galaxy Watch6 Classic 47 mm",
                        "ساعة Samsung Galaxy Watch6 Classic 47 mm", "Iconic rotating stainless bezel, 47 mm sapphire screen, leather band.",
                        "إطار دوار كلاسيكي مقاس 47 mm وسوار Leather فاخر.", false,
                        47, 5, false, 2, "LEATHER", "Sapphire Super AMOLED", "480x480",
                        "Wear OS (One UI Watch)", "Wi-Fi 5, Bluetooth 5.3, NFC, GPS", "Wireless Charging 10W",
                        "BIA Body Composition, ECG, Heart Rate, Skin Temp", "46.5 x 46.5 x 10.9 mm",
                        16499, 18999, false, true),
                new WatchSpec("samsung-galaxy-watch6-classic-43mm", "samsung", "SM-R950", "Samsung Galaxy Watch6 Classic 43 mm",
                        "ساعة Samsung Galaxy Watch6 Classic 43 mm", "43 mm rotating physical bezel with BIA body composition sensor.",
                        "ساعة كلاسيكية 43 mm لقياس تكوين الجسم واللياقة.", false,
                        43, 5, false, 2, "LEATHER", "Sapphire Super AMOLED", "432x432",
                        "Wear OS (One UI Watch)", "Wi-Fi 5, Bluetooth 5.3, NFC, GPS", "Wireless Charging 10W",
                        "BIA Body Composition, ECG, Heart Rate, Barometer", "42.5 x 42.5 x 10.9 mm",
                        14999, null, false, false),
                new WatchSpec("samsung-galaxy-watch6-44mm", "samsung", "SM-R940", "Samsung Galaxy Watch6 44 mm",
                        "ساعة Samsung Galaxy Watch6 44 mm", "Slim bezel 44 mm Super AMOLED with 5 ATM water resistance.",
                        "شاشة Super AMOLED مقاس 44 mm وبطارية تدوم ليومين.", false,
                        44, 5, false, 2, "FLUOROELASTOMER", "Sapphire Super AMOLED", "480x480",
                        "Wear OS (One UI Watch)", "Wi-Fi 5, Bluetooth 5.3, NFC, GPS", "Wireless Charging 10W",
                        "BIA Body Composition, Sleep Coaching, Heart Rate", "42.8 x 44.4 x 9.0 mm",
                        10999, 12499, true, true),
                new WatchSpec("samsung-galaxy-watch5-pro-45mm", "samsung", "SM-R920", "Samsung Galaxy Watch5 Pro Titanium",
                        "ساعة Samsung Galaxy Watch5 Pro 45 mm", "45 mm titanium case with 3-day hiking GPX battery endurance.",
                        "هيكل Titanium مقاس 45 mm وعمر بطارية حتى 3 أيام.", false,
                        45, 5, true, 3, "TITANIUM", "Sapphire Super AMOLED", "450x450",
                        "Wear OS (One UI Watch)", "Wi-Fi 5, Bluetooth 5.2, NFC, Route GPX GPS", "Wireless Fast Charging 10W",
                        "BioActive HR/ECG/BIA, Turn-by-Turn GPX Navigation", "45.4 x 45.4 x 10.5 mm",
                        12999, 15499, false, true),
                new WatchSpec("xiaomi-watch-s3-47mm", "xiaomi", "M2323W1", "Xiaomi Watch S3 Interchangeable Bezel",
                        "ساعة Xiaomi Watch S3 47 mm", "47 mm AMOLED, 15-day battery endurance, dual-band GNSS.",
                        "شاشة AMOLED 47 mm وبطارية 15 يوما ونظام GPS مزدوج.", false,
                        47, 5, true, 15, "FLUOROELASTOMER", "1.43\" AMOLED 60 Hz (600 nits)", "466x466",
                        "Xiaomi HyperOS", "Bluetooth 5.2, Dual-Band GNSS (5-System), NFC", "Magnetic 2-Pin Fast Charge",
                        "12-Channel Heart Rate, SpO2, Stress, Sleep, Skiing Fall", "47.0 x 47.0 x 12.0 mm",
                        6799, 7499, true, true),
                new WatchSpec("xiaomi-watch-2-pro-46mm", "xiaomi", "M2233W1", "Xiaomi Watch 2 Pro Wear OS",
                        "ساعة Xiaomi Watch 2 Pro 46 mm", "Snapdragon W5+ Gen 1 Wear OS smartwatch with Google Wallet & Maps.",
                        "نظام Wear OS ومعالج Snapdragon W5+ مقاس 46 mm.", false,
                        46, 5, true, 3, "LEATHER", "1.43\" AMOLED Always-On", "466x466",
                        "Google Wear OS", "Wi-Fi 5, Bluetooth 5.2, NFC, Dual-Band GNSS", "Magnetic Pogo Pin Charge",
                        "BIA Body Composition, Optical HR, SpO2, Barometer", "47.6 x 45.9 x 11.8 mm",
                        10499, null, true, true),
                new WatchSpec("xiaomi-watch-2-46mm", "xiaomi", "M2320W1", "Xiaomi Watch 2 Lightweight",
                        "ساعة Xiaomi Watch 2 46 mm", "46 mm lightweight aluminum Wear OS smartwatch with 5-system GPS.",
                        "ساعة Wear OS خفيفة مقاس 46 mm بنظام تتبع 5-band GPS.", false,
                        46, 5, true, 3, "FLUOROELASTOMER", "1.43\" AMOLED Always-On", "466x466",
                        "Google Wear OS", "Wi-Fi 5, Bluetooth 5.2, NFC, L1+L5 GNSS", "Magnetic Charging Dock",
                        "12-Channel HR, SpO2, 160+ Sports Modes, Barometer", "47.5 x 45.9 x 11.8 mm",
                        8499, 9299, false, false),
                new WatchSpec("xiaomi-smart-band-8-pro-active", "xiaomi", "M2333B1", "Xiaomi Watch S4 Sport Titanium",
                        "ساعة Xiaomi Watch S4 Sport 47 mm", "47 mm rugged titanium sapphire fitness watch rated 5 ATM with 15-day battery.",
                        "ساعة رياضية Titanium مقاس 47 mm وعمر بطارية 15 يوما.", true,
                        47, 5, true, 15, "TITANIUM", "1.43\" Sapphire AMOLED (2200 nits)", "466x466",
                        "Xiaomi HyperOS", "Bluetooth 5.2, Dual-Frequency GNSS, NFC", "Magnetic Fast Charge",
                        "Lactate Threshold, Depth Sensor 40m, HR, SpO2, Compass", "46.9 x 46.9 x 12.6 mm",
                        11499, null, true, true),
                new WatchSpec("xiaomi-redmi-watch-4-47mm", "xiaomi", "M2315W1", "Xiaomi Redmi Watch 4 1.97\" AMOLED",
                        "ساعة Xiaomi Redmi Watch 4 47 mm", "Ultra-long 20-day battery life, aluminum alloy frame, Bluetooth calling.",
                        "بطارية ضخمة 20 يوما وشاشة AMOLED مقاس 47 mm ومكالمات Bluetooth.", false,
                        47, 5, false, 20, "FLUOROELASTOMER", "1.97\" LTPS AMOLED 60 Hz", "390x450",
                        "Xiaomi HyperOS", "Bluetooth 5.3 (Calling), 5-System GNSS", "Magnetic 2-Pin Charging",
                        "Heart Rate, SpO2, Stress, Sleep Monitoring", "47.5 x 41.1 x 10.5 mm",
                        4599, 4999, true, true),
                new WatchSpec("samsung-galaxy-watch-fe-40mm", "samsung", "SM-R861", "Samsung Galaxy Watch FE 40 mm",
                        "ساعة Samsung Galaxy Watch FE 40 mm", "Sapphire crystal 40 mm smartwatch with sleep coaching & 5 ATM protection.",
                        "زجاج Sapphire مقاس 40 mm ومقاومة ماء 5 ATM بسعر اقتصادي.", false,
                        40, 5, false, 2, "FLUOROELASTOMER", "1.2\" Sapphire Super AMOLED", "396x396",
                        "Wear OS (One UI Watch)", "Wi-Fi, Bluetooth 5.3, NFC, GPS", "Wireless Charging",
                        "BioActive HR/BIA, ECG, Personalized HR Zone", "39.3 x 40.4 x 9.8 mm",
                        7999, null, false, false)
        );
    }

    private record LaptopSpec(
            String slug, String cat, String brand, String model, String nameEn, String nameAr,
            String shortEn, String shortAr, boolean featured,
            String cpu, String cpuModel, int ram, int ssd, double screen, String displayType,
            String displayRes, String gpu, String gpuTextEn, String hz, String os,
            String portType, String connectivity, int battHrs, String charging, double weightKg, String dimensions,
            int price, Integer compareAt, boolean multiVar, boolean hasWarranty
    ) {}

    private static void addLaptops(List<SeedProductEntry> out, CatalogCtx ctx) {
        List<LaptopSpec> rows = new ArrayList<>(20);
        rows.addAll(buildLaptopBatch1());
        rows.addAll(buildLaptopBatch2());

        for (int i = 0; i < rows.size(); i++) {
            LaptopSpec l = rows.get(i);
            String brandEn = capitalizeBrand(l.brand());
            ProductWarranty w = l.hasWarranty()
                    ? (i % 5 == 0 ? officialWarranty(24, brandEn, brandEn) : officialWarranty(12, brandEn, brandEn))
                    : null;
            List<SpecVar> vars = l.multiVar()
                    ? List.of(
                    var(l.model() + "-BASE", l.ram() + " GB RAM / " + formatStorage(l.ssd()) + " SSD",
                            l.ram() + " GB RAM / " + formatStorage(l.ssd()) + " SSD",
                            List.of(
                                    opt("RAM Size", "الذاكرة العشوائية", l.ram() + " GB", l.ram() + " GB"),
                                    opt("Storage Capacity", "سعة التخزين", formatStorage(l.ssd()), formatStorage(l.ssd()))
                            ),
                            l.price(), l.compareAt(), 8, true),
                    var(l.model() + "-PRO", (l.ram() * 2) + " GB RAM / 2 TB SSD",
                            (l.ram() * 2) + " GB RAM / 2 TB SSD",
                            List.of(
                                    opt("RAM Size", "الذاكرة العشوائية", (l.ram() * 2) + " GB", (l.ram() * 2) + " GB"),
                                    opt("Storage Capacity", "سعة التخزين", "2 TB", "2 TB")
                            ),
                            l.price() + 15000, l.compareAt() == null ? null : l.compareAt() + 15000,
                            (i % 6 == 0 ? 0 : 4), false)
            )
                    : List.of(var(l.model() + "-STD", l.ram() + " GB / " + formatStorage(l.ssd()),
                            l.ram() + " GB / " + formatStorage(l.ssd()), List.of(), l.price(), l.compareAt(), 7, true));

            Map<String, Object> specs = new LinkedHashMap<>();
            specs.put("cpu_family", l.cpu());
            specs.put("processor_model", l.cpuModel());
            specs.put("ram_gb", l.ram());
            specs.put("storage_gb", l.ssd());
            specs.put("gpu_tier", l.gpu());
            specs.put("screen_size_inch", l.screen());
            specs.put("display_type", l.displayType());
            specs.put("display_resolution", l.displayRes());
            specs.put("refresh_rate_hz", l.hz());
            specs.put("operating_system", l.os());
            specs.put("port_type", l.portType());
            specs.put("connectivity", l.connectivity());
            specs.put("battery_hours", l.battHrs());
            specs.put("charging_type", l.charging());
            specs.put("weight_kg", l.weightKg());
            specs.put("dimensions", l.dimensions());

            List<ProductKeyFeatureGroup> features = List.of(
                    kf("Display", "الشاشة",
                            List.of(l.screen() + "\" " + l.displayType() + " (" + l.displayRes() + ") at " + l.hz() + " Hz"),
                            List.of("شاشة " + l.screen() + "\" بتقنية " + l.displayType() + " بدقة " + l.displayRes() + " وتردد " + l.hz() + " Hz")),
                    kf("Processor & Memory", "المعالج والذاكرة",
                            List.of(l.cpuModel(), l.ram() + " GB high-bandwidth RAM + " + formatStorage(l.ssd()) + " NVMe SSD", "OS: " + l.os()),
                            List.of("معالج " + l.cpuModel(), "ذاكرة " + l.ram() + " GB RAM وقرص " + formatStorage(l.ssd()) + " NVMe SSD", "النظام: " + l.os())),
                    kf("Graphics", "معالج الرسوميات",
                            List.of(l.gpuTextEn() + " tuned for creative and pro workloads"),
                            List.of("معالج رسوميات " + l.gpuTextEn() + " للأعمال الإبداعية والألعاب")),
                    kf("Ports & Connectivity", "المنافذ والاتصال",
                            List.of("Ports: " + l.portType(), "Wireless: " + l.connectivity()),
                            List.of("المنافذ: " + l.portType(), "الاتصال: " + l.connectivity())),
                    kf("Battery & Portability", "البطارية والتنقل",
                            List.of("Up to " + l.battHrs() + " hrs battery life with " + l.charging(), "Weight: " + l.weightKg() + " kg (" + l.dimensions() + ")"),
                            List.of("بطارية حتى " + l.battHrs() + " ساعات مع شاحن " + l.charging(), "وزن " + l.weightKg() + " kg (" + l.dimensions() + ")"))
            );

            out.add(buildProduct(ctx, "laptops", l.slug(), l.cat(), l.brand(), l.model(),
                    l.nameEn(), l.nameAr(), l.shortEn(), l.shortAr(),
                    l.shortEn() + " Powered by " + l.cpuModel() + ", " + l.os() + ", and " + l.connectivity() + ".",
                    l.shortAr() + " مزود بمعالج " + l.cpuModel() + " وقرص NVMe SSD فائق السرعة وبطارية حتى " + l.battHrs() + " ساعات.",
                    l.featured(),
                    l.screen() + "\" · " + l.ram() + " GB RAM · " + formatStorage(l.ssd()) + " SSD · " + l.hz() + " Hz",
                    specs, features, w, vars));
        }
    }

    private static List<LaptopSpec> buildLaptopBatch1() {
        return List.of(
                new LaptopSpec("macbook-pro-16-m3-max", "apple-silicon", "apple", "MRW33", "Apple MacBook Pro 16\" M3 Max",
                        "لابتوب Apple MacBook Pro 16\" M3 Max", "16.2\" Liquid Retina XDR 120 Hz, 36 GB Unified RAM, 1 TB NVMe SSD.",
                        "شاشة XDR 16.2 بوصة 120 Hz وذاكرة 36 GB RAM وSSD سعة 1 TB.", true,
                        "APPLE_M", "Apple M3 Max (14-Core CPU / 30-Core GPU)", 36, 1024, 16.2, "Liquid Retina XDR Mini-LED",
                        "3456x2234", "INTEGRATED", "30-Core Apple GPU", "120", "macOS Sequoia",
                        "3x Thunderbolt 4, HDMI 2.1, SDXC, MagSafe 3", "Wi-Fi 6E, Bluetooth 5.3", 22, "140W USB-C + MagSafe 3", 2.14, "355.7 x 248.1 x 16.8 mm",
                        172999, 184999, true, true),
                new LaptopSpec("macbook-pro-14-m3-pro", "apple-silicon", "apple", "MRX33", "Apple MacBook Pro 14\" M3 Pro",
                        "لابتوب Apple MacBook Pro 14\" M3 Pro", "14.2\" XDR 120 Hz display, 18 GB RAM, 512 GB SSD, 18-hour battery.",
                        "شاشة XDR 14.2 بوصة 120 Hz مع 18 GB RAM وبطارية 18 ساعة.", true,
                        "APPLE_M", "Apple M3 Pro (11-Core CPU / 14-Core GPU)", 18, 512, 14.2, "Liquid Retina XDR Mini-LED",
                        "3024x1964", "INTEGRATED", "14-Core Apple GPU", "120", "macOS Sequoia",
                        "3x Thunderbolt 4, HDMI 2.1, SDXC, MagSafe 3", "Wi-Fi 6E, Bluetooth 5.3", 18, "70W USB-C + MagSafe 3", 1.61, "312.6 x 221.2 x 15.5 mm",
                        102999, null, true, true),
                new LaptopSpec("macbook-pro-14-m3", "apple-silicon", "apple", "MTL73", "Apple MacBook Pro 14\" M3",
                        "لابتوب Apple MacBook Pro 14\" M3", "14.2\" 120 Hz Liquid Retina XDR, 16 GB RAM & 512 GB SSD.",
                        "شاشة 14.2 بوصة 120 Hz مع معالج M3 و16 GB RAM و512 GB SSD.", false,
                        "APPLE_M", "Apple M3 (8-Core CPU / 10-Core GPU)", 16, 512, 14.2, "Liquid Retina XDR Mini-LED",
                        "3024x1964", "INTEGRATED", "10-Core Apple GPU", "120", "macOS Sequoia",
                        "2x Thunderbolt / USB 4, HDMI, SDXC, MagSafe 3", "Wi-Fi 6E, Bluetooth 5.3", 22, "70W USB-C + MagSafe 3", 1.55, "312.6 x 221.2 x 15.5 mm",
                        84999, 89999, false, true),
                new LaptopSpec("macbook-air-15-m3", "apple-silicon", "apple", "MRYU3", "Apple MacBook Air 15\" M3",
                        "لابتوب Apple MacBook Air 15\" M3", "Fanless 15.3\" Liquid Retina laptop with 16 GB RAM & 18-hour runtime.",
                        "تصميم صامت 15.3 بوصة بمعالج M3 و16 GB RAM وعمر بطارية 18 ساعة.", false,
                        "APPLE_M", "Apple M3 (8-Core CPU / 10-Core GPU)", 16, 512, 15.3, "Liquid Retina IPS",
                        "2880x1864", "INTEGRATED", "10-Core Apple GPU", "60", "macOS Sequoia",
                        "2x Thunderbolt / USB 4, MagSafe 3, 3.5mm Audio", "Wi-Fi 6E, Bluetooth 5.3", 18, "35W Dual USB-C", 1.51, "340.4 x 237.6 x 11.5 mm",
                        72999, null, true, true),
                new LaptopSpec("macbook-air-13-m3", "apple-silicon", "apple", "MRXV3", "Apple MacBook Air 13\" M3",
                        "لابتوب Apple MacBook Air 13\" M3", "Ultra-thin 13.6\" Apple Silicon M3 notebook with 16 GB RAM.",
                        "لابتوب نحيف 13.6 بوصة بمعالج M3 وذاكرة 16 GB RAM.", false,
                        "APPLE_M", "Apple M3 (8-Core CPU / 8-Core GPU)", 16, 256, 13.6, "Liquid Retina IPS",
                        "2560x1664", "INTEGRATED", "8-Core Apple GPU", "60", "macOS Sequoia",
                        "2x Thunderbolt / USB 4, MagSafe 3, 3.5mm Audio", "Wi-Fi 6E, Bluetooth 5.3", 18, "30W USB-C + MagSafe 3", 1.24, "304.1 x 215.0 x 11.3 mm",
                        59999, 63999, true, true),
                new LaptopSpec("macbook-air-13-m2", "apple-silicon", "apple", "MLXW3", "Apple MacBook Air 13\" M2",
                        "لابتوب Apple MacBook Air 13\" M2", "13.6\" Liquid Retina, MagSafe 3, 8 GB RAM & 256 GB NVMe SSD.",
                        "شاشة Liquid Retina 13.6 بوصة بمعالج M2 وشحن MagSafe 3.", false,
                        "APPLE_M", "Apple M2 (8-Core CPU / 8-Core GPU)", 8, 256, 13.6, "Liquid Retina IPS",
                        "2560x1664", "INTEGRATED", "8-Core Apple GPU", "60", "macOS Sequoia",
                        "2x Thunderbolt / USB 4, MagSafe 3, 3.5mm Audio", "Wi-Fi 6, Bluetooth 5.3", 18, "30W USB-C + MagSafe 3", 1.24, "304.1 x 215.0 x 11.3 mm",
                        48999, 52499, false, false),
                new LaptopSpec("asus-zenbook-14-oled", "ultrabooks", "asus", "UX3405MA", "ASUS Zenbook 14 OLED Core Ultra 7",
                        "لابتوب ASUS Zenbook 14 OLED", "14\" 3K 120 Hz OLED, Intel Core Ultra 7, 16 GB RAM & 1 TB SSD.",
                        "شاشة 3K OLED مقاس 14 بوصة 120 Hz مع 16 GB RAM و1 TB SSD.", true,
                        "INTEL_CORE_ULTRA", "Intel Core Ultra 7 155H (16-Core)", 16, 1024, 14.0, "Lumina OLED",
                        "2880x1800", "INTEGRATED", "Intel Arc Graphics", "120", "Windows 11 Home",
                        "2x Thunderbolt 4, 1x USB 3.2 Type-A, HDMI 2.1", "Wi-Fi 6E, Bluetooth 5.3", 15, "65W USB-C Power Delivery", 1.20, "312.4 x 220.1 x 14.9 mm",
                        56999, 60999, true, true),
                new LaptopSpec("asus-zenbook-s16-oled", "ultrabooks", "asus", "UM5606WA", "ASUS Zenbook S 16 OLED Ryzen AI",
                        "لابتوب ASUS Zenbook S 16 OLED", "16\" 120 Hz Ceraluminum ultrabook with AMD Ryzen AI 9 & 32 GB RAM.",
                        "شاشة OLED مقاس 16 بوصة 120 Hz مع معالج AMD Ryzen AI و32 GB RAM.", false,
                        "AMD_RYZEN", "AMD Ryzen AI 9 HX 370 (12-Core)", 32, 1024, 16.0, "3K Lumina OLED",
                        "2880x1800", "INTEGRATED", "AMD Radeon 890M", "120", "Windows 11 Home",
                        "2x USB4 Type-C, USB 3.2 Type-A, HDMI 2.1, SD 4.0", "Wi-Fi 7, Bluetooth 5.4", 14, "65W USB-C Power Delivery", 1.50, "353.6 x 243.0 x 11.9 mm",
                        69999, null, false, true),
                new LaptopSpec("asus-vivobook-s15-oled", "ultrabooks", "asus", "S5506MA", "ASUS Vivobook S 15 OLED Core Ultra 5",
                        "لابتوب ASUS Vivobook S 15 OLED", "15.6\" 120 Hz OLED everyday ultrabook with 16 GB RAM & 512 GB SSD.",
                        "شاشة 15.6 بوصة OLED 120 Hz مع 16 GB RAM و512 GB SSD.", false,
                        "INTEL_CORE_ULTRA", "Intel Core Ultra 5 125H (14-Core)", 16, 512, 15.6, "3K Lumina OLED",
                        "2880x1620", "INTEGRATED", "Intel Arc Graphics", "120", "Windows 11 Home",
                        "2x Thunderbolt 4, 2x USB 3.2 Type-A, HDMI 2.1, microSD", "Wi-Fi 6E, Bluetooth 5.3", 14, "90W USB-C Power Delivery", 1.50, "353.6 x 246.9 x 13.9 mm",
                        41999, 45499, true, true),
                new LaptopSpec("hp-spectre-x360-14", "ultrabooks", "hp", "14-EU0013DX", "HP Spectre x360 14 2-in-1 OLED",
                        "لابتوب HP Spectre x360 14 OLED", "14\" 2.8K 120 Hz Touch OLED convertible, Intel Core Ultra 7 & 32 GB RAM.",
                        "شاشة لمس 14 بوصة OLED 120 Hz قابلة للطي مع 32 GB RAM.", true,
                        "INTEL_CORE_ULTRA", "Intel Core Ultra 7 155H (16-Core)", 32, 1024, 14.0, "2.8K Touch OLED",
                        "2880x1800", "INTEGRATED", "Intel Arc Graphics", "120", "Windows 11 Pro",
                        "2x Thunderbolt 4, 1x USB 3.2 Type-A, Audio Combo", "Wi-Fi 7, Bluetooth 5.4", 16, "65W USB-C Power Delivery", 1.44, "313.7 x 220.4 x 16.9 mm",
                        72999, null, true, true)
        );
    }

    private static List<LaptopSpec> buildLaptopBatch2() {
        return List.of(
                new LaptopSpec("hp-envy-x360-16", "ultrabooks", "hp", "16-AC0023", "HP Envy x360 16 Core Ultra 7",
                        "لابتوب HP Envy x360 16", "16\" 120 Hz 2-in-1 creator convertible with 16 GB RAM & 1 TB SSD.",
                        "لابتوب متحول 16 بوصة بتردد 120 Hz وذاكرة 16 GB RAM و1 TB SSD.", false,
                        "INTEL_CORE_ULTRA", "Intel Core Ultra 7 155U (12-Core)", 16, 1024, 16.0, "2.8K Touch OLED",
                        "2880x1800", "INTEGRATED", "Intel Graphics", "120", "Windows 11 Home",
                        "2x Thunderbolt 4, 2x USB 3.2 Type-A, HDMI 2.1", "Wi-Fi 6E, Bluetooth 5.3", 13, "65W USB-C Power Delivery", 1.87, "356.7 x 245.8 x 18.2 mm",
                        52999, 56999, false, false),
                new LaptopSpec("hp-pavilion-aero-13", "ultrabooks", "hp", "13-BG0010", "HP Pavilion Aero 13 Ultra-Light",
                        "لابتوب HP Pavilion Aero 13", "Under 1 kg 13.3\" AMD Ryzen 7 laptop with 16 GB RAM & 512 GB SSD.",
                        "وزن أخف من 1 kg وشاشة 13.3 بوصة مع معالج Ryzen 7 و16 GB RAM.", false,
                        "AMD_RYZEN", "AMD Ryzen 7 8840U (8-Core)", 16, 512, 13.3, "WUXGA Anti-Glare IPS",
                        "1920x1200", "INTEGRATED", "AMD Radeon 780M", "60", "Windows 11 Home",
                        "2x USB-C 10Gbps, 2x USB-A, HDMI 2.1", "Wi-Fi 6E, Bluetooth 5.3", 12, "65W USB-C Power Delivery", 0.99, "297.3 x 211.2 x 16.5 mm",
                        36999, null, false, true),
                new LaptopSpec("samsung-galaxy-book4-pro-16", "ultrabooks", "samsung", "NP960XGK", "Samsung Galaxy Book4 Pro 16\" AMOLED",
                        "لابتوب Samsung Galaxy Book4 Pro 16\"", "16\" Dynamic AMOLED 2X 120 Hz anti-reflective touch display & Core Ultra 7.",
                        "شاشة AMOLED 2X مقاس 16 بوصة 120 Hz ومعالج Intel Core Ultra 7.", false,
                        "INTEL_CORE_ULTRA", "Intel Core Ultra 7 155H (16-Core)", 16, 1024, 16.0, "Dynamic AMOLED 2X Touch",
                        "2880x1800", "INTEGRATED", "Intel Arc Graphics", "120", "Windows 11 Home",
                        "2x Thunderbolt 4, USB 3.2 Type-A, HDMI 2.1, microSD", "Wi-Fi 6E, Bluetooth 5.3", 20, "65W USB-C Power Delivery", 1.56, "355.4 x 250.4 x 12.5 mm",
                        65999, 70999, true, true),
                new LaptopSpec("asus-rog-strix-scar-18", "gaming-laptops", "asus", "G834JYR", "ASUS ROG Strix SCAR 18 RTX 4090",
                        "لابتوب ASUS ROG Strix SCAR 18 RTX 4090", "18\" Nebula HDR 240 Hz, 64 GB RAM, 2 TB RAID SSD & RTX 4090 16 GB.",
                        "شاشة 18 بوصة 240 Hz مع 64 GB RAM وكرت RTX 4090 وتخزين 2 TB.", true,
                        "INTEL_CORE_ULTRA", "Intel Core i9-14900HX (24-Core)", 64, 2048, 18.0, "ROG Nebula HDR Mini-LED",
                        "2560x1600", "RTX_4080_PLUS", "NVIDIA GeForce RTX 4090 16 GB (175W)", "240", "Windows 11 Pro",
                        "1x Thunderbolt 4, 1x USB-C DP, 2x USB-A, HDMI 2.1, 2.5G RJ45", "Wi-Fi 6E, Bluetooth 5.3", 5, "330W AC Adapter + 100W USB-C", 3.10, "399.0 x 294.0 x 23.1 mm",
                        159999, 171999, true, true),
                new LaptopSpec("asus-rog-zephyrus-g16-oled", "gaming-laptops", "asus", "GU605MI", "ASUS ROG Zephyrus G16 OLED RTX 4070",
                        "لابتوب ASUS ROG Zephyrus G16 RTX 4070", "CNC aluminum 16\" 240 Hz OLED, 32 GB RAM & NVIDIA RTX 4070.",
                        "هيكل CNC مقاس 16 بوصة OLED 240 Hz مع 32 GB RAM وكرت RTX 4070.", true,
                        "INTEL_CORE_ULTRA", "Intel Core Ultra 9 185H (16-Core)", 32, 1024, 16.0, "ROG Nebula OLED G-SYNC",
                        "2560x1600", "RTX_4070", "NVIDIA GeForce RTX 4070 8 GB", "240", "Windows 11 Home",
                        "1x Thunderbolt 4, 1x USB-C, 2x USB-A, HDMI 2.1, SD Express", "Wi-Fi 6E, Bluetooth 5.3", 8, "200W Slim Adapter + 100W USB-C", 1.85, "354.0 x 246.0 x 14.9 mm",
                        99999, null, true, true),
                new LaptopSpec("asus-rog-zephyrus-g14-oled", "gaming-laptops", "asus", "GA403UV", "ASUS ROG Zephyrus G14 OLED RTX 4060",
                        "لابتوب ASUS ROG Zephyrus G14 RTX 4060", "Compact 14\" 120 Hz ROG Nebula OLED with Ryzen 9 & RTX 4060.",
                        "لابتوب ألعاب مدمج 14 بوصة OLED 120 Hz مع Ryzen 9 وكرت RTX 4060.", false,
                        "AMD_RYZEN", "AMD Ryzen 9 8945HS (8-Core)", 16, 1024, 14.0, "3K ROG Nebula OLED",
                        "2880x1800", "RTX_4060", "NVIDIA GeForce RTX 4060 8 GB", "120", "Windows 11 Home",
                        "1x USB4 Type-C, 1x USB-C, 2x USB-A, HDMI 2.1, microSD", "Wi-Fi 6E, Bluetooth 5.3", 9, "180W Adapter + 100W USB-C", 1.50, "311.0 x 220.0 x 15.9 mm",
                        76999, 82499, false, true),
                new LaptopSpec("asus-tuf-a15-ryzen-rtx4060", "gaming-laptops", "asus", "FA507NV", "ASUS TUF Gaming A15 RTX 4060",
                        "لابتوب ASUS TUF Gaming A15 RTX 4060", "MIL-STD rugged 15.6\" 165 Hz gaming laptop with Ryzen 7 & RTX 4060.",
                        "شاشة 15.6 بوصة 165 Hz مع معالج Ryzen 7 و16 GB RAM وكرت RTX 4060.", false,
                        "AMD_RYZEN", "AMD Ryzen 7 7735HS (8-Core)", 16, 512, 15.6, "FHD IPS G-SYNC 100% sRGB",
                        "1920x1080", "RTX_4060", "NVIDIA GeForce RTX 4060 8 GB (140W)", "165", "Windows 11 Home",
                        "1x USB4 Type-C, 1x USB-C, 2x USB-A, HDMI 2.1, Gigabit RJ45", "Wi-Fi 6, Bluetooth 5.3", 7, "240W AC Adapter", 2.20, "354.0 x 251.0 x 22.4 mm",
                        49999, 53999, true, false),
                new LaptopSpec("hp-omen-16-rtx4070", "gaming-laptops", "hp", "16-WF1047", "HP OMEN 16 QHD 240 Hz RTX 4070",
                        "لابتوب HP OMEN 16 RTX 4070", "16.1\" QHD 240 Hz Tempest Cooling laptop with 32 GB RAM & RTX 4070.",
                        "شاشة QHD مقاس 16.1 بوصة 240 Hz مع 32 GB RAM وكرت RTX 4070.", false,
                        "INTEL_CORE_ULTRA", "Intel Core i7-14700HX (20-Core)", 32, 1024, 16.1, "QHD IPS Low Blue Light",
                        "2560x1440", "RTX_4070", "NVIDIA GeForce RTX 4070 8 GB", "240", "Windows 11 Home",
                        "2x Thunderbolt 4, 2x USB-A, HDMI 2.1, RJ45 Ethernet", "Wi-Fi 6E, Bluetooth 5.3", 6, "280W Smart AC Adapter", 2.35, "369.0 x 259.4 x 23.5 mm",
                        82999, null, true, true),
                new LaptopSpec("hp-victus-16-rtx4060", "gaming-laptops", "hp", "16-S1023", "HP Victus 16 Ryzen 7 RTX 4060",
                        "لابتوب HP Victus 16 RTX 4060", "16.1\" 165 Hz IPS gaming laptop with AMD Ryzen 7 & 16 GB RAM.",
                        "شاشة 16.1 بوصة 165 Hz مع معالج Ryzen 7 وكرت RTX 4060 و16 GB RAM.", false,
                        "AMD_RYZEN", "AMD Ryzen 7 8845HS (8-Core)", 16, 1024, 16.1, "FHD Anti-Glare IPS",
                        "1920x1080", "RTX_4060", "NVIDIA GeForce RTX 4060 8 GB", "165", "Windows 11 Home",
                        "1x USB-C PD/DP, 3x USB-A, HDMI 2.1, RJ45 Ethernet", "Wi-Fi 6E, Bluetooth 5.3", 6, "230W Smart AC Adapter", 2.33, "369.0 x 259.4 x 22.9 mm",
                        51999, 55999, false, false),
                new LaptopSpec("hp-omen-transcend-14-rtx4060", "gaming-laptops", "hp", "14-FB0023", "HP OMEN Transcend 14 OLED RTX 4060",
                        "لابتوب HP OMEN Transcend 14 RTX 4060", "1.6 kg 14\" 2.8K 120 Hz OLED creative & gaming notebook.",
                        "وزن 1.6 kg مع شاشة 14 بوصة OLED 120 Hz وكرت RTX 4060.", false,
                        "INTEL_CORE_ULTRA", "Intel Core Ultra 7 155H (16-Core)", 16, 1024, 14.0, "2.8K IMAX Enhanced OLED",
                        "2880x1800", "RTX_4060", "NVIDIA GeForce RTX 4060 8 GB", "120", "Windows 11 Home",
                        "1x Thunderbolt 4, 1x USB-C, 2x USB-A, HDMI 2.1", "Wi-Fi 7, Bluetooth 5.4", 8, "140W USB-C Power Adapter", 1.63, "313.0 x 233.5 x 17.9 mm",
                        70999, null, false, true)
        );
    }

    private record TvSpec(
            String slug, String cat, String brand, String model, String nameEn, String nameAr,
            String shortEn, String shortAr, boolean featured,
            int sizeIn, String panel, String res, String hz, String processor,
            List<String> hdr, String audioOutput, int hdmi21, String ports, String connectivity,
            String smartOs, String dimensions, String vesa,
            int price, Integer compareAt, boolean multiVar, boolean hasWarranty
    ) {}

    private static void addTvs(List<SeedProductEntry> out, CatalogCtx ctx) {
        List<TvSpec> rows = new ArrayList<>(20);
        rows.addAll(buildTvBatch1());
        rows.addAll(buildTvBatch2());

        for (int i = 0; i < rows.size(); i++) {
            TvSpec t = rows.get(i);
            String brandEn = capitalizeBrand(t.brand());
            int months = "tornado".equals(t.brand()) ? 36 : 24;
            ProductWarranty w = t.hasWarranty() ? officialWarranty(months, brandEn, brandEn) : null;
            List<SpecVar> vars = t.multiVar()
                    ? List.of(
                    var(t.model() + "-TV", t.sizeIn() + "\" TV Only", "شاشة " + t.sizeIn() + "\" فقط",
                            List.of(opt("Package", "الباقة", "TV Only", "الشاشة فقط")),
                            t.price(), t.compareAt(), 10, true),
                    var(t.model() + "-INST", t.sizeIn() + "\" + Wall Mount & Pro Setup", "شاشة " + t.sizeIn() + "\" + تركيب وحامل",
                            List.of(opt("Package", "الباقة", "With Wall Mount", "مع حامل وتركيب")),
                            t.price() + 1900, t.compareAt() == null ? null : t.compareAt() + 1900,
                            (i % 5 == 0 ? 0 : 5), false)
            )
                    : List.of(var(t.model() + "-STD", t.sizeIn() + "\" Standard", t.sizeIn() + "\" قياسي",
                            List.of(), t.price(), t.compareAt(), 6, true));

            String resDisplay = "8K_UHD".equals(t.res()) ? "8K" : "4K";

            Map<String, Object> specs = new LinkedHashMap<>();
            specs.put("screen_size_inch", t.sizeIn());
            specs.put("panel_type", t.panel());
            specs.put("resolution", t.res());
            specs.put("refresh_rate_hz", t.hz());
            specs.put("processor", t.processor());
            specs.put("hdr_formats", t.hdr());
            specs.put("audio_output", t.audioOutput());
            specs.put("hdmi_2_1_ports", t.hdmi21());
            specs.put("port_type", t.ports());
            specs.put("connectivity", t.connectivity());
            specs.put("smart_os", t.smartOs());
            specs.put("dimensions", t.dimensions());
            specs.put("mounting_vesa", t.vesa());

            List<ProductKeyFeatureGroup> features = List.of(
                    kf("Picture & Panel", "الشاشة والصورة",
                            List.of(t.sizeIn() + "\" " + resDisplay + " " + t.panel().replace('_', ' ') + " panel",
                                    "Processor: " + t.processor() + " with HDR support"),
                            List.of("شاشة " + t.sizeIn() + "\" بدقة " + resDisplay + " وتقنية " + t.panel().replace('_', ' '),
                                    "معالج " + t.processor() + " مع دعم HDR متكامل")),
                    kf("Gaming & Motion", "الألعاب والحركة",
                            List.of("Native " + t.hz() + " Hz refresh rate", t.hdmi21() + "x HDMI 2.1 ports for 4K console gaming"),
                            List.of("معدل تحديث أصلي " + t.hz() + " Hz", t.hdmi21() + " منافذ HDMI 2.1 لألعاب الجيل الجديد")),
                    kf("Audio & Smart OS", "الصوت والنظام الذكي",
                            List.of("Audio: " + t.audioOutput(), "Smart platform: " + t.smartOs()),
                            List.of("القدرة الصوتية: " + t.audioOutput(), "نظام التشغيل الذكي: " + t.smartOs())),
                    kf("Connectivity & Mounting", "المنافذ والتثبيت",
                            List.of("Ports: " + t.ports() + " | " + t.connectivity(), "Dimensions: " + t.dimensions() + " (VESA " + t.vesa() + ")"),
                            List.of("المنافذ: " + t.ports() + " | " + t.connectivity(), "الأبعاد: " + t.dimensions() + " (VESA " + t.vesa() + ")"))
            );

            out.add(buildProduct(ctx, "tvs", t.slug(), t.cat(), t.brand(), t.model(),
                    t.nameEn(), t.nameAr(), t.shortEn(), t.shortAr(),
                    t.shortEn() + " Powered by " + t.processor() + ", " + t.audioOutput() + " audio, and " + t.smartOs() + ".",
                    t.shortAr() + " مزودة بمعالج " + t.processor() + " ودقة " + resDisplay + " وتردد " + t.hz() + " Hz ونظام " + t.smartOs() + ".",
                    t.featured(),
                    t.sizeIn() + "\" · " + resDisplay + " · " + t.hz() + " Hz · " + t.smartOs(),
                    specs, features, w, vars));
        }
    }

    private static List<TvSpec> buildTvBatch1() {
        return List.of(
                new TvSpec("lg-oled-evo-c4-65", "65-inch-oled", "lg", "OLED65C4", "LG OLED evo C4 65\" 4K 144 Hz",
                        "تلفزيون LG OLED evo C4 65\" 4K", "65\" self-lit OLED evo with Alpha 9 AI Gen7, 4x HDMI 2.1 & 144 Hz VRR.",
                        "شاشة 65 بوصة OLED evo بتردد 144 Hz و4 منافذ HDMI 2.1.", true,
                        65, "OLED", "4K_UHD", "144", "Alpha 9 AI Processor 4K Gen7",
                        List.of("DOLBY_VISION", "HLG"), "40W 2.2ch Dolby Atmos", 4, "4x HDMI 2.1 (eARC), 3x USB, Optical, LAN",
                        "Wi-Fi 5, Bluetooth 5.1, AirPlay 2", "webOS 24", "1441 x 880 x 230 mm", "300 x 200 mm", 94999, 104999, true, true),
                new TvSpec("lg-oled-evo-g4-65", "65-inch-oled", "lg", "OLED65G4", "LG OLED evo G4 Gallery 65\" 4K",
                        "تلفزيون LG OLED evo G4 65\" 4K", "Micro Lens Array 65\" OLED evo Gallery Edition with Alpha 11 AI.",
                        "شاشة 65 بوصة OLED evo بإضاءة فائقة وتصميم حائطي مع 4x HDMI 2.1.", true,
                        65, "OLED", "4K_UHD", "144", "Alpha 11 AI Processor 4K",
                        List.of("DOLBY_VISION", "HLG"), "60W 4.2ch Dolby Atmos", 4, "4x HDMI 2.1 (eARC), 3x USB, Optical, LAN",
                        "Wi-Fi 6, Bluetooth 5.1, AirPlay 2", "webOS 24", "1441 x 826 x 24.3 mm", "300 x 300 mm", 124999, null, false, true),
                new TvSpec("lg-oled-b4-55", "oled-tvs", "lg", "OLED55B4", "LG OLED B4 55\" 4K 120 Hz",
                        "تلفزيون LG OLED B4 55\" 4K", "55\" 4K 120 Hz Dolby Vision & Dolby Atmos cinema TV with 4x HDMI 2.1.",
                        "شاشة 55 بوصة OLED 4K بتردد 120 Hz ودعم Dolby Vision.", false,
                        55, "OLED", "4K_UHD", "120", "Alpha 8 AI Processor 4K",
                        List.of("DOLBY_VISION", "HLG"), "20W 2.0ch AI Sound Pro", 4, "4x HDMI 2.1 (eARC), 2x USB, Optical, LAN",
                        "Wi-Fi 5, Bluetooth 5.1, AirPlay 2", "webOS 24", "1228 x 772 x 235 mm", "300 x 200 mm", 62999, 68499, true, true),
                new TvSpec("lg-oled-c4-48", "oled-tvs", "lg", "OLED48C4", "LG OLED C4 48\" 4K 144 Hz Gaming",
                        "تلفزيون LG OLED C4 48\" 4K", "48\" G-SYNC & FreeSync 144 Hz OLED built for desktop & console setups.",
                        "شاشة 48 بوصة OLED بتردد 144 Hz مثالية للألعاب وHDMI 2.1.", false,
                        48, "OLED", "4K_UHD", "144", "Alpha 9 AI Processor 4K Gen7",
                        List.of("DOLBY_VISION", "HLG"), "40W 2.2ch Dolby Atmos", 4, "4x HDMI 2.1 (eARC), 3x USB, Optical, LAN",
                        "Wi-Fi 5, Bluetooth 5.1, AirPlay 2", "webOS 24", "1071 x 675 x 230 mm", "300 x 200 mm", 53999, null, false, true),
                new TvSpec("lg-oled-g4-77", "oled-tvs", "lg", "OLED77G4", "LG OLED evo G4 77\" Cinema",
                        "تلفزيون LG OLED evo G4 77\" 4K", "Monumental 77\" 4K 144 Hz MLA OLED with zero-gap wall mount.",
                        "شاشة عملاقة 77 بوصة OLED 4K بتردد 144 Hz ودعم Dolby Vision.", false,
                        77, "OLED", "4K_UHD", "144", "Alpha 11 AI Processor 4K",
                        List.of("DOLBY_VISION", "HLG"), "60W 4.2ch Dolby Atmos", 4, "4x HDMI 2.1 (eARC), 3x USB, Optical, LAN",
                        "Wi-Fi 6, Bluetooth 5.1, AirPlay 2", "webOS 24", "1712 x 982 x 24.8 mm", "300 x 300 mm", 184999, 199999, false, true),
                new TvSpec("samsung-s95d-oled-65", "65-inch-oled", "samsung", "QA65S95D", "Samsung S95D QD-OLED 65\" Glare-Free",
                        "تلفزيون Samsung S95D QD-OLED 65\"", "65\" OLED Glare-Free 144 Hz with One Connect Box & HDR10+.",
                        "شاشة 65 بوصة QD-OLED مانعة للانعكاس بتردد 144 Hz.", true,
                        65, "OLED", "4K_UHD", "144", "NQ4 AI Gen2 Processor",
                        List.of("HDR10_PLUS", "HLG"), "70W 4.2.2ch Object Tracking Sound+", 4, "4x HDMI 2.1 (One Connect Box), 3x USB, LAN",
                        "Wi-Fi 5, Bluetooth 5.2, SmartThings Hub", "Tizen OS", "1443.5 x 894.4 x 267.9 mm", "400 x 300 mm", 109999, 119999, true, true),
                new TvSpec("samsung-s90d-oled-65", "65-inch-oled", "samsung", "QA65S90D", "Samsung S90D OLED 65\" 4K 144 Hz",
                        "تلفزيون Samsung S90D OLED 65\"", "65\" 4K OLED with NQ4 AI Gen2 processor & 4x HDMI 2.1.",
                        "شاشة 65 بوصة OLED 4K بتردد 144 Hz و4 منافذ HDMI 2.1.", false,
                        65, "OLED", "4K_UHD", "144", "NQ4 AI Gen2 Processor",
                        List.of("HDR10_PLUS", "HLG"), "40W 2.1ch Object Tracking Sound Lite", 4, "4x HDMI 2.1 (eARC), 2x USB, Optical, LAN",
                        "Wi-Fi 5, Bluetooth 5.2, SmartThings", "Tizen OS", "1444.3 x 896.7 x 265.2 mm", "300 x 200 mm", 86999, 93999, true, true),
                new TvSpec("samsung-s90d-oled-55", "oled-tvs", "samsung", "QA55S90D", "Samsung S90D OLED 55\" 4K",
                        "تلفزيون Samsung S90D OLED 55\"", "55\" Pantone-validated 144 Hz OLED with Dolby Atmos Object Tracking.",
                        "شاشة 55 بوصة OLED بتردد 144 Hz ونظام Tizen الذكي.", false,
                        55, "OLED", "4K_UHD", "144", "NQ4 AI Gen2 Processor",
                        List.of("HDR10_PLUS", "HLG"), "40W 2.1ch Dolby Atmos", 4, "4x HDMI 2.1 (eARC), 2x USB, Optical, LAN",
                        "Wi-Fi 5, Bluetooth 5.2, SmartThings", "Tizen OS", "1225.4 x 773.6 x 265.2 mm", "300 x 200 mm", 66999, null, false, false),
                new TvSpec("sony-bravia-8-oled-65", "65-inch-oled", "sony", "K65XR80", "Sony BRAVIA 8 OLED 65\" Google TV",
                        "تلفزيون Sony BRAVIA 8 OLED 65\"", "65\" XR OLED with Acoustic Surface Audio+ & Perfect for PlayStation 5.",
                        "شاشة 65 بوصة OLED من Sony مع Acoustic Surface وGoogle TV.", true,
                        65, "OLED", "4K_UHD", "120", "XR Processor with AI Scene Recognition",
                        List.of("DOLBY_VISION", "HLG"), "50W Acoustic Surface Audio+ 2.2.1ch", 2, "2x HDMI 2.1, 2x HDMI 2.0, 2x USB, LAN",
                        "Wi-Fi 6, Bluetooth 5.3, Chromecast, AirPlay 2", "Google TV", "1442 x 855 x 248 mm", "300 x 300 mm", 102999, null, false, true),
                new TvSpec("sony-a95l-qd-oled-65", "65-inch-oled", "sony", "XR65A95L", "Sony BRAVIA XR A95L QD-OLED 65\"",
                        "تلفزيون Sony XR A95L QD-OLED 65\"", "Flagship 65\" QD-OLED reference monitor color & Dolby Vision Gaming.",
                        "شاشة 65 بوصة QD-OLED مرجعية بتردد 120 Hz وDolby Vision.", false,
                        65, "OLED", "4K_UHD", "120", "Cognitive Processor XR",
                        List.of("DOLBY_VISION", "HLG"), "60W Acoustic Surface Audio+ 2.2ch", 2, "2x HDMI 2.1, 2x HDMI 2.0, 2x USB, LAN",
                        "Wi-Fi 6, Bluetooth 5.2, BRAVIA CAM included", "Google TV", "1443 x 846 x 339 mm", "300 x 300 mm", 134999, 144999, true, true)
        );
    }

    private static List<TvSpec> buildTvBatch2() {
        return List.of(
                new TvSpec("sony-bravia-8-oled-55", "oled-tvs", "sony", "K55XR80", "Sony BRAVIA 8 OLED 55\" 4K 120 Hz",
                        "تلفزيون Sony BRAVIA 8 OLED 55\"", "55\" 120 Hz OLED cinema panel with BRAVIA Core HDR streaming.",
                        "شاشة 55 بوصة OLED بتردد 120 Hz ونظام Google TV.", false,
                        55, "OLED", "4K_UHD", "120", "XR Processor",
                        List.of("DOLBY_VISION", "HLG"), "50W Acoustic Surface Audio+", 2, "2x HDMI 2.1, 2x HDMI 2.0, 2x USB, LAN",
                        "Wi-Fi 6, Bluetooth 5.3, AirPlay 2", "Google TV", "1223 x 732 x 248 mm", "300 x 300 mm", 77999, null, false, true),
                new TvSpec("sony-bravia-7-miniled-65", "qled-tvs", "sony", "K65XR70", "Sony BRAVIA 7 Mini-LED QLED 65\"",
                        "تلفزيون Sony BRAVIA 7 Mini-LED 65\"", "High-brightness 65\" XR Backlight Master Drive Mini-LED 120 Hz TV.",
                        "شاشة Mini-LED مقاس 65 بوصة بإضاءة فائقة وتردد 120 Hz.", false,
                        65, "NEO_QLED", "4K_UHD", "120", "XR Processor with Backlight Master Drive",
                        List.of("DOLBY_VISION", "HLG"), "40W Acoustic Multi-Audio", 2, "2x HDMI 2.1, 2x HDMI 2.0, 2x USB, LAN",
                        "Wi-Fi 6, Bluetooth 5.3, AirPlay 2", "Google TV", "1445 x 856 x 345 mm", "300 x 300 mm", 82999, 88999, false, true),
                new TvSpec("samsung-qn90d-neo-qled-65", "qled-tvs", "samsung", "QA65QN90D", "Samsung Neo QLED QN90D 65\" Mini-LED",
                        "تلفزيون Samsung Neo QLED QN90D 65\"", "65\" Quantum Matrix Mini-LED 144 Hz for bright living rooms.",
                        "شاشة 65 بوصة Neo QLED Mini-LED بتردد 144 Hz للغرف المضيئة.", true,
                        65, "NEO_QLED", "4K_UHD", "144", "NQ4 AI Gen2 Processor",
                        List.of("HDR10_PLUS", "HLG"), "60W 4.2.2ch Object Tracking Sound+", 4, "4x HDMI 2.1 (eARC), 2x USB, Optical, LAN",
                        "Wi-Fi 5, Bluetooth 5.2, SmartThings", "Tizen OS", "1446.3 x 891.3 x 270.6 mm", "400 x 300 mm", 72999, 78999, true, true),
                new TvSpec("samsung-qn900d-8k-75", "qled-tvs", "samsung", "QA75QN900D", "Samsung Neo QLED 8K QN900D 75\"",
                        "تلفزيون Samsung Neo QLED 8K 75\"", "75\" 8K UHD Infinity Air screen with NQ8 AI Gen3 8K upscaling.",
                        "شاشة 75 بوصة بدقة 8K UHD وتصميم Infinity Air ومعالج AI.", false,
                        75, "NEO_QLED", "8K_UHD", "120", "NQ8 AI Gen3 Processor (512 Neural Networks)",
                        List.of("HDR10_PLUS", "HLG"), "90W 6.2.4ch Object Tracking Sound Pro", 4, "4x HDMI 2.1 (One Connect), 3x USB, LAN",
                        "Wi-Fi 6E, Bluetooth 5.2, SmartThings Hub", "Tizen OS", "1655.2 x 1018.5 x 285.7 mm", "400 x 400 mm", 194999, null, false, true),
                new TvSpec("samsung-q70d-qled-55", "qled-tvs", "samsung", "QA55Q70D", "Samsung QLED Q70D 55\" 120 Hz",
                        "تلفزيون Samsung QLED Q70D 55\"", "55\" Dual LED Quantum Dot 4K 120 Hz gaming TV with 4x HDMI 2.1.",
                        "شاشة 55 بوصة QLED 4K بتردد 120 Hz و4 منافذ HDMI 2.1.", false,
                        55, "QLED", "4K_UHD", "120", "Quantum Processor 4K",
                        List.of("HDR10_PLUS", "HLG"), "20W 2.0ch OTS Lite + Q-Symphony", 4, "4x HDMI 2.1 (eARC), 2x USB, Optical, LAN",
                        "Wi-Fi 5, Bluetooth 5.2, SmartThings", "Tizen OS", "1232.9 x 774.1 x 249.1 mm", "200 x 200 mm", 35999, 38999, true, false),
                new TvSpec("samsung-q60d-qled-50", "qled-tvs", "samsung", "QA50Q60D", "Samsung QLED Q60D 50\" 4K AirSlim",
                        "تلفزيون Samsung QLED Q60D 50\"", "50\" AirSlim Quantum Dot 4K 60 Hz smart TV with SolarCell remote.",
                        "شاشة 50 بوصة QLED 4K نحيفة AirSlim مع ريموت SolarCell.", false,
                        50, "QLED", "4K_UHD", "60", "Quantum Processor Lite 4K",
                        List.of("HDR10_PLUS", "HLG"), "20W 2.0ch OTS Lite", 0, "3x HDMI 2.0, 2x USB, Optical, LAN",
                        "Wi-Fi 5, Bluetooth 5.2, SmartThings", "Tizen OS", "1118.3 x 681.7 x 224.0 mm", "200 x 200 mm", 26999, null, false, true),
                new TvSpec("lg-qned85-miniled-65", "qled-tvs", "lg", "65QNED85", "LG QNED85 Mini-LED 65\" 120 Hz",
                        "تلفزيون LG QNED85 Mini-LED 65\"", "65\" Quantum Dot NanoCell Mini-LED with 120 Hz & webOS 24.",
                        "شاشة 65 بوصة Mini-LED بتردد 120 Hz ونظام webOS 24.", false,
                        65, "NEO_QLED", "4K_UHD", "120", "Alpha 8 AI Processor 4K",
                        List.of("DOLBY_VISION", "HLG"), "20W 2.0ch AI Sound Pro", 4, "4x HDMI 2.1 (eARC), 2x USB, Optical, LAN",
                        "Wi-Fi 5, Bluetooth 5.1, AirPlay 2", "webOS 24", "1456 x 904 x 295 mm", "300 x 300 mm", 52999, 57499, true, true),
                new TvSpec("tornado-qled-55-4k-google", "qled-tvs", "tornado", "55UQ9600E", "Tornado 55\" 4K QLED Google TV",
                        "تلفزيون Tornado 55\" 4K QLED", "55\" Quantum Dot 4K UHD Google TV with Dolby Vision & ElAraby warranty.",
                        "شاشة 55 بوصة 4K QLED بنظام Google TV ودعم Dolby Vision.", false,
                        55, "QLED", "4K_UHD", "60", "Quad-Core CA55 4K Engine",
                        List.of("DOLBY_VISION", "HDR10_PLUS"), "24W 2.0ch Dolby Audio", 0, "3x HDMI 2.0, 2x USB, Optical, LAN",
                        "Dual-Band Wi-Fi, Bluetooth 5.1, Chromecast", "Google TV", "1227 x 776 x 268 mm", "200 x 200 mm", 22499, 24499, true, true),
                new TvSpec("tornado-led-43-4k-smart", "oled-tvs", "tornado", "43UA9500E", "Tornado 43\" 4K LED Android TV",
                        "تلفزيون Tornado 43\" 4K LED", "43\" frameless 4K UHD Direct LED smart TV for bedrooms and studios.",
                        "شاشة 43 بوصة 4K UHD بدون إطار بنظام Android TV.", false,
                        43, "LED", "4K_UHD", "60", "Quad-Core 4K HDR Engine",
                        List.of("HLG"), "16W 2.0ch Dolby Audio", 0, "3x HDMI 2.0, 2x USB, RF, LAN",
                        "Wi-Fi, Bluetooth 5.0, Chromecast built-in", "Android TV", "958 x 612 x 215 mm", "200 x 200 mm", 14999, null, false, false),
                new TvSpec("lg-oled-c4-65-bundle", "65-inch-oled", "lg", "OLED65C4-PRO", "LG OLED evo C4 65\" Wall-Mount Kit",
                        "باقة تلفزيون LG OLED evo C4 65\"", "65\" 4K 144 Hz OLED bundled with slim tilt wall-mount and HDMI 2.1 cable.",
                        "شاشة 65 بوصة OLED 4K 144 Hz مع حامل حائط وكابل HDMI 2.1.", false,
                        65, "OLED", "4K_UHD", "144", "Alpha 9 AI Processor 4K Gen7",
                        List.of("DOLBY_VISION", "HLG"), "40W 2.2ch Dolby Atmos", 4, "4x HDMI 2.1 (eARC), 3x USB, Optical, LAN",
                        "Wi-Fi 5, Bluetooth 5.1, AirPlay 2", "webOS 24", "1441 x 826 x 45.1 mm", "300 x 200 mm", 98999, 106999, false, true)
        );
    }

    private static String formatPanelName(String panel) {
        return switch (panel) {
            case "LTPO_OLED" -> "LTPO OLED";
            case "OLED" -> "OLED / AMOLED";
            default -> "IPS LCD";
        };
    }

    private static String formatStorage(int gb) {
        return gb >= 1024 ? (gb / 1024) + " TB" : gb + " GB";
    }

    private static String capitalizeBrand(String slug) {
        return switch (slug) {
            case "apple" -> "Apple";
            case "samsung" -> "Samsung";
            case "lg" -> "LG";
            case "sony" -> "Sony";
            case "asus" -> "ASUS";
            case "xiaomi" -> "Xiaomi";
            case "tornado" -> "Tornado";
            case "sonos" -> "Sonos";
            case "bosch" -> "Bosch";
            case "hp" -> "HP";
            default -> slug;
        };
    }
}
