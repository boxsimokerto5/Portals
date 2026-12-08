package com.example.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PortalRole
import com.example.data.pocketbase.PocketBaseClient
import com.example.data.pocketbase.PocketBaseSession
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StarPillBg
import com.example.ui.theme.StarPillText
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import kotlinx.coroutines.launch

@Composable
fun ForceChangePasswordScreen(
    pbClient: PocketBaseClient,
    session: PocketBaseSession,
    onPasswordChanged: (PocketBaseSession) -> Unit,
    onSignedOut: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showOldPassword by remember { mutableStateOf(false) }
    var showNewPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val roleLabel = PortalRole.fromRaw(session.role).label
    val minLengthMet = newPassword.length >= 8
    val differentFromOld = newPassword.isNotEmpty() && newPassword != oldPassword
    val matchesConfirm = confirmPassword.isNotEmpty() && newPassword == confirmPassword

    Scaffold { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // Hero Gradient Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color(0xFF006629),
                                    0.6f to MaterialTheme.colorScheme.primary,
                                    0.88f to EmeraldBright.copy(alpha = 0.45f),
                                    1.0f to MaterialTheme.colorScheme.background
                                )
                            )
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        StatusPill(
                            text = "KEAMANAN LOGIN PERTAMA",
                            textColor = StarPillText,
                            backgroundColor = StarPillBg
                        )

                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            border = BorderStroke(3.dp, Color(0xFFBBF7D0)),
                            shadowElevation = 6.dp,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = Icons.Filled.LockReset,
                                    contentDescription = "Wajib Ganti Kata Sandi",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Buat Kata Sandi Baru",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Demi keamanan akun sekolah, ganti kata sandi awal sebelum masuk ke dasbor.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD1FAE5),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Elevated Overlapping Card
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .offset(y = (-24).dp)
                        .padding(horizontal = 16.dp)
                        .navigationBarsPadding()
                ) {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(18.dp)
                        ) {
                            // Active account summary chip
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = StatusHadirBg,
                                border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Shield,
                                        contentDescription = null,
                                        tint = StatusHadir,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = session.displayName.ifBlank { session.email },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF065F46),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                append(roleLabel)
                                                if (session.schoolName.isNotBlank()) {
                                                    append(" • ").append(session.schoolName)
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusHadir,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (session.email.isNotBlank()) {
                                            Text(
                                                text = session.email,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                color = Color(0xFF047857),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = oldPassword,
                                onValueChange = { oldPassword = it; errorMessage = null },
                                label = { Text("Kata Sandi Awal (dari Admin/Superadmin)") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { showOldPassword = !showOldPassword }) {
                                        Icon(
                                            imageVector = if (showOldPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showOldPassword) "Sembunyikan sandi awal" else "Tampilkan sandi awal"
                                        )
                                    }
                                },
                                visualTransformation = if (showOldPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("force_old_password_input")
                            )

                            OutlinedTextField(
                                value = newPassword,
                                onValueChange = { newPassword = it; errorMessage = null },
                                label = { Text("Kata Sandi Baru (min. 8 karakter)") },
                                leadingIcon = { Icon(Icons.Filled.LockReset, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { showNewPassword = !showNewPassword }) {
                                        Icon(
                                            imageVector = if (showNewPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showNewPassword) "Sembunyikan sandi baru" else "Tampilkan sandi baru"
                                        )
                                    }
                                },
                                visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("force_new_password_input")
                            )

                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it; errorMessage = null },
                                label = { Text("Ulangi Kata Sandi Baru") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { showConfirmPassword = !showConfirmPassword }) {
                                        Icon(
                                            imageVector = if (showConfirmPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showConfirmPassword) "Sembunyikan konfirmasi sandi" else "Tampilkan konfirmasi sandi"
                                        )
                                    }
                                },
                                visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("force_confirm_password_input")
                            )

                            // Password requirement checklist
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                PasswordRuleRow(
                                    met = minLengthMet,
                                    text = "Minimal 8 karakter"
                                )
                                PasswordRuleRow(
                                    met = differentFromOld,
                                    text = "Berbeda dari kata sandi awal"
                                )
                                PasswordRuleRow(
                                    met = matchesConfirm,
                                    text = "Konfirmasi kata sandi cocok"
                                )
                            }

                            errorMessage?.let { err ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StatusAlphaBg,
                                    border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusAlpha,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    when {
                                        oldPassword.isEmpty() -> {
                                            errorMessage = "Masukkan kata sandi awal yang Anda gunakan untuk masuk."
                                        }
                                        !minLengthMet -> {
                                            errorMessage = "Kata sandi baru minimal harus 8 karakter."
                                        }
                                        !differentFromOld -> {
                                            errorMessage = "Kata sandi baru harus berbeda dari kata sandi awal."
                                        }
                                        !matchesConfirm -> {
                                            errorMessage = "Konfirmasi kata sandi baru tidak cocok."
                                        }
                                        else -> {
                                            scope.launch {
                                                isSubmitting = true
                                                errorMessage = null
                                                pbClient.changeOwnPassword(oldPassword, newPassword)
                                                    .onSuccess { updated ->
                                                        onPasswordChanged(updated)
                                                    }
                                                    .onFailure { ex ->
                                                        errorMessage = ex.message ?: "Gagal memperbarui kata sandi."
                                                    }
                                                isSubmitting = false
                                            }
                                        }
                                    }
                                },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("force_save_password_button")
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Menyimpan Kata Sandi...")
                                } else {
                                    Text(
                                        text = "Simpan Kata Sandi & Masuk",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = onSignedOut,
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("force_sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Keluar & Ganti Akun")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun PasswordRuleRow(met: Boolean, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = if (met) StatusHadir else MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (met) StatusHadir else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (met) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
