-- V4: Phase 3 - Homepage Hero Banners, 3-Level Mega-Menu, and Flash Deals

CREATE TABLE hero_banners (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title_en    VARCHAR(200) NOT NULL,
    title_ar    VARCHAR(200) NOT NULL,
    subtitle_en VARCHAR(500) NOT NULL,
    subtitle_ar VARCHAR(500) NOT NULL,
    image_url   VARCHAR(500) NOT NULL,
    cta_label_en VARCHAR(80) NOT NULL,
    cta_label_ar VARCHAR(80) NOT NULL,
    cta_link    VARCHAR(255) NOT NULL,
    starts_at   TIMESTAMPTZ,
    ends_at     TIMESTAMPTZ,
    sort_order  INT          NOT NULL DEFAULT 0,
    is_default  BOOLEAN      NOT NULL DEFAULT FALSE,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE mega_menu_nodes (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    parent_id   UUID         REFERENCES mega_menu_nodes(id) ON DELETE CASCADE,
    slug        VARCHAR(120) NOT NULL UNIQUE,
    name_en     VARCHAR(120) NOT NULL,
    name_ar     VARCHAR(120) NOT NULL,
    icon_key    VARCHAR(64)  NOT NULL,
    item_count  INT          NOT NULL DEFAULT 0,
    sort_order  INT          NOT NULL DEFAULT 0,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE flash_deals (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_slug       VARCHAR(120)   NOT NULL,
    title_en            VARCHAR(220)   NOT NULL,
    title_ar            VARCHAR(220)   NOT NULL,
    brand               VARCHAR(80)    NOT NULL,
    spec_summary        VARCHAR(200)   NOT NULL,
    icon_key            VARCHAR(64)    NOT NULL,
    original_price      DECIMAL(12, 2) NOT NULL,
    deal_price          DECIMAL(12, 2) NOT NULL,
    monthly_installment DECIMAL(12, 2) NOT NULL,
    rating              DECIMAL(3, 1)  NOT NULL DEFAULT 4.8,
    starts_at           TIMESTAMPTZ    NOT NULL,
    ends_at             TIMESTAMPTZ    NOT NULL,
    sort_order          INT            NOT NULL DEFAULT 0,
    active              BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_hero_banners_active_schedule ON hero_banners (active, is_default, sort_order);
CREATE INDEX idx_mega_menu_parent_sort ON mega_menu_nodes (parent_id, active, sort_order);
CREATE INDEX idx_flash_deals_active_window ON flash_deals (active, starts_at, ends_at, sort_order);
CREATE INDEX idx_flash_deals_category_slug ON flash_deals (category_slug, active);

-- Seed Default Fallback Hero Banner
INSERT INTO hero_banners (
    id, title_en, title_ar, subtitle_en, subtitle_ar,
    image_url, cta_label_en, cta_label_ar, cta_link,
    sort_order, is_default, active
) VALUES (
    '11111111-1111-1111-1111-111111111101',
    'Electronics and appliances, delivered today',
    'إلكترونيات وأجهزة منزلية بتوصيل في نفس اليوم',
    'Flagship phones, 4K OLED televisions, laptops, and kitchen appliances backed by official Egyptian warranty and 0% monthly installments',
    'هواتف رائدة وشاشات 4K OLED وحواسيب محمولة وأجهزة منزلية بضمان الوكيل الرسمي وخطط تقسيط بدون فوائد',
    '/images/hero-hardware.jpg',
    'Shop hardware',
    'تصفح الأجهزة',
    '/categories',
    0, TRUE, TRUE
);

-- Seed Level 1 Mega-Menu Departments
INSERT INTO mega_menu_nodes (id, parent_id, slug, name_en, name_ar, icon_key, item_count, sort_order, active) VALUES
('22222222-2222-2222-2222-222222222101', NULL, 'phones', 'Smartphones', 'الهواتف الذكية', 'smartphone', 148, 1, TRUE),
('22222222-2222-2222-2222-222222222102', NULL, 'laptops', 'Laptops and PCs', 'لابتوب وكمبيوتر', 'laptop', 94, 2, TRUE),
('22222222-2222-2222-2222-222222222103', NULL, 'tvs', '4K OLED TVs', 'شاشات 4K OLED', 'tv', 62, 3, TRUE),
('22222222-2222-2222-2222-222222222104', NULL, 'appliances', 'Home appliances', 'الأجهزة المنزلية', 'appliance', 185, 4, TRUE),
('22222222-2222-2222-2222-222222222105', NULL, 'audio', 'Audio and earbuds', 'السماعات والصوتيات', 'audio', 112, 5, TRUE),
('22222222-2222-2222-2222-222222222106', NULL, 'gaming', 'Gaming hardware', 'أجهزة الألعاب', 'gaming', 76, 6, TRUE);

-- Seed Level 2 Categories
INSERT INTO mega_menu_nodes (id, parent_id, slug, name_en, name_ar, icon_key, item_count, sort_order, active) VALUES
('33333333-3333-3333-3333-333333333101', '22222222-2222-2222-2222-222222222101', 'flagship-phones', 'Flagship phones', 'هواتف رائدة', 'smartphone', 64, 1, TRUE),
('33333333-3333-3333-3333-333333333102', '22222222-2222-2222-2222-222222222101', 'smartwatches', 'Smartwatches', 'ساعات ذكية', 'smartwatch', 48, 2, TRUE),
('33333333-3333-3333-3333-333333333103', '22222222-2222-2222-2222-222222222102', 'ultrabooks', 'Ultrabooks', 'ألترابوك', 'laptop', 52, 1, TRUE),
('33333333-3333-3333-3333-333333333104', '22222222-2222-2222-2222-222222222102', 'gaming-laptops', 'Gaming laptops', 'لابتوب للألعاب', 'laptop', 42, 2, TRUE),
('33333333-3333-3333-3333-333333333105', '22222222-2222-2222-2222-222222222103', 'oled-tvs', 'OLED TVs', 'شاشات OLED', 'tv', 28, 1, TRUE),
('33333333-3333-3333-3333-333333333106', '22222222-2222-2222-2222-222222222103', 'qled-tvs', 'QLED and Mini-LED', 'شاشات QLED', 'tv', 34, 2, TRUE),
('33333333-3333-3333-3333-333333333107', '22222222-2222-2222-2222-222222222104', 'refrigerators', 'Refrigerators', 'ثلاجات', 'appliance', 70, 1, TRUE),
('33333333-3333-3333-3333-333333333108', '22222222-2222-2222-2222-222222222104', 'microwaves', 'Microwaves and ovens', 'ميكروويف وأفران', 'appliance', 55, 2, TRUE),
('33333333-3333-3333-3333-333333333109', '22222222-2222-2222-2222-222222222105', 'wireless-earbuds', 'Wireless earbuds', 'سماعات لاسلكية', 'audio', 68, 1, TRUE),
('33333333-3333-3333-3333-333333333110', '22222222-2222-2222-2222-222222222105', 'smart-speakers', 'Smart speakers', 'مكبرات صوت ذكية', 'speaker', 44, 2, TRUE),
('33333333-3333-3333-3333-333333333111', '22222222-2222-2222-2222-222222222106', 'consoles', 'Consoles', 'منصات ألعاب', 'gaming', 32, 1, TRUE),
('33333333-3333-3333-3333-333333333112', '22222222-2222-2222-2222-222222222106', 'controllers', 'Controllers and gear', 'أذرع تحكم وإكسسوارات', 'gaming', 44, 2, TRUE);

-- Seed Level 3 Subcategories
INSERT INTO mega_menu_nodes (id, parent_id, slug, name_en, name_ar, icon_key, item_count, sort_order, active) VALUES
('44444444-4444-4444-4444-444444444101', '33333333-3333-3333-3333-333333333101', '5g-flagships', '5G Android and iOS', 'هواتف 5G', 'smartphone', 40, 1, TRUE),
('44444444-4444-4444-4444-444444444102', '33333333-3333-3333-3333-333333333103', 'apple-silicon', 'M-series notebooks', 'أجهزة M-series', 'laptop', 24, 1, TRUE),
('44444444-4444-4444-4444-444444444103', '33333333-3333-3333-3333-333333333105', '65-inch-oled', '65-inch 120Hz OLED', 'شاشات 65 بوصة 120Hz', 'tv', 14, 1, TRUE),
('44444444-4444-4444-4444-444444444104', '33333333-3333-3333-3333-333333333107', 'inverter-fridges', 'Inverter no-frost', 'ثلاجات إنفرتر نوفروست', 'appliance', 38, 1, TRUE),
('44444444-4444-4444-4444-444444444105', '33333333-3333-3333-3333-333333333109', 'anc-earbuds', 'Active noise cancelling', 'عزل ضوضاء نشط', 'audio', 42, 1, TRUE),
('44444444-4444-4444-4444-444444444106', '33333333-3333-3333-3333-333333333111', 'ps5-bundles', 'PS5 consoles and bundles', 'بلايستيشن 5', 'gaming', 18, 1, TRUE);

-- Seed Active Flash Deals & Storefront Items
INSERT INTO flash_deals (
    id, category_slug, title_en, title_ar, brand, spec_summary, icon_key,
    original_price, deal_price, monthly_installment, rating,
    starts_at, ends_at, sort_order, active
) VALUES
('55555555-5555-5555-5555-555555555101', '65-inch-oled', 'LG 65" C4 4K OLED Evo Smart TV', 'تلفزيون إل جي 65 بوصة 4K OLED ذكي', 'LG', '120Hz · Dolby Vision', 'tv', 79999.00, 64999.00, 1805.00, 4.9, NOW() - INTERVAL '1 day', NOW() + INTERVAL '14 days', 1, TRUE),
('55555555-5555-5555-5555-555555555102', 'ps5-bundles', 'PlayStation 5 Slim 1TB Console', 'بلايستيشن 5 سليم 1 تيرابايت', 'Sony', '4K HDR · 1TB NVMe SSD', 'gaming', 34500.00, 29499.00, 820.00, 4.9, NOW() - INTERVAL '1 day', NOW() + INTERVAL '14 days', 2, TRUE),
('55555555-5555-5555-5555-555555555103', 'inverter-fridges', 'Samsung Bespoke 580L Inverter Fridge', 'ثلاجة سامسونج إنفرتر 580 لتر', 'Samsung', 'No-Frost · A++ energy', 'appliance', 49500.00, 42900.00, 1192.00, 4.8, NOW() - INTERVAL '1 day', NOW() + INTERVAL '14 days', 3, TRUE),
('55555555-5555-5555-5555-555555555104', 'apple-silicon', 'MacBook Air 15" M3 16GB / 512GB', 'ماك بوك إير 15 بوصة شريحة M3', 'Apple', '18h battery · Liquid Retina', 'laptop', 74900.00, 68500.00, 1903.00, 5.0, NOW() - INTERVAL '1 day', NOW() + INTERVAL '14 days', 4, TRUE),
('55555555-5555-5555-5555-555555555105', '5g-flagships', 'Galaxy S25 Ultra 512GB Titanium', 'هاتف جالاكسي S25 ألترا 512 جيجا', 'Samsung', '200MP · 512GB storage', 'smartphone', 65000.00, 59999.00, 1667.00, 4.9, NOW() - INTERVAL '1 day', NOW() + INTERVAL '14 days', 5, TRUE),
('55555555-5555-5555-5555-555555555106', 'anc-earbuds', 'AirPods Pro 2 USB-C ANC', 'سماعة إيربودز برو 2 عزل ضوضاء', 'Apple', 'Adaptive audio · 30h', 'audio', 13200.00, 11499.00, 320.00, 4.9, NOW() - INTERVAL '1 day', NOW() + INTERVAL '14 days', 6, TRUE),
('55555555-5555-5555-5555-555555555107', 'smartwatches', 'Galaxy Watch Ultra Titanium 47mm', 'ساعة جالاكسي ألترا تيتانيوم', 'Samsung', '100m water · Dual GPS', 'smartwatch', 28500.00, 24999.00, 695.00, 4.8, NOW() - INTERVAL '1 day', NOW() + INTERVAL '14 days', 7, TRUE),
('55555555-5555-5555-5555-555555555108', 'gaming-laptops', 'ASUS ROG Zephyrus G16 RTX 4070', 'لابتوب أسوس ROG G16 للألعاب', 'ASUS', '240Hz OLED · 32GB RAM', 'laptop', 97000.00, 89900.00, 2498.00, 4.9, NOW() - INTERVAL '1 day', NOW() + INTERVAL '14 days', 8, TRUE),
('55555555-5555-5555-5555-555555555109', 'microwaves', 'Tornado 36L Digital Grill Microwave', 'ميكروويف تورنيدو ديجيتال 36 لتر', 'Tornado', '1000W · Inverter grill', 'appliance', 9999.00, 8799.00, 245.00, 4.6, NOW() - INTERVAL '1 day', NOW() + INTERVAL '14 days', 9, TRUE),
('55555555-5555-5555-5555-555555555110', 'smart-speakers', 'Sonos Era 300 Spatial Wi-Fi Speaker', 'مكبر صوت سونوس Era 300 ذكي', 'Sonos', 'Dolby Atmos · Wi-Fi 6', 'speaker', 23500.00, 21500.00, 598.00, 4.7, NOW() - INTERVAL '1 day', NOW() + INTERVAL '14 days', 10, TRUE),
('55555555-5555-5555-5555-555555555111', '5g-flagships', 'iPhone 16 Pro Max 256GB Desert', 'آيفون 16 برو ماكس 256 جيجا', 'Apple', 'A18 Pro · 4K 120fps', 'smartphone', 78000.00, 72900.00, 2025.00, 4.9, NOW() - INTERVAL '1 day', NOW() + INTERVAL '14 days', 11, TRUE),
('55555555-5555-5555-5555-555555555112', 'qled-tvs', 'Samsung 55" QN90D Neo QLED 4K', 'تلفزيون سامسونج 55 بوصة Neo QLED', 'Samsung', 'Mini-LED · 144Hz Gaming', 'tv', 54000.00, 47500.00, 1320.00, 4.8, NOW() - INTERVAL '1 day', NOW() + INTERVAL '14 days', 12, TRUE),
('55555555-5555-5555-5555-555555555113', 'controllers', 'DualSense Edge Wireless Controller', 'ذراع تحكم DualSense Edge لاسلكي', 'Sony', 'Back paddles · Stick modules', 'gaming', 11900.00, 10499.00, 292.00, 4.8, NOW() - INTERVAL '1 day', NOW() + INTERVAL '14 days', 13, TRUE),
('55555555-5555-5555-5555-555555555114', '5g-flagships', 'Xiaomi 15 Ultra 512GB Leica Camera', 'شاومي 15 ألترا 512 جيجا لايكا', 'Xiaomi', '1-inch sensor · 90W HyperCharge', 'smartphone', 52000.00, 46900.00, 1303.00, 4.8, NOW() - INTERVAL '1 day', NOW() + INTERVAL '14 days', 14, TRUE);
