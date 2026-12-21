-- Links invoices and invoice payments to the journal entry that booked them, so a
-- unit-ledger row can be traced back to its invoice / payment (view, edit, delete).
ALTER TABLE unit_invoices     ADD COLUMN IF NOT EXISTS journal_id BIGINT;
ALTER TABLE invoice_payments  ADD COLUMN IF NOT EXISTS journal_id BIGINT;
CREATE INDEX IF NOT EXISTS idx_unit_invoices_journal    ON unit_invoices(journal_id);
CREATE INDEX IF NOT EXISTS idx_invoice_payments_journal ON invoice_payments(journal_id);
