package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Announcement
import com.example.data.model.AppConfig
import com.example.data.model.MarketPair
import com.example.data.model.NextCandlePrediction
import com.example.data.model.SignalDirection
import com.example.data.model.TechnicalIndicators
import com.example.data.model.Timeframe
import com.example.ui.components.AnnouncementBanner
import com.example.ui.components.BrandLogoMark
import com.example.ui.components.InteractiveTradingChartCard
import com.example.ui.components.SignalDirectionBadge
import com.example.ui.theme.BearRed
import com.example.ui.theme.BullGreen
import com.example.ui.theme.BullGreenDim
import com.example.ui.theme.HyperRed
import com.example.ui.theme.HyperRedDim
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.WarnAmber
import com.example.viewmodel.MarketFeedState
import com.example.viewmodel.PredictionUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MarketDashboardScreen(
    appConfig: AppConfig,
    accentColor: Color,
    announcements: List<Announcement>,
    selectedPair: MarketPair,
    selectedTimeframe: Timeframe,
    marketState: MarketFeedState,
    predictionState: PredictionUiState,
    onSelectPair: (MarketPair) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onRefreshMarket: () -> Unit,
    onGeneratePrediction: () -> Unit
) {
    val activeAnnouncements = remember(announcements) {
        announcements.filter { it.active }
    }
    val enabledTimeframes = remember(appConfig.enabledTimeframes) {
        Timeframe.entries.filter { it.code in appConfig.enabledTimeframes }
            .ifEmpty { listOf(Timeframe.M5) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandLogoMark(
                        logoStyle = appConfig.logoStyle,
                        accentColor = accentColor,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = appConfig.appName,
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )
                        if (appConfig.tagline.isNotBlank()) {
                            Text(
                                text = appConfig.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onRefreshMarket,
                    modifier = Modifier.testTag("refresh_market_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh live market data",
                        tint = PureWhite
                    )
                }
            }
        }

        // Announcements
        items(activeAnnouncements.size, key = { activeAnnouncements[it].id }) { idx ->
            AnnouncementBanner(activeAnnouncements[idx])
        }

        // Market Pair Selector
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MarketPair.entries.forEach { pair ->
                    val selected = pair == selectedPair
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectPair(pair) },
                        label = {
                            Text(
                                text = pair.symbol,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentColor,
                            selectedLabelColor = PureWhite,
                            containerColor = SurfaceDark,
                            labelColor = MutedSlate
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = SurfaceBorder,
                            selectedBorderColor = accentColor
                        ),
                        modifier = Modifier.testTag("pair_${pair.name.lowercase(Locale.US)}")
                    )
                }
            }
        }

        // Timeframe Selector
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                enabledTimeframes.forEach { tf ->
                    val selected = tf == selectedTimeframe
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTimeframe(tf) },
                        label = {
                            Text(
                                text = tf.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SurfaceElevated,
                            selectedLabelColor = PureWhite,
                            containerColor = SurfaceDark,
                            labelColor = MutedSlate
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = SurfaceBorder,
                            selectedBorderColor = accentColor
                        ),
                        modifier = Modifier.testTag("tf_${tf.code}")
                    )
                }
            }
        }

        // Live Market State
        when (marketState) {
            is MarketFeedState.Loading -> {
                item {
                    Surface(
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, SurfaceBorder),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = accentColor)
                            Text(
                                text = "Fetching live ${selectedPair.symbol} (${selectedTimeframe.code}) market candles...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSlate
                            )
                        }
                    }
                }
            }

            is MarketFeedState.Error -> {
                item {
                    Surface(
                        color = HyperRedDim,
                        border = BorderStroke(1.dp, HyperRed),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = "Market data error",
                                    tint = HyperRed
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Live Market Feed Unavailable",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite
                                )
                            }
                            Text(
                                text = marketState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate
                            )
                            Text(
                                text = "AI Signal Pro never fabricates market prices. Prediction is locked until sufficient valid live candles are received.",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarnAmber
                            )
                            Button(
                                onClick = onRefreshMarket,
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = PureWhite)
                            ) {
                                Text("Retry Live Feed")
                            }
                        }
                    }
                }
            }

            is MarketFeedState.Ready -> {
                val snapshot = marketState.snapshot
                val indicators = marketState.indicators
                val pair = snapshot.pair
                val isPositive = snapshot.changePct >= 0.0

                // Live Price Ticker Card
                item {
                    Surface(
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, SurfaceBorder),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${pair.symbol} · ${pair.title}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSlate
                                    )
                                    Text(
                                        text = pair.formatPrice(snapshot.lastPrice),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = PureWhite
                                    )
                                }
                                Surface(
                                    color = if (isPositive) BullGreenDim else HyperRedDim,
                                    border = BorderStroke(1.dp, if (isPositive) BullGreen else BearRed),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "%+.2f%%",
                                            snapshot.changePct
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isPositive) BullGreen else BearRed,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "H: ${pair.formatPrice(snapshot.highPrice)}  L: ${pair.formatPrice(snapshot.lowPrice)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSlate
                                )
                                Text(
                                    text = "LIVE · ${snapshot.providerName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BullGreen
                                )
                            }
                        }
                    }
                }

                // Interactive Candlestick + Technical Indicators Chart
                item {
                    InteractiveTradingChartCard(
                        snapshot = snapshot,
                        indicators = indicators,
                        compactMode = appConfig.compactChartMode,
                        accentColor = accentColor
                    )
                }

                // AI Next-Candle Prediction Panel
                item {
                    AiNextCandleCard(
                        accentColor = accentColor,
                        pair = pair,
                        aiEnabled = appConfig.aiPredictionEnabled,
                        showRiskBanner = appConfig.showRiskBanner,
                        predictionState = predictionState,
                        onGeneratePrediction = onGeneratePrediction
                    )
                }

                // Full Technical Indicators Breakdown
                item {
                    TechnicalIndicatorsGrid(
                        pair = pair,
                        indicators = indicators
                    )
                }
            }
        }
    }
}

@Composable
private fun AiNextCandleCard(
    accentColor: Color,
    pair: MarketPair,
    aiEnabled: Boolean,
    showRiskBanner: Boolean,
    predictionState: PredictionUiState,
    onGeneratePrediction: () -> Unit
) {
    Surface(
        color = SurfaceDark,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "AI Signal",
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "LIVE MARKET AI PREDICTION",
                        style = MaterialTheme.typography.labelLarge,
                        color = PureWhite
                    )
                }
                Surface(
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "NEXT CANDLE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Button(
                onClick = onGeneratePrediction,
                enabled = aiEnabled && predictionState !is PredictionUiState.Analyzing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = PureWhite
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("generate_prediction_button")
            ) {
                if (predictionState is PredictionUiState.Analyzing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = PureWhite,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Running Quantitative AI Analysis...")
                } else {
                    Text(
                        text = if (aiEnabled) "Analyze Next Candle" else "AI Prediction Disabled by Admin",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            AnimatedVisibility(visible = predictionState is PredictionUiState.Ready) {
                if (predictionState is PredictionUiState.Ready) {
                    PredictionResultBody(pair = pair, prediction = predictionState.prediction)
                }
            }

            if (predictionState is PredictionUiState.Error) {
                Surface(
                    color = HyperRedDim,
                    border = BorderStroke(1.dp, HyperRed),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = predictionState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (showRiskBanner) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = WarnAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Probabilistic estimate only — never 90% or 100% guaranteed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate
                    )
                }
            }
        }
    }
}

@Composable
private fun PredictionResultBody(
    pair: MarketPair,
    prediction: NextCandlePrediction
) {
    val timeStr = remember(prediction.analyzedAtMs) {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(prediction.analyzedAtMs))
    }
    val dirColor = when (prediction.direction) {
        SignalDirection.UP -> BullGreen
        SignalDirection.DOWN -> BearRed
        SignalDirection.WAIT -> WarnAmber
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SignalDirectionBadge(direction = prediction.direction)
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${prediction.probability}% Probability",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                Text(
                    text = "Confidence: ${prediction.confidence.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = dirColor
                )
            }
        }

        LinearProgressIndicator(
            progress = { (prediction.probability / 100f).coerceIn(0f, 1f) },
            color = dirColor,
            trackColor = SurfaceElevated,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Entry Ref: ${pair.formatPrice(prediction.entryPrice)}",
                style = MaterialTheme.typography.labelMedium,
                color = PureWhite
            )
            Text(
                text = "Analyzed: $timeStr (${prediction.modelUsed})",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlate
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "TECHNICAL CONFLUENCE REASONS",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlate
            )
            prediction.reasons.forEach { reason ->
                Text(
                    text = "• $reason",
                    style = MaterialTheme.typography.bodySmall,
                    color = PureWhite
                )
            }
        }

        Surface(
            color = SurfaceElevated,
            border = BorderStroke(1.dp, WarnAmber.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Risk Warning: ${prediction.riskWarning}",
                style = MaterialTheme.typography.bodySmall,
                color = WarnAmber,
                modifier = Modifier.padding(10.dp)
            )
        }
    }
}

@Composable
private fun TechnicalIndicatorsGrid(
    pair: MarketPair,
    indicators: TechnicalIndicators
) {
    Surface(
        color = SurfaceDark,
        border = BorderStroke(1.dp, SurfaceBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "TECHNICAL TELEMETRY",
                style = MaterialTheme.typography.labelLarge,
                color = PureWhite
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val rsiLabel = when {
                    indicators.rsi14 >= 70.0 -> "Overbought"
                    indicators.rsi14 <= 30.0 -> "Oversold"
                    else -> "Neutral"
                }
                MetricBox(
                    title = "RSI (14)",
                    value = String.format(Locale.US, "%.2f", indicators.rsi14),
                    subtitle = rsiLabel,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    title = "MACD (12,26,9)",
                    value = String.format(Locale.US, "%.5f", indicators.macdHistogram),
                    subtitle = if (indicators.macdHistogram >= 0) "Bullish Hist" else "Bearish Hist",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricBox(
                    title = "EMA 9 / 21 / 50",
                    value = pair.formatPrice(indicators.ema9),
                    subtitle = "${pair.formatPrice(indicators.ema21)} / ${pair.formatPrice(indicators.ema50)}",
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    title = "BOLLINGER (20,2)",
                    value = String.format(Locale.US, "%.2f%% BW", indicators.bbBandwidthPct),
                    subtitle = "${pair.formatPrice(indicators.bbLower)} – ${pair.formatPrice(indicators.bbUpper)}",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricBox(
                    title = "TREND & VOLATILITY",
                    value = indicators.trend.label,
                    subtitle = "Vol: ${indicators.volatility.label}",
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    title = "SUPPORT / RESIST",
                    value = indicators.supportLevels.firstOrNull()?.let { pair.formatPrice(it) } ?: "—",
                    subtitle = "R: ${indicators.resistanceLevels.firstOrNull()?.let { pair.formatPrice(it) } ?: "—"}",
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                color = SurfaceElevated,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "CANDLESTICK PATTERNS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = indicators.candlestickPatterns.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricBox(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SurfaceElevated,
        border = BorderStroke(1.dp, SurfaceBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlate
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlate
            )
        }
    }
}
