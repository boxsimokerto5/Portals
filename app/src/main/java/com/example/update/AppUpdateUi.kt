package com.example.update

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.pocketbase.PocketBaseClient
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldPrimaryContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import kotlinx.coroutines.launch

@Composable
fun AppUpdateHost(
    pbClient: PocketBaseClient,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val coordinator = remember(context, pbClient) { AppUpdateCoordinator(context, pbClient) }

    val uiState by coordinator.uiState.collectAsStateWithLifecycle()
    val isChecking by coordinator.isChecking.collectAsStateWithLifecycle()

    val updateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) {
        scope.launch {
            coordinator.checkForUpdates(forceRefresh = true)
        }
    }

    DisposableEffect(coordinator) {
        coordinator.registerListener()
        onDispose {
            coordinator.unregisterListener()
        }
    }

    LaunchedEffect(coordinator) {
        coordinator.checkForUpdates(forceRefresh = true, activityLauncher = updateLauncher)
    }

    DisposableEffect(lifecycleOwner, coordinator) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    coordinator.checkForUpdates(forceRefresh = false, activityLauncher = updateLauncher)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        content()

        val showFloatingBanner = uiState is AppUpdateUiState.SoftUpdateAvailable ||
            uiState is AppUpdateUiState.FlexibleDownloading ||
            uiState is AppUpdateUiState.FlexibleReadyToInstall

        AnimatedVisibility(
            visible = showFloatingBanner,
            enter = slideInVertically(
                initialOffsetY = { -it },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { -it },
                animationSpec = spring(stiffness = Spring.StiffnessMedium)
            ) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(max = 520.dp)
        ) {
            SoftUpdateFloatingCard(
                uiState = uiState,
                onPrimaryAction = {
                    coordinator.triggerPrimaryUpdateAction(context, updateLauncher)
                },
                onDismiss = {
                    coordinator.snoozeOptionalUpdate()
                }
            )
        }

        if (uiState is AppUpdateUiState.ForceUpdateRequired) {
            val forceState = uiState as AppUpdateUiState.ForceUpdateRequired
            ForceUpdateOverlay(
                state = forceState,
                isChecking = isChecking,
                onUpdateNow = {
                    coordinator.triggerPrimaryUpdateAction(context, updateLauncher)
                },
                onRecheck = {
                    scope.launch {
                        coordinator.checkForUpdates(forceRefresh = true, activityLauncher = updateLauncher)
                    }
                }
            )
        }
    }
}

@Composable
private fun SoftUpdateFloatingCard(
    uiState: AppUpdateUiState,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("soft_update_banner")
    ) {
        when (uiState) {
            is AppUpdateUiState.SoftUpdateAvailable -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(EmeraldPrimaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = "Pembaruan tersedia",
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Versi ${uiState.latestVersionName} tersedia",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = uiState.releaseNotes.ifBlank {
                                if (uiState.canUsePlayFlexible) "Unduh di latar belakang tanpa mengganggu aktivitas."
                                else "Perbarui di Google Play untuk fitur & kestabilan terbaru."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onPrimaryAction,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("soft_update_action_btn")
                    ) {
                        Text(
                            text = "Update",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("soft_update_dismiss_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Nanti saja",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            is AppUpdateUiState.FlexibleDownloading -> {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDownload,
                            contentDescription = "Mengunduh pembaruan",
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if ((uiState.progressPercent ?: 0) > 0) {
                                "Mengunduh pembaruan (${uiState.progressPercent}%)..."
                            } else {
                                "Mengunduh pembaruan di latar belakang..."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (uiState.progressPercent != null && uiState.progressPercent > 0) {
                        LinearProgressIndicator(
                            progress = { uiState.progressPercent / 100f },
                            color = EmeraldPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    } else {
                        LinearProgressIndicator(
                            color = EmeraldPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }

            is AppUpdateUiState.FlexibleReadyToInstall -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(StatusHadirBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Pembaruan siap dipasang",
                            tint = StatusHadir,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pembaruan siap dipasang",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = uiState.latestVersionName?.let { "Versi $it sudah selesai diunduh." }
                                ?: "Mulai ulang singkat untuk memasang versi baru.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onPrimaryAction,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusHadir),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("soft_update_install_btn")
                    ) {
                        Text(
                            text = "Pasang",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("soft_update_install_dismiss_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Nanti",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            else -> Unit
        }
    }
}

@Composable
private fun ForceUpdateOverlay(
    state: AppUpdateUiState.ForceUpdateRequired,
    isChecking: Boolean,
    onUpdateNow: () -> Unit,
    onRecheck: () -> Unit
) {
    BackHandler(enabled = true) {
        // Mandatory update cannot be bypassed with Back button
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .testTag("force_update_screen")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(EmeraldPrimary, EmeraldBright)
                            )
                        )
                ) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = "Pembaruan aplikasi wajib",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Text(
                    text = "Pembaruan Penting Tersedia",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Agar layanan Portal Sekolah tetap aman dan sinkron dengan server terbaru, silakan perbarui aplikasi ke versi terbaru di Google Play.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Column {
                            Text(
                                text = "Versi Terpasang",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Versi Baru",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary
                            )
                            Text(
                                text = "v${state.latestVersionName} (${state.latestVersionCode})",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPrimary
                            )
                        }
                    }
                }

                if (state.releaseNotes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldPrimaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = "Catatan Pembaruan",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = state.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onUpdateNow,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("force_update_action_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Perbarui Sekarang",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                TextButton(
                    onClick = onRecheck,
                    enabled = !isChecking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("force_update_recheck_btn")
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Memeriksa versi...")
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sudah Update? Cek Ulang")
                    }
                }
            }
        }
    }
}

@Composable
fun AppVersionControlSheet(
    initialPolicy: RemoteAppVersionPolicy?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        minVersionCode: Int,
        latestVersionCode: Int,
        latestVersionName: String,
        releaseNotes: String,
        playStoreUrl: String,
        updateEnabled: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val defaultStoreUrl = remember(context) {
        AppUpdateCoordinator.defaultPlayStoreWebUrl(context.packageName)
    }

    var updateEnabled by remember(initialPolicy) {
        mutableStateOf(initialPolicy?.updateEnabled ?: false)
    }
    var minVerText by remember(initialPolicy) {
        mutableStateOf((initialPolicy?.minVersionCode ?: BuildConfig.VERSION_CODE).toString())
    }
    var latestVerText by remember(initialPolicy) {
        mutableStateOf((initialPolicy?.latestVersionCode ?: BuildConfig.VERSION_CODE).toString())
    }
    var latestVerName by remember(initialPolicy) {
        mutableStateOf(initialPolicy?.latestVersionName?.ifBlank { null } ?: BuildConfig.VERSION_NAME)
    }
    var releaseNotes by remember(initialPolicy) {
        mutableStateOf(initialPolicy?.releaseNotes.orEmpty())
    }
    var playStoreUrl by remember(initialPolicy, defaultStoreUrl) {
        mutableStateOf(initialPolicy?.playStoreUrl?.ifBlank { null } ?: defaultStoreUrl)
    }
    var formError by remember { mutableStateOf<String?>(null) }

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = "Kontrol Update Aplikasi",
        subtitle = "Atur versi wajib & opsional Play Store tanpa mengganggu pengguna saat rilis bertahap"
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Text(
                    text = "Aplikasi Saat Ini: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tips aman: aktifkan sakelar setelah rilis di Google Play berstatus Live 100% agar pengguna tidak terkunci sebelum tombol Update muncul.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Aktifkan Pengecekan Update",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (updateEnabled) "Aktif — klien memeriksa batas versi ini" else "Nonaktif — semua pengguna bebas masuk",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = updateEnabled,
                    onCheckedChange = { updateEnabled = it },
                    modifier = Modifier.testTag("sa_update_enabled_switch")
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = minVerText,
                onValueChange = { minVerText = it.filter(Char::isDigit) },
                label = { Text("Min VersionCode (Wajib)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("sa_update_min_ver_input")
            )
            OutlinedTextField(
                value = latestVerText,
                onValueChange = { latestVerText = it.filter(Char::isDigit) },
                label = { Text("Latest VersionCode") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("sa_update_latest_ver_input")
            )
        }

        OutlinedTextField(
            value = latestVerName,
            onValueChange = { latestVerName = it },
            label = { Text("Nama Versi Terbaru (mis. 1.2.0)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = releaseNotes,
            onValueChange = { releaseNotes = it },
            label = { Text("Catatan Rilis Singkat (opsional)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = playStoreUrl,
            onValueChange = { playStoreUrl = it },
            label = { Text("URL Google Play Store") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (!formError.isNullOrBlank()) {
            Text(
                text = formError!!,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
            Button(
                onClick = {
                    val minVer = minVerText.toIntOrNull()
                    val latestVer = latestVerText.toIntOrNull()
                    if (minVer == null || minVer < 1) {
                        formError = "Min VersionCode harus angka >= 1."
                        return@Button
                    }
                    if (latestVer == null || latestVer < minVer) {
                        formError = "Latest VersionCode harus >= Min VersionCode."
                        return@Button
                    }
                    formError = null
                    onSave(
                        minVer,
                        latestVer,
                        latestVerName.trim().ifBlank { "1.0" },
                        releaseNotes.trim(),
                        playStoreUrl.trim().ifBlank { defaultStoreUrl },
                        updateEnabled
                    )
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("sa_update_save_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Simpan Kebijakan")
                }
            }
        }
    }
}
