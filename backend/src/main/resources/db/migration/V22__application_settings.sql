-- Application settings (Accounting / Resident): one default row per tenant+category (association_id NULL)
-- plus optional per-association override rows.
CREATE TABLE IF NOT EXISTS application_settings (
    id                 BIGSERIAL PRIMARY KEY,
    tenant_id          BIGINT       NOT NULL,
    category           VARCHAR(20)  NOT NULL,
    association_id     BIGINT,
    accounting_basis   VARCHAR(10),
    fy_end_date        DATE,
    payment_allocation VARCHAR(30),
    created_at         TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_app_settings_tenant ON application_settings (tenant_id, category);

-- Notes and files attached to associations and units
CREATE TABLE IF NOT EXISTS entity_notes (
    id             BIGSERIAL PRIMARY KEY,
    tenant_id      BIGINT       NOT NULL,
    entity_type    VARCHAR(20)  NOT NULL,
    entity_id      BIGINT       NOT NULL,
    note_text      TEXT         NOT NULL,
    created_by     VARCHAR(255),
    created_at     TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_entity_notes ON entity_notes (tenant_id, entity_type, entity_id);

CREATE TABLE IF NOT EXISTS entity_files (
    id             BIGSERIAL PRIMARY KEY,
    tenant_id      BIGINT       NOT NULL,
    entity_type    VARCHAR(20)  NOT NULL,
    entity_id      BIGINT       NOT NULL,
    file_name      VARCHAR(255) NOT NULL,
    content_type   VARCHAR(150),
    file_size      BIGINT       NOT NULL,
    storage_path   VARCHAR(500) NOT NULL,
    uploaded_by    VARCHAR(255),
    created_at     TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_entity_files ON entity_files (tenant_id, entity_type, entity_id);

ALTER TABLE communication_messages ADD COLUMN IF NOT EXISTS from_email VARCHAR(255);

-- Recurring bills and recurring journal entries (Accounting > Recurring Transactions)
CREATE TABLE IF NOT EXISTS recurring_entries (
    id                 BIGSERIAL PRIMARY KEY,
    tenant_id          BIGINT         NOT NULL,
    kind               VARCHAR(10)    NOT NULL,          -- BILL | JOURNAL
    association_id     BIGINT         NOT NULL,
    vendor_id          BIGINT,                            -- BILL
    expense_account_id BIGINT,                            -- BILL
    debit_account_id   BIGINT,                            -- JOURNAL
    credit_account_id  BIGINT,                            -- JOURNAL
    amount             NUMERIC(15,2)  NOT NULL,
    memo               VARCHAR(500),
    due_days           INT            NOT NULL DEFAULT 30,  -- BILL: due date = bill date + due_days
    frequency          VARCHAR(20)    NOT NULL,
    start_date         DATE           NOT NULL,
    end_type           VARCHAR(20)    NOT NULL DEFAULT 'NEVER',
    occurrences        INT,
    end_date           DATE,
    status             VARCHAR(15)    NOT NULL DEFAULT 'ACTIVE',
    next_date          DATE           NOT NULL,
    occurrences_posted INT            NOT NULL DEFAULT 0,
    last_error         VARCHAR(500),
    created_at         TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_recurring_entries_due ON recurring_entries (status, next_date);

-- Recurring tasks: Quarterly and Annually
ALTER TABLE recurring_tasks DROP CONSTRAINT IF EXISTS chk_recurring_tasks_frequency;
ALTER TABLE recurring_tasks ADD CONSTRAINT chk_recurring_tasks_frequency CHECK (frequency IN ('DAILY','WEEKLY','MONTHLY','QUARTERLY','ANNUALLY'));
