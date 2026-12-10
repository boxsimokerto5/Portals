package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.attendance.AttendanceRulesStore
import com.example.data.model.AttendanceLeaveRequest
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceRulesConfig
import com.example.data.model.AttendanceStatus
import com.example.data.model.LeaveRequestStatus
import com.example.data.model.Student
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.attendanceColors
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg

@Composable
fun AttendanceDailyChecklistSheet(
    todayLabel: String,
    students: List<Student>,
    todayRecords: List<AttendanceRecord>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onMarkAttendance: (Student, AttendanceStatus) -> Unit,
    onMarkAllPresent: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val notesByStudentId = remember(todayRecords) {
        todayRecords.associate { it.studentId to it.note }
    }
    val filteredStudents = remember(students, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) students else students.filter {
            it.name.lowercase().contains(q) || it.nis.lowercase().contains(q)
        }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Absensi Harian ($todayLabel)",
        subtitle = "Sesi harian otomatis aktif • Ketuk status Hadir, Izin, Sakit, atau Alpha"
    ) {
        if (students.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text("Cari nama atau NIS...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = onMarkAllPresent,
                    enabled = !isBusy,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(0xFFFEF3C7),
                        contentColor = Color(0xFF78350F)
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("sheet_mark_all_present_button")
                ) {
                    Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Semua Hadir", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (filteredStudents.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.AutoMirrored.Filled.FactCheck,
                title = "Belum Ada Siswa",
                message = "Tambahkan siswa di Beranda atau ubah kata kunci pencarian."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                filteredStudents.forEach { student ->
                    val currentStatus = AttendanceStatus.fromRaw(student.attendanceToday)
                    val todayNote = notesByStudentId[student.id]
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE6ECE8)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StudentAvatar(name = student.name)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = student.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "NIS ${student.nis} • Wali: ${student.parentName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!todayNote.isNullOrBlank()) {
                                        Text(
                                            text = todayNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF0F766E)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                listOf(
                                    AttendanceStatus.HADIR,
                                    AttendanceStatus.IZIN,
                                    AttendanceStatus.SAKIT,
                                    AttendanceStatus.ALPHA
                                ).forEach { status ->
                                    val selected = currentStatus == status
                                    val (fg, bg) = attendanceColors(status)
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onMarkAttendance(student, status) },
                                        label = {
                                            Text(
                                                text = status.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = bg,
                                            selectedLabelColor = fg
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("att_chip_${student.id}_${status.name}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Tutup")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceLeaveInboxSheet(
    todayDateKey: String,
    students: List<Student>,
    leaveRequests: List<AttendanceLeaveRequest>,
    onDismiss: () -> Unit,
    onApprove: (AttendanceLeaveRequest) -> Unit,
    onReject: (AttendanceLeaveRequest, String) -> Unit,
    onCreateManualLeave: (Student, AttendanceStatus, String, String) -> Unit
) {
    var statusFilter by remember { mutableStateOf<LeaveRequestStatus?>(null) }
    var showCreateForm by remember { mutableStateOf(false) }

    var selectedStudent by remember(students) { mutableStateOf(students.firstOrNull()) }
    var studentDropdownExpanded by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf(AttendanceStatus.IZIN) }
    var leaveDate by remember { mutableStateOf(todayDateKey) }
    var reasonInput by remember { mutableStateOf("") }

    val filteredRequests = remember(leaveRequests, statusFilter) {
        if (statusFilter == null) leaveRequests else leaveRequests.filter { it.status == statusFilter }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Surat Izin Wali Murid",
        subtitle = "Setujui surat izin agar otomatis tercatat di absensi siswa"
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("Semua (${leaveRequests.size})") }
                )
                LeaveRequestStatus.entries.forEach { st ->
                    val cnt = leaveRequests.count { it.status == st }
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text("${st.label} ($cnt)") }
                    )
                }
            }
            FilledTonalButton(
                onClick = { showCreateForm = !showCreateForm },
                enabled = students.isNotEmpty(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("leave_toggle_manual_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Catat")
            }
        }

        if (showCreateForm && selectedStudent != null) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = "Catat Surat Izin / Sakit dari Wali",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF78350F)
                    )
                    ExposedDropdownMenuBox(
                        expanded = studentDropdownExpanded,
                        onExpandedChange = { studentDropdownExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedStudent?.name.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Pilih Siswa") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = studentDropdownExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = studentDropdownExpanded,
                            onDismissRequest = { studentDropdownExpanded = false }
                        ) {
                            students.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text("${st.name} (${st.nis})") },
                                    onClick = {
                                        selectedStudent = st
                                        studentDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(AttendanceStatus.IZIN, AttendanceStatus.SAKIT).forEach { stType ->
                            FilterChip(
                                selected = selectedType == stType,
                                onClick = { selectedType = stType },
                                label = { Text(stType.label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = leaveDate,
                        onValueChange = { leaveDate = it.take(10) },
                        label = { Text("Tanggal (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = reasonInput,
                        onValueChange = { reasonInput = it },
                        label = { Text("Keterangan / Alasan Wali") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val st = selectedStudent ?: return@Button
                            onCreateManualLeave(st, selectedType, leaveDate, reasonInput)
                            reasonInput = ""
                            showCreateForm = false
                        },
                        enabled = reasonInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Simpan & Tandai di Absensi")
                    }
                }
            }
        }

        if (filteredRequests.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.NotificationsActive,
                title = "Belum Ada Surat Izin",
                message = "Permohonan izin atau sakit yang dikirim wali murid akan tampil di kotak masuk ini."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                filteredRequests.forEach { req ->
                    val statusColors = when (req.status) {
                        LeaveRequestStatus.PENDING -> StatusSakit to StatusSakitBg
                        LeaveRequestStatus.APPROVED -> StatusHadir to StatusHadirBg
                        LeaveRequestStatus.REJECTED -> StatusAlpha to StatusAlphaBg
                    }
                    val typeColors = attendanceColors(req.requestedStatus)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE6ECE8)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("leave_card_${req.id}")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(req.requestedStatus.label, typeColors.first, typeColors.second)
                                    StatusPill(req.status.label, statusColors.first, statusColors.second)
                                }
                                Text(
                                    text = req.dateKey,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = req.studentName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Wali: ${req.parentName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = req.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF334155)
                            )
                            if (req.teacherNote.isNotBlank()) {
                                Text(
                                    text = "Catatan Guru: ${req.teacherNote}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF047857)
                                )
                            }
                            if (req.status == LeaveRequestStatus.PENDING) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = { onReject(req, "Perlu konfirmasi lanjutan dengan wali") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("leave_reject_${req.id}")
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Tolak")
                                    }
                                    Button(
                                        onClick = { onApprove(req) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .heightIn(min = 48.dp)
                                            .testTag("leave_approve_${req.id}")
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Setujui")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Tutup")
        }
    }
}

@Composable
fun AttendanceAlertMonitorSheet(
    students: List<Student>,
    attendanceHistory: List<AttendanceRecord>,
    onDismiss: () -> Unit,
    onOpenStudentChat: (Student) -> Unit,
    onSendLiaisonReminder: (Student, String) -> Unit
) {
    data class StudentAlertInfo(
        val student: Student,
        val alphaCount: Int,
        val lateCount: Int,
        val isPendingToday: Boolean
    )

    val flaggedStudents = remember(students, attendanceHistory) {
        val recordsByStudent = attendanceHistory.groupBy { it.studentId }
        students.mapNotNull { st ->
            val recs = recordsByStudent[st.id].orEmpty()
            val alphaCount = recs.count { it.status == AttendanceStatus.ALPHA.name } +
                if (st.attendanceToday == AttendanceStatus.ALPHA.name && recs.none { it.status == AttendanceStatus.ALPHA.name }) 1 else 0
            val lateCount = recs.count { it.note?.contains("Terlambat", ignoreCase = true) == true }
            val isPending = st.attendanceToday == AttendanceStatus.BELUM.name
            if (alphaCount > 0 || lateCount > 0 || isPending) {
                StudentAlertInfo(st, alphaCount, lateCount, isPending)
            } else {
                null
            }
        }.sortedByDescending { it.alphaCount * 3 + it.lateCount * 2 + if (it.isPendingToday) 1 else 0 }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Pantauan & Pengingat Disiplin",
        subtitle = "Siswa dengan catatan Alpha, terlambat masuk, atau belum absen hari ini"
    ) {
        if (flaggedStudents.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.CheckCircle,
                title = "Semua Siswa Terpantau Baik",
                message = "Tidak ada siswa dengan catatan Alpha atau keterlambatan saat ini."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                flaggedStudents.forEach { item ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StudentAvatar(name = item.student.name)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.student.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Wali: ${item.student.parentName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                if (item.alphaCount > 0) {
                                    StatusPill("${item.alphaCount}x Alpha", StatusAlpha, StatusAlphaBg)
                                }
                                if (item.lateCount > 0) {
                                    StatusPill("${item.lateCount}x Terlambat", StatusSakit, StatusSakitBg)
                                }
                                if (item.isPendingToday) {
                                    StatusPill("Belum Absen Hari Ini", StatusIzin, StatusIzinBg)
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val msg = buildString {
                                            append("Mohon perhatian kehadiran ${item.student.name}: ")
                                            val parts = mutableListOf<String>()
                                            if (item.alphaCount > 0) parts.add("${item.alphaCount} kali Alpha")
                                            if (item.lateCount > 0) parts.add("${item.lateCount} kali terlambat")
                                            if (item.isPendingToday) parts.add("belum tercatat hadir hari ini")
                                            append(parts.joinToString(", "))
                                            append(". Mohon konfirmasi kepada wali kelas.")
                                        }
                                        onSendLiaisonReminder(item.student, msg)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Penghubung")
                                }
                                Button(
                                    onClick = { onOpenStudentChat(item.student) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Chat Wali")
                                }
                            }
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Tutup")
        }
    }
}

@Composable
fun AttendanceRulesSheet(
    currentConfig: AttendanceRulesConfig,
    onDismiss: () -> Unit,
    onSave: (AttendanceRulesConfig) -> Unit
) {
    var cutoffHour by remember(currentConfig) { mutableIntStateOf(currentConfig.entryCutoffHour) }
    var cutoffMinute by remember(currentConfig) { mutableIntStateOf(currentConfig.entryCutoffMinute) }
    var graceMinutes by remember(currentConfig) { mutableIntStateOf(currentConfig.graceMinutes) }
    var activeWeekdays by remember(currentConfig) { mutableStateOf(currentConfig.activeWeekdays) }
    var excludeNatHolidays by remember(currentConfig) { mutableStateOf(currentConfig.excludeNationalHolidays) }
    var excludeSchoolHolidays by remember(currentConfig) { mutableStateOf(currentConfig.excludeSchoolHolidays) }
    var autoDailySession by remember(currentConfig) { mutableStateOf(currentConfig.autoDailySessionEnabled) }
    var dismissalHour by remember(currentConfig) { mutableIntStateOf(currentConfig.dismissalHour) }
    var dismissalMinute by remember(currentConfig) { mutableIntStateOf(currentConfig.dismissalMinute) }
    var autoPickupReminder by remember(currentConfig) { mutableStateOf(currentConfig.autoPickupReminderEnabled) }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Aturan Jam & Hari Efektif",
        subtitle = "Atur jam masuk, jam pulang & pengingat jemput otomatis"
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF7ED)),
            border = BorderStroke(1.dp, Color(0xFFFED7AA)),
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
                    Text(
                        text = "Batas Jam Masuk Kelas",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9A3412)
                    )
                    Text(
                        text = String.format(java.util.Locale.US, "%02d:%02d", cutoffHour, cutoffMinute),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF9A3412)
                    )
                }

                // Quick time presets
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(6 to 45, 7 to 0, 7 to 15, 7 to 30, 8 to 0).forEach { (h, m) ->
                        val selected = cutoffHour == h && cutoffMinute == m
                        FilterChip(
                            selected = selected,
                            onClick = {
                                cutoffHour = h
                                cutoffMinute = m
                            },
                            label = {
                                Text(String.format(java.util.Locale.US, "%02d:%02d", h, m))
                            }
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { cutoffMinute = (cutoffMinute - 5 + 60) % 60 },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) { Text("-5 Menit") }
                    OutlinedButton(
                        onClick = { cutoffMinute = (cutoffMinute + 5) % 60 },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) { Text("+5 Menit") }
                }

                Text(
                    text = "Toleransi Keterlambatan",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF7C2D12)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 5, 10, 15).forEach { g ->
                        FilterChip(
                            selected = graceMinutes == g,
                            onClick = { graceMinutes = g },
                            label = { Text("$g mnt") }
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Hari Sekolah Efektif",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                (1..7).forEach { iso ->
                    val active = iso in activeWeekdays
                    FilterChip(
                        selected = active,
                        onClick = {
                            activeWeekdays = if (active && activeWeekdays.size > 1) {
                                activeWeekdays - iso
                            } else {
                                activeWeekdays + iso
                            }
                        },
                        label = { Text(AttendanceRulesStore.weekdayLabelId(iso)) }
                    )
                }
            }
        }

        // Jam Pulang Sekolah & Pengingat Jemput Otomatis 10 Menit Sebelumnya
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFECFDF5)),
            border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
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
                    Text(
                        text = "Jam Pulang Sekolah",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF065F46)
                    )
                    Text(
                        text = String.format(java.util.Locale.US, "%02d:%02d", dismissalHour, dismissalMinute),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF065F46)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(10 to 30, 11 to 0, 11 to 30, 12 to 0, 12 to 30, 13 to 30, 14 to 30).forEach { (h, m) ->
                        val selected = dismissalHour == h && dismissalMinute == m
                        FilterChip(
                            selected = selected,
                            onClick = {
                                dismissalHour = h
                                dismissalMinute = m
                            },
                            label = { Text(String.format(java.util.Locale.US, "%02d:%02d", h, m)) }
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            val total = (dismissalHour * 60 + dismissalMinute - 5).coerceAtLeast(9 * 60)
                            dismissalHour = total / 60
                            dismissalMinute = total % 60
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) { Text("-5 Menit") }
                    OutlinedButton(
                        onClick = {
                            val total = (dismissalHour * 60 + dismissalMinute + 5).coerceAtMost(17 * 60 + 55)
                            dismissalHour = total / 60
                            dismissalMinute = total % 60
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) { Text("+5 Menit") }
                }

                val remTotal = (dismissalHour * 60 + dismissalMinute - 10).coerceAtLeast(0)
                val remClock = String.format(java.util.Locale.US, "%02d:%02d", remTotal / 60, remTotal % 60)
                RuleToggleRow(
                    title = "Pengingat Jemput 10 Menit Sebelum Pulang",
                    subtitle = "HP Orang Tua otomatis berbunyi setiap hari sekolah aktif pukul $remClock",
                    checked = autoPickupReminder,
                    onCheckedChange = { autoPickupReminder = it }
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFF8FAFC),
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                RuleToggleRow(
                    title = "Sesi Harian Otomatis",
                    subtitle = "Buka sesi presensi otomatis sesuai tanggal aktif",
                    checked = autoDailySession,
                    onCheckedChange = { autoDailySession = it }
                )
                RuleToggleRow(
                    title = "Kecualikan Libur Nasional",
                    subtitle = "Otomatis tandai hari libur nasional bukan hari efektif",
                    checked = excludeNatHolidays,
                    onCheckedChange = { excludeNatHolidays = it }
                )
                RuleToggleRow(
                    title = "Kecualikan Libur Kalender Sekolah",
                    subtitle = "Lewati tanggal bertanda Libur Khusus sekolah",
                    checked = excludeSchoolHolidays,
                    onCheckedChange = { excludeSchoolHolidays = it }
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
            Button(
                onClick = {
                    onSave(
                        AttendanceRulesConfig(
                            entryCutoffHour = cutoffHour,
                            entryCutoffMinute = cutoffMinute,
                            graceMinutes = graceMinutes,
                            activeWeekdays = activeWeekdays,
                            excludeNationalHolidays = excludeNatHolidays,
                            excludeSchoolHolidays = excludeSchoolHolidays,
                            autoDailySessionEnabled = autoDailySession,
                            dismissalHour = dismissalHour,
                            dismissalMinute = dismissalMinute,
                            autoPickupReminderEnabled = autoPickupReminder
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 48.dp)
                    .testTag("rules_save_btn")
            ) {
                Text("Simpan Aturan")
            }
        }
    }
}

@Composable
private fun RuleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
