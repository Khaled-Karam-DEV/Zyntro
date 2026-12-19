-- Phase 09: M-INV-PG Authoritative SKU Inventory, Wishlists, Coupons & COD Orders

CREATE TABLE sku_inventory (
    sku              VARCHAR(100) PRIMARY KEY,
    product_id       UUID NOT NULL,
    price            DECIMAL(12, 2) NOT NULL CHECK (price >= 0),
    compare_at_price DECIMAL(12, 2) CHECK (compare_at_price IS NULL OR compare_at_price >= 0),
    available_qty    INT NOT NULL CHECK (available_qty >= 0),
    reserved_qty     INT NOT NULL DEFAULT 0 CHECK (reserved_qty >= 0),
    active           BOOLEAN NOT NULL DEFAULT TRUE,
    version          BIGINT NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_sku_inventory_product_id ON sku_inventory (product_id);

CREATE TABLE wishlists (
    id            UUID PRIMARY KEY,
    user_id       UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    product_id    UUID NOT NULL,
    preferred_sku VARCHAR(100),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_wishlists_user_product UNIQUE (user_id, product_id)
);

CREATE INDEX idx_wishlists_user_created ON wishlists (user_id, created_at DESC);

CREATE TABLE coupons (
    id                  UUID PRIMARY KEY,
    code                VARCHAR(50) NOT NULL UNIQUE,
    description_en      VARCHAR(255) NOT NULL,
    description_ar      VARCHAR(255) NOT NULL,
    discount_type       VARCHAR(20) NOT NULL CHECK (discount_type IN ('PERCENTAGE', 'FIXED_AMOUNT')),
    discount_value      DECIMAL(12, 2) NOT NULL CHECK (discount_value > 0),
    min_order_subtotal  DECIMAL(12, 2) NOT NULL DEFAULT 0.00 CHECK (min_order_subtotal >= 0),
    max_discount_amount DECIMAL(12, 2) CHECK (max_discount_amount IS NULL OR max_discount_amount > 0),
    category_slug       VARCHAR(120),
    brand_slug          VARCHAR(120),
    starts_at           TIMESTAMPTZ,
    expires_at          TIMESTAMPTZ,
    usage_limit         INT CHECK (usage_limit IS NULL OR usage_limit > 0),
    per_user_limit      INT NOT NULL DEFAULT 1 CHECK (per_user_limit > 0),
    used_count          INT NOT NULL DEFAULT 0 CHECK (used_count >= 0),
    active              BOOLEAN NOT NULL DEFAULT TRUE,
    version             BIGINT NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_coupons_active_code ON coupons (active, code);

CREATE TABLE orders (
    id                         UUID PRIMARY KEY,
    order_number               VARCHAR(32) NOT NULL UNIQUE,
    user_id                    UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    idempotency_key            VARCHAR(100) NOT NULL,
    status                     VARCHAR(32) NOT NULL CHECK (status IN (
                                   'PENDING_CONFIRMATION',
                                   'CONFIRMED',
                                   'PROCESSING',
                                   'SHIPPED',
                                   'DELIVERED',
                                   'CANCELLED'
                               )),
    fulfillment_type           VARCHAR(24) NOT NULL CHECK (fulfillment_type IN ('HOME_DELIVERY', 'STORE_PICKUP')),
    payment_method             VARCHAR(24) NOT NULL CHECK (payment_method IN ('COD', 'CARD', 'INSTALLMENT')),
    payment_status             VARCHAR(24) NOT NULL CHECK (payment_status IN ('PENDING', 'PAID', 'FAILED', 'REFUNDED')),
    subtotal                   DECIMAL(12, 2) NOT NULL CHECK (subtotal >= 0),
    discount_total             DECIMAL(12, 2) NOT NULL DEFAULT 0.00 CHECK (discount_total >= 0),
    shipping_fee               DECIMAL(12, 2) NOT NULL DEFAULT 0.00 CHECK (shipping_fee >= 0),
    grand_total                DECIMAL(12, 2) NOT NULL CHECK (grand_total >= 0),
    currency                   VARCHAR(8) NOT NULL DEFAULT 'EGP',
    coupon_id                  UUID REFERENCES coupons(id) ON DELETE SET NULL,
    coupon_code                VARCHAR(50),
    has_heavy_appliance        BOOLEAN NOT NULL DEFAULT FALSE,
    estimated_delivery_text    VARCHAR(160),
    recipient_name             VARCHAR(150),
    recipient_phone            VARCHAR(32),
    shipping_governorate_code  VARCHAR(32),
    shipping_governorate       VARCHAR(100),
    shipping_zone_id           UUID REFERENCES delivery_zones(id) ON DELETE SET NULL,
    shipping_city              VARCHAR(100),
    shipping_area              VARCHAR(100),
    shipping_street_address    VARCHAR(500),
    shipping_building_apt      VARCHAR(150),
    pickup_branch_id           UUID REFERENCES store_branches(id) ON DELETE SET NULL,
    pickup_branch_code         VARCHAR(64),
    pickup_branch_name         VARCHAR(200),
    pickup_branch_address      VARCHAR(500),
    notes                      VARCHAR(500),
    cancellation_reason        VARCHAR(300),
    placed_at                  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    delivered_at               TIMESTAMPTZ,
    cancelled_at               TIMESTAMPTZ,
    version                    BIGINT NOT NULL DEFAULT 0,
    created_at                 TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at                 TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_orders_user_idempotency UNIQUE (user_id, idempotency_key)
);

CREATE INDEX idx_orders_user_placed ON orders (user_id, placed_at DESC);
CREATE INDEX idx_orders_status_placed ON orders (status, placed_at DESC);

CREATE TABLE order_items (
    id              UUID PRIMARY KEY,
    order_id        UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    product_id      UUID NOT NULL,
    product_slug    VARCHAR(160) NOT NULL,
    sku             VARCHAR(100) NOT NULL,
    title_en        VARCHAR(255) NOT NULL,
    title_ar        VARCHAR(255) NOT NULL,
    variant_label_en VARCHAR(160),
    variant_label_ar VARCHAR(160),
    image_url       VARCHAR(500),
    category_slug   VARCHAR(120),
    brand_slug      VARCHAR(120),
    unit_price      DECIMAL(12, 2) NOT NULL CHECK (unit_price >= 0),
    quantity        INT NOT NULL CHECK (quantity > 0),
    line_total      DECIMAL(12, 2) NOT NULL CHECK (line_total >= 0),
    heavy_appliance BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_order_items_order_id ON order_items (order_id);
CREATE INDEX idx_order_items_product_id ON order_items (product_id);

CREATE TABLE order_status_history (
    id               UUID PRIMARY KEY,
    order_id         UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    from_status      VARCHAR(32),
    to_status        VARCHAR(32) NOT NULL,
    note             VARCHAR(300),
    changed_by       UUID,
    changed_by_role  VARCHAR(32),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_order_status_history_order ON order_status_history (order_id, created_at ASC);

CREATE TABLE coupon_redemptions (
    id              UUID PRIMARY KEY,
    coupon_id       UUID NOT NULL REFERENCES coupons(id) ON DELETE RESTRICT,
    order_id        UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    discount_amount DECIMAL(12, 2) NOT NULL CHECK (discount_amount >= 0),
    released        BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_coupon_redemptions_coupon_order UNIQUE (coupon_id, order_id)
);

CREATE INDEX idx_coupon_redemptions_coupon_user ON coupon_redemptions (coupon_id, user_id, released);

-- Seed 3 initial demo promo codes (idempotent)
INSERT INTO coupons (
    id, code, description_en, description_ar, discount_type, discount_value,
    min_order_subtotal, max_discount_amount, category_slug, brand_slug,
    usage_limit, per_user_limit, used_count, active
) VALUES
    (
        '90000000-0000-0000-0000-000000000001',
        'WELCOME10',
        '10% off orders over 5,000 EGP (up to 2,000 EGP)',
        'خصم 10% على الطلبات فوق 5,000 ج.م (بحد أقصى 2,000 ج.م)',
        'PERCENTAGE',
        10.00,
        5000.00,
        2000.00,
        NULL,
        NULL,
        NULL,
        1,
        0,
        TRUE
    ),
    (
        '90000000-0000-0000-0000-000000000002',
        'ZYNTRO500',
        '500 EGP off orders over 8,000 EGP',
        'خصم 500 ج.م على الطلبات فوق 8,000 ج.م',
        'FIXED_AMOUNT',
        500.00,
        8000.00,
        NULL,
        NULL,
        NULL,
        NULL,
        3,
        0,
        TRUE
    ),
    (
        '90000000-0000-0000-0000-000000000003',
        'TV1000',
        '1,000 EGP off TV orders over 15,000 EGP',
        'خصم 1,000 ج.م على شاشات التلفزيون فوق 15,000 ج.م',
        'FIXED_AMOUNT',
        1000.00,
        15000.00,
        NULL,
        'tvs',
        NULL,
        NULL,
        2,
        0,
        TRUE
    )
ON CONFLICT (code) DO NOTHING;
