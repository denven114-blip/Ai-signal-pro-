package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale

enum class AssetClass { FOREX, CRYPTO }

enum class MarketPair(
    val symbol: String,
    val title: String,
    val assetClass: AssetClass,
    val decimals: Int,
    val binanceSymbol: String?,
    val krakenPair: String?,
    val coinbaseProduct: String?,
    val yahooSymbol: String?
) {
    EUR_USD("EUR/USD", "Euro / US Dollar", AssetClass.FOREX, 5, null, null, null, "EURUSD=X"),
    GBP_USD("GBP/USD", "British Pound / USD", AssetClass.FOREX, 5, null, null, null, "GBPUSD=X"),
    USD_JPY("USD/JPY", "US Dollar / Japanese Yen", AssetClass.FOREX, 3, null, null, null, "JPY=X"),
    BTC_USDT("BTC/USDT", "Bitcoin / Tether", AssetClass.CRYPTO, 2, "BTCUSDT", "XBTUSDT", "BTC-USD", "BTC-USD"),
    ETH_USDT("ETH/USDT", "Ethereum / Tether", AssetClass.CRYPTO, 2, "ETHUSDT", "ETHUSDT", "ETH-USD", "ETH-USD");

    fun formatPrice(price: Double): String {
        return String.format(Locale.US, "%.${decimals}f", price)
    }

    companion object {
        fun fromSymbol(symbol: String): MarketPair =
            entries.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) } ?: BTC_USDT
    }
}

enum class Timeframe(
    val code: String,
    val label: String,
    val durationMs: Long,
    val binanceInterval: String,
    val krakenIntervalMin: Int,
    val coinbaseGranularitySec: Int,
    val yahooInterval: String,
    val yahooRange: String
) {
    M1("1m", "1 Min", 60_000L, "1m", 1, 60, "1m", "1d"),
    M5("5m", "5 Min", 300_000L, "5m", 5, 300, "5m", "5d"),
    M15("15m", "15 Min", 900_000L, "15m", 15, 900, "15m", "5d"),
    H1("1h", "1 Hour", 3_600_000L, "1h", 60, 3600, "60m", "1mo");

    companion object {
        fun fromCode(code: String): Timeframe =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: M5
    }
}

data class Candle(
    val timestampMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double
) {
    val isBullish: Boolean get() = close >= open
}

data class MarketSnapshot(
    val pair: MarketPair,
    val timeframe: Timeframe,
    val candles: List<Candle>,
    val lastPrice: Double,
    val changePct: Double,
    val highPrice: Double,
    val lowPrice: Double,
    val providerName: String,
    val fetchedAtMs: Long
)

enum class TrendDirection(val label: String) {
    BULLISH("Bullish Uptrend"),
    BEARISH("Bearish Downtrend"),
    RANGING("Sideways Consolidation")
}

enum class VolatilityState(val label: String) {
    LOW("Low / Squeeze"),
    MODERATE("Moderate"),
    HIGH("High / Expansion")
}

data class TechnicalIndicators(
    val rsi14: Double,
    val rsiSeries: List<Double?>,
    val macdLine: Double,
    val macdSignal: Double,
    val macdHistogram: Double,
    val macdSeries: List<Double?>,
    val macdSignalSeries: List<Double?>,
    val macdHistogramSeries: List<Double?>,
    val ema9: Double,
    val ema21: Double,
    val ema50: Double,
    val ema9Series: List<Double?>,
    val ema21Series: List<Double?>,
    val ema50Series: List<Double?>,
    val bbUpper: Double,
    val bbMiddle: Double,
    val bbLower: Double,
    val bbUpperSeries: List<Double?>,
    val bbLowerSeries: List<Double?>,
    val bbBandwidthPct: Double,
    val atr14: Double,
    val supportLevels: List<Double>,
    val resistanceLevels: List<Double>,
    val candlestickPatterns: List<String>,
    val trend: TrendDirection,
    val volatility: VolatilityState
)

enum class SignalDirection(val label: String) {
    UP("UP"),
    DOWN("DOWN"),
    WAIT("WAIT")
}

enum class ConfidenceLevel(val label: String) {
    LOW("LOW"),
    MEDIUM("MEDIUM"),
    HIGH("HIGH")
}

data class NextCandlePrediction(
    val symbol: String,
    val timeframe: String,
    val direction: SignalDirection,
    val probability: Int,
    val confidence: ConfidenceLevel,
    val entryPrice: Double,
    val analyzedAtMs: Long,
    val targetCloseTimeEpochMs: Long,
    val reasons: List<String>,
    val riskWarning: String,
    val modelUsed: String
)

data class VisionAnalysisResult(
    val sourceType: String,
    val detectedSymbol: String,
    val detectedTimeframe: String,
    val candlestickDirection: SignalDirection,
    val probability: Int,
    val confidence: ConfidenceLevel,
    val chartPatterns: List<String>,
    val indicatorsDetected: List<String>,
    val supportLevelsText: String,
    val resistanceLevelsText: String,
    val summaryReasons: List<String>,
    val riskWarning: String,
    val analyzedAtMs: Long,
    val modelUsed: String
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val role: String = "user",
    val tier: String = "FREE",
    val blocked: Boolean = false,
    val dailySignalsUsed: Long = 0L,
    val lastSignalDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isOwnerRole: Boolean get() = role == "owner"
    val isPremiumTier: Boolean get() = tier == "PREMIUM" || role == "owner"
}

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "",
    val appName: String = "AI Signal Pro",
    val tagline: String = "Neural Candlestick & Market Telemetry",
    val logoStyle: String = "PULSE_CANDLE",
    val accentColorHex: String = "#ED171F",
    val compactChartMode: Boolean = false,
    val showRiskBanner: Boolean = true,
    val liveMarketEnabled: Boolean = true,
    val aiPredictionEnabled: Boolean = true,
    val screenAnalyzerEnabled: Boolean = true,
    val screenCaptureEnabled: Boolean = true,
    val accuracyTrackingEnabled: Boolean = true,
    val cryptoProvider: String = "BINANCE_WITH_KRAKEN_FALLBACK",
    val forexProvider: String = "YAHOO_FINANCE",
    val backendProxyUrl: String = "",
    val refreshIntervalSec: Long = 15L,
    val primaryAiModel: String = "gemini-4-hydrogen",
    val fallbackAiModel: String = "gemini-3.5-flash-lite",
    val thinkingLevel: String = "LOW",
    val minConfidenceThreshold: Long = 55L,
    val enabledTimeframes: List<String> = listOf("1m", "5m", "15m", "1h"),
    val freeDailySignalLimit: Long = 15L,
    val premiumRequiredForVision: Boolean = false,
    val shareUrl: String = "https://ais-pre-5sjl2a2ihbf56ar2zipxqu-1034516257718.asia-southeast1.run.app",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val severity: String = "INFO",
    val active: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PredictionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val symbol: String = "",
    val timeframe: String = "",
    val sourceType: String = "LIVE_MARKET",
    val direction: String = "WAIT",
    val probability: Long = 0L,
    val confidence: String = "LOW",
    val entryPrice: Double = 0.0,
    val reasons: List<String> = emptyList(),
    val riskWarning: String = "",
    val status: String = "PENDING",
    val actualOutcome: String = "PENDING",
    val actualClosePrice: Double = 0.0,
    val outcomeCorrect: Boolean = false,
    val targetCloseTimeEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AccuracyBucket(
    val label: String,
    val totalCompleted: Int,
    val correctCount: Int,
    val accuracyPct: Double
)

data class AccuracySummary(
    val totalCompleted: Int,
    val totalCorrect: Int,
    val pendingCount: Int,
    val waitSignalsCount: Int,
    val overallAccuracyPct: Double,
    val byMarket: List<AccuracyBucket>,
    val byTimeframe: List<AccuracyBucket>
)

fun computeAccuracySummary(records: List<PredictionRecord>): AccuracySummary {
    val directionalLive = records.filter {
        it.sourceType == "LIVE_MARKET" && (it.direction == "UP" || it.direction == "DOWN")
    }
    val completed = directionalLive.filter { it.status == "COMPLETED" }
    val pending = directionalLive.count { it.status == "PENDING" }
    val waitCount = records.count { it.sourceType == "LIVE_MARKET" && it.direction == "WAIT" }
    val correct = completed.count { it.outcomeCorrect }
    val overallPct = if (completed.isNotEmpty()) (correct * 100.0) / completed.size else 0.0

    val byMarket = completed.groupBy { it.symbol }
        .entries
        .sortedBy { it.key }
        .map { (symbol, list) ->
            val wins = list.count { it.outcomeCorrect }
            AccuracyBucket(
                label = symbol,
                totalCompleted = list.size,
                correctCount = wins,
                accuracyPct = (wins * 100.0) / list.size
            )
        }

    val byTimeframe = completed.groupBy { it.timeframe }
        .entries
        .sortedBy { Timeframe.fromCode(it.key).durationMs }
        .map { (tf, list) ->
            val wins = list.count { it.outcomeCorrect }
            AccuracyBucket(
                label = tf,
                totalCompleted = list.size,
                correctCount = wins,
                accuracyPct = (wins * 100.0) / list.size
            )
        }

    return AccuracySummary(
        totalCompleted = completed.size,
        totalCorrect = correct,
        pendingCount = pending,
        waitSignalsCount = waitCount,
        overallAccuracyPct = overallPct,
        byMarket = byMarket,
        byTimeframe = byTimeframe
    )
}
