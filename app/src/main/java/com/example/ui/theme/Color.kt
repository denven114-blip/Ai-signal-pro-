package com.example.ui.theme

import androidx.compose.ui.graphics.Color

val ObsidianBlack = Color(0xFF090B10)
val SurfaceDark = Color(0xFF10141D)
val SurfaceElevated = Color(0xFF161B26)
val SurfaceOverlay = Color(0xFF1E2534)
val SurfaceBorder = Color(0xFF242B3D)

val HyperRed = Color(0xFFED171F)
val HyperRedBright = Color(0xFFFF3B42)
val HyperRedDim = Color(0x33ED171F)

val PureWhite = Color(0xFFFFFFFF)
val SoftWhite = Color(0xFFE2E8F0)
val MutedSlate = Color(0xFF94A3B8)
val DimSlate = Color(0xFF64748B)

val BullGreen = Color(0xFF00E676)
val BullGreenDim = Color(0x2600E676)
val BearRed = Color(0xFFED171F)
val BearRedDim = Color(0x26ED171F)
val WarnAmber = Color(0xFFFFB300)
val WarnAmberDim = Color(0x26FFB300)

val Ema9Cyan = Color(0xFF38BDF8)
val Ema21Gold = Color(0xFFF59E0B)
val Ema50Violet = Color(0xFFA855F7)
val BollingerGray = Color(0xFF64748B)

fun parseHexColorOrDefault(hex: String, fallback: Color = HyperRed): Color {
    return try {
        val cleaned = hex.trim().removePrefix("#")
        if (cleaned.length == 6) {
            Color(("FF$cleaned").toLong(16))
        } else {
            fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
