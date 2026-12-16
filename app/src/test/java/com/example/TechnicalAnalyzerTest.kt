package com.example

import com.example.data.market.TechnicalAnalyzer
import com.example.data.model.Candle
import com.example.data.model.PredictionRecord
import com.example.data.model.computeAccuracySummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TechnicalAnalyzerTest {

    @Test
    fun analyze_computesIndicatorsWhenSufficientCandlesProvided() {
        val candles = (0 until 70).map { i ->
            val base = 100.0 + i * 0.4
            Candle(
                timestampMs = 1_700_000_000_000L + i * 60_000L,
                open = base - 0.1,
                high = base + 0.6,
                low = base - 0.5,
                close = base + 0.3,
                volume = 1200.0 + i
            )
        }
        val indicators = TechnicalAnalyzer.analyze(candles)
        assertTrue(indicators.rsi14 in 0.0..100.0)
        assertTrue(indicators.ema9 > indicators.ema21)
        assertTrue(indicators.ema21 > indicators.ema50)
        assertTrue(indicators.bbUpper > indicators.bbLower)
        assertTrue(indicators.supportLevels.isNotEmpty())
        assertTrue(indicators.resistanceLevels.isNotEmpty())
    }

    @Test
    fun computeAccuracySummary_countsOnlyCompletedDirectionalLivePredictions() {
        val records = listOf(
            PredictionRecord(
                id = "1",
                symbol = "BTC/USDT",
                timeframe = "5m",
                sourceType = "LIVE_MARKET",
                direction = "UP",
                status = "COMPLETED",
                outcomeCorrect = true
            ),
            PredictionRecord(
                id = "2",
                symbol = "BTC/USDT",
                timeframe = "5m",
                sourceType = "LIVE_MARKET",
                direction = "DOWN",
                status = "COMPLETED",
                outcomeCorrect = false
            ),
            PredictionRecord(
                id = "3",
                symbol = "EUR/USD",
                timeframe = "1h",
                sourceType = "LIVE_MARKET",
                direction = "UP",
                status = "PENDING",
                outcomeCorrect = false
            ),
            PredictionRecord(
                id = "4",
                symbol = "EUR/USD",
                timeframe = "VISION",
                sourceType = "SCREENSHOT_VISION",
                direction = "UP",
                status = "VISION_ONLY",
                outcomeCorrect = false
            )
        )
        val summary = computeAccuracySummary(records)
        assertEquals(2, summary.totalCompleted)
        assertEquals(1, summary.totalCorrect)
        assertEquals(1, summary.pendingCount)
        assertEquals(50.0, summary.overallAccuracyPct, 0.01)
        assertEquals(1, summary.byMarket.size)
        assertEquals("BTC/USDT", summary.byMarket.first().label)
    }
}
