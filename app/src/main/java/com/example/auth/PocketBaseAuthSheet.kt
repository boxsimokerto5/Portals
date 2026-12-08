package com.example.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.pocketbase.PocketBaseClient
import com.example.data.pocketbase.PocketBaseSession
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import kotlinx.coroutines.launch

private enum class AuthSheetMode {
    LOGIN,
    REGISTER_SCHOOL
}

@Composable
fun PocketBaseAuthSheet(
    pbClient: PocketBaseClient,
    onDismiss: () -> Unit,
    onAuthSuccess: (PocketBaseSession) -> Unit
) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(AuthSheetMode.LOGIN) }

    var emailOrUsername by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    // School Admin Registration fields
    var adminName by remember { mutableStateOf("") }
    var schoolName by remember { mutableStateOf("") }
    var schoolCode by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val previewSchoolCode = remember(schoolCode, schoolName) {
        if (schoolCode.isNotBlank()) PocketBaseClient.normalizeSchoolCode(schoolCode)
        else if (schoolName.isNotBlank()) PocketBaseClient.normalizeSchoolCode(schoolName)
        else "SDN-NUSANTARA-01"
    }

    PortalModalBottomSheet(
        onDismiss = { if (!isLoading) onDismiss() },
        title = if (mode == AuthSheetMode.LOGIN) "Masuk Akun PocketBase" else "Daftar Admin Sekolah",
        subtitle = "Terhubung langsung ke server multi-tenant Portal Sekolah Indonesia"
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = StatusHadirBg.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Dns,
                    contentDescription = null,
                    tint = StatusHadir,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = pbClient.baseUrl.removePrefix("https://"),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                    fontWeight = FontWeight.SemiBold,
                    color = StatusHadir
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(4.dp)
            ) {
                AuthModeTab(
                    label = "Masuk Akun",
                    selected = mode == AuthSheetMode.LOGIN,
                    onClick = {
                        if (!isLoading) {
                            mode = AuthSheetMode.LOGIN
                            errorMessage = null
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pb_auth_tab_login")
                )
                AuthModeTab(
                    label = "Daftar Sekolah",
                    selected = mode == AuthSheetMode.REGISTER_SCHOOL,
                    onClick = {
                        if (!isLoading) {
                            mode = AuthSheetMode.REGISTER_SCHOOL
                            errorMessage = null
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pb_auth_tab_register")
                )
            }
        }

        if (mode == AuthSheetMode.REGISTER_SCHOOL) {
            OutlinedTextField(
                value = adminName,
                onValueChange = { adminName = it; errorMessage = null },
                label = { Text("Nama Admin Sekolah / Kepsek") },
                placeholder = { Text("Contoh: Drs. Ahmad Fauzi") },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pb_register_name")
            )

            OutlinedTextField(
                value = schoolName,
                onValueChange = { schoolName = it; errorMessage = null },
                label = { Text("Nama Sekolah") },
                placeholder = { Text("Contoh: SDN Nusantara 01 Surabaya") },
                leadingIcon = { Icon(Icons.Filled.School, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pb_register_school")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = schoolCode,
                    onValueChange = { schoolCode = it.uppercase(); errorMessage = null },
                    label = { Text("Kode Sekolah") },
                    placeholder = { Text(previewSchoolCode) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .weight(1.1f)
                        .testTag("pb_register_school_code")
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it; errorMessage = null },
                    label = { Text("Kota") },
                    placeholder = { Text("Surabaya") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("pb_register_city")
                )
            }
        }

        OutlinedTextField(
            value = emailOrUsername,
            onValueChange = { emailOrUsername = it; errorMessage = null },
            label = { Text(if (mode == AuthSheetMode.LOGIN) "Username atau Email" else "Email Admin Sekolah") },
            placeholder = { Text(if (mode == AuthSheetMode.LOGIN) "superadmin / guru@sekolah.sch.id" else "admin@sekolah.sch.id") },
            leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pb_auth_email")
        )

        OutlinedTextField(
            value = password,
            onValueChange = { password = it; errorMessage = null },
            label = { Text(if (mode == AuthSheetMode.LOGIN) "Kata Sandi" else "Kata Sandi (min. 8 karakter)") },
            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (showPassword) "Sembunyikan kata sandi" else "Tampilkan kata sandi"
                    )
                }
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pb_auth_password")
        )

        if (!errorMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusAlphaBg,
                border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusAlpha,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isLoading,
                modifier = Modifier
                    .weight(0.9f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }

            Button(
                onClick = {
                    if (isLoading) return@Button
                    errorMessage = null
                    scope.launch {
                        isLoading = true
                        val result = if (mode == AuthSheetMode.LOGIN) {
                            pbClient.signInWithPassword(identity = emailOrUsername, password = password)
                        } else {
                            pbClient.registerSchoolAdmin(
                                adminName = adminName,
                                email = emailOrUsername,
                                password = password,
                                schoolName = schoolName,
                                schoolCode = schoolCode,
                                city = city
                            )
                        }
                        isLoading = false
                        result.onSuccess { session ->
                            onAuthSuccess(session)
                        }.onFailure { err ->
                            errorMessage = err.message ?: "Gagal terhubung ke server PocketBase."
                        }
                    }
                },
                enabled = !isLoading && emailOrUsername.isNotBlank() && password.isNotBlank() &&
                    (mode == AuthSheetMode.LOGIN || (adminName.isNotBlank() && schoolName.isNotBlank())),
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 48.dp)
                    .testTag("pb_auth_submit_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Menghubungkan...")
                } else {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (mode == AuthSheetMode.LOGIN) "Masuk" else "Daftar Sekolah")
                }
            }
        }
    }
}

@Composable
private fun AuthModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0f),
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .padding(horizontal = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
