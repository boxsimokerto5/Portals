package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EscalatorWarning
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.auth.ChangeOwnPasswordSheet
import com.example.data.csv.SchoolCsvHelper
import com.example.data.export.SchoolLetterheadStore
import com.example.data.export.SchoolSubjectsStore
import com.example.data.model.AttendanceRecord
import com.example.data.model.CalendarNote
import com.example.data.model.ClassDailyMonitoringSummary
import com.example.data.model.GeneratedAccountCredential
import com.example.data.model.NewsAudienceRole
import com.example.data.model.PortalRole
import com.example.data.model.SchoolClassRoom
import com.example.data.model.SchoolInfoBanner
import com.example.data.model.SchoolSubject
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.model.StudentActivitySummary
import com.example.data.model.StudentBiodataHelper
import com.example.data.model.TeacherProfile
import com.example.data.pocketbase.PocketBaseClient
import com.example.data.pocketbase.PocketBaseSession
import com.example.data.repository.MultiTenantRepository
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.formatRupiah
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg
import kotlinx.coroutines.launch

private enum class SchoolAdminTab(val label: String) {
    OVERVIEW("Beranda"),
    CLASSES("Kelas"),
    TEACHERS("Guru"),
    STUDENTS_PARENTS("Siswa"),
    BANNERS("Info")
}

private data class CredentialBatchResult(
    val credentials: List<GeneratedAccountCredential>,
    val errors: List<String> = emptyList()
)

@Composable
fun SchoolAdminScreen(
    pbClient: PocketBaseClient,
    session: PocketBaseSession,
    onSignedOut: () -> Unit
) {
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val repo = remember(pbClient) { MultiTenantRepository(pbClient) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(SchoolAdminTab.OVERVIEW) }
    var school by remember {
        mutableStateOf(
            SchoolLetterheadStore.mergeWithLocal(
                context = context,
                remote = SchoolTenant(
                    id = session.schoolId,
                    ownerId = session.userId,
                    schoolCode = session.schoolCode,
                    name = session.schoolName.ifBlank { "Sekolah Terdaftar" }
                )
            )
        )
    }
    var classes by remember { mutableStateOf<List<SchoolClassRoom>>(emptyList()) }
    var profiles by remember { mutableStateOf<List<TeacherProfile>>(emptyList()) }
    var students by remember { mutableStateOf<List<Student>>(emptyList()) }
    var banners by remember { mutableStateOf<List<SchoolInfoBanner>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isActionBusy by remember { mutableStateOf(false) }
    var studentQuery by remember { mutableStateOf("") }

    var showCreateTeacherSheet by remember { mutableStateOf(false) }
    var showCreateStudentSheet by remember { mutableStateOf(false) }
    var showCsvTeachersSheet by remember { mutableStateOf(false) }
    var showCsvStudentsSheet by remember { mutableStateOf(false) }
    var showClassFormSheet by remember { mutableStateOf(false) }
    var editingClass by remember { mutableStateOf<SchoolClassRoom?>(null) }
    var managingRosterClass by remember { mutableStateOf<SchoolClassRoom?>(null) }
    var targetStudentForParent by remember { mutableStateOf<Student?>(null) }
    var showCreateBannerSheet by remember { mutableStateOf(false) }
    var showEditSchoolSheet by remember { mutableStateOf(false) }
    var showChangePasswordSheet by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var credentialBatchResult by remember { mutableStateOf<CredentialBatchResult?>(null) }
    var resetPasswordTarget by remember { mutableStateOf<TeacherProfile?>(null) }
    var editingTeacher by remember { mutableStateOf<TeacherProfile?>(null) }
    var deletingTeacher by remember { mutableStateOf<TeacherProfile?>(null) }
    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var deletingStudent by remember { mutableStateOf<Student?>(null) }
    var editingParent by remember { mutableStateOf<TeacherProfile?>(null) }
    var deletingParent by remember { mutableStateOf<TeacherProfile?>(null) }
    var selectedDateKey by remember { mutableStateOf(todayMonitoringDateKey()) }
    var attendanceByDate by remember { mutableStateOf<List<AttendanceRecord>>(emptyList()) }
    var selectedMonitoringClass by remember { mutableStateOf<ClassDailyMonitoringSummary?>(null) }
    var showPromotionSheet by remember { mutableStateOf(false) }
    var promotionInitialClass by remember { mutableStateOf<SchoolClassRoom?>(null) }
    var studentScopeFilter by remember { mutableStateOf("ALL") }
    var officialCalendarEvents by remember { mutableStateOf<List<CalendarNote>>(emptyList()) }
    var showOfficialCalendarSheet by remember { mutableStateOf(false) }
    var showExportCenterSheet by remember { mutableStateOf(false) }
    var exportInitialCategory by remember { mutableStateOf(AdminExportCategory.ATTENDANCE_MONTHLY) }
    var exportInitialTeachersMaster by remember { mutableStateOf(false) }
    var exportInitialTeachersCards by remember { mutableStateOf(false) }
    var reopenExportAfterKopEdit by remember { mutableStateOf(false) }
    var subjects by remember { mutableStateOf<List<SchoolSubject>>(emptyList()) }
    var showSubjectsSheet by remember { mutableStateOf(false) }
    var recentCredentialsByEmail by remember { mutableStateOf<Map<String, GeneratedAccountCredential>>(emptyMap()) }
    var selectedStudentForDetail by remember { mutableStateOf<Student?>(null) }
    var detailSummary by remember { mutableStateOf(StudentActivitySummary()) }
    var isDetailSummaryLoading by remember { mutableStateOf(false) }
    var isStudentPhotoUploading by remember { mutableStateOf(false) }
    var showNewsGalleryHub by remember { mutableStateOf(false) }

    fun openStudentDetail(student: Student) {
        selectedStudentForDetail = student
        detailSummary = StudentActivitySummary()
        isDetailSummaryLoading = true
        scope.launch {
            repo.fetchStudentActivitySummary(student.id)
                .onSuccess { detailSummary = it }
            isDetailSummaryLoading = false
        }
    }

    fun openExportCenter(
        category: AdminExportCategory = AdminExportCategory.ATTENDANCE_MONTHLY,
        teachersMaster: Boolean = false,
        teachersCards: Boolean = false
    ) {
        exportInitialCategory = category
        exportInitialTeachersMaster = teachersMaster
        exportInitialTeachersCards = teachersCards
        showExportCenterSheet = true
    }

    fun rememberGeneratedCredentials(creds: List<GeneratedAccountCredential>) {
        if (creds.isEmpty()) return
        val next = recentCredentialsByEmail.toMutableMap()
        creds.forEach { cred ->
            val key = cred.email.trim().lowercase()
            if (key.isNotBlank()) {
                next[key] = cred
            }
        }
        recentCredentialsByEmail = next
    }

    val teachers = remember(profiles) {
        profiles.filter { it.role.equals(PortalRole.TEACHER.raw, ignoreCase = true) }
    }
    val parents = remember(profiles) {
        profiles.filter { it.role.equals(PortalRole.PARENT.raw, ignoreCase = true) }
    }
    val (monitoringTotals, classMonitoringSummaries) = remember(
        selectedDateKey,
        classes,
        teachers,
        students,
        attendanceByDate
    ) {
        repo.buildCrossClassMonitoringSummary(
            dateKey = selectedDateKey,
            classes = classes,
            teachers = teachers,
            students = students,
            attendanceRecords = attendanceByDate
        )
    }
    val filteredStudents = remember(students, studentQuery, studentScopeFilter) {
        val scoped = when (studentScopeFilter) {
            "ACTIVE" -> students.filter { !it.className.trim().startsWith("Alumni", ignoreCase = true) }
            "ALUMNI" -> students.filter { it.className.trim().startsWith("Alumni", ignoreCase = true) }
            else -> students
        }
        val q = studentQuery.trim()
        if (q.isEmpty()) scoped
        else scoped.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.nis.contains(q, ignoreCase = true) ||
                it.nisn.contains(q, ignoreCase = true) ||
                it.nik.contains(q, ignoreCase = true) ||
                it.jenjang.contains(q, ignoreCase = true) ||
                it.district.contains(q, ignoreCase = true) ||
                it.motherName.contains(q, ignoreCase = true) ||
                it.className.contains(q, ignoreCase = true) ||
                it.parentName.contains(q, ignoreCase = true)
        }
    }

    suspend fun reloadSchoolData() {
        isLoading = true
        repo.fetchSchoolByContext(session.schoolId, session.userId).onSuccess { loaded ->
            if (loaded != null) {
                school = SchoolLetterheadStore.mergeWithLocal(context, loaded)
            }
        }
        val activeSchoolId = school.id.ifBlank { session.schoolId }
        if (activeSchoolId.isNotBlank()) {
            repo.fetchSchoolClasses(activeSchoolId).onSuccess { classes = it }
            repo.fetchSchoolProfiles(activeSchoolId).onSuccess { profiles = it }
            repo.fetchSchoolStudents(activeSchoolId).onSuccess { students = it }
            repo.fetchSchoolAttendanceByDate(activeSchoolId, selectedDateKey).onSuccess { attendanceByDate = it }
            repo.fetchSchoolOfficialCalendarNotes(
                activeSchoolId,
                school.ownerId.ifBlank { session.userId }
            ).onSuccess { officialCalendarEvents = it }
        }
        val activeSchoolCode = school.schoolCode.ifBlank { session.schoolCode }
        if (activeSchoolId.isNotBlank() || activeSchoolCode.isNotBlank()) {
            repo.fetchSchoolSubjects(activeSchoolId, activeSchoolCode)
                .onSuccess { subjects = it }
                .onFailure {
                    val local = SchoolSubjectsStore.loadLocal(context, activeSchoolId, activeSchoolCode)
                    if (local.isNotEmpty()) subjects = local
                }
        }
        repo.fetchAllInfoBanners(activeSchoolCode)
            .onSuccess { list ->
                banners = list.filter { it.schoolCode.equals(school.schoolCode, ignoreCase = true) }
            }
        isLoading = false
    }

    LaunchedEffect(session.userId) {
        reloadSchoolData()
    }

    LaunchedEffect(selectedDateKey, school.id) {
        val activeSchoolId = school.id.ifBlank { session.schoolId }
        if (activeSchoolId.isNotBlank()) {
            repo.fetchSchoolAttendanceByDate(activeSchoolId, selectedDateKey)
                .onSuccess { attendanceByDate = it }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!showNewsGalleryHub) {
                when (activeTab) {
                    SchoolAdminTab.CLASSES -> FloatingActionButton(
                        onClick = {
                            editingClass = null
                            showClassFormSheet = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        modifier = Modifier.testTag("adm_add_class_fab")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Buat kelas baru")
                    }
                    SchoolAdminTab.TEACHERS -> FloatingActionButton(
                        onClick = { showCreateTeacherSheet = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        modifier = Modifier.testTag("adm_add_teacher_fab")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = "Buat akun guru")
                    }
                    SchoolAdminTab.STUDENTS_PARENTS -> FloatingActionButton(
                        onClick = { showCreateStudentSheet = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        modifier = Modifier.testTag("adm_add_student_fab")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Tambah siswa")
                    }
                    SchoolAdminTab.BANNERS -> FloatingActionButton(
                        onClick = { showCreateBannerSheet = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Buat pengumuman sekolah")
                    }
                    else -> Unit
                }
            }
        },
        bottomBar = {
            if (!showNewsGalleryHub) {
                NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                    NavigationBarItem(
                        selected = activeTab == SchoolAdminTab.OVERVIEW,
                        onClick = { activeTab = SchoolAdminTab.OVERVIEW },
                        icon = { Icon(Icons.Filled.Home, contentDescription = "Beranda") },
                        label = { Text(SchoolAdminTab.OVERVIEW.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                    NavigationBarItem(
                        selected = activeTab == SchoolAdminTab.CLASSES,
                        onClick = { activeTab = SchoolAdminTab.CLASSES },
                        icon = { Icon(Icons.Filled.Class, contentDescription = "Kelas") },
                        label = { Text(SchoolAdminTab.CLASSES.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("adm_nav_classes")
                    )
                    NavigationBarItem(
                        selected = activeTab == SchoolAdminTab.TEACHERS,
                        onClick = { activeTab = SchoolAdminTab.TEACHERS },
                        icon = { Icon(Icons.Filled.Groups, contentDescription = "Guru") },
                        label = { Text(SchoolAdminTab.TEACHERS.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("adm_nav_teachers")
                    )
                    NavigationBarItem(
                        selected = activeTab == SchoolAdminTab.STUDENTS_PARENTS,
                        onClick = { activeTab = SchoolAdminTab.STUDENTS_PARENTS },
                        icon = { Icon(Icons.Filled.EscalatorWarning, contentDescription = "Siswa & Wali") },
                        label = { Text(SchoolAdminTab.STUDENTS_PARENTS.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("adm_nav_students")
                    )
                    NavigationBarItem(
                        selected = activeTab == SchoolAdminTab.BANNERS,
                        onClick = { activeTab = SchoolAdminTab.BANNERS },
                        icon = { Icon(Icons.Filled.Campaign, contentDescription = "Info Sekolah") },
                        label = { Text(SchoolAdminTab.BANNERS.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFFDFCFB))
                .padding(innerPadding)
        ) {
            if (showNewsGalleryHub) {
                Box(modifier = Modifier.widthIn(max = 1000.dp).fillMaxSize()) {
                    NewsGalleryHubScreen(
                        school = school,
                        className = "Semua Kelas",
                        userId = session.userId,
                        authorName = session.displayName.ifBlank { "Admin Sekolah" },
                        viewerRole = NewsAudienceRole.SCHOOL_ADMIN,
                        pbClient = pbClient,
                        liveInfoBanners = banners,
                        liveCalendarNotes = officialCalendarEvents,
                        handleSystemBack = true,
                        onPublishOfficialBanner = { bTitle, bSubtitle, bBadge ->
                            scope.launch {
                                repo.createInfoBanner(
                                    schoolCode = school.schoolCode,
                                    badge = bBadge,
                                    title = bTitle,
                                    subtitle = bSubtitle,
                                    dateLabel = "Info Resmi",
                                    themeStyle = "EMERALD",
                                    schoolId = school.id
                                ).onSuccess { reloadSchoolData() }
                            }
                        },
                        onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                        onBack = { showNewsGalleryHub = false }
                    )
                }
            } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .widthIn(max = 900.dp)
                    .fillMaxSize()
            ) {
                // Emerald-to-Amber Curved Hero Header
                item {
                    SchoolAdminHeroHeader(
                        school = school,
                        session = session,
                        classesCount = classes.size,
                        studentsCount = students.size,
                        onRefresh = { scope.launch { reloadSchoolData() } },
                        onChangePasswordClick = { showChangePasswordSheet = true },
                        onSignOutClick = { showSignOutDialog = true }
                    )
                    if (isLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                when (activeTab) {
                    SchoolAdminTab.OVERVIEW -> {
                        item {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                SchoolAdminNoticeBanner(
                                    school = school,
                                    totals = monitoringTotals,
                                    selectedDateKey = selectedDateKey,
                                    onEditKopClick = { showEditSchoolSheet = true }
                                )

                                SchoolAdminSummaryCard(
                                    classesCount = classes.size,
                                    teachersCount = teachers.size,
                                    studentsCount = students.size,
                                    parentsCount = parents.size,
                                    totals = monitoringTotals,
                                    onOpenClasses = { activeTab = SchoolAdminTab.CLASSES },
                                    onOpenTeachers = { activeTab = SchoolAdminTab.TEACHERS },
                                    onOpenStudentsParents = { activeTab = SchoolAdminTab.STUDENTS_PARENTS }
                                )

                                SchoolAdminPastelMenuGrid(
                                    teachersCount = teachers.size,
                                    classesCount = classes.size,
                                    activeSubjectsCount = subjects.count { it.active },
                                    officialEventsCount = officialCalendarEvents.size,
                                    onCreateTeacher = { showCreateTeacherSheet = true },
                                    onUploadTeachersCsv = { showCsvTeachersSheet = true },
                                    onCreateClass = {
                                        editingClass = null
                                        showClassFormSheet = true
                                    },
                                    onUploadStudentsCsv = { showCsvStudentsSheet = true },
                                    onOpenPromotion = {
                                        promotionInitialClass = null
                                        showPromotionSheet = true
                                    },
                                    onOpenSubjects = { showSubjectsSheet = true },
                                    onOpenCalendar = { showOfficialCalendarSheet = true },
                                    onOpenExportCenter = { openExportCenter(AdminExportCategory.ATTENDANCE_MONTHLY) },
                                    onOpenNewsGallery = { showNewsGalleryHub = true },
                                    onOpenBanners = { activeTab = SchoolAdminTab.BANNERS }
                                )
                            }
                        }

                        item {
                            PrincipalMonitoringSection(
                                schoolName = school.name.ifBlank { session.schoolName.ifBlank { "Sekolah" } },
                                selectedDateKey = selectedDateKey,
                                totals = monitoringTotals,
                                summaries = classMonitoringSummaries,
                                isLoading = isLoading,
                                onChangeDateKey = { newDate -> selectedDateKey = newDate },
                                onSelectClassDetail = { summary -> selectedMonitoringClass = summary },
                                onShowFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }

                        item {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                Card(
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    border = BorderStroke(1.dp, Color(0xFFE6ECE8)),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(16.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Identitas & Kop Sekolah", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            IconButton(
                                                onClick = { showEditSchoolSheet = true },
                                                modifier = Modifier.testTag("adm_edit_letterhead_icon_btn")
                                            ) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Atur Kop dan Logo Sekolah")
                                            }
                                        }
                                        AdminInfoRow("Nama Sekolah", school.name)
                                        AdminInfoRow("Kode Multi-Tenant", school.schoolCode)
                                        AdminInfoRow("NPSN", school.npsn.ifBlank { "-" })
                                        AdminInfoRow("Kepala Sekolah", school.principalName.ifBlank { "Belum diatur" })
                                        AdminInfoRow(
                                            "Logo & Alamat Kop",
                                            when {
                                                school.logoBase64.isNotBlank() && school.address.isNotBlank() -> "Logo + Alamat Siap"
                                                school.logoBase64.isNotBlank() -> "Logo Siap (Alamat belum diisi)"
                                                school.address.isNotBlank() -> "Alamat Siap (Logo inisial)"
                                                else -> "Belum diatur"
                                            }
                                        )
                                        AdminInfoRow(
                                            "Wilayah",
                                            listOf(school.city, school.province).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "-" }
                                        )
                                        AdminInfoRow(
                                            "Total Tabungan Siswa",
                                            formatRupiah(students.sumOf { it.savingsBalance })
                                        )
                                        OutlinedButton(
                                            onClick = { showEditSchoolSheet = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("adm_overview_edit_kop_btn")
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Atur Kop Surat, Logo & Kepala Sekolah")
                                        }
                                        OutlinedButton(
                                            onClick = { showChangePasswordSheet = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("adm_overview_change_pw_btn")
                                        ) {
                                            Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Ganti Kata Sandi Akun Admin")
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color(0xFFECFDF5),
                                    border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = "Alur Pengelolaan Admin Sekolah",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF047857)
                                        )
                                        Text(
                                            text = "1. Tambah atau Upload CSV Guru — sistem otomatis membuat username pendek (guru.nama.1) & password untuk langsung dikirim ke WA Guru.\n2. Upload CSV Siswa & Wali (atau tambah satuan) — otomatis membuat akun Wali Murid yang tertaut ke anak.\n3. Buka tab Kelas untuk mengatur Wali Kelas dan memasukkan daftar siswa ke masing-masing kelas.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF064E3B)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SchoolAdminTab.CLASSES -> {
                        item {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        promotionInitialClass = null
                                        showPromotionSheet = true
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("adm_classes_promotion_btn")
                                ) {
                                    Icon(Icons.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Kenaikan Kelas Massal & Tahun Ajaran")
                                }
                                OutlinedButton(
                                    onClick = { showSubjectsSheet = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("adm_classes_subjects_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val activeSubjCount = subjects.count { it.active }
                                    Text(
                                        text = if (activeSubjCount == 0) {
                                            "Master Mata Pelajaran & KKM Sekolah"
                                        } else {
                                            "Master Mata Pelajaran & KKM ($activeSubjCount Mapel)"
                                        }
                                    )
                                }
                            }
                        }
                        if (classes.isEmpty() && !isLoading) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.Class,
                                    title = "Belum Ada Kelas Terdaftar",
                                    message = "Ketuk tombol + untuk membuat kelas baru, menetapkan wali kelas, dan memasukkan siswa ke dalamnya.",
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else {
                            items(classes, key = { "adm_cls_${it.id}" }) { cls ->
                                val classStudentsCount = students.count { it.className.equals(cls.className, ignoreCase = true) }
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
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
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = cls.className,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "T.A. ${cls.academicYear.ifBlank { "2025/2026" }} • $classStudentsCount siswa",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = if (cls.teacherName.isNotBlank()) "Wali Kelas: ${cls.teacherName}"
                                                    else "Wali Kelas: Belum ditetapkan",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (cls.teacherName.isNotBlank()) MaterialTheme.colorScheme.primary else StatusSakit
                                                )
                                            }
                                            Row {
                                                IconButton(onClick = {
                                                    editingClass = cls
                                                    showClassFormSheet = true
                                                }) {
                                                    Icon(Icons.Filled.Edit, contentDescription = "Ubah kelas")
                                                }
                                                IconButton(onClick = {
                                                    scope.launch {
                                                        repo.deleteSchoolClass(cls.id)
                                                            .onSuccess {
                                                                reloadSchoolData()
                                                                snackbarHostState.showSnackbar("${cls.className} dihapus.")
                                                            }
                                                            .onFailure {
                                                                snackbarHostState.showSnackbar(it.message ?: "Gagal menghapus kelas.")
                                                            }
                                                    }
                                                }) {
                                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus kelas", tint = StatusAlpha)
                                                }
                                            }
                                        }

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Button(
                                                onClick = { managingRosterClass = cls },
                                                modifier = Modifier
                                                    .weight(1.3f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("adm_manage_roster_${cls.id}")
                                            ) {
                                                Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Atur Kelas ($classStudentsCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            if (classStudentsCount > 0 && !cls.className.startsWith("Alumni", ignoreCase = true)) {
                                                OutlinedButton(
                                                    onClick = {
                                                        promotionInitialClass = cls
                                                        showPromotionSheet = true
                                                    },
                                                    modifier = Modifier
                                                        .weight(0.95f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("adm_class_promote_${cls.id}")
                                                ) {
                                                    Icon(Icons.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Naik/Lulus", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SchoolAdminTab.TEACHERS -> {
                        item {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showCsvTeachersSheet = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("adm_upload_csv_teachers_btn")
                                ) {
                                    Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Upload Data Guru (CSV) • Otomatis Buat Akun")
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            openExportCenter(
                                                category = AdminExportCategory.MASTER_ROSTER,
                                                teachersMaster = true
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("adm_teachers_export_master_btn")
                                    ) {
                                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Induk Guru (PDF/CSV)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            openExportCenter(
                                                category = AdminExportCategory.ACCOUNT_CARDS,
                                                teachersCards = true
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("adm_teachers_export_cards_btn")
                                    ) {
                                        Icon(Icons.Filled.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Kartu Akun Guru", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        if (teachers.isEmpty() && !isLoading) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.Groups,
                                    title = "Belum Ada Akun Guru",
                                    message = "Tambah guru satuan atau Upload CSV Guru agar sistem otomatis membuatkan akun & password siap share.",
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else {
                            items(teachers, key = { "sa_teacher_${it.id}" }) { teacher ->
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            StudentAvatar(name = teacher.displayName)
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(teacher.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text(
                                                    text = "Wali ${teacher.className} • ${students.count { it.userId == teacher.userId }} siswa",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                teacher.email?.let { mail ->
                                                    val loginDisplay = SchoolCsvHelper.formatDisplayLoginHandle(mail)
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Text(
                                                            text = loginDisplay,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.weight(1f, fill = false),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Icon(
                                                            imageVector = Icons.Filled.ContentCopy,
                                                            contentDescription = "Salin username guru",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier
                                                                .size(14.dp)
                                                                .clickable {
                                                                    clipboardManager.setText(AnnotatedString(loginDisplay))
                                                                    scope.launch { snackbarHostState.showSnackbar("Username login guru disalin.") }
                                                                }
                                                        )
                                                    }
                                                }
                                                if (teacher.phone.isNotBlank()) {
                                                    Text(
                                                        text = "WA: ${teacher.phone}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (teacher.mustChangePassword) {
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    StatusPill(
                                                        text = "Wajib Ganti Sandi",
                                                        textColor = StatusIzin,
                                                        backgroundColor = StatusIzinBg
                                                    )
                                                }
                                            }
                                            Switch(
                                                checked = teacher.active,
                                                onCheckedChange = { active ->
                                                    scope.launch {
                                                        repo.toggleManagedProfileActive(teacher.id, active)
                                                        reloadSchoolData()
                                                    }
                                                }
                                            )
                                        }

                                        HorizontalDivider()

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            OutlinedButton(
                                                onClick = { resetPasswordTarget = teacher },
                                                modifier = Modifier
                                                    .weight(1.25f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("adm_teacher_reset_pw_${teacher.id}")
                                            ) {
                                                Icon(Icons.Filled.LockReset, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Reset Sandi", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            OutlinedButton(
                                                onClick = { editingTeacher = teacher },
                                                modifier = Modifier
                                                    .weight(0.9f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("adm_teacher_edit_${teacher.id}")
                                            ) {
                                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Edit", maxLines = 1)
                                            }
                                            IconButton(
                                                onClick = { deletingTeacher = teacher },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("adm_teacher_delete_${teacher.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = "Hapus guru",
                                                    tint = StatusAlpha
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SchoolAdminTab.STUDENTS_PARENTS -> {
                        item {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showCsvStudentsSheet = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("adm_upload_csv_students_btn")
                                ) {
                                    Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Upload Data Siswa & Wali (CSV)")
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            openExportCenter(
                                                category = AdminExportCategory.MASTER_ROSTER,
                                                teachersMaster = false
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("adm_students_export_master_btn")
                                    ) {
                                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Daftar Induk", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            openExportCenter(
                                                category = AdminExportCategory.ACCOUNT_CARDS,
                                                teachersCards = false
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("adm_students_export_cards_btn")
                                    ) {
                                        Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Cetak Kartu Wali", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                OutlinedTextField(
                                    value = studentQuery,
                                    onValueChange = { studentQuery = it },
                                    label = { Text("Cari nama, NIS/NISN, NIK, kelas, kecamatan, wali...") },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                val activeStudentsCount = students.count {
                                    !it.className.trim().startsWith("Alumni", ignoreCase = true)
                                }
                                val alumniCount = students.size - activeStudentsCount
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    FilterChip(
                                        selected = studentScopeFilter == "ALL",
                                        onClick = { studentScopeFilter = "ALL" },
                                        label = { Text("Semua (${students.size})") }
                                    )
                                    FilterChip(
                                        selected = studentScopeFilter == "ACTIVE",
                                        onClick = { studentScopeFilter = "ACTIVE" },
                                        label = { Text("Aktif ($activeStudentsCount)") }
                                    )
                                    FilterChip(
                                        selected = studentScopeFilter == "ALUMNI",
                                        onClick = { studentScopeFilter = "ALUMNI" },
                                        label = { Text("Alumni ($alumniCount)") }
                                    )
                                }
                            }
                        }
                        if (filteredStudents.isEmpty() && !isLoading) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.School,
                                    title = "Belum Ada Siswa di Sekolah Ini",
                                    message = "Upload CSV Siswa atau ketuk tombol + untuk menambah siswa & otomatis membuat akun Wali Murid.",
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else {
                            items(filteredStudents, key = { "adm_student_${it.id}" }) { student ->
                                val hasParentAccount = student.parentUserId.isNotBlank()
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    onClick = { openStudentDetail(student) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .testTag("adm_student_card_${student.id}")
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            StudentAvatar(
                                                name = student.name,
                                                photoUrl = StudentBiodataHelper.buildStudentPhotoUrl(student, thumb = "200x200")
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(student.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                val jenjangPrefix = student.jenjang.takeIf { it.isNotBlank() }?.let { "$it • " }.orEmpty()
                                                val idLabel = student.nisn.takeIf { it.isNotBlank() }?.let { "NISN $it" } ?: "NIS ${student.nis}"
                                                Text(
                                                    text = "$jenjangPrefix${student.className} • $idLabel",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "Wali: ${student.parentName}" +
                                                        (student.district.takeIf { it.isNotBlank() }?.let { " • Kec. $it" } ?: ""),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusPill(
                                                text = if (hasParentAccount) "Akun Wali Aktif" else "Belum Ada Akun",
                                                textColor = if (hasParentAccount) StatusHadir else StatusSakit,
                                                backgroundColor = if (hasParentAccount) StatusHadirBg else StatusSakitBg
                                            )
                                        }

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            OutlinedButton(
                                                onClick = { openStudentDetail(student) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("adm_student_detail_${student.id}")
                                            ) {
                                                Icon(Icons.Filled.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Profil", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            OutlinedButton(
                                                onClick = { editingStudent = student },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("adm_student_edit_${student.id}")
                                            ) {
                                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Edit", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            OutlinedButton(
                                                onClick = { deletingStudent = student },
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAlpha),
                                                border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.4f)),
                                                modifier = Modifier
                                                    .weight(0.95f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("adm_student_delete_${student.id}")
                                            ) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Hapus", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }

                                        if (!hasParentAccount) {
                                            Button(
                                                onClick = { targetStudentForParent = student },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("adm_student_create_parent_${student.id}")
                                            ) {
                                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Buat Akun Wali Otomatis")
                                            }
                                        } else {
                                            val linkedParent = parents.firstOrNull { it.userId == student.parentUserId }
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.padding(10.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Column(
                                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                                            modifier = Modifier.weight(1f)
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusHadir, modifier = Modifier.size(16.dp))
                                                                Text(
                                                                    text = linkedParent?.displayName ?: student.parentName,
                                                                    style = MaterialTheme.typography.labelLarge,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                            linkedParent?.email?.let { pEmail ->
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                ) {
                                                                    Text(
                                                                        text = pEmail,
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = StatusHadir,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                        modifier = Modifier.weight(1f, fill = false)
                                                                    )
                                                                    Icon(
                                                                        imageVector = Icons.Filled.ContentCopy,
                                                                        contentDescription = "Salin email wali",
                                                                        tint = StatusHadir,
                                                                        modifier = Modifier
                                                                            .size(14.dp)
                                                                            .clickable {
                                                                                clipboardManager.setText(AnnotatedString(pEmail))
                                                                                scope.launch { snackbarHostState.showSnackbar("Email wali disalin.") }
                                                                            }
                                                                    )
                                                                }
                                                            }
                                                            if (linkedParent?.mustChangePassword == true) {
                                                                Spacer(modifier = Modifier.height(2.dp))
                                                                StatusPill(
                                                                    text = "Wajib Ganti Sandi",
                                                                    textColor = StatusIzin,
                                                                    backgroundColor = StatusIzinBg
                                                                )
                                                            }
                                                        }
                                                        if (linkedParent != null) {
                                                            Switch(
                                                                checked = linkedParent.active,
                                                                onCheckedChange = { active ->
                                                                    scope.launch {
                                                                        repo.toggleManagedProfileActive(linkedParent.id, active)
                                                                        reloadSchoolData()
                                                                    }
                                                                }
                                                            )
                                                        }
                                                    }

                                                    if (linkedParent != null) {
                                                        Row(
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            OutlinedButton(
                                                                onClick = { resetPasswordTarget = linkedParent },
                                                                modifier = Modifier
                                                                    .weight(1.3f)
                                                                    .heightIn(min = 48.dp)
                                                                    .testTag("adm_parent_reset_pw_${student.id}")
                                                            ) {
                                                                Icon(Icons.Filled.LockReset, contentDescription = null, modifier = Modifier.size(16.dp))
                                                                Spacer(modifier = Modifier.width(6.dp))
                                                                Text("Reset Sandi Wali", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                            }
                                                            OutlinedButton(
                                                                onClick = { editingParent = linkedParent },
                                                                modifier = Modifier
                                                                    .weight(0.9f)
                                                                    .heightIn(min = 48.dp)
                                                                    .testTag("adm_parent_edit_${student.id}")
                                                            ) {
                                                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                                Text("Edit Wali", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SchoolAdminTab.BANNERS -> {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = Color(0xFFB45309))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Pusat Berita, Album Foto & Mading Sekolah",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF78350F)
                                            )
                                            Text(
                                                text = "Kelola berita kegiatan, kurasi draf guru, papan prestasi, mading siswa, & ekspor buletin PDF.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFF92400E)
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = { showNewsGalleryHub = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB45309)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("adm_banners_news_gallery_btn")
                                    ) {
                                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Buka Pusat Berita & Galeri Sekolah")
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = StatusHadirBg.copy(alpha = 0.55f)),
                                border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = StatusHadir)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Kalender Akademik Resmi Sekolah",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${officialCalendarEvents.size} jadwal tingkat sekolah (PTS, PAS, Rapat Wali, Bagi Rapor, Libur Khusus) otomatis tampil di kalender Guru & Wali.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = { showOfficialCalendarSheet = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("adm_banners_calendar_btn")
                                    ) {
                                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Kelola Kalender Akademik Resmi")
                                    }
                                }
                            }
                        }

                        if (banners.isEmpty() && !isLoading) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.Campaign,
                                    title = "Belum Ada Pengumuman Sekolah",
                                    message = "Ketuk tombol + untuk membuat banner pengumuman khusus ${school.name}.",
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else {
                            items(banners, key = { "adm_banner_${it.id}" }) { banner ->
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            StatusPill(banner.badge, StatusIzin, StatusIzinBg)
                                            Text(banner.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            if (banner.subtitle.isNotBlank()) {
                                                Text(banner.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        IconButton(onClick = {
                                            scope.launch {
                                                repo.deleteInfoBanner(banner.id)
                                                reloadSchoolData()
                                                snackbarHostState.showSnackbar("Pengumuman dihapus.")
                                            }
                                        }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus", tint = StatusAlpha)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (showCreateTeacherSheet) {
        CreateTeacherAutoSheet(
            classes = classes,
            isBusy = isActionBusy,
            onDismiss = { showCreateTeacherSheet = false },
            onConfirm = { name, email, phone, className ->
                scope.launch {
                    isActionBusy = true
                    repo.createTeacherAutoAccount(session.userId, school, name, email, phone, className)
                        .onSuccess { cred ->
                            showCreateTeacherSheet = false
                            rememberGeneratedCredentials(listOf(cred))
                            reloadSchoolData()
                            credentialBatchResult = CredentialBatchResult(listOf(cred))
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal membuat akun guru.")
                        }
                    isActionBusy = false
                }
            }
        )
    }

    if (showCreateStudentSheet) {
        AdminAddStudentAutoSheet(
            teachers = teachers,
            classes = classes,
            isBusy = isActionBusy,
            onDismiss = { showCreateStudentSheet = false },
            onConfirm = { teacher, name, nis, className, parentName, savings, autoParent, parentEmail, parentPhone, biodata ->
                scope.launch {
                    isActionBusy = true
                    val teacherUid = teacher?.userId ?: session.userId
                    repo.createStudentBySchoolAdmin(school, teacherUid, name, nis, className, parentName, savings, biodata)
                        .onSuccess { createdStudent ->
                            if (autoParent) {
                                repo.createParentAutoAccountAndLinkStudent(
                                    adminUid = session.userId,
                                    school = school,
                                    parentName = parentName,
                                    email = parentEmail,
                                    phone = parentPhone,
                                    targetStudent = createdStudent
                                ).onSuccess { parentCred ->
                                    showCreateStudentSheet = false
                                    rememberGeneratedCredentials(listOf(parentCred))
                                    reloadSchoolData()
                                    credentialBatchResult = CredentialBatchResult(listOf(parentCred))
                                }.onFailure { pErr ->
                                    showCreateStudentSheet = false
                                    reloadSchoolData()
                                    snackbarHostState.showSnackbar("Siswa ditambah, namun akun wali gagal: ${pErr.message}")
                                }
                            } else {
                                showCreateStudentSheet = false
                                reloadSchoolData()
                                snackbarHostState.showSnackbar("Siswa $name ditambahkan.")
                            }
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal menambahkan siswa.")
                        }
                    isActionBusy = false
                }
            }
        )
    }

    if (showCsvTeachersSheet) {
        CsvUploadTeachersSheet(
            isBusy = isActionBusy,
            onDismiss = { showCsvTeachersSheet = false },
            onImport = { rows ->
                scope.launch {
                    isActionBusy = true
                    repo.importTeachersCsv(session.userId, school, rows)
                        .onSuccess { report ->
                            showCsvTeachersSheet = false
                            reloadSchoolData()
                            if (report.createdCredentials.isNotEmpty()) {
                                rememberGeneratedCredentials(report.createdCredentials)
                                credentialBatchResult = CredentialBatchResult(
                                    credentials = report.createdCredentials,
                                    errors = report.errors
                                )
                            } else {
                                snackbarHostState.showSnackbar("Impor selesai: ${report.successCount} berhasil, ${report.skippedCount} dilewati.")
                            }
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal mengimpor CSV guru.")
                        }
                    isActionBusy = false
                }
            }
        )
    }

    if (showCsvStudentsSheet) {
        CsvUploadStudentsSheet(
            isBusy = isActionBusy,
            onDismiss = { showCsvStudentsSheet = false },
            onImport = { rows, autoParents ->
                scope.launch {
                    isActionBusy = true
                    repo.importStudentsAndParentsCsv(
                        adminUid = session.userId,
                        school = school,
                        rows = rows,
                        existingTeachers = teachers,
                        existingClasses = classes,
                        autoCreateParents = autoParents
                    ).onSuccess { report ->
                        showCsvStudentsSheet = false
                        reloadSchoolData()
                        if (report.createdCredentials.isNotEmpty()) {
                            rememberGeneratedCredentials(report.createdCredentials)
                            credentialBatchResult = CredentialBatchResult(
                                credentials = report.createdCredentials,
                                errors = report.errors
                            )
                        } else {
                            snackbarHostState.showSnackbar("Impor ${report.successCount} siswa selesai.")
                        }
                    }.onFailure {
                        snackbarHostState.showSnackbar(it.message ?: "Gagal mengimpor CSV siswa.")
                    }
                    isActionBusy = false
                }
            }
        )
    }

    if (showClassFormSheet) {
        CreateOrEditClassSheet(
            editingClass = editingClass,
            teachers = teachers,
            isBusy = isActionBusy,
            onDismiss = { showClassFormSheet = false },
            onConfirm = { className, academicYear, teacher ->
                scope.launch {
                    isActionBusy = true
                    repo.upsertSchoolClass(school, className, academicYear, teacher, editingClass?.id)
                        .onSuccess {
                            showClassFormSheet = false
                            editingClass = null
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Kelas $className disimpan.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal menyimpan kelas.")
                        }
                    isActionBusy = false
                }
            }
        )
    }

    managingRosterClass?.let { cls ->
        ManageClassRosterSheet(
            classRoom = cls,
            teachers = teachers,
            allStudents = students,
            isBusy = isActionBusy,
            onDismiss = { managingRosterClass = null },
            onSave = { selectedTeacher, selectedStudentIds ->
                scope.launch {
                    isActionBusy = true
                    repo.upsertSchoolClass(
                        school = school,
                        className = cls.className,
                        academicYear = cls.academicYear,
                        teacher = selectedTeacher,
                        existingClassId = cls.id
                    ).onSuccess { savedClass ->
                        repo.assignStudentsToClass(savedClass, selectedStudentIds)
                            .onSuccess { count ->
                                managingRosterClass = null
                                reloadSchoolData()
                                snackbarHostState.showSnackbar("Kelas ${savedClass.className} diperbarui ($count siswa).")
                            }
                            .onFailure {
                                snackbarHostState.showSnackbar(it.message ?: "Sebagian siswa gagal dipindahkan.")
                            }
                    }.onFailure {
                        snackbarHostState.showSnackbar(it.message ?: "Gagal memperbarui kelas.")
                    }
                    isActionBusy = false
                }
            }
        )
    }

    targetStudentForParent?.let { student ->
        CreateParentAutoSheet(
            student = student,
            existingParents = parents,
            isBusy = isActionBusy,
            onDismiss = { targetStudentForParent = null },
            onCreateAuto = { parentName, email, phone ->
                scope.launch {
                    isActionBusy = true
                    repo.createParentAutoAccountAndLinkStudent(session.userId, school, parentName, email, phone, student)
                        .onSuccess { cred ->
                            targetStudentForParent = null
                            rememberGeneratedCredentials(listOf(cred))
                            reloadSchoolData()
                            credentialBatchResult = CredentialBatchResult(listOf(cred))
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal membuat akun orang tua.")
                        }
                    isActionBusy = false
                }
            },
            onLinkExisting = { existingParent ->
                scope.launch {
                    isActionBusy = true
                    repo.linkExistingParentToStudent(student.id, existingParent)
                        .onSuccess {
                            targetStudentForParent = null
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("${student.name} ditautkan ke ${existingParent.displayName}.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal menautkan akun wali.")
                        }
                    isActionBusy = false
                }
            }
        )
    }

    credentialBatchResult?.let { batch ->
        GeneratedCredentialsBatchSheet(
            school = school,
            credentials = batch.credentials,
            errors = batch.errors,
            onShowFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            onDismiss = { credentialBatchResult = null }
        )
    }

    if (showCreateBannerSheet) {
        CreateBannerSheet(
            defaultSchoolCode = school.schoolCode,
            allowGlobalTarget = false,
            onDismiss = { showCreateBannerSheet = false },
            onConfirm = { _, badge, title, subtitle, dateLabel, theme ->
                scope.launch {
                    repo.createInfoBanner(
                        schoolCode = school.schoolCode,
                        badge = badge,
                        title = title,
                        subtitle = subtitle,
                        dateLabel = dateLabel,
                        themeStyle = theme,
                        schoolId = school.id
                    )
                        .onSuccess {
                            showCreateBannerSheet = false
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Pengumuman sekolah diterbitkan.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal menerbitkan pengumuman.")
                        }
                }
            }
        )
    }

    if (showEditSchoolSheet) {
        SchoolLetterheadEditorSheet(
            school = school,
            isBusy = isActionBusy,
            onDismiss = {
                showEditSchoolSheet = false
                if (reopenExportAfterKopEdit) {
                    reopenExportAfterKopEdit = false
                    showExportCenterSheet = true
                }
            },
            onConfirm = { updated ->
                scope.launch {
                    isActionBusy = true
                    SchoolLetterheadStore.saveLocal(context, updated, syncedToCloud = false)
                    school = updated
                    repo.updateSchoolDetails(
                        schoolId = updated.id,
                        name = updated.name,
                        npsn = updated.npsn,
                        city = updated.city,
                        province = updated.province,
                        headerSubtitle = updated.headerSubtitle,
                        address = updated.address,
                        phone = updated.phone,
                        principalName = updated.principalName,
                        principalNip = updated.principalNip,
                        logoBase64 = updated.logoBase64
                    ).onSuccess {
                        SchoolLetterheadStore.markCloudSynced(context, updated.id)
                        showEditSchoolSheet = false
                        reloadSchoolData()
                        if (reopenExportAfterKopEdit) {
                            reopenExportAfterKopEdit = false
                            showExportCenterSheet = true
                        }
                        snackbarHostState.showSnackbar("Identitas & Kop Sekolah disimpan.")
                    }.onFailure { err ->
                        showEditSchoolSheet = false
                        if (reopenExportAfterKopEdit) {
                            reopenExportAfterKopEdit = false
                            showExportCenterSheet = true
                        }
                        snackbarHostState.showSnackbar(
                            "Kop tersimpan di perangkat (Sinkronisasi cloud tertunda: ${err.message ?: "skema PocketBase belum diperbarui"})."
                        )
                    }
                    isActionBusy = false
                }
            }
        )
    }

    if (showExportCenterSheet) {
        SchoolAdminExportSheet(
            school = school,
            classes = classes,
            teachers = teachers,
            students = students,
            parents = parents,
            recentCredentialsByEmail = recentCredentialsByEmail,
            initialCategory = exportInitialCategory,
            initialTeachersMaster = exportInitialTeachersMaster,
            initialTeachersCards = exportInitialTeachersCards,
            fetchMonthlyAttendance = { yearMonth ->
                val activeSchoolId = school.id.ifBlank { session.schoolId }
                repo.fetchSchoolAttendanceByMonth(activeSchoolId, yearMonth)
            },
            buildMonthlyReport = { sts, recs, cls ->
                repo.buildMonthlyAttendanceReport(sts, recs, cls)
            },
            onOpenEditLetterhead = {
                reopenExportAfterKopEdit = true
                showExportCenterSheet = false
                showEditSchoolSheet = true
            },
            onShowFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            onDismiss = { showExportCenterSheet = false }
        )
    }

    resetPasswordTarget?.let { target ->
        ResetUserPasswordSheet(
            profile = target,
            isBusy = isActionBusy,
            onDismiss = { resetPasswordTarget = null },
            onResetWithTempPassword = { customPassword ->
                scope.launch {
                    isActionBusy = true
                    repo.resetManagedUserPassword(school, target, customPassword)
                        .onSuccess { cred ->
                            resetPasswordTarget = null
                            rememberGeneratedCredentials(listOf(cred))
                            reloadSchoolData()
                            credentialBatchResult = CredentialBatchResult(listOf(cred))
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal mereset kata sandi.")
                        }
                    isActionBusy = false
                }
            },
            onSendResetEmail = {
                val targetEmail = target.email.orEmpty()
                if (targetEmail.isBlank()) return@ResetUserPasswordSheet
                scope.launch {
                    isActionBusy = true
                    repo.sendManagedUserPasswordResetEmail(targetEmail)
                        .onSuccess {
                            resetPasswordTarget = null
                            snackbarHostState.showSnackbar("Tautan reset kata sandi dikirim ke $targetEmail.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal mengirim email reset kata sandi.")
                        }
                    isActionBusy = false
                }
            }
        )
    }

    if (showChangePasswordSheet) {
        ChangeOwnPasswordSheet(
            pbClient = pbClient,
            session = pbClient.session.value ?: session,
            onDismiss = { showChangePasswordSheet = false },
            onPasswordChanged = {
                showChangePasswordSheet = false
                scope.launch { snackbarHostState.showSnackbar("Kata sandi akun Admin Sekolah berhasil diperbarui!") }
            }
        )
    }

    editingTeacher?.let { teacher ->
        EditTeacherSheet(
            teacher = teacher,
            classes = classes,
            isBusy = isActionBusy,
            onDismiss = { editingTeacher = null },
            onSave = { name, className, phone, email ->
                scope.launch {
                    isActionBusy = true
                    repo.updateTeacherProfile(school, teacher, name, className, phone, email)
                        .onSuccess {
                            editingTeacher = null
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Data guru $name diperbarui.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal memperbarui data guru.")
                        }
                    isActionBusy = false
                }
            },
            onDeleteRequest = {
                editingTeacher = null
                deletingTeacher = teacher
            }
        )
    }

    deletingTeacher?.let { teacher ->
        ConfirmDeleteBottomSheet(
            title = "Hapus Akun Guru?",
            message = "Akun guru ${teacher.displayName} akan dihapus dari ${school.name}. Siswa yang sebelumnya diampu akan dialihkan sementara ke Admin Sekolah sehingga data nilai dan absensi tetap aman.",
            confirmLabel = "Hapus Guru",
            isBusy = isActionBusy,
            onDismiss = { deletingTeacher = null },
            onConfirm = {
                scope.launch {
                    isActionBusy = true
                    repo.deleteTeacherProfile(school, teacher, session.userId)
                        .onSuccess {
                            deletingTeacher = null
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Guru ${teacher.displayName} dihapus dari sekolah.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal menghapus akun guru.")
                        }
                    isActionBusy = false
                }
            }
        )
    }

    editingStudent?.let { student ->
        EditStudentSheet(
            student = student,
            classes = classes,
            isBusy = isActionBusy,
            onDismiss = { editingStudent = null },
            onSave = { name, nis, className, parentName, biodata ->
                scope.launch {
                    isActionBusy = true
                    repo.updateStudentRecord(school, student, name, nis, className, parentName, classes, session.userId, biodata)
                        .onSuccess {
                            editingStudent = null
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Data siswa $name diperbarui.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal memperbarui data siswa.")
                        }
                    isActionBusy = false
                }
            },
            onDeleteRequest = {
                editingStudent = null
                deletingStudent = student
            }
        )
    }

    deletingStudent?.let { student ->
        ConfirmDeleteBottomSheet(
            title = "Hapus Data Siswa?",
            message = "Data siswa ${student.name} (${student.className}) beserta riwayat absensi, nilai, tabungan, dan pesan kelas terkait akan dihapus permanen.",
            confirmLabel = "Hapus Siswa",
            isBusy = isActionBusy,
            onDismiss = { deletingStudent = null },
            onConfirm = {
                scope.launch {
                    isActionBusy = true
                    repo.deleteStudentRecord(student)
                        .onSuccess {
                            deletingStudent = null
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Data siswa ${student.name} dihapus.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal menghapus data siswa.")
                        }
                    isActionBusy = false
                }
            }
        )
    }

    editingParent?.let { parent ->
        EditParentSheet(
            parent = parent,
            isBusy = isActionBusy,
            onDismiss = { editingParent = null },
            onSave = { name, phone, email ->
                scope.launch {
                    isActionBusy = true
                    repo.updateParentProfile(school, parent, name, phone, email)
                        .onSuccess {
                            editingParent = null
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Data wali murid $name diperbarui.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal memperbarui data wali murid.")
                        }
                    isActionBusy = false
                }
            },
            onDeleteRequest = {
                editingParent = null
                deletingParent = parent
            }
        )
    }

    deletingParent?.let { parent ->
        ConfirmDeleteBottomSheet(
            title = "Cabut & Hapus Akun Wali?",
            message = "Akun wali ${parent.displayName} akan dihapus dan dilepas dari data siswa terkait. Data siswa tetap aman dan Anda dapat membuatkan akun wali baru kapan saja.",
            confirmLabel = "Hapus Akun Wali",
            isBusy = isActionBusy,
            onDismiss = { deletingParent = null },
            onConfirm = {
                scope.launch {
                    isActionBusy = true
                    repo.deleteParentAccount(school, parent)
                        .onSuccess {
                            deletingParent = null
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Akun wali ${parent.displayName} dihapus.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal menghapus akun wali.")
                        }
                    isActionBusy = false
                }
            }
        )
    }

    if (showPromotionSheet) {
        ClassPromotionAndAcademicYearSheet(
            classes = classes,
            allStudents = students,
            initialSourceClass = promotionInitialClass,
            isBusy = isActionBusy,
            onDismiss = {
                showPromotionSheet = false
                promotionInitialClass = null
            },
            onConfirmPromotion = { sourceClass, sourceClassName, selectedIds, classStudents, isGraduation, targetClass, newYear, updateYear ->
                scope.launch {
                    isActionBusy = true
                    repo.promoteOrGraduateClassStudents(
                        school = school,
                        sourceClass = sourceClass,
                        sourceClassName = sourceClassName,
                        selectedStudentIds = selectedIds,
                        allClassStudents = classStudents,
                        isGraduation = isGraduation,
                        targetClassName = targetClass,
                        newAcademicYear = newYear,
                        existingClasses = classes,
                        existingTeachers = teachers,
                        fallbackAdminUid = session.userId,
                        updateClassAcademicYear = updateYear
                    ).onSuccess { report ->
                        showPromotionSheet = false
                        promotionInitialClass = null
                        reloadSchoolData()
                        val retainedText = if (report.retainedCount > 0) {
                            " (${report.retainedCount} siswa tinggal kelas)"
                        } else ""
                        val actionSummary = if (report.isGraduation) {
                            "${report.promotedCount} siswa ditandai lulus (${report.targetLabel})$retainedText."
                        } else {
                            "${report.promotedCount} siswa naik ke ${report.targetLabel}$retainedText."
                        }
                        snackbarHostState.showSnackbar(actionSummary)
                    }.onFailure {
                        snackbarHostState.showSnackbar(it.message ?: "Gagal memproses kenaikan kelas.")
                    }
                    isActionBusy = false
                }
            },
            onConfirmRolloverYear = { classIds, newYear ->
                scope.launch {
                    isActionBusy = true
                    repo.rolloverSchoolAcademicYear(classIds, newYear)
                        .onSuccess { updatedCount ->
                            showPromotionSheet = false
                            promotionInitialClass = null
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Tahun ajaran $updatedCount kelas diperbarui ke $newYear.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal memperbarui tahun ajaran.")
                        }
                    isActionBusy = false
                }
            }
        )
    }

    selectedMonitoringClass?.let { summary ->
        ClassMonitoringDetailSheet(
            summary = summary,
            dateKey = selectedDateKey,
            onStudentClick = { st ->
                selectedMonitoringClass = null
                openStudentDetail(st)
            },
            onDismiss = { selectedMonitoringClass = null }
        )
    }

    selectedStudentForDetail?.let { targetStudent ->
        val freshStudent = students.firstOrNull { it.id == targetStudent.id } ?: targetStudent
        val linkedParent = parents.firstOrNull { it.userId == freshStudent.parentUserId }
        StudentDetailSheet(
            student = freshStudent,
            studentGrades = detailSummary.grades,
            studentNotes = detailSummary.liaisonNotes,
            schoolSubjects = subjects,
            studentSavings = detailSummary.savings,
            studentAttendance = detailSummary.attendance,
            parentPhone = linkedParent?.phone.orEmpty(),
            parentEmail = linkedParent?.email.orEmpty(),
            onDismiss = { selectedStudentForDetail = null },
            onOpenChat = null,
            onEditStudent = { st ->
                selectedStudentForDetail = null
                editingStudent = st
            },
            onUploadPhoto = { st, bytes, fileName ->
                scope.launch {
                    isStudentPhotoUploading = true
                    repo.uploadStudentPhoto(st.id, fileName, "image/jpeg", bytes)
                        .onSuccess { updated ->
                            students = students.map { if (it.id == updated.id) updated else it }
                            selectedStudentForDetail = updated
                            snackbarHostState.showSnackbar("Foto profil ${updated.name} berhasil diperbarui.")
                        }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(err.message ?: "Gagal mengunggah foto siswa.")
                        }
                    isStudentPhotoUploading = false
                }
            },
            isPhotoUploading = isStudentPhotoUploading,
            isSummaryLoading = isDetailSummaryLoading
        )
    }

    if (showOfficialCalendarSheet) {
        OfficialAcademicCalendarSheet(
            schoolName = school.name.ifBlank { session.schoolName.ifBlank { "Sekolah" } },
            events = officialCalendarEvents,
            isBusy = isActionBusy,
            onDismiss = { showOfficialCalendarSheet = false },
            onCreateEvent = { dateKey, category, title, description ->
                scope.launch {
                    isActionBusy = true
                    repo.createOfficialCalendarNote(
                        adminUid = session.userId,
                        school = school,
                        dateKey = dateKey,
                        category = category,
                        title = title,
                        description = description
                    ).onSuccess {
                        reloadSchoolData()
                        snackbarHostState.showSnackbar("Jadwal resmi diterbitkan ke kalender seluruh Guru & Wali.")
                    }.onFailure {
                        snackbarHostState.showSnackbar(it.message ?: "Gagal menerbitkan jadwal sekolah.")
                    }
                    isActionBusy = false
                }
            },
            onDeleteEvent = { note ->
                scope.launch {
                    isActionBusy = true
                    repo.deleteOfficialCalendarNote(note.id)
                        .onSuccess {
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Jadwal resmi \"${note.title}\" dihapus.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal menghapus jadwal.")
                        }
                    isActionBusy = false
                }
            }
        )
    }

    if (showSubjectsSheet) {
        SchoolAdminSubjectsSheet(
            school = school,
            subjects = subjects,
            isBusy = isActionBusy,
            onDismiss = { showSubjectsSheet = false },
            onSaveSubject = { name, code, kkm, active, existingId ->
                scope.launch {
                    isActionBusy = true
                    repo.upsertSchoolSubject(
                        school = school,
                        name = name,
                        code = code,
                        kkm = kkm,
                        active = active,
                        existingId = existingId
                    ).onSuccess { (saved, savedToCloud) ->
                        subjects = SchoolSubjectsStore.loadLocal(context, school.id, school.schoolCode)
                        reloadSchoolData()
                        val msg = if (savedToCloud) {
                            "Mapel \"${saved.name}\" (KKM ${saved.kkm}) disimpan & tersinkron."
                        } else {
                            "Mapel \"${saved.name}\" (KKM ${saved.kkm}) disimpan di perangkat (sinkronkan skema PocketBase untuk cloud)."
                        }
                        snackbarHostState.showSnackbar(msg)
                    }.onFailure {
                        snackbarHostState.showSnackbar(it.message ?: "Gagal menyimpan mata pelajaran.")
                    }
                    isActionBusy = false
                }
            },
            onToggleActive = { subj, active ->
                scope.launch {
                    isActionBusy = true
                    repo.toggleSchoolSubjectActive(school, subj, active)
                        .onSuccess {
                            subjects = SchoolSubjectsStore.loadLocal(context, school.id, school.schoolCode)
                            reloadSchoolData()
                            val stateLabel = if (active) "diaktifkan" else "dinonaktifkan"
                            snackbarHostState.showSnackbar("${subj.name} $stateLabel.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal memperbarui status mapel.")
                        }
                    isActionBusy = false
                }
            },
            onDeleteSubject = { subj ->
                scope.launch {
                    isActionBusy = true
                    repo.deleteSchoolSubject(school, subj.id)
                        .onSuccess {
                            subjects = SchoolSubjectsStore.loadLocal(context, school.id, school.schoolCode)
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Mapel \"${subj.name}\" dihapus.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal menghapus mata pelajaran.")
                        }
                    isActionBusy = false
                }
            },
            onApplyDefaultPreset = {
                scope.launch {
                    isActionBusy = true
                    repo.applyDefaultSchoolSubjectsPreset(school, subjects)
                        .onSuccess { (addedCount, allCloud) ->
                            subjects = SchoolSubjectsStore.loadLocal(context, school.id, school.schoolCode)
                            reloadSchoolData()
                            val msg = when {
                                addedCount == 0 -> "Seluruh 10 mapel paket baku sudah tersedia."
                                allCloud -> "$addedCount mapel standar berhasil dimuat & disinkronkan."
                                else -> "$addedCount mapel standar dimuat di perangkat (skema cloud belum disinkronkan)."
                            }
                            snackbarHostState.showSnackbar(msg)
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal memuat paket mapel baku.")
                        }
                    isActionBusy = false
                }
            },
            onBulkUpdateKkm = { newKkm ->
                scope.launch {
                    isActionBusy = true
                    repo.bulkUpdateSchoolKkm(school, subjects, newKkm)
                        .onSuccess { (updatedCount, allCloud) ->
                            subjects = SchoolSubjectsStore.loadLocal(context, school.id, school.schoolCode)
                            reloadSchoolData()
                            val msg = if (allCloud) {
                                "KKM $updatedCount mapel diperbarui menjadi $newKkm."
                            } else {
                                "KKM $updatedCount mapel diperbarui ke $newKkm (tersimpan di perangkat)."
                            }
                            snackbarHostState.showSnackbar(msg)
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal memperbarui KKM massal.")
                        }
                    isActionBusy = false
                }
            }
        )
    }

    if (showSignOutDialog) {
        PortalModalBottomSheet(
            onDismiss = { showSignOutDialog = false },
            title = "Keluar dari Admin Sekolah?",
            subtitle = "Anda dapat masuk kembali kapan saja menggunakan akun Admin Sekolah."
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { showSignOutDialog = false },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("Batal") }
                Button(
                    onClick = { showSignOutDialog = false; onSignedOut() },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("Keluar") }
            }
        }
    }
}

@Composable
private fun AdminInfoRow(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}
