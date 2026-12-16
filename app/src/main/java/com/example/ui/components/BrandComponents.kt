package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Announcement
import com.example.data.model.SignalDirection
import com.example.ui.theme.BullGreen
import com.example.ui.theme.BullGreenDim
import com.example.ui.theme.HyperRed
import com.example.ui.theme.HyperRedDim
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.WarnAmber
import com.example.ui.theme.WarnAmberDim
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BrandLogoMark(
    logoStyle: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (logoStyle) {
            "QUANT_HEX" -> {
                val path = Path()
                val cx = w / 2f
                val cy = h / 2f
                val r = minOf(w, h) * 0.42f
                for (i in 0 until 6) {
                    val angle = Math.toRadians((60 * i - 30).toDouble())
                    val px = cx + (r * cos(angle)).toFloat()
                    val py = cy + (r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, color = accentColor, style = Stroke(width = w * 0.1f))
                drawLine(
                    color = PureWhite,
                    start = Offset(w * 0.30f, h * 0.62f),
                    end = Offset(w * 0.70f, h * 0.38f),
                    strokeWidth = w * 0.1f,
                    cap = StrokeCap.Round
                )
            }
            "RADAR_GRID" -> {
                val r1 = minOf(w, h) * 0.42f
                val r2 = minOf(w, h) * 0.24f
                drawCircle(accentColor, radius = r1, style = Stroke(width = w * 0.08f))
                drawCircle(PureWhite.copy(alpha = 0.7f), radius = r2, style = Stroke(width = w * 0.06f))
                drawCircle(accentColor, radius = w * 0.09f)
            }
            else -> {
                // PULSE_CANDLE
                drawLine(
                    color = accentColor,
                    start = Offset(w * 0.68f, h * 0.14f),
                    end = Offset(w * 0.68f, h * 0.86f),
                    strokeWidth = w * 0.08f,
                    cap = StrokeCap.Round
                )
                drawRect(
                    color = accentColor,
                    topLeft = Offset(w * 0.56f, h * 0.28f),
                    size = Size(w * 0.24f, h * 0.44f)
                )
                val pulse = Path().apply {
                    moveTo(w * 0.10f, h * 0.62f)
                    lineTo(w * 0.28f, h * 0.62f)
                    lineTo(w * 0.38f, h * 0.34f)
                    lineTo(w * 0.48f, h * 0.72f)
                    lineTo(w * 0.88f, h * 0.24f)
                }
                drawPath(
                    path = pulse,
                    color = PureWhite,
                    style = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
                )
            }
        }
    }
}

@Composable
fun SignalDirectionBadge(
    direction: SignalDirection,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon, text) = when (direction) {
        SignalDirection.UP -> Quadruple(
            BullGreenDim,
            BullGreen,
            Icons.AutoMirrored.Filled.TrendingUp,
            "UP · BULLISH"
        )
        SignalDirection.DOWN -> Quadruple(
            HyperRedDim,
            HyperRed,
            Icons.AutoMirrored.Filled.TrendingDown,
            "DOWN · BEARISH"
        )
        SignalDirection.WAIT -> Quadruple(
            WarnAmberDim,
            WarnAmber,
            Icons.Filled.PauseCircle,
            "WAIT · NO CLEAR EDGE"
        )
    }
    Surface(
        color = bg,
        border = BorderStroke(1.dp, fg),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun AnnouncementBanner(announcement: Announcement) {
    val (tint, icon) = when (announcement.severity) {
        "ALERT" -> HyperRed to Icons.Filled.Warning
        "WARNING" -> WarnAmber to Icons.Filled.Warning
        else -> Color(0xFF38BDF8) to Icons.Filled.Campaign
    }
    Surface(
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = announcement.severity,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = announcement.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = PureWhite
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = announcement.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
            }
        }
    }
}

@Composable
fun BlockedAccountScreen(
    email: String,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = SurfaceDark,
            border = BorderStroke(1.dp, HyperRed),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Block,
                    contentDescription = "Account Suspended",
                    tint = HyperRed,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Account Suspended",
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite
                )
                Text(
                    text = "Access for $email has been disabled by the platform administrator.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSlate
                )
                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(containerColor = HyperRed, contentColor = PureWhite),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sign Out")
                }
            }
        }
    }
}
