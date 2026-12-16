package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiSignalService
import com.example.data.firebase.FirestoreRepository
import com.example.data.market.MarketDataRepository
import com.example.data.market.TechnicalAnalyzer
import com.example.data.model.AccuracySummary
import com.example.data.model.Announcement
import com.example.data.model.AppConfig
import com.example.data.model.MarketPair
import com.example.data.model.MarketSnapshot
import com.example.data.model.NextCandlePrediction
import com.example.data.model.PredictionRecord
import com.example.data.model.SignalDirection
import com.example.data.model.TechnicalIndicators
import com.example.data.model.Timeframe
import com.example.data.model.UserProfile
import com.example.data.model.VisionAnalysisResult
import com.example.data.model.computeAccuracySummary
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface MarketFeedState {
    data object Loading : MarketFeedState
    data class Ready(
        val snapshot: MarketSnapshot,
        val indicators: TechnicalIndicators
    ) : MarketFeedState
    data class Error(val message: String) : MarketFeedState
}

sealed interface PredictionUiState {
    data object Idle : PredictionUiState
    data object Analyzing : PredictionUiState
    data class Ready(val prediction: NextCandlePrediction) : PredictionUiState
    data class Error(val message: String) : PredictionUiState
}

sealed interface VisionUiState {
    data object Idle : VisionUiState
    data object Analyzing : VisionUiState
    data class Ready(
        val bitmap: Bitmap,
        val result: VisionAnalysisResult
    ) : VisionUiState
    data class Error(val message: String, val bitmap: Bitmap? = null) : VisionUiState
}

class TradingViewModel(
    private val firestoreRepo: FirestoreRepository,
    private val marketRepo: MarketDataRepository,
    private val aiService: AiSignalService,
    val currentUserId: String
) : ViewModel() {

    val isOwner: Boolean = firestoreRepo.isVerifiedOwner(Firebase.auth.currentUser)

    private val _selectedPair = MutableStateFlow(MarketPair.BTC_USDT)
    val selectedPair: StateFlow<MarketPair> = _selectedPair.asStateFlow()

    private val _selectedTimeframe = MutableStateFlow(Timeframe.M5)
    val selectedTimeframe: StateFlow<Timeframe> = _selectedTimeframe.asStateFlow()

    private val _marketState = MutableStateFlow<MarketFeedState>(MarketFeedState.Loading)
    val marketState: StateFlow<MarketFeedState> = _marketState.asStateFlow()

    private val _predictionState = MutableStateFlow<PredictionUiState>(PredictionUiState.Idle)
    val predictionState: StateFlow<PredictionUiState> = _predictionState.asStateFlow()

    private val _visionState = MutableStateFlow<VisionUiState>(VisionUiState.Idle)
    val visionState: StateFlow<VisionUiState> = _visionState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isVerifyingOutcomes = MutableStateFlow(false)
    val isVerifyingOutcomes: StateFlow<Boolean> = _isVerifyingOutcomes.asStateFlow()

    val userProfile: StateFlow<UserProfile?> = firestoreRepo.observeUserProfile(currentUserId)
        .catch { error ->
            handleStreamError("observeUserProfile", error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null
        )

    val appConfig: StateFlow<AppConfig> = firestoreRepo.observeAppConfig()
        .catch { error ->
            handleStreamError("observeAppConfig", error)
            emit(AppConfig())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AppConfig()
        )

    val announcements: StateFlow<List<Announcement>> = firestoreRepo.observeAnnouncements()
        .catch { error ->
            handleStreamError("observeAnnouncements", error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val userPredictions: StateFlow<List<PredictionRecord>> = firestoreRepo.observeUserPredictions(currentUserId)
        .catch { error ->
            handleStreamError("observeUserPredictions", error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val userAccuracySummary: StateFlow<AccuracySummary> = userPredictions
        .map { computeAccuracySummary(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AccuracySummary(0, 0, 0, 0, 0.0, emptyList(), emptyList())
        )

    val adminUsers: StateFlow<List<UserProfile>> = firestoreRepo.observeAllUsersAdmin()
        .catch { error ->
            handleStreamError("observeAllUsersAdmin", error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val adminAllPredictions: StateFlow<List<PredictionRecord>> = firestoreRepo.observeAllPredictionsAdmin()
        .catch { error ->
            handleStreamError("observeAllPredictionsAdmin", error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val adminAccuracySummary: StateFlow<AccuracySummary> = adminAllPredictions
        .map { computeAccuracySummary(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AccuracySummary(0, 0, 0, 0, 0.0, emptyList(), emptyList())
        )

    init {
        syncUserProfile()
        startAutoRefreshLoop()
        viewModelScope.launch {
            combine(appConfig, selectedTimeframe) { config, tf ->
                config.enabledTimeframes to tf
            }.collect { (enabled, currentTf) ->
                if (enabled.isNotEmpty() && currentTf.code !in enabled) {
                    _selectedTimeframe.value = Timeframe.fromCode(enabled.first())
                    refreshMarket(showLoading = true)
                }
            }
        }
    }

    private fun syncUserProfile() {
        val currentUser = Firebase.auth.currentUser ?: return
        viewModelScope.launch {
            firestoreRepo.syncOrCreateUserProfile(currentUser)
        }
    }

    private fun startAutoRefreshLoop() {
        viewModelScope.launch {
            refreshMarket(showLoading = true)
            while (isActive) {
                val intervalMs = (appConfig.value.refreshIntervalSec.coerceIn(5L, 300L)) * 1000L
                delay(intervalMs)
                if (appConfig.value.liveMarketEnabled) {
                    refreshMarket(showLoading = false)
                }
            }
        }
    }

    fun selectPair(pair: MarketPair) {
        if (_selectedPair.value != pair) {
            _selectedPair.value = pair
            _predictionState.value = PredictionUiState.Idle
            viewModelScope.launch { refreshMarket(showLoading = true) }
        }
    }

    fun selectTimeframe(timeframe: Timeframe) {
        if (_selectedTimeframe.value != timeframe) {
            _selectedTimeframe.value = timeframe
            _predictionState.value = PredictionUiState.Idle
            viewModelScope.launch { refreshMarket(showLoading = true) }
        }
    }

    fun refreshMarketManual() {
        viewModelScope.launch {
            refreshMarket(showLoading = true)
        }
    }

    private suspend fun refreshMarket(showLoading: Boolean) {
        val config = appConfig.value
        if (!config.liveMarketEnabled) {
            _marketState.value = MarketFeedState.Error("Live Market Analysis is currently disabled by the administrator.")
            return
        }
        if (showLoading || _marketState.value !is MarketFeedState.Ready) {
            _marketState.value = MarketFeedState.Loading
        }
        val pair = _selectedPair.value
        val tf = _selectedTimeframe.value
        val result = marketRepo.fetchLiveMarket(pair, tf, config)
        result.fold(
            onSuccess = { snapshot ->
                try {
                    val indicators = TechnicalAnalyzer.analyze(snapshot.candles)
                    _marketState.value = MarketFeedState.Ready(snapshot, indicators)
                } catch (e: Exception) {
                    _marketState.value = MarketFeedState.Error(e.message ?: "Indicator computation failed.")
                }
            },
            onFailure = { error ->
                _marketState.value = MarketFeedState.Error(
                    error.message ?: "Unable to load live market data for ${pair.symbol}."
                )
            }
        )
    }

    fun generateNextCandlePrediction() {
        val config = appConfig.value
        val profile = userProfile.value ?: UserProfile(
            userId = currentUserId,
            email = Firebase.auth.currentUser?.email.orEmpty(),
            role = if (isOwner) "owner" else "user",
            tier = if (isOwner) "PREMIUM" else "FREE"
        )
        if (!config.aiPredictionEnabled) {
            _predictionState.value = PredictionUiState.Error("AI Next-Candle Prediction is disabled by admin.")
            return
        }
        if (profile.blocked) {
            _predictionState.value = PredictionUiState.Error("Account is suspended.")
            return
        }
        val ready = _marketState.value as? MarketFeedState.Ready
        if (ready == null) {
            _predictionState.value = PredictionUiState.Error("Valid live market data (>= 50 candles) is required before generating a prediction.")
            return
        }
        if (!profile.isPremiumTier && isDailyQuotaReached(profile, config)) {
            _predictionState.value = PredictionUiState.Error(
                "Daily free signal limit (${config.freeDailySignalLimit}) reached. Contact owner for PREMIUM access."
            )
            return
        }

        viewModelScope.launch {
            _predictionState.value = PredictionUiState.Analyzing
            val result = aiService.predictNextCandle(ready.snapshot, ready.indicators, config)
            result.fold(
                onSuccess = { prediction ->
                    _predictionState.value = PredictionUiState.Ready(prediction)
                    if (config.accuracyTrackingEnabled) {
                        val status = if (prediction.direction == SignalDirection.WAIT) "VISION_ONLY" else "PENDING"
                        val outcome = if (prediction.direction == SignalDirection.WAIT) "N/A" else "PENDING"
                        firestoreRepo.savePredictionAndIncrementQuota(
                            userProfile = profile,
                            symbol = prediction.symbol,
                            timeframe = prediction.timeframe,
                            sourceType = "LIVE_MARKET",
                            direction = prediction.direction.label,
                            probability = prediction.probability,
                            confidence = prediction.confidence.label,
                            entryPrice = prediction.entryPrice,
                            reasons = prediction.reasons,
                            riskWarning = prediction.riskWarning,
                            status = status,
                            actualOutcome = outcome,
                            targetCloseTimeEpochMs = prediction.targetCloseTimeEpochMs
                        )
                    }
                },
                onFailure = { error ->
                    _predictionState.value = PredictionUiState.Error(
                        error.message ?: "AI prediction failed. Verify App Check & connectivity."
                    )
                }
            )
        }
    }

    fun analyzeChartBitmap(bitmap: Bitmap, sourceType: String) {
        val config = appConfig.value
        val profile = userProfile.value ?: UserProfile(
            userId = currentUserId,
            email = Firebase.auth.currentUser?.email.orEmpty(),
            role = if (isOwner) "owner" else "user",
            tier = if (isOwner) "PREMIUM" else "FREE"
        )
        if (!config.screenAnalyzerEnabled) {
            _visionState.value = VisionUiState.Error("Live Screen Analyzer is disabled by admin.", bitmap)
            return
        }
        if (config.premiumRequiredForVision && !profile.isPremiumTier) {
            _visionState.value = VisionUiState.Error("Vision Chart Analyzer requires PREMIUM tier access.", bitmap)
            return
        }

        viewModelScope.launch {
            _visionState.value = VisionUiState.Analyzing
            val result = aiService.analyzeChartImage(bitmap, sourceType, config)
            result.fold(
                onSuccess = { visionResult ->
                    _visionState.value = VisionUiState.Ready(bitmap, visionResult)
                    if (config.accuracyTrackingEnabled) {
                        firestoreRepo.savePredictionAndIncrementQuota(
                            userProfile = profile,
                            symbol = visionResult.detectedSymbol,
                            timeframe = visionResult.detectedTimeframe,
                            sourceType = sourceType,
                            direction = visionResult.candlestickDirection.label,
                            probability = visionResult.probability,
                            confidence = visionResult.confidence.label,
                            entryPrice = 0.0,
                            reasons = visionResult.summaryReasons,
                            riskWarning = visionResult.riskWarning,
                            status = "VISION_ONLY",
                            actualOutcome = "N/A",
                            targetCloseTimeEpochMs = 0L
                        )
                    }
                },
                onFailure = { error ->
                    _visionState.value = VisionUiState.Error(
                        error.message ?: "AI Vision failed to inspect chart image.",
                        bitmap
                    )
                }
            )
        }
    }

    fun verifyPendingPredictions() {
        val pending = userPredictions.value.filter {
            it.status == "PENDING" &&
                it.sourceType == "LIVE_MARKET" &&
                it.targetCloseTimeEpochMs > 0L &&
                it.targetCloseTimeEpochMs <= System.currentTimeMillis()
        }
        if (pending.isEmpty()) {
            _statusMessage.value = "No expired pending predictions ready for outcome verification yet."
            return
        }
        viewModelScope.launch {
            _isVerifyingOutcomes.value = true
            var resolvedCount = 0
            val config = appConfig.value
            for (record in pending) {
                val pair = MarketPair.fromSymbol(record.symbol)
                val tf = Timeframe.fromCode(record.timeframe)
                val candleResult = marketRepo.fetchCandleAfterTimestamp(
                    pair = pair,
                    timeframe = tf,
                    targetCloseTimeEpochMs = record.targetCloseTimeEpochMs,
                    config = config
                )
                candleResult.onSuccess { candle ->
                    if (candle != null) {
                        val actualOutcome = when {
                            candle.close > record.entryPrice -> "UP"
                            candle.close < record.entryPrice -> "DOWN"
                            else -> "FLAT"
                        }
                        val correct = record.direction == actualOutcome
                        firestoreRepo.resolvePredictionOutcome(
                            predictionId = record.id,
                            actualOutcome = actualOutcome,
                            actualClosePrice = candle.close,
                            outcomeCorrect = correct
                        ).onSuccess {
                            resolvedCount++
                        }
                    }
                }
            }
            _isVerifyingOutcomes.value = false
            _statusMessage.value = if (resolvedCount > 0) {
                "Verified $resolvedCount completed prediction outcome(s) against live market candles."
            } else {
                "Could not match closed market candles yet. Try again shortly."
            }
        }
    }

    fun saveAdminConfig(updated: AppConfig) {
        viewModelScope.launch {
            firestoreRepo.saveAppConfig(updated).fold(
                onSuccess = { _statusMessage.value = "Global configuration saved." },
                onFailure = { _statusMessage.value = it.message ?: "Failed to save config." }
            )
        }
    }

    fun updateUserAccess(user: UserProfile, blocked: Boolean, tier: String) {
        viewModelScope.launch {
            firestoreRepo.updateUserAccessAdmin(user.userId, blocked, tier).fold(
                onSuccess = { _statusMessage.value = "Updated ${user.displayName}." },
                onFailure = { _statusMessage.value = it.message ?: "Failed to update user." }
            )
        }
    }

    fun createAnnouncement(title: String, message: String, severity: String) {
        viewModelScope.launch {
            firestoreRepo.createAnnouncement(title, message, severity).fold(
                onSuccess = { _statusMessage.value = "Announcement published." },
                onFailure = { _statusMessage.value = it.message ?: "Failed to publish announcement." }
            )
        }
    }

    fun toggleAnnouncement(id: String, active: Boolean) {
        viewModelScope.launch {
            firestoreRepo.toggleAnnouncement(id, active)
        }
    }

    fun deleteAnnouncement(id: String) {
        viewModelScope.launch {
            firestoreRepo.deleteAnnouncement(id)
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun reportUiError(message: String) {
        _statusMessage.value = message
    }

    private fun isDailyQuotaReached(profile: UserProfile, config: AppConfig): Boolean {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val usedToday = if (profile.lastSignalDate == today) profile.dailySignalsUsed else 0L
        return usedToday >= config.freeDailySignalLimit
    }

    private fun handleStreamError(streamName: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Stream error in $streamName", firestoreError ?: error)
    }

    private companion object {
        const val TAG = "TradingViewModel"
    }
}
