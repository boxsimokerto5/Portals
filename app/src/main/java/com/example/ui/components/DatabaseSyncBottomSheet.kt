package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.pocketbase.PocketBaseSchemaSyncService
import com.example.data.pocketbase.SchemaSyncReport
import com.example.data.pocketbase.SuperuserDbSession
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import kotlinx.coroutines.launch

@Composable
fun DatabaseSyncBottomSheet(
    defaultServerUrl: String,
    onDismiss: () -> Unit,
    onSyncCompleted: (SchemaSyncReport) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val syncService = remember { PocketBaseSchemaSyncService() }

    var serverUrl by remember { mutableStateOf(defaultServerUrl) }
    var dbEmail by remember { mutableStateOf("") }
    var dbPassword by remember { mutableStateOf("") }
    var showDbPassword by remember { mutableStateOf(false) }

    var superuserSession by remember { mutableStateOf<SuperuserDbSession?>(null) }
    var linkSuperadmin by remember { mutableStateOf(true) }
    var appSuperadminPassword by remember { mutableStateOf("") }
    var showAppPassword by remember { mutableStateOf(false) }

    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var syncReport by remember { mutableStateOf<SchemaSyncReport?>(null) }

    fun closeAndClear() {
        superuserSession = null
        dbPassword = ""
        appSuperadminPassword = ""
        onDismiss()
    }

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) closeAndClear() },
        title = when {
            syncReport != null -> "Sinkronisasi Skema Selesai"
            superuserSession != null -> "Sinkronisasi Tabel PocketBase"
            else -> "Login Database PocketBase"
        },
        subtitle = when {
            syncReport != null -> "Seluruh koleksi multi-tenant siap dipakai"
            superuserSession != null -> "Terhubung sebagai Superuser • deleteMissing = false (Data aman)"
            else -> "Masuk dengan akun Superuser (_superusers) VPS untuk sinkron otomatis"
        }
    ) {
        val currentReport = syncReport
        val currentSuperuser = superuserSession

        when {
            currentReport != null -> {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = StatusHadirBg,
                    border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = StatusHadir,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = "Skema Database Berhasil Disinkron!",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusHadir
                                )
                                Text(
                                    text = currentReport.serverUrl.removePrefix("https://"),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(
                                text = "${currentReport.createdCollections.size} Tabel Baru",
                                textColor = StatusIzin,
                                backgroundColor = StatusIzinBg
                            )
                            StatusPill(
                                text = "${currentReport.updatedCollections.size} Diperbarui",
                                textColor = StatusHadir,
                                backgroundColor = Color.White
                            )
                        }

                        Text(
                            text = currentReport.superadminAccountNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (currentReport.repairedProfilesNote.isNotBlank()) {
                            Text(
                                text = currentReport.repairedProfilesNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                val allSynced = currentReport.createdCollections + currentReport.updatedCollections
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = "Daftar Tabel Tersinkron (${allSynced.size}):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = allSynced.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = {
                        onSyncCompleted(currentReport)
                        closeAndClear()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("sync_done_button")
                ) {
                    Text("Selesai")
                }
            }

            currentSuperuser != null -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StatusHadirBg.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDone,
                            contentDescription = null,
                            tint = StatusHadir
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Superuser: ${currentSuperuser.email}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = StatusHadir,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Tabel aktif di VPS saat ini: ${currentSuperuser.existingCollectionNames.size} koleksi",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = "Pratinjau Skema Codebase (${currentSuperuser.schemaPreviews.size} Koleksi)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        currentSuperuser.schemaPreviews.forEach { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Storage,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${item.fieldCount} field",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    StatusPill(
                                        text = if (item.alreadyExists) "Perbarui" else "Baru",
                                        textColor = if (item.alreadyExists) StatusHadir else StatusIzin,
                                        backgroundColor = if (item.alreadyExists) StatusHadirBg else StatusIzinBg
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = linkSuperadmin,
                                onCheckedChange = { linkSuperadmin = it }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tautkan akun superadmin@portalsekolah.id",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Otomatis mendaftarkan ke tabel app_superadmins setelah tabel selesai dibuat.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (linkSuperadmin) {
                            OutlinedTextField(
                                value = appSuperadminPassword,
                                onValueChange = { appSuperadminPassword = it; errorMessage = null },
                                label = { Text("Set / Ubah Sandi Akun 'superadmin' (Opsional)") },
                                placeholder = { Text("Isi untuk buat/ubah sandi (min. 8 karakter)") },
                                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { showAppPassword = !showAppPassword }) {
                                        Icon(
                                            imageVector = if (showAppPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = null
                                        )
                                    }
                                },
                                visualTransformation = if (showAppPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    ErrorBannerBox(errorMessage.orEmpty())
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            superuserSession = null
                            errorMessage = null
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(0.9f)
                            .heightIn(min = 50.dp)
                    ) {
                        Text("Ganti Akun")
                    }
                    Button(
                        onClick = {
                            if (isBusy) return@Button
                            errorMessage = null
                            scope.launch {
                                isBusy = true
                                syncService.syncSchemaToDatabase(
                                    context = context,
                                    superuser = currentSuperuser,
                                    linkOrCreateAppSuperadmin = linkSuperadmin,
                                    appSuperadminPassword = appSuperadminPassword.trim().ifBlank { null }
                                ).onSuccess { report ->
                                    syncReport = report
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "Gagal menyinkronkan skema PocketBase."
                                }
                                isBusy = false
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 50.dp)
                            .testTag("sync_execute_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Menyinkron...")
                        } else {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sinkron Sekarang")
                        }
                    }
                }
            }

            else -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StatusIzinBg.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, StatusIzin.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(Icons.Filled.CloudSync, contentDescription = null, tint = StatusIzin)
                        Text(
                            text = "Gunakan email & sandi admin panel PocketBase Anda (koleksi _superusers). Kredensial tidak disimpan di perangkat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it; errorMessage = null },
                    label = { Text("URL Server PocketBase") },
                    leadingIcon = { Icon(Icons.Filled.Dns, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("db_sync_url_input")
                )

                OutlinedTextField(
                    value = dbEmail,
                    onValueChange = { dbEmail = it; errorMessage = null },
                    label = { Text("Email Superuser PocketBase") },
                    placeholder = { Text("admin@domain.com") },
                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("db_sync_email_input")
                )

                OutlinedTextField(
                    value = dbPassword,
                    onValueChange = { dbPassword = it; errorMessage = null },
                    label = { Text("Kata Sandi Superuser PocketBase") },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showDbPassword = !showDbPassword }) {
                            Icon(
                                imageVector = if (showDbPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showDbPassword) "Sembunyikan sandi" else "Tampilkan sandi"
                            )
                        }
                    },
                    visualTransformation = if (showDbPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("db_sync_password_input")
                )

                if (!errorMessage.isNullOrBlank()) {
                    ErrorBannerBox(errorMessage.orEmpty())
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { closeAndClear() },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(0.85f)
                            .heightIn(min = 50.dp)
                    ) {
                        Text("Batal")
                    }
                    Button(
                        onClick = {
                            if (isBusy) return@Button
                            errorMessage = null
                            scope.launch {
                                isBusy = true
                                syncService.authenticateSuperuser(
                                    context = context,
                                    rawServerUrl = serverUrl,
                                    email = dbEmail,
                                    password = dbPassword
                                ).onSuccess { dbSession ->
                                    superuserSession = dbSession
                                    dbPassword = ""
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "Gagal login ke database PocketBase."
                                }
                                isBusy = false
                            }
                        },
                        enabled = !isBusy && serverUrl.isNotBlank() && dbEmail.isNotBlank() && dbPassword.isNotEmpty(),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 50.dp)
                            .testTag("db_sync_login_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Menghubungkan...")
                        } else {
                            Text("Login Database")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorBannerBox(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = StatusAlphaBg,
        border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = StatusAlpha,
            modifier = Modifier.padding(12.dp)
        )
    }
}
