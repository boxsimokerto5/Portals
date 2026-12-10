package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.csv.SchoolCsvHelper
import com.example.data.export.SchoolLetterheadStore
import com.example.data.export.SchoolReportExportHelper
import com.example.data.model.AttendanceRecord
import com.example.data.model.GeneratedAccountCredential
import com.example.data.model.PrintableAccountCard
import com.example.data.model.SchoolClassRoom
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.model.StudentMonthlyAttendanceSummary
import com.example.data.model.TeacherProfile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.formatRupiah
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class AdminExportCategory(val label: String) {
    ATTENDANCE_MONTHLY("Absensi Bulanan"),
    SAVINGS_CLASS("Tabungan Kelas"),
    MASTER_ROSTER("Daftar Induk"),
    STUDENT_CARDS("Kartu Siswa"),
    ACCOUNT_CARDS("Kartu Akun")
}

private enum class MasterRosterMode(val label: String) {
    STUDENTS_ACTIVE("Siswa Aktif"),
    STUDENTS_ALUMNI("Alumni"),
    STUDENTS_ALL("Semua Siswa"),
    TEACHERS("Guru & Wali Kelas")
}

private enum class AccountCardRoleMode(val label: String) {
    PARENTS("Wali Murid"),
    TEACHERS("Guru & Wali Kelas")
}

@Composable
fun SchoolAdminExportSheet(
    school: SchoolTenant,
    classes: List<SchoolClassRoom>,
    teachers: List<TeacherProfile>,
    students: List<Student>,
    parents: List<TeacherProfile>,
    recentCredentialsByEmail: Map<String, GeneratedAccountCredential>,
    initialCategory: AdminExportCategory = AdminExportCategory.ATTENDANCE_MONTHLY,
    initialTeachersMaster: Boolean = false,
    initialTeachersCards: Boolean = false,
    fetchMonthlyAttendance: suspend (yearMonth: String) -> Result<List<AttendanceRecord>>,
    buildMonthlyReport: (List<Student>, List<AttendanceRecord>, String) -> List<StudentMonthlyAttendanceSummary>,
    onOpenEditLetterhead: () -> Unit,
    onShowFeedback: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var activeCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var monthOffset by remember { mutableIntStateOf(0) }
    var selectedClassFilter by remember { mutableStateOf("") } // "" = Semua Kelas
    var masterMode by remember(initialTeachersMaster) {
        mutableStateOf(if (initialTeachersMaster) MasterRosterMode.TEACHERS else MasterRosterMode.STUDENTS_ACTIVE)
    }
    var cardRoleMode by remember(initialTeachersCards) {
        mutableStateOf(if (initialTeachersCards) AccountCardRoleMode.TEACHERS else AccountCardRoleMode.PARENTS)
    }

    var monthlyAttendanceRecords by remember { mutableStateOf<List<AttendanceRecord>>(emptyList()) }
    var isLoadingMonthly by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var showStudentCardStudio by remember { mutableStateOf(false) }

    val activeYearMonth = remember(monthOffset) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
        SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time)
    }

    LaunchedEffect(activeCategory, activeYearMonth, school.id) {
        if (activeCategory == AdminExportCategory.ATTENDANCE_MONTHLY && school.id.isNotBlank()) {
            isLoadingMonthly = true
            fetchMonthlyAttendance(activeYearMonth)
                .onSuccess { monthlyAttendanceRecords = it }
                .onFailure { onShowFeedback(it.message ?: "Gagal memuat data absensi bulanan.") }
            isLoadingMonthly = false
        }
    }

    val classNames = remember(classes, students) {
        (classes.map { it.className } + students.map { it.className })
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("Alumni", ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }

    val parentsByUserId = remember(parents) { parents.associateBy { it.userId } }
    val logoBitmap = remember(school.logoBase64) { SchoolLetterheadStore.decodeLogoBitmap(school.logoBase64) }

    val monthlyRows = remember(students, monthlyAttendanceRecords, selectedClassFilter) {
        buildMonthlyReport(students, monthlyAttendanceRecords, selectedClassFilter)
    }

    val activeStudentsFiltered = remember(students, selectedClassFilter) {
        val active = students.filter { !it.className.trim().startsWith("Alumni", ignoreCase = true) }
        if (selectedClassFilter.isBlank()) active
        else active.filter { it.className.equals(selectedClassFilter, ignoreCase = true) }
    }

    val masterStudents = remember(students, masterMode, selectedClassFilter) {
        val scoped = when (masterMode) {
            MasterRosterMode.STUDENTS_ACTIVE -> students.filter { !it.className.trim().startsWith("Alumni", ignoreCase = true) }
            MasterRosterMode.STUDENTS_ALUMNI -> students.filter { it.className.trim().startsWith("Alumni", ignoreCase = true) }
            MasterRosterMode.STUDENTS_ALL -> students
            MasterRosterMode.TEACHERS -> emptyList()
        }
        if (selectedClassFilter.isBlank() || masterMode == MasterRosterMode.STUDENTS_ALUMNI) scoped
        else scoped.filter { it.className.equals(selectedClassFilter, ignoreCase = true) }
    }

    val printableCards = remember(
        cardRoleMode,
        selectedClassFilter,
        students,
        parentsByUserId,
        teachers,
        recentCredentialsByEmail,
        school.schoolCode
    ) {
        when (cardRoleMode) {
            AccountCardRoleMode.PARENTS -> {
                val baseStudents = students
                    .filter { !it.className.trim().startsWith("Alumni", ignoreCase = true) }
                    .let { list ->
                        if (selectedClassFilter.isBlank()) list
                        else list.filter { it.className.equals(selectedClassFilter, ignoreCase = true) }
                    }
                    .sortedWith(compareBy<Student> { it.className.lowercase() }.thenBy { it.name.lowercase() })

                baseStudents.mapNotNull { st ->
                    val parent = parentsByUserId[st.parentUserId]
                    val email = parent?.email.orEmpty().trim()
                    val cached = if (email.isNotBlank()) recentCredentialsByEmail[email.lowercase()] else null
                    if (parent == null && cached == null) return@mapNotNull null
                    PrintableAccountCard(
                        roleLabel = "WALI MURID",
                        displayName = parent?.displayName ?: st.parentName.ifBlank { "Wali ${st.name}" },
                        studentName = st.name,
                        nis = st.nis,
                        className = st.className,
                        email = email,
                        phone = parent?.phone.orEmpty(),
                        password = cached?.password.orEmpty(),
                        schoolCode = school.schoolCode
                    )
                }
            }
            AccountCardRoleMode.TEACHERS -> {
                teachers
                    .sortedBy { it.displayName.lowercase() }
                    .map { t ->
                        val email = t.email.orEmpty().trim()
                        val cached = if (email.isNotBlank()) recentCredentialsByEmail[email.lowercase()] else null
                        PrintableAccountCard(
                            roleLabel = "GURU",
                            displayName = t.displayName,
                            className = t.className,
                            email = SchoolCsvHelper.formatDisplayLoginHandle(email),
                            phone = t.phone,
                            password = cached?.password.orEmpty(),
                            schoolCode = school.schoolCode
                        )
                    }
            }
        }
    }

    // Pending file holders for CreateDocument SAF launchers
    var pendingPdfFile by remember { mutableStateOf<File?>(null) }
    var pendingCsvContent by remember { mutableStateOf("") }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val src = pendingPdfFile
        if (uri != null && src != null) {
            SchoolReportExportHelper.copyFileToUri(context, src, uri)
                .onSuccess { onShowFeedback("Laporan PDF ber-kop sekolah berhasil disimpan.") }
                .onFailure { onShowFeedback(it.message ?: "Gagal menyimpan file PDF.") }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null && pendingCsvContent.isNotEmpty()) {
            com.example.data.csv.SchoolCsvHelper.writeExcelCsvToUri(context, uri, pendingCsvContent)
                .onSuccess { onShowFeedback("File Excel (.csv) berhasil disimpan.") }
                .onFailure { onShowFeedback(it.message ?: "Gagal menyimpan file Excel CSV.") }
        }
    }

    fun buildCurrentPdfResult(): Result<File> = when (activeCategory) {
        AdminExportCategory.ATTENDANCE_MONTHLY -> SchoolReportExportHelper.generateMonthlyAttendancePdf(
            context = context,
            school = school,
            yearMonth = activeYearMonth,
            classFilter = selectedClassFilter,
            rows = monthlyRows
        )
        AdminExportCategory.SAVINGS_CLASS -> SchoolReportExportHelper.generateSavingsRecapPdf(
            context = context,
            school = school,
            classFilter = selectedClassFilter,
            students = students
        )
        AdminExportCategory.MASTER_ROSTER -> {
            if (masterMode == MasterRosterMode.TEACHERS) {
                SchoolReportExportHelper.generateTeacherMasterPdf(context, school, teachers)
            } else {
                SchoolReportExportHelper.generateStudentMasterPdf(
                    context = context,
                    school = school,
                    scopeLabel = buildString {
                        append(masterMode.label)
                        if (selectedClassFilter.isNotBlank() && masterMode != MasterRosterMode.STUDENTS_ALUMNI) {
                            append(" • $selectedClassFilter")
                        }
                    },
                    students = masterStudents,
                    parentsByUserId = parentsByUserId
                )
            }
        }
        AdminExportCategory.STUDENT_CARDS -> com.example.data.export.StudentIdCardPdfHelper.generateStudentIdCardsPdf(
            context = context,
            school = school,
            scopeLabel = selectedClassFilter.ifBlank { "Semua Kelas" },
            students = activeStudentsFiltered,
            config = com.example.data.model.StudentCardPrintConfig()
        )
        AdminExportCategory.ACCOUNT_CARDS -> SchoolReportExportHelper.generateAccountCardsPdf(
            context = context,
            school = school,
            titleLabel = "KARTU AKUN ${cardRoleMode.label.uppercase()} PORTAL SEKOLAH",
            cards = printableCards
        )
    }

    fun buildCurrentCsvPair(): Pair<String, String> = when (activeCategory) {
        AdminExportCategory.ATTENDANCE_MONTHLY -> {
            "absensi_${activeYearMonth}.csv" to SchoolReportExportHelper.buildMonthlyAttendanceCsv(
                school = school,
                yearMonth = activeYearMonth,
                classFilter = selectedClassFilter,
                rows = monthlyRows
            )
        }
        AdminExportCategory.SAVINGS_CLASS -> {
            "tabungan_kelas.csv" to SchoolReportExportHelper.buildSavingsRecapCsv(
                school = school,
                classFilter = selectedClassFilter,
                students = students
            )
        }
        AdminExportCategory.MASTER_ROSTER,
        AdminExportCategory.STUDENT_CARDS -> {
            if (activeCategory == AdminExportCategory.MASTER_ROSTER && masterMode == MasterRosterMode.TEACHERS) {
                "daftar_induk_guru.csv" to SchoolReportExportHelper.buildTeacherMasterCsv(school, teachers)
            } else {
                val csvStudents = if (activeCategory == AdminExportCategory.STUDENT_CARDS) activeStudentsFiltered else masterStudents
                val csvLabel = if (activeCategory == AdminExportCategory.STUDENT_CARDS) {
                    selectedClassFilter.ifBlank { "Semua Kelas" }
                } else masterMode.label
                "daftar_siswa_kartu.csv" to SchoolReportExportHelper.buildStudentMasterCsv(
                    school = school,
                    scopeLabel = csvLabel,
                    students = csvStudents,
                    parentsByUserId = parentsByUserId
                )
            }
        }
        AdminExportCategory.ACCOUNT_CARDS -> {
            "kartu_akun_${cardRoleMode.name.lowercase()}.csv" to SchoolReportExportHelper.buildAccountCardsCsv(
                school = school,
                cards = printableCards
            )
        }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Ekspor PDF Ber-Kop & Excel CSV",
        subtitle = "Cetak laporan resmi dengan Kop & Logo Sekolah atau unduh Excel (.csv)"
    ) {
        // 1. Live Official School Letterhead (Kop & Logo) Preview Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StatusPill(
                        text = "PRATINJAU KOP SURAT PDF",
                        textColor = StatusHadir,
                        backgroundColor = StatusHadirBg
                    )
                    OutlinedButton(
                        onClick = onOpenEditLetterhead,
                        enabled = !isExporting,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("adm_export_edit_kop_btn")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Atur Kop & Logo")
                    }
                }

                // Miniature paper letterhead matching PDF layout
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(StatusHadirBg)
                                    .border(1.dp, StatusHadir.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            ) {
                                if (logoBitmap != null) {
                                    Image(
                                        bitmap = logoBitmap.asImageBitmap(),
                                        contentDescription = "Logo resmi sekolah",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().padding(3.dp)
                                    )
                                } else {
                                    val initials = school.name.split(" ").filter { it.isNotBlank() }
                                        .take(2).joinToString("") { it.first().uppercaseChar().toString() }.ifBlank { "PS" }
                                    Text(
                                        text = initials,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = StatusHadir
                                    )
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = school.headerSubtitle.ifBlank { "PORTAL SEKOLAH INDONESIA • LAPORAN RESMI" }.uppercase(Locale.forLanguageTag("id-ID")),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusHadir,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = school.name.uppercase(Locale.forLanguageTag("id-ID")),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0F172A),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val metaLine = listOfNotNull(
                                    school.npsn.takeIf { it.isNotBlank() }?.let { "NPSN: $it" },
                                    school.schoolCode.takeIf { it.isNotBlank() }?.let { "Kode: $it" },
                                    school.phone.takeIf { it.isNotBlank() }?.let { "Telp: $it" }
                                ).joinToString(" • ")
                                if (metaLine.isNotBlank()) {
                                    Text(
                                        text = metaLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF334155),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val addrLine = listOfNotNull(
                                    school.address.takeIf { it.isNotBlank() },
                                    listOf(school.city, school.province).filter { it.isNotBlank() }.joinToString(", ").takeIf { it.isNotBlank() }
                                ).joinToString(" — ")
                                Text(
                                    text = addrLine.ifBlank { "Alamat sekolah belum diatur" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF475569),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Official double-line Kop divider
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(Color(0xFF0F172A)))
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF0F172A)))
                        }

                        Text(
                            text = "TTD Kepala Sekolah: ${school.principalName.ifBlank { "Belum diatur (kolom tanda tangan kosong)" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 2. Report Type Chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            AdminExportCategory.entries.forEach { cat ->
                val icon = when (cat) {
                    AdminExportCategory.ATTENDANCE_MONTHLY -> Icons.Filled.CalendarMonth
                    AdminExportCategory.SAVINGS_CLASS -> Icons.Filled.AccountBalanceWallet
                    AdminExportCategory.MASTER_ROSTER -> Icons.Filled.Groups
                    AdminExportCategory.STUDENT_CARDS -> Icons.Filled.Badge
                    AdminExportCategory.ACCOUNT_CARDS -> Icons.Filled.Badge
                }
                FilterChip(
                    selected = activeCategory == cat,
                    onClick = { activeCategory = cat },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(cat.label, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("adm_export_tab_${cat.name.lowercase()}")
                )
            }
        }

        // 3. Contextual Filters & Live Preview
        when (activeCategory) {
            AdminExportCategory.ATTENDANCE_MONTHLY -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        IconButton(
                            onClick = { monthOffset-- },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Bulan sebelumnya")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Periode Absensi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = SchoolReportExportHelper.formatYearMonthLabel(activeYearMonth),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = { monthOffset++ },
                            enabled = monthOffset < 0,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Bulan berikutnya")
                        }
                    }
                }

                ClassFilterChipStrip(
                    classNames = classNames,
                    selectedClassFilter = selectedClassFilter,
                    onSelect = { selectedClassFilter = it }
                )

                if (isLoadingMonthly) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else if (monthlyRows.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Filled.CalendarMonth,
                        title = "Belum Ada Data Siswa Aktif",
                        message = "Tambahkan siswa aktif atau ubah filter kelas untuk mencetak rekap absensi bulanan."
                    )
                } else {
                    val totH = monthlyRows.sumOf { it.hadirCount }
                    val totS = monthlyRows.sumOf { it.sakitCount }
                    val totI = monthlyRows.sumOf { it.izinCount }
                    val totA = monthlyRows.sumOf { it.alphaCount }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = StatusHadirBg.copy(alpha = 0.55f)),
                        border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Siap Cetak: ${monthlyRows.size} Siswa (${selectedClassFilter.ifBlank { "Semua Kelas" }})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = StatusHadir
                            )
                            Text(
                                text = "Total Akumulasi Bulan Ini: Hadir $totH • Sakit $totS • Izin $totI • Alpha $totA",
                                style = MaterialTheme.typography.bodySmall
                            )
                            HorizontalDivider(color = StatusHadir.copy(alpha = 0.2f))
                            monthlyRows.take(3).forEach { row ->
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${row.student.name} (${row.student.className})",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "H:${row.hadirCount} S:${row.sakitCount} I:${row.izinCount} A:${row.alphaCount} (${row.attendancePercent}%)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        fontWeight = FontWeight.SemiBold,
                                        color = StatusHadir
                                    )
                                }
                            }
                            if (monthlyRows.size > 3) {
                                Text(
                                    text = "+ ${monthlyRows.size - 3} siswa lainnya termasuk dalam tabel PDF/CSV",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            AdminExportCategory.SAVINGS_CLASS -> {
                ClassFilterChipStrip(
                    classNames = classNames,
                    selectedClassFilter = selectedClassFilter,
                    onSelect = { selectedClassFilter = it }
                )
                if (activeStudentsFiltered.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Filled.AccountBalanceWallet,
                        title = "Belum Ada Data Tabungan",
                        message = "Tambahkan siswa aktif atau ubah filter kelas untuk mencetak rekap tabungan."
                    )
                } else {
                    val totalBalance = activeStudentsFiltered.sumOf { it.savingsBalance }
                    val classBreakdown = remember(activeStudentsFiltered) {
                        activeStudentsFiltered.groupBy { it.className.ifBlank { "Tanpa Kelas" } }
                            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
                    }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = StatusIzinBg.copy(alpha = 0.55f)),
                        border = BorderStroke(1.dp, StatusIzin.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Total Tabungan (${activeStudentsFiltered.size} Siswa)",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusIzin
                            )
                            Text(
                                text = formatRupiah(totalBalance),
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.ExtraBold,
                                color = StatusIzin
                            )
                            HorizontalDivider(color = StatusIzin.copy(alpha = 0.2f))
                            classBreakdown.entries.take(4).forEach { (clsName, list) ->
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "$clsName (${list.size} siswa)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = formatRupiah(list.sumOf { it.savingsBalance }),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        fontWeight = FontWeight.Bold,
                                        color = StatusIzin
                                    )
                                }
                            }
                            if (classBreakdown.size > 4) {
                                Text(
                                    text = "+ ${classBreakdown.size - 4} kelas lainnya • PDF & CSV memuat ringkasan per kelas + rincian siswa",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = "PDF & Excel CSV memuat rekap saldo per kelas sekaligus rincian per siswa.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            AdminExportCategory.MASTER_ROSTER -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    MasterRosterMode.entries.forEach { mode ->
                        FilterChip(
                            selected = masterMode == mode,
                            onClick = { masterMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("adm_export_master_${mode.name.lowercase()}")
                        )
                    }
                }
                if (masterMode == MasterRosterMode.STUDENTS_ACTIVE || masterMode == MasterRosterMode.STUDENTS_ALL) {
                    ClassFilterChipStrip(
                        classNames = classNames,
                        selectedClassFilter = selectedClassFilter,
                        onSelect = { selectedClassFilter = it }
                    )
                }
                val itemCount = if (masterMode == MasterRosterMode.TEACHERS) teachers.size else masterStudents.size
                if (itemCount == 0) {
                    EmptyStatePanel(
                        icon = Icons.Filled.Groups,
                        title = "Belum Ada Data ${masterMode.label}",
                        message = "Tambahkan data terlebih dahulu atau pilih kategori daftar induk lainnya."
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Siap ekspor: $itemCount data (${masterMode.label})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (masterMode == MasterRosterMode.TEACHERS) {
                                teachers.take(3).forEach { t ->
                                    Text(
                                        text = "• ${t.displayName} (${t.className.ifBlank { "Belum ada kelas" }}) — ${t.email.orEmpty().ifBlank { "-" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                masterStudents.take(3).forEach { st ->
                                    Text(
                                        text = "• ${st.name} (${st.className} • NIS ${st.nis}) — Wali: ${st.parentName.ifBlank { "-" }}",
                                        style = MaterialTheme.typography.labelSmall,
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

            AdminExportCategory.STUDENT_CARDS -> {
                ClassFilterChipStrip(
                    classNames = classNames,
                    selectedClassFilter = selectedClassFilter,
                    onSelect = { selectedClassFilter = it }
                )
                val nikCount = remember(activeStudentsFiltered) {
                    activeStudentsFiltered.count { com.example.data.attendance.StudentQrHelper.hasValidNik(it) }
                }
                if (activeStudentsFiltered.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Filled.Badge,
                        title = "Belum Ada Siswa Aktif",
                        message = "Tambahkan siswa aktif atau ubah filter kelas untuk mencetak Kartu Pelajar & Barcode NIK."
                    )
                } else {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F9FF)),
                        border = BorderStroke(1.dp, Color(0xFFBAE6FD)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "${activeStudentsFiltered.size} Kartu Siswa Siap Cetak (${selectedClassFilter.ifBlank { "Semua Kelas" }})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0369A1)
                            )
                            Text(
                                text = "Otomatis memakai Logo & Nama Sekolah di atas, foto siswa, Barcode NIK ($nikCount/${activeStudentsFiltered.size} NIK lengkap), dan tema jenjang TK / SD / SMP / SMA.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF334155)
                            )
                            Button(
                                onClick = { showStudentCardStudio = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("adm_open_student_card_studio_btn")
                            ) {
                                Icon(Icons.Filled.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Pratinjau & Atur Desain Kartu (TK/SD/SMP/SMA)")
                            }
                        }
                    }
                }
            }

            AdminExportCategory.ACCOUNT_CARDS -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AccountCardRoleMode.entries.forEach { mode ->
                        FilterChip(
                            selected = cardRoleMode == mode,
                            onClick = { cardRoleMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("adm_export_cards_${mode.name.lowercase()}")
                        )
                    }
                }
                if (cardRoleMode == AccountCardRoleMode.PARENTS) {
                    ClassFilterChipStrip(
                        classNames = classNames,
                        selectedClassFilter = selectedClassFilter,
                        onSelect = { selectedClassFilter = it }
                    )
                }
                val withKnownPwCount = printableCards.count { it.password.isNotBlank() }
                if (printableCards.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Filled.Badge,
                        title = "Belum Ada Akun Siap Cetak",
                        message = "Tambahkan akun Guru/Wali terlebih dahulu atau ubah filter kelas."
                    )
                } else {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = StatusHadirBg.copy(alpha = 0.5f)),
                        border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "${printableCards.size} Kartu Akun (${cardRoleMode.label}) • 8 kartu/halaman A4",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = StatusHadir
                            )
                            val sample = printableCards.first()
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = "Contoh Kartu: ${sample.displayName} (${sample.roleLabel})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val subLine = listOfNotNull(
                                        sample.studentName.takeIf { it.isNotBlank() }?.let { "Siswa: $it" },
                                        sample.className.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ")
                                    if (subLine.isNotBlank()) {
                                        Text(subLine, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        text = "Login: ${sample.email.ifBlank { "-" }}  •  Kode: ${sample.schoolCode}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = StatusHadir
                                    )
                                }
                            }
                            Text(
                                text = if (withKnownPwCount > 0) {
                                    "$withKnownPwCount kartu berisi kata sandi sementara terbaru dari sesi ini. Akun lama menampilkan kolom tulis sandi/reset."
                                } else {
                                    "Kartu berisi Kode Sekolah, Nama, & Email Login. Sandi terenkripsi di server sehingga menampilkan kolom tulis (atau Reset Sandi dulu sebelum cetak)."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (isExporting) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        HorizontalDivider()

        val canExport = !isExporting && when (activeCategory) {
            AdminExportCategory.ATTENDANCE_MONTHLY -> !isLoadingMonthly && monthlyRows.isNotEmpty()
            AdminExportCategory.SAVINGS_CLASS -> activeStudentsFiltered.isNotEmpty()
            AdminExportCategory.MASTER_ROSTER -> if (masterMode == MasterRosterMode.TEACHERS) teachers.isNotEmpty() else masterStudents.isNotEmpty()
            AdminExportCategory.STUDENT_CARDS -> activeStudentsFiltered.isNotEmpty()
            AdminExportCategory.ACCOUNT_CARDS -> printableCards.isNotEmpty()
        }

        fun runPdfAsync(onReady: (File) -> Unit) {
            coroutineScope.launch {
                isExporting = true
                val result = withContext(Dispatchers.IO) { buildCurrentPdfResult() }
                isExporting = false
                result.onSuccess(onReady)
                    .onFailure { onShowFeedback(it.message ?: "Gagal membuat PDF laporan.") }
            }
        }

        // 4. PDF & CSV Action Buttons
        Button(
            onClick = {
                runPdfAsync { pdfFile ->
                    SchoolReportExportHelper.printPdfFile(
                        context = context,
                        pdfFile = pdfFile,
                        jobTitle = "${activeCategory.label} - ${school.name}"
                    ).onFailure { err ->
                        onShowFeedback(err.message ?: "Gagal membuka dialog cetak PDF.")
                    }
                }
            },
            enabled = canExport,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("adm_export_print_pdf_btn")
        ) {
            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Cetak / Pratinjau PDF Ber-Kop")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    runPdfAsync { pdfFile ->
                        pendingPdfFile = pdfFile
                        savePdfLauncher.launch(pdfFile.name)
                    }
                },
                enabled = canExport,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_export_save_pdf_btn")
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = StatusAlpha, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Unduh PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = {
                    val (csvName, csvText) = buildCurrentCsvPair()
                    pendingCsvContent = csvText
                    saveCsvLauncher.launch(csvName)
                },
                enabled = canExport,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_export_save_csv_btn")
            ) {
                Icon(Icons.Filled.TableChart, contentDescription = null, tint = StatusHadir, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Unduh Excel CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    runPdfAsync { pdfFile ->
                        SchoolReportExportHelper.shareExportFile(
                            context = context,
                            file = pdfFile,
                            mimeType = "application/pdf",
                            chooserTitle = "Bagikan ${activeCategory.label} (PDF)"
                        ).onFailure { err ->
                            onShowFeedback(err.message ?: "Tidak ada aplikasi untuk berbagi PDF.")
                        }
                    }
                },
                enabled = canExport,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_export_share_pdf_btn")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Bagikan PDF", maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    coroutineScope.launch {
                        isExporting = true
                        val csvResult = withContext(Dispatchers.IO) {
                            val (csvName, csvText) = buildCurrentCsvPair()
                            SchoolReportExportHelper.writeCsvCacheFile(context, csvName, csvText)
                        }
                        isExporting = false
                        csvResult
                            .onSuccess { csvFile ->
                                SchoolReportExportHelper.shareExportFile(
                                    context = context,
                                    file = csvFile,
                                    mimeType = "text/csv",
                                    chooserTitle = "Bagikan ${activeCategory.label} (Excel CSV)"
                                ).onFailure { err ->
                                    onShowFeedback(err.message ?: "Tidak ada aplikasi untuk berbagi CSV.")
                                }
                            }
                            .onFailure { onShowFeedback(it.message ?: "Gagal membuat CSV.") }
                    }
                },
                enabled = canExport,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_export_share_csv_btn")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Bagikan CSV", maxLines = 1)
            }
        }

        OutlinedButton(
            onClick = onDismiss,
            enabled = !isExporting,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Tutup")
        }
    }

    if (showStudentCardStudio) {
        StudentIdCardStudioSheet(
            school = school,
            scopeLabel = selectedClassFilter.ifBlank { "Semua Kelas" },
            students = activeStudentsFiltered,
            onShowMessage = onShowFeedback,
            onDismiss = { showStudentCardStudio = false }
        )
    }
}

@Composable
private fun ClassFilterChipStrip(
    classNames: List<String>,
    selectedClassFilter: String,
    onSelect: (String) -> Unit
) {
    if (classNames.isEmpty()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        FilterChip(
            selected = selectedClassFilter.isBlank(),
            onClick = { onSelect("") },
            label = { Text("Semua Kelas") }
        )
        classNames.forEach { cls ->
            FilterChip(
                selected = selectedClassFilter.equals(cls, ignoreCase = true),
                onClick = { onSelect(cls) },
                label = { Text(cls) }
            )
        }
    }
}

@Composable
fun SchoolLetterheadEditorSheet(
    school: SchoolTenant,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (updatedSchool: SchoolTenant) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(school.name) }
    var headerSubtitle by remember { mutableStateOf(school.headerSubtitle) }
    var npsn by remember { mutableStateOf(school.npsn) }
    var address by remember { mutableStateOf(school.address) }
    var phone by remember { mutableStateOf(school.phone) }
    var city by remember { mutableStateOf(school.city) }
    var province by remember { mutableStateOf(school.province) }
    var principalName by remember { mutableStateOf(school.principalName) }
    var principalNip by remember { mutableStateOf(school.principalNip) }
    var logoBase64 by remember { mutableStateOf(school.logoBase64) }
    var photoNote by remember { mutableStateOf<String?>(null) }

    val logoBitmap: Bitmap? = remember(logoBase64) {
        SchoolLetterheadStore.decodeLogoBitmap(logoBase64)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            SchoolLetterheadStore.encodeLogoFromUri(context, uri)
                .onSuccess { b64 ->
                    logoBase64 = b64
                    photoNote = "Logo sekolah berhasil dipilih."
                }
                .onFailure { err ->
                    photoNote = err.message ?: "Gagal memproses logo sekolah."
                }
        }
    }

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = "Profil, Kop Surat & Logo Sekolah",
        subtitle = "Kode Sekolah: ${school.schoolCode} • Otomatis dipakai pada setiap cetak PDF"
    ) {
        // Logo Upload Section (Zero-Permission Android Photo Picker)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                ) {
                    if (logoBitmap != null) {
                        Image(
                            bitmap = logoBitmap.asImageBitmap(),
                            contentDescription = "Pratinjau logo sekolah",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(4.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Image,
                            contentDescription = "Logo belum dipilih",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Logo Resmi Sekolah",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("adm_kop_pick_logo_btn")
                        ) {
                            Text(if (logoBitmap != null) "Ganti Logo" else "Pilih Logo")
                        }
                        if (logoBase64.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    logoBase64 = ""
                                    photoNote = "Logo dihapus."
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus logo", tint = StatusAlpha)
                            }
                        }
                    }
                    if (!photoNote.isNullOrBlank()) {
                        Text(photoNote!!, style = MaterialTheme.typography.labelSmall, color = StatusHadir)
                    }
                }
            }
        }

        OutlinedTextField(
            value = headerSubtitle,
            onValueChange = { headerSubtitle = it },
            label = { Text("Kop Baris Atas (Opsional)") },
            placeholder = { Text("Misal: PEMERINTAH KOTA SURABAYA / DINAS PENDIDIKAN") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Sekolah") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = npsn,
            onValueChange = { npsn = it },
            label = { Text("NPSN") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Alamat Lengkap Sekolah") },
            placeholder = { Text("Jl. Pendidikan No. 10, Kec. ...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Telepon / WA Sekolah") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text("Kota / Kab.") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = province,
                onValueChange = { province = it },
                label = { Text("Provinsi") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = principalName,
            onValueChange = { principalName = it },
            label = { Text("Nama Kepala Sekolah (TTD Laporan)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = principalNip,
            onValueChange = { principalNip = it },
            label = { Text("NIP Kepala Sekolah (Opsional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("Batal") }
            Button(
                onClick = {
                    onConfirm(
                        school.copy(
                            name = name.trim(),
                            npsn = npsn.trim(),
                            city = city.trim(),
                            province = province.trim(),
                            headerSubtitle = headerSubtitle.trim(),
                            address = address.trim(),
                            phone = phone.trim(),
                            principalName = principalName.trim(),
                            principalNip = principalNip.trim(),
                            logoBase64 = logoBase64
                        )
                    )
                },
                enabled = !isBusy && name.trim().length >= 3,
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_kop_save_btn")
            ) { Text("Simpan Kop & Profil") }
        }
    }
}
