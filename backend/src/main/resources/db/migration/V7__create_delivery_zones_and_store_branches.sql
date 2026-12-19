-- V7: Phase 8 - Egypt Governorates, Delivery Zones, Store Pickup Branches, and Address Zone Alignment

CREATE TABLE governorates (
    id          UUID PRIMARY KEY,
    code        VARCHAR(32)   NOT NULL UNIQUE,
    name_en     VARCHAR(100)  NOT NULL,
    name_ar     VARCHAR(100)  NOT NULL,
    region      VARCHAR(32)   NOT NULL,
    center_lat  DECIMAL(10,7) NOT NULL,
    center_lng  DECIMAL(10,7) NOT NULL,
    sort_order  INT           NOT NULL DEFAULT 0,
    active      BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE TABLE delivery_zones (
    id                        UUID PRIMARY KEY,
    governorate_id            UUID          NOT NULL REFERENCES governorates(id) ON DELETE CASCADE,
    code                      VARCHAR(64)   NOT NULL UNIQUE,
    name_en                   VARCHAR(120)  NOT NULL,
    name_ar                   VARCHAR(120)  NOT NULL,
    base_shipping_fee         DECIMAL(12,2) NOT NULL,
    heavy_appliance_surcharge DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    free_shipping_threshold   DECIMAL(12,2),
    min_eta_days              INT           NOT NULL,
    max_eta_days              INT           NOT NULL,
    heavy_extra_days          INT           NOT NULL DEFAULT 1,
    cod_supported             BOOLEAN       NOT NULL DEFAULT TRUE,
    home_delivery_supported   BOOLEAN       NOT NULL DEFAULT TRUE,
    heavy_delivery_supported  BOOLEAN       NOT NULL DEFAULT TRUE,
    center_lat                DECIMAL(10,7) NOT NULL,
    center_lng                DECIMAL(10,7) NOT NULL,
    sort_order                INT           NOT NULL DEFAULT 0,
    active                    BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at                TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at                TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_delivery_zones_governorate_id ON delivery_zones (governorate_id);
CREATE INDEX idx_delivery_zones_active ON delivery_zones (active);

CREATE TABLE store_branches (
    id                   UUID PRIMARY KEY,
    code                 VARCHAR(64)   NOT NULL UNIQUE,
    governorate_id       UUID          NOT NULL REFERENCES governorates(id) ON DELETE CASCADE,
    zone_id              UUID          REFERENCES delivery_zones(id) ON DELETE SET NULL,
    name_en              VARCHAR(140)  NOT NULL,
    name_ar              VARCHAR(140)  NOT NULL,
    address_en           VARCHAR(300)  NOT NULL,
    address_ar           VARCHAR(300)  NOT NULL,
    phone                VARCHAR(32)   NOT NULL,
    working_hours_en     VARCHAR(160)  NOT NULL,
    working_hours_ar     VARCHAR(160)  NOT NULL,
    latitude             DECIMAL(10,7) NOT NULL,
    longitude            DECIMAL(10,7) NOT NULL,
    pickup_enabled       BOOLEAN       NOT NULL DEFAULT TRUE,
    heavy_pickup_enabled BOOLEAN       NOT NULL DEFAULT TRUE,
    active               BOOLEAN       NOT NULL DEFAULT TRUE,
    sort_order           INT           NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_store_branches_governorate_id ON store_branches (governorate_id);
CREATE INDEX idx_store_branches_zone_id ON store_branches (zone_id);

ALTER TABLE addresses
    ADD COLUMN governorate_code VARCHAR(32),
    ADD COLUMN zone_id UUID REFERENCES delivery_zones(id) ON DELETE SET NULL;

CREATE INDEX idx_addresses_zone_id ON addresses (zone_id);

-- Seed 19 Egyptian Governorates
INSERT INTO governorates (id, code, name_en, name_ar, region, center_lat, center_lng, sort_order) VALUES
('11000000-0000-4000-8000-000000000001', 'cairo',       'Cairo',        'القاهرة',      'GREATER_CAIRO', 30.0444000, 31.2357000, 1),
('11000000-0000-4000-8000-000000000002', 'giza',        'Giza',         'الجيزة',       'GREATER_CAIRO', 30.0131000, 31.2089000, 2),
('11000000-0000-4000-8000-000000000003', 'alexandria',  'Alexandria',   'الإسكندرية',   'ALEXANDRIA',    31.2001000, 29.9187000, 3),
('11000000-0000-4000-8000-000000000004', 'qalyubia',    'Qalyubia',     'القليوبية',    'GREATER_CAIRO', 30.3292000, 31.2168000, 4),
('11000000-0000-4000-8000-000000000005', 'dakahlia',    'Dakahlia',     'الدقهلية',     'DELTA',         31.0409000, 31.3785000, 5),
('11000000-0000-4000-8000-000000000006', 'sharqia',     'Sharqia',      'الشرقية',      'DELTA',         30.5877000, 31.5020000, 6),
('11000000-0000-4000-8000-000000000007', 'gharbia',     'Gharbia',      'الغربية',      'DELTA',         30.7865000, 31.0004000, 7),
('11000000-0000-4000-8000-000000000008', 'monufia',     'Monufia',      'المنوفية',     'DELTA',         30.5526000, 31.0101000, 8),
('11000000-0000-4000-8000-000000000009', 'beheira',     'Beheira',      'البحيرة',      'DELTA',         31.0341000, 30.4682000, 9),
('11000000-0000-4000-8000-000000000010', 'ismailia',    'Ismailia',     'الإسماعيلية',  'CANAL',         30.5965000, 32.2715000, 10),
('11000000-0000-4000-8000-000000000011', 'port_said',   'Port Said',    'بورسعيد',      'CANAL',         31.2653000, 32.3019000, 11),
('11000000-0000-4000-8000-000000000012', 'suez',        'Suez',         'السويس',       'CANAL',         29.9668000, 32.5498000, 12),
('11000000-0000-4000-8000-000000000013', 'damietta',    'Damietta',     'دمياط',        'DELTA',         31.4175000, 31.8144000, 13),
('11000000-0000-4000-8000-000000000014', 'fayoum',      'Fayoum',       'الفيوم',       'UPPER_EGYPT',   29.3084000, 30.8428000, 14),
('11000000-0000-4000-8000-000000000015', 'asyut',       'Asyut',        'أسيوط',        'UPPER_EGYPT',   27.1809000, 31.1837000, 15),
('11000000-0000-4000-8000-000000000016', 'luxor',       'Luxor',        'الأقصر',       'UPPER_EGYPT',   25.6872000, 32.6396000, 16),
('11000000-0000-4000-8000-000000000017', 'aswan',       'Aswan',        'أسوان',        'UPPER_EGYPT',   24.0889000, 32.8998000, 17),
('11000000-0000-4000-8000-000000000018', 'red_sea',     'Red Sea',      'البحر الأحمر', 'RED_SEA_SINAI', 27.2579000, 33.8116000, 18),
('11000000-0000-4000-8000-000000000019', 'south_sinai', 'South Sinai',  'جنوب سيناء',   'RED_SEA_SINAI', 27.9158000, 34.3299000, 19);

-- Seed 40 Delivery Zones across Egypt
INSERT INTO delivery_zones (
    id, governorate_id, code, name_en, name_ar,
    base_shipping_fee, heavy_appliance_surcharge, free_shipping_threshold,
    min_eta_days, max_eta_days, heavy_extra_days,
    cod_supported, home_delivery_supported, heavy_delivery_supported,
    center_lat, center_lng, sort_order
) VALUES
-- Cairo (8 zones)
('22000000-0000-4000-8000-000000000001', '11000000-0000-4000-8000-000000000001', 'cairo-nasr-city',       'Nasr City',            'مدينة نصر',         49.00, 200.00, 2500.00, 1, 2, 1, TRUE,  TRUE,  TRUE,  30.0511000, 31.3656000, 1),
('22000000-0000-4000-8000-000000000002', '11000000-0000-4000-8000-000000000001', 'cairo-new-cairo',       'New Cairo (5th Set.)', 'القاهرة الجديدة',   49.00, 200.00, 2500.00, 1, 2, 1, TRUE,  TRUE,  TRUE,  30.0074000, 31.4913000, 2),
('22000000-0000-4000-8000-000000000003', '11000000-0000-4000-8000-000000000001', 'cairo-heliopolis',      'Heliopolis',           'مصر الجديدة',       49.00, 200.00, 2500.00, 1, 2, 1, TRUE,  TRUE,  TRUE,  30.0911000, 31.3220000, 3),
('22000000-0000-4000-8000-000000000004', '11000000-0000-4000-8000-000000000001', 'cairo-maadi',           'Maadi',                'المعادي',           49.00, 200.00, 2500.00, 1, 2, 1, TRUE,  TRUE,  TRUE,  29.9602000, 31.2569000, 4),
('22000000-0000-4000-8000-000000000005', '11000000-0000-4000-8000-000000000001', 'cairo-zamalek',         'Zamalek',              'الزمالك',           49.00, 200.00, 2500.00, 1, 2, 1, TRUE,  TRUE,  TRUE,  30.0609000, 31.2197000, 5),
('22000000-0000-4000-8000-000000000006', '11000000-0000-4000-8000-000000000001', 'cairo-madinaty',        'Madinaty',             'مدينتي',            59.00, 220.00, 2500.00, 1, 2, 1, TRUE,  TRUE,  TRUE,  30.0968000, 31.6305000, 6),
('22000000-0000-4000-8000-000000000007', '11000000-0000-4000-8000-000000000001', 'cairo-shorouk',         'El Shorouk City',      'مدينة الشروق',      59.00, 220.00, 2500.00, 1, 2, 1, TRUE,  TRUE,  TRUE,  30.1197000, 31.6080000, 7),
('22000000-0000-4000-8000-000000000008', '11000000-0000-4000-8000-000000000001', 'cairo-shubra',          'Shubra',               'شبرا',              49.00, 200.00, 2500.00, 1, 2, 1, TRUE,  TRUE,  TRUE,  30.0772000, 31.2458000, 8),
-- Giza (5 zones)
('22000000-0000-4000-8000-000000000009', '11000000-0000-4000-8000-000000000002', 'giza-6th-october',      '6th of October',       'السادس من أكتوبر',  59.00, 220.00, 2500.00, 1, 2, 1, TRUE,  TRUE,  TRUE,  29.9737000, 30.9462000, 1),
('22000000-0000-4000-8000-000000000010', '11000000-0000-4000-8000-000000000002', 'giza-sheikh-zayed',     'Sheikh Zayed',         'الشيخ زايد',        59.00, 220.00, 2500.00, 1, 2, 1, TRUE,  TRUE,  TRUE,  30.0566000, 30.9765000, 2),
('22000000-0000-4000-8000-000000000011', '11000000-0000-4000-8000-000000000002', 'giza-dokki',            'Dokki',                'الدقي',             49.00, 200.00, 2500.00, 1, 2, 1, TRUE,  TRUE,  TRUE,  30.0385000, 31.2121000, 3),
('22000000-0000-4000-8000-000000000012', '11000000-0000-4000-8000-000000000002', 'giza-mohandessin',      'Mohandessin',          'المهندسين',         49.00, 200.00, 2500.00, 1, 2, 1, TRUE,  TRUE,  TRUE,  30.0561000, 31.2010000, 4),
('22000000-0000-4000-8000-000000000013', '11000000-0000-4000-8000-000000000002', 'giza-haram',            'Haram & Faisal',       'الهرم وفيصل',       59.00, 220.00, 2500.00, 1, 2, 1, TRUE,  TRUE,  TRUE,  29.9888000, 31.1489000, 5),
-- Alexandria (4 zones)
('22000000-0000-4000-8000-000000000014', '11000000-0000-4000-8000-000000000003', 'alex-smouha',           'Smouha',               'سموحة',             65.00, 250.00, 2500.00, 2, 3, 1, TRUE,  TRUE,  TRUE,  31.2156000, 29.9553000, 1),
('22000000-0000-4000-8000-000000000015', '11000000-0000-4000-8000-000000000003', 'alex-gleem',            'Gleem & San Stefano',  'جليم وسان ستيفانو', 65.00, 250.00, 2500.00, 2, 3, 1, TRUE,  TRUE,  TRUE,  31.2423000, 29.9668000, 2),
('22000000-0000-4000-8000-000000000016', '11000000-0000-4000-8000-000000000003', 'alex-miami',            'Miami & Sidi Bishr',   'ميامي وسيدي بشر',   65.00, 250.00, 2500.00, 2, 3, 1, TRUE,  TRUE,  TRUE,  31.2673000, 29.9922000, 3),
('22000000-0000-4000-8000-000000000017', '11000000-0000-4000-8000-000000000003', 'alex-borg-el-arab',     'Borg El Arab',         'برج العرب',         79.00, 280.00, 3000.00, 2, 4, 2, TRUE,  TRUE,  TRUE,  30.9167000, 29.5500000, 4),
-- Qalyubia (2 zones)
('22000000-0000-4000-8000-000000000018', '11000000-0000-4000-8000-000000000004', 'qalyubia-obour',        'Obour City',           'مدينة العبور',      59.00, 220.00, 2500.00, 1, 2, 1, TRUE,  TRUE,  TRUE,  30.2283000, 31.4792000, 1),
('22000000-0000-4000-8000-000000000019', '11000000-0000-4000-8000-000000000004', 'qalyubia-banha',        'Banha',                'بنها',              69.00, 260.00, 3000.00, 2, 3, 1, TRUE,  TRUE,  TRUE,  30.4591000, 31.1786000, 2),
-- Dakahlia (2 zones)
('22000000-0000-4000-8000-000000000020', '11000000-0000-4000-8000-000000000005', 'dakahlia-mansoura',     'Mansoura',             'المنصورة',          75.00, 280.00, 3000.00, 2, 3, 1, TRUE,  TRUE,  TRUE,  31.0409000, 31.3785000, 1),
('22000000-0000-4000-8000-000000000021', '11000000-0000-4000-8000-000000000005', 'dakahlia-talkha',       'Talkha',               'طلخا',              75.00, 280.00, 3000.00, 2, 3, 1, TRUE,  TRUE,  TRUE,  31.0539000, 31.3779000, 2),
-- Sharqia (2 zones)
('22000000-0000-4000-8000-000000000022', '11000000-0000-4000-8000-000000000006', 'sharqia-zagazig',       'Zagazig',              'الزقازيق',          75.00, 280.00, 3000.00, 2, 3, 1, TRUE,  TRUE,  TRUE,  30.5877000, 31.5020000, 1),
('22000000-0000-4000-8000-000000000023', '11000000-0000-4000-8000-000000000006', 'sharqia-10th-ramadan',  '10th of Ramadan',      'العاشر من رمضان',   69.00, 250.00, 3000.00, 2, 3, 1, TRUE,  TRUE,  TRUE,  30.2968000, 31.7410000, 2),
-- Gharbia (2 zones)
('22000000-0000-4000-8000-000000000024', '11000000-0000-4000-8000-000000000007', 'gharbia-tanta',         'Tanta',                'طنطا',              75.00, 280.00, 3000.00, 2, 3, 1, TRUE,  TRUE,  TRUE,  30.7865000, 31.0004000, 1),
('22000000-0000-4000-8000-000000000025', '11000000-0000-4000-8000-000000000007', 'gharbia-mahalla',       'El Mahalla El Kubra',  'المحلة الكبرى',     75.00, 280.00, 3000.00, 2, 4, 1, TRUE,  TRUE,  TRUE,  30.9697000, 31.1669000, 2),
-- Monufia, Beheira, Ismailia, Port Said, Suez, Damietta
('22000000-0000-4000-8000-000000000026', '11000000-0000-4000-8000-000000000008', 'monufia-shibin-el-kom', 'Shibin El Kom',        'شبين الكوم',        75.00, 280.00, 3000.00, 2, 3, 1, TRUE,  TRUE,  TRUE,  30.5526000, 31.0101000, 1),
('22000000-0000-4000-8000-000000000027', '11000000-0000-4000-8000-000000000009', 'beheira-damanhour',     'Damanhour',            'دمنهور',            79.00, 290.00, 3000.00, 2, 4, 1, TRUE,  TRUE,  TRUE,  31.0341000, 30.4682000, 1),
('22000000-0000-4000-8000-000000000028', '11000000-0000-4000-8000-000000000010', 'ismailia-city',         'Ismailia City',        'الإسماعيلية',       79.00, 290.00, 3000.00, 2, 3, 1, TRUE,  TRUE,  TRUE,  30.5965000, 32.2715000, 1),
('22000000-0000-4000-8000-000000000029', '11000000-0000-4000-8000-000000000011', 'port-said-city',        'Port Said City',       'بورسعيد',           79.00, 290.00, 3000.00, 2, 3, 1, TRUE,  TRUE,  TRUE,  31.2653000, 32.3019000, 1),
('22000000-0000-4000-8000-000000000030', '11000000-0000-4000-8000-000000000012', 'suez-city',             'Suez City',            'السويس',            79.00, 290.00, 3000.00, 2, 3, 1, TRUE,  TRUE,  TRUE,  29.9668000, 32.5498000, 1),
('22000000-0000-4000-8000-000000000031', '11000000-0000-4000-8000-000000000013', 'damietta-new-damietta', 'New Damietta',         'دمياط الجديدة',     79.00, 300.00, 3000.00, 2, 4, 1, TRUE,  TRUE,  TRUE,  31.4342000, 31.6766000, 1),
-- Upper Egypt
('22000000-0000-4000-8000-000000000032', '11000000-0000-4000-8000-000000000014', 'fayoum-city',           'Fayoum City',          'مدينة الفيوم',      85.00, 320.00, 3500.00, 2, 4, 2, TRUE,  TRUE,  TRUE,  29.3084000, 30.8428000, 1),
('22000000-0000-4000-8000-000000000033', '11000000-0000-4000-8000-000000000015', 'asyut-city',            'Asyut City',           'مدينة أسيوط',       95.00, 350.00, 4000.00, 3, 5, 2, TRUE,  TRUE,  TRUE,  27.1809000, 31.1837000, 1),
('22000000-0000-4000-8000-000000000034', '11000000-0000-4000-8000-000000000016', 'luxor-city',            'Luxor City',           'مدينة الأقصر',      99.00, 380.00, 4000.00, 3, 5, 2, TRUE,  TRUE,  TRUE,  25.6872000, 32.6396000, 1),
('22000000-0000-4000-8000-000000000035', '11000000-0000-4000-8000-000000000017', 'aswan-city',            'Aswan City',           'مدينة أسوان',       110.00, 400.00, 4000.00, 4, 6, 2, TRUE,  TRUE,  TRUE,  24.0889000, 32.8998000, 1),
-- Red Sea & South Sinai (includes heavy-restricted and home-delivery-unavailable test zones)
('22000000-0000-4000-8000-000000000036', '11000000-0000-4000-8000-000000000018', 'red-sea-hurghada',      'Hurghada',             'الغردقة',           99.00, 380.00, 4000.00, 3, 5, 2, TRUE,  TRUE,  TRUE,  27.2579000, 33.8116000, 1),
('22000000-0000-4000-8000-000000000037', '11000000-0000-4000-8000-000000000018', 'red-sea-marsa-alam',    'Marsa Alam',           'مرسى علم',          129.00, 450.00, 5000.00, 4, 6, 2, FALSE, TRUE,  FALSE, 25.0676000, 34.8790000, 2),
('22000000-0000-4000-8000-000000000038', '11000000-0000-4000-8000-000000000019', 'south-sinai-sharm',     'Sharm El Sheikh',      'شرم الشيخ',         110.00, 420.00, 4000.00, 3, 5, 2, TRUE,  TRUE,  TRUE,  27.9158000, 34.3299000, 1),
('22000000-0000-4000-8000-000000000039', '11000000-0000-4000-8000-000000000019', 'south-sinai-dahab',     'Dahab',                'دهب',               129.00, 450.00, 5000.00, 4, 6, 2, FALSE, TRUE,  FALSE, 28.5091000, 34.5136000, 2),
('22000000-0000-4000-8000-000000000040', '11000000-0000-4000-8000-000000000019', 'south-sinai-st-cath',   'Saint Catherine',      'سانت كاترين',       150.00, 500.00, 5000.00, 5, 7, 2, FALSE, FALSE, FALSE, 28.5619000, 33.9493000, 3);

-- Seed 12 Zyntro Egypt Store Pickup Branches
INSERT INTO store_branches (
    id, code, governorate_id, zone_id,
    name_en, name_ar, address_en, address_ar,
    phone, working_hours_en, working_hours_ar,
    latitude, longitude, pickup_enabled, heavy_pickup_enabled, active, sort_order
) VALUES
('33000000-0000-4000-8000-000000000001', 'cairo-citystars',   '11000000-0000-4000-8000-000000000001', '22000000-0000-4000-8000-000000000001',
 'Zyntro Citystars Mall',         'زينترو سيتي ستارز',         'Level 2, Phase 1, Omar Ibn El Khattab St, Nasr City',      'الدور الثاني، المرحلة الأولى، شارع عمر بن الخطاب، مدينة نصر',
 '+20224802101', 'Daily 10:00 AM - 11:00 PM', 'يومياً 10:00 صباحاً - 11:00 مساءً', 30.0729000, 31.3456000, TRUE, TRUE,  TRUE, 1),
('33000000-0000-4000-8000-000000000002', 'cairo-cfc',         '11000000-0000-4000-8000-000000000001', '22000000-0000-4000-8000-000000000002',
 'Zyntro Cairo Festival City',    'زينترو كايرو فيستيفال سيتي', 'Ring Road, 5th Settlement, New Cairo',                      'الطريق الدائري، التجمع الخامس، القاهرة الجديدة',
 '+20226168202', 'Daily 10:00 AM - 11:00 PM', 'يومياً 10:00 صباحاً - 11:00 مساءً', 30.0295000, 31.4079000, TRUE, TRUE,  TRUE, 2),
('33000000-0000-4000-8000-000000000003', 'cairo-maadi',       '11000000-0000-4000-8000-000000000001', '22000000-0000-4000-8000-000000000004',
 'Zyntro Maadi Grand Mall',       'زينترو المعادي جراند مول',   '250 St, Al Mearaj, Maadi, Cairo',                           'شارع 250، المعراج، المعادي، القاهرة',
 '+20225194303', 'Daily 10:00 AM - 10:00 PM', 'يومياً 10:00 صباحاً - 10:00 مساءً', 29.9693000, 31.2797000, TRUE, TRUE,  TRUE, 3),
('33000000-0000-4000-8000-000000000004', 'cairo-korba',       '11000000-0000-4000-8000-000000000001', '22000000-0000-4000-8000-000000000003',
 'Zyntro Heliopolis Korba',       'زينترو الكوربة مصر الجديدة', '18 Ibrahim El Lakany St, Korba, Heliopolis',                '18 شارع إبراهيم اللقاني، الكوربة، مصر الجديدة',
 '+20224155404', 'Daily 10:00 AM - 10:30 PM', 'يومياً 10:00 صباحاً - 10:30 مساءً', 30.0913000, 31.3263000, TRUE, FALSE, TRUE, 4),
('33000000-0000-4000-8000-000000000005', 'giza-moa',          '11000000-0000-4000-8000-000000000002', '22000000-0000-4000-8000-000000000009',
 'Zyntro Mall of Arabia',         'زينترو مول العرب',           'Gate 19, Juhayna Square, 6th of October, Giza',             'بوابة 19، ميدان جهينة، السادس من أكتوبر، الجيزة',
 '+20238260505', 'Daily 10:00 AM - 11:00 PM', 'يومياً 10:00 صباحاً - 11:00 مساءً', 30.0061000, 30.9739000, TRUE, TRUE,  TRUE, 5),
('33000000-0000-4000-8000-000000000006', 'giza-arkan',        '11000000-0000-4000-8000-000000000002', '22000000-0000-4000-8000-000000000010',
 'Zyntro Arkan Plaza',            'زينترو أركان بلازا',         'El Mehwar El Markazi, Sheikh Zayed, Giza',                  'المحور المركزي، الشيخ زايد، الجيزة',
 '+20238500606', 'Daily 11:00 AM - 11:00 PM', 'يومياً 11:00 صباحاً - 11:00 مساءً', 30.0211000, 31.0033000, TRUE, FALSE, TRUE, 6),
('33000000-0000-4000-8000-000000000007', 'giza-mohandessin',  '11000000-0000-4000-8000-000000000002', '22000000-0000-4000-8000-000000000012',
 'Zyntro Mohandessin Flagship',   'زينترو المهندسين الرئيسي',   '42 Lebanon Square, Mohandessin, Giza',                      '42 ميدان لبنان، المهندسين، الجيزة',
 '+20233040707', 'Daily 10:00 AM - 10:30 PM', 'يومياً 10:00 صباحاً - 10:30 مساءً', 30.0566000, 31.1932000, TRUE, TRUE,  TRUE, 7),
('33000000-0000-4000-8000-000000000008', 'alex-san-stefano',  '11000000-0000-4000-8000-000000000003', '22000000-0000-4000-8000-000000000015',
 'Zyntro San Stefano Plaza',      'زينترو سان ستيفانو',         '399 El Geish Rd, San Stefano, Alexandria',                  '399 طريق الجيش، سان ستيفانو، الإسكندرية',
 '+2035818808',  'Daily 10:00 AM - 11:00 PM', 'يومياً 10:00 صباحاً - 11:00 مساءً', 31.2459000, 29.9668000, TRUE, TRUE,  TRUE, 8),
('33000000-0000-4000-8000-000000000009', 'alex-green-plaza',  '11000000-0000-4000-8000-000000000003', '22000000-0000-4000-8000-000000000014',
 'Zyntro Green Plaza Smouha',     'زينترو جرين بلازا سموحة',    '14th of May Bridge Rd, Smouha, Alexandria',                 'طريق كوبري 14 مايو، سموحة، الإسكندرية',
 '+2034209909',  'Daily 10:00 AM - 10:30 PM', 'يومياً 10:00 صباحاً - 10:30 مساءً', 31.2097000, 29.9647000, TRUE, TRUE,  TRUE, 9),
('33000000-0000-4000-8000-000000000010', 'dakahlia-mansoura', '11000000-0000-4000-8000-000000000005', '22000000-0000-4000-8000-000000000020',
 'Zyntro Mansoura Mashaya',       'زينترو المشاية المنصورة',    'Al-Mashaya Al-Sofliya St, Mansoura, Dakahlia',              'شارع المشاية السفلية، المنصورة، الدقهلية',
 '+20502211010', 'Daily 10:00 AM - 10:00 PM', 'يومياً 10:00 صباحاً - 10:00 مساءً', 31.0454000, 31.3638000, TRUE, TRUE,  TRUE, 10),
('33000000-0000-4000-8000-000000000011', 'red-sea-senzo',     '11000000-0000-4000-8000-000000000018', '22000000-0000-4000-8000-000000000036',
 'Zyntro Hurghada Senzo Mall',    'زينترو سينزو مول الغردقة',   'Safaga Rd, South Hurghada, Red Sea',                        'طريق سفاجا، جنوب الغردقة، البحر الأحمر',
 '+20653461111', 'Daily 10:00 AM - 11:00 PM', 'يومياً 10:00 صباحاً - 11:00 مساءً', 27.1086000, 33.8229000, TRUE, TRUE,  TRUE, 11),
('33000000-0000-4000-8000-000000000012', 'asyut-center',      '11000000-0000-4000-8000-000000000015', '22000000-0000-4000-8000-000000000033',
 'Zyntro Asyut City Center',      'زينترو سيتي سنتر أسيوط',     'El Gomhouria St, Downtown, Asyut',                          'شارع الجمهورية، وسط البلد، أسيوط',
 '+20882311212', 'Daily 10:00 AM - 10:00 PM', 'يومياً 10:00 صباحاً - 10:00 مساءً', 27.1856000, 31.1851000, TRUE, TRUE,  TRUE, 12);
