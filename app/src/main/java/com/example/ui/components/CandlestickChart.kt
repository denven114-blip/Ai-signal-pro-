package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.data.model.MarketPair
import com.example.data.model.MarketSnapshot
import com.example.data.model.TechnicalIndicators
import com.example.ui.theme.BearRed
import com.example.ui.theme.BollingerGray
import com.example.ui.theme.BullGreen
import com.example.ui.theme.Ema21Gold
import com.example.ui.theme.Ema50Violet
import com.example.ui.theme.Ema9Cyan
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.WarnAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun InteractiveTradingChartCard(
    snapshot: MarketSnapshot,
    indicators: TechnicalIndicators,
    compactMode: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    var showEma by remember { mutableStateOf(true) }
    var showBollinger by remember { mutableStateOf(true) }
    var showLevels by remember { mutableStateOf(true) }
    var showOscillators by remember { mutableStateOf(!compactMode) }
    var selectedCandleIndex by remember { mutableStateOf<Int?>(null) }

    val visibleCount = if (compactMode) 40 else 55
    val totalCount = snapshot.candles.size
    val startIdx = max(0, totalCount - visibleCount)
    val visibleCandles = remember(snapshot) { snapshot.candles.subList(startIdx, totalCount) }
    val ema9Vis = remember(indicators, startIdx) { indicators.ema9Series.subList(startIdx, totalCount) }
    val ema21Vis = remember(indicators, startIdx) { indicators.ema21Series.subList(startIdx, totalCount) }
    val ema50Vis = remember(indicators, startIdx) { indicators.ema50Series.subList(startIdx, totalCount) }
    val bbUpVis = remember(indicators, startIdx) { indicators.bbUpperSeries.subList(startIdx, totalCount) }
    val bbLowVis = remember(indicators, startIdx) { indicators.bbLowerSeries.subList(startIdx, totalCount) }
    val rsiVis = remember(indicators, startIdx) { indicators.rsiSeries.subList(startIdx, totalCount) }
    val macdVis = remember(indicators, startIdx) { indicators.macdSeries.subList(startIdx, totalCount) }
    val macdSigVis = remember(indicators, startIdx) { indicators.macdSignalSeries.subList(startIdx, totalCount) }
    val macdHistVis = remember(indicators, startIdx) { indicators.macdHistogramSeries.subList(startIdx, totalCount) }

    val pair = snapshot.pair
    val inspectedCandle = selectedCandleIndex?.let { idx -> visibleCandles.getOrNull(idx) }

    Surface(
        color = SurfaceDark,
        border = BorderStroke(1.dp, SurfaceBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Overlay toggles row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OverlayToggleChip("EMA", showEma, Ema9Cyan) { showEma = !showEma }
                OverlayToggleChip("BB", showBollinger, BollingerGray) { showBollinger = !showBollinger }
                OverlayToggleChip("S/R", showLevels, WarnAmber) { showLevels = !showLevels }
                OverlayToggleChip("RSI/MACD", showOscillators, accentColor) { showOscillators = !showOscillators }
            }

            if (inspectedCandle != null) {
                val timeStr = remember(inspectedCandle.timestampMs) {
                    SimpleDateFormat("HH:mm", Locale.US).format(Date(inspectedCandle.timestampMs))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "$timeStr  O:${pair.formatPrice(inspectedCandle.open)}  H:${pair.formatPrice(inspectedCandle.high)}  L:${pair.formatPrice(inspectedCandle.low)}  C:${pair.formatPrice(inspectedCandle.close)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Main Candlestick Canvas
            val chartHeight = if (compactMode) 190.dp else 235.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight)
                    .background(ObsidianBlack, RoundedCornerShape(10.dp))
                    .pointerInput(visibleCandles) {
                        detectTapGestures(
                            onTap = { offset ->
                                val idx = ((offset.x / size.width) * visibleCandles.size)
                                    .roundToInt()
                                    .coerceIn(0, visibleCandles.lastIndex)
                                selectedCandleIndex = if (selectedCandleIndex == idx) null else idx
                            }
                        )
                    }
                    .pointerInput(visibleCandles) {
                        detectDragGestures(
                            onDragEnd = { },
                            onDrag = { change, _ ->
                                change.consume()
                                val idx = ((change.position.x / size.width) * visibleCandles.size)
                                    .roundToInt()
                                    .coerceIn(0, visibleCandles.lastIndex)
                                selectedCandleIndex = idx
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.matchParentSize().padding(vertical = 10.dp, horizontal = 6.dp)) {
                    if (visibleCandles.isEmpty()) return@Canvas

                    val allPrices = mutableListOf<Double>()
                    visibleCandles.forEach {
                        allPrices.add(it.high)
                        allPrices.add(it.low)
                    }
                    if (showBollinger) {
                        bbUpVis.filterNotNull().forEach { allPrices.add(it) }
                        bbLowVis.filterNotNull().forEach { allPrices.add(it) }
                    }
                    val rawMin = allPrices.minOrNull() ?: 0.0
                    val rawMax = allPrices.maxOrNull() ?: 1.0
                    val padding = max((rawMax - rawMin) * 0.08, 1e-6)
                    val minP = rawMin - padding
                    val maxP = rawMax + padding
                    val priceRange = max(maxP - minP, 1e-9)

                    fun yForPrice(p: Double): Float {
                        val norm = ((p - minP) / priceRange).toFloat()
                        return size.height * (1f - norm)
                    }

                    // Horizontal subtle grid lines
                    for (g in 1..3) {
                        val gy = size.height * (g / 4f)
                        drawLine(
                            color = SurfaceBorder.copy(alpha = 0.45f),
                            start = Offset(0f, gy),
                            end = Offset(size.width, gy),
                            strokeWidth = 1f
                        )
                    }

                    // Support & Resistance levels
                    if (showLevels) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        indicators.supportLevels.forEach { s ->
                            if (s in minP..maxP) {
                                val sy = yForPrice(s)
                                drawLine(
                                    color = BullGreen.copy(alpha = 0.55f),
                                    start = Offset(0f, sy),
                                    end = Offset(size.width, sy),
                                    strokeWidth = 1.6f,
                                    pathEffect = dash
                                )
                            }
                        }
                        indicators.resistanceLevels.forEach { r ->
                            if (r in minP..maxP) {
                                val ry = yForPrice(r)
                                drawLine(
                                    color = BearRed.copy(alpha = 0.65f),
                                    start = Offset(0f, ry),
                                    end = Offset(size.width, ry),
                                    strokeWidth = 1.6f,
                                    pathEffect = dash
                                )
                            }
                        }
                    }

                    val stepX = size.width / visibleCandles.size.toFloat()
                    val bodyWidth = (stepX * 0.62f).coerceIn(3f, 16f)

                    // Bollinger Bands
                    if (showBollinger) {
                        drawSeriesLine(bbUpVis, stepX, BollingerGray.copy(alpha = 0.6f), 1.5f, ::yForPrice)
                        drawSeriesLine(bbLowVis, stepX, BollingerGray.copy(alpha = 0.6f), 1.5f, ::yForPrice)
                    }

                    // Candlesticks
                    visibleCandles.forEachIndexed { idx, candle ->
                        val cx = idx * stepX + stepX / 2f
                        val candleColor = if (candle.isBullish) BullGreen else BearRed
                        val highY = yForPrice(candle.high)
                        val lowY = yForPrice(candle.low)
                        val openY = yForPrice(candle.open)
                        val closeY = yForPrice(candle.close)

                        drawLine(
                            color = candleColor,
                            start = Offset(cx, highY),
                            end = Offset(cx, lowY),
                            strokeWidth = 2f
                        )

                        val top = minOf(openY, closeY)
                        val bodyH = max(abs(closeY - openY), 2.5f)
                        drawRect(
                            color = candleColor,
                            topLeft = Offset(cx - bodyWidth / 2f, top),
                            size = Size(bodyWidth, bodyH)
                        )
                    }

                    // EMA lines
                    if (showEma) {
                        drawSeriesLine(ema50Vis, stepX, Ema50Violet, 2.2f, ::yForPrice)
                        drawSeriesLine(ema21Vis, stepX, Ema21Gold, 2.2f, ::yForPrice)
                        drawSeriesLine(ema9Vis, stepX, Ema9Cyan, 2.4f, ::yForPrice)
                    }

                    // Selected candle crosshair
                    selectedCandleIndex?.let { selIdx ->
                        if (selIdx in visibleCandles.indices) {
                            val cx = selIdx * stepX + stepX / 2f
                            val cy = yForPrice(visibleCandles[selIdx].close)
                            val crossDash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            drawLine(
                                color = PureWhite.copy(alpha = 0.6f),
                                start = Offset(cx, 0f),
                                end = Offset(cx, size.height),
                                strokeWidth = 1.5f,
                                pathEffect = crossDash
                            )
                            drawLine(
                                color = PureWhite.copy(alpha = 0.6f),
                                start = Offset(0f, cy),
                                end = Offset(size.width, cy),
                                strokeWidth = 1.5f,
                                pathEffect = crossDash
                            )
                        }
                    }
                }

                // Price labels top/bottom right
                Text(
                    text = pair.formatPrice(visibleCandles.maxOf { it.high }),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                )
                Text(
                    text = pair.formatPrice(visibleCandles.minOf { it.low }),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                )
            }

            // Legend row
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("EMA9", style = MaterialTheme.typography.labelSmall, color = Ema9Cyan)
                Text("EMA21", style = MaterialTheme.typography.labelSmall, color = Ema21Gold)
                Text("EMA50", style = MaterialTheme.typography.labelSmall, color = Ema50Violet)
                Text("BB(20,2)", style = MaterialTheme.typography.labelSmall, color = BollingerGray)
                Text("Tap chart to inspect", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
            }

            if (showOscillators) {
                Spacer(modifier = Modifier.height(10.dp))
                // RSI Sub-pane
                Text(
                    text = "RSI(14): ${String.format(Locale.US, "%.1f", indicators.rsi14)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PureWhite
                )
                Spacer(modifier = Modifier.height(4.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .background(ObsidianBlack, RoundedCornerShape(8.dp))
                        .padding(6.dp)
                ) {
                    val y70 = size.height * (1f - 0.70f)
                    val y30 = size.height * (1f - 0.30f)
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    drawLine(BearRed.copy(alpha = 0.5f), Offset(0f, y70), Offset(size.width, y70), 1.2f, pathEffect = dash)
                    drawLine(BullGreen.copy(alpha = 0.5f), Offset(0f, y30), Offset(size.width, y30), 1.2f, pathEffect = dash)
                    val stepX = size.width / max(rsiVis.size, 1).toFloat()
                    drawSeriesLine(rsiVis, stepX, Ema9Cyan, 2.2f) { rsi ->
                        size.height * (1f - (rsi.toFloat().coerceIn(0f, 100f) / 100f))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                // MACD Sub-pane
                Text(
                    text = "MACD(12,26,9): ${String.format(Locale.US, "%.5f", indicators.macdLine)} | Sig: ${String.format(Locale.US, "%.5f", indicators.macdSignal)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PureWhite
                )
                Spacer(modifier = Modifier.height(4.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .background(ObsidianBlack, RoundedCornerShape(8.dp))
                        .padding(6.dp)
                ) {
                    val vals = (macdVis + macdSigVis + macdHistVis).filterNotNull()
                    val maxAbs = max(vals.maxOfOrNull { abs(it) } ?: 0.001, 1e-9)
                    val midY = size.height / 2f
                    drawLine(SurfaceBorder, Offset(0f, midY), Offset(size.width, midY), 1f)
                    val stepX = size.width / max(macdHistVis.size, 1).toFloat()
                    val barW = (stepX * 0.55f).coerceIn(2f, 10f)
                    macdHistVis.forEachIndexed { idx, h ->
                        if (h != null) {
                            val cx = idx * stepX + stepX / 2f
                            val barH = ((abs(h) / maxAbs).toFloat() * (size.height * 0.45f)).coerceAtLeast(1f)
                            val color = if (h >= 0) BullGreen.copy(alpha = 0.7f) else BearRed.copy(alpha = 0.7f)
                            val topY = if (h >= 0) midY - barH else midY
                            drawRect(color, topLeft = Offset(cx - barW / 2f, topY), size = Size(barW, barH))
                        }
                    }
                    fun yMacd(v: Double): Float = midY - ((v / maxAbs).toFloat() * (size.height * 0.45f))
                    drawSeriesLine(macdVis, stepX, Ema9Cyan, 2f, ::yMacd)
                    drawSeriesLine(macdSigVis, stepX, Ema21Gold, 2f, ::yMacd)
                }
            }
        }
    }
}

private fun DrawScope.drawSeriesLine(
    series: List<Double?>,
    stepX: Float,
    color: Color,
    strokeWidth: Float,
    yTransform: (Double) -> Float
) {
    val path = Path()
    var started = false
    series.forEachIndexed { idx, value ->
        if (value != null) {
            val x = idx * stepX + stepX / 2f
            val y = yTransform(value)
            if (!started) {
                path.moveTo(x, y)
                started = true
            } else {
                path.lineTo(x, y)
            }
        }
    }
    if (started) {
        drawPath(path = path, color = color, style = Stroke(width = strokeWidth))
    }
}

@Composable
private fun OverlayToggleChip(
    label: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = color.copy(alpha = 0.2f),
            selectedLabelColor = PureWhite,
            containerColor = SurfaceElevated,
            labelColor = MutedSlate
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = SurfaceBorder,
            selectedBorderColor = color
        )
    )
}
