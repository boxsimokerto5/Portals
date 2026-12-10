package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AttendanceRulesConfig
import com.example.data.model.PickupCall
import com.example.data.model.PickupPresetType
import com.example.data.model.PickupResponse
import com.example.data.model.PickupResponseStatus
import com.example.data.model.Student
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ParentNotificationPermissionCard(
    onRequestPermission: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parent_notif_permission_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFFFEF3C7),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = Color(0xFFB45309))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Aktifkan Notifikasi Penjemputan",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF78350F)
                )
                Text(
                    text = "Agar HP berbunyi nyaring saat guru memanggil \"Jemput 10 Menit Lagi\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF92400E)
                )
            }
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text("Aktifkan", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ParentPickupHomeBanner(
    child: Student,
    activeCall: PickupCall?,
    response: PickupResponse?,
    rules: AttendanceRulesConfig,
    onOpenDialog: () -> Unit
) {
    if (activeCall == null && !rules.autoPickupReminderEnabled) return

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeCall?.id) {
        while (activeCall != null) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    if (activeCall != null) {
        val statusEnum = response?.let { PickupResponseStatus.fromRaw(it.status) }
        val isPickedUp = statusEnum == PickupResponseStatus.PICKED_UP
        val remainingSec = ((activeCall.targetTimeMillis - nowMillis) / 1000L).coerceAtLeast(0L)
        val countdownLabel = when {
            isPickedUp -> "SELESAI"
            activeCall.targetTimeMillis <= 0L || remainingSec == 0L -> "SEKARANG"
            else -> String.format(Locale.US, "%02d:%02d", remainingSec / 60L, remainingSec % 60L)
        }
        val cardBg = when {
            isPickedUp -> Color(0xFFECFDF5)
            statusEnum == PickupResponseStatus.ARRIVED_GATE -> Color(0xFFF0FDFA)
            else -> Color(0xFFFFFBEB)
        }
        val borderColor = when {
            isPickedUp -> Color(0xFF10B981)
            statusEnum == PickupResponseStatus.ARRIVED_GATE -> Color(0xFF14B8A6)
            else -> Color(0xFFF59E0B)
        }
        val headline = when {
            isPickedUp -> "${child.name} Sudah Dijemput"
            PickupPresetType.fromRaw(activeCall.presetType) == PickupPresetType.NOW ->
                "Waktunya Jemput ${child.name}"
            else -> "Panggilan Jemput ${child.name}"
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            border = BorderStroke(1.5.dp, borderColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            onClick = { if (!isPickedUp) onOpenDialog() },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("parent_pickup_banner")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(id = R.drawable.img_menu_jemput_1796874343721),
                                contentDescription = "Panggilan Jemput",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isPickedUp) Color(0xFF065F46) else Color(0xFF78350F),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isPickedUp) {
                                val clock = if ((response?.pickedUpAtMillis ?: 0L) > 0L) {
                                    SimpleDateFormat("HH:mm", Locale.US).format(Date(response!!.pickedUpAtMillis))
                                } else ""
                                "Diserahkan ke ${response?.pickerName.orEmpty().ifBlank { "Wali" }} $clock".trim()
                            } else {
                                "Titik: ${activeCall.pickupLocation} • ${activeCall.teacherName.ifBlank { "Wali Kelas" }}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isPickedUp) Color(0xFF047857) else Color(0xFF92400E),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            isPickedUp -> Color(0xFF047857)
                            remainingSec == 0L -> Color(0xFFDC2626)
                            else -> Color(0xFFD97706)
                        }
                    ) {
                        Text(
                            text = countdownLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                if (activeCall.note.isNotBlank() && !isPickedUp) {
                    Text(
                        text = "Catatan Guru: ${activeCall.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF78350F)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val (pillText, pillFg, pillBg) = when (statusEnum) {
                        PickupResponseStatus.ARRIVED_GATE -> Triple("Status Anda: Sudah di Gerbang", Color(0xFF065F46), Color(0xFFD1FAE5))
                        PickupResponseStatus.OTW -> Triple("Status Anda: OTW (±${response.etaMinutes} mnt)", Color(0xFF0369A1), Color(0xFFE0F2FE))
                        PickupResponseStatus.DELAYED -> Triple("Status Anda: Agak Terlambat", Color(0xFFB45309), Color(0xFFFEF3C7))
                        PickupResponseStatus.PICKED_UP -> Triple("Terverifikasi Guru", Color(0xFF065F46), Color(0xFFD1FAE5))
                        null -> Triple("Belum Konfirmasi", Color(0xFFDC2626), Color(0xFFFEE2E2))
                    }
                    StatusPill(pillText, pillFg, pillBg)

                    if (!isPickedUp) {
                        TextButton(onClick = onOpenDialog) {
                            Text(
                                text = if (statusEnum == null) "Konfirmasi Jemput" else "Ubah Status",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Icon(
                            Icons.Filled.VerifiedUser,
                            contentDescription = "Sudah Dijemput",
                            tint = Color(0xFF047857),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    } else if (rules.autoPickupReminderEnabled) {
        // Subtle informational pill showing automatic dismissal reminder is armed
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFECFDF5),
            border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Filled.Alarm, contentDescription = null, tint = Color(0xFF047857), modifier = Modifier.size(18.dp))
                Text(
                    text = "Pengingat jemput otomatis aktif pukul ${rules.formattedPickupReminderTime()} (pulang ${rules.formattedDismissalTime()})",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF065F46)
                )
            }
        }
    }
}

@Composable
fun ParentPickupAlertDialog(
    call: PickupCall,
    child: Student,
    defaultPickerName: String,
    existingResponse: PickupResponse?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onRespond: (status: PickupResponseStatus, etaMinutes: Int, pickerName: String, note: String) -> Unit
) {
    var pickerName by remember(call.id, existingResponse?.id) {
        mutableStateOf(
            existingResponse?.pickerName?.ifBlank { null }
                ?: defaultPickerName.ifBlank { child.parentName.ifBlank { "Orang Tua / Wali" } }
        )
    }
    var replyNote by remember(call.id, existingResponse?.id) {
        mutableStateOf(existingResponse?.note.orEmpty())
    }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(call.id) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val remainingSec = ((call.targetTimeMillis - nowMillis) / 1000L).coerceAtLeast(0L)
    val countdownText = if (call.targetTimeMillis <= 0L || remainingSec == 0L) {
        "WAKTU JEMPUT TIBA"
    } else {
        String.format(Locale.US, "%02d:%02d", remainingSec / 60L, remainingSec % 60L)
    }
    val targetClock = if (call.targetTimeMillis > 0L) {
        SimpleDateFormat("HH:mm", Locale.US).format(Date(call.targetTimeMillis))
    } else "Sekarang"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFEF3C7),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(id = R.drawable.img_menu_jemput_1796874343721),
                            contentDescription = "Notifikasi Jemput",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (call.minutesUntilPickup == 0) "Jemput Sekarang!" else "Jemput ${call.minutesUntilPickup} Menit Lagi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF78350F)
                    )
                    Text(
                        text = "${child.name} • ${child.className}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF047857),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFFFBEB),
                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Target: $targetClock",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF78350F)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (remainingSec == 0L) Color(0xFFDC2626) else Color(0xFF047857)
                            ) {
                                Text(
                                    text = countdownText,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = Color(0xFF047857), modifier = Modifier.size(16.dp))
                            Text(
                                text = "Titik Jemput: ${call.pickupLocation}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF065F46)
                            )
                        }
                        if (call.note.isNotBlank()) {
                            Text(
                                text = "Pesan Guru: ${call.note}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF78350F)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = pickerName,
                    onValueChange = { pickerName = it.take(100) },
                    label = { Text("Yang Menjemput") },
                    placeholder = { Text("Ibu / Ayah / Kakak / Pak Supir") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parent_pickup_picker_input")
                )

                OutlinedTextField(
                    value = replyNote,
                    onValueChange = { replyNote = it.take(200) },
                    label = { Text("Catatan untuk Guru (Opsional)") },
                    placeholder = { Text("Misal: Pakai mobil putih / agak macet...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Pilih Status Penjemputan Anda:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                Button(
                    onClick = { onRespond(PickupResponseStatus.ARRIVED_GATE, 0, pickerName, replyNote) },
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("parent_pickup_arrived_btn")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Saya Sudah di Gerbang", fontWeight = FontWeight.Bold)
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { onRespond(PickupResponseStatus.OTW, 5, pickerName, replyNote) },
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0369A1)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("parent_pickup_otw5_btn")
                    ) {
                        Icon(Icons.Filled.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("OTW 5 mnt", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onRespond(PickupResponseStatus.OTW, 10, pickerName, replyNote) },
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("parent_pickup_otw10_btn")
                    ) {
                        Text("OTW 10 mnt", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = { onRespond(PickupResponseStatus.DELAYED, 15, pickerName, replyNote) },
                    enabled = !isSubmitting,
                    border = BorderStroke(1.dp, Color(0xFFD97706)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFB45309)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("parent_pickup_delayed_btn")
                ) {
                    Text("Agak Terlambat (±15 Menit)", fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Nanti Saja")
            }
        }
    )
}
