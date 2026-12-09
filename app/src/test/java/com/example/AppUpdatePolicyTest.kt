package com.example

import com.example.update.AppUpdateUiState
import com.example.update.PlayUpdateSnapshot
import com.example.update.RemoteAppVersionPolicy
import com.example.update.resolveAppUpdateUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdatePolicyTest {

    private val storeUrl = "https://play.google.com/store/apps/details?id=com.portalsekolah.gecckocreator"

    @Test
    fun `disabled remote policy does not disturb user`() {
        val policy = RemoteAppVersionPolicy(
            minVersionCode = 5,
            latestVersionCode = 10,
            latestVersionName = "2.0.0",
            updateEnabled = false
        )
        val result = resolveAppUpdateUiState(
            currentVersionCode = 1,
            remotePolicy = policy,
            playSnapshot = PlayUpdateSnapshot(),
            installDownloadProgress = null,
            isDownloadedInSession = false,
            snoozedVersionCode = 0,
            snoozedUntilMillis = 0L,
            nowMillis = 1_000L,
            defaultPlayStoreUrl = storeUrl
        )
        assertEquals(AppUpdateUiState.UpToDate, result)
    }

    @Test
    fun `version below minVersionCode requires force update even if snoozed`() {
        val policy = RemoteAppVersionPolicy(
            minVersionCode = 3,
            latestVersionCode = 4,
            latestVersionName = "1.3.0",
            releaseNotes = "Pembaruan keamanan penting",
            updateEnabled = true
        )
        val result = resolveAppUpdateUiState(
            currentVersionCode = 2,
            remotePolicy = policy,
            playSnapshot = PlayUpdateSnapshot(),
            installDownloadProgress = null,
            isDownloadedInSession = false,
            snoozedVersionCode = 4,
            snoozedUntilMillis = 999_999_999L,
            nowMillis = 1_000L,
            defaultPlayStoreUrl = storeUrl
        )
        assertTrue(result is AppUpdateUiState.ForceUpdateRequired)
        val force = result as AppUpdateUiState.ForceUpdateRequired
        assertEquals(3, force.minVersionCode)
        assertEquals(4, force.latestVersionCode)
        assertEquals("1.3.0", force.latestVersionName)
    }

    @Test
    fun `optional update respects 24h snooze and wakes for newer version`() {
        val policy = RemoteAppVersionPolicy(
            minVersionCode = 1,
            latestVersionCode = 3,
            latestVersionName = "1.2.0",
            updateEnabled = true
        )

        val shownFirst = resolveAppUpdateUiState(
            currentVersionCode = 2,
            remotePolicy = policy,
            playSnapshot = PlayUpdateSnapshot(),
            installDownloadProgress = null,
            isDownloadedInSession = false,
            snoozedVersionCode = 0,
            snoozedUntilMillis = 0L,
            nowMillis = 10_000L,
            defaultPlayStoreUrl = storeUrl
        )
        assertTrue(shownFirst is AppUpdateUiState.SoftUpdateAvailable)

        val snoozedSameVersion = resolveAppUpdateUiState(
            currentVersionCode = 2,
            remotePolicy = policy,
            playSnapshot = PlayUpdateSnapshot(),
            installDownloadProgress = null,
            isDownloadedInSession = false,
            snoozedVersionCode = 3,
            snoozedUntilMillis = 100_000L,
            nowMillis = 50_000L,
            defaultPlayStoreUrl = storeUrl
        )
        assertEquals(AppUpdateUiState.UpToDate, snoozedSameVersion)

        val newerVersionArrived = resolveAppUpdateUiState(
            currentVersionCode = 2,
            remotePolicy = policy.copy(latestVersionCode = 4, latestVersionName = "1.3.0"),
            playSnapshot = PlayUpdateSnapshot(),
            installDownloadProgress = null,
            isDownloadedInSession = false,
            snoozedVersionCode = 3,
            snoozedUntilMillis = 100_000L,
            nowMillis = 50_000L,
            defaultPlayStoreUrl = storeUrl
        )
        assertTrue(newerVersionArrived is AppUpdateUiState.SoftUpdateAvailable)
    }

    @Test
    fun `play immediate in progress and flexible downloaded states resolve cleanly`() {
        val immediate = resolveAppUpdateUiState(
            currentVersionCode = 1,
            remotePolicy = null,
            playSnapshot = PlayUpdateSnapshot(
                immediateInProgress = true,
                availableVersionCode = 2,
                immediateAllowed = true
            ),
            installDownloadProgress = null,
            isDownloadedInSession = false,
            snoozedVersionCode = 0,
            snoozedUntilMillis = 0L,
            nowMillis = 1_000L,
            defaultPlayStoreUrl = storeUrl
        )
        assertTrue(immediate is AppUpdateUiState.ForceUpdateRequired)

        val readyToInstall = resolveAppUpdateUiState(
            currentVersionCode = 1,
            remotePolicy = null,
            playSnapshot = PlayUpdateSnapshot(
                downloadedReadyToInstall = true,
                availableVersionCode = 2
            ),
            installDownloadProgress = null,
            isDownloadedInSession = true,
            snoozedVersionCode = 0,
            snoozedUntilMillis = 0L,
            nowMillis = 1_000L,
            defaultPlayStoreUrl = storeUrl
        )
        assertTrue(readyToInstall is AppUpdateUiState.FlexibleReadyToInstall)
    }
}
