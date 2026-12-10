package com.example.notifications

import android.content.Context
import android.util.Log
import com.example.data.pocketbase.PocketBaseClient
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

enum class FcmAvailabilityStatus(val label: String) {
    ACTIVE_SYNCED("FCM Aktif & Tersinkron"),
    ACTIVE_LOCAL_ONLY("FCM Siap (Menunggu Login Cloud)"),
    FIREBASE_NOT_CONFIGURED("Mode Lokal (google-services.json belum terpasang)"),
    TOKEN_ERROR("Gagal Mengambil Token FCM")
}

data class FcmDiagnostics(
    val status: FcmAvailabilityStatus = FcmAvailabilityStatus.FIREBASE_NOT_CONFIGURED,
    val token: String? = null,
    val lastSyncedUserId: String? = null,
    val lastSyncedAtMillis: Long = 0L,
    val subscribedTopics: Set<String> = emptySet(),
    val errorMessage: String? = null
)

object FcmTokenCoordinator {
    private const val TAG = "FcmTokenCoordinator"
    private const val PREFS_NAME = "portal_fcm_prefs"
    private const val KEY_FCM_TOKEN = "fcm_token"
    private const val KEY_SYNCED_USER_ID = "fcm_synced_user_id"
    private const val KEY_SYNCED_AT = "fcm_synced_at"
    private const val KEY_TOPICS = "fcm_topics"

    private val _diagnostics = MutableStateFlow(FcmDiagnostics())
    val diagnostics: StateFlow<FcmDiagnostics> = _diagnostics.asStateFlow()

    fun isFirebaseConfigured(context: Context): Boolean {
        if (FirebaseApp.getApps(context).isNotEmpty()) return true
        val resId = context.resources.getIdentifier("google_app_id", "string", context.packageName)
        if (resId == 0) return false
        return runCatching {
            context.getString(resId).isNotBlank() && FirebaseApp.initializeApp(context) != null
        }.getOrDefault(false)
    }

    fun getCachedToken(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FCM_TOKEN, null)
            ?.takeIf { it.isNotBlank() }
    }

    fun saveTokenFromService(context: Context, token: String) {
        if (token.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_FCM_TOKEN, token).apply()
        val existing = _diagnostics.value
        _diagnostics.value = existing.copy(
            token = token,
            status = if (existing.lastSyncedUserId != null) {
                FcmAvailabilityStatus.ACTIVE_SYNCED
            } else {
                FcmAvailabilityStatus.ACTIVE_LOCAL_ONLY
            },
            errorMessage = null
        )
    }

    suspend fun refreshAndSyncToken(
        context: Context,
        pbClient: PocketBaseClient
    ): FcmDiagnostics {
        PortalNotificationHelper.ensureAllChannels(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        if (!isFirebaseConfigured(context)) {
            val diag = FcmDiagnostics(
                status = FcmAvailabilityStatus.FIREBASE_NOT_CONFIGURED,
                token = getCachedToken(context),
                lastSyncedUserId = prefs.getString(KEY_SYNCED_USER_ID, null),
                lastSyncedAtMillis = prefs.getLong(KEY_SYNCED_AT, 0L),
                subscribedTopics = prefs.getStringSet(KEY_TOPICS, emptySet()).orEmpty()
            )
            _diagnostics.value = diag
            return diag
        }

        return try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.isNotBlank()) {
                prefs.edit().putString(KEY_FCM_TOKEN, token).apply()
            }

            val session = pbClient.session.value
            val desiredTopics = buildSet {
                add("portal_all")
                if (session != null) {
                    val safeSchool = sanitizeTopicSegment(session.schoolCode.ifBlank { session.schoolId })
                    val safeRole = sanitizeTopicSegment(session.role)
                    if (safeSchool.isNotBlank()) {
                        add("school_$safeSchool")
                        if (safeRole.isNotBlank()) {
                            add("role_${safeRole}_$safeSchool")
                        }
                    }
                }
            }
            val currentTopics = prefs.getStringSet(KEY_TOPICS, emptySet()).orEmpty()
            val messaging = FirebaseMessaging.getInstance()
            val syncedTopics = currentTopics.toMutableSet()
            desiredTopics.filter { it !in currentTopics }.forEach { topic ->
                runCatching { messaging.subscribeToTopic(topic).await() }
                    .onSuccess { syncedTopics.add(topic) }
            }
            prefs.edit().putStringSet(KEY_TOPICS, syncedTopics).apply()

            var syncedUserId = prefs.getString(KEY_SYNCED_USER_ID, null)
            var syncedAt = prefs.getLong(KEY_SYNCED_AT, 0L)
            var syncError: String? = null

            val status = if (session != null && token.isNotBlank()) {
                val syncResult = pbClient.syncDeviceFcmToken(token)
                syncResult.fold(
                    onSuccess = { persistedOnServer ->
                        if (persistedOnServer) {
                            syncedUserId = session.userId
                            syncedAt = System.currentTimeMillis()
                            prefs.edit()
                                .putString(KEY_SYNCED_USER_ID, syncedUserId)
                                .putLong(KEY_SYNCED_AT, syncedAt)
                                .apply()
                        }
                        FcmAvailabilityStatus.ACTIVE_SYNCED
                    },
                    onFailure = { err ->
                        Log.w(TAG, "FCM token PocketBase sync deferred: ${err.message}")
                        syncError = err.message
                        FcmAvailabilityStatus.ACTIVE_LOCAL_ONLY
                    }
                )
            } else {
                FcmAvailabilityStatus.ACTIVE_LOCAL_ONLY
            }

            val diag = FcmDiagnostics(
                status = status,
                token = token.ifBlank { getCachedToken(context) },
                lastSyncedUserId = syncedUserId,
                lastSyncedAtMillis = syncedAt,
                subscribedTopics = syncedTopics,
                errorMessage = syncError
            )
            _diagnostics.value = diag
            diag
        } catch (e: Exception) {
            Log.w(TAG, "Failed to obtain FCM token: ${e.message}")
            val diag = FcmDiagnostics(
                status = FcmAvailabilityStatus.TOKEN_ERROR,
                token = getCachedToken(context),
                lastSyncedUserId = prefs.getString(KEY_SYNCED_USER_ID, null),
                lastSyncedAtMillis = prefs.getLong(KEY_SYNCED_AT, 0L),
                subscribedTopics = prefs.getStringSet(KEY_TOPICS, emptySet()).orEmpty(),
                errorMessage = e.localizedMessage
            )
            _diagnostics.value = diag
            diag
        }
    }

    private fun sanitizeTopicSegment(raw: String): String {
        return raw.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9_.~%-]+"), "_")
            .trim('_')
            .take(40)
    }
}
