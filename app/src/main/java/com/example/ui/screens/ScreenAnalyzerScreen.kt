package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AppConfig
import com.example.ui.components.SignalDirectionBadge
import com.example.viewmodel.VisionUiState
import com.example.ui.theme.Ema9Cyan
import com.example.ui.theme.HyperRed
import com.example.ui.theme.HyperRedDim
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.WarnAmber
import com.example.vision.ImageUriDecoder
import com.example.vision.ScreenCaptureBridge
import com.example.vision.ScreenCaptureService
import kotlinx.coroutines.launch

@Composable
fun ScreenAnalyzerScreen(
    appConfig: AppConfig,
    accentColor: Color,
    visionState: VisionUiState,
    onAnalyzeBitmap: (android.graphics.Bitmap, String) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCaptureConsentDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ImageUriDecoder.decodeBitmap(context, uri).fold(
                    onSuccess = { bmp -> onAnalyzeBitmap(bmp, "SCREENSHOT_VISION") },
                    onFailure = { err -> onError(err.message ?: "Failed to decode screenshot.") }
                )
            }
        }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            ScreenCaptureBridge.onBitmapCaptured = { captureResult ->
                captureResult.fold(
                    onSuccess = { bmp -> onAnalyzeBitmap(bmp, "SCREEN_CAPTURE_VISION") },
                    onFailure = { err -> onError(err.message ?: "Screen capture failed.") }
                )
            }
            ScreenCaptureService.startCapture(context, result.resultCode, data)
        } else {
            onError("Screen capture permission declined.")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(manager.createScreenCaptureIntent())
    }

    if (showCaptureConsentDialog) {
        AlertDialog(
            onDismissRequest = { showCaptureConsentDialog = false },
            containerColor = SurfaceDark,
            title = {
                Text(
                    text = "Explicit Screen Capture Consent",
                    color = PureWhite,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "AI Signal Pro will capture a single screenshot frame of your current screen via Android MediaProjection, analyze the chart using AI Vision, and immediately stop screen capture.",
                    color = MutedSlate,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCaptureConsentDialog = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                            screenCaptureLauncher.launch(manager.createScreenCaptureIntent())
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = PureWhite)
                ) {
                    Text("Allow Single Capture")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCaptureConsentDialog = false }) {
                    Text("Cancel", color = MutedSlate)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Live Screen & Chart Vision Analyzer",
                style = MaterialTheme.typography.headlineMedium,
                color = PureWhite
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Inspect external trading charts from screenshots or explicit single-frame screen capture.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate
            )
        }

        // Distinction Banner
        item {
            Surface(
                color = Ema9Cyan.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, Ema9Cyan.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Visibility,
                        contentDescription = null,
                        tint = Ema9Cyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "SOURCE DISTINCTION: Vision Analyzer reads chart pixels only and is strictly separated from Live Market API Telemetry & accuracy scoring.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite
                    )
                }
            }
        }

        // Action Controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = appConfig.screenAnalyzerEnabled && visionState !is VisionUiState.Analyzing,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = PureWhite),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("upload_chart_button")
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upload Chart", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = { showCaptureConsentDialog = true },
                    enabled = appConfig.screenAnalyzerEnabled &&
                        appConfig.screenCaptureEnabled &&
                        visionState !is VisionUiState.Analyzing,
                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("capture_screen_button")
                ) {
                    Icon(Icons.Filled.Cast, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Screen Capture", color = PureWhite, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        when (visionState) {
            is VisionUiState.Idle -> {
                item {
                    Surface(
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, SurfaceBorder),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Visibility,
                                contentDescription = null,
                                tint = MutedSlate,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Ready for Chart Vision Inspection",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                            Text(
                                text = "Upload a candlestick screenshot via Android Photo Picker or capture a single screen frame. AI Vision identifies candlestick bias, chart patterns, indicators, and support/resistance zones.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate
                            )
                        }
                    }
                }
            }

            is VisionUiState.Analyzing -> {
                item {
                    Surface(
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, accentColor),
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
                                text = "Analyzing chart image with Gemini Vision...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PureWhite
                            )
                        }
                    }
                }
            }

            is VisionUiState.Error -> {
                item {
                    Surface(
                        color = HyperRedDim,
                        border = BorderStroke(1.dp, HyperRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = visionState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            is VisionUiState.Ready -> {
                val res = visionState.result
                item {
                    Image(
                        bitmap = visionState.bitmap.asImageBitmap(),
                        contentDescription = "Analyzed chart image",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Fit
                    )
                }

                item {
                    Surface(
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, Ema9Cyan.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Ema9Cyan.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (res.sourceType == "SCREEN_CAPTURE_VISION") {
                                            "SCREEN CAPTURE VISION"
                                        } else {
                                            "SCREENSHOT VISION"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Ema9Cyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = "${res.detectedSymbol} · ${res.detectedTimeframe}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PureWhite
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SignalDirectionBadge(direction = res.candlestickDirection)
                                Text(
                                    text = "${res.probability}% (${res.confidence.label})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite
                                )
                            }

                            VisionDetailBlock("CHART PATTERNS", res.chartPatterns.joinToString(" · "))
                            VisionDetailBlock("VISIBLE INDICATORS", res.indicatorsDetected.joinToString(" · "))
                            VisionDetailBlock("SUPPORT ZONES", res.supportLevelsText)
                            VisionDetailBlock("RESISTANCE ZONES", res.resistanceLevelsText)

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "OBSERVATIONS (${res.modelUsed})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSlate
                                )
                                res.summaryReasons.forEach { reason ->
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
                                    text = res.riskWarning,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarnAmber,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VisionDetailBlock(label: String, content: String) {
    Surface(
        color = SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedSlate)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = content, style = MaterialTheme.typography.bodySmall, color = PureWhite)
        }
    }
}
