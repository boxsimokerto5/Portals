package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.School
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.attendance.AttendanceRulesStore
import com.example.data.calendar.IndonesiaHolidayRepository
import com.example.data.export.SchoolSubjectsStore
import com.example.data.model.AttendanceLeaveRequest
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceRulesConfig
import com.example.data.model.AttendanceStatus
import com.example.data.model.CalendarNote
import com.example.data.model.GradeRecord
import androidx.compose.material.icons.filled.NotificationsActive
import com.example.data.model.LeaveRequestStatus
import com.example.data.model.PickupCall
import com.example.data.model.PickupPresetType
import com.example.data.model.PickupResponse
import com.example.data.model.PickupResponseStatus
import com.example.data.model.QrScanCheckInResult
import com.example.data.model.SchoolSubject
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.model.TeacherProfile
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.attendanceColors
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg

enum class AcademicsTab(val label: String) {
    ATTENDANCE("Kehadiran"),
    GRADES("Nilai")
}

private enum class AttendanceActiveSheet {
    DAILY_CHECKLIST,
    QR_SCANNER,
    LEAVE_INBOX,
    RECAP_EXPORT,
    ALERT_MONITOR,
    STUDENT_HISTORY,
    PRINT_QR_CARDS,
    RULES_CONFIG,
    PICKUP_CENTER
}

@Composable
fun AcademicsScreen(
    selectedTab: AcademicsTab,
    onSelectTab: (AcademicsTab) -> Unit,
    profile: TeacherProfile?,
    schoolTenant: SchoolTenant? = null,
    todayDateKey: String,
    todayLabel: String,
    studentsState: UiState<List<Student>>,
    attendanceTodayState: UiState<List<AttendanceRecord>>,
    attendanceHistoryState: UiState<List<AttendanceRecord>>,
    gradesState: UiState<List<GradeRecord>>,
    schoolSubjects: List<SchoolSubject> = emptyList(),
    calendarNotes: List<CalendarNote> = emptyList(),
    leaveRequests: List<AttendanceLeaveRequest> = emptyList(),
    attendanceRules: AttendanceRulesConfig = AttendanceRulesConfig(),
    pickupCalls: List<PickupCall> = emptyList(),
    pickupResponses: List<PickupResponse> = emptyList(),
    isBusy: Boolean,
    onBack: () -> Unit = {},
    onMarkAttendance: (Student, AttendanceStatus) -> Unit,
    onMarkAllPresent: () -> Unit,
    onCheckInQrOrNis: (String) -> Result<QrScanCheckInResult>,
    onApproveLeaveRequest: (AttendanceLeaveRequest) -> Unit,
    onRejectLeaveRequest: (AttendanceLeaveRequest, String) -> Unit,
    onCreateManualLeave: (Student, AttendanceStatus, String, String) -> Unit,
    onUpdateAttendanceRules: (AttendanceRulesConfig) -> Unit,
    onSendPickupCall: (PickupPresetType, Int, List<String>, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onClosePickupCall: (String) -> Unit = {},
    onMarkStudentPickedUp: (PickupCall, Student, String) -> Unit = { _, _, _ -> },
    onOpenStudentChat: (Student) -> Unit,
    onSendLiaisonReminder: (Student, String) -> Unit,
    onShowMessage: (String) -> Unit,
    onAddGrade: (Student, String, String, Long, String?) -> Unit,
    onDeleteGrade: (String) -> Unit
) {
    val context = LocalContext.current
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val todayRecords = (attendanceTodayState as? UiState.Success)?.data.orEmpty()
    val attendanceHistory = (attendanceHistoryState as? UiState.Success)?.data.orEmpty()
    val grades = (gradesState as? UiState.Success)?.data.orEmpty()
    val activeMasterSubjects = remember(schoolSubjects) {
        schoolSubjects.filter { it.active }.ifEmpty { SchoolSubjectsStore.fallbackDefaultSubjects() }
    }

    val schoolName = schoolTenant?.name?.ifBlank { null }
        ?: profile?.schoolName?.ifBlank { null }
        ?: "SDN Nusantara 01"
    val className = profile?.className?.ifBlank { null } ?: "Kelas 5A"
    val schoolCode = schoolTenant?.schoolCode?.ifBlank { null }
        ?: profile?.schoolCode?.ifBlank { null }
        ?: "SDN-NUSANTARA-01"
    val resolvedSchoolTenant = remember(schoolTenant, profile, schoolName, schoolCode) {
        val base = schoolTenant ?: SchoolTenant(
            id = profile?.schoolId.orEmpty(),
            schoolCode = schoolCode,
            name = schoolName,
            principalName = profile?.displayName.orEmpty()
        )
        com.example.data.export.SchoolLetterheadStore.mergeWithLocal(context, base)
    }

    var selectedSubject by remember { mutableStateOf("Semua") }
    var showAddGradeDialog by remember { mutableStateOf(false) }
    var activeAttendanceSheet by remember { mutableStateOf<AttendanceActiveSheet?>(null) }

    val holidayRepository = remember(context) { IndonesiaHolidayRepository(context) }
    var nationalHolidayNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(todayDateKey) {
        val year = todayDateKey.take(4).toIntOrNull() ?: 2026
        val res = holidayRepository.getHolidaysForYear(year)
        nationalHolidayNames = res.holidaysByDate.mapValues { (_, list) ->
            list.firstOrNull { it.isNationalHoliday || it.isCutiBersama }?.name.orEmpty()
        }.filterValues { it.isNotBlank() }
    }

    val (isEffectiveDay, nonEffectiveReason) = remember(todayDateKey, attendanceRules, nationalHolidayNames, calendarNotes) {
        AttendanceRulesStore.resolveDayStatus(todayDateKey, attendanceRules, nationalHolidayNames, calendarNotes)
    }

    val warmCreamBg = Color(0xFFFDFCFB)
    val warmHeroStart = Color(0xFF047857)
    val warmHeroMid = Color(0xFF0F766E)
    val warmHeroEnd = Color(0xFFB45309)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(warmCreamBg)
    ) {
        // Warm Emerald-to-Amber Curved Hero Header matching Admin & Tabungan Theme
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(warmHeroStart, warmHeroMid, warmHeroEnd)
                        )
                    )
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = warmCreamBg,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(22.dp)
                ) {}
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .size(44.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(onClick = onBack)
                            .testTag("academics_back_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Kembali ke Beranda",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.34f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.School,
                                contentDescription = null,
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${schoolName.uppercase()} • ${className.uppercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .size(44.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable {
                                if (selectedTab == AcademicsTab.ATTENDANCE) {
                                    activeAttendanceSheet = AttendanceActiveSheet.QR_SCANNER
                                } else if (students.isNotEmpty()) {
                                    showAddGradeDialog = true
                                }
                            }
                            .testTag("academics_quick_action_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (selectedTab == AcademicsTab.ATTENDANCE) Icons.Filled.QrCodeScanner else Icons.Filled.Add,
                                contentDescription = if (selectedTab == AcademicsTab.ATTENDANCE) "Scan Kartu QR Cepat" else "Input Nilai Cepat",
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(2.dp, Color(0xFFFDE68A)),
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(
                                    id = if (selectedTab == AcademicsTab.ATTENDANCE) {
                                        R.drawable.img_menu_absensi
                                    } else {
                                        R.drawable.img_menu_nilai
                                    }
                                ),
                                contentDescription = selectedTab.label,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedTab == AcademicsTab.ATTENDANCE) "Pusat Absensi Kelas" else "Buku Nilai Akademik",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${students.size} Siswa ($className) • $todayLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFDE68A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Top Segmented Switch: Kehadiran | Nilai
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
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
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = Color(0xFFFEF3C7),
                            activeContentColor = Color(0xFF78350F),
                            activeBorderColor = Color(0xFFF59E0B),
                            inactiveContainerColor = Color.White,
                            inactiveContentColor = Color(0xFF475569),
                            inactiveBorderColor = Color(0xFFE2E8F0)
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
                        Text(tab.label, fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }

        if (selectedTab == AcademicsTab.ATTENDANCE) {
            AttendanceHubContent(
                todayLabel = todayLabel,
                students = students,
                attendanceHistory = attendanceHistory,
                leaveRequests = leaveRequests,
                rules = attendanceRules,
                pickupCalls = pickupCalls,
                pickupResponses = pickupResponses,
                isEffectiveDay = isEffectiveDay,
                nonEffectiveReason = nonEffectiveReason,
                isBusy = isBusy,
                onMarkAllPresent = onMarkAllPresent,
                onQuickPickupTenMinutes = {
                    onSendPickupCall(
                        PickupPresetType.TEN_MINUTES,
                        10,
                        emptyList(),
                        "Seluruh $className",
                        "Gerbang Depan Sekolah",
                        ""
                    )
                    activeAttendanceSheet = AttendanceActiveSheet.PICKUP_CENTER
                },
                onOpenMenu = { activeAttendanceSheet = it }
            )
        } else {
            GradesContent(
                students = students,
                grades = grades,
                schoolSubjects = schoolSubjects,
                activeMasterSubjects = activeMasterSubjects,
                selectedSubject = selectedSubject,
                onSelectSubject = { selectedSubject = it },
                onOpenAddGrade = { showAddGradeDialog = true },
                onDeleteGrade = onDeleteGrade
            )
        }
    }

    when (activeAttendanceSheet) {
        AttendanceActiveSheet.DAILY_CHECKLIST -> {
            AttendanceDailyChecklistSheet(
                todayLabel = todayLabel,
                students = students,
                todayRecords = todayRecords,
                isBusy = isBusy,
                onDismiss = { activeAttendanceSheet = null },
                onMarkAttendance = onMarkAttendance,
                onMarkAllPresent = onMarkAllPresent
            )
        }

        AttendanceActiveSheet.QR_SCANNER -> {
            AttendanceQrScannerSheet(
                schoolCode = schoolCode,
                students = students,
                rules = attendanceRules,
                onDismiss = { activeAttendanceSheet = null },
                onCheckInQrOrNis = onCheckInQrOrNis
            )
        }

        AttendanceActiveSheet.LEAVE_INBOX -> {
            AttendanceLeaveInboxSheet(
                todayDateKey = todayDateKey,
                students = students,
                leaveRequests = leaveRequests,
                onDismiss = { activeAttendanceSheet = null },
                onApprove = onApproveLeaveRequest,
                onReject = onRejectLeaveRequest,
                onCreateManualLeave = onCreateManualLeave
            )
        }

        AttendanceActiveSheet.RECAP_EXPORT -> {
            AttendanceRecapSheet(
                school = resolvedSchoolTenant,
                className = className,
                todayDateKey = todayDateKey,
                students = students,
                attendanceHistory = attendanceHistory,
                onShowMessage = onShowMessage,
                onDismiss = { activeAttendanceSheet = null }
            )
        }

        AttendanceActiveSheet.ALERT_MONITOR -> {
            AttendanceAlertMonitorSheet(
                students = students,
                attendanceHistory = attendanceHistory,
                onDismiss = { activeAttendanceSheet = null },
                onOpenStudentChat = { student ->
                    activeAttendanceSheet = null
                    onOpenStudentChat(student)
                },
                onSendLiaisonReminder = onSendLiaisonReminder
            )
        }

        AttendanceActiveSheet.STUDENT_HISTORY -> {
            StudentAttendanceHistorySheet(
                todayDateKey = todayDateKey,
                students = students,
                attendanceHistory = attendanceHistory,
                onDismiss = { activeAttendanceSheet = null }
            )
        }

        AttendanceActiveSheet.PRINT_QR_CARDS -> {
            StudentIdCardStudioSheet(
                school = resolvedSchoolTenant,
                scopeLabel = className,
                students = students,
                onShowMessage = onShowMessage,
                onDismiss = { activeAttendanceSheet = null }
            )
        }

        AttendanceActiveSheet.RULES_CONFIG -> {
            AttendanceRulesSheet(
                currentConfig = attendanceRules,
                onDismiss = { activeAttendanceSheet = null },
                onSave = { updated ->
                    onUpdateAttendanceRules(updated)
                    activeAttendanceSheet = null
                }
            )
        }

        AttendanceActiveSheet.PICKUP_CENTER -> {
            TeacherPickupSheet(
                schoolName = schoolName,
                className = className,
                teacherName = profile?.displayName ?: "Wali Kelas",
                students = students,
                pickupCalls = pickupCalls,
                pickupResponses = pickupResponses,
                isBusy = isBusy,
                onDismiss = { activeAttendanceSheet = null },
                onSendPickupCall = onSendPickupCall,
                onClosePickupCall = onClosePickupCall,
                onMarkStudentPickedUp = onMarkStudentPickedUp,
                onShowMessage = onShowMessage
            )
        }

        null -> Unit
    }

    if (showAddGradeDialog && students.isNotEmpty()) {
        AddGradeDialog(
            students = students,
            masterSubjects = activeMasterSubjects,
            onDismiss = { showAddGradeDialog = false },
            onConfirm = { student, subject, title, score, notes ->
                onAddGrade(student, subject, title, score, notes)
                showAddGradeDialog = false
            }
        )
    }
}

@Composable
private fun AttendanceHubContent(
    todayLabel: String,
    students: List<Student>,
    attendanceHistory: List<AttendanceRecord>,
    leaveRequests: List<AttendanceLeaveRequest>,
    rules: AttendanceRulesConfig,
    pickupCalls: List<PickupCall>,
    pickupResponses: List<PickupResponse>,
    isEffectiveDay: Boolean,
    nonEffectiveReason: String?,
    isBusy: Boolean,
    onMarkAllPresent: () -> Unit,
    onQuickPickupTenMinutes: () -> Unit,
    onOpenMenu: (AttendanceActiveSheet) -> Unit
) {
    val hadirCount = students.count { it.attendanceToday == AttendanceStatus.HADIR.name }
    val izinCount = students.count { it.attendanceToday == AttendanceStatus.IZIN.name }
    val sakitCount = students.count { it.attendanceToday == AttendanceStatus.SAKIT.name }
    val alphaCount = students.count { it.attendanceToday == AttendanceStatus.ALPHA.name }
    val markedCount = hadirCount + izinCount + sakitCount + alphaCount
    val pct = if (students.isNotEmpty()) ((hadirCount * 100f) / students.size).toInt() else 0

    val pendingLeaveCount = remember(leaveRequests) {
        leaveRequests.count { it.status == LeaveRequestStatus.PENDING }
    }
    val alertStudentCount = remember(students, attendanceHistory) {
        val bySt = attendanceHistory.groupBy { it.studentId }
        students.count { st ->
            val recs = bySt[st.id].orEmpty()
            st.attendanceToday == AttendanceStatus.BELUM.name ||
                st.attendanceToday == AttendanceStatus.ALPHA.name ||
                recs.any { it.status == AttendanceStatus.ALPHA.name || it.note?.contains("Terlambat", ignoreCase = true) == true }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Warm Cream Auto-Session / Effective Day Notice Banner
        item {
            val bannerBg = if (isEffectiveDay) Color(0xFFFFFBEB) else Color(0xFFFFF1F2)
            val bannerBorder = if (isEffectiveDay) Color(0xFFFDE68A) else Color(0xFFFECDD3)
            val iconBg = if (isEffectiveDay) Color(0xFFFEF3C7) else Color(0xFFFFE4E6)
            val iconTint = if (isEffectiveDay) Color(0xFFB45309) else StatusAlpha
            val textColor = if (isEffectiveDay) Color(0xFF78350F) else Color(0xFF881337)

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = bannerBg),
                border = BorderStroke(1.dp, bannerBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = iconBg,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isEffectiveDay) Icons.Filled.EventAvailable else Icons.Filled.EventBusy,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isEffectiveDay) Color(0xFF047857) else StatusAlpha
                            ) {
                                Text(
                                    text = if (isEffectiveDay) {
                                        if (rules.autoDailySessionEnabled) "SESI HARIAN OTOMATIS" else "SESI MANUAL"
                                    } else {
                                        "HARI NON-EFEKTIF"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFD97706)
                            ) {
                                Text(
                                    text = "MASUK ${rules.formattedCutoffTime()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (pendingLeaveCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF0369A1),
                                    modifier = Modifier.clickable { onOpenMenu(AttendanceActiveSheet.LEAVE_INBOX) }
                                ) {
                                    Text(
                                        text = "$pendingLeaveCount SURAT IZIN",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (isEffectiveDay) {
                                "Sesi presensi otomatis terbuka untuk $todayLabel. Pilih menu di bawah untuk absen checklist, scan QR, surat izin wali, atau ekspor rekap."
                            } else {
                                "${nonEffectiveReason ?: "Hari libur sekolah"}. Anda tetap dapat melihat rekap atau mencatat izin khusus bila diperlukan."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor
                        )
                    }
                }
            }
        }

        // 2. Today's Attendance Summary Card + 4 Status Boxes
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE6ECE8)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ringkasan Kehadiran Hari Ini",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$pct% Hadir ($markedCount/${students.size})",
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF065F46),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (students.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = onMarkAllPresent,
                                enabled = !isBusy,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color(0xFFFEF3C7),
                                    contentColor = Color(0xFF78350F)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("mark_all_present_button")
                            ) {
                                Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Hadir Semua", fontWeight = FontWeight.Bold)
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

        // 3. 2-Column Pastel Bento Sub-Menu Hub (8 Big Kawaii Cards)
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    AttendanceSubMenuCard(
                        title = "Absensi Harian",
                        subtitle = "Checklist Sesi Hari Ini",
                        badgeText = "$markedCount/${students.size} Diabsen",
                        imageRes = R.drawable.img_menu_absensi,
                        cardBg = Color(0xFFECFDF5),
                        cardBorder = Color(0xFFA7F3D0),
                        badgeBg = Color(0xFFD1FAE5),
                        badgeColor = Color(0xFF047857),
                        onClick = { onOpenMenu(AttendanceActiveSheet.DAILY_CHECKLIST) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("att_menu_daily")
                    )
                    AttendanceSubMenuCard(
                        title = "Scan Kartu QR",
                        subtitle = "Kamera & Check-In NIS",
                        badgeText = "Batas ${rules.formattedCutoffTime()}",
                        imageRes = R.drawable.img_scan_qr_1796837062198,
                        cardBg = Color(0xFFF0FDFA),
                        cardBorder = Color(0xFF99F6E4),
                        badgeBg = Color(0xFFCCFBF1),
                        badgeColor = Color(0xFF0F766E),
                        onClick = { onOpenMenu(AttendanceActiveSheet.QR_SCANNER) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("att_menu_qr_scan")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    AttendanceSubMenuCard(
                        title = "Surat Izin Wali",
                        subtitle = "Izin & Sakit Masuk",
                        badgeText = if (pendingLeaveCount > 0) "$pendingLeaveCount Menunggu" else "${leaveRequests.size} Surat",
                        imageRes = R.drawable.img_surat_izin_1796837059652,
                        cardBg = Color(0xFFFFFBEB),
                        cardBorder = Color(0xFFFDE68A),
                        badgeBg = Color(0xFFFEF3C7),
                        badgeColor = Color(0xFFB45309),
                        onClick = { onOpenMenu(AttendanceActiveSheet.LEAVE_INBOX) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("att_menu_leave_inbox")
                    )
                    AttendanceSubMenuCard(
                        title = "Rekap & Laporan",
                        subtitle = "Harian, Bulan, Tahun",
                        badgeText = "Ekspor PDF/CSV",
                        imageRes = R.drawable.img_menu_rekap,
                        cardBg = Color(0xFFEEF2FF),
                        cardBorder = Color(0xFFC7D2FE),
                        badgeBg = Color(0xFFE0E7FF),
                        badgeColor = Color(0xFF3730A3),
                        onClick = { onOpenMenu(AttendanceActiveSheet.RECAP_EXPORT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("att_menu_recap")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    AttendanceSubMenuCard(
                        title = "Pantauan & Pengingat",
                        subtitle = "Alpha & Terlambat",
                        badgeText = if (alertStudentCount > 0) "$alertStudentCount Perhatian" else "Aman Terkendali",
                        imageRes = R.drawable.img_pantauan_bel_1796837062893,
                        cardBg = Color(0xFFFFF1F2),
                        cardBorder = Color(0xFFFECDD3),
                        badgeBg = Color(0xFFFFE4E6),
                        badgeColor = StatusAlpha,
                        onClick = { onOpenMenu(AttendanceActiveSheet.ALERT_MONITOR) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("att_menu_alerts")
                    )
                    AttendanceSubMenuCard(
                        title = "Riwayat Per Siswa",
                        subtitle = "Kalender Kehadiran",
                        badgeText = "${students.size} Siswa",
                        imageRes = R.drawable.img_menu_daftar_siswa,
                        cardBg = Color(0xFFF5F3FF),
                        cardBorder = Color(0xFFDDD6FE),
                        badgeBg = Color(0xFFEDE9FE),
                        badgeColor = Color(0xFF5B21B6),
                        onClick = { onOpenMenu(AttendanceActiveSheet.STUDENT_HISTORY) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("att_menu_student_history")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    AttendanceSubMenuCard(
                        title = "Cetak Kartu Siswa",
                        subtitle = "Logo Sekolah & Barcode NIK",
                        badgeText = "TK • SD • SMP • SMA",
                        imageRes = R.drawable.img_kartu_qr_1796837062174,
                        cardBg = Color(0xFFF0F9FF),
                        cardBorder = Color(0xFFBAE6FD),
                        badgeBg = Color(0xFFE0F2FE),
                        badgeColor = Color(0xFF0369A1),
                        onClick = { onOpenMenu(AttendanceActiveSheet.PRINT_QR_CARDS) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("att_menu_qr_cards")
                    )
                    AttendanceSubMenuCard(
                        title = "Aturan & Hari Efektif",
                        subtitle = "Masuk ${rules.formattedCutoffTime()} • Pulang ${rules.formattedDismissalTime()}",
                        badgeText = "${rules.activeWeekdays.size} Hari Aktif",
                        imageRes = R.drawable.img_aturan_jam_1796837064035,
                        cardBg = Color(0xFFFFF7ED),
                        cardBorder = Color(0xFFFED7AA),
                        badgeBg = Color(0xFFFFEDD5),
                        badgeColor = Color(0xFF9A3412),
                        onClick = { onOpenMenu(AttendanceActiveSheet.RULES_CONFIG) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("att_menu_rules")
                    )
                }

                // Featured Full-Width Card: Panggil Jemput & Notifikasi "Jemput 10 Menit Lagi"
                val activeCall = pickupCalls.firstOrNull { it.isActive }
                val activeGateCount = if (activeCall != null) {
                    pickupResponses.count {
                        it.callId == activeCall.id && it.status == PickupResponseStatus.ARRIVED_GATE.name
                    }
                } else 0
                val activeOtwCount = if (activeCall != null) {
                    pickupResponses.count {
                        it.callId == activeCall.id && it.status == PickupResponseStatus.OTW.name
                    }
                } else 0

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (activeCall != null) Color(0xFFFFFBEB) else Color(0xFFECFDF5)
                    ),
                    border = BorderStroke(
                        1.4.dp,
                        if (activeCall != null) Color(0xFFF59E0B) else Color(0xFFA7F3D0)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    onClick = { onOpenMenu(AttendanceActiveSheet.PICKUP_CENTER) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("att_menu_pickup")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White,
                                shadowElevation = 2.dp,
                                modifier = Modifier.size(62.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_menu_jemput_1796874343721),
                                        contentDescription = "Panggil Jemput Orang Tua",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(50.dp)
                                    )
                                }
                            }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Panggil Jemput Anak",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (activeCall != null) Color(0xFF78350F) else Color(0xFF065F46),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (activeCall != null) {
                                        "Sesi aktif • $activeGateCount di gerbang, $activeOtwCount OTW • Ketuk untuk pantau"
                                    } else {
                                        "Kirim notifikasi prioritas tinggi ke Orang Tua saat jam pulang (${rules.formattedDismissalTime()})"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (activeCall != null) Color(0xFF92400E) else Color(0xFF047857)
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onQuickPickupTenMinutes,
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFD97706),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .heightIn(min = 48.dp)
                                    .testTag("att_quick_pickup_10m_btn")
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Jemput 10 Menit Lagi", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { onOpenMenu(AttendanceActiveSheet.PICKUP_CENTER) },
                                border = BorderStroke(1.dp, Color(0xFF047857)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF047857)),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .heightIn(min = 48.dp)
                                    .testTag("att_open_pickup_queue_btn")
                            ) {
                                Text(
                                    text = if (activeCall != null) "Antrean" else "Atur Lokasi",
                                    fontWeight = FontWeight.Bold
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
private fun AttendanceSubMenuCard(
    title: String,
    subtitle: String,
    badgeText: String,
    @DrawableRes imageRes: Int,
    cardBg: Color,
    cardBorder: Color,
    badgeBg: Color,
    badgeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.2.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(id = imageRes),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(52.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeBg
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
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
    schoolSubjects: List<SchoolSubject>,
    activeMasterSubjects: List<SchoolSubject>,
    selectedSubject: String,
    onSelectSubject: (String) -> Unit,
    onOpenAddGrade: () -> Unit,
    onDeleteGrade: (String) -> Unit
) {
    val filterOptions = remember(activeMasterSubjects, grades) {
        val seen = linkedMapOf<String, String>()
        activeMasterSubjects.forEach { subj ->
            val key = subj.name.trim().lowercase()
            if (key.isNotEmpty() && !seen.containsKey(key)) {
                seen[key] = subj.name.trim()
            }
        }
        grades.forEach { gr ->
            val clean = gr.subject.trim()
            val key = clean.lowercase()
            if (key.isNotEmpty() && !seen.containsKey(key)) {
                seen[key] = clean
            }
        }
        listOf("Semua") + seen.values.toList()
    }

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
                    Text(
                        text = "Buku Nilai Akademik",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "${filteredGrades.size} catatan nilai tersimpan",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF475569)
                    )
                }
                Button(
                    onClick = onOpenAddGrade,
                    enabled = students.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF047857),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("add_grade_button")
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
                filterOptions.forEach { subject ->
                    val isSelected = selectedSubject.equals(subject, ignoreCase = true)
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectSubject(subject) },
                        label = {
                            Text(
                                text = subject,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.White,
                            labelColor = Color(0xFF475569),
                            selectedContainerColor = Color(0xFFFEF3C7),
                            selectedLabelColor = Color(0xFF78350F)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = Color(0xFFE2E8F0),
                            selectedBorderColor = Color(0xFFF59E0B)
                        )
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
                val subjectKkm = SchoolSubjectsStore.resolveKkm(schoolSubjects, grade.subject)
                val isPassing = grade.score >= subjectKkm
                val scoreColor = if (isPassing) StatusHadir else StatusAlpha
                val scoreBg = if (isPassing) StatusHadirBg else StatusAlphaBg

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE6ECE8)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                                    textColor = Color(0xFF047857),
                                    backgroundColor = Color(0xFFECFDF5)
                                )
                                StatusPill(
                                    text = if (isPassing) "Tuntas (KKM $subjectKkm)" else "Di Bawah KKM ($subjectKkm)",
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
    masterSubjects: List<SchoolSubject>,
    onDismiss: () -> Unit,
    onConfirm: (Student, String, String, Long, String?) -> Unit
) {
    val availableSubjects = remember(masterSubjects) {
        masterSubjects.filter { it.active }.ifEmpty { SchoolSubjectsStore.fallbackDefaultSubjects() }
    }
    var selectedStudent by remember { mutableStateOf(students.first()) }
    var studentExpanded by remember { mutableStateOf(false) }
    var selectedMasterSubject by remember(availableSubjects) { mutableStateOf(availableSubjects.first()) }
    var subjectExpanded by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var scoreText by remember { mutableStateOf("85") }
    var notes by remember { mutableStateOf("") }

    val scoreValue = scoreText.toLongOrNull()
    val kkmValue = selectedMasterSubject.kkm
    val isScorePassing = scoreValue != null && scoreValue >= kkmValue

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Input Nilai Siswa",
        subtitle = "Pilih mata pelajaran baku sekolah agar penulisan seragam antar kelas"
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
                    .testTag("grade_student_dropdown")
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
            val subjectLabel = if (selectedMasterSubject.code.isNotBlank()) {
                "${selectedMasterSubject.name} (${selectedMasterSubject.code}) • KKM $kkmValue"
            } else {
                "${selectedMasterSubject.name} • KKM $kkmValue"
            }
            OutlinedTextField(
                value = subjectLabel,
                onValueChange = {},
                readOnly = true,
                label = { Text("Mata Pelajaran Baku Sekolah") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subjectExpanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .testTag("grade_subject_dropdown")
            )
            ExposedDropdownMenu(
                expanded = subjectExpanded,
                onDismissRequest = { subjectExpanded = false }
            ) {
                availableSubjects.forEach { subj ->
                    DropdownMenuItem(
                        text = {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val displayName = if (subj.code.isNotBlank()) "${subj.name} (${subj.code})" else subj.name
                                Text(displayName, modifier = Modifier.weight(1f))
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusPill(
                                    text = "KKM ${subj.kkm}",
                                    textColor = StatusIzin,
                                    backgroundColor = StatusIzinBg
                                )
                            }
                        },
                        onClick = {
                            selectedMasterSubject = subj
                            subjectExpanded = false
                        }
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (scoreValue == null) {
                StatusIzinBg.copy(alpha = 0.65f)
            } else if (isScorePassing) {
                StatusHadirBg.copy(alpha = 0.7f)
            } else {
                StatusAlphaBg.copy(alpha = 0.7f)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Standar KKM Sekolah: $kkmValue",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (scoreValue != null && scoreValue in 0L..100L) {
                    StatusPill(
                        text = if (isScorePassing) "Tuntas" else "Di Bawah KKM",
                        textColor = if (isScorePassing) StatusHadir else StatusAlpha,
                        backgroundColor = if (isScorePassing) StatusHadirBg else StatusAlphaBg
                    )
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Judul Penilaian (mis. UH 1, UTS)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("grade_title_input")
        )

        OutlinedTextField(
            value = scoreText,
            onValueChange = { scoreText = it.filter { ch -> ch.isDigit() }.take(3) },
            label = { Text("Nilai (0 - 100)") },
            singleLine = true,
            isError = scoreValue == null || scoreValue !in 0L..100L,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("grade_score_input")
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Catatan Guru (opsional)") },
            maxLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("grade_notes_input")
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
                    onConfirm(selectedStudent, selectedMasterSubject.name, title, safeScore, notes.ifBlank { null })
                },
                enabled = title.isNotBlank() && scoreValue != null && scoreValue in 0L..100L,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF047857),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("grade_save_btn")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Simpan Nilai")
            }
        }
    }
}
