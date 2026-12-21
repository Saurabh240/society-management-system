-- Tenant-defined roles with per-menu view / edit / delete permissions.
CREATE TABLE IF NOT EXISTS tenant_roles (
    id          BIGSERIAL PRIMARY KEY,
    tenant_id   BIGINT       NOT NULL,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    system_key  VARCHAR(30),
    is_default  BOOLEAN      NOT NULL DEFAULT FALSE,
    permissions TEXT         NOT NULL DEFAULT '{}',
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_tenant_roles_name ON tenant_roles (tenant_id, lower(name));
ALTER TABLE users ADD COLUMN IF NOT EXISTS tenant_role_id BIGINT;
