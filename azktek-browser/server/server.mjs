import http from "node:http";

const port = Number(process.env.PORT || 8080);
const apiKey = process.env.OPENAI_API_KEY;
const model = process.env.AI_MODEL;

const server = http.createServer(async (req, res) => {
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.setHeader("Cache-Control", "no-store");
  res.setHeader("X-Content-Type-Options", "nosniff");

  if (req.method === "GET" && req.url === "/health") {
    res.writeHead(200).end(JSON.stringify({ ok: true, service: "azktek-browser-ai" }));
    return;
  }

  if (req.method !== "POST" || req.url !== "/v1/assistant") {
    res.writeHead(404).end(JSON.stringify({ error: "Not found" }));
    return;
  }

  if (!apiKey || !model) {
    res.writeHead(503).end(JSON.stringify({ error: "AI service is not configured" }));
    return;
  }

  try {
    let raw = "";
    for await (const chunk of req) {
      raw += chunk;
      if (raw.length > 16_384) {
        res.writeHead(413).end(JSON.stringify({ error: "Request too large" }));
        return;
      }
    }

    const input = JSON.parse(raw);
    const message = typeof input.message === "string" ? input.message.trim() : "";
    if (!message || message.length > 8_000) {
      res.writeHead(400).end(JSON.stringify({ error: "A message of 1–8000 characters is required" }));
      return;
    }

    const upstream = await fetch("https://api.openai.com/v1/responses", {
      method: "POST",
      headers: {
        "Authorization": `Bearer ${apiKey}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        model,
        instructions: "You are AZKTEK Browser's helpful browsing assistant. Be accurate, concise, and say when you are uncertain. Do not claim to have opened or inspected pages unless page content was explicitly supplied.",
        input: message
      }),
      signal: AbortSignal.timeout(45_000)
    });

    const data = await upstream.json();
    if (!upstream.ok) {
      res.writeHead(502).end(JSON.stringify({ error: "AI provider request failed" }));
      return;
    }

    const answer = data.output_text ||
      (data.output || []).flatMap(item => item.content || [])
        .filter(part => part.type === "output_text")
        .map(part => part.text).join("\n");

    if (!answer) {
      res.writeHead(502).end(JSON.stringify({ error: "AI provider returned no answer" }));
      return;
    }
    res.writeHead(200).end(JSON.stringify({ answer }));
  } catch {
    res.writeHead(500).end(JSON.stringify({ error: "Unable to process AI request" }));
  }
});

server.listen(port, "0.0.0.0", () => {
  console.log(`AZKTEK Browser AI listening on ${port}`);
});
