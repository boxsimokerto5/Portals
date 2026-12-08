package com.example.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.SchoolRegistration
import com.example.data.pocketbase.PocketBaseClient
import com.example.data.repository.MultiTenantRepository
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg
import kotlinx.coroutines.launch
import java.net.URLEncoder

const val SUPERADMIN_WA_LOCAL = "085755735676"

fun formatIndoWhatsAppNumber(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return when {
        digits.startsWith("62") -> digits
        digits.startsWith("0") -> "62" + digits.drop(1)
        digits.startsWith("8") -> "62$digits"
        else -> digits
    }
}

fun openWhatsAppWithText(context: Context, rawPhone: String, message: String): Boolean {
    val intlPhone = formatIndoWhatsAppNumber(rawPhone)
    if (intlPhone.length < 9) return false
    val encoded = URLEncoder.encode(message, "UTF-8")
    val uri = Uri.parse("https://wa.me/$intlPhone?text=$encoded")
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

@Composable
fun SubmitSchoolProposalSheet(
    pbClient: PocketBaseClient,
    onDismiss: () -> Unit,
    onSubmitted: (SchoolRegistration) -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val repo = remember(pbClient) { MultiTenantRepository(pbClient) }

    var adminName by remember { mutableStateOf("") }
    var adminPhone by remember { mutableStateOf("") }
    var adminEmail by remember { mutableStateOf("") }
    var schoolName by remember { mutableStateOf("") }
    var schoolCode by remember { mutableStateOf("") }
    var npsn by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var province by remember { mutableStateOf("") }

    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var feedbackNote by remember { mutableStateOf<String?>(null) }
    var submittedProposal by remember { mutableStateOf<SchoolRegistration?>(null) }

    val previewCode = remember(schoolCode, schoolName) {
        if (schoolCode.isNotBlank()) PocketBaseClient.normalizeSchoolCode(schoolCode)
        else if (schoolName.isNotBlank()) PocketBaseClient.normalizeSchoolCode(schoolName)
        else "SDN-NUSANTARA-01"
    }

    val receipt = submittedProposal
    PortalModalBottomSheet(
        onDismiss = {
            if (!isSubmitting) {
                receipt?.let(onSubmitted)
                onDismiss()
            }
        },
        title = if (receipt == null) "Ajukan Pendaftaran Sekolah" else "Bukti Pengajuan Sekolah",
        subtitle = if (receipt == null) {
            "Usulan akan diverifikasi oleh Superadmin terlebih dahulu"
        } else {
            "Screenshot bukti ini lalu kirim konfirmasi ke WhatsApp Superadmin"
        }
    ) {
        if (receipt == null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StatusHadirBg.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = StatusHadir, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Anda tidak perlu membuat kata sandi sekarang. User & kata sandi Admin Sekolah dibuat otomatis oleh sistem setelah Superadmin menyetujui pengajuan Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            OutlinedTextField(
                value = adminName,
                onValueChange = { adminName = it; errorMessage = null },
                label = { Text("Nama Lengkap Admin / Kepala Sekolah") },
                placeholder = { Text("Contoh: Drs. Ahmad Fauzi, M.Pd.") },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().testTag("reg_admin_name")
            )

            OutlinedTextField(
                value = adminPhone,
                onValueChange = { adminPhone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(18); errorMessage = null },
                label = { Text("Nomor WhatsApp Aktif (untuk kirim akun)") },
                placeholder = { Text("0812xxxxxxxx") },
                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().testTag("reg_admin_phone")
            )

            OutlinedTextField(
                value = adminEmail,
                onValueChange = { adminEmail = it; errorMessage = null },
                label = { Text("Email Calon Admin Sekolah") },
                placeholder = { Text("admin@sekolah.sch.id") },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().testTag("reg_admin_email")
            )

            OutlinedTextField(
                value = schoolName,
                onValueChange = { schoolName = it; errorMessage = null },
                label = { Text("Nama Resmi Sekolah") },
                placeholder = { Text("Contoh: SDN Nusantara 01 Surabaya") },
                leadingIcon = { Icon(Icons.Filled.School, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().testTag("reg_school_name")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = schoolCode,
                    onValueChange = { schoolCode = it.uppercase(); errorMessage = null },
                    label = { Text("Kode Sekolah") },
                    placeholder = { Text(previewCode) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1.2f).testTag("reg_school_code")
                )
                OutlinedTextField(
                    value = npsn,
                    onValueChange = { npsn = it.filter { ch -> ch.isDigit() }.take(12) },
                    label = { Text("NPSN") },
                    placeholder = { Text("2053xxxx") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    modifier = Modifier.weight(0.8f).testTag("reg_school_npsn")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("Kota / Kab.") },
                    placeholder = { Text("Surabaya") },
                    leadingIcon = { Icon(Icons.Filled.LocationCity, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1f).testTag("reg_school_city")
                )
                OutlinedTextField(
                    value = province,
                    onValueChange = { province = it },
                    label = { Text("Provinsi") },
                    placeholder = { Text("Jawa Timur") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.weight(1f).testTag("reg_school_province")
                )
            }

            Text(
                text = "Kode sekolah usulan: $previewCode",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.primary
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

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                    modifier = Modifier.weight(0.85f).heightIn(min = 50.dp)
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = {
                        if (isSubmitting) return@Button
                        errorMessage = null
                        scope.launch {
                            isSubmitting = true
                            repo.submitSchoolRegistration(
                                adminName = adminName,
                                adminPhone = adminPhone,
                                adminEmail = adminEmail,
                                schoolName = schoolName,
                                schoolCode = schoolCode,
                                npsn = npsn,
                                city = city,
                                province = province
                            ).onSuccess { created ->
                                submittedProposal = created
                            }.onFailure { err ->
                                errorMessage = err.message ?: "Gagal mengirim pengajuan sekolah."
                            }
                            isSubmitting = false
                        }
                    },
                    enabled = !isSubmitting &&
                        adminName.isNotBlank() &&
                        adminPhone.count { it.isDigit() } >= 8 &&
                        adminEmail.contains("@") &&
                        schoolName.isNotBlank(),
                    modifier = Modifier.weight(1.45f).heightIn(min = 50.dp).testTag("reg_submit_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Mengirim...")
                    } else {
                        Icon(Icons.Filled.Apartment, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kirim Pengajuan")
                    }
                }
            }
        } else {
            val summaryMessage = remember(receipt) {
                buildString {
                    appendLine("Halo Superadmin Portal Sekolah, saya baru saja mengajukan pendaftaran sekolah baru:")
                    appendLine()
                    appendLine("Kode Pengajuan: ${receipt.regCode}")
                    appendLine("Nama Sekolah: ${receipt.schoolName}")
                    appendLine("Kode Sekolah: ${receipt.schoolCode}")
                    appendLine("NPSN: ${receipt.npsn.ifBlank { "-" }}")
                    appendLine(
                        "Wilayah: " + listOf(receipt.city, receipt.province)
                            .filter { it.isNotBlank() }
                            .joinToString(", ")
                            .ifBlank { "-" }
                    )
                    appendLine("Nama Admin: ${receipt.adminName}")
                    appendLine("No. WA Pendaftar: ${receipt.adminPhone}")
                    appendLine("Email Akun: ${receipt.adminEmail}")
                    appendLine()
                    append("Mohon ditinjau & disetujui di halaman Superadmin. (Berikut saya lampirkan screenshot bukti pengajuan).")
                }
            }

            // Receipt card designed clearly for screenshots
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().testTag("proposal_receipt_card")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color.White)
                                Column {
                                    Text(
                                        text = "BUKTI PENGAJUAN SEKOLAH",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = receipt.regCode,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = Color(0xFFD1FAE5)
                                    )
                                }
                            }
                            StatusPill("MENUNGGU", StatusSakit, StatusSakitBg)
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        ReceiptRow("Nama Sekolah", receipt.schoolName)
                        ReceiptRow("Kode Sekolah", receipt.schoolCode)
                        ReceiptRow("NPSN", receipt.npsn.ifBlank { "-" })
                        ReceiptRow(
                            "Wilayah",
                            listOf(receipt.city, receipt.province).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "-" }
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        ReceiptRow("Nama Admin", receipt.adminName)
                        ReceiptRow("No. WhatsApp", receipt.adminPhone)
                        ReceiptRow("Email Login", receipt.adminEmail)
                    }
                }
            }

            // Mandatory Screenshot Instruction Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = StatusSakitBg,
                border = BorderStroke(1.dp, StatusSakit.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = null,
                        tint = StatusSakit,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "PERINTAH SCREENSHOT & KONFIRMASI WA",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = StatusSakit
                        )
                        Text(
                            text = "1. Silakan SCREENSHOT kartu bukti pengajuan di atas.\n2. Tekan tombol hijau di bawah untuk mengirim konfirmasi & melampirkan screenshot ke WhatsApp Superadmin ($SUPERADMIN_WA_LOCAL).\n3. Setelah disetujui, Superadmin akan mengirimkan User & Password Admin Sekolah ke WhatsApp Anda (${receipt.adminPhone}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (!feedbackNote.isNullOrBlank()) {
                Text(
                    text = feedbackNote.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Button(
                onClick = {
                    val opened = openWhatsAppWithText(context, SUPERADMIN_WA_LOCAL, summaryMessage)
                    if (!opened) {
                        clipboardManager.setText(AnnotatedString(summaryMessage))
                        feedbackNote = "Aplikasi WhatsApp tidak ditemukan. Teks konfirmasi disalin — silakan kirim manual ke $SUPERADMIN_WA_LOCAL."
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("proposal_send_wa_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Kirim Konfirmasi ke WA ($SUPERADMIN_WA_LOCAL)", fontWeight = FontWeight.Bold)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(summaryMessage))
                        feedbackNote = "Ringkasan pengajuan disalin ke papan klip."
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Salin Teks")
                }
                OutlinedButton(
                    onClick = {
                        onSubmitted(receipt)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Selesai")
                }
            }
        }
    }
}

@Composable
private fun ReceiptRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f)
        )
    }
}
