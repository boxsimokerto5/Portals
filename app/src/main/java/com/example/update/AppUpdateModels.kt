package com.example.update

import org.json.JSONObject

data class RemoteAppVersionPolicy(
    val id: String = "",
    val configKey: String = DEFAULT_CONFIG_KEY,
    val minVersionCode: Int = 1,
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "",
    val releaseNotes: String = "",
    val playStoreUrl: String = "",
    val updateEnabled: Boolean = false,
    val updatedAt: Long? = null
) {
    companion object {
        const val DEFAULT_CONFIG_KEY = "android_portal"

        fun fromJson(json: JSONObject, parseTimestamp: (String?) -> Long): RemoteAppVersionPolicy {
            val minVer = json.optInt("minVersionCode", 1).coerceAtLeast(1)
            val latestVer = json.optInt("latestVersionCode", minVer).coerceAtLeast(minVer)
            return RemoteAppVersionPolicy(
                id = json.optString("id", ""),
                configKey = json.optString("configKey", DEFAULT_CONFIG_KEY).ifBlank { DEFAULT_CONFIG_KEY },
                minVersionCode = minVer,
                latestVersionCode = latestVer,
                latestVersionName = json.optString("latestVersionName", "").trim(),
                releaseNotes = json.optString("releaseNotes", "").trim(),
                playStoreUrl = json.optString("playStoreUrl", "").trim(),
                updateEnabled = json.optBoolean("updateEnabled", false),
                updatedAt = json.optString("updated", "").takeIf { it.isNotBlank() }?.let(parseTimestamp)
            )
        }
    }
}

data class PlayUpdateSnapshot(
    val updateAvailable: Boolean = false,
    val immediateInProgress: Boolean = false,
    val downloadedReadyToInstall: Boolean = false,
    val availableVersionCode: Int? = null,
    val updatePriority: Int = 0,
    val immediateAllowed: Boolean = false,
    val flexibleAllowed: Boolean = false
)

sealed interface AppUpdateUiState {
    data object UpToDate : AppUpdateUiState

    data class SoftUpdateAvailable(
        val latestVersionCode: Int,
        val latestVersionName: String,
        val releaseNotes: String,
        val playStoreUrl: String,
        val canUsePlayFlexible: Boolean
    ) : AppUpdateUiState

    data class FlexibleDownloading(
        val progressPercent: Int?
    ) : AppUpdateUiState

    data class FlexibleReadyToInstall(
        val targetVersionCode: Int,
        val latestVersionName: String?
    ) : AppUpdateUiState

    data class ForceUpdateRequired(
        val minVersionCode: Int,
        val latestVersionCode: Int,
        val latestVersionName: String,
        val releaseNotes: String,
        val playStoreUrl: String,
        val canUsePlayImmediate: Boolean
    ) : AppUpdateUiState
}

internal fun resolveAppUpdateUiState(
    currentVersionCode: Int,
    remotePolicy: RemoteAppVersionPolicy?,
    playSnapshot: PlayUpdateSnapshot,
    installDownloadProgress: Int?,
    isDownloadedInSession: Boolean,
    snoozedVersionCode: Int,
    snoozedUntilMillis: Long,
    nowMillis: Long,
    defaultPlayStoreUrl: String
): AppUpdateUiState {
    val effectiveStoreUrl = remotePolicy?.playStoreUrl?.takeIf { it.isNotBlank() } ?: defaultPlayStoreUrl
    val resolvedVersionName = remotePolicy?.latestVersionName?.takeIf { it.isNotBlank() }
        ?: playSnapshot.availableVersionCode?.let { "Build $it" }
        ?: "Terbaru"

    if (playSnapshot.immediateInProgress) {
        val targetCode = maxOf(
            remotePolicy?.latestVersionCode ?: 0,
            playSnapshot.availableVersionCode ?: (currentVersionCode + 1)
        )
        return AppUpdateUiState.ForceUpdateRequired(
            minVersionCode = remotePolicy?.minVersionCode ?: targetCode,
            latestVersionCode = targetCode,
            latestVersionName = resolvedVersionName,
            releaseNotes = remotePolicy?.releaseNotes.orEmpty(),
            playStoreUrl = effectiveStoreUrl,
            canUsePlayImmediate = playSnapshot.immediateAllowed
        )
    }

    val serverActive = remotePolicy != null && remotePolicy.updateEnabled
    val serverForces = serverActive && currentVersionCode < remotePolicy!!.minVersionCode
    val playForces = playSnapshot.updateAvailable &&
        playSnapshot.updatePriority >= 4 &&
        playSnapshot.immediateAllowed

    if (serverForces || playForces) {
        val minVer = if (serverForces) remotePolicy!!.minVersionCode else (playSnapshot.availableVersionCode ?: currentVersionCode + 1)
        val targetVer = maxOf(
            minVer,
            if (serverActive) remotePolicy!!.latestVersionCode else 0,
            playSnapshot.availableVersionCode ?: 0
        )
        return AppUpdateUiState.ForceUpdateRequired(
            minVersionCode = minVer,
            latestVersionCode = targetVer,
            latestVersionName = resolvedVersionName,
            releaseNotes = remotePolicy?.releaseNotes.orEmpty(),
            playStoreUrl = effectiveStoreUrl,
            canUsePlayImmediate = playSnapshot.immediateAllowed && playSnapshot.updateAvailable
        )
    }

    val downloadedReady = isDownloadedInSession || playSnapshot.downloadedReadyToInstall
    val downloadedTargetCode = playSnapshot.availableVersionCode
        ?: remotePolicy?.latestVersionCode
        ?: (currentVersionCode + 1)

    if (downloadedReady) {
        val isSnoozed = snoozedVersionCode == downloadedTargetCode && nowMillis < snoozedUntilMillis
        return if (isSnoozed) {
            AppUpdateUiState.UpToDate
        } else {
            AppUpdateUiState.FlexibleReadyToInstall(
                targetVersionCode = downloadedTargetCode,
                latestVersionName = remotePolicy?.latestVersionName?.takeIf { it.isNotBlank() }
            )
        }
    }

    if (installDownloadProgress != null) {
        return AppUpdateUiState.FlexibleDownloading(progressPercent = installDownloadProgress)
    }

    val serverHasSoftUpdate = serverActive && currentVersionCode < remotePolicy!!.latestVersionCode
    val playHasSoftUpdate = playSnapshot.updateAvailable &&
        playSnapshot.flexibleAllowed &&
        (playSnapshot.availableVersionCode ?: 0) > currentVersionCode

    if (serverHasSoftUpdate || playHasSoftUpdate) {
        val targetCode = maxOf(
            if (serverHasSoftUpdate) remotePolicy!!.latestVersionCode else 0,
            if (playHasSoftUpdate) (playSnapshot.availableVersionCode ?: 0) else 0
        )
        val isSnoozed = snoozedVersionCode == targetCode && nowMillis < snoozedUntilMillis
        if (!isSnoozed) {
            return AppUpdateUiState.SoftUpdateAvailable(
                latestVersionCode = targetCode,
                latestVersionName = resolvedVersionName,
                releaseNotes = remotePolicy?.releaseNotes.orEmpty(),
                playStoreUrl = effectiveStoreUrl,
                canUsePlayFlexible = playHasSoftUpdate
            )
        }
    }

    return AppUpdateUiState.UpToDate
}
