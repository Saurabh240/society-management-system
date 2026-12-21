-- Ownership period (Issue 3)
ALTER TABLE unit_owners ADD COLUMN IF NOT EXISTS ownership_start_date DATE;
ALTER TABLE unit_owners ADD COLUMN IF NOT EXISTS ownership_end_date   DATE;
UPDATE unit_owners SET ownership_start_date = COALESCE(CAST(created_at AS DATE), CURRENT_DATE)
 WHERE ownership_start_date IS NULL;

-- Recurring transactions: pause/resume + invoice due days (Issue 16)
ALTER TABLE recurring_transactions DROP CONSTRAINT IF EXISTS chk_recurring_status;
ALTER TABLE recurring_transactions ADD CONSTRAINT chk_recurring_status
    CHECK (status IN ('ACTIVE', 'PAUSED', 'ENDED', 'CANCELLED'));
ALTER TABLE recurring_transactions ADD COLUMN IF NOT EXISTS payment_due_days INT NOT NULL DEFAULT 0;

-- Bank accounts: inactivate + opening balance date (Issue 15)
ALTER TABLE bank_accounts ADD COLUMN IF NOT EXISTS is_active BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE bank_accounts ADD COLUMN IF NOT EXISTS opening_balance_date DATE;
