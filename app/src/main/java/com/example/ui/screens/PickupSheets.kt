package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.attendance.StudentQrHelper
import com.example.data.model.PickupCall
import com.example.data.model.PickupPresetType
import com.example.data.model.PickupResponse
import com.example.data.model.PickupResponseStatus
import com.example.data.model.Student
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeacherPickupSheet(
    schoolName: String,
    className: String,
    teacherName: String,
    students: List<Student>,
    pickupCalls: List<PickupCall>,
    pickupResponses: List<PickupResponse>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSendPickupCall: (
        preset: PickupPresetType,
        minutesUntilPickup: Int,
        targetStudentIds: List<String>,
        targetLabel: String,
        pickupLocation: String,
        note: String
    ) -> Unit,
    onClosePickupCall: (String) -> Unit,
    onMarkStudentPickedUp: (PickupCall, Student, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val activeCall = remember(pickupCalls) { pickupCalls.firstOrNull { it.isActive } }

    var selectedPreset by remember { mutableStateOf(PickupPresetType.TEN_MINUTES) }
    var minutesUntil by remember { mutableIntStateOf(10) }
    var targetAllClass by remember { mutableStateOf(true) }
    var selectedStudentIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pickupLocation by remember { mutableStateOf("Gerbang Depan Sekolah") }
    var pickupNote by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var quickVerifyToken by remember { mutableStateOf("") }
    var studentForConfirmDialog by remember { mutableStateOf<Student?>(null) }
    var customPickerName by remember { mutableStateOf("") }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeCall?.id) {
        while (activeCall != null) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val locationPresets = remember(className) {
        listOf(
            "Gerbang Depan Sekolah",
            "Depan $className",
            "Pos Satpam",
            "Halaman Parkir"
        )
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Panggilan Jemput Sekolah",
        subtitle = "$schoolName • $className"
    ) {
        // 1. Live Active Pickup Session Tracker (if active)
        if (activeCall != null) {
            val targetStudents = remember(activeCall, students) {
                students.filter { activeCall.matchesStudent(it.id) }
            }
            val respByStudent = remember(activeCall, pickupResponses) {
                pickupResponses.filter { it.callId == activeCall.id }.associateBy { it.studentId }
            }
            val gateCount = targetStudents.count {
                respByStudent[it.id]?.status == PickupResponseStatus.ARRIVED_GATE.name
            }
            val otwCount = targetStudents.count {
                respByStudent[it.id]?.status == PickupResponseStatus.OTW.name
            }
            val delayCount = targetStudents.count {
                respByStudent[it.id]?.status == PickupResponseStatus.DELAYED.name
            }
            val doneCount = targetStudents.count {
                respByStudent[it.id]?.status == PickupResponseStatus.PICKED_UP.name
            }

            val remainingSec = ((activeCall.targetTimeMillis - nowMillis) / 1000L).coerceAtLeast(0L)
            val countdownLabel = if (activeCall.targetTimeMillis <= 0L || remainingSec == 0L) {
                "WAKTU JEMPUT TIBA"
            } else {
                String.format(Locale.US, "%02d:%02d", remainingSec / 60L, remainingSec % 60L)
            }
            val targetClock = if (activeCall.targetTimeMillis > 0L) {
                SimpleDateFormat("HH:mm", Locale.US).format(Date(activeCall.targetTimeMillis))
            } else {
                "Sekarang"
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                border = BorderStroke(1.4.dp, Color(0xFFF59E0B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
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
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFFEF3C7),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.NotificationsActive,
                                        contentDescription = null,
                                        tint = Color(0xFFB45309)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Sesi Jemput Aktif",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF78350F)
                                )
                                Text(
                                    text = "${activeCall.targetStudentName} • Titik: ${activeCall.pickupLocation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF92400E),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (remainingSec == 0L) Color(0xFFDC2626) else Color(0xFF047857)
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

                    if (activeCall.note.isNotBlank()) {
                        Text(
                            text = "Catatan Guru: ${activeCall.note} (Target pukul $targetClock)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF78350F)
                        )
                    } else {
                        Text(
                            text = "Target penjemputan pukul $targetClock • ${doneCount}/${targetStudents.size} anak selesai dijemput",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF78350F)
                        )
                    }

                    // Live counters row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PickupMiniStat("Di Gerbang", gateCount, Color(0xFF047857), Color(0xFFD1FAE5), Modifier.weight(1f))
                        PickupMiniStat("OTW", otwCount, Color(0xFF0369A1), Color(0xFFE0F2FE), Modifier.weight(1f))
                        PickupMiniStat("Terlambat", delayCount, Color(0xFFB45309), Color(0xFFFEF3C7), Modifier.weight(1f))
                        PickupMiniStat("Dijemput", doneCount, Color(0xFF3730A3), Color(0xFFE0E7FF), Modifier.weight(1f))
                    }

                    // Quick NIS / QR handoff verifier
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = quickVerifyToken,
                            onValueChange = { quickVerifyToken = it },
                            label = { Text("Cepat: Scan QR / Ketik NIS / Nama") },
                            leadingIcon = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val matched = StudentQrHelper.findStudentByQrOrNis(quickVerifyToken, targetStudents)
                                if (matched == null) {
                                    onShowMessage("Siswa dengan NIS/QR \"$quickVerifyToken\" tidak ditemukan pada sesi jemput ini.")
                                } else {
                                    val existingPicker = respByStudent[matched.id]?.pickerName.orEmpty()
                                        .ifBlank { matched.parentName }
                                    onMarkStudentPickedUp(activeCall, matched, existingPicker)
                                    quickVerifyToken = ""
                                }
                            },
                            enabled = quickVerifyToken.isNotBlank() && !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                            modifier = Modifier.heightIn(min = 52.dp)
                        ) {
                            Text("Serahkan", fontWeight = FontWeight.Bold)
                        }
                    }

                    // Filter chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        listOf(
                            "ALL" to "Semua (${targetStudents.size})",
                            "GATE" to "Di Gerbang ($gateCount)",
                            "OTW" to "OTW ($otwCount)",
                            "PENDING" to "Belum Dijemput (${targetStudents.size - doneCount})",
                            "DONE" to "Selesai ($doneCount)"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = statusFilter == key,
                                onClick = { statusFilter = key },
                                label = { Text(label) }
                            )
                        }
                    }

                    val filteredStudents = remember(targetStudents, respByStudent, statusFilter) {
                        targetStudents.filter { st ->
                            val resp = respByStudent[st.id]
                            when (statusFilter) {
                                "GATE" -> resp?.status == PickupResponseStatus.ARRIVED_GATE.name
                                "OTW" -> resp?.status == PickupResponseStatus.OTW.name
                                "PENDING" -> resp?.status != PickupResponseStatus.PICKED_UP.name
                                "DONE" -> resp?.status == PickupResponseStatus.PICKED_UP.name
                                else -> true
                            }
                        }
                    }

                    if (filteredStudents.isEmpty()) {
                        Text(
                            text = "Tidak ada siswa pada filter ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF78350F)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            filteredStudents.forEach { st ->
                                val resp = respByStudent[st.id]
                                val stStatus = resp?.let { PickupResponseStatus.fromRaw(it.status) }
                                val (pillFg, pillBg, pillText) = when (stStatus) {
                                    PickupResponseStatus.ARRIVED_GATE -> Triple(Color(0xFF065F46), Color(0xFFD1FAE5), "Sudah di Gerbang")
                                    PickupResponseStatus.OTW -> Triple(Color(0xFF0369A1), Color(0xFFE0F2FE), "OTW ±${resp.etaMinutes} mnt")
                                    PickupResponseStatus.DELAYED -> Triple(Color(0xFFB45309), Color(0xFFFEF3C7), "Terlambat ±${resp.etaMinutes} mnt")
                                    PickupResponseStatus.PICKED_UP -> Triple(Color(0xFF3730A3), Color(0xFFE0E7FF), "Sudah Dijemput")
                                    null -> Triple(Color(0xFF475569), Color(0xFFF1F5F9), "Menunggu Wali")
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = st.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val detailText = when {
                                                resp != null && stStatus == PickupResponseStatus.PICKED_UP -> {
                                                    val clock = if (resp.pickedUpAtMillis > 0L) {
                                                        SimpleDateFormat("HH:mm", Locale.US).format(Date(resp.pickedUpAtMillis))
                                                    } else ""
                                                    "Dijemput oleh ${resp.pickerName.ifBlank { st.parentName }} $clock".trim()
                                                }
                                                resp != null -> {
                                                    val notePart = resp.note.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                                                    "Penjemput: ${resp.pickerName.ifBlank { st.parentName }}$notePart"
                                                }
                                                else -> "Wali: ${st.parentName.ifBlank { "Orang Tua" }}"
                                            }
                                            Text(
                                                text = detailText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            StatusPill(pillText, pillFg, pillBg)
                                        }
                                        if (stStatus != PickupResponseStatus.PICKED_UP) {
                                            FilledPickupConfirmButton(
                                                enabled = !isBusy,
                                                onClick = {
                                                    customPickerName = resp?.pickerName?.ifBlank { null } ?: st.parentName
                                                    studentForConfirmDialog = st
                                                }
                                            )
                                        } else {
                                            Icon(
                                                Icons.Filled.VerifiedUser,
                                                contentDescription = "Sudah diserahkan",
                                                tint = Color(0xFF047857),
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { onClosePickupCall(activeCall.id) },
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, Color(0xFFDC2626)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("pickup_close_call_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tutup Sesi Jemput Ini", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 2. Compose New Pickup Call Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECFDF5)),
            border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                contentDescription = "Panggil Jemput",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeCall == null) "Kirim Panggilan Jemput Prioritas Tinggi" else "Buat Panggilan Baru",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF065F46)
                        )
                        Text(
                            text = "Membunyikan notifikasi prioritas tinggi & pop-up countdown di HP Orang Tua.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF047857)
                        )
                    }
                }

                Text(
                    text = "Pilih Waktu Penjemputan",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF065F46)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PickupPresetType.entries.forEach { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            onClick = {
                                selectedPreset = preset
                                minutesUntil = preset.defaultMinutes
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (preset == PickupPresetType.NOW) Icons.Filled.DirectionsCar else Icons.Filled.Alarm,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(preset.label) }
                        )
                    }
                }

                // Minute fine-tuning
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = Color(0xFF047857))
                    Text(
                        text = if (minutesUntil == 0) "Target: Sekarang" else "Dalam $minutesUntil menit",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF065F46),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { minutesUntil = (minutesUntil - 5).coerceAtLeast(0) },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) { Text("-5 mnt") }
                    OutlinedButton(
                        onClick = { minutesUntil = (minutesUntil + 5).coerceAtMost(90) },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) { Text("+5 mnt") }
                }

                // Target Audience
                Text(
                    text = "Target Siswa",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF065F46)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = targetAllClass,
                        onClick = { targetAllClass = true },
                        label = { Text("Seluruh $className (${students.size})") }
                    )
                    FilterChip(
                        selected = !targetAllClass,
                        onClick = { targetAllClass = false },
                        label = { Text("Siswa Tertentu (${selectedStudentIds.size})") }
                    )
                }

                if (!targetAllClass) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        students.forEach { st ->
                            val picked = st.id in selectedStudentIds
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedStudentIds = if (picked) selectedStudentIds - st.id else selectedStudentIds + st.id
                                },
                                label = { Text(st.name.substringBefore(" ")) }
                            )
                        }
                    }
                }

                // Pickup Location
                Text(
                    text = "Lokasi / Titik Jemput",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF065F46)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    locationPresets.forEach { loc ->
                        FilterChip(
                            selected = pickupLocation.equals(loc, ignoreCase = true),
                            onClick = { pickupLocation = loc },
                            leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(loc) }
                        )
                    }
                }
                OutlinedTextField(
                    value = pickupLocation,
                    onValueChange = { pickupLocation = it.take(120) },
                    label = { Text("Titik Penjemputan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pickupNote,
                    onValueChange = { pickupNote = it.take(300) },
                    label = { Text("Catatan Tambahan (Opsional)") },
                    placeholder = { Text("Misal: Sedang hujan, bawa payung, atau siswa menunggu di teras...") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                val targetIdsList = if (targetAllClass) emptyList() else selectedStudentIds.toList()
                val targetLabel = if (targetAllClass) {
                    "Seluruh $className"
                } else {
                    students.filter { it.id in selectedStudentIds }
                        .joinToString(", ") { it.name.substringBefore(" ") }
                        .ifBlank { "Siswa Terpilih" }
                }

                Button(
                    onClick = {
                        onSendPickupCall(
                            selectedPreset,
                            minutesUntil,
                            targetIdsList,
                            targetLabel,
                            pickupLocation,
                            pickupNote
                        )
                    },
                    enabled = !isBusy && (targetAllClass || selectedStudentIds.isNotEmpty()),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("pickup_send_call_btn")
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (minutesUntil == 0) "Panggil Jemput Sekarang" else "Kirim Notifikasi \"Jemput $minutesUntil Menit Lagi\"",
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                OutlinedButton(
                    onClick = {
                        val clockTarget = SimpleDateFormat("HH:mm", Locale.US)
                            .format(Date(System.currentTimeMillis() + minutesUntil * 60_000L))
                        val noteLine = pickupNote.trim().takeIf { it.isNotBlank() }?.let { "\nCatatan: $it" }.orEmpty()
                        val msg = buildString {
                            append("*PANGGILAN JEMPUT SEKOLAH*\n")
                            append("$schoolName ($className)\n")
                            append("Untuk: $targetLabel\n")
                            if (minutesUntil == 0) {
                                append("Waktu: *SEKARANG* (pukul $clockTarget WIB)\n")
                            } else {
                                append("Waktu: *$minutesUntil MENIT LAGI* (sekitar pukul $clockTarget WIB)\n")
                            }
                            append("Titik Jemput: $pickupLocation$noteLine\n\n")
                            append("Mohon konfirmasi di aplikasi Portal Sekolah saat Bapak/Ibu sudah berangkat atau tiba di gerbang. Terima kasih — $teacherName.")
                        }
                        runCatching {
                            val encoded = URLEncoder.encode(msg, "UTF-8")
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=$encoded"))
                            context.startActivity(intent)
                        }.onFailure {
                            onShowMessage("Tidak dapat membuka WhatsApp di perangkat ini.")
                        }
                    },
                    border = BorderStroke(1.dp, Color(0xFF047857)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF047857)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("pickup_share_wa_btn")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bagikan Info Jemput ke WhatsApp", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    val pendingStudent = studentForConfirmDialog
    if (pendingStudent != null && activeCall != null) {
        AlertDialog(
            onDismissRequest = { studentForConfirmDialog = null },
            title = { Text("Konfirmasi Anak Dijemput", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Catat serah terima ${pendingStudent.name} (${pendingStudent.className}).")
                    OutlinedTextField(
                        value = customPickerName,
                        onValueChange = { customPickerName = it.take(100) },
                        label = { Text("Nama Penjemput") },
                        placeholder = { Text("Ibu / Ayah / Kakak...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMarkStudentPickedUp(activeCall, pendingStudent, customPickerName)
                        studentForConfirmDialog = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857))
                ) {
                    Text("Sudah Dijemput")
                }
            },
            dismissButton = {
                TextButton(onClick = { studentForConfirmDialog = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun FilledPickupConfirmButton(
    enabled: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.heightIn(min = 44.dp)
    ) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Dijemput", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PickupMiniStat(
    label: String,
    count: Int,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.ExtraBold,
                color = fg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
