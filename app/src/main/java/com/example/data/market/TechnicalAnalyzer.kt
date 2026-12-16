package com.example.data.market

import com.example.data.model.Candle
import com.example.data.model.TechnicalIndicators
import com.example.data.model.TrendDirection
import com.example.data.model.VolatilityState
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

object TechnicalAnalyzer {

    const val MIN_CANDLES_REQUIRED = 50

    fun analyze(candles: List<Candle>): TechnicalIndicators {
        require(candles.size >= MIN_CANDLES_REQUIRED) {
            "At least $MIN_CANDLES_REQUIRED candles are required for technical analysis (received ${candles.size})."
        }

        val closes = candles.map { it.close }
        val ema9Series = computeEmaSeries(closes, 9)
        val ema21Series = computeEmaSeries(closes, 21)
        val ema50Series = computeEmaSeries(closes, 50)

        val rsiSeries = computeRsiSeries(closes, 14)
        val (macdSeries, signalSeries, histSeries) = computeMacdSeries(closes)
        val (bbUpperSeries, bbMiddleSeries, bbLowerSeries) = computeBollingerSeries(closes, 20, 2.0)

        val latestClose = closes.last()
        val ema9 = ema9Series.lastOrNull() ?: latestClose
        val ema21 = ema21Series.lastOrNull() ?: latestClose
        val ema50 = ema50Series.lastOrNull() ?: latestClose

        val rsi14 = rsiSeries.lastOrNull() ?: 50.0
        val macdLine = macdSeries.lastOrNull() ?: 0.0
        val macdSignal = signalSeries.lastOrNull() ?: 0.0
        val macdHistogram = histSeries.lastOrNull() ?: 0.0

        val bbUpper = bbUpperSeries.lastOrNull() ?: latestClose
        val bbMiddle = bbMiddleSeries.lastOrNull() ?: latestClose
        val bbLower = bbLowerSeries.lastOrNull() ?: latestClose
        val bbBandwidthPct = if (bbMiddle > 0.0) ((bbUpper - bbLower) / bbMiddle) * 100.0 else 0.0

        val atr14 = computeAtr14(candles)
        val (supports, resistances) = detectSupportResistance(candles)
        val patterns = detectCandlestickPatterns(candles)

        val trend = when {
            ema9 > ema21 && ema21 > ema50 && latestClose >= ema21 -> TrendDirection.BULLISH
            ema9 < ema21 && ema21 < ema50 && latestClose <= ema21 -> TrendDirection.BEARISH
            else -> TrendDirection.RANGING
        }

        val atrPct = if (latestClose > 0.0) (atr14 / latestClose) * 100.0 else 0.0
        val volatility = when {
            bbBandwidthPct < 0.35 && atrPct < 0.08 -> VolatilityState.LOW
            bbBandwidthPct > 1.5 || atrPct > 0.35 -> VolatilityState.HIGH
            else -> VolatilityState.MODERATE
        }

        return TechnicalIndicators(
            rsi14 = rsi14,
            rsiSeries = rsiSeries,
            macdLine = macdLine,
            macdSignal = macdSignal,
            macdHistogram = macdHistogram,
            macdSeries = macdSeries,
            macdSignalSeries = signalSeries,
            macdHistogramSeries = histSeries,
            ema9 = ema9,
            ema21 = ema21,
            ema50 = ema50,
            ema9Series = ema9Series,
            ema21Series = ema21Series,
            ema50Series = ema50Series,
            bbUpper = bbUpper,
            bbMiddle = bbMiddle,
            bbLower = bbLower,
            bbUpperSeries = bbUpperSeries,
            bbLowerSeries = bbLowerSeries,
            bbBandwidthPct = bbBandwidthPct,
            atr14 = atr14,
            supportLevels = supports,
            resistanceLevels = resistances,
            candlestickPatterns = patterns,
            trend = trend,
            volatility = volatility
        )
    }

    fun computeEmaSeries(values: List<Double>, period: Int): List<Double?> {
        if (values.size < period) return List(values.size) { null }
        val result = MutableList<Double?>(values.size) { null }
        val k = 2.0 / (period + 1)
        var ema = values.take(period).average()
        result[period - 1] = ema
        for (i in period until values.size) {
            ema = values[i] * k + ema * (1.0 - k)
            result[i] = ema
        }
        return result
    }

    fun computeRsiSeries(closes: List<Double>, period: Int = 14): List<Double?> {
        if (closes.size <= period) return List(closes.size) { null }
        val result = MutableList<Double?>(closes.size) { null }
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val diff = closes[i] - closes[i - 1]
            if (diff >= 0) gainSum += diff else lossSum += abs(diff)
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        result[period] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))

        for (i in (period + 1) until closes.size) {
            val diff = closes[i] - closes[i - 1]
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) abs(diff) else 0.0
            avgGain = ((avgGain * (period - 1)) + gain) / period
            avgLoss = ((avgLoss * (period - 1)) + loss) / period
            result[i] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        }
        return result
    }

    fun computeMacdSeries(
        closes: List<Double>,
        fast: Int = 12,
        slow: Int = 26,
        signalPeriod: Int = 9
    ): Triple<List<Double?>, List<Double?>, List<Double?>> {
        val emaFast = computeEmaSeries(closes, fast)
        val emaSlow = computeEmaSeries(closes, slow)
        val macdLine = MutableList<Double?>(closes.size) { null }
        val validMacdValues = mutableListOf<Double>()
        val validIndices = mutableListOf<Int>()

        for (i in closes.indices) {
            val f = emaFast[i]
            val s = emaSlow[i]
            if (f != null && s != null) {
                val m = f - s
                macdLine[i] = m
                validMacdValues.add(m)
                validIndices.add(i)
            }
        }

        val signalLine = MutableList<Double?>(closes.size) { null }
        val histLine = MutableList<Double?>(closes.size) { null }
        if (validMacdValues.size >= signalPeriod) {
            val sigEma = computeEmaSeries(validMacdValues, signalPeriod)
            for (idx in sigEma.indices) {
                val sVal = sigEma[idx]
                val originalIndex = validIndices[idx]
                if (sVal != null) {
                    signalLine[originalIndex] = sVal
                    histLine[originalIndex] = (macdLine[originalIndex] ?: 0.0) - sVal
                }
            }
        }
        return Triple(macdLine, signalLine, histLine)
    }

    fun computeBollingerSeries(
        closes: List<Double>,
        period: Int = 20,
        stdMultiplier: Double = 2.0
    ): Triple<List<Double?>, List<Double?>, List<Double?>> {
        val upper = MutableList<Double?>(closes.size) { null }
        val middle = MutableList<Double?>(closes.size) { null }
        val lower = MutableList<Double?>(closes.size) { null }
        if (closes.size < period) return Triple(upper, middle, lower)

        for (i in (period - 1) until closes.size) {
            val window = closes.subList(i - period + 1, i + 1)
            val mean = window.average()
            val variance = window.sumOf { (it - mean) * (it - mean) } / period
            val stdDev = sqrt(variance)
            middle[i] = mean
            upper[i] = mean + stdMultiplier * stdDev
            lower[i] = mean - stdMultiplier * stdDev
        }
        return Triple(upper, middle, lower)
    }

    fun computeAtr14(candles: List<Candle>, period: Int = 14): Double {
        if (candles.size <= period) return 0.0
        val trueRanges = mutableListOf<Double>()
        for (i in 1 until candles.size) {
            val curr = candles[i]
            val prevClose = candles[i - 1].close
            val tr = max(
                curr.high - curr.low,
                max(abs(curr.high - prevClose), abs(curr.low - prevClose))
            )
            trueRanges.add(tr)
        }
        var atr = trueRanges.take(period).average()
        for (i in period until trueRanges.size) {
            atr = ((atr * (period - 1)) + trueRanges[i]) / period
        }
        return atr
    }

    fun detectSupportResistance(candles: List<Candle>): Pair<List<Double>, List<Double>> {
        val recent = candles.takeLast(80)
        if (recent.size < 10) return emptyList<Double>() to emptyList()
        val lastPrice = recent.last().close
        val swingLows = mutableListOf<Double>()
        val swingHighs = mutableListOf<Double>()

        for (i in 2 until recent.size - 2) {
            val c = recent[i]
            if (c.low <= recent[i - 1].low && c.low <= recent[i - 2].low &&
                c.low <= recent[i + 1].low && c.low <= recent[i + 2].low
            ) {
                swingLows.add(c.low)
            }
            if (c.high >= recent[i - 1].high && c.high >= recent[i - 2].high &&
                c.high >= recent[i + 1].high && c.high >= recent[i + 2].high
            ) {
                swingHighs.add(c.high)
            }
        }

        val supports = clusterLevels(swingLows.filter { it <= lastPrice * 1.005 }, lastPrice)
            .sortedDescending()
            .take(2)
            .ifEmpty { listOf(recent.minOf { it.low }) }

        val resistances = clusterLevels(swingHighs.filter { it >= lastPrice * 0.995 }, lastPrice)
            .sorted()
            .take(2)
            .ifEmpty { listOf(recent.maxOf { it.high }) }

        return supports to resistances
    }

    private fun clusterLevels(levels: List<Double>, referencePrice: Double): List<Double> {
        if (levels.isEmpty()) return emptyList()
        val tolerance = max(referencePrice * 0.0015, 1e-6)
        val sorted = levels.sorted()
        val clusters = mutableListOf<MutableList<Double>>()
        for (lvl in sorted) {
            val lastCluster = clusters.lastOrNull()
            if (lastCluster == null || abs(lvl - lastCluster.average()) > tolerance) {
                clusters.add(mutableListOf(lvl))
            } else {
                lastCluster.add(lvl)
            }
        }
        return clusters.map { it.average() }
    }

    fun detectCandlestickPatterns(candles: List<Candle>): List<String> {
        if (candles.size < 3) return emptyList()
        val patterns = mutableListOf<String>()
        val curr = candles.last()
        val prev = candles[candles.size - 2]
        val prev2 = candles[candles.size - 3]

        val body = abs(curr.close - curr.open)
        val range = max(curr.high - curr.low, 1e-9)
        val upperWick = curr.high - max(curr.open, curr.close)
        val lowerWick = minOf(curr.open, curr.close) - curr.low

        val prevBody = abs(prev.close - prev.open)

        // Doji
        if (body <= range * 0.12) {
            patterns.add("Doji (Indecision)")
        }

        // Bullish / Bearish Engulfing
        if (curr.isBullish && !prev.isBullish &&
            curr.open <= prev.close && curr.close >= prev.open && body > prevBody * 1.05
        ) {
            patterns.add("Bullish Engulfing")
        } else if (!curr.isBullish && prev.isBullish &&
            curr.open >= prev.close && curr.close <= prev.open && body > prevBody * 1.05
        ) {
            patterns.add("Bearish Engulfing")
        }

        // Hammer / Shooting Star
        if (body > 0.0 && lowerWick >= body * 2.0 && upperWick <= body * 0.45) {
            patterns.add("Hammer (Bullish Rejection)")
        }
        if (body > 0.0 && upperWick >= body * 2.0 && lowerWick <= body * 0.45) {
            patterns.add("Shooting Star (Bearish Rejection)")
        }

        // Strong Momentum Marubozu
        if (body >= range * 0.78) {
            patterns.add(if (curr.isBullish) "Bullish Momentum Candle" else "Bearish Momentum Candle")
        }

        // Three-candle Morning/Evening Star check
        val prev2Body = abs(prev2.close - prev2.open)
        if (!prev2.isBullish && prevBody <= prev2Body * 0.4 && curr.isBullish && curr.close > (prev2.open + prev2.close) / 2.0) {
            patterns.add("Morning Star Reversal")
        } else if (prev2.isBullish && prevBody <= prev2Body * 0.4 && !curr.isBullish && curr.close < (prev2.open + prev2.close) / 2.0) {
            patterns.add("Evening Star Reversal")
        }

        return if (patterns.isEmpty()) listOf("Neutral Price Action") else patterns.distinct()
    }
}
