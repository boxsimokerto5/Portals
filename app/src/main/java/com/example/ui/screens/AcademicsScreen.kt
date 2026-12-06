package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material3.Button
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.AttendanceStatus
import com.example.data.model.GradeRecord
import com.example.data.model.Student
import com.example.data.model.UiState
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.attendanceColors
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg

enum class AcademicsTab(val label: String) {
    ATTENDANCE("Kehadiran"),
    GRADES("Nilai")
}

private val defaultSubjects = listOf(
    "Semua",
    "Matematika",
    "B. Indonesia",
    "IPA",
    "IPS",
    "Pancasila",
    "B. Inggris"
)

@Composable
fun AcademicsScreen(
    selectedTab: AcademicsTab,
    onSelectTab: (AcademicsTab) -> Unit,
    todayLabel: String,
    studentsState: UiState<List<Student>>,
    gradesState: UiState<List<GradeRecord>>,
    isBusy: Boolean,
    onMarkAttendance: (Student, AttendanceStatus) -> Unit,
    onMarkAllPresent: () -> Unit,
    onAddGrade: (Student, String, String, Long, String?) -> Unit,
    onDeleteGrade: (String) -> Unit
) {
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val grades = (gradesState as? UiState.Success)?.data.orEmpty()
    var selectedSubject by remember { mutableStateOf("Semua") }
    var showAddGradeDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Segmented Switch: Kehadiran | Nilai
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    AcademicsTab.entries.forEachIndexed { index, tab ->
                        SegmentedButton(
                            selected = selectedTab == tab,
                            onClick = { onSelectTab(tab) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = AcademicsTab.entries.size
                            ),
                            icon = {
                                Icon(
                                    imageVector = if (tab == AcademicsTab.ATTENDANCE) Icons.AutoMirrored.Filled.FactCheck else Icons.Filled.Grade,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("academics_tab_${tab.name.lowercase()}")
                        ) {
                            Text(tab.label)
                        }
                    }
                }
            }
        }

        if (selectedTab == AcademicsTab.ATTENDANCE) {
            AttendanceContent(
                todayLabel = todayLabel,
                students = students,
                isBusy = isBusy,
                onMarkAttendance = onMarkAttendance,
                onMarkAllPresent = onMarkAllPresent
            )
        } else {
            GradesContent(
                students = students,
                grades = grades,
                selectedSubject = selectedSubject,
                onSelectSubject = { selectedSubject = it },
                onOpenAddGrade = { showAddGradeDialog = true },
                onDeleteGrade = onDeleteGrade
            )
        }
    }

    if (showAddGradeDialog && students.isNotEmpty()) {
        AddGradeDialog(
            students = students,
            onDismiss = { showAddGradeDialog = false },
            onConfirm = { student, subject, title, score, notes ->
                onAddGrade(student, subject, title, score, notes)
                showAddGradeDialog = false
            }
        )
    }
}

@Composable
private fun AttendanceContent(
    todayLabel: String,
    students: List<Student>,
    isBusy: Boolean,
    onMarkAttendance: (Student, AttendanceStatus) -> Unit,
    onMarkAllPresent: () -> Unit
) {
    val hadirCount = students.count { it.attendanceToday == AttendanceStatus.HADIR.name }
    val izinCount = students.count { it.attendanceToday == AttendanceStatus.IZIN.name }
    val sakitCount = students.count { it.attendanceToday == AttendanceStatus.SAKIT.name }
    val alphaCount = students.count { it.attendanceToday == AttendanceStatus.ALPHA.name }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Absensi Hari Ini",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = todayLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (students.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = onMarkAllPresent,
                                enabled = !isBusy,
                                modifier = Modifier.testTag("mark_all_present_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DoneAll,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Hadirkan Semua")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AttendanceSummaryBadge("Hadir", hadirCount, AttendanceStatus.HADIR, Modifier.weight(1f))
                        AttendanceSummaryBadge("Izin", izinCount, AttendanceStatus.IZIN, Modifier.weight(1f))
                        AttendanceSummaryBadge("Sakit", sakitCount, AttendanceStatus.SAKIT, Modifier.weight(1f))
                        AttendanceSummaryBadge("Alpha", alphaCount, AttendanceStatus.ALPHA, Modifier.weight(1f))
                    }
                }
            }
        }

        if (students.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.AutoMirrored.Filled.FactCheck,
                    title = "Belum Ada Siswa",
                    message = "Tambahkan siswa di Beranda terlebih dahulu untuk mulai mencatat absensi harian."
                )
            }
        } else {
            items(students, key = { "att_${it.id}" }) { student ->
                val currentStatus = AttendanceStatus.fromRaw(student.attendanceToday)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StudentAvatar(name = student.name)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = student.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "NIS ${student.nis} • Wali: ${student.parentName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
}

@Composable
private fun AttendanceSummaryBadge(
    label: String,
    count: Int,
    status: AttendanceStatus,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = attendanceColors(status)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
private fun GradesContent(
    students: List<Student>,
    grades: List<GradeRecord>,
    selectedSubject: String,
    onSelectSubject: (String) -> Unit,
    onOpenAddGrade: () -> Unit,
    onDeleteGrade: (String) -> Unit
) {
    val filteredGrades = remember(grades, selectedSubject) {
        if (selectedSubject == "Semua") grades else grades.filter { it.subject.equals(selectedSubject, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Buku Nilai Akademik", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${filteredGrades.size} catatan nilai tersimpan",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onOpenAddGrade,
                    enabled = students.isNotEmpty(),
                    modifier = Modifier.testTag("add_grade_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Input Nilai")
                }
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                defaultSubjects.forEach { subject ->
                    FilterChip(
                        selected = selectedSubject == subject,
                        onClick = { onSelectSubject(subject) },
                        label = { Text(subject) }
                    )
                }
            }
        }

        if (filteredGrades.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Grade,
                    title = "Belum Ada Catatan Nilai",
                    message = if (students.isEmpty()) {
                        "Tambahkan siswa di Beranda terlebih dahulu untuk menginput nilai."
                    } else {
                        "Ketuk tombol Input Nilai untuk mencatat hasil ulangan atau tugas siswa."
                    }
                )
            }
        } else {
            items(filteredGrades, key = { it.id }) { grade ->
                val isPassing = grade.score >= 75L
                val scoreColor = if (isPassing) StatusHadir else StatusAlpha
                val scoreBg = if (isPassing) StatusHadirBg else StatusAlphaBg

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = scoreBg,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${grade.score}",
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = scoreColor
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    text = grade.subject,
                                    textColor = MaterialTheme.colorScheme.primary,
                                    backgroundColor = MaterialTheme.colorScheme.primaryContainer
                                )
                                StatusPill(
                                    text = if (isPassing) "Tuntas" else "Perlu Bimbingan",
                                    textColor = scoreColor,
                                    backgroundColor = scoreBg
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = grade.studentName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${grade.assessmentTitle} • ${formatTimestampShort(grade.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!grade.notes.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = grade.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteGrade(grade.id) }) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Hapus nilai",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddGradeDialog(
    students: List<Student>,
    onDismiss: () -> Unit,
    onConfirm: (Student, String, String, Long, String?) -> Unit
) {
    var selectedStudent by remember { mutableStateOf(students.first()) }
    var studentExpanded by remember { mutableStateOf(false) }
    var subject by remember { mutableStateOf("Matematika") }
    var subjectExpanded by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var scoreText by remember { mutableStateOf("85") }
    var notes by remember { mutableStateOf("") }

    val scoreValue = scoreText.toLongOrNull()

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Input Nilai Siswa",
        subtitle = "Catat hasil penilaian harian, tugas, atau ujian siswa"
    ) {
        ExposedDropdownMenuBox(
            expanded = studentExpanded,
            onExpandedChange = { studentExpanded = it }
        ) {
            OutlinedTextField(
                value = selectedStudent.name,
                onValueChange = {},
                readOnly = true,
                label = { Text("Pilih Siswa") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = studentExpanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
            )
            ExposedDropdownMenu(
                expanded = studentExpanded,
                onDismissRequest = { studentExpanded = false }
            ) {
                students.forEach { st ->
                    DropdownMenuItem(
                        text = { Text(st.name) },
                        onClick = {
                            selectedStudent = st
                            studentExpanded = false
                        }
                    )
                }
            }
        }

        ExposedDropdownMenuBox(
            expanded = subjectExpanded,
            onExpandedChange = { subjectExpanded = it }
        ) {
            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text("Mata Pelajaran") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subjectExpanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryEditable)
            )
            ExposedDropdownMenu(
                expanded = subjectExpanded,
                onDismissRequest = { subjectExpanded = false }
            ) {
                defaultSubjects.drop(1).forEach { subj ->
                    DropdownMenuItem(
                        text = { Text(subj) },
                        onClick = {
                            subject = subj
                            subjectExpanded = false
                        }
                    )
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Judul Penilaian (mis. UH 1, UTS)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = scoreText,
            onValueChange = { scoreText = it.filter { ch -> ch.isDigit() }.take(3) },
            label = { Text("Nilai (0 - 100)") },
            singleLine = true,
            isError = scoreValue == null || scoreValue !in 0L..100L,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Catatan Guru (opsional)") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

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
                    val safeScore = (scoreValue ?: 0L).coerceIn(0L, 100L)
                    onConfirm(selectedStudent, subject, title, safeScore, notes.ifBlank { null })
                },
                enabled = subject.isNotBlank() && title.isNotBlank() && scoreValue != null && scoreValue in 0L..100L,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Simpan Nilai")
            }
        }
    }
}
