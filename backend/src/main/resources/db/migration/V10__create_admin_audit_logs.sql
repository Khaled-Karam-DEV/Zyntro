-- Phase 11: Immutable Append-Only Admin Audit Logs

CREATE TABLE admin_audit_logs (
    id              UUID PRIMARY KEY,
    actor_user_id   UUID,
    actor_email     VARCHAR(255),
    actor_role      VARCHAR(32) NOT NULL,
    action          VARCHAR(80) NOT NULL,
    entity_type     VARCHAR(80) NOT NULL,
    entity_id       VARCHAR(160),
    before_snapshot JSONB,
    after_snapshot  JSONB,
    ip_address      VARCHAR(64),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_admin_audit_logs_created_at
    ON admin_audit_logs (created_at DESC);

CREATE INDEX idx_admin_audit_logs_actor_created
    ON admin_audit_logs (actor_user_id, created_at DESC);

CREATE INDEX idx_admin_audit_logs_entity
    ON admin_audit_logs (entity_type, entity_id);

CREATE INDEX idx_admin_audit_logs_action_created
    ON admin_audit_logs (action, created_at DESC);
