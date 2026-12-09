# AZKTEK CRYPTO — Production Exchange Foundation Plan

Status: implementation plan / readiness gate. This document does not certify regulatory approval or activate financial services.

## Decisions supplied by the owner
- Licence status reported by owner: issued. The certificate, licence class, legal entity, conditions and FSC public-register entry still need to be verified before production.
- Target market: international. Availability must be configured country-by-country after legal review; no blanket assumption that a Mauritius licence authorises solicitation or service in every country.
- Custody model: regulated third-party custody partner.
- Initial crypto scope: BNB and USDT, subject to the custody partner supporting the selected chain(s). Proposed first chain for technical test is BNB Smart Chain testnet; production chain and token contract addresses must be approved and pinned before launch.
- Keep the existing black-and-gold Android experience and Firebase authentication. Do not reintroduce recovery-phrase or client-side private-key wallet creation.

## Repository audit (main branch, 2026-12-09)
- Repository: `badluckalwayss1/AZTEC-WALLET`.
- The Android demo module is under `azktek-demo/`, uses Kotlin/Jetpack Compose, Firebase Auth and Firestore.
- `FIREBASE_SETUP.md` explicitly states that trusted server code must perform financial writes.
- `firestore.rules` denies client writes to wallet balances and ledger entries. Preserve this rule; never make balances writable from the Android client.
- `azktek-demo/BUILD-NOTES.md` says the current workflow builds a demo/debug client and does not provide production custody, trading, deposits, withdrawals or payment rails.
- The root `app/` and `azktek-demo/` trees are separate; the active production candidate must be selected and consolidated before release. Do not silently replace the existing app.

## Regulatory and partner gates — no real-money launch before all pass
1. Verify the FSC licence against the official public register and inspect the actual certificate: legal entity, licence class(es), conditions, approved activities, effective date and any restrictions.
2. Obtain written Mauritian legal/compliance confirmation that the proposed exchange model, outsourcing to a third-party custodian, assets, chain(s), client onboarding and target-country marketing are within the licence and applicable law.
3. Maintain a jurisdiction allowlist and geoblocking/eligibility controls based on legal advice. International does not mean every country.
4. Complete due diligence and execute agreements with a regulated custody provider and liquidity/execution provider. Verify each provider's regulatory status, supported assets/networks, segregation, insurance (if any), incident handling, SLA, API security and exit/portability arrangements.
5. Confirm fiat on-ramp/off-ramp provider coverage, supported countries, currencies, settlement accounts, chargeback/fraud allocation and licensing. No fiat purchase button until a provider is approved and integrated.
6. Compliance sign-off for customer due diligence, sanctions/PEP screening, transaction monitoring, Travel Rule obligations where applicable, suspicious-activity escalation, complaints, disclosures, record retention and periodic regulatory returns.

## Target architecture
- Android client: Kotlin/Compose; Firebase Authentication for sign-in only; no custody secrets, signing keys or trusted balance calculations on device.
- API: authenticated backend (recommended Kotlin/Java or TypeScript service on a managed runtime) validating Firebase ID tokens, enforcing country/asset/account controls, rate limits and idempotency.
- Ledger: PostgreSQL double-entry ledger with immutable journal entries, unique idempotency keys, reconciliation and append-only audit events. Firestore remains for non-financial profile/settings only unless a reviewed design explicitly changes that boundary.
- Custody adapter: provider API/webhooks for address allocation, deposit detection, confirmations, withdrawals, policy approvals and transaction status. Verify webhook signatures, replay protection and idempotency.
- Trading adapter: approved liquidity provider / execution venue first; do not advertise an internal order book unless a real matching engine, market surveillance, liquidity and applicable permissions are implemented.
- Market data: provider-sourced prices with source, timestamp and stale-data handling. Prices are not proof of liquidity or executable quotes.
- Fiat adapter: licensed on/off-ramp provider, country and payment-method allowlists, payment status webhooks, reconciliation and refunds.
- Operations: admin console with least privilege, maker-checker approvals, withdrawal limits, alerts, incident response, backups, disaster recovery and daily reconciliation.

## Delivery milestones and acceptance criteria
### M0 — Evidence and scope
- Collect licence certificate and FSC register evidence; confirm legal entity and licence scope.
- Select custody, liquidity and fiat providers; obtain sandbox credentials outside Git.
- Select chain(s), canonical token contract addresses, confirmations and minimum deposit/withdrawal policies.
- Produce a jurisdiction/asset/payment-method matrix signed off by compliance.

### M1 — Backend foundation (sandbox only)
- Create service skeleton, CI tests, secret manager integration, Firebase token verification, database migrations and audit logging.
- Implement account, asset/network registry, double-entry ledger, idempotency and role-based admin.
- Acceptance: unauthorised requests rejected; clients cannot write balances; duplicate callbacks cannot credit twice; ledger balances reconcile.

### M2 — Custody sandbox
- Integrate provider sandbox for deposit address assignment, webhook signature verification, confirmation state machine, withdrawal quote/request/approval and transaction hash tracking.
- Acceptance: simulated deposit credits only after configured confirmations and provider verification; withdrawals require server-side risk checks and maker-checker approval; all events reconcile.

### M3 — Trading and liquidity sandbox
- Integrate approved liquidity provider for firm quotes and order execution; persist quote expiry, fills, fees and provider references.
- Acceptance: buy/sell flow handles partial failures, timeouts and idempotent retries; no balance changes without confirmed provider execution and balanced ledger entries.

### M4 — Fiat sandbox
- Integrate one authorized provider for one approved country/currency at a time.
- Acceptance: signed payment callbacks, pending/settled/failed/refunded states and settlement reconciliation tested end-to-end.

### M5 — Security, compliance and production readiness
- Independent penetration test, dependency and secret scan, mobile/API threat review, key/vendor review, incident simulation, reconciliation proof, operational runbooks and compliance sign-off.
- Acceptance: all critical/high findings resolved or formally risk-accepted; production credentials and release signing keys stored only in approved secret systems.

### M6 — Controlled launch
- Launch to a small allowlisted cohort only after written legal/compliance and provider approvals.
- Monitor deposits, withdrawals, execution, liquidity, failed payments, reconciliation breaks, support and suspicious activity. Expand jurisdictions/assets only through change control.

## Explicitly out of scope until approved and integrated
- bKash, Nagad, Rocket, Upay or any Bangladesh-linked crypto payment route.
- Any customer funds, live deposits, live withdrawals, live trading or P2P escrow using demo data.
- Hard-coded prices, simulated balances presented as real, client-side balance mutation, private keys in app code, or secrets committed to Git.

## Required owner inputs before provider integration
- FSC licence certificate and public-register entry (redact personal data if desired; do not share passwords or API secrets).
- Legal entity name and the licence class/conditions that authorise the proposed activities.
- Custody provider name and sandbox/API documentation; liquidity/execution provider; initial fiat provider and intended launch countries.
- Confirmed production chain(s) and token contracts from the custody provider.

## Security rule
Never commit API keys, provider credentials, seed phrases, private keys, service-account keys, production signing keys or customer data. Use sandbox credentials in a secret manager and rotate any credential accidentally exposed.
