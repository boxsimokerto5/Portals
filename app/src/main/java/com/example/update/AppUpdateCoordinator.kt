package com.example.update

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.example.BuildConfig
import com.example.data.pocketbase.PocketBaseClient
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

class AppUpdateCoordinator(
    context: Context,
    private val pbClient: PocketBaseClient
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val appUpdateManager: AppUpdateManager? = runCatching {
        AppUpdateManagerFactory.create(appContext)
    }.getOrNull()

    private val _uiState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.UpToDate)
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    private val _isChecking = MutableStateFlow(false)
    val isChecking: StateFlow<Boolean> = _isChecking.asStateFlow()

    private var lastCheckEpochMs: Long = 0L
    private var lastRemotePolicy: RemoteAppVersionPolicy? = null
    private var lastPlayUpdateInfo: AppUpdateInfo? = null
    private var lastPlaySnapshot: PlayUpdateSnapshot = PlayUpdateSnapshot()
    private var downloadProgressPercent: Int? = null
    private var isDownloadedInSession: Boolean = false
    private var listenerRegistered: Boolean = false

    private val installStateListener = InstallStateUpdatedListener { state ->
        when (state.installStatus()) {
            InstallStatus.DOWNLOADING -> {
                val total = state.totalBytesToDownload()
                val downloaded = state.bytesDownloaded()
                downloadProgressPercent = if (total > 0L) {
                    ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                } else {
                    0
                }
                isDownloadedInSession = false
                recomputeState()
            }
            InstallStatus.DOWNLOADED -> {
                downloadProgressPercent = null
                isDownloadedInSession = true
                recomputeState()
            }
            InstallStatus.INSTALLED,
            InstallStatus.CANCELED,
            InstallStatus.FAILED -> {
                downloadProgressPercent = null
                if (state.installStatus() == InstallStatus.INSTALLED) {
                    isDownloadedInSession = false
                }
                recomputeState()
            }
            else -> Unit
        }
    }

    fun registerListener() {
        val manager = appUpdateManager ?: return
        if (!listenerRegistered) {
            runCatching {
                manager.registerListener(installStateListener)
                listenerRegistered = true
            }
        }
    }

    fun unregisterListener() {
        val manager = appUpdateManager ?: return
        if (listenerRegistered) {
            runCatching {
                manager.unregisterListener(installStateListener)
            }
            listenerRegistered = false
        }
    }

    suspend fun checkForUpdates(
        forceRefresh: Boolean = false,
        activityLauncher: ActivityResultLauncher<IntentSenderRequest>? = null
    ) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && lastCheckEpochMs > 0L && (now - lastCheckEpochMs) < CHECK_THROTTLE_MS) {
            // Still resume an interrupted Play IMMEDIATE update immediately if needed
            if (lastPlaySnapshot.immediateInProgress && activityLauncher != null) {
                lastPlayUpdateInfo?.let { startPlayUpdateFlow(it, AppUpdateType.IMMEDIATE, activityLauncher) }
            }
            return
        }

        _isChecking.value = true
        try {
            val policy = fetchRemoteVersionPolicy()
            lastRemotePolicy = policy

            val playInfo = fetchPlayUpdateInfo()
            lastPlayUpdateInfo = playInfo
            lastPlaySnapshot = playInfo.toSnapshot()

            if (playInfo?.installStatus() == InstallStatus.DOWNLOADED) {
                isDownloadedInSession = true
                downloadProgressPercent = null
            }

            lastCheckEpochMs = System.currentTimeMillis()
            recomputeState()

            val currentState = _uiState.value
            if (currentState is AppUpdateUiState.ForceUpdateRequired &&
                lastPlaySnapshot.immediateInProgress &&
                playInfo != null &&
                activityLauncher != null
            ) {
                startPlayUpdateFlow(playInfo, AppUpdateType.IMMEDIATE, activityLauncher)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Update check skipped: ${e.message}")
        } finally {
            _isChecking.value = false
        }
    }

    fun triggerPrimaryUpdateAction(
        context: Context,
        launcher: ActivityResultLauncher<IntentSenderRequest>
    ) {
        when (val state = _uiState.value) {
            is AppUpdateUiState.ForceUpdateRequired -> {
                val info = lastPlayUpdateInfo
                if (state.canUsePlayImmediate && info != null) {
                    val launched = startPlayUpdateFlow(info, AppUpdateType.IMMEDIATE, launcher)
                    if (!launched) {
                        openPlayStoreForUpdate(context, state.playStoreUrl)
                    }
                } else {
                    openPlayStoreForUpdate(context, state.playStoreUrl)
                }
            }
            is AppUpdateUiState.SoftUpdateAvailable -> {
                val info = lastPlayUpdateInfo
                if (state.canUsePlayFlexible && info != null) {
                    val launched = startPlayUpdateFlow(info, AppUpdateType.FLEXIBLE, launcher)
                    if (!launched) {
                        openPlayStoreForUpdate(context, state.playStoreUrl)
                    }
                } else {
                    openPlayStoreForUpdate(context, state.playStoreUrl)
                }
            }
            is AppUpdateUiState.FlexibleReadyToInstall -> {
                completeDownloadedUpdate(context)
            }
            else -> Unit
        }
    }

    fun completeDownloadedUpdate(context: Context) {
        val manager = appUpdateManager
        if (manager == null) {
            openPlayStoreForUpdate(context, lastRemotePolicy?.playStoreUrl.orEmpty())
            return
        }
        manager.completeUpdate().addOnFailureListener { err ->
            Log.w(TAG, "completeUpdate failed: ${err.message}")
            openPlayStoreForUpdate(context, lastRemotePolicy?.playStoreUrl.orEmpty())
        }
    }

    fun snoozeOptionalUpdate() {
        val targetVersionCode = when (val state = _uiState.value) {
            is AppUpdateUiState.SoftUpdateAvailable -> state.latestVersionCode
            is AppUpdateUiState.FlexibleReadyToInstall -> state.targetVersionCode
            else -> return
        }
        val until = System.currentTimeMillis() + SNOOZE_DURATION_MS
        prefs.edit()
            .putInt(KEY_SNOOZED_VERSION, targetVersionCode)
            .putLong(KEY_SNOOZED_UNTIL, until)
            .apply()
        recomputeState()
    }

    private fun recomputeState() {
        val snoozedVersion = prefs.getInt(KEY_SNOOZED_VERSION, 0)
        val snoozedUntil = prefs.getLong(KEY_SNOOZED_UNTIL, 0L)
        _uiState.value = resolveAppUpdateUiState(
            currentVersionCode = BuildConfig.VERSION_CODE,
            remotePolicy = lastRemotePolicy,
            playSnapshot = lastPlaySnapshot,
            installDownloadProgress = downloadProgressPercent,
            isDownloadedInSession = isDownloadedInSession,
            snoozedVersionCode = snoozedVersion,
            snoozedUntilMillis = snoozedUntil,
            nowMillis = System.currentTimeMillis(),
            defaultPlayStoreUrl = defaultPlayStoreWebUrl(appContext.packageName)
        )
    }

    private suspend fun fetchRemoteVersionPolicy(): RemoteAppVersionPolicy? = withContext(Dispatchers.IO) {
        runCatching {
            val res = pbClient.listRecords(
                collection = "app_config",
                filter = "configKey='${PocketBaseClient.escapeFilter(RemoteAppVersionPolicy.DEFAULT_CONFIG_KEY)}'",
                perPage = 1,
                includeAuth = false
            )
            val obj = res.optJSONArray("items")?.optJSONObject(0) ?: return@runCatching null
            RemoteAppVersionPolicy.fromJson(obj, PocketBaseClient::parseTimestampMillis)
        }.getOrNull()
    }

    private suspend fun fetchPlayUpdateInfo(): AppUpdateInfo? {
        val manager = appUpdateManager ?: return null
        return suspendCancellableCoroutine { cont ->
            try {
                manager.appUpdateInfo
                    .addOnSuccessListener { info ->
                        if (cont.isActive) cont.resume(info)
                    }
                    .addOnFailureListener { err ->
                        Log.d(TAG, "Play appUpdateInfo unavailable: ${err.message}")
                        if (cont.isActive) cont.resume(null)
                    }
            } catch (e: Exception) {
                Log.d(TAG, "Play appUpdateInfo exception: ${e.message}")
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private fun startPlayUpdateFlow(
        info: AppUpdateInfo,
        @AppUpdateType updateType: Int,
        launcher: ActivityResultLauncher<IntentSenderRequest>
    ): Boolean {
        val manager = appUpdateManager ?: return false
        return try {
            val options = AppUpdateOptions.newBuilder(updateType).build()
            manager.startUpdateFlowForResult(info, launcher, options)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start Play update flow: ${e.message}")
            false
        }
    }

    private fun AppUpdateInfo?.toSnapshot(): PlayUpdateSnapshot {
        if (this == null) return PlayUpdateSnapshot()
        val availability = updateAvailability()
        return PlayUpdateSnapshot(
            updateAvailable = availability == UpdateAvailability.UPDATE_AVAILABLE,
            immediateInProgress = availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS,
            downloadedReadyToInstall = installStatus() == InstallStatus.DOWNLOADED,
            availableVersionCode = availableVersionCode(),
            updatePriority = updatePriority(),
            immediateAllowed = isUpdateTypeAllowed(AppUpdateType.IMMEDIATE),
            flexibleAllowed = isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
        )
    }

    companion object {
        private const val TAG = "AppUpdateCoordinator"
        private const val PREFS_NAME = "portal_app_update_prefs"
        private const val KEY_SNOOZED_VERSION = "snoozed_version_code"
        private const val KEY_SNOOZED_UNTIL = "snoozed_until_ms"
        private const val CHECK_THROTTLE_MS = 3 * 60 * 1000L
        private const val SNOOZE_DURATION_MS = 24 * 60 * 60 * 1000L

        fun defaultPlayStoreWebUrl(packageName: String): String =
            "https://play.google.com/store/apps/details?id=$packageName"

        fun openPlayStoreForUpdate(context: Context, customUrl: String = "") {
            val pkg = context.packageName
            val marketIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=$pkg")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(marketIntent)
            } catch (_: ActivityNotFoundException) {
                val fallbackUrl = customUrl.trim().ifBlank { defaultPlayStoreWebUrl(pkg) }
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
