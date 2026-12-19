-- Phase 10: Online Payments, Installment Calculator & Multi-Seller Offers (M-INSTALLMENTS-PDP)

-- 1. Safely drop existing orders check constraints on status & payment_status and replace with Phase 10 values
DO $$
DECLARE
    r RECORD;
BEGIN
    FOR r IN
        SELECT conname
        FROM pg_constraint
        WHERE conrelid = 'orders'::regclass
          AND contype = 'c'
          AND (
              pg_get_constraintdef(oid) ILIKE '%status%'
              AND pg_get_constraintdef(oid) ILIKE '%PENDING_CONFIRMATION%'
          )
    LOOP
        EXECUTE format('ALTER TABLE orders DROP CONSTRAINT %I', r.conname);
    END LOOP;

    FOR r IN
        SELECT conname
        FROM pg_constraint
        WHERE conrelid = 'orders'::regclass
          AND contype = 'c'
          AND (
              pg_get_constraintdef(oid) ILIKE '%payment_status%'
              AND pg_get_constraintdef(oid) ILIKE '%REFUNDED%'
          )
    LOOP
        EXECUTE format('ALTER TABLE orders DROP CONSTRAINT %I', r.conname);
    END LOOP;
END $$;

ALTER TABLE orders
    ADD CONSTRAINT chk_orders_status CHECK (status IN (
        'AWAITING_PAYMENT',
        'PENDING_CONFIRMATION',
        'CONFIRMED',
        'PROCESSING',
        'SHIPPED',
        'DELIVERED',
        'CANCELLED',
        'PAYMENT_EXPIRED',
        'PAID_OUT_OF_STOCK'
    )),
    ADD CONSTRAINT chk_orders_payment_status CHECK (payment_status IN (
        'PENDING',
        'PAID',
        'FAILED',
        'EXPIRED',
        'REFUND_REQUIRED',
        'REFUNDED'
    ));

-- 2. Extend orders with payment reservation & installment snapshot columns
ALTER TABLE orders
    ADD COLUMN IF NOT EXISTS reservation_expires_at    TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS paid_at                   TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS payment_provider          VARCHAR(32),
    ADD COLUMN IF NOT EXISTS installment_plan_code     VARCHAR(64),
    ADD COLUMN IF NOT EXISTS installment_provider_code VARCHAR(32),
    ADD COLUMN IF NOT EXISTS installment_provider_name VARCHAR(120),
    ADD COLUMN IF NOT EXISTS installment_provider_type VARCHAR(16),
    ADD COLUMN IF NOT EXISTS installment_tenure_months INT,
    ADD COLUMN IF NOT EXISTS installment_annual_rate   DECIMAL(6, 3),
    ADD COLUMN IF NOT EXISTS installment_down_payment  DECIMAL(12, 2),
    ADD COLUMN IF NOT EXISTS installment_admin_fee     DECIMAL(12, 2),
    ADD COLUMN IF NOT EXISTS installment_interest_total DECIMAL(12, 2),
    ADD COLUMN IF NOT EXISTS installment_monthly_amount DECIMAL(12, 2),
    ADD COLUMN IF NOT EXISTS installment_total_payable DECIMAL(12, 2);

CREATE INDEX IF NOT EXISTS idx_orders_awaiting_expiry
    ON orders (reservation_expires_at)
    WHERE status = 'AWAITING_PAYMENT';

-- 3. Extend order_items with multi-seller offer metadata (M-INSTALLMENTS-PDP)
ALTER TABLE order_items
    ADD COLUMN IF NOT EXISTS seller_code         VARCHAR(40),
    ADD COLUMN IF NOT EXISTS seller_name_en      VARCHAR(120),
    ADD COLUMN IF NOT EXISTS seller_name_ar      VARCHAR(120),
    ADD COLUMN IF NOT EXISTS fulfilled_by_zyntro BOOLEAN NOT NULL DEFAULT TRUE;

-- 4. Payment transactions table
CREATE TABLE payment_transactions (
    id                      UUID PRIMARY KEY,
    order_id                UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    user_id                 UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    provider                VARCHAR(32) NOT NULL CHECK (provider IN ('SANDBOX', 'PAYMOB')),
    payment_method          VARCHAR(24) NOT NULL CHECK (payment_method IN ('CARD', 'INSTALLMENT')),
    installment_plan_code   VARCHAR(64),
    tenure_months           INT,
    status                  VARCHAR(24) NOT NULL CHECK (status IN ('INITIATED', 'SUCCEEDED', 'FAILED', 'EXPIRED', 'REFUNDED')),
    amount                  DECIMAL(12, 2) NOT NULL CHECK (amount >= 0),
    amount_cents            BIGINT NOT NULL CHECK (amount_cents >= 0),
    currency                VARCHAR(8) NOT NULL DEFAULT 'EGP',
    provider_session_id     VARCHAR(120) UNIQUE,
    provider_transaction_id VARCHAR(120),
    client_platform         VARCHAR(16) NOT NULL DEFAULT 'WEB',
    checkout_url            VARCHAR(1000),
    failure_code            VARCHAR(80),
    failure_message         VARCHAR(300),
    expires_at              TIMESTAMPTZ NOT NULL,
    completed_at            TIMESTAMPTZ,
    version                 BIGINT NOT NULL DEFAULT 0,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_payment_txns_order_created ON payment_transactions (order_id, created_at DESC);
CREATE INDEX idx_payment_txns_user_created ON payment_transactions (user_id, created_at DESC);
CREATE INDEX idx_payment_txns_order_status ON payment_transactions (order_id, status);

-- 5. Forensic idempotent webhook events log (SHA-256 hash only — zero raw card/PII/secret dumps)
CREATE TABLE payment_webhook_events (
    id                 UUID PRIMARY KEY,
    provider           VARCHAR(32) NOT NULL,
    provider_event_id  VARCHAR(160) NOT NULL,
    order_id           UUID,
    transaction_id     UUID,
    event_type         VARCHAR(64) NOT NULL,
    signature_valid    BOOLEAN NOT NULL,
    processing_outcome VARCHAR(48) NOT NULL,
    payload_hash       VARCHAR(64) NOT NULL,
    received_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_payment_webhook_provider_event UNIQUE (provider, provider_event_id)
);

CREATE INDEX idx_payment_webhook_order_id ON payment_webhook_events (order_id);

-- 6. Installment plans catalog (Egypt 2026 Banks & BNPL)
CREATE TABLE installment_plans (
    id                   UUID PRIMARY KEY,
    plan_code            VARCHAR(64) NOT NULL UNIQUE,
    provider_code        VARCHAR(32) NOT NULL,
    provider_name_en     VARCHAR(120) NOT NULL,
    provider_name_ar     VARCHAR(120) NOT NULL,
    provider_type        VARCHAR(16) NOT NULL CHECK (provider_type IN ('BANK', 'BNPL')),
    tenure_months        INT NOT NULL CHECK (tenure_months > 0),
    annual_interest_rate DECIMAL(6, 3) NOT NULL DEFAULT 0.000 CHECK (annual_interest_rate >= 0),
    admin_fee_pct        DECIMAL(5, 2) NOT NULL DEFAULT 0.00 CHECK (admin_fee_pct >= 0),
    down_payment_pct     DECIMAL(5, 2) NOT NULL DEFAULT 0.00 CHECK (down_payment_pct >= 0 AND down_payment_pct < 100),
    min_amount           DECIMAL(12, 2) NOT NULL DEFAULT 500.00 CHECK (min_amount >= 0),
    max_amount           DECIMAL(12, 2) NOT NULL DEFAULT 500000.00 CHECK (max_amount >= min_amount),
    featured             BOOLEAN NOT NULL DEFAULT FALSE,
    active               BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order           INT NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_installment_plans_active_sort ON installment_plans (active, sort_order ASC);

-- 7. Curated verified partner seller offers (M-INSTALLMENTS-PDP)
CREATE TABLE product_seller_offers (
    id                  UUID PRIMARY KEY,
    offer_sku           VARCHAR(100) NOT NULL UNIQUE,
    product_id          UUID NOT NULL,
    base_sku            VARCHAR(100) NOT NULL,
    seller_code         VARCHAR(40) NOT NULL,
    seller_name_en      VARCHAR(120) NOT NULL,
    seller_name_ar      VARCHAR(120) NOT NULL,
    seller_rating       DECIMAL(3, 2) NOT NULL DEFAULT 4.80 CHECK (seller_rating >= 0 AND seller_rating <= 5),
    seller_review_count INT NOT NULL DEFAULT 0 CHECK (seller_review_count >= 0),
    warranty_months     INT NOT NULL DEFAULT 12 CHECK (warranty_months >= 0),
    fulfilled_by_zyntro BOOLEAN NOT NULL DEFAULT TRUE,
    active              BOOLEAN NOT NULL DEFAULT TRUE,
    version             BIGINT NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_seller_offers_product_base ON product_seller_offers (product_id, base_sku) WHERE active = TRUE;

-- Seed 14 realistic Egypt 2026 installment plans (idempotent)
INSERT INTO installment_plans (
    id, plan_code, provider_code, provider_name_en, provider_name_ar, provider_type,
    tenure_months, annual_interest_rate, admin_fee_pct, down_payment_pct,
    min_amount, max_amount, featured, active, sort_order
) VALUES
    ('a1000000-0000-0000-0000-000000000001', 'SYMPL_3M_ZERO',   'SYMPL',   'Sympl',       'سيمبل',             'BNPL',  3,  0.000, 0.00,  0.00,  500.00,  150000.00, TRUE,  TRUE, 1),
    ('a1000000-0000-0000-0000-000000000002', 'SYMPL_6M_ZERO',   'SYMPL',   'Sympl',       'سيمبل',             'BNPL',  6,  0.000, 0.00,  0.00, 1000.00,  150000.00, FALSE, TRUE, 2),
    ('a1000000-0000-0000-0000-000000000003', 'VALU_6M_ZERO',    'VALU',    'valU',        'فاليو',             'BNPL',  6,  0.000, 0.00,  0.00, 1000.00,  250000.00, FALSE, TRUE, 3),
    ('a1000000-0000-0000-0000-000000000004', 'VALU_12M_ZERO',   'VALU',    'valU',        'فاليو',             'BNPL', 12,  0.000, 0.00,  0.00, 1000.00,  250000.00, TRUE,  TRUE, 4),
    ('a1000000-0000-0000-0000-000000000005', 'VALU_24M_STD',    'VALU',    'valU',        'فاليو',             'BNPL', 24, 18.000, 2.00, 10.00, 2000.00,  250000.00, FALSE, TRUE, 5),
    ('a1000000-0000-0000-0000-000000000006', 'CIB_6M_ZERO',     'CIB',     'CIB',         'البنك التجاري الدولي', 'BANK',  6,  0.000, 0.00,  0.00, 1000.00,  500000.00, FALSE, TRUE, 6),
    ('a1000000-0000-0000-0000-000000000007', 'CIB_12M_ZERO',    'CIB',     'CIB',         'البنك التجاري الدولي', 'BANK', 12,  0.000, 0.00,  0.00, 1000.00,  500000.00, TRUE,  TRUE, 7),
    ('a1000000-0000-0000-0000-000000000008', 'CIB_24M_ZERO',    'CIB',     'CIB',         'البنك التجاري الدولي', 'BANK', 24,  0.000, 0.00,  0.00, 3000.00,  500000.00, TRUE,  TRUE, 8),
    ('a1000000-0000-0000-0000-000000000009', 'CIB_36M_STD',     'CIB',     'CIB',         'البنك التجاري الدولي', 'BANK', 36, 12.500, 1.00,  0.00, 5000.00,  500000.00, FALSE, TRUE, 9),
    ('a1000000-0000-0000-0000-000000000010', 'NBE_12M_ZERO',    'NBE',     'NBE',         'البنك الأهلي المصري',  'BANK', 12,  0.000, 0.00,  0.00, 1500.00,  400000.00, FALSE, TRUE, 10),
    ('a1000000-0000-0000-0000-000000000011', 'NBE_24M_ZERO',    'NBE',     'NBE',         'البنك الأهلي المصري',  'BANK', 24,  0.000, 0.00,  0.00, 3000.00,  400000.00, FALSE, TRUE, 11),
    ('a1000000-0000-0000-0000-000000000012', 'NBE_36M_STD',     'NBE',     'NBE',         'البنك الأهلي المصري',  'BANK', 36, 13.000, 1.50,  0.00, 5000.00,  400000.00, FALSE, TRUE, 12),
    ('a1000000-0000-0000-0000-000000000013', 'BM_12M_ZERO',     'BM',      'Banque Misr', 'بنك مصر',            'BANK', 12,  0.000, 0.00,  0.00, 1500.00,  400000.00, FALSE, TRUE, 13),
    ('a1000000-0000-0000-0000-000000000014', 'CONTACT_36M_STD', 'CONTACT', 'Contact',     'كونتكت',             'BNPL', 36, 16.000, 2.50, 10.00, 5000.00,  300000.00, FALSE, TRUE, 14)
ON CONFLICT (plan_code) DO NOTHING;
