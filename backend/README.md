# AZKTEK CRYPTO API foundation

This is an initial backend foundation, not a production exchange. It is intentionally fail-closed: no customer funds move and no order is executed.

## Included
- Firebase Authentication ID-token verification with revocation checks.
- Authenticated user profile endpoint.
- Server-managed residence/KYC/sanctions eligibility check. Bangladesh (BD) is explicitly excluded; other countries must be enabled through the server-side ELIGIBLE_COUNTRIES allow-list.
- Public CoinGecko market-data proxy with bounded symbols and timeout. These are reference prices, not executable quotes.
- PostgreSQL schema for users, accounts, append-only journal entries, and audit events.
- Security headers, CORS allow-list, request-size limit, and basic rate limiting.
- Explicitly disabled order, deposit, withdrawal, payout, and P2P write routes. They return HTTP 503 and never claim a transaction succeeded.

## Run locally
1. Install Node.js 20+ and PostgreSQL 15+.
2. Copy .env.example to .env and configure DATABASE_URL, CORS_ORIGINS, Firebase Admin credentials, and (only after legal approval) ELIGIBLE_COUNTRIES.
3. Apply db/schema.sql, then migrations in db/migrations/ using a migration/admin role.
4. Run npm install, npm run build, then npm start.

## API
- GET /health — service and database health.
- GET /v1/feature-status — server-authoritative capability flags.
- GET /v1/markets?ids=bitcoin,ethereum,bnb,tether — public reference prices.
- GET /v1/me — requires Authorization: Bearer <Firebase ID token>.
- GET /v1/eligibility — requires Firebase ID token; checks trusted KYC/sanctions data and server allow-list. Client-submitted country claims are never accepted.

Disabled POST routes: /v1/orders, /v1/deposits, /v1/withdrawals, /v1/payouts, /v1/p2p/offers.

## Compliance data rules
- compliance_profiles is populated only by a verified KYC/sanctions provider integration or an authorized operations process.
- Never accept residence country, KYC status, sanctions status, account balances, ledger entries, or deposit confirmations from the Android client.
- ELIGIBLE_COUNTRIES must remain empty until counsel confirms the exact country-by-country permissions and the company has the required authorization/provider coverage.
- Bangladesh residents are denied regardless of allow-list configuration.
- Passing this eligibility check is not permission to trade. The API always reports tradingEnabled: false until a separately reviewed activation process exists.

## Required before enabling customer funds or trading
1. Deploy managed PostgreSQL with backups, point-in-time recovery, TLS, private networking, and least-privilege roles.
2. Configure Firebase Admin credentials in the hosting secret manager.
3. Integrate a licensed custody/key-management provider and independently reviewed signing policy. Never put private keys or seed phrases in this API or Android app.
4. Integrate an authorized liquidity venue/execution provider, reconcile fills, and implement risk limits.
5. Integrate chain monitoring, deposit attribution, confirmation/finality rules, withdrawal screening, sanctions/AML controls, and incident procedures.
6. Integrate approved fiat/payment providers for the actual customer jurisdictions.
7. Complete KYC/KYB, beneficial-owner checks, sanctions screening, applicable travel-rule requirements, and country eligibility enforcement. IP geolocation is not proof of residence.
8. Complete security review, penetration testing, monitoring, reconciliation, and legal approval for each market.

A Mauritius authorization alone does not automatically authorize services in the EU/EEA or UK. Keep execution and money movement disabled until local permissions and provider contracts are confirmed.

CoinGecko values are public reference market data only, not executable bid/ask quotes, customer balances, fills, or guaranteed prices.
