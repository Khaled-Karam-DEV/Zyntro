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
import static com.zyntro.api.product.seed.ProductSeedCatalog.kf;
import static com.zyntro.api.product.seed.ProductSeedCatalog.officialWarranty;
import static com.zyntro.api.product.seed.ProductSeedCatalog.opt;
import static com.zyntro.api.product.seed.ProductSeedCatalog.var;

/** Realistic 2026 Egypt catalog definitions for Tracks 5-8: Refrigerators (20), Microwaves (20), Audio (20), Gaming (20). */
final class SeedProductBlueprintsB {

    private SeedProductBlueprintsB() {
    }

    static void appendTracks5To8(List<SeedProductEntry> out, CatalogCtx ctx) {
        addRefrigerators(out, ctx);
        addMicrowaves(out, ctx);
        addAudio(out, ctx);
        addGaming(out, ctx);
    }

    private record FridgeSpec(
            String slug, String cat, String brand, String model, String nameEn, String nameAr,
            String shortEn, String shortAr, boolean featured,
            int liters, boolean noFrost, String coolingSystem, boolean inverter, String energy,
            int noiseDb, String dispenser, String door, String colorFinish, String dimensions, String compWarranty,
            int price, Integer compareAt, boolean multiVar, boolean hasWarranty
    ) {}

    private static void addRefrigerators(List<SeedProductEntry> out, CatalogCtx ctx) {
        List<FridgeSpec> rows = new ArrayList<>(20);
        rows.addAll(buildFridgeBatch1());
        rows.addAll(buildFridgeBatch2());

        for (int i = 0; i < rows.size(); i++) {
            FridgeSpec f = rows.get(i);
            String brandEn = capBrand(f.brand());
            int months = "bosch".equals(f.brand()) ? 60 : ("tornado".equals(f.brand()) ? 36 : 24);
            ProductWarranty w = f.hasWarranty() ? officialWarranty(months, brandEn, brandEn) : null;
            List<SpecVar> vars = f.multiVar()
                    ? List.of(
                    var(f.model() + "-SLV", f.liters() + " L / Brushed Steel", f.liters() + " L / ستانلس فضي",
                            List.of(opt("Color", "اللون", "Brushed Steel", "ستانلس فضي")),
                            f.price(), f.compareAt(), 9, true),
                    var(f.model() + "-BLK", f.liters() + " L / Matte Black", f.liters() + " L / أسود مطفي",
                            List.of(opt("Color", "اللون", "Matte Black", "أسود مطفي")),
                            f.price() + 2600, f.compareAt() == null ? null : f.compareAt() + 2600,
                            (i % 4 == 0 ? 0 : 4), false)
            )
                    : List.of(var(f.model() + "-STD", f.liters() + " L Standard", f.liters() + " L قياسي",
                            List.of(), f.price(), f.compareAt(), 7, true));

            Map<String, Object> specs = new LinkedHashMap<>();
            specs.put("capacity_liters", f.liters());
            specs.put("no_frost", f.noFrost());
            specs.put("cooling_system", f.coolingSystem());
            specs.put("inverter_compressor", f.inverter());
            specs.put("energy_class", f.energy());
            specs.put("noise_level_db", f.noiseDb());
            specs.put("dispenser_type", f.dispenser());
            specs.put("door_style", f.door());
            specs.put("color_finish", f.colorFinish());
            specs.put("dimensions", f.dimensions());
            specs.put("compressor_warranty", f.compWarranty());

            List<ProductKeyFeatureGroup> features = List.of(
                    kf("Capacity & Design", "السعة والتصميم",
                            List.of(f.liters() + " L net storage capacity", "Finish: " + f.colorFinish(), "Dimensions: " + f.dimensions()),
                            List.of("سعة تخزين داخلية " + f.liters() + " L", "التشطيب: " + f.colorFinish(), "الأبعاد: " + f.dimensions())),
                    kf("Cooling Performance", "أداء التبريد",
                            List.of((f.noFrost() ? "Frost-free No-Frost airflow" : "Direct-cool refrigeration"),
                                    "Cooling system: " + f.coolingSystem(), "Dispenser: " + f.dispenser()),
                            List.of((f.noFrost() ? "تبريد هوائي No-Frost مانع لتراكم الثلج" : "تبريد مباشر اقتصادي"),
                                    "نظام التبريد: " + f.coolingSystem(), "الموزع: " + f.dispenser())),
                    kf("Compressor & Efficiency", "الضاغط وكفاءة الطاقة",
                            List.of((f.inverter() ? "Digital Inverter variable-speed compressor" : "Standard heavy-duty compressor"),
                                    "Energy Rating: " + f.energy().replace("_PLUS", "+") + " | Low Noise: " + f.noiseDb() + " dB"),
                            List.of((f.inverter() ? "كمبريسور Digital Inverter موفر للطاقة" : "كمبريسور قوي عالي التحمل"),
                                    "كفاءة الطاقة: " + f.energy().replace("_PLUS", "+") + " ومستوى ضوضاء " + f.noiseDb() + " dB")),
                    kf("Warranty & Protection", "الضمان والحماية",
                            List.of("Compressor coverage: " + f.compWarranty(), "Tempered glass shelves with voltage stability protection"),
                            List.of("ضمان الضاغط: " + f.compWarranty(), "أرفف زجاجية مقواة مع حماية من تذبذب التيار"))
            );

            out.add(buildProduct(ctx, "refrigerators", f.slug(), f.cat(), f.brand(), f.model(),
                    f.nameEn(), f.nameAr(), f.shortEn(), f.shortAr(),
                    f.shortEn() + " Built with " + f.coolingSystem() + ", " + f.noiseDb() + " dB quiet operation, and " + f.compWarranty() + ".",
                    f.shortAr() + " مزودة بنظام " + f.coolingSystem() + " وتشغيل هادئ بمستوى " + f.noiseDb() + " dB وضمان " + f.compWarranty() + ".",
                    f.featured(),
                    f.liters() + " L · " + (f.noFrost() ? "No-Frost" : "Frost") + (f.inverter() ? " · Inverter" : ""),
                    specs, features, w, vars));
        }
    }

    private static List<FridgeSpec> buildFridgeBatch1() {
        return List.of(
                new FridgeSpec("lg-instaview-side-by-side-635l", "inverter-fridges", "lg", "GC-X257CSES",
                        "LG InstaView ThinQ 635 L Side-by-Side Fridge", "ثلاجة LG InstaView ThinQ سعة 635 L",
                        "635 L No-Frost Inverter Linear Compressor with knock-twice glass InstaView door.",
                        "سعة 635 L تبريد No-Frost وكمبريسور Inverter وباب زجاجي InstaView.", true,
                        635, true, "LINEARCooling + DoorCooling+ + Hygiene Fresh+", true, "A_PLUS_PLUS", 36,
                        "UVnano Water & Craft Ice Dispenser (Plumbed)", "SIDE_BY_SIDE", "Matte Noble Steel",
                        "1790 x 913 x 735 mm", "10 Years Compressor Warranty", 124999, 136999, true, true),
                new FridgeSpec("lg-french-door-617l", "inverter-fridges", "lg", "GR-Q247CSBV",
                        "LG Multi-Door French Fridge 617 L", "ثلاجة LG متعددة الأبواب 617 L",
                        "617 L DoorCooling+ inverter No-Frost French-door refrigerator with UVnano dispenser.",
                        "سعة 617 L بتصميم French Door وتقنية DoorCooling+ وموزع مياه.", false,
                        617, true, "DoorCooling+ + Multi-Air Flow", true, "A_PLUS_PLUS", 37,
                        "UVnano External Water & Ice Dispenser", "FRENCH_DOOR", "Brushed Stainless Steel",
                        "1793 x 913 x 743 mm", "10 Years Compressor Warranty", 109999, null, false, true),
                new FridgeSpec("lg-smart-inverter-509l", "inverter-fridges", "lg", "GN-F702HLHU",
                        "LG Top-Freezer Inverter 509 L Fridge", "ثلاجة LG إنفرتر 509 L فريزر علوي",
                        "509 L Hygiene Fresh+ No-Frost inverter refrigerator with LINEARCooling.",
                        "سعة 509 L نظام No-Frost مع فلتر Hygiene Fresh+ وكمبريسور Inverter.", false,
                        509, true, "LINEARCooling + DoorCooling+ + Hygiene Fresh+", true, "A_PLUS", 38,
                        "External Chilled Water Dispenser", "TOP_FREEZER", "Platinum Silver",
                        "1800 x 780 x 730 mm", "10 Years Compressor Warranty", 47999, 51999, true, true),
                new FridgeSpec("lg-bottom-freezer-451l", "refrigerators", "lg", "GB-B62PZHMN",
                        "LG Bottom-Freezer NatureFRESH 451 L", "ثلاجة LG فريزر سفلي 451 L",
                        "451 L bottom-freezer No-Frost smart inverter with FRESHBalancer crisper.",
                        "سعة 451 L فريزر سفلي وتقنية No-Frost ودرج FRESHBalancer.", false,
                        451, true, "DoorCooling+ + LINEARCooling", true, "A_PLUS_PLUS", 35,
                        "None (Twist Ice Maker Inside)", "BOTTOM_FREEZER", "Brushed Graphite",
                        "1850 x 705 x 740 mm", "10 Years Compressor Warranty", 48999, null, true, true),
                new FridgeSpec("lg-no-frost-395l", "refrigerators", "lg", "GN-B422PLGB",
                        "LG Smart Inverter 395 L Silver Fridge", "ثلاجة LG إنفرتر 395 L فضي",
                        "395 L quiet No-Frost kitchen refrigerator rated A+ energy efficiency.",
                        "سعة 395 L هادئة بنظام No-Frost وكفاءة طاقة A+.", false,
                        395, true, "Multi-Air Flow + DoorCooling+", true, "A_PLUS", 38,
                        "None", "TOP_FREEZER", "Dark Graphite Silver",
                        "1720 x 700 x 680 mm", "10 Years Compressor Warranty", 33999, 36999, false, false),
                new FridgeSpec("samsung-bespoke-french-640l", "inverter-fridges", "samsung", "RF65A967FSR",
                        "Samsung Bespoke Family Hub 640 L", "ثلاجة Samsung Bespoke سعة 640 L",
                        "640 L Triple Cooling French-door inverter fridge with Beverage Center.",
                        "سعة 640 L بتبريد Triple Cooling وكمبريسور Digital Inverter.", true,
                        640, true, "Triple Cooling + Metal Cooling", true, "A_PLUS_PLUS", 37,
                        "Internal Beverage Center & Dual Auto Ice Maker", "FRENCH_DOOR", "Refined Stainless Steel",
                        "1825 x 912 x 723 mm", "20 Years Digital Inverter Warranty", 129999, 139999, true, true),
                new FridgeSpec("samsung-twin-cooling-528l", "inverter-fridges", "samsung", "RT53K6540SL",
                        "Samsung Twin Cooling Plus 528 L", "ثلاجة Samsung Twin Cooling سعة 528 L",
                        "528 L Digital Inverter No-Frost with 5 convertible freezer-to-fridge modes.",
                        "سعة 528 L بنظام Twin Cooling Plus وكمبريسور Digital Inverter.", false,
                        528, true, "Twin Cooling Plus (5 Convertible Modes)", true, "A_PLUS", 39,
                        "External Water Dispenser", "TOP_FREEZER", "Ez Clean Steel",
                        "1785 x 790 x 720 mm", "20 Years Digital Inverter Warranty", 46999, null, true, true),
                new FridgeSpec("samsung-spacemax-side-by-side-655l", "inverter-fridges", "samsung", "RS64R5301B4",
                        "Samsung SpaceMax Side-by-Side 655 L", "ثلاجة Samsung SpaceMax 655 L",
                        "655 L SpaceMax thin-wall insulation No-Frost side-by-side in Gentle Black.",
                        "سعة 655 L بتقنية SpaceMax وتبريد No-Frost وكمبريسور Inverter.", false,
                        655, true, "All-Around Cooling + SpaceMax", true, "A_PLUS_PLUS", 38,
                        "External Ice & Water Dispenser", "SIDE_BY_SIDE", "Gentle Black Matte",
                        "1780 x 912 x 716 mm", "20 Years Digital Inverter Warranty", 78999, 85999, false, true),
                new FridgeSpec("samsung-digital-inverter-440l", "refrigerators", "samsung", "RT44A6640S9",
                        "Samsung Digital Inverter 440 L Fridge", "ثلاجة Samsung إنفرتر 440 L",
                        "440 L All-Around Cooling No-Frost refrigerator with external water dispenser.",
                        "سعة 440 L بنظام No-Frost وموزع مياه خارجي وكفاءة طاقة A+.", false,
                        440, true, "All-Around Cooling + Optimal Fresh+", true, "A_PLUS", 39,
                        "External Chilled Water Dispenser", "TOP_FREEZER", "Refined Inox",
                        "1785 x 700 x 672 mm", "20 Years Digital Inverter Warranty", 38999, 41999, true, true),
                new FridgeSpec("samsung-bottom-mount-385l", "refrigerators", "samsung", "RB38T600FSA",
                        "Samsung SpaceMax Bottom-Freezer 385 L", "ثلاجة Samsung فريزر سفلي 385 L",
                        "385 L Optimal Fresh+ bottom-freezer No-Frost with 20-year compressor support.",
                        "سعة 385 L فريزر سفلي بتقنية SpaceMax وNo-Frost.", false,
                        385, true, "All-Around Cooling + SpaceMax", true, "A_PLUS_PLUS", 35,
                        "None", "BOTTOM_FREEZER", "Metal Graphite",
                        "2030 x 595 x 658 mm", "20 Years Digital Inverter Warranty", 36499, null, false, false)
        );
    }

    private static List<FridgeSpec> buildFridgeBatch2() {
        return List.of(
                new FridgeSpec("bosch-serie6-vitafresh-559l", "inverter-fridges", "bosch", "KGN56XI40N",
                        "Bosch Serie 6 VitaFresh XXL 559 L", "ثلاجة Bosch Serie 6 سعة 559 L",
                        "559 L German-engineered VitaFresh Pro bottom-freezer No-Frost A++.",
                        "سعة 559 L هندسة ألمانية بنظام VitaFresh وNo-Frost وكفاءة A++.", true,
                        559, true, "VitaFresh Plus 0 C + MultiAirflow", true, "A_PLUS_PLUS", 38,
                        "None (Twist Ice Box)", "BOTTOM_FREEZER", "Anti-Fingerprint Brushed Inox",
                        "1930 x 700 x 800 mm", "10 Years EcoSilence Compressor Warranty", 64999, 69999, true, true),
                new FridgeSpec("bosch-serie4-nofrost-435l", "inverter-fridges", "bosch", "KGN49AI30M",
                        "Bosch Serie 4 MultiAirflow 435 L", "ثلاجة Bosch Serie 4 سعة 435 L",
                        "435 L anti-fingerprint brushed steel No-Frost inverter refrigerator.",
                        "سعة 435 L ستانلس مقاوم للبصمات وتبريد No-Frost وInverter.", false,
                        435, true, "VitaFresh + MultiAirflow", true, "A_PLUS_PLUS", 40,
                        "None", "BOTTOM_FREEZER", "Anti-Fingerprint Inox",
                        "2030 x 700 x 670 mm", "10 Years Compressor Warranty", 51999, null, false, true),
                new FridgeSpec("bosch-serie6-side-by-side-562l", "inverter-fridges", "bosch", "KAN92VI35",
                        "Bosch Serie 6 Side-by-Side 562 L", "ثلاجة Bosch بابين 562 L",
                        "562 L SuperCooling & SuperFreezing No-Frost inverter side-by-side.",
                        "سعة 562 L بابين متجاورين بتقنية No-Frost وكفاءة A+.", false,
                        562, true, "MultiAirflow + SuperCooling", true, "A_PLUS", 41,
                        "Internal Ice Twister", "SIDE_BY_SIDE", "Brushed Stainless Steel",
                        "1756 x 912 x 732 mm", "10 Years Compressor Warranty", 89999, 96999, true, true),
                new FridgeSpec("bosch-serie2-compact-326l", "refrigerators", "bosch", "KGN36VL35",
                        "Bosch Serie 2 VitaFresh 326 L Fridge", "ثلاجة Bosch Serie 2 سعة 326 L",
                        "326 L quiet 39 dB apartment No-Frost bottom-freezer refrigerator.",
                        "سعة 326 L بتشغيل هادئ ونظام No-Frost وتصميم عصري.", false,
                        326, true, "MultiAirflow No-Frost", false, "A", 39,
                        "None", "BOTTOM_FREEZER", "Inox-look",
                        "1860 x 600 x 660 mm", "5 Years Official Warranty", 33999, null, false, true),
                new FridgeSpec("tornado-inverter-486l-black", "inverter-fridges", "tornado", "RF-480T-BK",
                        "Tornado No-Frost Inverter 486 L Glass Black", "ثلاجة Tornado إنفرتر 486 L أسود زجاجي",
                        "486 L tempered black glass door No-Frost inverter fridge with Plasma filter.",
                        "سعة 486 L باب زجاجي أسود مع فلتر Plasma ونظام Inverter No-Frost.", true,
                        486, true, "Hybrid Cooling + Ag+ Nano Deodorizer", true, "A_PLUS", 38,
                        "None (Ice Maker Box)", "TOP_FREEZER", "Tempered Black Glass",
                        "1770 x 700 x 720 mm", "10 Years ElAraby Compressor Warranty", 35999, 38999, true, true),
                new FridgeSpec("tornado-450l-digital-silver", "refrigerators", "tornado", "RF-450T-SL",
                        "Tornado Digital Display 450 L No-Frost", "ثلاجة Tornado ديجيتال 450 L",
                        "450 L digital touch control No-Frost family fridge with 10-year compressor coverage.",
                        "سعة 450 L بشاشة تحكم ديجيتال ونظام No-Frost متكامل.", false,
                        450, true, "Multi-Air Flow + Plasma Ionizer", false, "A", 40,
                        "None", "TOP_FREEZER", "Stainless Silver",
                        "1670 x 700 x 720 mm", "10 Years ElAraby Compressor Warranty", 27999, 30499, true, true),
                new FridgeSpec("tornado-386l-bottom-freezer", "refrigerators", "tornado", "RF-386BF-SL",
                        "Tornado Bottom-Freezer 386 L No-Frost", "ثلاجة Tornado فريزر سفلي 386 L",
                        "386 L ergonomic waist-level fresh zone with Nano Silver odor control.",
                        "سعة 386 L فريزر سفلي بنظام No-Frost وفلتر مضاد للروائح.", false,
                        386, true, "No-Frost + Ag+ Nano Deodorizer", false, "A", 40,
                        "None", "BOTTOM_FREEZER", "Metallic Silver",
                        "1720 x 645 x 680 mm", "10 Years ElAraby Compressor Warranty", 25499, null, false, false),
                new FridgeSpec("tornado-350l-family-silver", "refrigerators", "tornado", "RF-350T-SL",
                        "Tornado 350 L No-Frost Everyday Fridge", "ثلاجة Tornado 350 L نوفروست",
                        "350 L heavy-duty shelves and fast ice tray No-Frost top-freezer.",
                        "سعة 350 L بأرفف زجاجية قوية وتبريد No-Frost سريع.", false,
                        350, true, "Multi-Flow No-Frost", false, "A", 41,
                        "None", "TOP_FREEZER", "Brushed Silver",
                        "1640 x 645 x 670 mm", "10 Years ElAraby Compressor Warranty", 21499, 22999, false, true),
                new FridgeSpec("tornado-295l-compact-defrost", "refrigerators", "tornado", "RF-295D-WH",
                        "Tornado 295 L Studio Compact Fridge", "ثلاجة Tornado 295 L",
                        "295 L compact apartment refrigerator with Energy Class B efficiency.",
                        "سعة 295 L مدمجة مناسبة للشقق والاستوديوهات بكفاءة طاقة B.", false,
                        295, false, "Direct Defrost Cooling", false, "B", 42,
                        "None", "TOP_FREEZER", "Gloss White",
                        "1520 x 600 x 630 mm", "5 Years ElAraby Compressor Warranty", 16499, null, false, false),
                new FridgeSpec("lg-doorcooling-600l-matte", "inverter-fridges", "lg", "GR-F802HLHU",
                        "LG DoorCooling+ Matte Black 600 L", "ثلاجة LG DoorCooling+ سعة 600 L",
                        "600 L Wi-Fi ThinQ No-Frost inverter refrigerator with Hygiene Fresh+.",
                        "سعة 600 L أسود مطفي بتقنية DoorCooling+ وWi-Fi ThinQ.", false,
                        600, true, "DoorCooling+ + LINEARCooling + Wi-Fi ThinQ", true, "A_PLUS_PLUS", 36,
                        "Internal Water Tank Dispenser", "TOP_FREEZER", "Matte Black Steel",
                        "1840 x 860 x 730 mm", "10 Years Inverter Linear Warranty", 61999, 66999, false, true)
        );
    }

    private record MicroSpec(
            String slug, String brand, String model, String nameEn, String nameAr,
            String shortEn, String shortAr, boolean featured,
            int liters, int watts, boolean grill, String ctrl,
            String cavityMaterial, String turntableSize, String programs, boolean childLock,
            String colorFinish, String dimensions,
            int price, Integer compareAt, boolean multiVar, boolean hasWarranty
    ) {}

    private static void addMicrowaves(List<SeedProductEntry> out, CatalogCtx ctx) {
        List<MicroSpec> rows = new ArrayList<>(20);
        rows.addAll(buildMicroBatch1());
        rows.addAll(buildMicroBatch2());

        for (int i = 0; i < rows.size(); i++) {
            MicroSpec m = rows.get(i);
            String brandEn = capBrand(m.brand());
            int months = "bosch".equals(m.brand()) || "tornado".equals(m.brand()) ? 24 : 12;
            ProductWarranty w = m.hasWarranty() ? officialWarranty(months, brandEn, brandEn) : null;
            List<SpecVar> vars = m.multiVar()
                    ? List.of(
                    var(m.model() + "-BLK", m.liters() + " L / Matte Black", m.liters() + " L / أسود مطفي",
                            List.of(opt("Color", "اللون", "Matte Black", "أسود مطفي")),
                            m.price(), m.compareAt(), 12, true),
                    var(m.model() + "-SLV", m.liters() + " L / Brushed Silver", m.liters() + " L / فضي",
                            List.of(opt("Color", "اللون", "Brushed Silver", "فضي")),
                            m.price() + 500, m.compareAt() == null ? null : m.compareAt() + 500,
                            (i % 4 == 0 ? 0 : 7), false)
            )
                    : List.of(var(m.model() + "-STD", m.liters() + " L Standard", m.liters() + " L قياسي",
                            List.of(), m.price(), m.compareAt(), 10, true));

            Map<String, Object> specs = new LinkedHashMap<>();
            specs.put("capacity_liters", m.liters());
            specs.put("turntable_size", m.turntableSize());
            specs.put("power_watts", m.watts());
            specs.put("has_grill", m.grill());
            specs.put("cooking_programs", m.programs());
            specs.put("child_lock", m.childLock());
            specs.put("control_type", m.ctrl());
            specs.put("cavity_material", m.cavityMaterial());
            specs.put("color_finish", m.colorFinish());
            specs.put("dimensions", m.dimensions());

            List<ProductKeyFeatureGroup> features = List.of(
                    kf("Capacity & Power", "السعة والقدرة",
                            List.of(m.liters() + " L chamber with " + m.turntableSize() + " turntable", m.watts() + " W output power"),
                            List.of("سعة داخلية " + m.liters() + " L وقرص دوار " + m.turntableSize(), "قدرة كهربائية " + m.watts() + " W")),
                    kf("Cooking & Grill", "برامج الطهي والشواء",
                            List.of(m.programs(), (m.grill() ? "Built-in quartz/heater grill for crispy browning" : "Precision solo microwave heating & defrosting")),
                            List.of("البرامج: " + m.programs(), (m.grill() ? "شواية مدمجة لتحمير وطهي الطعام" : "تسخين وإذابة سريعة ومتوازنة"))),
                    kf("Interior & Safety", "التجويف الداخلي والأمان",
                            List.of("Cavity: " + m.cavityMaterial(), (m.childLock() ? "Child safety lock enabled" : "Easy-open push handle"), "Dimensions: " + m.dimensions()),
                            List.of("التجويف الداخلي: " + m.cavityMaterial(), (m.childLock() ? "مزود بقفل أمان للأطفال" : "باب سهل الفتح والتنظيف"), "الأبعاد: " + m.dimensions()))
            );

            out.add(buildProduct(ctx, "microwaves", m.slug(), "microwaves", m.brand(), m.model(),
                    m.nameEn(), m.nameAr(), m.shortEn(), m.shortAr(),
                    m.shortEn() + " Features " + m.cavityMaterial() + " interior, " + m.programs() + ", and " + m.dimensions() + " footprint.",
                    m.shortAr() + " مصمم بتجويف " + m.cavityMaterial() + " مع " + m.programs() + " وأبعاد " + m.dimensions() + ".",
                    m.featured(),
                    m.liters() + " L · " + m.watts() + " W" + (m.grill() ? " · Grill" : ""),
                    specs, features, w, vars));
        }
    }

    private static List<MicroSpec> buildMicroBatch1() {
        return List.of(
                new MicroSpec("lg-neochef-42l-smart-inverter", "lg", "MH8265DIS", "LG NeoChef 42 L Smart Inverter Grill",
                        "ميكروويف LG NeoChef 42 L شواية إنفرتر", "42 L Smart Inverter 1200 W microwave with quartz grill & EasyClean.",
                        "سعة 42 L وقدرة 1200 W بتقنية Smart Inverter وشواية مدمجة.", true,
                        42, 1200, true, "DIGITAL_TOUCH", "Anti-Bacterial EasyClean Enamel", "360 mm Hexagonal Ring",
                        "8 Auto-Cook, Slow Cook, Yogurt, Quartz Grill", true, "Smoked Black Tempered Glass", "306 x 544 x 458 mm",
                        14499, 15999, true, true),
                new MicroSpec("lg-neochef-32l-solo-inverter", "lg", "MS3235GIS", "LG NeoChef 32 L Inverter Solo",
                        "ميكروويف LG NeoChef 32 L إنفرتر", "32 L even-heating Smart Inverter 1000 W with 99.99% EasyClean coating.",
                        "سعة 32 L وقدرة 1000 W بتوزيع حرارة متوازن وسهولة تنظيف.", false,
                        32, 1000, false, "DIGITAL_TOUCH", "Anti-Bacterial EasyClean Enamel", "320 mm Hexagonal Ring",
                        "6 Inverter Defrost & Reheat Presets", true, "Matte Black Glass", "291 x 508 x 389 mm",
                        10499, null, true, true),
                new MicroSpec("lg-neochef-25l-compact", "lg", "MS2535GIS", "LG NeoChef 25 L Smart Inverter",
                        "ميكروويف LG NeoChef 25 L", "25 L compact tempered-glass door Smart Inverter 1000 W microwave.",
                        "سعة 25 L مدمج بقدرة 1000 W وتقنية Smart Inverter.", false,
                        25, 1000, false, "DIGITAL_TOUCH", "Anti-Bacterial EasyClean Enamel", "292 mm Glass Turntable",
                        "6 Auto Reheat & Healthy Fry Programs", true, "Black Tempered Glass", "272 x 476 x 369 mm",
                        8699, 9499, false, true),
                new MicroSpec("lg-charcoal-convection-39l", "lg", "MJ3965BIS", "LG NeoChef 39 L Charcoal Convection",
                        "فرن وميكروويف LG NeoChef 39 L", "39 L Charcoal Lighting Heater Air Fry + Grill + Microwave 1350 W.",
                        "سعة 39 L بتقنية Charcoal Air Fry والشواية بقدرة 1350 W.", true,
                        39, 1350, true, "DIAL_DIGITAL", "Stainless Steel EasyClean Cavity", "360 mm Convection Tray",
                        "Healthy Air Fry, Charcoal Grill, Convection Bake, Slow Cook", true, "Matte Black Stainless", "325 x 544 x 525 mm",
                        21499, 23499, false, true),
                new MicroSpec("samsung-bespoke-30l-grill", "samsung", "MG30T5018CK", "Samsung Bespoke 30 L Grill Fry",
                        "ميكروويف Samsung Bespoke 30 L", "30 L Ceramic Enamel Grill Fry microwave with 900 W + crust plate.",
                        "سعة 30 L بطلاء سيراميك داخلي ووظيفة Grill Fry بقدرة 900 W.", true,
                        30, 900, true, "DIGITAL_TOUCH", "Scratch-Resistant Ceramic Enamel", "318 mm Glass Turntable",
                        "Grill Fry, Bread Defrost, Home Dessert, Eco Mode", true, "Clean Charcoal", "297 x 517 x 425 mm",
                        11499, 12699, true, true),
                new MicroSpec("samsung-hotblast-32l-convection", "samsung", "MC32K7055CT", "Samsung HotBlast 32 L Slim Fry Oven",
                        "فرن ميكروويف Samsung HotBlast 32 L", "32 L HotBlast air-convection & 1400 W grill ceramic cavity.",
                        "سعة 32 L بتقنية HotBlast والطبخ الصحي بدون زيت بقدرة 1400 W.", false,
                        32, 1400, true, "DIAL_DIGITAL", "Ceramic Enamel Cavity", "345 mm Turntable",
                        "HotBlast Convection, Slim Fry, Dough Proof, Yogurt", true, "Black Stainless", "330 x 523 x 515 mm",
                        17499, null, false, true),
                new MicroSpec("samsung-ceramic-28l-grill", "samsung", "MG28F303TAK", "Samsung 28 L Ceramic Inside Grill",
                        "ميكروويف Samsung 28 L بشواية", "28 L scratch-resistant ceramic interior with 900 W power & Eco mode.",
                        "سعة 28 L مطلي بالسيراميك المقاوم للخدش مع شواية مدمجة.", false,
                        28, 900, true, "DIAL_DIGITAL", "Ceramic Enamel Inside", "318 mm Glass Turntable",
                        "6 Power Levels, Auto Cook, Deodorization, Eco Mode", true, "Black Mirror", "297 x 517 x 444 mm",
                        8499, 9299, true, false),
                new MicroSpec("samsung-solo-23l-quick-defrost", "samsung", "MS23K3513AS", "Samsung 23 L Quick Defrost Solo",
                        "ميكروويف Samsung 23 L ديجيتال", "23 L 800 W solo digital microwave with auto-deodorization.",
                        "سعة 23 L بقدرة 800 W وإذابة سريعة وإزالة الروائح.", false,
                        23, 800, false, "DIGITAL_TOUCH", "Ceramic Enamel Inside", "288 mm Glass Turntable",
                        "Quick Defrost, Keep Warm, Deodorization", true, "Silver Inox", "275 x 489 x 374 mm",
                        6299, null, false, true),
                new MicroSpec("bosch-serie8-builtin-44l", "bosch", "CMG633BS1", "Bosch Serie 8 Built-In 44 L Oven",
                        "فرن وميكروويف Bosch Serie 8 مدمج 44 L", "44 L integrated stainless oven + 3100 W 4D HotAir + microwave combo.",
                        "فرن وميكروويف بلت-إن 44 L بقدرة 3100 W وتقنية 4D HotAir.", true,
                        44, 3100, true, "DIAL_DIGITAL", "Anthracite Enamel + Drop-Down Door", "Built-In Flatbed (No Turntable)",
                        "4D HotAir, VarioGrill, 14 AutoPilot Programs, TFT Ring", true, "Brushed Stainless + Black Glass", "455 x 594 x 548 mm",
                        46999, 50999, false, true),
                new MicroSpec("bosch-serie6-builtin-25l", "bosch", "BFL634GS1", "Bosch Serie 6 Built-In 25 L",
                        "ميكروويف Bosch Serie 6 مدمج 25 L", "25 L handleless AutoPilot 7 built-in 900 W inverter microwave.",
                        "ميكروويف مدمج بدون مقبض 25 L بقدرة 900 W وشاشة TFT.", false,
                        25, 900, false, "DIGITAL_TOUCH", "Stainless Steel Interior", "Built-In 315 mm Glass Base",
                        "AutoPilot 7 Programs, 5 Power Levels", true, "Black Glass & Inox", "382 x 594 x 369 mm",
                        28499, null, true, true)
        );
    }

    private static List<MicroSpec> buildMicroBatch2() {
        return List.of(
                new MicroSpec("bosch-serie4-freestanding-25l", "bosch", "FEL053MS2", "Bosch Serie 4 25 L Freestanding Grill",
                        "ميكروويف Bosch Serie 4 سعة 25 L", "25 L stainless freestanding microwave with 900 W + 1200 W quartz grill.",
                        "سعة 25 L قائم بذاته مع شواية 1200 W وبرامج AutoPilot.", false,
                        25, 1200, true, "DIAL_DIGITAL", "Lacquered Grey Cavity", "270 mm Glass Turntable",
                        "AutoPilot 8 Programs, Quartz Grill + Combi", true, "Brushed Stainless Steel", "290 x 495 x 370 mm",
                        12499, 13499, false, true),
                new MicroSpec("bosch-serie2-20l-solo", "bosch", "FEL023MS2", "Bosch Serie 2 20 L Compact Solo",
                        "ميكروويف Bosch Serie 2 سعة 20 L", "20 L 800 W LED digital solo microwave with rotary control.",
                        "سعة 20 L مدمجة بقدرة 800 W وتحكم رقمي سهل.", false,
                        20, 800, false, "DIAL_DIGITAL", "Painted Easy-Clean Steel", "255 mm Glass Turntable",
                        "AutoPilot 7 Cooking & Defrost Programs", true, "Black / Silver Trim", "260 x 442 x 345 mm",
                        8999, null, false, false),
                new MicroSpec("tornado-36l-digital-grill", "tornado", "TM-36MK", "Tornado 36 L Family Grill Microwave",
                        "ميكروويف Tornado 36 L بالشواية", "36 L spacious family microwave with 1000 W + 1100 W top grill & 10 levels.",
                        "سعة عائلية 36 L مع شواية مدمجة و10 مستويات طاقة.", false,
                        36, 1100, true, "DIGITAL_TOUCH", "Easy-Clean Grey Enamel", "315 mm Glass Turntable",
                        "6 Auto Menus, Multi-Stage Cooking, Weight Defrost", true, "Black Mirror Glass", "306 x 513 x 425 mm",
                        7699, 8499, true, true),
                new MicroSpec("tornado-30l-mirror-grill", "tornado", "TM-30EG", "Tornado 30 L Mirror Door Grill",
                        "ميكروويف Tornado 30 L باب مراية", "30 L sleek black mirror microwave with 900 W + 1000 W grill & child lock.",
                        "سعة 30 L باب مراية أنيق مع شواية وقفل حماية للأطفال.", false,
                        30, 1000, true, "DIGITAL_TOUCH", "Non-Stick Grey Cavity", "315 mm Glass Turntable",
                        "8 Auto-Cook Menus, Grill Combi, Quick Start", true, "Full Mirror Black", "290 x 510 x 410 mm",
                        6299, 6899, true, true),
                new MicroSpec("tornado-25l-digital-grill", "tornado", "TM-25DG", "Tornado 25 L Digital + Grill",
                        "ميكروويف Tornado 25 L ديجيتال بشواية", "25 L 900 W microwave with 1000 W grill and weight defrost.",
                        "سعة 25 L بقدرة 900 W مع شواية 1000 W وإذابة بالوزن.", false,
                        25, 1000, true, "DIGITAL_TOUCH", "Painted Grey Steel", "270 mm Glass Turntable",
                        "8 Auto Menus, Grill + Micro Combi", true, "Silver / Black Front", "281 x 483 x 395 mm",
                        5299, null, false, true),
                new MicroSpec("tornado-25l-solo-silver", "tornado", "TM-25MS", "Tornado 25 L Solo Silver",
                        "ميكروويف Tornado 25 L سولو", "25 L 900 W everyday solo digital microwave in silver finish.",
                        "سعة 25 L بقدرة 900 W للاستخدام اليومي السريع.", false,
                        25, 900, false, "DIGITAL_TOUCH", "Easy-Clean Grey Interior", "270 mm Glass Turntable",
                        "5 Power Levels, Speed Defrost", true, "Metallic Silver", "281 x 483 x 380 mm",
                        4499, 4899, false, false),
                new MicroSpec("tornado-20l-mechanical-solo", "tornado", "TM-20M", "Tornado 20 L Mechanical Dial Solo",
                        "ميكروويف Tornado 20 L مانيوال", "20 L classic dual-dial 700 W mechanical microwave with 35-min timer.",
                        "سعة 20 L بتحكم مانيوال كلاسيكي بقدرة 700 W.", false,
                        20, 700, false, "MECHANICAL", "Painted White Cavity", "255 mm Glass Turntable",
                        "5 Heat Levels, 35-Minute Rotary Timer", false, "Classic White / Silver", "258 x 440 x 340 mm",
                        3699, null, false, true),
                new MicroSpec("tornado-electric-oven-48l", "tornado", "TEO-48D", "Tornado Digital Convection Oven 48 L",
                        "فرن كهربائي Tornado ديجيتال 48 L", "48 L electric convection & rotisserie oven with 2000 W dual heating.",
                        "فرن كهربائي 48 L بقدرة 2000 W مع شواية ومروحة توزيع.", false,
                        48, 2000, true, "DIAL_DIGITAL", "Galvanized Non-Stick Steel", "Rectangular Enamel Tray + Rotisserie",
                        "Convection Fan, Rotisserie, 100-250 C Thermostat", true, "Matte Black / Chrome", "360 x 565 x 430 mm",
                        5799, 6399, true, true),
                new MicroSpec("tornado-electric-oven-65l", "tornado", "TEO-65G", "Tornado XXL Rotisserie Oven 65 L",
                        "فرن كهربائي Tornado سعة 65 L", "65 L heavy-duty dual-glass door oven 2200 W for baking & roasting.",
                        "فرن عائلي كبير 65 L بقدرة 2200 W وزجاج حراري مزدوج.", false,
                        65, 2200, true, "MECHANICAL", "Galvanized Heavy-Duty Cavity", "Large Baking Pan + Rotisserie Spit",
                        "Dual Heating Elements, Turbo Fan, Interior Lamp", false, "Stainless & Black", "400 x 620 x 470 mm",
                        7199, null, false, false),
                new MicroSpec("samsung-mc35-convection-35l", "samsung", "MC35R8058CC", "Samsung Smart Oven 35 L Air Fry",
                        "فرن وميكروويف Samsung 35 L Air Fry", "35 L Air Fry + Convection + Grill 1450 W in charcoal matte finish.",
                        "سعة 35 L قلاية هوائية وشواية وميكروويف بقدرة 1450 W.", false,
                        35, 1450, true, "DIAL_DIGITAL", "Ceramic Enamel Cavity", "380 mm Crusty Plate",
                        "Air Fry, Convection Bake, Proof & Yogurt, Grill", true, "Charcoal Matte", "345 x 528 x 481 mm",
                        19999, 21999, false, true)
        );
    }

    private record AudioSpec(
            String slug, String cat, String brand, String model, String nameEn, String nameAr,
            String shortEn, String shortAr, boolean featured,
            String form, boolean anc, int battHrs, String bt, String water,
            String driverSize, String chargingType, String portType, String codecs, String mics, int weightG,
            int price, Integer compareAt, boolean multiVar, boolean hasWarranty
    ) {}

    private static void addAudio(List<SeedProductEntry> out, CatalogCtx ctx) {
        List<AudioSpec> rows = new ArrayList<>(20);
        rows.addAll(buildAudioBatch1());
        rows.addAll(buildAudioBatch2());

        for (int i = 0; i < rows.size(); i++) {
            AudioSpec a = rows.get(i);
            String brandEn = capBrand(a.brand());
            int months = "sonos".equals(a.brand()) ? 24 : 12;
            ProductWarranty w = a.hasWarranty() ? officialWarranty(months, brandEn, brandEn) : null;
            List<SpecVar> vars = a.multiVar()
                    ? List.of(
                    var(a.model() + "-BLK", "Midnight Black", "أسود منتصف الليل",
                            List.of(opt("Color", "اللون", "Midnight Black", "أسود منتصف الليل")),
                            a.price(), a.compareAt(), 18, true),
                    var(a.model() + "-WHT", "Cloud Silver", "فضي سحابي",
                            List.of(opt("Color", "اللون", "Cloud Silver", "فضي سحابي")),
                            a.price(), a.compareAt(), (i % 4 == 0 ? 0 : 11), false)
            )
                    : List.of(var(a.model() + "-STD", "Standard Edition", "الإصدار القياسي",
                            List.of(), a.price(), a.compareAt(), 15, true));

            Map<String, Object> specs = new LinkedHashMap<>();
            specs.put("form_factor", a.form());
            specs.put("weight_g", a.weightG());
            specs.put("active_noise_cancelling", a.anc());
            specs.put("driver_size", a.driverSize());
            specs.put("codec_support", a.codecs());
            specs.put("microphones", a.mics());
            specs.put("battery_hours", a.battHrs());
            specs.put("charging_type", a.chargingType());
            specs.put("bluetooth_version", a.bt());
            specs.put("port_type", a.portType());
            specs.put("water_resistance", a.water());

            List<ProductKeyFeatureGroup> features = List.of(
                    kf("Audio Architecture", "هندسة الصوت",
                            List.of("Driver unit: " + a.driverSize(), "Supported codecs: " + a.codecs()),
                            List.of("وحدة الصوت: " + a.driverSize(), "الترميزات المدعومة: " + a.codecs())),
                    kf("Noise Control & Calls", "العزل والمكالمات",
                            List.of(a.anc() ? "Active Noise Cancellation (ANC) with Transparency mode" : "Precision acoustic tuning for open clarity",
                                    "Microphones: " + a.mics()),
                            List.of(a.anc() ? "عزل ضوضاء نشط ANC مع وضع الشفافية" : "توزيع صوتي نقي وواضح",
                                    "الميكروفونات: " + a.mics())),
                    kf("Battery & Charging", "البطارية والشحن",
                            List.of("Up to " + a.battHrs() + " hrs playback / operation", "Charging: " + a.chargingType() + " via " + a.portType()),
                            List.of("تشغيل حتى " + a.battHrs() + " ساعة", "الشحن: " + a.chargingType() + " عبر " + a.portType())),
                    kf("Connectivity & Build", "الاتصال والتصميم",
                            List.of("Wireless: " + a.bt(), "Protection: " + a.water() + " | Weight: " + a.weightG() + " g"),
                            List.of("الاتصال اللاسلكي: " + a.bt(), "الحماية: " + a.water() + " | الوزن: " + a.weightG() + " g"))
            );

            out.add(buildProduct(ctx, "audio", a.slug(), a.cat(), a.brand(), a.model(),
                    a.nameEn(), a.nameAr(), a.shortEn(), a.shortAr(),
                    a.shortEn() + " Built with " + a.driverSize() + " drivers, " + a.codecs() + " support, and " + a.bt() + ".",
                    a.shortAr() + " مزودة بمحركات " + a.driverSize() + " ودعم " + a.codecs() + " واتصال " + a.bt() + ".",
                    a.featured(),
                    (a.anc() ? "ANC · " : "") + a.battHrs() + "h · " + a.bt(),
                    specs, features, w, vars));
        }
    }

    private static List<AudioSpec> buildAudioBatch1() {
        return List.of(
                new AudioSpec("apple-airpods-pro-2-usbc", "anc-earbuds", "apple", "MTJV3",
                        "Apple AirPods Pro 2nd Gen USB-C", "سماعة Apple AirPods Pro 2 USB-C",
                        "H2 chip 2x Active Noise Cancellation, Adaptive Audio, MagSafe USB-C case.",
                        "عزل ضوضاء ANC مضاعف بشريحة H2 وحافظة شحن MagSafe USB-C.", true,
                        "IN_EAR_TWS", true, 30, "Bluetooth 5.3", "IPX4",
                        "11 mm Custom High-Excursion Apple Driver", "USB-C + MagSafe + Qi Wireless", "USB-C",
                        "AAC, SBC, ALAC Lossless (Vision Pro)", "Dual Beamforming + Inward Mic", 51,
                        13499, 14499, false, true),
                new AudioSpec("apple-airpods-4-anc", "anc-earbuds", "apple", "MXP93",
                        "Apple AirPods 4 with Active Noise Cancellation", "سماعة Apple AirPods 4 ANC",
                        "Open-ear comfort with H2 Active Noise Cancellation & Conversation Awareness.",
                        "تصميم مريح مع عزل ضوضاء ANC وشحن لاسلكي وبطارية 30 ساعة.", true,
                        "IN_EAR_TWS", true, 30, "Bluetooth 5.3", "IPX4",
                        "11 mm Custom Apple H2 Driver", "USB-C + Apple Watch / Qi Wireless", "USB-C",
                        "AAC, SBC, Personalized Spatial Audio", "Dual Beamforming + Voice Isolation", 44,
                        9999, null, false, true),
                new AudioSpec("apple-airpods-4-standard", "wireless-earbuds", "apple", "MXP63",
                        "Apple AirPods 4 USB-C Edition", "سماعة Apple AirPods 4 USB-C",
                        "Personalized Spatial Audio open-ear earbuds with 30-hour USB-C case.",
                        "صوت مكاني Spatial Audio وعمر بطارية 30 ساعة مع منفذ USB-C.", false,
                        "IN_EAR_TWS", false, 30, "Bluetooth 5.3", "IPX4",
                        "11 mm Custom Apple H2 Driver", "USB-C Fast Charge (1 hr in 5 mins)", "USB-C",
                        "AAC, SBC, Dynamic Head Tracking", "Dual Beamforming Microphones", 41,
                        7299, 7899, false, false),
                new AudioSpec("apple-airpods-max-usbc", "anc-earbuds", "apple", "MWW43",
                        "Apple AirPods Max USB-C Over-Ear", "سماعة رأس Apple AirPods Max USB-C",
                        "Anodized aluminum over-ear ANC headphones with lossless USB-C audio.",
                        "سماعة رأس فاخرة من الألومنيوم بعزل ANC ومنفذ USB-C.", false,
                        "OVER_EAR", true, 20, "Bluetooth 5.0", "NONE",
                        "40 mm Apple-Designed Dynamic Driver", "USB-C Fast Charge (1.5h in 5 mins)", "USB-C",
                        "AAC, SBC, USB-C Lossless", "9 Microphones (8 ANC + 3 Voice)", 386,
                        28999, null, true, true),
                new AudioSpec("sony-wf-1000xm5-anc", "anc-earbuds", "sony", "WF1000XM5",
                        "Sony WF-1000XM5 Flagship ANC Earbuds", "سماعة Sony WF-1000XM5 ANC",
                        "Best-in-class Dual Processor V2 ANC with LDAC Hi-Res Audio & 24h total life.",
                        "أقوى عزل ضوضاء ANC بدعم صوت LDAC عالي الدقة وبطارية 24 ساعة.", true,
                        "IN_EAR_TWS", true, 24, "Bluetooth 5.3", "IPX4",
                        "8.4 mm Dynamic Driver X", "USB-C + Qi Wireless Fast Charge", "USB-C",
                        "LDAC, AAC, SBC, LC3 (LE Audio)", "6 Mics + Bone Conduction Sensor", 51,
                        13999, 15499, true, true),
                new AudioSpec("sony-wh-1000xm5-overear", "anc-earbuds", "sony", "WH1000XM5",
                        "Sony WH-1000XM5 Wireless ANC Headphones", "سماعة رأس Sony WH-1000XM5 ANC",
                        "8-microphone industry-leading noise cancelling over-ear with 30h battery.",
                        "سماعة رأس رائدة بعزل ANC بـ 8 ميكروفونات وعمر بطارية 30 ساعة.", true,
                        "OVER_EAR", true, 30, "Bluetooth 5.2", "NONE",
                        "30 mm Carbon Fiber Precision Driver", "USB-C PD (3 hrs in 3 mins)", "USB-C + 3.5 mm Jack",
                        "LDAC, AAC, SBC, DSEE Extreme", "8 Mics (4 Beamforming AI Calls)", 250,
                        18499, 20299, true, true),
                new AudioSpec("sony-linkbuds-fit-anc", "anc-earbuds", "sony", "WFLS910",
                        "Sony LinkBuds Fit Active ANC Earbuds", "سماعة Sony LinkBuds Fit ANC",
                        "Air-cushion fitting supporters with V2 ANC & IPX4 workout splash protection.",
                        "ثبات مريح للرياضة مع عزل ANC ومقاومة IPX4 وبطارية 21 ساعة.", false,
                        "IN_EAR_TWS", true, 21, "Bluetooth 5.3", "IPX4",
                        "8.4 mm Dynamic Driver X", "USB-C Quick Charge", "USB-C",
                        "LDAC, AAC, SBC, LC3", "Dual-Mic AI Voice Pickup", 49,
                        8999, null, true, true),
                new AudioSpec("sony-wf-c510-wireless", "wireless-earbuds", "sony", "WFC510",
                        "Sony WF-C510 Compact True Wireless", "سماعة Sony WF-C510 لاسلكية",
                        "Pocket-sized 22-hour true wireless earbuds with Multipoint Bluetooth.",
                        "سماعة مدمجة ببطارية 22 ساعة واتصال Multipoint مزدوج.", false,
                        "IN_EAR_TWS", false, 22, "Bluetooth 5.3", "IPX4",
                        "6 mm Dynamic Driver + DSEE", "USB-C Quick Charge (1 hr in 5 mins)", "USB-C",
                        "AAC, SBC", "Built-in Clear Voice Mic", 40,
                        3299, 3699, true, false),
                new AudioSpec("sony-ult-wear-overear", "anc-earbuds", "sony", "WHULT900N",
                        "Sony ULT WEAR Heavy Bass ANC", "سماعة Sony ULT WEAR ANC",
                        "ULT Power Sound deep bass over-ear headphones with 50-hour total playback.",
                        "صوت Bass عميق مع عزل ضوضاء ANC وبطارية حتى 50 ساعة.", false,
                        "OVER_EAR", true, 50, "Bluetooth 5.2", "NONE",
                        "40 mm ULT Dynamic Driver", "USB-C Fast Charge (1.5h in 3 mins)", "USB-C + 3.5 mm Jack",
                        "LDAC, AAC, SBC", "Beamforming Mics with Wind Reduction", 255,
                        9499, null, true, true),
                new AudioSpec("samsung-galaxy-buds3-pro", "anc-earbuds", "samsung", "SM-R630N",
                        "Samsung Galaxy Buds3 Pro Blade Light ANC", "سماعة Samsung Galaxy Buds3 Pro ANC",
                        "Dual-amp planar tweeters, Galaxy AI adaptive ANC & IP57 resistance.",
                        "سماعة ثنائية المضخم مع عزل ANC ذكي ومقاومة ماء IP57.", false,
                        "IN_EAR_TWS", true, 30, "Bluetooth 5.4", "IPX7",
                        "10.5 mm Dynamic + 6.1 mm Planar 2-Way", "USB-C + Qi Wireless Charge", "USB-C",
                        "SSC UHQ (24-bit / 96 kHz), AAC, SBC", "6 Mics + Super Wideband VPU", 57,
                        9999, 10999, true, true)
        );
    }

    private static List<AudioSpec> buildAudioBatch2() {
        return List.of(
                new AudioSpec("samsung-galaxy-buds3", "wireless-earbuds", "samsung", "SM-R530N",
                        "Samsung Galaxy Buds3 Open-Fit Audio", "سماعة Samsung Galaxy Buds3",
                        "24-bit Hi-Fi open-fit wireless earbuds with 360 Audio & IPX7 protection.",
                        "صوت Hi-Fi بدقة 24-bit وتصميم مريح ومقاومة ماء IPX7.", false,
                        "IN_EAR_TWS", false, 24, "Bluetooth 5.4", "IPX7",
                        "11 mm Dynamic One-Way Driver", "USB-C + Qi Wireless Charge", "USB-C",
                        "SSC UHQ (24-bit / 96 kHz), AAC, SBC", "3 Mics + VPU per Earbud", 56,
                        6999, null, true, true),
                new AudioSpec("samsung-galaxy-buds-fe", "anc-earbuds", "samsung", "SM-R400N",
                        "Samsung Galaxy Buds FE ANC", "سماعة Samsung Galaxy Buds FE ANC",
                        "Wingtip ergonomic fit with active noise cancelling & 30h battery case.",
                        "تصميم مريح ثابت في الأذن مع عزل ANC وبطارية 30 ساعة.", false,
                        "IN_EAR_TWS", true, 30, "Bluetooth 5.2", "NONE",
                        "6.5 mm Dynamic Driver", "USB-C Fast Charge", "USB-C",
                        "SSC, AAC, SBC", "3-Mic Beamforming + DNN", 51,
                        3999, 4499, true, false),
                new AudioSpec("xiaomi-buds-5-pro-anc", "anc-earbuds", "xiaomi", "M2412E1",
                        "Xiaomi Buds 5 Pro 55 dB Dual-DAC ANC", "سماعة Xiaomi Buds 5 Pro ANC",
                        "55 dB adaptive hybrid ANC with triple-driver coaxial Hi-Res wireless audio.",
                        "عزل ضوضاء 55 dB مع صوت Hi-Res عالي الدقة وبطارية 40 ساعة.", false,
                        "IN_EAR_TWS", true, 40, "Bluetooth 5.4", "IPX4",
                        "11 mm Dual-Magnet + Planar + Piezo", "USB-C + Qi Wireless", "USB-C",
                        "aptX Lossless, aptX Adaptive, AAC, SBC", "3-Mic AI Wind-Noise Cancel", 53,
                        7999, null, true, true),
                new AudioSpec("xiaomi-redmi-buds-5-pro", "wireless-earbuds", "xiaomi", "M2317E1",
                        "Xiaomi Redmi Buds 5 Pro LDAC 52 dB", "سماعة Xiaomi Redmi Buds 5 Pro",
                        "38-hour battery, 52 dB ANC, and dual-device pairing at budget price.",
                        "بطارية 38 ساعة وعزل ضوضاء حتى 52 dB بسعر اقتصادي.", false,
                        "IN_EAR_TWS", true, 38, "Bluetooth 5.3", "IPX4",
                        "11 mm Titanium Woofer + 10 mm Piezo", "USB-C Fast Charge (2h in 5 mins)", "USB-C",
                        "LDAC, AAC, SBC", "3-Mic + AI Call Cancellation", 43,
                        3499, 3899, true, false),
                new AudioSpec("sonos-era-300-atmos", "smart-speakers", "sonos", "ERA300-EG",
                        "Sonos Era 300 Spatial Audio Speaker", "مكبر صوت Sonos Era 300 Atmos",
                        "6-driver Wi-Fi 6 + Bluetooth 5.0 Dolby Atmos spatial smart speaker.",
                        "مكبر صوت ذكي بـ 6 وحدات صوت يدعم Dolby Atmos وWi-Fi 6.", true,
                        "SMART_SPEAKER", false, 24, "Bluetooth 5.0 + Wi-Fi 6", "NONE",
                        "6 Class-D Amplified Drivers (4 Tweeters + 2 Woofers)", "AC Mains Powered", "USB-C Line-In + Wi-Fi 6",
                        "Dolby Atmos Music, AirPlay 2, FLAC, ALAC", "Far-Field Voice + Trueplay Mic Array", 4470,
                        25999, null, true, true),
                new AudioSpec("sonos-era-100-smart", "smart-speakers", "sonos", "ERA100-EG",
                        "Sonos Era 100 Stereo Smart Speaker", "مكبر صوت Sonos Era 100 الذكي",
                        "Dual-angled tweeters with Trueplay room tuning, Wi-Fi & AirPlay 2.",
                        "صوت ستيريو ذكي مع ضبط Trueplay ودعم Wi-Fi وAirPlay 2.", false,
                        "SMART_SPEAKER", false, 24, "Bluetooth 5.0 + Wi-Fi 6", "NONE",
                        "2 Angled Tweeters + 1 Midwoofer (3x Class-D)", "AC Mains Powered", "USB-C Line-In + Wi-Fi 6",
                        "AirPlay 2, FLAC, WAV, MP3", "Far-Field Mic Array + Hardware Switch", 2020,
                        14499, 15999, true, true),
                new AudioSpec("sonos-move-2-portable", "smart-speakers", "sonos", "MOVE2-EG",
                        "Sonos Move 2 24h Portable Wi-Fi Speaker", "مكبر صوت Sonos Move 2 متنقل",
                        "Rugged IP56 weatherproof portable smart speaker with 24-hour battery & USB-C.",
                        "مكبر صوت محمول ببطارية 24 ساعة ودعم Wi-Fi وBluetooth.", false,
                        "SMART_SPEAKER", false, 24, "Bluetooth 5.0 + Wi-Fi 6", "IPX4",
                        "Dual-Angled Tweeters + Precision Woofer", "Charging Loop Base + USB-C PD", "USB-C (Power + Line-In)",
                        "AirPlay 2, Stereo Bluetooth, FLAC", "Far-Field Mic Array + Auto Trueplay", 3000,
                        24999, null, true, true),
                new AudioSpec("sonos-arc-ultra-soundbar", "smart-speakers", "sonos", "ARCULTRA-EG",
                        "Sonos Arc Ultra 9.1.4 Dolby Atmos Soundbar", "ساوند بار Sonos Arc Ultra Dolby Atmos",
                        "Sound Motion 9.1.4 Dolby Atmos flagship TV soundbar with Speech Enhancement.",
                        "ساوند بار سينمائي 9.1.4 Dolby Atmos بتقنية Sound Motion.", true,
                        "SOUNDBAR", false, 24, "Bluetooth 5.3 + HDMI eARC", "NONE",
                        "14 Sonos Drivers + Sound Motion Dual-Membrane Woofer", "AC Mains Powered", "HDMI eARC, Optical, Ethernet, Wi-Fi 6",
                        "Dolby Atmos, Dolby TrueHD, AirPlay 2", "Far-Field Voice + Trueplay Room Mic", 5900,
                        51999, 55999, false, true),
                new AudioSpec("sonos-beam-gen2-soundbar", "smart-speakers", "sonos", "BEAM2-EG",
                        "Sonos Beam Gen 2 Compact Atmos Soundbar", "ساوند بار Sonos Beam Gen 2",
                        "Compact 5.0 Dolby Atmos HDMI eARC smart soundbar for 43\"-65\" TVs.",
                        "ساوند بار مدمج بدعم Dolby Atmos ومنفذ HDMI eARC.", false,
                        "SOUNDBAR", false, 24, "Wi-Fi + HDMI eARC", "NONE",
                        "5 Class-D Drivers (4 Elliptical Midwoofers + 1 Tweeter)", "AC Mains Powered", "HDMI eARC, Ethernet, Wi-Fi",
                        "Dolby Atmos, Dolby Digital Plus, AirPlay 2", "Far-Field Voice Control Mics", 2800,
                        25999, null, false, true),
                new AudioSpec("sonos-ace-anc-headphones", "anc-earbuds", "sonos", "SONOSACE-EG",
                        "Sonos Ace Lossless Spatial ANC Headphones", "سماعة رأس Sonos Ace ANC",
                        "Plush memory-foam over-ear ANC headphones with instant Sonos TV audio swap.",
                        "سماعة رأس مريحة بعزل ANC مع نقل فوري لصوت التلفزيون.", false,
                        "OVER_EAR", true, 30, "Bluetooth 5.4", "NONE",
                        "40 mm Custom Dynamic Drivers", "USB-C Rapid Charge (3h in 3 mins)", "USB-C + 3.5 mm Cable",
                        "aptX Lossless, AAC, SBC, Spatial Audio", "8 Beamforming Mics for ANC & Calls", 312,
                        22999, 24999, true, false)
        );
    }

    private record GameSpec(
            String slug, String cat, String brand, String model, String nameEn, String nameAr,
            String shortEn, String shortAr, boolean featured,
            String platform, String processor, int ssd, String res, String audioTech,
            boolean wireless, String portType, String connectivity, String dimensions, String accessories,
            int price, Integer compareAt, boolean multiVar, boolean hasWarranty
    ) {}

    private static void addGaming(List<SeedProductEntry> out, CatalogCtx ctx) {
        List<GameSpec> rows = new ArrayList<>(20);
        rows.addAll(buildGamingBatch1());
        rows.addAll(buildGamingBatch2());

        for (int i = 0; i < rows.size(); i++) {
            GameSpec g = rows.get(i);
            String brandEn = capBrand(g.brand());
            ProductWarranty w = g.hasWarranty() ? officialWarranty(12, brandEn, brandEn) : null;
            List<SpecVar> vars = g.multiVar()
                    ? List.of(
                    var(g.model() + "-WHT", "Glacier White", "أبيض ثلجي",
                            List.of(opt("Color", "اللون", "Glacier White", "أبيض ثلجي")),
                            g.price(), g.compareAt(), 14, true),
                    var(g.model() + "-BLK", "Midnight Black", "أسود منتصف الليل",
                            List.of(opt("Color", "اللون", "Midnight Black", "أسود منتصف الليل")),
                            g.price() + 500, g.compareAt() == null ? null : g.compareAt() + 500,
                            (i % 4 == 0 ? 0 : 8), false)
            )
                    : List.of(var(g.model() + "-STD", "Official Edition", "الإصدار الرسمي",
                            List.of(), g.price(), g.compareAt(), 11, true));

            Map<String, Object> specs = new LinkedHashMap<>();
            specs.put("platform", g.platform());
            specs.put("processor", g.processor());
            specs.put("storage_gb", g.ssd());
            specs.put("max_output_resolution", g.res());
            specs.put("audio_tech", g.audioTech());
            specs.put("wireless_connectivity", g.wireless());
            specs.put("port_type", g.portType());
            specs.put("connectivity", g.connectivity());
            specs.put("dimensions", g.dimensions());
            specs.put("included_accessories", g.accessories());

            List<ProductKeyFeatureGroup> features = List.of(
                    kf("Performance & Architecture", "الأداء والمعالجة",
                            List.of("Architecture: " + g.processor(),
                                    g.ssd() > 0 ? "High-speed " + (g.ssd() >= 1024 ? (g.ssd() / 1024) + " TB" : g.ssd() + " GB") + " SSD storage" : "Low-latency pro gaming hardware"),
                            List.of("المعالج: " + g.processor(),
                                    g.ssd() > 0 ? "سعة تخزين فائقة السرعة " + (g.ssd() >= 1024 ? (g.ssd() / 1024) + " TB" : g.ssd() + " GB") + " SSD" : "استجابة فورية للألعاب التنافسية")),
                    kf("Display & Audio", "العرض والصوت",
                            List.of("Output / Support: " + g.res().replace('_', ' '), "Audio: " + g.audioTech()),
                            List.of("جودة العرض: " + g.res().replace('_', ' '), "الصوت: " + g.audioTech())),
                    kf("Connectivity & Box Contents", "الاتصال ومحتويات العلبة",
                            List.of("Ports: " + g.portType() + " | " + g.connectivity(), "In the box: " + g.accessories(), "Dimensions: " + g.dimensions()),
                            List.of("المنافذ: " + g.portType() + " | " + g.connectivity(), "محتويات العلبة: " + g.accessories(), "الأبعاد: " + g.dimensions()))
            );

            out.add(buildProduct(ctx, "gaming", g.slug(), g.cat(), g.brand(), g.model(),
                    g.nameEn(), g.nameAr(), g.shortEn(), g.shortAr(),
                    g.shortEn() + " Powered by " + g.processor() + " with " + g.audioTech() + " and " + g.connectivity() + ".",
                    g.shortAr() + " مزود بمعالج " + g.processor() + " وتقنية صوت " + g.audioTech() + " واتصال " + g.connectivity() + ".",
                    g.featured(),
                    g.platform() + (g.ssd() > 0 ? " · " + g.ssd() + " GB" : "") + " · " + g.res().replace('_', ' '),
                    specs, features, w, vars));
        }
    }

    private static List<GameSpec> buildGamingBatch1() {
        return List.of(
                new GameSpec("sony-ps5-pro-2tb-console", "ps5-bundles", "sony", "CFI-7000",
                        "Sony PlayStation 5 Pro 2 TB Digital", "جهاز Sony PlayStation 5 Pro 2 TB",
                        "2 TB SSD, PSSR AI 4K/8K upscaling, advanced ray tracing & DualSense controller.",
                        "ذاكرة SSD 2 TB وتقنية PSSR ودقة حتى 4K 120 Hz ويد تحكم DualSense.", true,
                        "PS5", "AMD Zen 2 8-Core + RDNA Pro 16.7 TFLOPS GPU (PSSR AI)", 2048, "8K_SUPPORT",
                        "Tempest 3D AudioTech", true, "2x USB-C, 2x USB-A, HDMI 2.1, Gigabit LAN",
                        "Wi-Fi 7, Bluetooth 5.1, Ethernet", "388 x 89 x 216 mm",
                        "1x DualSense Wireless Controller, 2 Horizontal Feet, HDMI 2.1 Cable, Power Cord",
                        43999, 46999, false, true),
                new GameSpec("sony-ps5-slim-disc-1tb", "ps5-bundles", "sony", "CFI-2000A",
                        "Sony PlayStation 5 Slim Disc Edition 1 TB", "جهاز Sony PlayStation 5 Slim Disc 1 TB",
                        "1 TB ultra-fast SSD, detachable Ultra HD Blu-ray drive, 4K 120 Hz HDR.",
                        "مساحة 1 TB SSD ومحرك أقراص Blu-ray ودعم 4K 120 Hz.", true,
                        "PS5", "AMD Ryzen Zen 2 8-Core + RDNA 2 10.28 TFLOPS GPU", 1024, "4K_120HZ",
                        "Tempest 3D AudioTech", true, "2x USB-C, 2x USB-A, HDMI 2.1, Gigabit LAN",
                        "Wi-Fi 6, Bluetooth 5.1, Ethernet", "358 x 96 x 216 mm",
                        "1x DualSense Wireless Controller, Detachable Disc Drive, HDMI 2.1 Cable",
                        31999, 34499, true, true),
                new GameSpec("sony-ps5-slim-digital-1tb", "ps5-bundles", "sony", "CFI-2000B",
                        "Sony PlayStation 5 Slim Digital 1 TB", "جهاز Sony PlayStation 5 Slim Digital 1 TB",
                        "All-digital 1 TB PS5 Slim console with Tempest 3D AudioTech & DualSense.",
                        "نسخة رقمية بالكامل بمساحة 1 TB SSD وصوت ثلاثي الأبعاد.", false,
                        "PS5", "AMD Ryzen Zen 2 8-Core + RDNA 2 GPU", 1024, "4K_120HZ",
                        "Tempest 3D AudioTech", true, "2x USB-C, 2x USB-A, HDMI 2.1, Gigabit LAN",
                        "Wi-Fi 6, Bluetooth 5.1, Ethernet", "358 x 80 x 216 mm",
                        "1x DualSense Wireless Controller, 2 Horizontal Feet, HDMI 2.1 Cable",
                        27999, null, true, true),
                new GameSpec("sony-ps5-slim-2controller-bundle", "ps5-bundles", "sony", "CFI-2000-2P",
                        "Sony PS5 Slim Disc + Extra DualSense Bundle", "باقة PS5 Slim Disc + يد تحكم إضافية",
                        "1 TB PS5 Slim Disc console bundled with two official DualSense controllers.",
                        "باقة جهاز PS5 Slim Disc 1 TB مع ذراعي تحكم DualSense.", true,
                        "PS5", "AMD Ryzen Zen 2 8-Core + RDNA 2 GPU", 1024, "4K_120HZ",
                        "Tempest 3D AudioTech", true, "2x USB-C, 2x USB-A, HDMI 2.1, Gigabit LAN",
                        "Wi-Fi 6, Bluetooth 5.1, Ethernet", "358 x 96 x 216 mm",
                        "2x DualSense Wireless Controllers, HDMI 2.1 Cable, USB-C Charge Cable",
                        35499, 37999, false, true),
                new GameSpec("sony-ps5-slim-fc25-bundle", "ps5-bundles", "sony", "CFI-2000-FC",
                        "Sony PS5 Slim 1 TB Sports Bundle", "باقة PS5 Slim 1 TB الرياضية",
                        "1 TB PS5 Slim Disc edition ready for 4K 120 Hz couch multiplayer.",
                        "نسخة PS5 Slim Disc 1 TB للألعاب الرياضية بدقة 4K 120 Hz.", false,
                        "PS5", "AMD Ryzen Zen 2 8-Core + RDNA 2 GPU", 1024, "4K_120HZ",
                        "Tempest 3D AudioTech", true, "2x USB-C, 2x USB-A, HDMI 2.1, LAN",
                        "Wi-Fi 6, Bluetooth 5.1, Ethernet", "358 x 96 x 216 mm",
                        "PS5 Slim Disc Console, 1x DualSense Controller, Digital Sports Voucher",
                        33499, null, false, true),
                new GameSpec("sony-ps5-slim-30th-anniversary", "ps5-bundles", "sony", "CFI-2000-30A",
                        "Sony PS5 Digital 30th Anniversary Limited", "جهاز PS5 إصدار الذكرى 30",
                        "Limited retro-gray 1 TB PS5 Digital edition with matching DualSense.",
                        "إصدار خاص باللون الكلاسيكي الرمادي بذاكرة 1 TB SSD.", false,
                        "PS5", "AMD Ryzen Zen 2 8-Core + RDNA 2 GPU", 1024, "4K_120HZ",
                        "Tempest 3D AudioTech", true, "2x USB-C, 2x USB-A, HDMI 2.1, LAN",
                        "Wi-Fi 6, Bluetooth 5.1, Ethernet", "358 x 80 x 216 mm",
                        "Limited 30th Anniversary DualSense, Retro Cable Connector, Vertical Stand",
                        36999, null, false, false),
                new GameSpec("sony-ps-portal-remote-player", "ps5-bundles", "sony", "CFI-Y1000",
                        "Sony PlayStation Portal Remote Player", "جهاز PlayStation Portal للألعاب عن بعد",
                        "8\" 1080p 60 Hz LCD handheld streaming PS5 games over Wi-Fi with DualSense haptics.",
                        "شاشة 8 بوصة 1080p للعب عن بعد عبر Wi-Fi بتقنيات DualSense.", false,
                        "PS5", "Qualcomm Snapdragon 662 Streaming SoC", 0, "1080P",
                        "PlayStation Link + Stereo Speakers", true, "USB-C Charge, 3.5 mm Audio Jack",
                        "Wi-Fi 5 Dual-Band, PlayStation Link", "337 x 150 x 95 mm",
                        "PlayStation Portal Console, USB-C Cable",
                        13499, 14499, true, true),
                new GameSpec("asus-rog-ally-x-handheld", "consoles", "asus", "RC72LA",
                        "ASUS ROG Ally X 1 TB 24 GB RAM Handheld", "جهاز ASUS ROG Ally X المحمول 1 TB",
                        "7\" 120 Hz FHD VRR, Ryzen Z1 Extreme, 24 GB LPDDR5X RAM, 1 TB SSD & 80Wh battery.",
                        "شاشة 7 بوصة 120 Hz مع 24 GB RAM و1 TB SSD وبطارية 80Wh.", true,
                        "PC_MULTI", "AMD Ryzen Z1 Extreme (8-Core) + 24 GB LPDDR5X-7500", 1024, "1080P",
                        "Dolby Atmos Dual Smart-Amp Speakers", true, "1x USB4 (Thunderbolt), 1x USB-C 3.2 Gen 2, UHS-II microSD",
                        "Wi-Fi 6E, Bluetooth 5.2", "280 x 111 x 24.7 mm",
                        "ROG Ally X Handheld, 65W USB-C Charger, Stand",
                        44999, 47999, false, true),
                new GameSpec("asus-rog-ally-z1-extreme", "consoles", "asus", "RC71L",
                        "ASUS ROG Ally Z1 Extreme 512 GB", "جهاز ASUS ROG Ally Z1 Extreme",
                        "7\" 120 Hz Windows 11 gaming handheld with 512 GB PCIe 4.0 SSD & 16 GB RAM.",
                        "جهاز ألعاب محمول بشاشة 120 Hz و16 GB RAM ومساحة 512 GB SSD.", false,
                        "PC_MULTI", "AMD Ryzen Z1 Extreme + 16 GB LPDDR5-6400", 512, "1080P",
                        "Dolby Atmos Stereo Speakers + AI Noise-Cancel Mic", true, "1x USB-C DP 1.4, XG Mobile Port, UHS-II microSD",
                        "Wi-Fi 6E, Bluetooth 5.2", "280 x 111 x 21.2 mm",
                        "ROG Ally Handheld, 65W USB-C Charger, Paper Stand",
                        31499, 34999, false, true),
                new GameSpec("sony-psvr2-headset-bundle", "consoles", "sony", "CFI-ZVR1",
                        "Sony PlayStation VR2 4K HDR Headset", "نظارة الواقع الافتراضي Sony PS VR2",
                        "Dual 2000x2040 OLED 120 Hz VR headset with eye tracking & Sense controllers.",
                        "شاشات OLED بدقة 4K HDR 120 Hz مع أذرع Sense وتجربة VR غامرة.", false,
                        "PS5", "MediaTek VR SoC + Eye Tracking IR Cameras", 0, "4K_120HZ",
                        "Tempest 3D Audio + Integrated Mic", false, "Single USB-C Tether Cable (4.5 m)",
                        "Bluetooth 5.1 (Sense Controllers)", "212 x 158 x 278 mm",
                        "PS VR2 Headset, 2x PS VR2 Sense Controllers, Stereo Headphones",
                        30999, 34499, false, true)
        );
    }

    private static List<GameSpec> buildGamingBatch2() {
        return List.of(
                new GameSpec("sony-ps5-dualsense-edge-pro", "controllers", "sony", "CFI-ZCP1",
                        "Sony DualSense Edge Wireless Pro Controller", "ذراع تحكم Sony DualSense Edge الاحترافي",
                        "Customizable stick caps, back paddles, trigger stops & replaceable stick modules.",
                        "ذراع احترافي بأزرار خلفية قابلة للتخصيص وعصي تحكم قابلة للتبديل.", true,
                        "PS5", "Custom DualSense Low-Latency MCU", 0, "4K_120HZ",
                        "Integrated Speaker + Mic + 3.5 mm Headset Jack", true, "USB-C + Connector Lock Housing",
                        "Bluetooth 5.1 + USB-C Wired", "160 x 66 x 106 mm",
                        "Controller, Carrying Case, 2x Back Paddles, 6x Stick Caps, Braided USB-C Cable",
                        11499, 12499, true, true),
                new GameSpec("sony-ps5-dualsense-wireless", "controllers", "sony", "CFI-ZCT1",
                        "Sony PS5 DualSense Wireless Controller", "ذراع تحكم Sony PS5 DualSense",
                        "Haptic feedback, adaptive triggers, built-in mic & USB-C charging.",
                        "استجابة لمسية Haptic Feedback ومحفزات تكيفية لاتصال لاسلكي سريع.", false,
                        "PS5", "DualSense Adaptive Trigger & Haptic Actuator", 0, "4K_120HZ",
                        "Built-In Mic Array + Speaker + 3.5 mm Jack", true, "USB-C + Ext Charging Contacts",
                        "Bluetooth 5.1 + USB-C", "160 x 66 x 106 mm",
                        "DualSense Wireless Controller, Quick Start Guide",
                        4399, 4799, true, true),
                new GameSpec("sony-ps5-pulse-explore-earbuds", "controllers", "sony", "CFI-ZWE1",
                        "Sony PULSE Explore Planar Magnetic Earbuds", "سماعة الألعاب Sony PULSE Explore",
                        "PlayStation Link ultra-low latency lossless wireless gaming earbuds.",
                        "اتصال PlayStation Link فائق السرعة وصوت Planar نقي للألعاب.", false,
                        "PS5", "Custom Planar Magnetic Driver + PlayStation Link", 0, "4K_120HZ",
                        "Lossless Planar Magnetic + Tempest 3D Ready", true, "USB-C Charging Case + Link USB Adapter",
                        "PlayStation Link + Dual-Connect Bluetooth", "52 x 36 x 28 mm",
                        "Earbuds, Charging Case, PlayStation Link USB Adapter, 4x Ear Tips",
                        10999, null, false, false),
                new GameSpec("sony-ps5-pulse-elite-headset", "controllers", "sony", "CFI-ZWH2",
                        "Sony PULSE Elite Wireless Headset", "سماعة الرأس Sony PULSE Elite",
                        "Planar magnetic gaming headset with 30h battery & charging hanger included.",
                        "سماعة ألعاب لاسلكية ببطارية 30 ساعة وحامل شحن مغناطيسي.", false,
                        "PS5", "Studio Planar Magnetic Driver + AI Noise-Reject Mic", 0, "4K_120HZ",
                        "Tempest 3D AudioTech + Lossless PlayStation Link", true, "USB-C + 3.5 mm Audio + Charging Hanger",
                        "PlayStation Link + Bluetooth Simultaneous", "210 x 185 x 95 mm",
                        "PULSE Elite Headset, PlayStation Link USB Adapter, Charging Hanger",
                        8499, 9199, false, true),
                new GameSpec("asus-rog-raikiri-pro-controller", "controllers", "asus", "90GC00W0",
                        "ASUS ROG Raikiri Pro OLED Controller", "ذراع تحكم ASUS ROG Raikiri Pro",
                        "Built-in 1.3\" OLED dashboard, tri-mode 2.4 GHz / Bluetooth / USB-C & ESS DAC.",
                        "شاشة OLED مدمجة 1.3 بوصة واتصال ثلاثي لاسلكي وسلكي.", false,
                        "PC_MULTI", "Tri-Mode Wireless MCU + 1.3\" OLED Display", 0, "1080P",
                        "Built-In ESS 3.5 mm DAC Headset Output", true, "USB-C + 2.4 GHz RF Dongle + 3.5 mm Jack",
                        "2.4 GHz RF, Bluetooth 5.0, USB-C Wired", "103 x 155 x 64 mm",
                        "ROG Raikiri Pro Controller, USB-C Cable, 2.4 GHz Wireless Dongle",
                        6999, 7699, false, true),
                new GameSpec("asus-rog-raikiri-wired", "controllers", "asus", "90GC00V0",
                        "ASUS ROG Raikiri PC & Xbox Controller", "ذراع تحكم ASUS ROG Raikiri السلكي",
                        "Zero-latency USB-C tournament controller with remappable rear triggers.",
                        "اتصال سلكي USB-C بزمن استجابة صفرية وأزرار خلفية قابلة للبرمجة.", false,
                        "XBOX_SERIES", "High-Polling Wired Tournament Controller", 0, "4K_120HZ",
                        "Built-In ESS DAC 3.5 mm Audio Output", false, "Detachable USB-C (3 m) + 3.5 mm Jack",
                        "USB-C Wired (PC & Xbox Series X/S)", "103 x 155 x 64 mm",
                        "ROG Raikiri Controller, 3 m Braided USB-C Cable",
                        4799, null, false, false),
                new GameSpec("asus-rog-chakram-x-origin", "controllers", "asus", "90MP02N1",
                        "ASUS ROG Chakram X Origin Wireless", "ماوس الألعاب ASUS ROG Chakram X",
                        "36000 DPI AimPoint wireless gaming mouse with programmable side joystick.",
                        "ماوس ألعاب بدقة 36000 DPI مع عصا تحكم جانبية مدمجة.", false,
                        "PC_MULTI", "ROG AimPoint 36000 DPI Sensor (8000 Hz Polling)", 0, "1080P",
                        "Push-Fit II Hot-Swap Micro Switches", true, "USB-C + 2.4 GHz ROG SpeedNova Dongle",
                        "2.4 GHz RF, Bluetooth 5.1, USB-C Wired", "132.7 x 76.6 x 42.8 mm",
                        "ROG Chakram X Mouse, Paracord USB-C Cable, 2x Spare Switches, Pouch",
                        7299, 7999, false, true),
                new GameSpec("asus-rog-azoth-75-keyboard", "controllers", "asus", "90MP0316",
                        "ASUS ROG Azoth 75% Gasket Wireless", "كيبورد ASUS ROG Azoth 75% لاسلكي",
                        "Custom gasket-mount hot-swap mechanical keyboard with 2\" OLED screen.",
                        "كيبورد ميكانيكي احترافي مع شاشة OLED واتصال 2.4 GHz لاسلكي.", false,
                        "PC_MULTI", "ROG NX Mechanical Hot-Swap + 2\" OLED Panel", 0, "1080P",
                        "Silicone Gasket Mount + 3-Layer Sound Dampening", true, "USB-C + 2.4 GHz SpeedNova Receiver",
                        "2.4 GHz RF, Bluetooth (3 Devices), USB-C", "326 x 136 x 40 mm",
                        "ROG Azoth Keyboard, Switch Lube Kit, Keycap Puller, USB-C Cable",
                        11999, null, true, false),
                new GameSpec("sony-ps5-dualsense-charging-station", "controllers", "sony", "CFI-ZDS1",
                        "Sony DualSense Dual Charging Dock", "قاعدة شحن أذرع Sony DualSense",
                        "Click-in dual charging station for 2 PS5 DualSense wireless controllers.",
                        "محطة شحن سريعة لـ 2 ذراع تحكم PS5 DualSense في نفس الوقت.", false,
                        "PS5", "Dual Click-In Pogo Pin Fast Charger", 0, "4K_120HZ",
                        "Silent Fanless Power Regulation", false, "AC Adapter Barrel Input + 2x Controller Docks",
                        "Wired AC Charging Dock", "158 x 68 x 54 mm",
                        "DualSense Charging Station, AC Power Adapter, Power Cord",
                        1999, 2299, false, false),
                new GameSpec("sony-ps5-hd-camera-1080p", "consoles", "sony", "CFI-ZEY1",
                        "Sony PS5 HD Dual-Lens 1080p Camera", "كاميرا Sony PS5 HD للبث 1080p",
                        "Dual wide-angle 1080p lenses with built-in adjustable TV mount for streaming.",
                        "عدسات مزدوجة بدقة 1080p مع حامل مدمج لبث الألعاب.", false,
                        "PS5", "Dual Wide-Angle 1080p CMOS Lenses", 0, "1080P",
                        "PS5 Background Removal & Picture-in-Picture Engine", false, "Rear USB-A High-Speed Cable (2 m)",
                        "USB-A Wired to PS5", "100 x 41 x 75 mm",
                        "HD Camera with Integrated Adjustable TV Mount",
                        3399, null, false, false)
        );
    }

    private static String capBrand(String slug) {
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
