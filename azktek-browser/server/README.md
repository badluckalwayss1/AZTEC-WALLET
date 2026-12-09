# AZKTEK Browser AI backend

Node.js 20+ example endpoint. Deploy behind HTTPS and a reverse proxy/API gateway.

Required environment:
- `OPENAI_API_KEY`: provider key (server only; never place in the APK or Git).
- `AI_MODEL`: a model available to your API account.
- `PORT`: optional, defaults to 8080.

Run:
```sh
OPENAI_API_KEY='...' AI_MODEL='your-enabled-model' npm start
```

Routes:
- `GET /health`
- `POST /v1/assistant` with JSON `{"message":"..." }`; responds with `{"answer":"..." }`.

Before public launch, add user authentication, per-user rate limits, quotas, abuse monitoring, request logging with privacy controls, CORS policy if browser-based clients are added, and an explicit privacy/retention policy. This sample intentionally does not expose the provider key and is not production-hardened.
