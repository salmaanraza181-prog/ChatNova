const { onRequest } = require("firebase-functions/v2/https");

/**
 * ChatNova GIF Backend Proxy (secures GIPHY_API_KEY on the server).
 * Query params:
 *   action=trending|search|categories
 *   q=<search query>
 *   limit=<1..30>
 *   offset=<0..>
 */
exports.gifProxy = onRequest({ cors: true, secrets: ["GIPHY_API_KEY"] }, async (req, res) => {
  const apiKey = process.env.GIPHY_API_KEY;
  if (!apiKey) {
    res.status(503).json({
      error: "GIPHY_API_KEY is not configured in Firebase Functions secrets.",
      data: []
    });
    return;
  }

  const action = String(req.query.action || "trending").toLowerCase();
  const q = String(req.query.q || "").trim();
  const limit = Math.min(Math.max(parseInt(String(req.query.limit || "24"), 10) || 24, 1), 30);
  const offset = Math.max(parseInt(String(req.query.offset || "0"), 10) || 0, 0);

  let endpoint;
  if (action === "search" && q.length > 0) {
    endpoint = `https://api.giphy.com/v1/gifs/search?api_key=${encodeURIComponent(apiKey)}&q=${encodeURIComponent(q)}&limit=${limit}&offset=${offset}&rating=pg-13`;
  } else if (action === "categories") {
    endpoint = `https://api.giphy.com/v1/gifs/categories?api_key=${encodeURIComponent(apiKey)}`;
  } else {
    endpoint = `https://api.giphy.com/v1/gifs/trending?api_key=${encodeURIComponent(apiKey)}&limit=${limit}&offset=${offset}&rating=pg-13`;
  }

  try {
    const upstream = await fetch(endpoint);
    if (!upstream.ok) {
      res.status(upstream.status).json({ error: `Upstream GIF API error (${upstream.status})`, data: [] });
      return;
    }
    const payload = await upstream.json();
    res.set("Cache-Control", "public, max-age=120");
    res.status(200).json(payload);
  } catch (err) {
    res.status(500).json({ error: err.message || "GIF proxy request failed", data: [] });
  }
});
