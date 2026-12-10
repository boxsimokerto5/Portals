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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.R
import com.example.auth.ChangeOwnPasswordSheet
import com.example.data.attendance.AttendanceLeaveStore
import com.example.data.attendance.PickupLocalStore
import com.example.data.attendance.PickupNotificationHelper
import com.example.data.billing.BillingFeatureHelpers
import com.example.data.calendar.IndonesiaHolidayRepository
import com.example.data.calendar.JavaneseCalendarHelper
import com.example.data.export.SchoolSubjectsStore
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceRulesConfig
import com.example.data.model.AttendanceStatus
import com.example.data.model.BillingInvoice
import com.example.data.model.BillingPayment
import com.example.data.model.CalendarNote
import com.example.data.model.CalendarNoteCategory
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSenderRole
import com.example.data.model.ChatThread
import com.example.data.model.GradeRecord
import com.example.data.model.LiaisonAckRecord
import com.example.data.model.LiaisonCategory
import com.example.data.model.LiaisonNote
import com.example.data.model.LiaisonReply
import com.example.data.model.NewsAudienceRole
import com.example.data.model.PickupCall
import com.example.data.model.PickupResponse
import com.example.data.model.PickupResponseStatus
import com.example.data.model.SavingsTransaction
import com.example.data.model.SavingsTxType
import com.example.data.model.SchoolBillingConfig
import com.example.data.model.SchoolInfoBanner
import com.example.data.model.SchoolSubject
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.pocketbase.PocketBaseClient
import com.example.data.pocketbase.PocketBaseSession
import com.example.data.repository.MultiTenantRepository
import com.example.notifications.PortalFirebaseMessagingService
import com.example.notifications.PortalNotificationHelper
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.attendanceColors
import com.example.ui.components.formatRupiah
import com.example.ui.components.formatTimeOnly
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StarPillBg
import com.example.ui.theme.StarPillText
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg
import kotlinx.coroutines.launch
import java.util.Calendar

private enum class ParentTab(val label: String) {
    HOME("Beranda"),
    ACADEMICS("Akademik"),
    SAVINGS_LIAISON("Keuangan"),
    CHAT("Chat Guru")
}

@Composable
fun ParentScreen(
    pbClient: PocketBaseClient,
    session: PocketBaseSession,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember(pbClient) { MultiTenantRepository(pbClient) }
    val holidayRepo = remember(context) { IndonesiaHolidayRepository(context) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(ParentTab.HOME) }
    var academicFilter by remember { mutableIntStateOf(0) } // 0=Absensi, 1=Nilai
    var financeSubTab by remember { mutableIntStateOf(0) } // 0=Tagihan & SPP, 1=Tabungan & Info
    var children by remember { mutableStateOf<List<Student>>(emptyList()) }
    var selectedChildId by remember { mutableStateOf(session.linkedStudentId) }
    var attendanceList by remember { mutableStateOf<List<AttendanceRecord>>(emptyList()) }
    var gradesList by remember { mutableStateOf<List<GradeRecord>>(emptyList()) }
    var savingsList by remember { mutableStateOf<List<SavingsTransaction>>(emptyList()) }
    var billingConfig by remember { mutableStateOf(SchoolBillingConfig()) }
    var billingInvoices by remember { mutableStateOf<List<BillingInvoice>>(emptyList()) }
    var billingPayments by remember { mutableStateOf<List<BillingPayment>>(emptyList()) }
    var activePayInvoice by remember { mutableStateOf<BillingInvoice?>(null) }
    var isSubmittingBillingPay by remember { mutableStateOf(false) }
    var parentAttendanceRules by remember { mutableStateOf(AttendanceRulesConfig()) }
    var pickupCalls by remember { mutableStateOf<List<PickupCall>>(emptyList()) }
    var pickupResponses by remember { mutableStateOf<List<PickupResponse>>(emptyList()) }
    var dismissedPickupCallIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showPickupAlertDialog by remember { mutableStateOf(false) }
    var isSubmittingPickupResponse by remember { mutableStateOf(false) }
    var hasNotifPermission by remember {
        mutableStateOf(PickupNotificationHelper.hasNotificationPermission(context))
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }
    var liaisonList by remember { mutableStateOf<List<LiaisonNote>>(emptyList()) }
    var liaisonRepliesByNote by remember { mutableStateOf<Map<String, List<LiaisonReply>>>(emptyMap()) }
    var liaisonAcksByNote by remember { mutableStateOf<Map<String, LiaisonAckRecord>>(emptyMap()) }
    var liaisonFilter by remember { mutableStateOf("ALL") }
    var dismissedPopupNoteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showLiaisonPopup by remember { mutableStateOf(false) }
    var activeParentLiaisonNoteId by remember { mutableStateOf<String?>(null) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }
    var calendarNotes by remember { mutableStateOf<List<CalendarNote>>(emptyList()) }
    var banners by remember { mutableStateOf<List<SchoolInfoBanner>>(emptyList()) }
    var schoolSubjects by remember { mutableStateOf<List<SchoolSubject>>(emptyList()) }
    var activeThread by remember { mutableStateOf<ChatThread?>(null) }
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var chatDraft by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var showChangePasswordSheet by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showAllCalendarSheet by remember { mutableStateOf(false) }
    var showChildDetailSheet by remember { mutableStateOf(false) }
    var showDigitalCardSheet by remember { mutableStateOf(false) }
    var showLeaveRequestSheet by remember { mutableStateOf(false) }
    var showNewsGalleryHub by remember { mutableStateOf(false) }
    var schoolTenant by remember { mutableStateOf<SchoolTenant?>(null) }

    val selectedChild = remember(children, selectedChildId) {
        children.firstOrNull { it.id == selectedChildId } ?: children.firstOrNull()
    }
    val resolvedParentSchool = remember(schoolTenant, selectedChild, session) {
        val base = schoolTenant ?: SchoolTenant(
            id = selectedChild?.schoolId?.ifBlank { session.schoolId } ?: session.schoolId,
            schoolCode = selectedChild?.schoolCode?.ifBlank { session.schoolCode } ?: session.schoolCode,
            name = session.schoolName.ifBlank { "Portal Sekolah" }
        )
        com.example.data.export.SchoolLetterheadStore.mergeWithLocal(context, base)
    }
    val activePickupCall = remember(pickupCalls, selectedChild?.id) {
        val cid = selectedChild?.id.orEmpty()
        if (cid.isBlank()) null else pickupCalls.firstOrNull { it.isActive && it.matchesStudent(cid) }
    }
    val activePickupResponse = remember(activePickupCall?.id, pickupResponses, selectedChild?.id) {
        val callId = activePickupCall?.id ?: return@remember null
        val cid = selectedChild?.id ?: return@remember null
        pickupResponses.firstOrNull { it.callId == callId && it.studentId == cid }
    }
    val billingSummary = remember(billingInvoices, billingPayments) {
        BillingFeatureHelpers.computeBillingSummary(billingInvoices, billingPayments)
    }

    val visibleLiaisonNotes = remember(liaisonList) {
        liaisonList
            .filter { AttendanceLeaveStore.decodeFromLiaisonNote(it) == null }
            .sortedWith(
                compareByDescending<LiaisonNote> { it.isPinned }
                    .thenByDescending { it.createdAt ?: 0L }
            )
    }

    val unreadLiaisonNotes = remember(visibleLiaisonNotes, liaisonAcksByNote) {
        visibleLiaisonNotes.filter { note ->
            val ack = liaisonAcksByNote[note.id]
            val isAcked = ack?.acknowledged == true || (note.studentId != "all_class" && note.parentAck)
            !isAcked
        }
    }

    val popupQueueNotes = remember(unreadLiaisonNotes, dismissedPopupNoteIds) {
        unreadLiaisonNotes
            .filterNot { it.id in dismissedPopupNoteIds }
            .sortedWith(
                compareByDescending<LiaisonNote> { it.showPopup }
                    .thenByDescending {
                        it.category == LiaisonCategory.PERHATIAN.name || it.category == LiaisonCategory.TUGAS.name
                    }
                    .thenByDescending { it.isPinned }
                    .thenByDescending { it.createdAt ?: 0L }
            )
    }

    val activeParentLiaisonNote = remember(visibleLiaisonNotes, activeParentLiaisonNoteId) {
        activeParentLiaisonNoteId?.let { id -> visibleLiaisonNotes.firstOrNull { it.id == id } }
    }

    val filteredParentLiaison = remember(visibleLiaisonNotes, liaisonFilter, liaisonAcksByNote) {
        when (liaisonFilter) {
            "ALL" -> visibleLiaisonNotes
            "UNREAD" -> visibleLiaisonNotes.filter { note ->
                val ack = liaisonAcksByNote[note.id]
                !(ack?.acknowledged == true || (note.studentId != "all_class" && note.parentAck))
            }
            else -> visibleLiaisonNotes.filter { it.category == liaisonFilter }
        }
    }

    val todayInfo = remember {
        val cal = Calendar.getInstance()
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val javaInfo = JavaneseCalendarHelper.getJavaneseDate(y, m, d)
        Triple(y, String.format("%04d-%02d-%02d", y, m, d), javaInfo)
    }
    var todayHolidayName by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(todayInfo.first) {
        val res = holidayRepo.getHolidaysForYear(todayInfo.first)
        todayHolidayName = res.holidaysByDate[todayInfo.second]?.firstOrNull()?.name
    }

    suspend fun loadChildDetails(child: Student) {
        repo.fetchChildAttendance(child.id).onSuccess { attendanceList = it }
        repo.fetchChildGrades(child.id).onSuccess { gradesList = it }
        repo.fetchChildSavings(child.id).onSuccess { savingsList = it }
        val sid = child.schoolId.ifBlank { session.schoolId }
        val scode = child.schoolCode.ifBlank { session.schoolCode }
        repo.fetchSchoolByContext(sid, child.userId).onSuccess { loaded ->
            if (loaded != null) schoolTenant = loaded
        }
        repo.fetchParentBillingConfig(sid, child.userId).onSuccess { billingConfig = it }
        repo.fetchParentBillingInvoices(child.id, sid).onSuccess { billingInvoices = it }
        repo.fetchParentBillingPayments(child.id, sid).onSuccess { billingPayments = it }
        repo.fetchParentAttendanceRules(sid, scode, child.userId).onSuccess { parentAttendanceRules = it }
        repo.fetchParentPickupCalls(child.id, sid, child.userId).onSuccess { pickupCalls = it }
        repo.fetchParentPickupResponses(child.id, sid).onSuccess { pickupResponses = it }
        repo.fetchParentLiaisonNotes(child.id, child.schoolId, child.userId).onSuccess { notes ->
            liaisonList = notes
            repo.fetchParentLiaisonReplies(
                noteIds = notes.map { it.id },
                studentId = child.id,
                schoolId = child.schoolId.ifBlank { session.schoolId },
                teacherUserId = child.userId
            ).onSuccess { liaisonRepliesByNote = it }
        }
        repo.fetchParentLiaisonAcks(child.id).onSuccess { liaisonAcksByNote = it }
        repo.fetchParentCalendarNotes(child.schoolId, child.userId).onSuccess { calendarNotes = it }
        repo.fetchSchoolSubjects(
            schoolId = child.schoolId.ifBlank { session.schoolId },
            schoolCode = child.schoolCode.ifBlank { session.schoolCode }
        ).onSuccess { schoolSubjects = it }
        repo.ensureParentChatThread(child).onSuccess { thr ->
            activeThread = thr
            repo.fetchThreadMessages(thr.id).onSuccess { messages = it }
        }
    }

    suspend fun reloadAll() {
        isLoading = true
        repo.fetchParentChildren(session.userId).onSuccess { list ->
            children = list
            val active = list.firstOrNull { it.id == selectedChildId } ?: list.firstOrNull()
            if (active != null) {
                selectedChildId = active.id
                loadChildDetails(active)
                repo.fetchAllInfoBanners(active.schoolCode.ifBlank { session.schoolCode })
                    .onSuccess { banners = it.filter { b -> b.isActive } }
            }
        }.onFailure {
            snackbarHostState.showSnackbar(it.message ?: "Gagal memuat data anak.")
        }
        isLoading = false
    }

    LaunchedEffect(session.userId) {
        PortalNotificationHelper.ensureAllChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !PickupNotificationHelper.hasNotificationPermission(context)) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        reloadAll()
    }

    LaunchedEffect(selectedChild?.id) {
        PortalFirebaseMessagingService.incomingPushEvents.collect {
            val child = selectedChild
            if (child != null) {
                loadChildDetails(child)
            } else {
                reloadAll()
            }
        }
    }

    LaunchedEffect(parentAttendanceRules, selectedChild?.id) {
        val child = selectedChild ?: return@LaunchedEffect
        PickupNotificationHelper.scheduleDailyDismissalReminder(
            context = context,
            rules = parentAttendanceRules,
            schoolName = session.schoolName.ifBlank { "Sekolah" },
            childName = child.name
        )
    }

    LaunchedEffect(activePickupCall?.id, activePickupResponse?.status, selectedChild?.id) {
        val child = selectedChild ?: return@LaunchedEffect
        val call = activePickupCall ?: return@LaunchedEffect
        val scopeKey = child.schoolId.ifBlank { child.id }
        val status = activePickupResponse?.let { PickupResponseStatus.fromRaw(it.status) }

        if (status != PickupResponseStatus.PICKED_UP &&
            !PickupLocalStore.hasNotifiedCall(context, scopeKey, call.id)
        ) {
            PickupNotificationHelper.showHighPriorityPickupNotification(context, call, child.name)
            PickupLocalStore.markCallNotified(context, scopeKey, call.id)
        }

        if (status == PickupResponseStatus.PICKED_UP) {
            val doneKey = "${call.id}_${child.id}"
            if (!PickupLocalStore.hasNotifiedDone(context, scopeKey, doneKey)) {
                val clock = if ((activePickupResponse?.pickedUpAtMillis ?: 0L) > 0L) {
                    formatTimeOnly(activePickupResponse?.pickedUpAtMillis)
                } else "baru saja"
                PickupNotificationHelper.showPickupCompletedNotification(
                    context = context,
                    studentName = child.name,
                    pickerName = activePickupResponse?.pickerName.orEmpty(),
                    timeLabel = clock
                )
                PickupLocalStore.markDoneNotified(context, scopeKey, doneKey)
            }
            showPickupAlertDialog = false
        } else if (activePickupResponse == null && call.id !in dismissedPickupCallIds) {
            showPickupAlertDialog = true
        }
    }

    LaunchedEffect(isLoading, popupQueueNotes, showPickupAlertDialog) {
        if (!isLoading && popupQueueNotes.isNotEmpty() && !showPickupAlertDialog) {
            showLiaisonPopup = true
        }
    }

    LaunchedEffect(session.userId, selectedChild?.id) {
        val child = selectedChild ?: return@LaunchedEffect
        pbClient.runRealtimeLoop(
            listOf(
                "students",
                "attendance",
                "attendance_rules",
                "pickup_calls",
                "pickup_responses",
                "grades",
                "savings",
                "school_billing_configs",
                "billing_invoices",
                "billing_payments",
                "liaison_notes",
                "liaison_replies",
                "liaison_acks",
                "calendar_notes",
                "school_subjects",
                "chat_messages",
                "chat_threads",
                "info_banners"
            )
        ) {
            loadChildDetails(child)
            repo.fetchParentChildren(session.userId).onSuccess { children = it }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!showNewsGalleryHub) {
                NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                    NavigationBarItem(
                        selected = activeTab == ParentTab.HOME,
                        onClick = { activeTab = ParentTab.HOME },
                        icon = { Icon(Icons.Filled.Home, contentDescription = "Beranda") },
                        label = { Text("Beranda") }
                    )
                    NavigationBarItem(
                        selected = activeTab == ParentTab.ACADEMICS,
                        onClick = { activeTab = ParentTab.ACADEMICS },
                        icon = { Icon(Icons.AutoMirrored.Filled.FactCheck, contentDescription = "Akademik") },
                        label = { Text("Akademik") }
                    )
                    NavigationBarItem(
                        selected = activeTab == ParentTab.SAVINGS_LIAISON,
                        onClick = { activeTab = ParentTab.SAVINGS_LIAISON },
                        icon = { Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Keuangan & Info") },
                        label = { Text("Keuangan") }
                    )
                    NavigationBarItem(
                        selected = activeTab == ParentTab.CHAT,
                        onClick = { activeTab = ParentTab.CHAT },
                        icon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Chat Guru") },
                        label = { Text("Chat Guru") }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            if (showNewsGalleryHub && selectedChild != null) {
                Box(modifier = Modifier.widthIn(max = 900.dp).fillMaxSize()) {
                    NewsGalleryHubScreen(
                        school = resolvedParentSchool,
                        className = selectedChild.className,
                        userId = session.userId,
                        authorName = session.displayName.ifBlank { "Wali Murid" },
                        viewerRole = NewsAudienceRole.PARENT,
                        pbClient = pbClient,
                        liveInfoBanners = banners,
                        liveCalendarNotes = calendarNotes,
                        handleSystemBack = true,
                        onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                        onBack = { showNewsGalleryHub = false }
                    )
                }
            } else if (activeTab == ParentTab.CHAT && selectedChild != null) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 900.dp)
                        .fillMaxSize()
                ) {
                    // Chat Header
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Chat Wali Kelas",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "${selectedChild.name} • ${selectedChild.className}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD1FAE5)
                                )
                            }
                            IconButton(onClick = { scope.launch { loadChildDetails(selectedChild) } }) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Muat ulang", tint = Color.White)
                            }
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (messages.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.AutoMirrored.Filled.Chat,
                                    title = "Belum Ada Pesan",
                                    message = "Kirim pesan pertama ke wali kelas ${selectedChild.name}."
                                )
                            }
                        } else {
                            items(messages, key = { "p_msg_${it.id}" }) { msg ->
                                val isParent = msg.senderRole == ChatSenderRole.PARENT.name
                                Row(
                                    horizontalArrangement = if (isParent) Arrangement.End else Arrangement.Start,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(
                                            topStart = 18.dp,
                                            topEnd = 18.dp,
                                            bottomStart = if (isParent) 18.dp else 4.dp,
                                            bottomEnd = if (isParent) 4.dp else 18.dp
                                        ),
                                        color = if (isParent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                        border = if (isParent) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.widthIn(max = 310.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                            Text(
                                                text = if (isParent) "Anda (${session.displayName})" else msg.senderName.ifBlank { "Wali Kelas" },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isParent) Color(0xFFD1FAE5) else MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isParent) Color.White else MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = formatTimeOnly(msg.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isParent) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Chat composer
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            OutlinedTextField(
                                value = chatDraft,
                                onValueChange = { chatDraft = it },
                                placeholder = { Text("Tulis pesan ke wali kelas...") },
                                maxLines = 3,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (chatDraft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = chatDraft.isNotBlank() && activeThread != null) {
                                        val thr = activeThread ?: return@clickable
                                        val textToSend = chatDraft
                                        chatDraft = ""
                                        scope.launch {
                                            repo.sendParentChatMessage(
                                                thr,
                                                selectedChild.schoolId.ifBlank { session.schoolId },
                                                session.displayName,
                                                textToSend
                                            )
                                                .onSuccess { loadChildDetails(selectedChild) }
                                                .onFailure {
                                                    chatDraft = textToSend
                                                    snackbarHostState.showSnackbar(it.message ?: "Gagal mengirim pesan.")
                                                }
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Kirim pesan",
                                        tint = if (chatDraft.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .widthIn(max = 900.dp)
                        .fillMaxSize()
                ) {
                    // Header
                    item {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(175.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color(0xFF006629),
                                            0.6f to MaterialTheme.colorScheme.primary,
                                            1.0f to EmeraldBright.copy(alpha = 0.35f)
                                        )
                                    )
                            )
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusPill("WALI MURID", StarPillText, StarPillBg)
                                            if (session.schoolCode.isNotBlank()) {
                                                StatusPill(session.schoolCode, Color(0xFF065F46), Color(0xFFD1FAE5))
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Halo, ${session.displayName.ifBlank { "Orang Tua" }}",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = session.schoolName.ifBlank { "Portal Orang Tua & Sekolah" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFD1FAE5)
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        IconButton(onClick = { scope.launch { reloadAll() } }) {
                                            Icon(Icons.Filled.Refresh, contentDescription = "Muat ulang", tint = Color.White)
                                        }
                                        IconButton(
                                            onClick = { showChangePasswordSheet = true },
                                            modifier = Modifier.testTag("parent_header_change_pw_btn")
                                        ) {
                                            Icon(Icons.Filled.Key, contentDescription = "Ganti kata sandi", tint = Color.White)
                                        }
                                        IconButton(onClick = { showSignOutDialog = true }) {
                                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Keluar", tint = Color.White)
                                        }
                                    }
                                }

                                if (children.size > 1) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(children, key = { "child_pill_${it.id}" }) { child ->
                                            FilterChip(
                                                selected = child.id == selectedChild?.id,
                                                onClick = {
                                                    selectedChildId = child.id
                                                    scope.launch { loadChildDetails(child) }
                                                },
                                                label = { Text("${child.name} (${child.className})") }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    if (selectedChild == null && !isLoading) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Filled.ChildCare,
                                title = "Belum Ada Anak Tertaut",
                                message = "Mohon hubungi Admin Sekolah untuk menautkan akun Orang Tua Anda ke data siswa.",
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    } else if (selectedChild != null) {
                        when (activeTab) {
                            ParentTab.HOME -> {
                                item {
                                    val st = AttendanceStatus.fromRaw(selectedChild.attendanceToday)
                                    val (stFg, stBg) = attendanceColors(st)
                                    val avg = if (gradesList.isNotEmpty()) String.format("%.1f", gradesList.map { it.score.toDouble() }.average()) else "-"
                                    val pendingNotes = unreadLiaisonNotes.size

                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    ) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                                            ParentNotificationPermissionCard(
                                                onRequestPermission = {
                                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                }
                                            )
                                        }

                                        ParentPickupHomeBanner(
                                            child = selectedChild,
                                            activeCall = activePickupCall,
                                            response = activePickupResponse,
                                            rules = parentAttendanceRules,
                                            onOpenDialog = { showPickupAlertDialog = true }
                                        )

                                        if (pendingNotes > 0) {
                                            Card(
                                                shape = RoundedCornerShape(18.dp),
                                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF4F6)),
                                                border = BorderStroke(1.2.dp, Color(0xFFFECDD3)),
                                                onClick = {
                                                    dismissedPopupNoteIds = emptySet()
                                                    showLiaisonPopup = true
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("parent_unread_liaison_banner")
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                                ) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = Color(0xFFFFE4E6),
                                                        modifier = Modifier.size(42.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                Icons.Filled.NotificationsActive,
                                                                contentDescription = null,
                                                                tint = Color(0xFFE11D48)
                                                            )
                                                        }
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "$pendingNotes Catatan Buku Penghubung Baru",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFF9F1239)
                                                        )
                                                        Text(
                                                            text = "Ketuk untuk membaca, mencentang perlengkapan & membalas guru",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = Color(0xFFBE123C)
                                                        )
                                                    }
                                                    StatusPill("Buka", Color(0xFFBE123C), Color(0xFFFFE4E6))
                                                }
                                            }
                                        }

                                        // Child Hero Card (tap to view rich student biodata & history)
                                        Card(
                                            shape = RoundedCornerShape(22.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                                            onClick = { showChildDetailSheet = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("parent_child_profile_card")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier.padding(16.dp)
                                            ) {
                                                StudentAvatar(
                                                    name = selectedChild.name,
                                                    photoUrl = com.example.data.model.StudentBiodataHelper.buildStudentPhotoUrl(selectedChild, thumb = "200x200")
                                                )
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(selectedChild.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                    val jenjangTag = selectedChild.jenjang.takeIf { it.isNotBlank() }?.let { "$it • " }.orEmpty()
                                                    val idTag = selectedChild.nisn.takeIf { it.isNotBlank() }?.let { "NISN $it" } ?: "NIS ${selectedChild.nis}"
                                                    Text(
                                                        text = "$jenjangTag${selectedChild.className} • $idTag",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = "Ketuk untuk profil & biodata lengkap",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                StatusPill(st.label, stFg, stBg)
                                            }
                                        }

                                        // Quick Action Row: Digital Student ID Card (Barcode NIK & School Logo)
                                        Card(
                                            shape = RoundedCornerShape(18.dp),
                                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F9FF)),
                                            border = BorderStroke(1.2.dp, Color(0xFFBAE6FD)),
                                            onClick = { showDigitalCardSheet = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("parent_open_digital_card_btn")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color(0xFFE0F2FE),
                                                    modifier = Modifier.size(42.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            Icons.Filled.Badge,
                                                            contentDescription = null,
                                                            tint = Color(0xFF0369A1)
                                                        )
                                                    }
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Kartu Siswa Digital (Barcode NIK)",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFF0C4A6E)
                                                    )
                                                    Text(
                                                        text = "Tampilkan kartu resmi, scan absensi/jemput, atau simpan PDF",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = Color(0xFF0369A1)
                                                    )
                                                }
                                                StatusPill("Buka Kartu", Color(0xFF0369A1), Color.White)
                                            }
                                        }

                                        if (billingSummary.unpaidInvoicesCount > 0 || billingSummary.pendingVerifyCount > 0) {
                                            Card(
                                                shape = RoundedCornerShape(18.dp),
                                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                                                border = BorderStroke(1.2.dp, Color(0xFFFDE68A)),
                                                onClick = {
                                                    financeSubTab = 0
                                                    activeTab = ParentTab.SAVINGS_LIAISON
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("parent_unpaid_billing_banner")
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                                ) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = Color(0xFFFEF3C7),
                                                        modifier = Modifier.size(42.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = Color(0xFFB45309))
                                                        }
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = if (billingSummary.unpaidInvoicesCount > 0) {
                                                                "${billingSummary.unpaidInvoicesCount} Tagihan & SPP Belum Lunas"
                                                            } else {
                                                                "${billingSummary.pendingVerifyCount} Pembayaran Menunggu Verifikasi"
                                                            },
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFF78350F)
                                                        )
                                                        Text(
                                                            text = "Total sisa ${formatRupiah(billingSummary.totalUnpaidRemaining)} • Ketuk untuk bayar / lihat kuitansi",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = Color(0xFF92400E)
                                                        )
                                                    }
                                                    StatusPill("Bayar", Color(0xFF78350F), Color(0xFFFEF3C7))
                                                }
                                            }
                                        }

                                        // Summary Tiles
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                            ParentStatCard(
                                                title = "Tagihan & SPP",
                                                value = formatRupiah(billingSummary.totalUnpaidRemaining),
                                                subtitle = if (billingSummary.unpaidInvoicesCount > 0) "${billingSummary.unpaidInvoicesCount} belum lunas" else "semua lunas",
                                                accent = if (billingSummary.unpaidInvoicesCount > 0) StatusAlpha else Color(0xFF047857),
                                                bg = if (billingSummary.unpaidInvoicesCount > 0) StatusAlphaBg else Color(0xFFECFDF5),
                                                onClick = { financeSubTab = 0; activeTab = ParentTab.SAVINGS_LIAISON },
                                                modifier = Modifier.weight(1f)
                                            )
                                            ParentStatCard(
                                                title = "Tabungan Anak",
                                                value = formatRupiah(selectedChild.savingsBalance),
                                                subtitle = "${savingsList.size} mutasi",
                                                accent = Color(0xFF0369A1),
                                                bg = Color(0xFFE0F2FE),
                                                onClick = { financeSubTab = 1; activeTab = ParentTab.SAVINGS_LIAISON },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                            ParentStatCard(
                                                title = "Rata-Rata Nilai",
                                                value = avg,
                                                subtitle = "${gradesList.size} nilai tercatat",
                                                accent = Color(0xFF1D4ED8),
                                                bg = Color(0xFFEFF6FF),
                                                onClick = { academicFilter = 1; activeTab = ParentTab.ACADEMICS },
                                                modifier = Modifier.weight(1f)
                                            )
                                            ParentStatCard(
                                                title = "Buku Penghubung",
                                                value = "$pendingNotes",
                                                subtitle = if (pendingNotes > 0) "menunggu konfirmasi" else "semua terbaca",
                                                accent = StatusSakit,
                                                bg = StatusSakitBg,
                                                onClick = { financeSubTab = 1; activeTab = ParentTab.SAVINGS_LIAISON },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        Card(
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                                            border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                                            onClick = { showLeaveRequestSheet = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("parent_submit_leave_card")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Ajukan Surat Izin / Sakit",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFF78350F)
                                                    )
                                                    Text(
                                                        text = "Kirim pemberitahuan absen langsung ke Wali Kelas",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = Color(0xFF92400E)
                                                    )
                                                }
                                                StatusPill("Kirim Surat", Color(0xFF78350F), Color(0xFFFEF3C7))
                                            }
                                        }

                                        Card(
                                            shape = RoundedCornerShape(18.dp),
                                            colors = CardDefaults.cardColors(containerColor = Color(0xFFECFDF5)),
                                            border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                                            onClick = { showNewsGalleryHub = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("parent_open_news_gallery_card")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color.White,
                                                    shadowElevation = 2.dp,
                                                    modifier = Modifier.size(44.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Image(
                                                            painter = painterResource(id = R.drawable.img_menu_berita_1796841774470),
                                                            contentDescription = "Berita & Galeri Sekolah",
                                                            contentScale = ContentScale.Fit,
                                                            modifier = Modifier.size(36.dp)
                                                        )
                                                    }
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Berita, Album Foto & Mading Sekolah",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFF065F46)
                                                    )
                                                    Text(
                                                        text = "Lihat dokumentasi kegiatan, papan prestasi, karya siswa & buletin",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = Color(0xFF047857)
                                                    )
                                                }
                                                StatusPill("Buka Galeri", Color(0xFF047857), Color(0xFFD1FAE5))
                                            }
                                        }

                                        if (!todayHolidayName.isNullOrBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = StatusAlphaBg,
                                                border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.25f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier.padding(12.dp)
                                                ) {
                                                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = StatusAlpha)
                                                    Text(
                                                        text = "Hari Ini: $todayHolidayName",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = StatusAlpha
                                                    )
                                                }
                                            }
                                        }

                                        if (banners.isNotEmpty()) {
                                            Text("Pengumuman Sekolah", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            banners.forEach { b ->
                                                Card(
                                                    shape = RoundedCornerShape(16.dp),
                                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(14.dp)) {
                                                        StatusPill(b.badge, StatusHadir, StatusHadirBg)
                                                        Text(b.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                        if (b.subtitle.isNotBlank()) {
                                                            Text(b.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        val sortedCalendar = remember(calendarNotes, todayInfo.second) {
                                            val upcoming = calendarNotes.filter { it.dateKey >= todayInfo.second }
                                            if (upcoming.isNotEmpty()) upcoming else calendarNotes
                                        }
                                        if (calendarNotes.isNotEmpty()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = "Kalender Akademik & Agenda",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                OutlinedButton(
                                                    onClick = { showAllCalendarSheet = true },
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("parent_view_all_calendar_btn")
                                                ) {
                                                    Text("Lihat Semua (${calendarNotes.size})")
                                                }
                                            }
                                            sortedCalendar.take(5).forEach { note ->
                                                ParentCalendarNoteCard(
                                                    note = note,
                                                    childTeacherId = selectedChild.userId
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            ParentTab.ACADEMICS -> {
                                item {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    ) {
                                        FilterChip(
                                            selected = academicFilter == 0,
                                            onClick = { academicFilter = 0 },
                                            label = { Text("Riwayat Absensi (${attendanceList.size})") }
                                        )
                                        FilterChip(
                                            selected = academicFilter == 1,
                                            onClick = { academicFilter = 1 },
                                            label = { Text("Nilai Siswa (${gradesList.size})") }
                                        )
                                    }
                                }

                                if (academicFilter == 0) {
                                    item {
                                        OutlinedButton(
                                            onClick = { showLeaveRequestSheet = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp)
                                                .heightIn(min = 48.dp)
                                                .testTag("parent_academics_leave_btn")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Ajukan Surat Izin / Sakit Hari Ini")
                                        }
                                    }
                                    if (attendanceList.isEmpty()) {
                                        item {
                                            EmptyStatePanel(
                                                icon = Icons.AutoMirrored.Filled.FactCheck,
                                                title = "Belum Ada Riwayat Absensi",
                                                message = "Catatan kehadiran harian akan muncul otomatis setelah guru mengisi presensi.",
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )
                                        }
                                    } else {
                                        items(attendanceList, key = { "p_att_${it.id}" }) { att ->
                                            val st = AttendanceStatus.fromRaw(att.status)
                                            val (fg, bg) = attendanceColors(st)
                                            Card(
                                                shape = RoundedCornerShape(16.dp),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    modifier = Modifier.padding(14.dp)
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(att.dateKey, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                        att.note?.let {
                                                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                    }
                                                    StatusPill(st.label, fg, bg)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    if (gradesList.isEmpty()) {
                                        item {
                                            EmptyStatePanel(
                                                icon = Icons.Filled.Star,
                                                title = "Belum Ada Nilai",
                                                message = "Nilai ulangan harian dan tugas akan tampil otomatis di sini.",
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )
                                        }
                                    } else {
                                        items(gradesList, key = { "p_gr_${it.id}" }) { gr ->
                                            val subjectKkm = SchoolSubjectsStore.resolveKkm(schoolSubjects, gr.subject)
                                            val isPassing = gr.score >= subjectKkm
                                            val scoreColor = if (isPassing) StatusHadir else StatusAlpha
                                            val scoreBg = if (isPassing) StatusHadirBg else StatusAlphaBg
                                            Card(
                                                shape = RoundedCornerShape(16.dp),
                                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(14.dp)
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            StatusPill(gr.subject, StatusIzin, StatusIzinBg)
                                                            StatusPill(
                                                                text = if (isPassing) "Tuntas (KKM $subjectKkm)" else "Perlu Bimbingan ($subjectKkm)",
                                                                textColor = scoreColor,
                                                                backgroundColor = scoreBg
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text(gr.assessmentTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                        gr.notes?.let {
                                                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                    }
                                                    Text(
                                                        text = "${gr.score}",
                                                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = scoreColor
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            ParentTab.SAVINGS_LIAISON -> {
                                item {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp)
                                    ) {
                                        FilterChip(
                                            selected = financeSubTab == 0,
                                            onClick = { financeSubTab = 0 },
                                            label = {
                                                Text(
                                                    if (billingSummary.unpaidInvoicesCount > 0) {
                                                        "Tagihan & SPP (${billingSummary.unpaidInvoicesCount})"
                                                    } else "Tagihan & SPP"
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("parent_finance_tab_billing")
                                        )
                                        FilterChip(
                                            selected = financeSubTab == 1,
                                            onClick = { financeSubTab = 1 },
                                            label = {
                                                Text(
                                                    if (unreadLiaisonNotes.isNotEmpty()) {
                                                        "Tabungan & Info (${unreadLiaisonNotes.size})"
                                                    } else "Tabungan & Info"
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("parent_finance_tab_savings")
                                        )
                                    }
                                }

                                if (financeSubTab == 0) {
                                    item {
                                        val parentSchool = remember(selectedChild, session) {
                                            SchoolTenant(
                                                id = selectedChild.schoolId.ifBlank { session.schoolId },
                                                schoolCode = selectedChild.schoolCode.ifBlank { session.schoolCode },
                                                name = session.schoolName.ifBlank { "Portal Sekolah" }
                                            )
                                        }
                                        ParentBillingTabContent(
                                            student = selectedChild,
                                            school = parentSchool,
                                            billingConfig = billingConfig,
                                            invoices = billingInvoices,
                                            payments = billingPayments,
                                            onPayInvoice = { inv -> activePayInvoice = inv },
                                            onPreviewImage = { url -> previewImageUrl = url },
                                            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                        )
                                    }
                                } else {
                                item {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    ) {
                                        Card(
                                            shape = RoundedCornerShape(20.dp),
                                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0284C7)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(16.dp)) {
                                                Text("Saldo Tabungan ${selectedChild.name}", style = MaterialTheme.typography.labelMedium, color = Color(0xFFE0F2FE))
                                                Text(
                                                    text = formatRupiah(selectedChild.savingsBalance),
                                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White
                                                )
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Buku Penghubung Guru", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            if (unreadLiaisonNotes.isNotEmpty()) {
                                                StatusPill("${unreadLiaisonNotes.size} belum dibaca", StatusSakit, StatusSakitBg)
                                            }
                                        }
                                    }
                                }

                                item {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        item {
                                            FilterChip(
                                                selected = liaisonFilter == "ALL",
                                                onClick = { liaisonFilter = "ALL" },
                                                label = { Text("Semua (${visibleLiaisonNotes.size})") }
                                            )
                                        }
                                        item {
                                            FilterChip(
                                                selected = liaisonFilter == "UNREAD",
                                                onClick = { liaisonFilter = "UNREAD" },
                                                label = { Text("Belum Dibaca (${unreadLiaisonNotes.size})") }
                                            )
                                        }
                                        items(LiaisonCategory.entries) { cat ->
                                            FilterChip(
                                                selected = liaisonFilter == cat.name,
                                                onClick = { liaisonFilter = cat.name },
                                                label = { Text(cat.label) }
                                            )
                                        }
                                    }
                                }

                                if (filteredParentLiaison.isEmpty()) {
                                    item {
                                        EmptyStatePanel(
                                            icon = Icons.AutoMirrored.Filled.MenuBook,
                                            title = "Belum Ada Catatan Penghubung",
                                            message = "Catatan tugas, prestasi, atau pengingat dari guru akan muncul di sini.",
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                } else {
                                    items(filteredParentLiaison, key = { "p_ln_${it.id}" }) { note ->
                                        ParentLiaisonNoteCard(
                                            note = note,
                                            ackRecord = liaisonAcksByNote[note.id],
                                            replies = liaisonRepliesByNote[note.id].orEmpty(),
                                            onQuickAcknowledge = { checkedItems ->
                                                scope.launch {
                                                    repo.upsertParentLiaisonAck(
                                                        note = note,
                                                        student = selectedChild,
                                                        parentUserId = session.userId,
                                                        parentName = session.displayName,
                                                        acknowledged = true,
                                                        checkedItems = checkedItems,
                                                        quickResponse = "Sudah Dibaca"
                                                    ).onSuccess {
                                                        loadChildDetails(selectedChild)
                                                        snackbarHostState.showSnackbar("Catatan dikonfirmasi telah dibaca.")
                                                    }.onFailure {
                                                        snackbarHostState.showSnackbar(it.message ?: "Gagal mengonfirmasi catatan.")
                                                    }
                                                }
                                            },
                                            onUpdateChecklist = { updatedChecked ->
                                                scope.launch {
                                                    val currentAck = liaisonAcksByNote[note.id]?.acknowledged == true ||
                                                        (note.studentId != "all_class" && note.parentAck)
                                                    repo.upsertParentLiaisonAck(
                                                        note = note,
                                                        student = selectedChild,
                                                        parentUserId = session.userId,
                                                        parentName = session.displayName,
                                                        acknowledged = currentAck,
                                                        checkedItems = updatedChecked,
                                                        quickResponse = liaisonAcksByNote[note.id]?.quickResponse.orEmpty()
                                                    ).onSuccess { saved ->
                                                        liaisonAcksByNote = liaisonAcksByNote + (note.id to saved)
                                                    }
                                                }
                                            },
                                            onOpenDetail = { activeParentLiaisonNoteId = note.id },
                                            onPreviewImage = { url -> previewImageUrl = url }
                                        )
                                    }
                                }

                                if (savingsList.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "Riwayat Mutasi Tabungan",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                    items(savingsList, key = { "p_sav_${it.id}" }) { tx ->
                                        val isDep = tx.txType == SavingsTxType.DEPOSIT.name
                                        Card(
                                            shape = RoundedCornerShape(14.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.padding(12.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(if (isDep) "Setoran Tabungan" else "Penarikan Tabungan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                    Text(tx.note ?: formatTimestampShort(tx.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Text(
                                                    text = (if (isDep) "+" else "-") + formatRupiah(tx.amount),
                                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isDep) StatusHadir else StatusAlpha
                                                )
                                            }
                                        }
                                    }
                                }
                                }
                            }

                            ParentTab.CHAT -> Unit
                        }
                    }
                }
            }
        }
    }

    if (showAllCalendarSheet && selectedChild != null) {
        PortalModalBottomSheet(
            onDismiss = { showAllCalendarSheet = false },
            title = "Kalender Akademik Sekolah (${calendarNotes.size})",
            subtitle = "${selectedChild.name} • ${selectedChild.className}"
        ) {
            if (calendarNotes.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Filled.CalendarMonth,
                    title = "Belum Ada Jadwal Akademik",
                    message = "Jadwal resmi sekolah dan agenda kelas akan tampil otomatis di sini."
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    calendarNotes.forEach { note ->
                        ParentCalendarNoteCard(
                            note = note,
                            childTeacherId = selectedChild.userId
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = { showAllCalendarSheet = false },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Tutup")
            }
        }
    }

    if (showChildDetailSheet && selectedChild != null) {
        StudentDetailSheet(
            student = selectedChild,
            studentGrades = gradesList,
            studentNotes = liaisonList,
            schoolSubjects = schoolSubjects,
            studentSavings = savingsList,
            studentAttendance = attendanceList,
            onDismiss = { showChildDetailSheet = false },
            onOpenChat = { activeTab = ParentTab.CHAT },
            onEditStudent = null,
            onUploadPhoto = null
        )
    }

    if (showLeaveRequestSheet && selectedChild != null) {
        ParentLeaveRequestSheet(
            student = selectedChild,
            defaultDateKey = todayInfo.second,
            onDismiss = { showLeaveRequestSheet = false },
            onSubmit = { statusType, dateKey, reason ->
                scope.launch {
                    repo.submitParentLeaveRequest(
                        student = selectedChild,
                        statusType = statusType,
                        dateKey = dateKey,
                        reason = reason,
                        parentName = session.displayName.ifBlank { selectedChild.parentName }
                    ).onSuccess {
                        showLeaveRequestSheet = false
                        loadChildDetails(selectedChild)
                        snackbarHostState.showSnackbar("Surat ${statusType.label.lowercase()} untuk ${selectedChild.name} berhasil dikirim ke Wali Kelas.")
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.message ?: "Gagal mengirim surat izin.")
                    }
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
                scope.launch { snackbarHostState.showSnackbar("Kata sandi akun berhasil diperbarui!") }
            }
        )
    }

    if (showLiaisonPopup && popupQueueNotes.isNotEmpty() && selectedChild != null && !showNewsGalleryHub) {
        ParentLiaisonPopupDialog(
            studentName = selectedChild.name,
            notes = popupQueueNotes,
            acksByNote = liaisonAcksByNote,
            onDismissAll = {
                dismissedPopupNoteIds = dismissedPopupNoteIds + popupQueueNotes.map { it.id }
                showLiaisonPopup = false
            },
            onConfirmNote = { note, checkedItems, replyMsg ->
                scope.launch {
                    val ackResult = if (replyMsg.isNotBlank()) {
                        repo.sendParentLiaisonReply(
                            note = note,
                            student = selectedChild,
                            parentUserId = session.userId,
                            parentName = session.displayName,
                            message = replyMsg,
                            checkedItems = checkedItems
                        )
                    } else {
                        repo.upsertParentLiaisonAck(
                            note = note,
                            student = selectedChild,
                            parentUserId = session.userId,
                            parentName = session.displayName,
                            acknowledged = true,
                            checkedItems = checkedItems,
                            quickResponse = "Sudah Dibaca"
                        )
                    }
                    ackResult.onSuccess {
                        dismissedPopupNoteIds = dismissedPopupNoteIds + note.id
                        loadChildDetails(selectedChild)
                        if (popupQueueNotes.size <= 1) {
                            showLiaisonPopup = false
                        }
                        snackbarHostState.showSnackbar(
                            if (replyMsg.isNotBlank()) "Konfirmasi & balasan terkirim ke guru." else "Catatan dikonfirmasi telah dibaca."
                        )
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.message ?: "Gagal mengirim konfirmasi.")
                    }
                }
            },
            onPreviewImage = { url -> previewImageUrl = url }
        )
    }

    if (activeParentLiaisonNote != null && selectedChild != null) {
        ParentLiaisonDetailSheet(
            note = activeParentLiaisonNote,
            ackRecord = liaisonAcksByNote[activeParentLiaisonNote.id],
            replies = liaisonRepliesByNote[activeParentLiaisonNote.id].orEmpty(),
            onDismiss = { activeParentLiaisonNoteId = null },
            onAcknowledge = { checkedItems, quickResp ->
                scope.launch {
                    repo.upsertParentLiaisonAck(
                        note = activeParentLiaisonNote,
                        student = selectedChild,
                        parentUserId = session.userId,
                        parentName = session.displayName,
                        acknowledged = true,
                        checkedItems = checkedItems,
                        quickResponse = quickResp
                    ).onSuccess {
                        loadChildDetails(selectedChild)
                        snackbarHostState.showSnackbar("Catatan dikonfirmasi telah dibaca.")
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.message ?: "Gagal mengonfirmasi catatan.")
                    }
                }
            },
            onUpdateChecklist = { updatedChecked ->
                scope.launch {
                    val currentAck = liaisonAcksByNote[activeParentLiaisonNote.id]?.acknowledged == true ||
                        (activeParentLiaisonNote.studentId != "all_class" && activeParentLiaisonNote.parentAck)
                    repo.upsertParentLiaisonAck(
                        note = activeParentLiaisonNote,
                        student = selectedChild,
                        parentUserId = session.userId,
                        parentName = session.displayName,
                        acknowledged = currentAck,
                        checkedItems = updatedChecked,
                        quickResponse = liaisonAcksByNote[activeParentLiaisonNote.id]?.quickResponse.orEmpty()
                    ).onSuccess { saved ->
                        liaisonAcksByNote = liaisonAcksByNote + (activeParentLiaisonNote.id to saved)
                    }
                }
            },
            onSendReply = { message, checkedItems, photoBytes ->
                scope.launch {
                    repo.sendParentLiaisonReply(
                        note = activeParentLiaisonNote,
                        student = selectedChild,
                        parentUserId = session.userId,
                        parentName = session.displayName,
                        message = message,
                        checkedItems = checkedItems,
                        attachmentBytes = photoBytes
                    ).onSuccess {
                        loadChildDetails(selectedChild)
                        snackbarHostState.showSnackbar("Balasan terkirim ke wali kelas.")
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.message ?: "Gagal mengirim balasan.")
                    }
                }
            },
            onPreviewImage = { url -> previewImageUrl = url },
            onShowFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
        )
    }

    if (activePayInvoice != null && selectedChild != null) {
        val targetInv = activePayInvoice!!
        ParentPayBillSheet(
            invoice = targetInv,
            student = selectedChild,
            config = billingConfig,
            isSubmitting = isSubmittingBillingPay,
            onDismiss = { if (!isSubmittingBillingPay) activePayInvoice = null },
            onPreviewImage = { url -> previewImageUrl = url },
            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            onSubmit = { amt, method, payNotes, proof ->
                scope.launch {
                    isSubmittingBillingPay = true
                    repo.submitParentBillingPayment(
                        invoice = targetInv,
                        student = selectedChild,
                        parentUid = session.userId,
                        parentName = session.displayName.ifBlank { selectedChild.parentName },
                        amount = amt,
                        method = method,
                        notes = payNotes,
                        proofBytes = proof
                    ).onSuccess {
                        activePayInvoice = null
                        loadChildDetails(selectedChild)
                        snackbarHostState.showSnackbar("Pembayaran terkirim! Menunggu verifikasi guru/bendahara.")
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.message ?: "Gagal mengirim pembayaran.")
                    }
                    isSubmittingBillingPay = false
                }
            }
        )
    }

    if (!previewImageUrl.isNullOrBlank()) {
        LiaisonImagePreviewDialog(
            imageUrl = previewImageUrl!!,
            onDismiss = { previewImageUrl = null }
        )
    }

    if (showPickupAlertDialog && activePickupCall != null && selectedChild != null) {
        ParentPickupAlertDialog(
            call = activePickupCall,
            child = selectedChild,
            defaultPickerName = session.displayName,
            existingResponse = activePickupResponse,
            isSubmitting = isSubmittingPickupResponse,
            onDismiss = {
                dismissedPickupCallIds = dismissedPickupCallIds + activePickupCall.id
                showPickupAlertDialog = false
            },
            onRespond = { status, etaMins, picker, respNote ->
                scope.launch {
                    isSubmittingPickupResponse = true
                    repo.submitParentPickupResponse(
                        call = activePickupCall,
                        student = selectedChild,
                        parentUid = session.userId,
                        parentName = session.displayName.ifBlank { selectedChild.parentName },
                        pickerName = picker,
                        status = status,
                        etaMinutes = etaMins,
                        note = respNote
                    ).onSuccess { saved ->
                        pickupResponses = (listOf(saved) + pickupResponses.filterNot {
                            it.callId == saved.callId && it.studentId == saved.studentId
                        })
                        showPickupAlertDialog = false
                        snackbarHostState.showSnackbar("Status jemput \"${status.label}\" terkirim ke Wali Kelas.")
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.message ?: "Gagal mengirim konfirmasi jemput.")
                    }
                    isSubmittingPickupResponse = false
                }
            }
        )
    }

    if (showDigitalCardSheet && selectedChild != null) {
        ParentDigitalStudentCardSheet(
            school = resolvedParentSchool,
            student = selectedChild,
            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            onDismiss = { showDigitalCardSheet = false }
        )
    }

    if (showSignOutDialog) {
        PortalModalBottomSheet(
            onDismiss = { showSignOutDialog = false },
            title = "Keluar dari Akun Orang Tua?",
            subtitle = "Anda dapat masuk kembali kapan saja dengan akun yang diberikan Admin Sekolah."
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
private fun ParentCalendarNoteCard(
    note: CalendarNote,
    childTeacherId: String
) {
    val category = CalendarNoteCategory.fromRaw(note.category)
    val palette = calendarCategoryPalette(category)
    val isOfficial = note.isOfficial || (childTeacherId.isNotBlank() && note.userId != childTeacherId)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = palette.cardBg),
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parent_cal_item_${note.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(category.label, palette.badgeText, palette.badgeBg)
                if (isOfficial) {
                    StatusPill("Resmi Sekolah", StarPillText, StarPillBg)
                } else {
                    StatusPill("Agenda Kelas", StatusHadir, StatusHadirBg)
                }
            }
            Text(
                text = note.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A)
            )
            Text(
                text = formatOfficialDateLongId(note.dateKey),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.accent
            )
            if (!note.description.isNullOrBlank()) {
                Text(
                    text = note.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF475569)
                )
            }
        }
    }
}

@Composable
private fun ParentStatCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        onClick = onClick,
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = Color(0xFF334155))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ParentLeaveRequestSheet(
    student: Student,
    defaultDateKey: String,
    onDismiss: () -> Unit,
    onSubmit: (AttendanceStatus, String, String) -> Unit
) {
    var selectedType by remember { mutableStateOf(AttendanceStatus.IZIN) }
    var dateKey by remember { mutableStateOf(defaultDateKey) }
    var reason by remember { mutableStateOf("") }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Surat Izin / Sakit Wali Murid",
        subtitle = "${student.name} • ${student.className}"
    ) {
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
            value = dateKey,
            onValueChange = { dateKey = it.take(10) },
            label = { Text("Tanggal (YYYY-MM-DD)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text("Alasan / Keterangan") },
            placeholder = { Text("Contoh: Demam ringan atau acara keluarga...") },
            maxLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("parent_leave_reason_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("Batal") }
            Button(
                onClick = { onSubmit(selectedType, dateKey, reason) },
                enabled = reason.trim().length >= 4 && dateKey.length == 10,
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 48.dp)
                    .testTag("parent_leave_submit_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Kirim Surat")
            }
        }
    }
}

