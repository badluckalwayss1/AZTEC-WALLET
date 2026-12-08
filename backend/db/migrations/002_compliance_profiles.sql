-- Compliance records are server-managed. Do not grant the mobile application
-- direct INSERT/UPDATE/DELETE access to this table.
CREATE TABLE IF NOT EXISTS compliance_profiles (
  firebase_uid TEXT PRIMARY KEY REFERENCES app_users(firebase_uid) ON DELETE RESTRICT,
  residence_country CHAR(2) NOT NULL,
  kyc_status TEXT NOT NULL DEFAULT 'pending'
    CHECK (kyc_status IN ('pending', 'verified', 'rejected', 'expired')),
  sanctions_status TEXT NOT NULL DEFAULT 'review'
    CHECK (sanctions_status IN ('review', 'clear', 'blocked')),
  provider TEXT NOT NULL,
  provider_reference TEXT,
  verified_at TIMESTAMPTZ,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CHECK (residence_country = UPPER(residence_country))
);

CREATE INDEX IF NOT EXISTS compliance_profiles_status_idx
  ON compliance_profiles(kyc_status, sanctions_status);

COMMENT ON TABLE compliance_profiles IS
  'Trusted KYC/sanctions outcomes. Written only by backend compliance integrations or authorized operations.';
COMMENT ON COLUMN compliance_profiles.residence_country IS
  'ISO 3166-1 alpha-2 country code sourced from verified residence checks, never from client input.';
