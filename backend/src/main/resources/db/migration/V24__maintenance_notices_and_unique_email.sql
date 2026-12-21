-- Scheduled maintenance notices: shown as a banner to tenant users and e-mailed to tenant admins.
CREATE TABLE IF NOT EXISTS maintenance_notices (
    id                    BIGSERIAL PRIMARY KEY,
    title                 VARCHAR(200) NOT NULL,
    message               TEXT         NOT NULL,
    window_start          TIMESTAMPTZ  NOT NULL,
    window_end            TIMESTAMPTZ  NOT NULL,
    banner_enabled        BOOLEAN      NOT NULL DEFAULT TRUE,
    email_sent_at         TIMESTAMPTZ,
    email_recipient_count INTEGER,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_maintenance_notices_window_end ON maintenance_notices(window_end);

-- One e-mail = one account = one tenant. Store e-mails lower-case, then enforce uniqueness
-- case-insensitively. If duplicates already exist the unique index is skipped (the application
-- still blocks new duplicates) and a notice lists how to find them.
UPDATE users SET email = lower(btrim(email)) WHERE email <> lower(btrim(email));

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM users GROUP BY lower(email) HAVING count(*) > 1) THEN
        RAISE NOTICE 'Duplicate user e-mails exist. Resolve them (SELECT lower(email), count(*) FROM users GROUP BY 1 HAVING count(*) > 1) and create the index: CREATE UNIQUE INDEX uq_users_email_ci ON users (lower(email));';
    ELSE
        CREATE UNIQUE INDEX IF NOT EXISTS uq_users_email_ci ON users (lower(email));
    END IF;
END $$;
