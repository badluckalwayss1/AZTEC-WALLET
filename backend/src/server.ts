import express, { Request, Response, NextFunction } from "express";
import cors from "cors";
import helmet from "helmet";
import rateLimit from "express-rate-limit";
import admin from "firebase-admin";
import { Pool } from "pg";

const app = express();
const port = Number(process.env.PORT ?? 8080);
const pool = process.env.DATABASE_URL ? new Pool({
  connectionString: process.env.DATABASE_URL,
  ssl: process.env.PGSSLMODE === "disable" ? false : { rejectUnauthorized: true },
  max: 10, idleTimeoutMillis: 30000, connectionTimeoutMillis: 5000
}) : null;

if (process.env.FIREBASE_SERVICE_ACCOUNT_JSON) {
  admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT_JSON)) });
} else if (process.env.GOOGLE_APPLICATION_CREDENTIALS) {
  admin.initializeApp({ credential: admin.credential.applicationDefault() });
} else {
  console.warn("Firebase Admin credentials not configured; authenticated routes fail closed.");
}

app.disable("x-powered-by");
app.use(helmet());
app.use(cors({
  origin: (process.env.CORS_ORIGINS ?? "").split(",").map(v => v.trim()).filter(Boolean),
  methods: ["GET", "POST", "OPTIONS"],
  allowedHeaders: ["Authorization", "Content-Type", "Idempotency-Key"]
}));
app.use(express.json({ limit: "32kb" }));
app.use(rateLimit({ windowMs: 60000, limit: 100, standardHeaders: "draft-7", legacyHeaders: false }));

type AuthedRequest = Request & { user?: admin.auth.DecodedIdToken };

function requireAuth(req: AuthedRequest, res: Response, next: NextFunction) {
  const match = /^Bearer (.+)$/.exec(req.header("authorization") ?? "");
  if (!match || !admin.apps.length) {
    res.status(401).json({ error: "unauthorized", message: "A valid Firebase ID token is required." });
    return;
  }
  admin.auth().verifyIdToken(match[1], true)
    .then(decoded => { req.user = decoded; next(); })
    .catch(() => res.status(401).json({ error: "unauthorized", message: "Invalid or revoked ID token." }));
}

app.get("/health", async (_req, res) => {
  let database: "connected" | "not_configured" | "unavailable" = "not_configured";
  if (pool) {
    try { await pool.query("SELECT 1"); database = "connected"; }
    catch { database = "unavailable"; }
  }
  res.status(database === "unavailable" ? 503 : 200).json({
    service: "azktek-exchange-api", status: database === "unavailable" ? "degraded" : "ok",
    database, timestamp: new Date().toISOString()
  });
});

app.get("/v1/feature-status", (_req, res) => res.json({
  marketData: true, accountProfile: true, eligibilityCheck: true, ledgerRead: false, spotTrading: false,
  deposits: false, withdrawals: false, payouts: false, p2p: false,
  reason: "Execution and money movement stay disabled until approved providers, custody, liquidity, compliance, and operational controls are integrated and tested."
}));

app.get("/v1/me", requireAuth, async (req: AuthedRequest, res) => {
  const uid = req.user!.uid;
  const email = req.user!.email ?? null;
  if (pool) await pool.query(
    "INSERT INTO app_users (firebase_uid,email,last_seen_at) VALUES ($1,$2,NOW()) ON CONFLICT (firebase_uid) DO UPDATE SET email=EXCLUDED.email,last_seen_at=NOW()",
    [uid, email]
  );
  res.json({ uid, email, emailVerified: Boolean(req.user!.email_verified) });
});

// Residence and KYC data are written only by a trusted compliance integration or
// authorized operations process. Never accept country/KYC claims from the mobile client.
app.get("/v1/eligibility", requireAuth, async (req: AuthedRequest, res) => {
  if (!pool) {
    res.status(503).json({ error: "compliance_database_unavailable" });
    return;
  }
  try {
    const result = await pool.query(
      "SELECT residence_country, kyc_status, sanctions_status FROM compliance_profiles WHERE firebase_uid = $1",
      [req.user!.uid]
    );
    if (result.rowCount === 0) {
      res.json({
        marketAccessEligible: false, tradingEnabled: false,
        status: "verification_required", reason: "Verified residence and KYC records are required."
      });
      return;
    }
    const profile = result.rows[0] as {
      residence_country: string; kyc_status: string; sanctions_status: string;
    };
    const country = String(profile.residence_country).toUpperCase();
    const approvedCountries = new Set(
      (process.env.ELIGIBLE_COUNTRIES ?? "").split(",").map(v => v.trim().toUpperCase()).filter(v => /^[A-Z]{2}$/.test(v))
    );
    const excludedCountry = country === "BD";
    const countryAllowed = !excludedCountry && approvedCountries.has(country);
    const kycVerified = profile.kyc_status === "verified";
    const sanctionsClear = profile.sanctions_status === "clear";
    const eligible = countryAllowed && kycVerified && sanctionsClear;
    res.json({
      marketAccessEligible: eligible,
      tradingEnabled: false,
      residenceCountry: country,
      kycStatus: profile.kyc_status,
      sanctionsStatus: profile.sanctions_status,
      status: eligible ? "eligible_for_onboarding_review" : "not_eligible_or_pending",
      reason: excludedCountry
        ? "AZKTEK CRYPTO does not accept residents of Bangladesh."
        : !countryAllowed
          ? "This residence country is not enabled for market access."
          : !kycVerified
            ? "KYC verification is not complete."
            : !sanctionsClear
              ? "Compliance review is required."
              : "Market access eligibility checks passed. Trading remains disabled pending licensing and operational approval."
    });
  } catch (error) {
    console.error("Eligibility lookup failed", error);
    res.status(503).json({ error: "eligibility_check_unavailable" });
  }
});

app.get("/v1/markets", async (req, res) => {
  const ids = String(req.query.ids ?? "bitcoin,ethereum,tether,bnb").split(",").slice(0, 20)
    .map(v => v.trim().toLowerCase()).filter(v => /^[a-z0-9-]{1,50}$/.test(v));
  if (!ids.length) { res.status(400).json({ error: "invalid_market_ids" }); return; }
  try {
    const url = new URL("https://api.coingecko.com/api/v3/coins/markets");
    url.searchParams.set("vs_currency", "usd"); url.searchParams.set("ids", ids.join(","));
    url.searchParams.set("order", "market_cap_desc"); url.searchParams.set("per_page", String(ids.length));
    url.searchParams.set("page", "1"); url.searchParams.set("sparkline", "false");
    const upstream = await fetch(url, { headers: { accept: "application/json" }, signal: AbortSignal.timeout(8000) });
    if (!upstream.ok) { res.status(502).json({ error: "market_data_unavailable", providerStatus: upstream.status }); return; }
    res.setHeader("Cache-Control", "public, max-age=15, stale-while-revalidate=30");
    res.json({ source: "CoinGecko", data: await upstream.json() });
  } catch { res.status(502).json({ error: "market_data_unavailable" }); }
});

const disabled = (_req: Request, res: Response) => res.status(503).json({
  error: "feature_not_enabled", message: "This operation is unavailable. No funds have been moved and no order has been placed."
});
app.post("/v1/orders", requireAuth, disabled);
app.post("/v1/deposits", requireAuth, disabled);
app.post("/v1/withdrawals", requireAuth, disabled);
app.post("/v1/payouts", requireAuth, disabled);
app.post("/v1/p2p/offers", requireAuth, disabled);

app.use((err: unknown, _req: Request, res: Response, _next: NextFunction) => {
  console.error("Unhandled API error", err); res.status(500).json({ error: "internal_server_error" });
});
app.listen(port, () => console.log("AZKTEK API listening on :" + port));
