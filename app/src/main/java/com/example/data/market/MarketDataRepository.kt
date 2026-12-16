package com.example.data.market

import android.util.Log
import com.example.data.model.AppConfig
import com.example.data.model.AssetClass
import com.example.data.model.Candle
import com.example.data.model.MarketPair
import com.example.data.model.MarketSnapshot
import com.example.data.model.Timeframe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class MarketDataRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchLiveMarket(
        pair: MarketPair,
        timeframe: Timeframe,
        config: AppConfig
    ): Result<MarketSnapshot> = withContext(Dispatchers.IO) {
        try {
            val proxyUrl = config.backendProxyUrl.trim().trimEnd('/')
            if (proxyUrl.isNotEmpty() &&
                ((pair.assetClass == AssetClass.CRYPTO && config.cryptoProvider == "CUSTOM_PROXY") ||
                    (pair.assetClass == AssetClass.FOREX && config.forexProvider == "CUSTOM_PROXY"))
            ) {
                val proxyResult = fetchFromBackendProxy(proxyUrl, pair, timeframe)
                if (proxyResult.isSuccess) return@withContext proxyResult
                Log.w(TAG, "Backend proxy failed, attempting direct feed fallback", proxyResult.exceptionOrNull())
            }

            when (pair.assetClass) {
                AssetClass.CRYPTO -> fetchCryptoMarket(pair, timeframe, config)
                AssetClass.FOREX -> fetchForexMarket(pair, timeframe)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch live market for ${pair.symbol} ${timeframe.code}", e)
            Result.failure(e)
        }
    }

    suspend fun fetchCandleAfterTimestamp(
        pair: MarketPair,
        timeframe: Timeframe,
        targetCloseTimeEpochMs: Long,
        config: AppConfig
    ): Result<Candle?> {
        val marketResult = fetchLiveMarket(pair, timeframe, config)
        return marketResult.map { snapshot ->
            snapshot.candles.firstOrNull { candle ->
                candle.timestampMs + timeframe.durationMs >= targetCloseTimeEpochMs &&
                    candle.timestampMs <= targetCloseTimeEpochMs + timeframe.durationMs
            } ?: snapshot.candles.lastOrNull { candle ->
                candle.timestampMs >= targetCloseTimeEpochMs - timeframe.durationMs
            }
        }
    }

    private fun fetchFromBackendProxy(
        proxyUrl: String,
        pair: MarketPair,
        timeframe: Timeframe
    ): Result<MarketSnapshot> {
        val encodedSymbol = URLEncoder.encode(pair.symbol, "UTF-8")
        val url = "$proxyUrl/api/market/klines?symbol=$encodedSymbol&timeframe=${timeframe.code}&limit=120"
        val body = executeGet(url)
        val root = JSONObject(body)
        val arr = root.getJSONArray("candles")
        val candles = mutableListOf<Candle>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            candles.add(
                Candle(
                    timestampMs = obj.getLong("timestampMs"),
                    open = obj.getDouble("open"),
                    high = obj.getDouble("high"),
                    low = obj.getDouble("low"),
                    close = obj.getDouble("close"),
                    volume = obj.optDouble("volume", 0.0)
                )
            )
        }
        val provider = root.optString("provider", "Custom Backend Proxy")
        return buildSnapshot(pair, timeframe, candles, provider)
    }

    private fun fetchCryptoMarket(
        pair: MarketPair,
        timeframe: Timeframe,
        config: AppConfig
    ): Result<MarketSnapshot> {
        val errors = mutableListOf<String>()

        if (config.cryptoProvider != "KRAKEN") {
            try {
                val binanceResult = fetchBinanceKlines(pair, timeframe)
                if (binanceResult.isSuccess) return binanceResult
                errors.add("Binance: ${binanceResult.exceptionOrNull()?.message}")
            } catch (e: Exception) {
                errors.add("Binance: ${e.message}")
            }
        }

        try {
            val krakenResult = fetchKrakenOhlc(pair, timeframe)
            if (krakenResult.isSuccess) return krakenResult
            errors.add("Kraken: ${krakenResult.exceptionOrNull()?.message}")
        } catch (e: Exception) {
            errors.add("Kraken: ${e.message}")
        }

        try {
            val coinbaseResult = fetchCoinbaseCandles(pair, timeframe)
            if (coinbaseResult.isSuccess) return coinbaseResult
            errors.add("Coinbase: ${coinbaseResult.exceptionOrNull()?.message}")
        } catch (e: Exception) {
            errors.add("Coinbase: ${e.message}")
        }

        return Result.failure(
            IllegalStateException("Live crypto feed unavailable (${errors.joinToString("; ")})")
        )
    }

    private fun fetchBinanceKlines(pair: MarketPair, timeframe: Timeframe): Result<MarketSnapshot> {
        val symbol = pair.binanceSymbol ?: return Result.failure(IllegalArgumentException("No Binance symbol"))
        val url = "https://api.binance.com/api/v3/klines?symbol=$symbol&interval=${timeframe.binanceInterval}&limit=120"
        val body = executeGet(url)
        val arr = JSONArray(body)
        val candles = mutableListOf<Candle>()
        for (i in 0 until arr.length()) {
            val item = arr.getJSONArray(i)
            candles.add(
                Candle(
                    timestampMs = item.getLong(0),
                    open = item.getString(1).toDouble(),
                    high = item.getString(2).toDouble(),
                    low = item.getString(3).toDouble(),
                    close = item.getString(4).toDouble(),
                    volume = item.getString(5).toDouble()
                )
            )
        }
        return buildSnapshot(pair, timeframe, candles, "Binance Spot Live")
    }

    private fun fetchKrakenOhlc(pair: MarketPair, timeframe: Timeframe): Result<MarketSnapshot> {
        val krakenPair = pair.krakenPair ?: return Result.failure(IllegalArgumentException("No Kraken pair"))
        val url = "https://api.kraken.com/0/public/OHLC?pair=$krakenPair&interval=${timeframe.krakenIntervalMin}"
        val body = executeGet(url)
        val root = JSONObject(body)
        val errArr = root.optJSONArray("error")
        if (errArr != null && errArr.length() > 0) {
            return Result.failure(IllegalStateException(errArr.getString(0)))
        }
        val resultObj = root.getJSONObject("result")
        val dataKey = resultObj.keys().asSequence().firstOrNull { it != "last" }
            ?: return Result.failure(IllegalStateException("Kraken returned empty result"))
        val rows = resultObj.getJSONArray(dataKey)
        val candles = mutableListOf<Candle>()
        val startIdx = maxOf(0, rows.length() - 120)
        for (i in startIdx until rows.length()) {
            val row = rows.getJSONArray(i)
            candles.add(
                Candle(
                    timestampMs = row.getLong(0) * 1000L,
                    open = row.getString(1).toDouble(),
                    high = row.getString(2).toDouble(),
                    low = row.getString(3).toDouble(),
                    close = row.getString(4).toDouble(),
                    volume = row.getString(6).toDouble()
                )
            )
        }
        return buildSnapshot(pair, timeframe, candles, "Kraken Public Live")
    }

    private fun fetchCoinbaseCandles(pair: MarketPair, timeframe: Timeframe): Result<MarketSnapshot> {
        val product = pair.coinbaseProduct ?: return Result.failure(IllegalArgumentException("No Coinbase product"))
        val url = "https://api.exchange.coinbase.com/products/$product/candles?granularity=${timeframe.coinbaseGranularitySec}"
        val body = executeGet(url)
        val rows = JSONArray(body)
        val candles = mutableListOf<Candle>()
        val limit = minOf(rows.length(), 120)
        for (i in 0 until limit) {
            val row = rows.getJSONArray(i)
            candles.add(
                Candle(
                    timestampMs = row.getLong(0) * 1000L,
                    low = row.getDouble(1),
                    high = row.getDouble(2),
                    open = row.getDouble(3),
                    close = row.getDouble(4),
                    volume = row.getDouble(5)
                )
            )
        }
        candles.sortBy { it.timestampMs }
        return buildSnapshot(pair, timeframe, candles, "Coinbase Exchange Live")
    }

    private fun fetchForexMarket(pair: MarketPair, timeframe: Timeframe): Result<MarketSnapshot> {
        val tickerCandidates = when (pair) {
            MarketPair.USD_JPY -> listOf("USDJPY=X", "JPY=X")
            else -> listOfNotNull(pair.yahooSymbol)
        }

        val errors = mutableListOf<String>()
        for (ticker in tickerCandidates) {
            try {
                val res = fetchYahooChart(pair, ticker, timeframe)
                if (res.isSuccess) return res
                errors.add("$ticker: ${res.exceptionOrNull()?.message}")
            } catch (e: Exception) {
                errors.add("$ticker: ${e.message}")
            }
        }
        return Result.failure(
            IllegalStateException("Live Forex feed unavailable (${errors.joinToString("; ")})")
        )
    }

    private fun fetchYahooChart(
        pair: MarketPair,
        yahooTicker: String,
        timeframe: Timeframe
    ): Result<MarketSnapshot> {
        val encoded = URLEncoder.encode(yahooTicker, "UTF-8")
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$encoded?interval=${timeframe.yahooInterval}&range=${timeframe.yahooRange}"
        val body = executeGet(url)
        val root = JSONObject(body)
        val chart = root.getJSONObject("chart")
        val errorObj = chart.optJSONObject("error")
        if (errorObj != null) {
            return Result.failure(IllegalStateException(errorObj.optString("description", "Yahoo error")))
        }
        val resultArr = chart.optJSONArray("result")
            ?: return Result.failure(IllegalStateException("Empty chart result"))
        if (resultArr.length() == 0) {
            return Result.failure(IllegalStateException("No Forex bars returned"))
        }

        val item = resultArr.getJSONObject(0)
        val timestamps = item.optJSONArray("timestamp")
            ?: return Result.failure(IllegalStateException("Missing timestamps (market may be closed)"))
        val quote = item.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0)
        val opens = quote.getJSONArray("open")
        val highs = quote.getJSONArray("high")
        val lows = quote.getJSONArray("low")
        val closes = quote.getJSONArray("close")
        val volumes = quote.optJSONArray("volume")

        val candles = mutableListOf<Candle>()
        for (i in 0 until timestamps.length()) {
            if (opens.isNull(i) || highs.isNull(i) || lows.isNull(i) || closes.isNull(i)) continue
            val o = opens.optDouble(i, Double.NaN)
            val h = highs.optDouble(i, Double.NaN)
            val l = lows.optDouble(i, Double.NaN)
            val c = closes.optDouble(i, Double.NaN)
            if (o.isNaN() || h.isNaN() || l.isNaN() || c.isNaN() || o <= 0.0 || c <= 0.0) continue
            val v = if (volumes != null && !volumes.isNull(i)) volumes.optDouble(i, 0.0) else 0.0
            candles.add(
                Candle(
                    timestampMs = timestamps.getLong(i) * 1000L,
                    open = o,
                    high = h,
                    low = l,
                    close = c,
                    volume = v
                )
            )
        }
        val trimmed = candles.takeLast(120)
        return buildSnapshot(pair, timeframe, trimmed, "Yahoo Finance Forex Live")
    }

    private fun buildSnapshot(
        pair: MarketPair,
        timeframe: Timeframe,
        rawCandles: List<Candle>,
        providerName: String
    ): Result<MarketSnapshot> {
        val sorted = rawCandles
            .filter { it.open > 0.0 && it.high >= it.low && it.close > 0.0 }
            .distinctBy { it.timestampMs }
            .sortedBy { it.timestampMs }

        if (sorted.size < TechnicalAnalyzer.MIN_CANDLES_REQUIRED) {
            return Result.failure(
                IllegalStateException(
                    "Insufficient live market candles (${sorted.size}/${TechnicalAnalyzer.MIN_CANDLES_REQUIRED} required) from $providerName."
                )
            )
        }

        val firstOpen = sorted.first().open
        val lastClose = sorted.last().close
        val changePct = if (firstOpen > 0.0) ((lastClose - firstOpen) / firstOpen) * 100.0 else 0.0
        val highPrice = sorted.maxOf { it.high }
        val lowPrice = sorted.minOf { it.low }

        return Result.success(
            MarketSnapshot(
                pair = pair,
                timeframe = timeframe,
                candles = sorted,
                lastPrice = lastClose,
                changePct = changePct,
                highPrice = highPrice,
                lowPrice = lowPrice,
                providerName = providerName,
                fetchedAtMs = System.currentTimeMillis()
            )
        )
    }

    private fun executeGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) AISignalPro/1.0")
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} from market feed")
            }
            return body
        }
    }

    private companion object {
        const val TAG = "MarketDataRepository"
    }
}
