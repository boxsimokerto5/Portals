package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.PocketBaseAuthSheet
import com.example.data.model.Student
import com.example.data.model.UiState
import com.example.data.pocketbase.PocketBaseClient
import com.example.ui.components.PortalModalBottomSheet
import com.example.data.model.LiaisonCategory
import com.example.data.model.NewsAudienceRole
import com.example.data.model.SchoolTenant
import com.example.ui.screens.AcademicsScreen
import com.example.ui.screens.AcademicsTab
import com.example.ui.screens.BillingScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.ChatThreadsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LiaisonScreen
import com.example.ui.screens.NewsGalleryHubScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SavingsScreen
import com.example.ui.screens.StudentDetailSheet
import com.example.ui.theme.StatusAlpha
import com.example.ui.viewmodel.TeacherPortalViewModel
import kotlinx.coroutines.launch

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_ACADEMICS = "academics"
const val ROUTE_CALENDAR = "calendar"
const val ROUTE_SAVINGS = "savings"
const val ROUTE_BILLING = "billing"
const val ROUTE_LIAISON = "liaison"
const val ROUTE_CHAT = "chat"
const val ROUTE_PROFILE = "profile"
const val ROUTE_NEWS_GALLERY = "news_gallery"
const val ROUTE_CHAT_ROOM = "chat_room/{threadId}"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherPortalApp(
    viewModel: TeacherPortalViewModel,
    pbClient: PocketBaseClient,
    isAuthenticated: Boolean,
    userEmail: String?,
    onSignedOut: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.teacherProfile.collectAsStateWithLifecycle()
    val studentsState by viewModel.students.collectAsStateWithLifecycle()
    val gradesState by viewModel.grades.collectAsStateWithLifecycle()
    val savingsState by viewModel.savingsTransactions.collectAsStateWithLifecycle()
    val liaisonState by viewModel.liaisonNotes.collectAsStateWithLifecycle()
    val liaisonRepliesByNote by viewModel.liaisonRepliesByNote.collectAsStateWithLifecycle()
    val liaisonAcksByNote by viewModel.liaisonAcksByNote.collectAsStateWithLifecycle()
    val calendarState by viewModel.calendarNotes.collectAsStateWithLifecycle()
    val threadsState by viewModel.chatThreads.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeMessages.collectAsStateWithLifecycle()
    val summary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val infoBanners by viewModel.infoBanners.collectAsStateWithLifecycle()
    val schoolSubjects by viewModel.schoolSubjects.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val isPhotoUploading by viewModel.isPhotoUploading.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceToday.collectAsStateWithLifecycle()
    val attendanceHistoryState by viewModel.attendanceHistory.collectAsStateWithLifecycle()
    val leaveRequests by viewModel.leaveRequests.collectAsStateWithLifecycle()
    val attendanceRules by viewModel.attendanceRules.collectAsStateWithLifecycle()
    val billingConfig by viewModel.billingConfig.collectAsStateWithLifecycle()
    val billingInvoicesState by viewModel.billingInvoices.collectAsStateWithLifecycle()
    val billingPayments by viewModel.billingPayments.collectAsStateWithLifecycle()
    val billingSummary by viewModel.billingSummary.collectAsStateWithLifecycle()
    val pickupCalls by viewModel.pickupCalls.collectAsStateWithLifecycle()
    val pickupResponses by viewModel.pickupResponses.collectAsStateWithLifecycle()
    val schoolTenant by viewModel.schoolTenant.collectAsStateWithLifecycle()

    var academicsTab by remember { mutableStateOf(AcademicsTab.ATTENDANCE) }
    var selectedStudentForDetail by remember { mutableStateOf<Student?>(null) }
    var editingStudentForDetail by remember { mutableStateOf<Student?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showAuthSheet by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.feedbackMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val isInChatRoom = currentRoute.startsWith("chat_room/")
    val usesCustomHeader = currentRoute == ROUTE_DASHBOARD ||
        currentRoute == ROUTE_ACADEMICS ||
        currentRoute == ROUTE_SAVINGS ||
        currentRoute == ROUTE_BILLING ||
        currentRoute == ROUTE_PROFILE ||
        currentRoute == ROUTE_LIAISON ||
        currentRoute == ROUTE_CALENDAR ||
        currentRoute == ROUTE_NEWS_GALLERY

    val navTabs = remember {
        listOf(
            NavTab(ROUTE_DASHBOARD, "Beranda", Icons.Filled.Home, Icons.Outlined.Home, "nav_dashboard"),
            NavTab(ROUTE_LIAISON, "Penghubung", Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook, "nav_liaison"),
            NavTab(ROUTE_SAVINGS, "Tabungan", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_savings"),
            NavTab(ROUTE_CHAT, "Chat", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat, "nav_chat"),
            NavTab(ROUTE_PROFILE, "Profil", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
        )
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openStudentChat(student: Student) {
        viewModel.openChatForStudent(student) { threadId ->
            viewModel.setActiveThread(threadId)
            navController.navigate("chat_room/$threadId") {
                launchSingleTop = true
            }
        }
    }

    fun handleCloudAction() {
        if (isAuthenticated) {
            showSignOutDialog = true
        } else {
            showAuthSheet = true
        }
    }

    fun handleExitAction() {
        if (isAuthenticated) {
            showSignOutDialog = true
        } else {
            onSignedOut()
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val grades = (gradesState as? UiState.Success)?.data.orEmpty()
    val savings = (savingsState as? UiState.Success)?.data.orEmpty()
    val attendanceRecords = (attendanceState as? UiState.Success)?.data.orEmpty()
    val liaisonNotes = (liaisonState as? UiState.Success)?.data.orEmpty()
    val threads = (threadsState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen && !isInChatRoom) {
                NavigationRail(
                    containerColor = Color(0xFFFDFCFB),
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(modifier = Modifier.padding(top = 12.dp))
                    navTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        val badgeCount = when (tab.route) {
                            ROUTE_CHAT -> summary.unreadChatCount
                            ROUTE_LIAISON -> summary.pendingLiaisonCount
                            else -> 0
                        }
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = Color(0xFF78350F),
                                selectedTextColor = Color(0xFF78350F),
                                indicatorColor = Color(0xFFFEF3C7),
                                unselectedIconColor = Color(0xFF475569),
                                unselectedTextColor = Color(0xFF475569)
                            ),
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (badgeCount > 0) {
                                            Badge(containerColor = StatusAlpha, contentColor = Color.White) {
                                                Text("$badgeCount")
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                }
                            },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Scaffold(
                containerColor = Color(0xFFFDFCFB),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (!usesCustomHeader && !isInChatRoom) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFF047857),
                                            Color(0xFF0F766E),
                                            Color(0xFFB45309)
                                        )
                                    )
                                )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.96f),
                                        shadowElevation = 3.dp,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.School,
                                                contentDescription = null,
                                                tint = Color(0xFF047857),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (currentRoute == ROUTE_CHAT) "Chat Wali Murid" else "Portal Sekolah",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Dasbor Guru • ${profile?.className ?: "Kelas 5A"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFFDE68A),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!isAuthenticated) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.White.copy(alpha = 0.96f),
                                            shadowElevation = 3.dp,
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .clickable { handleCloudAction() }
                                                .testTag("cloud_sync_button")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.CloudUpload,
                                                    contentDescription = "Hubungkan ke PocketBase",
                                                    tint = Color(0xFF0F172A),
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.96f),
                                        shadowElevation = 3.dp,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .clickable { handleExitAction() }
                                            .testTag(if (isAuthenticated) "sign_out_button" else "topbar_exit_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                                contentDescription = if (isAuthenticated) "Keluar akun PocketBase" else "Keluar ke halaman login",
                                                tint = Color(0xFFB45309),
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                                color = Color(0xFFFDFCFB),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(18.dp)
                            ) {}
                        }
                    }
                },
                bottomBar = {
                    if (!isWideScreen && !isInChatRoom) {
                        GojekStyleBottomBar(
                            tabs = navTabs,
                            currentRoute = currentRoute,
                            unreadChatCount = summary.unreadChatCount,
                            pendingLiaisonCount = summary.pendingLiaisonCount,
                            onSelectTab = { navigateToTab(it) }
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 1000.dp)
                            .fillMaxSize()
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_DASHBOARD
                        ) {
                            composable(ROUTE_DASHBOARD) {
                                val calNotes = (calendarState as? UiState.Success)?.data.orEmpty()
                                DashboardScreen(
                                    isWideScreen = isWideScreen,
                                    isAuthenticated = isAuthenticated,
                                    todayLabel = viewModel.todayDisplayLabel,
                                    profileState = profileState,
                                    studentsState = studentsState,
                                    gradesState = gradesState,
                                    liaisonState = liaisonState,
                                    summary = summary,
                                    calendarNotesCount = calNotes.size,
                                    infoBanners = infoBanners,
                                    isBusy = isBusy,
                                    onNavigateAttendance = {
                                        academicsTab = AcademicsTab.ATTENDANCE
                                        navigateToTab(ROUTE_ACADEMICS)
                                    },
                                    onNavigateGrades = {
                                        academicsTab = AcademicsTab.GRADES
                                        navigateToTab(ROUTE_ACADEMICS)
                                    },
                                    onNavigateCalendar = { navigateToTab(ROUTE_CALENDAR) },
                                    onNavigateSavings = { navigateToTab(ROUTE_SAVINGS) },
                                    onNavigateBilling = { navigateToTab(ROUTE_BILLING) },
                                    pendingBillingVerifyCount = billingSummary.pendingVerifyCount,
                                    onNavigateLiaison = { navigateToTab(ROUTE_LIAISON) },
                                    onNavigateChat = { navigateToTab(ROUTE_CHAT) },
                                    onNavigateNewsGallery = { navigateToTab(ROUTE_NEWS_GALLERY) },
                                    onOpenStudentDetail = { selectedStudentForDetail = it },
                                    onOpenStudentChat = { openStudentChat(it) },
                                    onPopulateStarterClass = { viewModel.populateStarterClass() },
                                    onAddStudent = { name, nis, parent, savings, biodata ->
                                        viewModel.addStudent(name, nis, parent, savings, biodata)
                                    },
                                    onUpdateClassInfo = { name, school, cls ->
                                        viewModel.updateClassInfo(name, school, cls)
                                    },
                                    onMarkAllPresent = { viewModel.markAllPresent() },
                                    onAddQuickLiaisonNote = { stId, stName, cat, title, content ->
                                        viewModel.addLiaisonNote(stId, stName, cat, title, content)
                                    },
                                    onCloudActionClick = { handleCloudAction() },
                                    onExitToLogin = { handleExitAction() }
                                )
                            }

                            composable(ROUTE_CALENDAR) {
                                CalendarScreen(
                                    schoolName = profile?.schoolName ?: "SDN Nusantara 01",
                                    className = profile?.className ?: "Kelas 5A",
                                    todayDateKey = viewModel.todayDateKey,
                                    calendarNotesState = calendarState,
                                    isBusy = isBusy,
                                    currentUserId = profile?.userId.orEmpty(),
                                    onBack = { navigateToTab(ROUTE_DASHBOARD) },
                                    onAddCalendarNote = { dateKey, cat, title, desc ->
                                        viewModel.addCalendarNote(dateKey, cat, title, desc)
                                    },
                                    onToggleCalendarNoteDone = { note ->
                                        viewModel.toggleCalendarNoteDone(note)
                                    },
                                    onDeleteCalendarNote = { noteId ->
                                        viewModel.deleteCalendarNote(noteId)
                                    }
                                )
                            }

                            composable(ROUTE_NEWS_GALLERY) {
                                val calNotes = (calendarState as? UiState.Success)?.data.orEmpty()
                                val activeSchoolTenant = remember(schoolTenant, profile) {
                                    schoolTenant ?: SchoolTenant(
                                        id = profile?.schoolId.orEmpty(),
                                        schoolCode = profile?.schoolCode ?: "SDN-NUSANTARA-01",
                                        name = profile?.schoolName ?: "SDN Nusantara 01",
                                        principalName = profile?.displayName.orEmpty()
                                    )
                                }
                                NewsGalleryHubScreen(
                                    school = activeSchoolTenant,
                                    className = profile?.className ?: "Kelas 5A",
                                    userId = profile?.userId ?: "local_teacher",
                                    authorName = profile?.displayName ?: "Wali Kelas",
                                    viewerRole = NewsAudienceRole.TEACHER,
                                    pbClient = pbClient,
                                    liveInfoBanners = infoBanners,
                                    liveCalendarNotes = calNotes,
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    onBack = { navigateToTab(ROUTE_DASHBOARD) }
                                )
                            }

                            composable(ROUTE_ACADEMICS) {
                                val calNotes = (calendarState as? UiState.Success)?.data.orEmpty()
                                AcademicsScreen(
                                    selectedTab = academicsTab,
                                    onSelectTab = { academicsTab = it },
                                    profile = profile,
                                    schoolTenant = schoolTenant,
                                    todayDateKey = viewModel.todayDateKey,
                                    todayLabel = viewModel.todayDisplayLabel,
                                    studentsState = studentsState,
                                    attendanceTodayState = attendanceState,
                                    attendanceHistoryState = attendanceHistoryState,
                                    gradesState = gradesState,
                                    schoolSubjects = schoolSubjects,
                                    calendarNotes = calNotes,
                                    leaveRequests = leaveRequests,
                                    attendanceRules = attendanceRules,
                                    pickupCalls = pickupCalls,
                                    pickupResponses = pickupResponses,
                                    isBusy = isBusy,
                                    onBack = { navigateToTab(ROUTE_DASHBOARD) },
                                    onMarkAttendance = { student, status ->
                                        viewModel.markAttendance(student, status)
                                    },
                                    onMarkAllPresent = { viewModel.markAllPresent() },
                                    onCheckInQrOrNis = { rawToken ->
                                        viewModel.recordQrCheckIn(rawToken)
                                    },
                                    onApproveLeaveRequest = { req ->
                                        viewModel.approveLeaveRequest(req)
                                    },
                                    onRejectLeaveRequest = { req, note ->
                                        viewModel.rejectLeaveRequest(req, note)
                                    },
                                    onCreateManualLeave = { st, type, date, reason ->
                                        viewModel.submitManualLeaveRequest(st, type, date, reason)
                                    },
                                    onUpdateAttendanceRules = { config ->
                                        viewModel.updateAttendanceRules(config)
                                    },
                                    onSendPickupCall = { preset, mins, ids, label, loc, note ->
                                        viewModel.sendPickupCall(preset, mins, ids, label, loc, note)
                                    },
                                    onClosePickupCall = { callId ->
                                        viewModel.closePickupCall(callId)
                                    },
                                    onMarkStudentPickedUp = { call, st, picker ->
                                        viewModel.markStudentPickedUp(call, st, picker)
                                    },
                                    onOpenStudentChat = { openStudentChat(it) },
                                    onSendLiaisonReminder = { st, msg ->
                                        viewModel.addLiaisonNote(
                                            studentId = st.id,
                                            studentName = st.name,
                                            category = com.example.data.model.LiaisonCategory.PERHATIAN,
                                            title = "Pengingat Kehadiran ${st.name}",
                                            content = msg
                                        )
                                    },
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    onAddGrade = { student, subject, title, score, notes ->
                                        viewModel.addGrade(student, subject, title, score, notes)
                                    },
                                    onDeleteGrade = { viewModel.deleteGrade(it) }
                                )
                            }

                            composable(ROUTE_SAVINGS) {
                                SavingsScreen(
                                    schoolName = profile?.schoolName ?: "SDN Nusantara 01",
                                    className = profile?.className ?: "Kelas 5A",
                                    todayLabel = viewModel.todayDisplayLabel,
                                    studentsState = studentsState,
                                    transactionsState = savingsState,
                                    totalClassSavings = summary.totalSavings,
                                    onBack = { navigateToTab(ROUTE_DASHBOARD) },
                                    onRecordSavings = { student, txType, amount, note ->
                                        viewModel.recordSavings(student, txType, amount, note)
                                    },
                                    onDeleteSavings = { tx ->
                                        viewModel.deleteSavingsTransaction(tx)
                                    }
                                )
                            }

                            composable(ROUTE_BILLING) {
                                val currentSession = pbClient.session.value
                                val schoolTenant = remember(profile, currentSession) {
                                    SchoolTenant(
                                        id = profile?.schoolId?.ifBlank { currentSession?.schoolId.orEmpty() } ?: currentSession?.schoolId.orEmpty(),
                                        schoolCode = profile?.schoolCode?.ifBlank { currentSession?.schoolCode.orEmpty() } ?: currentSession?.schoolCode.orEmpty(),
                                        name = profile?.schoolName ?: currentSession?.schoolName?.ifBlank { "SDN Nusantara 01" } ?: "SDN Nusantara 01",
                                        principalName = profile?.displayName.orEmpty()
                                    )
                                }
                                BillingScreen(
                                    school = schoolTenant,
                                    className = profile?.className ?: "Kelas 5A",
                                    teacherName = profile?.displayName ?: "Wali Kelas",
                                    studentsState = studentsState,
                                    invoicesState = billingInvoicesState,
                                    payments = billingPayments,
                                    config = billingConfig,
                                    summary = billingSummary,
                                    onBack = { navigateToTab(ROUTE_DASHBOARD) },
                                    onCreateInvoices = { target, cat, title, period, due, amt, discMap, allowInst, notes, skipExisting ->
                                        viewModel.createBillingInvoices(
                                            targetStudents = target,
                                            category = cat,
                                            title = title,
                                            periodKey = period,
                                            dueDateKey = due,
                                            amount = amt,
                                            discountByStudentId = discMap,
                                            allowInstallment = allowInst,
                                            notes = notes,
                                            skipExistingSamePeriodSpp = skipExisting
                                        )
                                    },
                                    onRecordPayment = { inv, st, amt, method, payer, notes ->
                                        viewModel.recordBillingPayment(inv, st, amt, method, payer, notes)
                                    },
                                    onVerifyPayment = { pay, inv ->
                                        viewModel.verifyBillingPayment(pay, inv)
                                    },
                                    onRejectPayment = { pay, reason ->
                                        viewModel.rejectBillingPayment(pay, reason)
                                    },
                                    onDeleteInvoice = { id ->
                                        viewModel.deleteBillingInvoice(id)
                                    },
                                    onSaveConfig = { bank, acc, holder, sppAmt, tariffs, tmpl, qris ->
                                        viewModel.saveBillingConfig(bank, acc, holder, sppAmt, tariffs, tmpl, qris)
                                    },
                                    onSendLiaisonReminder = { st, title, body ->
                                        viewModel.addLiaisonNote(
                                            studentId = st.id,
                                            studentName = st.name,
                                            category = LiaisonCategory.PERHATIAN,
                                            title = title,
                                            content = body
                                        )
                                    },
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                            }

                            composable(ROUTE_LIAISON) {
                                val currentSession = pbClient.session.value
                                val schoolTenant = remember(profile, currentSession) {
                                    SchoolTenant(
                                        id = currentSession?.schoolId.orEmpty(),
                                        schoolCode = currentSession?.schoolCode.orEmpty(),
                                        name = profile?.schoolName ?: currentSession?.schoolName?.ifBlank { "SDN Nusantara 01" } ?: "SDN Nusantara 01"
                                    )
                                }
                                LiaisonScreen(
                                    schoolName = profile?.schoolName ?: "SDN Nusantara 01",
                                    className = profile?.className ?: "Kelas 5A",
                                    teacherName = profile?.displayName ?: "Wali Kelas",
                                    schoolTenant = schoolTenant,
                                    isAuthenticated = isAuthenticated,
                                    studentsState = studentsState,
                                    notesState = liaisonState,
                                    repliesByNote = liaisonRepliesByNote,
                                    acksByNote = liaisonAcksByNote,
                                    onAddNote = { stId, stName, cat, title, content, isPinned, showPopup, dueDateKey, checklistItems, attachmentBytes ->
                                        viewModel.addLiaisonNote(
                                            studentId = stId,
                                            studentName = stName,
                                            category = cat,
                                            title = title,
                                            content = content,
                                            isPinned = isPinned,
                                            showPopup = showPopup,
                                            dueDateKey = dueDateKey,
                                            checklistItems = checklistItems,
                                            attachmentBytes = attachmentBytes
                                        )
                                    },
                                    onToggleAck = { viewModel.toggleLiaisonAck(it) },
                                    onTogglePin = { viewModel.toggleLiaisonPin(it) },
                                    onTogglePopup = { viewModel.toggleLiaisonPopup(it) },
                                    onSendReply = { note, msg, bytes ->
                                        viewModel.sendTeacherLiaisonReply(note, msg, bytes)
                                    },
                                    onDeleteNote = { viewModel.deleteLiaisonNote(it) },
                                    onShowFeedback = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    onCloudActionClick = { handleCloudAction() }
                                )
                            }

                            composable(ROUTE_CHAT) {
                                ChatThreadsScreen(
                                    threadsState = threadsState,
                                    onOpenThread = { thread ->
                                        viewModel.setActiveThread(thread.id)
                                        navController.navigate("chat_room/${thread.id}") {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(ROUTE_PROFILE) {
                                ProfileScreen(
                                    pbClient = pbClient,
                                    isAuthenticated = isAuthenticated,
                                    userEmail = userEmail,
                                    todayLabel = viewModel.todayDisplayLabel,
                                    profileState = profileState,
                                    studentsState = studentsState,
                                    gradesState = gradesState,
                                    savingsState = savingsState,
                                    liaisonState = liaisonState,
                                    summary = summary,
                                    activeBannersCount = infoBanners.count { it.isActive },
                                    isBusy = isBusy,
                                    onNavigateAttendance = {
                                        academicsTab = AcademicsTab.ATTENDANCE
                                        navigateToTab(ROUTE_ACADEMICS)
                                    },
                                    onNavigateGrades = {
                                        academicsTab = AcademicsTab.GRADES
                                        navigateToTab(ROUTE_ACADEMICS)
                                    },
                                    onNavigateSavings = { navigateToTab(ROUTE_SAVINGS) },
                                    onNavigateLiaison = { navigateToTab(ROUTE_LIAISON) },
                                    onNavigateChat = { navigateToTab(ROUTE_CHAT) },
                                    onOpenStudentDetail = { selectedStudentForDetail = it },
                                    onOpenStudentChat = { openStudentChat(it) },
                                    onUpdateClassInfo = { name, school, cls ->
                                        viewModel.updateClassInfo(name, school, cls)
                                    },
                                    onAddStudent = { name, nis, parent, savings ->
                                        viewModel.addStudent(name, nis, parent, savings)
                                    },
                                    onPopulateStarterClass = { viewModel.populateStarterClass() },
                                    onMarkAllPresent = { viewModel.markAllPresent() },
                                    onRefreshSync = { viewModel.refreshNow() },
                                    onCloudActionClick = { handleCloudAction() },
                                    onExitToLogin = { handleExitAction() },
                                    onShowFeedback = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                            }

                            composable(
                                route = ROUTE_CHAT_ROOM,
                                arguments = listOf(navArgument("threadId") { type = NavType.StringType })
                            ) { entry ->
                                val threadId = entry.arguments?.getString("threadId") ?: ""
                                val thread = threads.firstOrNull { it.id == threadId }
                                LaunchedEffect(threadId) {
                                    viewModel.setActiveThread(threadId)
                                }
                                if (thread != null) {
                                    ChatRoomScreen(
                                        thread = thread,
                                        messagesState = messagesState,
                                        onSendMessage = { role, text ->
                                            viewModel.sendChatMessage(thread.id, role, text)
                                        },
                                        onBack = {
                                            viewModel.setActiveThread(null)
                                            navController.popBackStack()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedStudentForDetail?.let { student ->
        val freshStudent = students.firstOrNull { it.id == student.id } ?: student
        StudentDetailSheet(
            student = freshStudent,
            studentGrades = grades.filter { it.studentId == freshStudent.id },
            studentNotes = liaisonNotes.filter { it.studentId == freshStudent.id || it.studentId == "all_class" },
            schoolSubjects = schoolSubjects,
            studentSavings = savings.filter { it.studentId == freshStudent.id },
            studentAttendance = attendanceRecords.filter { it.studentId == freshStudent.id },
            onDismiss = { selectedStudentForDetail = null },
            onOpenChat = { openStudentChat(it) },
            onEditStudent = { st ->
                selectedStudentForDetail = null
                editingStudentForDetail = st
            },
            onUploadPhoto = { st, bytes, fileName ->
                viewModel.uploadStudentPhoto(st.id, fileName, bytes)
            },
            isPhotoUploading = isPhotoUploading
        )
    }

    editingStudentForDetail?.let { student ->
        com.example.ui.screens.EditStudentSheet(
            student = student,
            classes = emptyList(),
            isBusy = isBusy,
            onDismiss = { editingStudentForDetail = null },
            onSave = { name, nis, className, parentName, biodata ->
                viewModel.updateStudent(
                    student = student,
                    name = name,
                    nis = nis,
                    className = className,
                    parentName = parentName,
                    biodata = biodata
                ) {
                    editingStudentForDetail = null
                }
            },
            onDeleteRequest = null
        )
    }

    if (showSignOutDialog) {
        PortalModalBottomSheet(
            onDismiss = { showSignOutDialog = false },
            title = "Keluar dari PocketBase?",
            subtitle = "Sesi akun di apiportalsekolah.areksurabaya.my.id akan ditutup. Anda dapat masuk kembali kapan saja."
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { showSignOutDialog = false },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignedOut()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Keluar")
                }
            }
        }
    }

    if (showAuthSheet) {
        PocketBaseAuthSheet(
            pbClient = pbClient,
            onDismiss = { showAuthSheet = false },
            onAuthSuccess = { session ->
                showAuthSheet = false
                scope.launch {
                    snackbarHostState.showSnackbar("Terhubung ke PocketBase (${session.email})")
                }
            }
        )
    }
}

@Composable
private fun GojekStyleBottomBar(
    tabs: List<NavTab>,
    currentRoute: String,
    unreadChatCount: Int,
    pendingLiaisonCount: Int,
    onSelectTab: (String) -> Unit
) {
    val activePillBg = Color(0xFFFEF3C7)
    val activeAccent = Color(0xFF78350F)
    val unselectedTint = Color(0xFF475569)

    Surface(
        color = Color(0xFFFDFCFB),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = Color(0xFFE6ECE8))
            Row(
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 6.dp)
            ) {
                tabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    val isCenter = tab.route == ROUTE_SAVINGS
                    val badgeCount = when (tab.route) {
                        ROUTE_CHAT -> unreadChatCount
                        ROUTE_LIAISON -> pendingLiaisonCount
                        else -> 0
                    }

                    if (isCenter) {
                        // Elevated Emerald-to-Teal Center Tabungan Button matching Admin Hero colors
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .offset(y = (-6).dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectTab(tab.route) }
                                .testTag(tab.testTag)
                        ) {
                            Surface(
                                shape = CircleShape,
                                shadowElevation = 4.dp,
                                border = BorderStroke(
                                    2.dp,
                                    if (selected) Color(0xFFD97706) else Color.White
                                ),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    Color(0xFF047857),
                                                    Color(0xFF0F766E)
                                                )
                                            )
                                        )
                                ) {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color(0xFF047857) else unselectedTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectTab(tab.route) }
                                .padding(vertical = 4.dp)
                                .testTag(tab.testTag)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .width(52.dp)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) activePillBg else Color.Transparent)
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (badgeCount > 0) {
                                            Badge(containerColor = StatusAlpha, contentColor = Color.White) {
                                                Text("$badgeCount")
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        tint = if (selected) activeAccent else unselectedTint,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) activeAccent else unselectedTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
