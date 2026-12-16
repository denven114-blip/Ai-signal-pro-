package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.Announcement
import com.example.data.model.AppConfig
import com.example.data.model.PredictionRecord
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val OWNER_EMAIL = "usareelusareel@gmail.com"
        private const val CONFIG_DOC_ID = "global"
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun todayDateKey(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun isVerifiedOwner(user: FirebaseUser? = auth.currentUser): Boolean {
        return user != null &&
            user.email?.equals(OWNER_EMAIL, ignoreCase = true) == true &&
            user.isEmailVerified
    }

    suspend fun syncOrCreateUserProfile(firebaseUser: FirebaseUser): Result<UserProfile> {
        val uid = firebaseUser.uid
        val docPath = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            val cleanName = firebaseUser.displayName?.trim()?.take(80)?.ifBlank { "Trader" } ?: "Trader"
            val cleanEmail = firebaseUser.email?.trim()?.take(120)?.ifBlank { "trader@aisignal.local" }
                ?: "trader@aisignal.local"
            val cleanPhoto = firebaseUser.photoUrl?.toString()?.take(500)?.takeIf { it.isNotBlank() }
            val ownerAccount = isVerifiedOwner(firebaseUser)

            if (!snapshot.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "email" to cleanEmail,
                    "role" to if (ownerAccount) "owner" else "user",
                    "tier" to if (ownerAccount) "PREMIUM" else "FREE",
                    "blocked" to false,
                    "dailySignalsUsed" to 0L,
                    "lastSignalDate" to todayDateKey(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanPhoto != null) {
                    payload["photoUrl"] = cleanPhoto
                }
                docRef.set(payload).await()
                val created = docRef.get().await()
                    .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid, displayName = cleanName, email = cleanEmail)
                Result.success(created)
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanPhoto != null) {
                    updateMap["photoUrl"] = cleanPhoto
                }
                docRef.update(updateMap).await()
                val updated = docRef.get().await()
                    .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid, displayName = cleanName, email = cleanEmail)
                Result.success(updated)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                val fsErr = extractFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    fun observeAppConfig(): Flow<AppConfig> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(AppConfig())
            return@flow
        }
        val path = "app_config/$CONFIG_DOC_ID"
        db.collection("app_config").document(CONFIG_DOC_ID)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(AppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AppConfig()
                } else {
                    AppConfig()
                }
            }
            .catch { error ->
                val fsErr = extractFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    fun observeAnnouncements(): Flow<List<Announcement>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "announcements"
        db.collection(path)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                val fsErr = extractFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    fun observeUserPredictions(userId: String): Flow<List<PredictionRecord>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "predictions"
        db.collection(path)
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PredictionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                val fsErr = extractFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    fun observeAllPredictionsAdmin(): Flow<List<PredictionRecord>> = flow {
        if (!isVerifiedOwner()) {
            emit(emptyList())
            return@flow
        }
        val path = "predictions"
        db.collection(path)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PredictionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                val fsErr = extractFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                if (isVerifiedOwner()) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    fun observeAllUsersAdmin(): Flow<List<UserProfile>> = flow {
        if (!isVerifiedOwner()) {
            emit(emptyList())
            return@flow
        }
        val path = "users"
        db.collection(path)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.email }
            }
            .catch { error ->
                val fsErr = extractFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                if (isVerifiedOwner()) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun savePredictionAndIncrementQuota(
        userProfile: UserProfile,
        symbol: String,
        timeframe: String,
        sourceType: String,
        direction: String,
        probability: Int,
        confidence: String,
        entryPrice: Double,
        reasons: List<String>,
        riskWarning: String,
        status: String,
        actualOutcome: String,
        targetCloseTimeEpochMs: Long
    ): Result<String> {
        var docPath = "predictions"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("predictions").document()
            docPath = docRef.path
            val safeReasons = reasons.map { it.trim().take(160) }.filter { it.isNotEmpty() }.take(10)
            val safeRisk = riskWarning.trim().take(400).ifBlank {
                "Probabilistic AI estimate only. Trading carries substantial risk of loss."
            }
            val payload = mapOf(
                "userId" to uid,
                "userEmail" to (auth.currentUser?.email ?: userProfile.email).take(120),
                "symbol" to symbol.take(32).ifBlank { "UNKNOWN" },
                "timeframe" to timeframe.take(16).ifBlank { "5m" },
                "sourceType" to sourceType,
                "direction" to direction,
                "probability" to probability.coerceIn(0, 100).toLong(),
                "confidence" to confidence,
                "entryPrice" to entryPrice.coerceAtLeast(0.0),
                "reasons" to safeReasons,
                "riskWarning" to safeRisk,
                "status" to status,
                "actualOutcome" to actualOutcome,
                "actualClosePrice" to 0.0,
                "outcomeCorrect" to false,
                "targetCloseTimeEpochMs" to targetCloseTimeEpochMs.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            // Update user's daily quota counter
            val today = todayDateKey()
            val newDailyCount = if (userProfile.lastSignalDate == today) {
                userProfile.dailySignalsUsed + 1L
            } else {
                1L
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "dailySignalsUsed" to newDailyCount,
                    "lastSignalDate" to today,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resolvePredictionOutcome(
        predictionId: String,
        actualOutcome: String,
        actualClosePrice: Double,
        outcomeCorrect: Boolean
    ): Result<Unit> {
        val docPath = "predictions/$predictionId"
        return try {
            requireUserId()
            require(predictionId.isNotBlank()) { "Prediction ID cannot be blank" }
            db.collection("predictions").document(predictionId).update(
                mapOf(
                    "status" to "COMPLETED",
                    "actualOutcome" to actualOutcome,
                    "actualClosePrice" to actualClosePrice.coerceAtLeast(0.0),
                    "outcomeCorrect" to outcomeCorrect,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveAppConfig(config: AppConfig): Result<Unit> {
        val docPath = "app_config/$CONFIG_DOC_ID"
        return try {
            require(isVerifiedOwner()) { "Only verified owner can modify app configuration." }
            val safeName = config.appName.trim().take(40).ifBlank { "AI Signal Pro" }
            val safeHex = if (Regex("^#[0-9A-Fa-f]{6}$").matches(config.accentColorHex.trim())) {
                config.accentColorHex.trim().uppercase(Locale.US)
            } else {
                "#ED171F"
            }
            val safeTimeframes = config.enabledTimeframes
                .filter { it in listOf("1m", "5m", "15m", "1h") }
                .distinct()
                .ifEmpty { listOf("5m") }

            val payload = mapOf(
                "appName" to safeName,
                "tagline" to config.tagline.trim().take(80),
                "logoStyle" to config.logoStyle,
                "accentColorHex" to safeHex,
                "compactChartMode" to config.compactChartMode,
                "showRiskBanner" to config.showRiskBanner,
                "liveMarketEnabled" to config.liveMarketEnabled,
                "aiPredictionEnabled" to config.aiPredictionEnabled,
                "screenAnalyzerEnabled" to config.screenAnalyzerEnabled,
                "screenCaptureEnabled" to config.screenCaptureEnabled,
                "accuracyTrackingEnabled" to config.accuracyTrackingEnabled,
                "cryptoProvider" to config.cryptoProvider,
                "forexProvider" to config.forexProvider,
                "backendProxyUrl" to config.backendProxyUrl.trim().take(300),
                "refreshIntervalSec" to config.refreshIntervalSec.coerceIn(5L, 300L),
                "primaryAiModel" to config.primaryAiModel,
                "fallbackAiModel" to config.fallbackAiModel.ifBlank { "gemini-3.5-flash-lite" }.take(60),
                "thinkingLevel" to config.thinkingLevel,
                "minConfidenceThreshold" to config.minConfidenceThreshold.coerceIn(40L, 90L),
                "enabledTimeframes" to safeTimeframes,
                "freeDailySignalLimit" to config.freeDailySignalLimit.coerceIn(1L, 500L),
                "premiumRequiredForVision" to config.premiumRequiredForVision,
                "shareUrl" to config.shareUrl.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("app_config").document(CONFIG_DOC_ID).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserAccessAdmin(
        targetUserId: String,
        blocked: Boolean,
        tier: String
    ): Result<Unit> {
        val docPath = "users/$targetUserId"
        return try {
            require(isVerifiedOwner()) { "Owner authorization required." }
            require(targetUserId.isNotBlank()) { "Target user ID required." }
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "blocked" to blocked,
                    "tier" to tier,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createAnnouncement(
        title: String,
        message: String,
        severity: String
    ): Result<Unit> {
        var docPath = "announcements"
        return try {
            require(isVerifiedOwner()) { "Owner authorization required." }
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            val cleanMsg = message.trim().take(400)
            require(cleanTitle.isNotEmpty() && cleanMsg.isNotEmpty()) {
                "Announcement title and message cannot be empty."
            }
            val docRef = db.collection("announcements").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "title" to cleanTitle,
                    "message" to cleanMsg,
                    "severity" to severity,
                    "active" to true,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleAnnouncement(id: String, active: Boolean): Result<Unit> {
        val docPath = "announcements/$id"
        return try {
            require(isVerifiedOwner()) { "Owner authorization required." }
            db.collection("announcements").document(id).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(id: String): Result<Unit> {
        val docPath = "announcements/$id"
        return try {
            require(isVerifiedOwner()) { "Owner authorization required." }
            db.collection("announcements").document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun extractFirestoreException(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }
}
