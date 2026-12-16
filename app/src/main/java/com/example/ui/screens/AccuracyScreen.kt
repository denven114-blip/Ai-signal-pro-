package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import com.example.data.model.AccuracyBucket
import com.example.data.model.AccuracySummary
import com.example.data.model.MarketPair
import com.example.data.model.PredictionRecord
import com.example.ui.theme.BearRed
import com.example.ui.theme.BullGreen
import com.example.ui.theme.BullGreenDim
import com.example.ui.theme.Ema9Cyan
import com.example.ui.theme.HyperRedDim
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.WarnAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AccuracyScreen(
    accentColor: Color,
    summary: AccuracySummary,
    predictions: List<PredictionRecord>,
    isVerifying: Boolean,
    onVerifyPending: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Verified Prediction Accuracy",
                style = MaterialTheme.typography.headlineMedium,
                color = PureWhite
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Calculated strictly from completed live-market predictions verified against actual candle closes.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )
        }

        // Overall KPI Card
        item {
            Surface(
                color = SurfaceDark,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(16.dp),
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
                        Column {
                            Text(
                                text = "MEASURED ACCURACY",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSlate
                            )
                            Text(
                                text = if (summary.totalCompleted > 0) {
                                    String.format(Locale.US, "%.1f%%", summary.overallAccuracyPct)
                                } else {
                                    "No Data Yet"
                                },
                                style = MaterialTheme.typography.displaySmall,
                                color = PureWhite
                            )
                        }
                        Surface(
                            color = SurfaceElevated,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = "Sample Size: ${summary.totalCompleted}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PureWhite
                                )
                                Text(
                                    text = "${summary.totalCorrect} Correct · ${summary.pendingCount} Pending",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSlate
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onVerifyPending,
                        enabled = !isVerifying,
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = PureWhite),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("verify_outcomes_button")
                    ) {
                        if (isVerifying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = PureWhite,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Verifying Against Live Candles...")
                        } else {
                            Icon(Icons.Filled.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Verify Pending Outcomes (${summary.pendingCount})")
                        }
                    }
                }
            }
        }

        // Breakdown by Market Pair
        if (summary.byMarket.isNotEmpty()) {
            item {
                BucketBreakdownCard(
                    title = "ACCURACY BY MARKET",
                    buckets = summary.byMarket
                )
            }
        }

        // Breakdown by Timeframe
        if (summary.byTimeframe.isNotEmpty()) {
            item {
                BucketBreakdownCard(
                    title = "ACCURACY BY TIMEFRAME",
                    buckets = summary.byTimeframe
                )
            }
        }

        // History Header
        item {
            Text(
                text = "SIGNAL & OUTCOME LOG (${predictions.size})",
                style = MaterialTheme.typography.labelLarge,
                color = PureWhite
            )
        }

        if (predictions.isEmpty()) {
            item {
                Surface(
                    color = SurfaceDark,
                    border = BorderStroke(1.dp, SurfaceBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Analytics,
                            contentDescription = null,
                            tint = MutedSlate,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "No Predictions Recorded Yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                        Text(
                            text = "Run an AI Next-Candle analysis on the Market tab to begin tracking real outcomes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }
                }
            }
        } else {
            items(predictions, key = { it.id.ifBlank { "${it.symbol}_${it.targetCloseTimeEpochMs}_${it.hashCode()}" } }) { item ->
                PredictionHistoryCard(record = item)
            }
        }
    }
}

@Composable
fun BucketBreakdownCard(
    title: String,
    buckets: List<AccuracyBucket>
) {
    Surface(
        color = SurfaceDark,
        border = BorderStroke(1.dp, SurfaceBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = PureWhite
            )
            buckets.forEach { bucket ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${bucket.label} (n=${bucket.totalCompleted})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.1f%% (%d/%d)",
                                bucket.accuracyPct,
                                bucket.correctCount,
                                bucket.totalCompleted
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (bucket.accuracyPct >= 50.0) BullGreen else WarnAmber
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (bucket.accuracyPct / 100.0).toFloat().coerceIn(0f, 1f) },
                        color = if (bucket.accuracyPct >= 50.0) BullGreen else BearRed,
                        trackColor = SurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        }
    }
}

@Composable
fun PredictionHistoryCard(record: PredictionRecord) {
    val pair = remember(record.symbol) { MarketPair.fromSymbol(record.symbol) }
    val dateStr = remember(record.createdAt) {
        val millis = record.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(millis))
    }

    val (badgeBg, badgeTextColor, badgeLabel) = when (record.status) {
        "COMPLETED" -> if (record.outcomeCorrect) {
            Triple(BullGreenDim, BullGreen, "CORRECT")
        } else {
            Triple(HyperRedDim, BearRed, "INCORRECT")
        }
        "VISION_ONLY" -> Triple(Ema9Cyan.copy(alpha = 0.18f), Ema9Cyan, "VISION / WAIT")
        else -> Triple(WarnAmber.copy(alpha = 0.18f), WarnAmber, "PENDING")
    }

    Surface(
        color = SurfaceDark,
        border = BorderStroke(1.dp, SurfaceBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${record.symbol} · ${record.timeframe}",
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = record.direction,
                        style = MaterialTheme.typography.labelMedium,
                        color = when (record.direction) {
                            "UP" -> BullGreen
                            "DOWN" -> BearRed
                            else -> WarnAmber
                        }
                    )
                }
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (record.status == "COMPLETED") Icons.Filled.CheckCircle else Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = badgeTextColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeTextColor
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (record.entryPrice > 0.0) {
                        "Entry: ${pair.formatPrice(record.entryPrice)} (${record.probability}%)"
                    } else {
                        "Source: ${record.sourceType} (${record.probability}%)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate
                )
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate
                )
            }

            if (record.status == "COMPLETED") {
                Text(
                    text = "Actual Outcome: ${record.actualOutcome} @ ${pair.formatPrice(record.actualClosePrice)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PureWhite
                )
            }
        }
    }
}
