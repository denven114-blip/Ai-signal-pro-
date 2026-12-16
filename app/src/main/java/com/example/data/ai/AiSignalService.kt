package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AppConfig
import com.example.data.model.ConfidenceLevel
import com.example.data.model.MarketSnapshot
import com.example.data.model.NextCandlePrediction
import com.example.data.model.SignalDirection
import com.example.data.model.TechnicalIndicators
import com.example.data.model.VisionAnalysisResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

class AiSignalService {

    private val predictionSchema = Schema.obj(
        properties = mapOf(
            "direction" to Schema.enumeration(
                values = listOf("UP", "DOWN", "WAIT"),
                description = "Next candlestick directional bias or WAIT when signals conflict or lack clarity"
            ),
            "probability" to Schema.integer(
                description = "Estimated directional probability between 40 and 82 percent. Never claim 90 or 100 percent certainty."
            ),
            "confidence" to Schema.enumeration(
                values = listOf("LOW", "MEDIUM", "HIGH"),
                description = "Model signal confluence confidence"
            ),
            "reasons" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 concise technical reasons grounded in the provided live indicators and candles"
            ),
            "riskWarning" to Schema.string(
                description = "Clear probabilistic risk warning noting that market outcomes are uncertain"
            )
        )
    )

    private val visionSchema = Schema.obj(
        properties = mapOf(
            "detectedSymbol" to Schema.string(
                description = "Trading pair or ticker visible on the chart, or Unknown Chart if unreadable"
            ),
            "detectedTimeframe" to Schema.string(
                description = "Chart timeframe visible (e.g. 1m, 5m, 15m, 1h, 4h, 1D), or Unknown"
            ),
            "candlestickDirection" to Schema.enumeration(
                values = listOf("UP", "DOWN", "WAIT"),
                description = "Short-term bias of the visible candlestick structure"
            ),
            "probability" to Schema.integer(
                description = "Estimated probability between 40 and 80 percent based solely on visual chart features"
            ),
            "confidence" to Schema.enumeration(
                values = listOf("LOW", "MEDIUM", "HIGH"),
                description = "Confidence based on chart clarity and pattern confluence"
            ),
            "chartPatterns" to Schema.array(
                items = Schema.string(),
                description = "Candlestick and chart patterns visible (e.g., Bullish Flag, Double Bottom, Engulfing)"
            ),
            "indicatorsDetected" to Schema.array(
                items = Schema.string(),
                description = "Technical indicators visible on the screenshot (e.g., RSI, EMA ribbons, MACD, Bollinger Bands)"
            ),
            "supportLevelsText" to Schema.string(
                description = "Observed visual support zones or price levels"
            ),
            "resistanceLevelsText" to Schema.string(
                description = "Observed visual resistance zones or price levels"
            ),
            "summaryReasons" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 concise observations from the chart image"
            ),
            "riskWarning" to Schema.string(
                description = "Risk notice clarifying that screenshot vision analysis is separate from live feed telemetry and not financial advice"
            )
        )
    )

    private val defaultPrimaryPredictionModel by lazy {
        buildModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            schema = predictionSchema,
            systemPrompt = PREDICTION_SYSTEM_PROMPT
        )
    }

    private val defaultFallbackPredictionModel by lazy {
        buildModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            schema = predictionSchema,
            systemPrompt = PREDICTION_SYSTEM_PROMPT
        )
    }

    private val defaultPrimaryVisionModel by lazy {
        buildModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            schema = visionSchema,
            systemPrompt = VISION_SYSTEM_PROMPT
        )
    }

    private val defaultFallbackVisionModel by lazy {
        buildModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            schema = visionSchema,
            systemPrompt = VISION_SYSTEM_PROMPT
        )
    }

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        systemPrompt: String
    ): GenerativeModel {
        val safeModel = when (modelName) {
            "gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite" -> modelName
            else -> "gemini-4-hydrogen"
        }
        val safeLevel = when (safeModel) {
            "gemini-4-hydrogen", "gemini-3.8-flash" ->
                if (level == ThinkingLevel.MINIMAL) ThinkingLevel.LOW else level
            else -> level
        }
        return Firebase.ai.generativeModel(
            modelName = safeModel,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = safeLevel
                }
            },
            systemInstruction = content { text(systemPrompt) }
        )
    }

    private fun resolvePredictionModels(config: AppConfig): Pair<GenerativeModel, GenerativeModel> {
        val configuredLevel = when (config.thinkingLevel) {
            "MEDIUM" -> ThinkingLevel.MEDIUM
            "MINIMAL" -> ThinkingLevel.MINIMAL
            else -> ThinkingLevel.LOW
        }
        if (config.primaryAiModel == "gemini-4-hydrogen" && configuredLevel == ThinkingLevel.LOW) {
            return defaultPrimaryPredictionModel to defaultFallbackPredictionModel
        }
        val primary = buildModel(config.primaryAiModel, configuredLevel, predictionSchema, PREDICTION_SYSTEM_PROMPT)
        val fallback = defaultFallbackPredictionModel
        return primary to fallback
    }

    private fun resolveVisionModels(config: AppConfig): Pair<GenerativeModel, GenerativeModel> {
        val configuredLevel = when (config.thinkingLevel) {
            "MEDIUM" -> ThinkingLevel.MEDIUM
            "MINIMAL" -> ThinkingLevel.MINIMAL
            else -> ThinkingLevel.LOW
        }
        if (config.primaryAiModel == "gemini-4-hydrogen" && configuredLevel == ThinkingLevel.LOW) {
            return defaultPrimaryVisionModel to defaultFallbackVisionModel
        }
        val primary = buildModel(config.primaryAiModel, configuredLevel, visionSchema, VISION_SYSTEM_PROMPT)
        val fallback = defaultFallbackVisionModel
        return primary to fallback
    }

    suspend fun predictNextCandle(
        snapshot: MarketSnapshot,
        indicators: TechnicalIndicators,
        config: AppConfig
    ): Result<NextCandlePrediction> {
        return try {
            val pair = snapshot.pair
            val recentCandlesText = snapshot.candles.takeLast(15).joinToString("\n") { c ->
                "O=${pair.formatPrice(c.open)} H=${pair.formatPrice(c.high)} L=${pair.formatPrice(c.low)} C=${pair.formatPrice(c.close)} V=${String.format(Locale.US, "%.2f", c.volume)}"
            }
            val prompt = buildString {
                appendLine("LIVE MARKET TELEMETRY")
                appendLine("Pair: ${pair.symbol} (${pair.assetClass.name})")
                appendLine("Timeframe: ${snapshot.timeframe.code}")
                appendLine("Feed Provider: ${snapshot.providerName}")
                appendLine("Latest Close (Entry Reference): ${pair.formatPrice(snapshot.lastPrice)}")
                appendLine("RSI(14): ${String.format(Locale.US, "%.2f", indicators.rsi14)}")
                appendLine(
                    "MACD(12,26,9): line=${String.format(Locale.US, "%.6f", indicators.macdLine)}, " +
                        "signal=${String.format(Locale.US, "%.6f", indicators.macdSignal)}, " +
                        "hist=${String.format(Locale.US, "%.6f", indicators.macdHistogram)}"
                )
                appendLine(
                    "EMAs: EMA9=${pair.formatPrice(indicators.ema9)}, " +
                        "EMA21=${pair.formatPrice(indicators.ema21)}, " +
                        "EMA50=${pair.formatPrice(indicators.ema50)}"
                )
                appendLine(
                    "Bollinger Bands(20,2): Upper=${pair.formatPrice(indicators.bbUpper)}, " +
                        "Mid=${pair.formatPrice(indicators.bbMiddle)}, " +
                        "Lower=${pair.formatPrice(indicators.bbLower)}, " +
                        "Bandwidth=${String.format(Locale.US, "%.3f", indicators.bbBandwidthPct)}%"
                )
                appendLine("ATR(14): ${pair.formatPrice(indicators.atr14)}")
                appendLine("Trend: ${indicators.trend.label}")
                appendLine("Volatility: ${indicators.volatility.label}")
                appendLine("Support Levels: ${indicators.supportLevels.joinToString(", ") { pair.formatPrice(it) }}")
                appendLine("Resistance Levels: ${indicators.resistanceLevels.joinToString(", ") { pair.formatPrice(it) }}")
                appendLine("Candlestick Patterns: ${indicators.candlestickPatterns.joinToString(", ")}")
                appendLine("Last 15 Candles (oldest to newest):")
                appendLine(recentCandlesText)
                appendLine()
                appendLine("Evaluate whether the next ${snapshot.timeframe.code} candle is more likely UP, DOWN, or WAIT.")
            }

            val (primary, fallback) = resolvePredictionModels(config)
            val (jsonString, usedModel) = runWithFallback(
                primary = primary,
                fallback = fallback,
                primaryName = config.primaryAiModel,
                fallbackName = config.fallbackAiModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI model returned an empty response."))
            }

            val json = JSONObject(jsonString)
            val rawDir = json.optString("direction", "WAIT").uppercase(Locale.US)
            val rawProb = json.optInt("probability", 50).coerceIn(35, 84)
            val minThreshold = config.minConfidenceThreshold.toInt().coerceIn(40, 90)

            val direction = when {
                rawDir == "WAIT" -> SignalDirection.WAIT
                rawProb < minThreshold -> SignalDirection.WAIT
                rawDir == "UP" -> SignalDirection.UP
                rawDir == "DOWN" -> SignalDirection.DOWN
                else -> SignalDirection.WAIT
            }

            val finalProb = if (direction == SignalDirection.WAIT) {
                rawProb.coerceIn(35, minOf(54, rawProb))
            } else {
                rawProb.coerceIn(minThreshold, 84)
            }

            val confStr = json.optString("confidence", "LOW").uppercase(Locale.US)
            val confidence = when {
                direction == SignalDirection.WAIT -> ConfidenceLevel.LOW
                confStr == "HIGH" && finalProb >= 70 -> ConfidenceLevel.HIGH
                confStr == "MEDIUM" || finalProb >= 58 -> ConfidenceLevel.MEDIUM
                else -> ConfidenceLevel.LOW
            }

            val reasonsArr = json.optJSONArray("reasons")
            val reasons = buildList {
                if (reasonsArr != null) {
                    for (i in 0 until reasonsArr.length()) {
                        val r = reasonsArr.optString(i).trim()
                        if (r.isNotEmpty()) add(r)
                    }
                }
                if (direction == SignalDirection.WAIT && rawDir != "WAIT" && rawProb < minThreshold) {
                    add("Signal probability ($rawProb%) is below admin threshold ($minThreshold%); held at WAIT.")
                }
            }.ifEmpty {
                listOf("Mixed indicator confluence across RSI, MACD, and EMA structure.")
            }

            val riskWarning = json.optString(
                "riskWarning",
                "Probabilistic market analysis only. Past indicators do not guarantee future candlestick movement."
            ).trim()

            val analyzedAtMs = System.currentTimeMillis()
            val lastCandleEndMs = snapshot.candles.last().timestampMs + snapshot.timeframe.durationMs
            val targetCloseMs = maxOf(lastCandleEndMs, analyzedAtMs + snapshot.timeframe.durationMs)

            Result.success(
                NextCandlePrediction(
                    symbol = pair.symbol,
                    timeframe = snapshot.timeframe.code,
                    direction = direction,
                    probability = finalProb,
                    confidence = confidence,
                    entryPrice = snapshot.lastPrice,
                    analyzedAtMs = analyzedAtMs,
                    targetCloseTimeEpochMs = targetCloseMs,
                    reasons = reasons.take(6),
                    riskWarning = riskWarning,
                    modelUsed = usedModel
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Prediction timed out after fallback", e)
            Result.failure(IllegalStateException("AI prediction timed out. Please retry."))
        } catch (e: Exception) {
            Log.e(TAG, "AI prediction failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeChartImage(
        bitmap: Bitmap,
        sourceType: String,
        config: AppConfig
    ): Result<VisionAnalysisResult> {
        return try {
            val scaledBitmap = scaleBitmapForVision(bitmap, maxDimension = 1280)
            val promptContent = content {
                image(scaledBitmap)
                text(
                    "Analyze this uploaded or captured trading chart image ($sourceType). " +
                        "Identify visible candlestick direction, chart patterns, indicators, support/resistance levels, " +
                        "and provide a probabilistic assessment with a clear risk warning."
                )
            }

            val (primary, fallback) = resolveVisionModels(config)
            val (jsonString, usedModel) = runWithFallback(
                primary = primary,
                fallback = fallback,
                primaryName = config.primaryAiModel,
                fallbackName = config.fallbackAiModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI vision returned an empty response."))
            }

            val json = JSONObject(jsonString)
            val dirStr = json.optString("candlestickDirection", "WAIT").uppercase(Locale.US)
            val direction = SignalDirection.entries.firstOrNull { it.name == dirStr } ?: SignalDirection.WAIT
            val prob = json.optInt("probability", 50).coerceIn(35, 82)
            val confStr = json.optString("confidence", "LOW").uppercase(Locale.US)
            val confidence = ConfidenceLevel.entries.firstOrNull { it.name == confStr } ?: ConfidenceLevel.LOW

            val patterns = json.optJSONArray("chartPatterns")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf(String::isNotEmpty) }
            }.orEmpty().ifEmpty { listOf("No distinct classical pattern confirmed") }

            val indicatorsDetected = json.optJSONArray("indicatorsDetected")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf(String::isNotEmpty) }
            }.orEmpty().ifEmpty { listOf("Price Action / Candlesticks only") }

            val summaryReasons = json.optJSONArray("summaryReasons")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf(String::isNotEmpty) }
            }.orEmpty().ifEmpty { listOf("Visual candlestick structure evaluated from image.") }

            Result.success(
                VisionAnalysisResult(
                    sourceType = sourceType,
                    detectedSymbol = json.optString("detectedSymbol", "Chart Screenshot").ifBlank { "Chart Screenshot" },
                    detectedTimeframe = json.optString("detectedTimeframe", "VISION").ifBlank { "VISION" },
                    candlestickDirection = direction,
                    probability = prob,
                    confidence = confidence,
                    chartPatterns = patterns,
                    indicatorsDetected = indicatorsDetected,
                    supportLevelsText = json.optString("supportLevelsText", "Not clearly labeled on chart"),
                    resistanceLevelsText = json.optString("resistanceLevelsText", "Not clearly labeled on chart"),
                    summaryReasons = summaryReasons,
                    riskWarning = json.optString(
                        "riskWarning",
                        "Screenshot Vision Analysis is based strictly on visual chart pixels, separate from live market telemetry, and carries no accuracy guarantee."
                    ),
                    analyzedAtMs = System.currentTimeMillis(),
                    modelUsed = usedModel
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Vision analysis timed out after fallback", e)
            Result.failure(IllegalStateException("AI vision analysis timed out. Please retry."))
        } catch (e: Exception) {
            Log.e(TAG, "Vision analysis failed", e)
            Result.failure(e)
        }
    }

    private fun scaleBitmapForVision(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = minOf(maxDimension.toFloat() / width, maxDimension.toFloat() / height)
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryName: String,
        fallbackName: String,
        block: suspend (GenerativeModel) -> T
    ): Pair<T, String> {
        try {
            val result = withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
            return result to primaryName
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($primaryName) timed out; failing over to $fallbackName", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ($primaryName) hit transient failure; failing over to $fallbackName", e)
        }
        val fallbackResult = withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
        return fallbackResult to fallbackName
    }

    private companion object {
        const val TAG = "AiSignalService"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L

        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )

        const val PREDICTION_SYSTEM_PROMPT =
            "You are an institutional quantitative technical analyst. Analyze ONLY the provided live OHLCV candles and indicators (RSI, MACD, EMA9/21/50, Bollinger Bands, ATR, Support/Resistance, Candlestick Patterns). Never invent price data. Never claim 90% or 100% certainty. Always return WAIT when indicators conflict or volatility/noise makes direction unclear."

        const val VISION_SYSTEM_PROMPT =
            "You are a computer-vision financial chart analyst. Inspect the provided chart screenshot or screen capture. Report only what is visually observable (candlestick direction, chart patterns, visible indicators, support/resistance zones). Clearly state uncertainty if labels are blurry or cropped, and never guarantee profits."
    }
}
