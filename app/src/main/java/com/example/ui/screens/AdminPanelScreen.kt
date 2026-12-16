package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AccuracySummary
import com.example.data.model.Announcement
import com.example.data.model.AppConfig
import com.example.data.model.PredictionRecord
import com.example.data.model.UserProfile
import com.example.ui.theme.BearRed
import com.example.ui.theme.BullGreen
import com.example.ui.theme.HyperRed
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.WarnAmber
import com.example.ui.theme.parseHexColorOrDefault
import java.util.Locale

private enum class AdminSection(val label: String) {
    BRANDING("Brand & UI"),
    FEATURES_API("Features & AI"),
    USERS("Users & Tiers"),
    ANNOUNCEMENTS("News & Audit")
}

@Composable
fun AdminPanelScreen(
    appConfig: AppConfig,
    accentColor: Color,
    users: List<UserProfile>,
    announcements: List<Announcement>,
    allPredictions: List<PredictionRecord>,
    globalAccuracy: AccuracySummary,
    onSaveConfig: (AppConfig) -> Unit,
    onUpdateUserAccess: (UserProfile, Boolean, String) -> Unit,
    onCreateAnnouncement: (String, String, String) -> Unit,
    onToggleAnnouncement: (String, Boolean) -> Unit,
    onDeleteAnnouncement: (String) -> Unit
) {
    var activeSection by remember { mutableStateOf(AdminSection.BRANDING) }
    var draft by remember { mutableStateOf(appConfig) }

    LaunchedEffect(appConfig) {
        draft = appConfig
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.AdminPanelSettings,
                    contentDescription = "Super Admin",
                    tint = accentColor,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Super Admin Control Center",
                        style = MaterialTheme.typography.headlineMedium,
                        color = PureWhite
                    )
                    Text(
                        text = "Verified Owner Exclusive Governance",
                        style = MaterialTheme.typography.bodySmall,
                        color = BullGreen
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminSection.entries.forEach { section ->
                    val selected = section == activeSection
                    FilterChip(
                        selected = selected,
                        onClick = { activeSection = section },
                        label = { Text(section.label, style = MaterialTheme.typography.labelLarge) },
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
                        )
                    )
                }
            }
        }

        when (activeSection) {
            AdminSection.BRANDING -> {
                item {
                    AdminCard("BRAND IDENTITY & INTERFACE") {
                        AdminTextField(
                            value = draft.appName,
                            onValueChange = { draft = draft.copy(appName = it) },
                            label = "App Name"
                        )
                        AdminTextField(
                            value = draft.tagline,
                            onValueChange = { draft = draft.copy(tagline = it) },
                            label = "Tagline"
                        )
                        AdminTextField(
                            value = draft.shareUrl,
                            onValueChange = { draft = draft.copy(shareUrl = it) },
                            label = "Shareable App URL"
                        )

                        Text("Logo Emblem Style", style = MaterialTheme.typography.labelMedium, color = MutedSlate)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("PULSE_CANDLE", "QUANT_HEX", "RADAR_GRID").forEach { style ->
                                FilterChip(
                                    selected = draft.logoStyle == style,
                                    onClick = { draft = draft.copy(logoStyle = style) },
                                    label = { Text(style.replace("_", " "), style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Text("Accent Color", style = MaterialTheme.typography.labelMedium, color = MutedSlate)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("#ED171F", "#00E676", "#38BDF8", "#F59E0B", "#A855F7").forEach { hex ->
                                val c = parseHexColorOrDefault(hex)
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .clickable { draft = draft.copy(accentColorHex = hex) }
                                )
                            }
                        }
                        AdminTextField(
                            value = draft.accentColorHex,
                            onValueChange = { draft = draft.copy(accentColorHex = it) },
                            label = "Custom Accent Hex (#RRGGBB)"
                        )

                        AdminSwitchRow(
                            title = "Compact Chart Mode",
                            checked = draft.compactChartMode,
                            onCheckedChange = { draft = draft.copy(compactChartMode = it) },
                            accentColor = accentColor
                        )
                        AdminSwitchRow(
                            title = "Show Risk Disclaimer Banner",
                            checked = draft.showRiskBanner,
                            onCheckedChange = { draft = draft.copy(showRiskBanner = it) },
                            accentColor = accentColor
                        )

                        SaveConfigButton(accentColor) { onSaveConfig(draft) }
                    }
                }
            }

            AdminSection.FEATURES_API -> {
                item {
                    AdminCard("FEATURE FLAGS & TIMEFRAMES") {
                        AdminSwitchRow("Live Market Analysis", draft.liveMarketEnabled, { draft = draft.copy(liveMarketEnabled = it) }, accentColor)
                        AdminSwitchRow("AI Next-Candle Prediction", draft.aiPredictionEnabled, { draft = draft.copy(aiPredictionEnabled = it) }, accentColor)
                        AdminSwitchRow("Live Screen & Vision Analyzer", draft.screenAnalyzerEnabled, { draft = draft.copy(screenAnalyzerEnabled = it) }, accentColor)
                        AdminSwitchRow("Android MediaProjection Capture", draft.screenCaptureEnabled, { draft = draft.copy(screenCaptureEnabled = it) }, accentColor)
                        AdminSwitchRow("Accuracy Tracking", draft.accuracyTrackingEnabled, { draft = draft.copy(accuracyTrackingEnabled = it) }, accentColor)
                        AdminSwitchRow("Require PREMIUM for Vision Analyzer", draft.premiumRequiredForVision, { draft = draft.copy(premiumRequiredForVision = it) }, accentColor)

                        Text("Enabled Prediction Timeframes", style = MaterialTheme.typography.labelMedium, color = MutedSlate)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("1m", "5m", "15m", "1h").forEach { tf ->
                                val active = tf in draft.enabledTimeframes
                                FilterChip(
                                    selected = active,
                                    onClick = {
                                        val next = if (active && draft.enabledTimeframes.size > 1) {
                                            draft.enabledTimeframes - tf
                                        } else if (!active) {
                                            draft.enabledTimeframes + tf
                                        } else {
                                            draft.enabledTimeframes
                                        }
                                        draft = draft.copy(enabledTimeframes = next)
                                    },
                                    label = { Text(tf) }
                                )
                            }
                        }

                        AdminTextField(
                            value = draft.freeDailySignalLimit.toString(),
                            onValueChange = { v ->
                                v.toLongOrNull()?.let { draft = draft.copy(freeDailySignalLimit = it) }
                            },
                            label = "Free Daily Signal Limit (1-500)"
                        )
                    }
                }

                item {
                    AdminCard("MARKET APIs & AI MODEL SETTINGS") {
                        Text("Crypto Provider", style = MaterialTheme.typography.labelMedium, color = MutedSlate)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("BINANCE_WITH_KRAKEN_FALLBACK", "KRAKEN", "CUSTOM_PROXY").forEach { prov ->
                                FilterChip(
                                    selected = draft.cryptoProvider == prov,
                                    onClick = { draft = draft.copy(cryptoProvider = prov) },
                                    label = { Text(prov, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Text("Forex Provider", style = MaterialTheme.typography.labelMedium, color = MutedSlate)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("YAHOO_FINANCE", "CUSTOM_PROXY").forEach { prov ->
                                FilterChip(
                                    selected = draft.forexProvider == prov,
                                    onClick = { draft = draft.copy(forexProvider = prov) },
                                    label = { Text(prov, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        AdminTextField(
                            value = draft.backendProxyUrl,
                            onValueChange = { draft = draft.copy(backendProxyUrl = it) },
                            label = "Optional Secure Backend Proxy URL"
                        )

                        Text("Primary Gemini Model", style = MaterialTheme.typography.labelMedium, color = MutedSlate)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite").forEach { model ->
                                FilterChip(
                                    selected = draft.primaryAiModel == model,
                                    onClick = { draft = draft.copy(primaryAiModel = model) },
                                    label = { Text(model, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Text("Thinking Depth", style = MaterialTheme.typography.labelMedium, color = MutedSlate)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("LOW", "MEDIUM", "MINIMAL").forEach { lvl ->
                                FilterChip(
                                    selected = draft.thinkingLevel == lvl,
                                    onClick = { draft = draft.copy(thinkingLevel = lvl) },
                                    label = { Text(lvl, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        AdminTextField(
                            value = draft.minConfidenceThreshold.toString(),
                            onValueChange = { v ->
                                v.toLongOrNull()?.let { draft = draft.copy(minConfidenceThreshold = it) }
                            },
                            label = "Min Probability for UP/DOWN vs WAIT (40-90%)"
                        )
                        AdminTextField(
                            value = draft.refreshIntervalSec.toString(),
                            onValueChange = { v ->
                                v.toLongOrNull()?.let { draft = draft.copy(refreshIntervalSec = it) }
                            },
                            label = "Auto Refresh Interval Seconds (5-300)"
                        )

                        SaveConfigButton(accentColor) { onSaveConfig(draft) }
                    }
                }
            }

            AdminSection.USERS -> {
                item {
                    Text(
                        text = "REGISTERED ACCOUNTS (${users.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = PureWhite
                    )
                }
                items(users, key = { it.userId.ifBlank { it.email } }) { u ->
                    Surface(
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, if (u.blocked) BearRed else SurfaceBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.displayName, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                    Text(u.email, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                                    Text(
                                        text = "Role: ${u.role} · Signals Today: ${u.dailySignalsUsed}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSlate
                                    )
                                }
                                Surface(
                                    color = if (u.tier == "PREMIUM") BullGreen.copy(alpha = 0.2f) else SurfaceElevated,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = u.tier,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (u.tier == "PREMIUM") BullGreen else PureWhite,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (!u.isOwnerRole) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            val nextTier = if (u.tier == "PREMIUM") "FREE" else "PREMIUM"
                                            onUpdateUserAccess(u, u.blocked, nextTier)
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = SurfaceElevated,
                                            contentColor = PureWhite
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (u.tier == "PREMIUM") "Set FREE" else "Grant PREMIUM")
                                    }
                                    Button(
                                        onClick = { onUpdateUserAccess(u, !u.blocked, u.tier) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (u.blocked) BullGreen else BearRed,
                                            contentColor = PureWhite
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (u.blocked) "Unblock" else "Block User")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AdminSection.ANNOUNCEMENTS -> {
                item {
                    var title by remember { mutableStateOf("") }
                    var msg by remember { mutableStateOf("") }
                    var severity by remember { mutableStateOf("INFO") }

                    AdminCard("PUBLISH ANNOUNCEMENT") {
                        AdminTextField(value = title, onValueChange = { title = it }, label = "Title")
                        AdminTextField(value = msg, onValueChange = { msg = it }, label = "Message")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("INFO", "WARNING", "ALERT").forEach { sev ->
                                FilterChip(
                                    selected = severity == sev,
                                    onClick = { severity = sev },
                                    label = { Text(sev) }
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (title.isNotBlank() && msg.isNotBlank()) {
                                    onCreateAnnouncement(title, msg, severity)
                                    title = ""
                                    msg = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = PureWhite),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Broadcast Announcement")
                        }
                    }
                }

                items(announcements, key = { it.id }) { ann ->
                    Surface(
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, SurfaceBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ann.title, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                                Text(ann.message, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                            }
                            Switch(
                                checked = ann.active,
                                onCheckedChange = { onToggleAnnouncement(ann.id, it) }
                            )
                            IconButton(onClick = { onDeleteAnnouncement(ann.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete announcement", tint = BearRed)
                            }
                        }
                    }
                }

                item {
                    AdminCard("PLATFORM-WIDE ACCURACY & HISTORY") {
                        Text(
                            text = if (globalAccuracy.totalCompleted > 0) {
                                String.format(
                                    Locale.US,
                                    "Platform Accuracy: %.1f%% (%d/%d completed, %d pending)",
                                    globalAccuracy.overallAccuracyPct,
                                    globalAccuracy.totalCorrect,
                                    globalAccuracy.totalCompleted,
                                    globalAccuracy.pendingCount
                                )
                            } else {
                                "Platform Accuracy: No completed predictions yet (${globalAccuracy.pendingCount} pending)"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                    }
                }

                items(allPredictions.take(25), key = { "admin_${it.id.ifBlank { it.hashCode().toString() }}" }) { rec ->
                    PredictionHistoryCard(record = rec)
                }
            }
        }
    }
}

@Composable
private fun AdminCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = SurfaceDark,
        border = BorderStroke(1.dp, SurfaceBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = PureWhite)
            content()
        }
    }
}

@Composable
private fun AdminTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = HyperRed,
            unfocusedBorderColor = SurfaceBorder,
            focusedTextColor = PureWhite,
            unfocusedTextColor = PureWhite,
            focusedLabelColor = PureWhite,
            unfocusedLabelColor = MutedSlate
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun AdminSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = accentColor
            )
        )
    }
}

@Composable
private fun SaveConfigButton(
    accentColor: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = PureWhite),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("admin_save_config_button")
    ) {
        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Save Global Configuration", style = MaterialTheme.typography.labelLarge)
    }
}
