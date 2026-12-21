/**
 * OBSIDIAN AI private proxy.
 * Required Cloudflare Worker secrets: OPENAI_API_KEY, APP_ACCESS_TOKEN.
 * Required variable: OPENAI_MODEL (choose a model enabled for your API project).
 */
export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === "GET" && url.pathname === "/health") {
      return json({ ok: true, service: "obsidian-ai-proxy" }, 200);
    }
    if (request.method !== "POST" || url.pathname !== "/v1/chat") {
      return json({ error: "Not found." }, 404);
    }
    const supplied = request.headers.get("Authorization") || "";
    if (!env.APP_ACCESS_TOKEN || !constantTimeEqual(supplied, `Bearer ${env.APP_ACCESS_TOKEN}`)) {
      return json({ error: "Unauthorized." }, 401);
    }
    if (!env.OPENAI_API_KEY || !env.OPENAI_MODEL) {
      return json({ error: "Server is missing OPENAI_API_KEY or OPENAI_MODEL." }, 503);
    }

    let body;
    try { body = await request.json(); }
    catch { return json({ error: "Invalid JSON body." }, 400); }

    if (!Array.isArray(body.messages) || body.messages.length < 1 || body.messages.length > 18) {
      return json({ error: "messages must contain between 1 and 18 items." }, 400);
    }
    const messages = [];
    let totalCharacters = 0;
    for (const item of body.messages) {
      if (!item || !["system", "user", "assistant"].includes(item.role) ||
          typeof item.content !== "string" || item.content.length > 10000) {
        return json({ error: "Invalid message format or message too long." }, 400);
      }
      totalCharacters += item.content.length;
      if (totalCharacters > 48000) {
        return json({ error: "Conversation context is too large. Shorten the conversation and try again." }, 413);
      }
      messages.push({ role: item.role, content: item.content });
    }

    try {
      const upstream = await fetch("https://api.openai.com/v1/responses", {
        method: "POST",
        headers: {
          "Authorization": `Bearer ${env.OPENAI_API_KEY}`,
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          model: env.OPENAI_MODEL,
          input: messages,
          store: false,
          max_output_tokens: 1200
        })
      });
      const payload = await upstream.json().catch(() => ({}));
      if (!upstream.ok) {
        const message = payload?.error?.message || `OpenAI returned HTTP ${upstream.status}.`;
        return json({ error: message }, upstream.status === 429 ? 429 : 502);
      }
      const answer = (payload.output || [])
        .flatMap(item => item.content || [])
        .filter(part => part.type === "output_text")
        .map(part => part.text || "")
        .join("\n")
        .trim();
      if (!answer) return json({ error: "OpenAI returned no text output." }, 502);
      return json({ text: answer, model: payload.model || env.OPENAI_MODEL }, 200);
    } catch {
      return json({ error: "Could not reach OpenAI. Try again." }, 502);
    }
  }
};

function constantTimeEqual(a, b) {
  if (a.length !== b.length) return false;
  let result = 0;
  for (let i = 0; i < a.length; i++) result |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return result === 0;
}

function json(value, status) {
  return new Response(JSON.stringify(value), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" }
  });
}
