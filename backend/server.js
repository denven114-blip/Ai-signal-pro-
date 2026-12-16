const express = require("express");

const app = express();
const PORT = process.env.PORT || 8080;
const TWELVE_DATA_API_KEY = process.env.TWELVE_DATA_API_KEY || "";

const ALLOWED_SYMBOLS = new Set(["EUR/USD", "GBP/USD", "USD/JPY", "BTC/USDT", "ETH/USDT"]);
const ALLOWED_TIMEFRAMES = {
  "1m": { binance: "1m", twelve: "1min" },
  "5m": { binance: "5m", twelve: "5min" },
  "15m": { binance: "15m", twelve: "15min" },
  "1h": { binance: "1h", twelve: "1h" },
};

app.get("/health", (_req, res) => {
  res.json({ status: "ok", service: "ai-signal-pro-backend" });
});

app.get("/api/market/klines", async (req, res) => {
  try {
    const symbol = String(req.query.symbol || "");
    const timeframe = String(req.query.timeframe || "5m");
    const limit = Math.min(Math.max(parseInt(req.query.limit || "120", 10), 50), 200);

    if (!ALLOWED_SYMBOLS.has(symbol)) {
      return res.status(400).json({ error: "Unsupported symbol" });
    }
    const tfMap = ALLOWED_TIMEFRAMES[timeframe];
    if (!tfMap) {
      return res.status(400).json({ error: "Unsupported timeframe" });
    }

    if (symbol.endsWith("/USDT")) {
      const binanceSym = symbol.replace("/", "");
      const url = `https://api.binance.com/api/v3/klines?symbol=${binanceSym}&interval=${tfMap.binance}&limit=${limit}`;
      const resp = await fetch(url);
      if (!resp.ok) {
        return res.status(502).json({ error: `Upstream Binance HTTP ${resp.status}` });
      }
      const rows = await resp.json();
      const candles = rows.map((r) => ({
        timestampMs: Number(r[0]),
        open: parseFloat(r[1]),
        high: parseFloat(r[2]),
        low: parseFloat(r[3]),
        close: parseFloat(r[4]),
        volume: parseFloat(r[5]),
      }));
      return res.json({ symbol, timeframe, provider: "Backend Proxy (Binance)", candles });
    }

    if (!TWELVE_DATA_API_KEY) {
      return res.status(503).json({
        error: "TWELVE_DATA_API_KEY is not configured on backend server.",
      });
    }

    const url = `https://api.twelvedata.com/time_series?symbol=${encodeURIComponent(
      symbol
    )}&interval=${tfMap.twelve}&outputsize=${limit}&apikey=${encodeURIComponent(TWELVE_DATA_API_KEY)}`;
    const resp = await fetch(url);
    if (!resp.ok) {
      return res.status(502).json({ error: `Upstream TwelveData HTTP ${resp.status}` });
    }
    const payload = await resp.json();
    if (payload.status === "error" || !Array.isArray(payload.values)) {
      return res.status(502).json({ error: payload.message || "TwelveData error" });
    }
    const candles = payload.values
      .map((v) => ({
        timestampMs: Date.parse(v.datetime + "Z"),
        open: parseFloat(v.open),
        high: parseFloat(v.high),
        low: parseFloat(v.low),
        close: parseFloat(v.close),
        volume: parseFloat(v.volume || "0"),
      }))
      .reverse();

    return res.json({ symbol, timeframe, provider: "Backend Proxy (TwelveData)", candles });
  } catch (err) {
    return res.status(500).json({ error: err.message || "Internal proxy error" });
  }
});

app.listen(PORT, () => {
  console.log(`AI Signal Pro backend proxy listening on port ${PORT}`);
});
