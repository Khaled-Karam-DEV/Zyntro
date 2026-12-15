-- V5: Phase 5 - Product Reviews in PostgreSQL (one active/historical row per user per product)

CREATE TABLE product_reviews (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id        UUID          NOT NULL,
    user_id           UUID          NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    rating            SMALLINT      NOT NULL CHECK (rating BETWEEN 1 AND 5),
    title             VARCHAR(140)  NOT NULL,
    comment           VARCHAR(2000) NOT NULL,
    verified_purchase BOOLEAN       NOT NULL DEFAULT FALSE,
    status            VARCHAR(20)   NOT NULL DEFAULT 'PUBLISHED',
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_product_review_user UNIQUE (product_id, user_id),
    CONSTRAINT chk_review_status CHECK (status IN ('PUBLISHED', 'HIDDEN', 'DELETED'))
);

CREATE INDEX idx_product_reviews_product_status_created
    ON product_reviews (product_id, status, created_at DESC);

CREATE INDEX idx_product_reviews_user_id
    ON product_reviews (user_id);
