package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.attendance.StudentQrHelper
import com.example.data.export.SchoolReportExportHelper
import com.example.data.model.AttendanceRecapPeriod
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.model.StudentMonthlyAttendanceSummary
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun AttendanceRecapSheet(
    school: SchoolTenant,
    className: String,
    todayDateKey: String,
    students: List<Student>,
    attendanceHistory: List<AttendanceRecord>,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var period by remember { mutableStateOf(AttendanceRecapPeriod.MONTHLY) }
    val initParts = remember(todayDateKey) { todayDateKey.split("-") }
    var targetYear by remember { mutableIntStateOf(initParts.getOrNull(0)?.toIntOrNull() ?: 2026) }
    var targetMonth by remember { mutableIntStateOf(initParts.getOrNull(1)?.toIntOrNull() ?: 12) } // 1..12
    var isOddSemester by remember { mutableStateOf((initParts.getOrNull(1)?.toIntOrNull() ?: 12) >= 7) }
    var selectedDateKey by remember { mutableStateOf(todayDateKey) }

    val periodLabel = remember(period, targetYear, targetMonth, isOddSemester, selectedDateKey) {
        when (period) {
            AttendanceRecapPeriod.DAILY -> selectedDateKey
            AttendanceRecapPeriod.MONTHLY -> SchoolReportExportHelper.formatYearMonthLabel(
                String.format(Locale.US, "%04d-%02d", targetYear, targetMonth)
            )
            AttendanceRecapPeriod.SEMESTER -> if (isOddSemester) {
                "Ganjil (Jul–Des $targetYear)"
            } else {
                "Genap (Jan–Jun $targetYear)"
            }
            AttendanceRecapPeriod.YEARLY -> "Tahun $targetYear"
        }
    }

    val filteredRecords = remember(period, targetYear, targetMonth, isOddSemester, selectedDateKey, attendanceHistory) {
        val ymPrefix = String.format(Locale.US, "%04d-%02d", targetYear, targetMonth)
        val yPrefix = String.format(Locale.US, "%04d-", targetYear)
        attendanceHistory.filter { rec ->
            when (period) {
                AttendanceRecapPeriod.DAILY -> rec.dateKey == selectedDateKey
                AttendanceRecapPeriod.MONTHLY -> rec.dateKey.startsWith(ymPrefix)
                AttendanceRecapPeriod.SEMESTER -> {
                    if (!rec.dateKey.startsWith(yPrefix)) return@filter false
                    val m = rec.dateKey.substring(5, 7).toIntOrNull() ?: return@filter false
                    if (isOddSemester) m in 7..12 else m in 1..6
                }
                AttendanceRecapPeriod.YEARLY -> rec.dateKey.startsWith(yPrefix)
            }
        }
    }

    val rows = remember(students, filteredRecords, period, selectedDateKey, todayDateKey) {
        val byStudent = filteredRecords.groupBy { it.studentId }
        students.sortedBy { it.name.lowercase() }.map { st ->
            val recs = byStudent[st.id].orEmpty().associateBy { it.dateKey }.values
            var h = 0
            var s = 0
            var i = 0
            var a = 0
            if (recs.isNotEmpty()) {
                recs.forEach { rec ->
                    when (AttendanceStatus.fromRaw(rec.status)) {
                        AttendanceStatus.HADIR -> h++
                        AttendanceStatus.SAKIT -> s++
                        AttendanceStatus.IZIN -> i++
                        AttendanceStatus.ALPHA -> a++
                        AttendanceStatus.BELUM -> Unit
                    }
                }
            } else if (period == AttendanceRecapPeriod.DAILY && selectedDateKey == todayDateKey) {
                when (AttendanceStatus.fromRaw(st.attendanceToday)) {
                    AttendanceStatus.HADIR -> h = 1
                    AttendanceStatus.SAKIT -> s = 1
                    AttendanceStatus.IZIN -> i = 1
                    AttendanceStatus.ALPHA -> a = 1
                    AttendanceStatus.BELUM -> Unit
                }
            }
            StudentMonthlyAttendanceSummary(st, h, s, i, a)
        }
    }

    val totH = rows.sumOf { it.hadirCount }
    val totI = rows.sumOf { it.izinCount }
    val totS = rows.sumOf { it.sakitCount }
    val totA = rows.sumOf { it.alphaCount }
    val totAll = totH + totI + totS + totA
    val pctAll = if (totAll > 0) ((totH * 100f) / totAll).toInt() else 0

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Rekap & Laporan Absensi",
        subtitle = "${school.name} • $className"
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            AttendanceRecapPeriod.entries.forEachIndexed { idx, p ->
                SegmentedButton(
                    selected = period == p,
                    onClick = { period = p },
                    shape = SegmentedButtonDefaults.itemShape(idx, AttendanceRecapPeriod.entries.size),
                    modifier = Modifier.testTag("recap_period_${p.name.lowercase()}")
                ) {
                    Text(p.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }

        // Period switcher bar
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFEEF2FF),
            border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                IconButton(onClick = {
                    when (period) {
                        AttendanceRecapPeriod.DAILY -> selectedDateKey = shiftDateKey(selectedDateKey, -1)
                        AttendanceRecapPeriod.MONTHLY -> {
                            if (targetMonth == 1) {
                                targetMonth = 12
                                targetYear--
                            } else {
                                targetMonth--
                            }
                        }
                        AttendanceRecapPeriod.SEMESTER -> {
                            if (isOddSemester) isOddSemester = false
                            else {
                                isOddSemester = true
                                targetYear--
                            }
                        }
                        AttendanceRecapPeriod.YEARLY -> targetYear--
                    }
                }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Periode sebelumnya")
                }
                Text(
                    text = periodLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF312E81)
                )
                IconButton(onClick = {
                    when (period) {
                        AttendanceRecapPeriod.DAILY -> selectedDateKey = shiftDateKey(selectedDateKey, 1)
                        AttendanceRecapPeriod.MONTHLY -> {
                            if (targetMonth == 12) {
                                targetMonth = 1
                                targetYear++
                            } else {
                                targetMonth++
                            }
                        }
                        AttendanceRecapPeriod.SEMESTER -> {
                            if (!isOddSemester) isOddSemester = true
                            else {
                                isOddSemester = false
                                targetYear++
                            }
                        }
                        AttendanceRecapPeriod.YEARLY -> targetYear++
                    }
                }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Periode berikutnya")
                }
            }
        }

        // Summary Row
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            RecapBadgeBox("Hadir", "$totH", StatusHadir, StatusHadirBg, Modifier.weight(1f))
            RecapBadgeBox("Izin", "$totI", StatusIzin, StatusIzinBg, Modifier.weight(1f))
            RecapBadgeBox("Sakit", "$totS", StatusSakit, StatusSakitBg, Modifier.weight(1f))
            RecapBadgeBox("Alpha", "$totA", StatusAlpha, StatusAlphaBg, Modifier.weight(1f))
            RecapBadgeBox("Hadir %", "$pctAll%", Color(0xFF3730A3), Color(0xFFE0E7FF), Modifier.weight(1.1f))
        }

        if (rows.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.BarChart,
                title = "Belum Ada Data Siswa",
                message = "Tambahkan siswa terlebih dahulu untuk melihat rekap absensi."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { row ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.student.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "H:${row.hadirCount} • I:${row.izinCount} • S:${row.sakitCount} • A:${row.alphaCount}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = "${row.attendancePercent}%",
                                textColor = if (row.attendancePercent >= 80) StatusHadir else StatusSakit,
                                backgroundColor = if (row.attendancePercent >= 80) StatusHadirBg else StatusSakitBg
                            )
                        }
                    }
                }
            }
        }

        // Export Actions (CSV + PDF Kop Sekolah + Print)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = {
                    val csv = SchoolReportExportHelper.buildTeacherAttendanceRecapCsv(
                        schoolName = school.name,
                        className = className,
                        period = period,
                        periodLabel = periodLabel,
                        rows = rows
                    )
                    val fileName = "rekap_absensi_${period.name.lowercase()}.csv"
                    SchoolReportExportHelper.writeCsvCacheFile(context, fileName, csv)
                        .onSuccess { file ->
                            SchoolReportExportHelper.shareExportFile(context, file, "text/csv", "Bagikan CSV Rekap Absensi")
                        }
                        .onFailure { onShowMessage(it.message ?: "Gagal ekspor CSV.") }
                },
                enabled = rows.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("recap_export_csv_btn")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("CSV")
            }

            OutlinedButton(
                onClick = {
                    SchoolReportExportHelper.generateTeacherAttendanceRecapPdf(
                        context = context,
                        school = school,
                        className = className,
                        period = period,
                        periodLabel = periodLabel,
                        rows = rows
                    ).onSuccess { file ->
                        SchoolReportExportHelper.printPdfFile(context, file, "Rekap Absensi $className")
                    }.onFailure { onShowMessage(it.message ?: "Gagal mencetak PDF.") }
                },
                enabled = rows.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("recap_print_pdf_btn")
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Cetak")
            }

            Button(
                onClick = {
                    SchoolReportExportHelper.generateTeacherAttendanceRecapPdf(
                        context = context,
                        school = school,
                        className = className,
                        period = period,
                        periodLabel = periodLabel,
                        rows = rows
                    ).onSuccess { file ->
                        SchoolReportExportHelper.shareExportFile(context, file, "application/pdf", "Bagikan PDF Rekap Absensi")
                    }.onFailure { onShowMessage(it.message ?: "Gagal membuat PDF.") }
                },
                enabled = rows.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                modifier = Modifier
                    .weight(1.2f)
                    .heightIn(min = 48.dp)
                    .testTag("recap_share_pdf_btn")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("PDF Kop")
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
fun StudentAttendanceHistorySheet(
    todayDateKey: String,
    students: List<Student>,
    attendanceHistory: List<AttendanceRecord>,
    onDismiss: () -> Unit
) {
    var selectedStudentId by remember(students) { mutableStateOf(students.firstOrNull()?.id.orEmpty()) }
    val selectedStudent = remember(students, selectedStudentId) {
        students.firstOrNull { it.id == selectedStudentId } ?: students.firstOrNull()
    }
    val initParts = remember(todayDateKey) { todayDateKey.split("-") }
    var targetYear by remember { mutableIntStateOf(initParts.getOrNull(0)?.toIntOrNull() ?: 2026) }
    var targetMonth by remember { mutableIntStateOf(initParts.getOrNull(1)?.toIntOrNull() ?: 12) }

    val studentRecords = remember(selectedStudent, attendanceHistory) {
        if (selectedStudent == null) emptyList()
        else attendanceHistory.filter { it.studentId == selectedStudent.id }.sortedByDescending { it.dateKey }
    }
    val recordByDate = remember(studentRecords) { studentRecords.associateBy { it.dateKey } }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Riwayat Absensi Per Siswa",
        subtitle = "Pilih siswa untuk melihat kalender kehadiran & catatan harian"
    ) {
        if (students.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.CalendarMonth,
                title = "Belum Ada Siswa",
                message = "Tambahkan siswa di Beranda untuk melihat riwayat kehadiran."
            )
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                students.forEach { st ->
                    FilterChip(
                        selected = st.id == selectedStudent?.id,
                        onClick = { selectedStudentId = st.id },
                        label = { Text(st.name.substringBefore(" ")) }
                    )
                }
            }

            selectedStudent?.let { st ->
                val ymPrefix = String.format(Locale.US, "%04d-%02d", targetYear, targetMonth)
                val cal = Calendar.getInstance().apply {
                    clear()
                    set(targetYear, targetMonth - 1, 1)
                }
                val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val firstDayOffset = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Mon=0 .. Sun=6

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF5F3FF),
                    border = BorderStroke(1.dp, Color(0xFFDDD6FE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            IconButton(onClick = {
                                if (targetMonth == 1) {
                                    targetMonth = 12
                                    targetYear--
                                } else targetMonth--
                            }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Bulan lalu")
                            }
                            Text(
                                text = "${st.name} • ${SchoolReportExportHelper.formatYearMonthLabel(ymPrefix)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4C1D95),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center
                            )
                            IconButton(onClick = {
                                if (targetMonth == 12) {
                                    targetMonth = 1
                                    targetYear++
                                } else targetMonth++
                            }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Bulan depan")
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("Sn", "Sl", "Rb", "Km", "Jm", "Sb", "Mg").forEach { d ->
                                Text(
                                    text = d,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF6B21A8),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))

                        val totalCells = firstDayOffset + daysInMonth
                        val rowsCount = (totalCells + 6) / 7
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (r in 0 until rowsCount) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    for (c in 0 until 7) {
                                        val idx = r * 7 + c
                                        val dayNum = idx - firstDayOffset + 1
                                        if (dayNum in 1..daysInMonth) {
                                            val key = String.format(Locale.US, "%04d-%02d-%02d", targetYear, targetMonth, dayNum)
                                            val rec = recordByDate[key]
                                            val status = rec?.let { AttendanceStatus.fromRaw(it.status) }
                                            val (fg, bg) = if (status != null && status != AttendanceStatus.BELUM) {
                                                attendanceColors(status)
                                            } else {
                                                Color(0xFF475569) to Color.White
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = bg,
                                                border = if (key == todayDateKey) BorderStroke(1.5.dp, Color(0xFF047857)) else null,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Text(
                                                        text = "$dayNum",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = fg
                                                    )
                                                    if (status != null && status != AttendanceStatus.BELUM) {
                                                        Text(
                                                            text = status.shortCode,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = fg
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Log Kehadiran (${studentRecords.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (studentRecords.isEmpty()) {
                    Text(
                        text = "Belum ada catatan riwayat absensi untuk ${st.name}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        studentRecords.take(12).forEach { rec ->
                            val status = AttendanceStatus.fromRaw(rec.status)
                            val (fg, bg) = attendanceColors(status)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rec.dateKey,
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (!rec.note.isNullOrBlank()) {
                                            Text(
                                                text = rec.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    StatusPill(status.label, fg, bg)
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
fun StudentQrCardsSheet(
    school: SchoolTenant,
    className: String,
    students: List<Student>,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Cetak Kartu QR Siswa",
        subtitle = "Cetak kartu QR individu (A4 2x4 per halaman) untuk discan setiap pagi"
    ) {
        if (students.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.QrCode2,
                title = "Belum Ada Siswa",
                message = "Tambahkan siswa terlebih dahulu untuk membuat Kartu QR Absensi."
            )
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = {
                        SchoolReportExportHelper.generateStudentQrCardsPdf(context, school, className, students)
                            .onSuccess { file ->
                                SchoolReportExportHelper.printPdfFile(context, file, "Kartu QR $className")
                            }
                            .onFailure { onShowMessage(it.message ?: "Gagal mencetak kartu QR.") }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("qr_cards_print_btn")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cetak PDF")
                }
                Button(
                    onClick = {
                        SchoolReportExportHelper.generateStudentQrCardsPdf(context, school, className, students)
                            .onSuccess { file ->
                                SchoolReportExportHelper.shareExportFile(context, file, "application/pdf", "Bagikan PDF Kartu QR")
                            }
                            .onFailure { onShowMessage(it.message ?: "Gagal membuat PDF Kartu QR.") }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0369A1)),
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 48.dp)
                        .testTag("qr_cards_share_btn")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bagikan PDF A4")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                students.forEach { st ->
                    val payload = remember(school.schoolCode, st) {
                        StudentQrHelper.buildQrPayload(school.schoolCode, st)
                    }
                    val qrImage = remember(payload) {
                        StudentQrHelper.generateQrBitmap(payload, 200).asImageBitmap()
                    }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.2.dp, Color(0xFFBAE6FD)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Image(
                                bitmap = qrImage,
                                contentDescription = "QR ${st.name}",
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFF8FAFC))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                StatusPill(className, Color(0xFF0369A1), Color(0xFFE0F2FE))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = st.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "NIS: ${st.nis}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = Color(0xFF047857)
                                )
                                Text(
                                    text = "Wali: ${st.parentName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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
private fun RecapBadgeBox(
    label: String,
    value: String,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(shape = RoundedCornerShape(12.dp), color = bg, modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.ExtraBold,
                color = fg,
                maxLines = 1
            )
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
        }
    }
}

private fun shiftDateKey(dateKey: String, deltaDays: Int): String {
    val parts = dateKey.split("-")
    val y = parts.getOrNull(0)?.toIntOrNull() ?: return dateKey
    val m = parts.getOrNull(1)?.toIntOrNull() ?: return dateKey
    val d = parts.getOrNull(2)?.toIntOrNull() ?: return dateKey
    val cal = Calendar.getInstance().apply {
        clear()
        set(y, (m - 1).coerceIn(0, 11), d.coerceIn(1, 31))
        add(Calendar.DAY_OF_MONTH, deltaDays)
    }
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}
