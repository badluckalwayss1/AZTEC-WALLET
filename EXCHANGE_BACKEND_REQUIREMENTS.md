# AZKTEK centralized exchange backend — implementation gate

The Android client is now an exchange shell with Firebase email authentication. It deliberately does not create wallet keys, invent balances, simulate orders, or accept deposits.

## Required production services

1. **Identity and compliance** — Firebase ID token verification on every API request; server-side account status, KYC/AML workflow, sanctions screening, jurisdiction controls, audit trail, rate limits and account recovery controls.
2. **Double-entry ledger** — immutable journal entries, per-asset precision, pending/available/locked balances, idempotency keys, transactional posting, reconciliation and append-only audit events. Client must never write balances directly to Firestore.
3. **Trading** — market data adapter, order API, deterministic matching engine, price/time priority, order validation, fee schedule, risk limits, cancel/replace, trade settlement and immutable fills.
4. **Custody and transfers** — institutional custody or independently reviewed key-management service, deposit monitoring, confirmation policy, withdrawal allowlists, approvals, hot/cold limits, signing isolation and reconciliation. No private keys or signing secrets in the Android app.
5. **P2P** — verified merchants, escrow state machine, payment evidence, release authorization, expiry, disputes, fraud monitoring and operator audit logs.
6. **Operations** — admin RBAC with MFA, maker/checker approvals, monitoring, incident response, backups, disaster recovery, penetration testing and independent security review.

## API contract expected by the Android app

- `GET /v1/markets` — provider-sourced market quotes with source and timestamp.
- `GET /v1/accounts/me/balances` — ledger-derived balances.
- `POST /v1/orders`, `GET /v1/orders`, `DELETE /v1/orders/{id}` — authenticated spot orders and history.
- `GET /v1/p2p/offers`, `POST /v1/p2p/orders` — P2P order lifecycle.
- `GET /v1/deposits`, `POST /v1/withdrawals` — custody-backed transfers with server-side policy checks.

All write endpoints must verify Firebase ID tokens server-side, enforce authorization and idempotency, and return durable transaction IDs. Amounts use decimal strings, never floating point. The server is the only authority for balances, fills, fees and transfer status.

## Release gate

Do not enable trading, balances, deposits, withdrawals or P2P in production until the backend, custody, compliance/legal authorization, reconciliation, operational controls and security testing are deployed and independently verified. The present Android build is not a live exchange and must not receive customer funds.
