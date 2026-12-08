# AZKTEK CRYPTO API foundation

This is an initial backend foundation, not a production exchange.

## Included
- Firebase Authentication ID-token verification with revocation checks.
- Authenticated user profile endpoint.
- Public CoinGecko market-data proxy with bounded symbols, timeout, and short cache.
- PostgreSQL schema for users, accounts, append-only journal entries, and audit events.
- Security headers, CORS allow-list, request-size limit, and basic rate limiting.
- Explicitly disabled order, deposit, withdrawal, payout, and P2P write routes. They return HTTP 503 and never claim a transaction succeeded.

## Run locally
1. Install Node.js 20+ and PostgreSQL 15+.
2. Copy .env.example to .env and configure DATABASE_URL, CORS_ORIGINS, and Firebase Admin credentials.
3. Apply db/schema.sql using a migration/admin role.
4. Run npm install, npm run build, then npm start.

## API
- GET /health — service and database health.
- GET /v1/feature-status — server-authoritative capability flags.
- GET /v1/markets?ids=bitcoin,ethereum,bnb,tether — public reference prices, not executable quotes.
- GET /v1/me — requires Authorization: Bearer <Firebase ID token>.

Disabled POST routes: /v1/orders, /v1/deposits, /v1/withdrawals, /v1/payouts, /v1/p2p/offers.

## Required before enabling customer funds or trading
1. Deploy managed PostgreSQL with backups, point-in-time recovery, TLS, private networking, and least-privilege roles.
2. Configure Firebase Admin credentials in the hosting secret manager.
3. Integrate a licensed custody/key-management provider and independently reviewed signing policy. Never put private keys or seed phrases in this API or Android app.
4. Integrate an authorized liquidity venue/execution provider, reconcile fills, and implement risk limits.
5. Integrate chain monitoring, deposit attribution, confirmation/finality rules, withdrawal screening, sanctions/AML controls, and incident procedures.
6. Integrate approved fiat/payment providers for the actual customer jurisdictions.
7. Implement KYC/KYB, beneficial-owner checks, sanctions screening, applicable travel-rule requirements, and country eligibility enforcement. IP geolocation is not proof of residence.
8. Complete security review, penetration testing, monitoring, reconciliation, and legal approval for each market.

A Mauritius authorization alone does not automatically authorize services in the EU/EEA or UK. Keep execution and money movement disabled until local permissions and provider contracts are confirmed.

CoinGecko values are public reference market data only, not executable bid/ask quotes, customer balances, fills, or guaranteed prices.
