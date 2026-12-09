package com.example.auth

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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PortalRole
import com.example.data.pocketbase.PocketBaseClient
import com.example.data.pocketbase.PocketBaseSession
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import kotlinx.coroutines.launch

internal fun validateOwnPasswordChange(
    oldPassword: String,
    newPassword: String,
    confirmPassword: String
): String? = when {
    oldPassword.isEmpty() -> "Masukkan kata sandi Anda saat ini."
    newPassword.length < 8 -> "Kata sandi baru minimal harus 8 karakter."
    newPassword == oldPassword -> "Kata sandi baru harus berbeda dari kata sandi saat ini."
    confirmPassword != newPassword -> "Konfirmasi kata sandi baru tidak cocok."
    else -> null
}

@Composable
fun ChangeOwnPasswordSheet(
    pbClient: PocketBaseClient,
    session: PocketBaseSession?,
    onDismiss: () -> Unit,
    onPasswordChanged: (PocketBaseSession) -> Unit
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

    val roleLabel = PortalRole.fromRaw(session?.role).label
    val minLengthMet = newPassword.length >= 8
    val differentFromOld = newPassword.isNotEmpty() && newPassword != oldPassword
    val matchesConfirm = confirmPassword.isNotEmpty() && newPassword == confirmPassword

    PortalModalBottomSheet(
        onDismiss = { if (!isSubmitting) onDismiss() },
        title = "Ganti Kata Sandi",
        subtitle = "Perbarui kata sandi akun Anda secara aman. Sesi login akan langsung disegarkan."
    ) {
        if (session != null) {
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
        }

        OutlinedTextField(
            value = oldPassword,
            onValueChange = { oldPassword = it; errorMessage = null },
            label = { Text("Kata Sandi Saat Ini") },
            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = { showOldPassword = !showOldPassword }) {
                    Icon(
                        imageVector = if (showOldPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (showOldPassword) "Sembunyikan sandi saat ini" else "Tampilkan sandi saat ini"
                    )
                }
            },
            visualTransformation = if (showOldPassword) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            enabled = !isSubmitting,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("change_pw_old_input")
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
            enabled = !isSubmitting,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("change_pw_new_input")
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
            enabled = !isSubmitting,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("change_pw_confirm_input")
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ChangePasswordRuleRow(met = minLengthMet, text = "Minimal 8 karakter")
            ChangePasswordRuleRow(met = differentFromOld, text = "Berbeda dari kata sandi saat ini")
            ChangePasswordRuleRow(met = matchesConfirm, text = "Konfirmasi kata sandi cocok")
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

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
            Button(
                onClick = {
                    val validationError = validateOwnPasswordChange(oldPassword, newPassword, confirmPassword)
                    if (validationError != null) {
                        errorMessage = validationError
                        return@Button
                    }
                    scope.launch {
                        isSubmitting = true
                        errorMessage = null
                        pbClient.changeOwnPassword(oldPassword, newPassword)
                            .onSuccess { updated ->
                                onPasswordChanged(updated)
                            }
                            .onFailure { ex ->
                                val rawMsg = ex.message.orEmpty()
                                errorMessage = if (rawMsg.contains("awal", ignoreCase = true)) {
                                    "Kata sandi saat ini tidak sesuai. Periksa kembali kata sandi Anda."
                                } else {
                                    rawMsg.ifBlank { "Gagal memperbarui kata sandi." }
                                }
                            }
                        isSubmitting = false
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("change_pw_submit_btn")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Menyimpan...")
                } else {
                    Text("Simpan Sandi", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ChangePasswordRuleRow(met: Boolean, text: String) {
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
