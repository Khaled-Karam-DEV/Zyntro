-- V3: Phase 2 - Single-use verification and password reset tokens

CREATE TABLE verification_tokens (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash  VARCHAR(64)  NOT NULL UNIQUE,
    token_type  VARCHAR(32)  NOT NULL,
    target      VARCHAR(255) NOT NULL,
    used        BOOLEAN      NOT NULL DEFAULT FALSE,
    revoked     BOOLEAN      NOT NULL DEFAULT FALSE,
    expires_at  TIMESTAMPTZ  NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    used_at     TIMESTAMPTZ
);

CREATE INDEX idx_verification_tokens_user_type ON verification_tokens (user_id, token_type);
CREATE INDEX idx_verification_tokens_expires_at ON verification_tokens (expires_at);
