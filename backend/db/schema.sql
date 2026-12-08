CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE TABLE IF NOT EXISTS app_users (
 firebase_uid TEXT PRIMARY KEY, email TEXT,
 status TEXT NOT NULL DEFAULT 'pending_kyc' CHECK (status IN ('pending_kyc','active','restricted','closed')),
 residence_country CHAR(2), last_seen_at TIMESTAMPTZ, created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE IF NOT EXISTS ledger_accounts (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(), firebase_uid TEXT NOT NULL REFERENCES app_users(firebase_uid),
 asset_code TEXT NOT NULL, account_type TEXT NOT NULL CHECK (account_type IN ('available','locked','custody_pending')),
 created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(), UNIQUE(firebase_uid,asset_code,account_type)
);
CREATE TABLE IF NOT EXISTS ledger_entries (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(), transaction_group UUID NOT NULL,
 account_id UUID NOT NULL REFERENCES ledger_accounts(id),
 direction TEXT NOT NULL CHECK (direction IN ('debit','credit')),
 amount NUMERIC(78,0) NOT NULL CHECK (amount > 0), asset_code TEXT NOT NULL,
 reference_type TEXT NOT NULL, reference_id TEXT NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS ledger_entries_group_idx ON ledger_entries(transaction_group);
CREATE INDEX IF NOT EXISTS ledger_entries_account_time_idx ON ledger_entries(account_id,created_at DESC);
CREATE TABLE IF NOT EXISTS audit_events (
 id BIGSERIAL PRIMARY KEY, actor_uid TEXT, action TEXT NOT NULL, resource_type TEXT NOT NULL,
 resource_id TEXT, request_id TEXT, metadata JSONB NOT NULL DEFAULT '{}'::jsonb, created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS audit_events_created_at_idx ON audit_events(created_at DESC);
CREATE OR REPLACE FUNCTION reject_ledger_mutation() RETURNS trigger AS $$
BEGIN RAISE EXCEPTION 'ledger_entries is append-only'; END;
$$ LANGUAGE plpgsql;
DROP TRIGGER IF EXISTS ledger_entries_no_update ON ledger_entries;
CREATE TRIGGER ledger_entries_no_update BEFORE UPDATE OR DELETE ON ledger_entries
FOR EACH ROW EXECUTE FUNCTION reject_ledger_mutation();
