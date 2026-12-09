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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.auth.openWhatsAppWithText
import com.example.data.model.ApprovedSchoolCredentials
import com.example.data.model.BannerThemeStyle
import com.example.data.model.GeneratedAccountCredential
import com.example.data.model.PortalRole
import com.example.data.model.RegistrationStatus
import com.example.data.model.SchoolInfoBanner
import com.example.data.model.SchoolRegistration
import com.example.data.model.SchoolTenant
import com.example.data.model.TeacherProfile
import com.example.data.pocketbase.PocketBaseClient
import com.example.data.pocketbase.PocketBaseSchemaSyncService
import com.example.data.pocketbase.PocketBaseSession
import com.example.data.repository.MultiTenantRepository
import com.example.ui.components.DatabaseSyncBottomSheet
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg
import com.example.update.AppVersionControlSheet
import com.example.update.RemoteAppVersionPolicy
import kotlinx.coroutines.launch

private enum class SuperadminTab(val label: String) {
    SCHOOLS("Sekolah"),
    PROPOSALS("Usulan"),
    BANNERS("Info"),
    ACCOUNTS("Akun"),
    CODEBASE("Codebase")
}

@Composable
fun SuperadminScreen(
    pbClient: PocketBaseClient,
    session: PocketBaseSession,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val repo = remember(pbClient) { MultiTenantRepository(pbClient) }
    val syncService = remember { PocketBaseSchemaSyncService() }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(SuperadminTab.SCHOOLS) }
    var schools by remember { mutableStateOf<List<SchoolTenant>>(emptyList()) }
    var registrations by remember { mutableStateOf<List<SchoolRegistration>>(emptyList()) }
    var profiles by remember { mutableStateOf<List<TeacherProfile>>(emptyList()) }
    var banners by remember { mutableStateOf<List<SchoolInfoBanner>>(emptyList()) }
    var totalStudents by remember { mutableIntStateOf(0) }
    var schemaCollections by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    var schoolQuery by remember { mutableStateOf("") }
    var schoolActiveFilter by remember { mutableStateOf<Boolean?>(null) }
    var accountQuery by remember { mutableStateOf("") }
    var proposalFilter by remember { mutableStateOf<RegistrationStatus?>(RegistrationStatus.PENDING) }
    var roleFilter by remember { mutableStateOf<String?>(null) }
    var busyRegId by remember { mutableStateOf<String?>(null) }
    var rejectTarget by remember { mutableStateOf<SchoolRegistration?>(null) }
    var approvedCredentials by remember { mutableStateOf<ApprovedSchoolCredentials?>(null) }
    var recentCredsBySchoolId by remember { mutableStateOf<Map<String, GeneratedAccountCredential>>(emptyMap()) }
    var recentCredsByUserId by remember { mutableStateOf<Map<String, GeneratedAccountCredential>>(emptyMap()) }
    var controlSchoolTarget by remember { mutableStateOf<SchoolTenant?>(null) }
    var suspendSchoolTarget by remember { mutableStateOf<SchoolTenant?>(null) }
    var deleteSchoolTarget by remember { mutableStateOf<SchoolTenant?>(null) }
    var controlProfileTarget by remember { mutableStateOf<TeacherProfile?>(null) }
    var isSchoolActionBusy by remember { mutableStateOf(false) }
    var isAccountResetBusy by remember { mutableStateOf(false) }
    var showCreateBannerSheet by remember { mutableStateOf(false) }
    var showDatabaseSyncSheet by remember { mutableStateOf(false) }
    var showAppVersionSheet by remember { mutableStateOf(false) }
    var isSavingVersionPolicy by remember { mutableStateOf(false) }
    var appVersionPolicy by remember { mutableStateOf<RemoteAppVersionPolicy?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    suspend fun reloadAll() {
        isLoading = true
        repo.fetchAllSchools().onSuccess { schools = it }
            .onFailure { snackbarHostState.showSnackbar(it.message ?: "Gagal memuat sekolah.") }
        repo.fetchSchoolRegistrations().onSuccess { registrations = it }
        repo.fetchAllProfiles().onSuccess { profiles = it }
        repo.fetchAllInfoBanners().onSuccess { banners = it }
        repo.fetchAppVersionPolicy().onSuccess { appVersionPolicy = it }
        totalStudents = repo.fetchAllStudentsCount()
        isLoading = false
    }

    LaunchedEffect(session.userId) {
        schemaCollections = syncService.loadSchemaCollectionNames(context)
        reloadAll()
    }

    val pendingProposalsCount = remember(registrations) {
        registrations.count { RegistrationStatus.fromRaw(it.status) == RegistrationStatus.PENDING }
    }

    val activeSchoolsCount = remember(schools) { schools.count { it.active } }
    val suspendedSchoolsCount = remember(schools) { schools.count { !it.active } }

    val filteredProposals = remember(registrations, proposalFilter) {
        if (proposalFilter == null) registrations
        else registrations.filter { RegistrationStatus.fromRaw(it.status) == proposalFilter }
    }

    val filteredSchools = remember(schools, schoolQuery, schoolActiveFilter) {
        val q = schoolQuery.trim()
        schools.filter { school ->
            val matchesStatus = schoolActiveFilter == null || school.active == schoolActiveFilter
            val matchesQuery = q.isEmpty() ||
                school.name.contains(q, ignoreCase = true) ||
                school.schoolCode.contains(q, ignoreCase = true) ||
                school.city.contains(q, ignoreCase = true)
            matchesStatus && matchesQuery
        }
    }

    val filteredProfiles = remember(profiles, roleFilter, accountQuery) {
        val q = accountQuery.trim()
        val tenantProfiles = profiles.filterNot {
            PortalRole.fromRawOrNull(it.role) == PortalRole.SUPERADMIN ||
                it.email.equals(PocketBaseClient.SUPERADMIN_EMAIL_ALIAS, ignoreCase = true)
        }
        tenantProfiles.filter { prof ->
            val matchesRole = roleFilter == null || prof.role.equals(roleFilter, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                prof.displayName.contains(q, ignoreCase = true) ||
                prof.schoolName.contains(q, ignoreCase = true) ||
                prof.schoolCode.contains(q, ignoreCase = true) ||
                (prof.email?.contains(q, ignoreCase = true) == true)
            matchesRole && matchesQuery
        }
    }

    val navItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = SaMintAccent,
        selectedTextColor = SaMintAccent,
        indicatorColor = SaMintPillBg,
        unselectedIconColor = Color(0xFF64748B),
        unselectedTextColor = Color(0xFF64748B)
    )

    Scaffold(
        containerColor = SuperadminSheetCreamBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (activeTab == SuperadminTab.BANNERS) {
                FloatingActionButton(
                    onClick = { showCreateBannerSheet = true },
                    containerColor = SaMintAccent,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("sa_add_banner_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Tambah pengumuman global")
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = Color.White,
                tonalElevation = 0.dp,
                modifier = Modifier.navigationBarsPadding()
            ) {
                NavigationBarItem(
                    selected = activeTab == SuperadminTab.SCHOOLS,
                    onClick = { activeTab = SuperadminTab.SCHOOLS },
                    colors = navItemColors,
                    icon = { Icon(Icons.Filled.Apartment, contentDescription = "Sekolah") },
                    label = { Text(SuperadminTab.SCHOOLS.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                NavigationBarItem(
                    selected = activeTab == SuperadminTab.PROPOSALS,
                    onClick = { activeTab = SuperadminTab.PROPOSALS },
                    colors = navItemColors,
                    icon = {
                        BadgedBox(
                            badge = {
                                if (pendingProposalsCount > 0) {
                                    Badge(containerColor = SaRoseAccent, contentColor = Color.White) {
                                        Text("$pendingProposalsCount")
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Assignment, contentDescription = "Usulan Sekolah")
                        }
                    },
                    label = { Text(SuperadminTab.PROPOSALS.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("sa_nav_proposals")
                )
                NavigationBarItem(
                    selected = activeTab == SuperadminTab.BANNERS,
                    onClick = { activeTab = SuperadminTab.BANNERS },
                    colors = navItemColors,
                    icon = { Icon(Icons.Filled.Campaign, contentDescription = "Pengumuman") },
                    label = { Text(SuperadminTab.BANNERS.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                NavigationBarItem(
                    selected = activeTab == SuperadminTab.ACCOUNTS,
                    onClick = { activeTab = SuperadminTab.ACCOUNTS },
                    colors = navItemColors,
                    icon = { Icon(Icons.Filled.Groups, contentDescription = "Akun") },
                    label = { Text(SuperadminTab.ACCOUNTS.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                NavigationBarItem(
                    selected = activeTab == SuperadminTab.CODEBASE,
                    onClick = { activeTab = SuperadminTab.CODEBASE },
                    colors = navItemColors,
                    icon = { Icon(Icons.Filled.Code, contentDescription = "Codebase") },
                    label = { Text(SuperadminTab.CODEBASE.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("sa_nav_codebase")
                )
            }
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .background(SuperadminSheetCreamBg)
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 900.dp)
                    .fillMaxSize()
            ) {
                // Curved Emerald-to-Amber Hero Header matching School Admin aesthetic
                item {
                    SuperadminHeroHeader(
                        session = session,
                        serverUrl = pbClient.baseUrl,
                        schoolsCount = schools.size,
                        profilesCount = profiles.size,
                        totalStudents = totalStudents,
                        onOpenCodebase = { showDatabaseSyncSheet = true },
                        onRefresh = { scope.launch { reloadAll() } },
                        onSignOutClick = { showSignOutDialog = true }
                    )
                    if (isLoading) {
                        LinearProgressIndicator(
                            color = SaMintAccent,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                when (activeTab) {
                    SuperadminTab.SCHOOLS -> {
                        item {
                            SuperadminNoticeBanner(
                                schoolsCount = schools.size,
                                suspendedCount = suspendedSchoolsCount,
                                pendingProposalsCount = pendingProposalsCount,
                                onOpenProposals = { activeTab = SuperadminTab.PROPOSALS },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        item {
                            SuperadminSummaryCard(
                                totalSchools = schools.size,
                                activeSchools = activeSchoolsCount,
                                suspendedSchools = suspendedSchoolsCount,
                                pendingProposalsCount = pendingProposalsCount,
                                totalAccounts = profiles.size,
                                totalStudents = totalStudents,
                                onOpenProposals = { activeTab = SuperadminTab.PROPOSALS },
                                onSelectActiveFilter = { schoolActiveFilter = true },
                                onSelectSuspendedFilter = { schoolActiveFilter = false },
                                onOpenAccounts = { activeTab = SuperadminTab.ACCOUNTS },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        item {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            ) {
                                OutlinedTextField(
                                    value = schoolQuery,
                                    onValueChange = { schoolQuery = it },
                                    label = { Text("Cari nama sekolah, kode, atau kota...") },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    listOf(
                                        null to "Semua (${schools.size})",
                                        true to "Aktif ($activeSchoolsCount)",
                                        false to "Disuspend ($suspendedSchoolsCount)"
                                    ).forEach { (statusVal, label) ->
                                        FilterChip(
                                            selected = schoolActiveFilter == statusVal,
                                            onClick = { schoolActiveFilter = statusVal },
                                            label = { Text(label, maxLines = 1) }
                                        )
                                    }
                                }
                            }
                        }
                        if (filteredSchools.isEmpty() && !isLoading) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.School,
                                    title = "Tidak Ada Sekolah Cocok",
                                    message = if (schools.isEmpty()) {
                                        "Admin Sekolah dapat mendaftarkan sekolah langsung dari halaman Login."
                                    } else {
                                        "Ubah kata kunci pencarian atau pilih filter status sekolah lain."
                                    },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else {
                            items(filteredSchools, key = { "sa_school_${it.id}" }) { school ->
                                val adminInfo = remember(school, profiles, registrations) {
                                    MultiTenantRepository.resolveSchoolAdminInfo(school, profiles, registrations)
                                }
                                val schoolProfiles = remember(school.id, profiles) {
                                    profiles.filter { it.schoolId == school.id }
                                }
                                val teacherCount = schoolProfiles.count {
                                    PortalRole.fromRawOrNull(it.role) == PortalRole.TEACHER
                                }
                                val parentCount = schoolProfiles.count {
                                    PortalRole.fromRawOrNull(it.role) == PortalRole.PARENT
                                }
                                val hasCred = recentCredsBySchoolId.containsKey(school.id) ||
                                    (adminInfo.userId.isNotBlank() && recentCredsByUserId.containsKey(adminInfo.userId))

                                SuperadminSchoolControlCard(
                                    school = school,
                                    adminInfo = adminInfo,
                                    teacherCount = teacherCount,
                                    parentCount = parentCount,
                                    hasSessionCredential = hasCred,
                                    onOpenAccountControl = { controlSchoolTarget = school },
                                    onToggleSuspendClick = { suspendSchoolTarget = school },
                                    onDeleteClick = { deleteSchoolTarget = school },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }

                    SuperadminTab.PROPOSALS -> {
                        item {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            ) {
                                listOf(
                                    RegistrationStatus.PENDING to "Menunggu ($pendingProposalsCount)",
                                    RegistrationStatus.APPROVED to "Disetujui",
                                    RegistrationStatus.REJECTED to "Ditolak",
                                    null to "Semua"
                                ).forEach { (statusVal, label) ->
                                    FilterChip(
                                        selected = proposalFilter == statusVal,
                                        onClick = { proposalFilter = statusVal },
                                        label = { Text(label, maxLines = 1) }
                                    )
                                }
                            }
                        }

                        if (filteredProposals.isEmpty() && !isLoading) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.Assignment,
                                    title = "Belum Ada Usulan Sekolah",
                                    message = "Usulan pendaftaran dari Admin Sekolah akan muncul di sini untuk Anda setujui atau tolak.",
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else {
                            items(filteredProposals, key = { "sa_prop_${it.id}" }) { reg ->
                                val statusEnum = RegistrationStatus.fromRaw(reg.status)
                                val isBusyThis = busyRegId == reg.id
                                val (pillText, pillFg, pillBg) = when (statusEnum) {
                                    RegistrationStatus.PENDING -> Triple("Menunggu", StatusSakit, StatusSakitBg)
                                    RegistrationStatus.APPROVED -> Triple("Disetujui", StatusHadir, StatusHadirBg)
                                    RegistrationStatus.REJECTED -> Triple("Ditolak", StatusAlpha, StatusAlphaBg)
                                }
                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    border = BorderStroke(
                                        1.dp,
                                        if (statusEnum == RegistrationStatus.PENDING) SuperadminNoticeBorder.copy(alpha = 0.6f)
                                        else SuperadminCardBorder
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .testTag("sa_proposal_card_${reg.id}")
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
                                                text = reg.regCode.ifBlank { reg.id },
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            StatusPill(text = pillText, textColor = pillFg, backgroundColor = pillBg)
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = reg.schoolName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Kode: ${reg.schoolCode}" +
                                                    (if (reg.npsn.isNotBlank()) " • NPSN ${reg.npsn}" else ""),
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            val loc = listOf(reg.city, reg.province).filter { it.isNotBlank() }.joinToString(", ")
                                            if (loc.isNotBlank()) {
                                                Text(
                                                    text = loc,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                                modifier = Modifier.padding(10.dp)
                                            ) {
                                                Text(
                                                    text = "Admin / Kepsek: ${reg.adminName}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "WhatsApp: ${reg.adminPhone}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "Email Login: ${reg.adminEmail}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }

                                        if (reg.reviewNote.isNotBlank()) {
                                            Text(
                                                text = "Catatan: ${reg.reviewNote}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (statusEnum == RegistrationStatus.REJECTED) StatusAlpha else StatusHadir
                                            )
                                        }

                                        if (statusEnum == RegistrationStatus.PENDING) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                OutlinedButton(
                                                    onClick = { rejectTarget = reg },
                                                    enabled = busyRegId == null,
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAlpha),
                                                    border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.5f)),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("sa_reject_btn_${reg.id}")
                                                ) {
                                                    Icon(Icons.Filled.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Tolak")
                                                }
                                                Button(
                                                    onClick = {
                                                        scope.launch {
                                                            busyRegId = reg.id
                                                            repo.approveSchoolRegistration(session.userId, reg)
                                                                .onSuccess { creds ->
                                                                    val cachedCred = GeneratedAccountCredential(
                                                                        role = PortalRole.SCHOOL_ADMIN,
                                                                        displayName = creds.registration.adminName,
                                                                        email = creds.loginEmail,
                                                                        password = creds.generatedPassword,
                                                                        phone = creds.registration.adminPhone,
                                                                        className = "Admin Sekolah",
                                                                        schoolCode = creds.schoolCode
                                                                    )
                                                                    recentCredsBySchoolId = recentCredsBySchoolId + (creds.schoolId to cachedCred)
                                                                    if (creds.registration.approvedUserId.isNotBlank()) {
                                                                        recentCredsByUserId = recentCredsByUserId + (creds.registration.approvedUserId to cachedCred)
                                                                    }
                                                                    approvedCredentials = creds
                                                                    reloadAll()
                                                                    snackbarHostState.showSnackbar("Akun ${creds.schoolCode} disetujui & dibuat!")
                                                                }
                                                                .onFailure { err ->
                                                                    snackbarHostState.showSnackbar(err.message ?: "Gagal menyetujui pengajuan.")
                                                                }
                                                            busyRegId = null
                                                        }
                                                    },
                                                    enabled = busyRegId == null,
                                                    modifier = Modifier
                                                        .weight(1.3f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("sa_approve_btn_${reg.id}")
                                                ) {
                                                    if (isBusyThis) {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(18.dp),
                                                            strokeWidth = 2.dp,
                                                            color = Color.White
                                                        )
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text("Memproses...")
                                                    } else {
                                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("Setujui")
                                                    }
                                                }
                                            }
                                        } else if (statusEnum == RegistrationStatus.APPROVED) {
                                            OutlinedButton(
                                                onClick = {
                                                    val infoMsg = buildString {
                                                        appendLine("*PORTAL SEKOLAH INDONESIA*")
                                                        appendLine("Pengajuan sekolah *${reg.schoolName}* (${reg.schoolCode}) telah *DISETUJUI*.")
                                                        appendLine("Silakan login menggunakan email: ${reg.adminEmail} dan password yang telah kami kirimkan.")
                                                    }
                                                    val opened = openWhatsAppWithText(context, reg.adminPhone, infoMsg)
                                                    if (!opened) {
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar("WhatsApp tidak ditemukan di perangkat ini.")
                                                        }
                                                    }
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Hubungi WA Admin (${reg.adminPhone})")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SuperadminTab.BANNERS -> {
                        if (banners.isEmpty() && !isLoading) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.Campaign,
                                    title = "Belum Ada Pengumuman",
                                    message = "Ketuk tombol + di kanan bawah untuk menyiarkan pengumuman ke seluruh sekolah atau sekolah tertentu.",
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else {
                            items(banners, key = { "sa_banner_${it.id}" }) { banner ->
                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    border = BorderStroke(1.dp, SuperadminCardBorder),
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
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                StatusPill(banner.badge, StatusHadir, StatusHadirBg)
                                                StatusPill(
                                                    text = banner.schoolCode.ifBlank { "SEMUA SEKOLAH" },
                                                    textColor = StatusIzin,
                                                    backgroundColor = StatusIzinBg
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Switch(
                                                    checked = banner.isActive,
                                                    onCheckedChange = { next ->
                                                        scope.launch {
                                                            repo.toggleBannerActive(banner.id, next)
                                                            reloadAll()
                                                        }
                                                    }
                                                )
                                                IconButton(onClick = {
                                                    scope.launch {
                                                        repo.deleteInfoBanner(banner.id)
                                                        reloadAll()
                                                        snackbarHostState.showSnackbar("Pengumuman dihapus.")
                                                    }
                                                }) {
                                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus", tint = StatusAlpha)
                                                }
                                            }
                                        }
                                        Text(
                                            text = banner.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (banner.subtitle.isNotBlank()) {
                                            Text(
                                                text = banner.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SuperadminTab.ACCOUNTS -> {
                        item {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            ) {
                                OutlinedTextField(
                                    value = accountQuery,
                                    onValueChange = { accountQuery = it },
                                    label = { Text("Cari nama akun, username/email, atau sekolah...") },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    listOf(
                                        null to "Semua",
                                        PortalRole.SCHOOL_ADMIN.raw to "Admin",
                                        PortalRole.TEACHER.raw to "Guru",
                                        PortalRole.PARENT.raw to "Wali"
                                    ).forEach { (roleVal, label) ->
                                        FilterChip(
                                            selected = roleFilter == roleVal,
                                            onClick = { roleFilter = roleVal },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }
                        }
                        if (filteredProfiles.isEmpty() && !isLoading) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.Groups,
                                    title = "Belum Ada Akun Cocok",
                                    message = "Tidak ada akun yang cocok dengan filter atau kata kunci pencarian.",
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else {
                            items(filteredProfiles, key = { "sa_prof_${it.id}" }) { prof ->
                                val roleEnum = PortalRole.fromRaw(prof.role)
                                val hasSessionPwd = recentCredsByUserId.containsKey(prof.userId) ||
                                    (roleEnum == PortalRole.SCHOOL_ADMIN && recentCredsBySchoolId.containsKey(prof.schoolId))
                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    border = BorderStroke(1.dp, SuperadminCardBorder),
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
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = SaMintBg,
                                                modifier = Modifier.size(42.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = SaMintAccent)
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(prof.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text(
                                                    text = "${roleEnum.label} • ${prof.schoolName} (${prof.schoolCode})",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color(0xFF475569)
                                                )
                                                prof.email?.let {
                                                    Text(
                                                        text = it,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                        color = SaMintAccent
                                                    )
                                                }
                                            }
                                            StatusPill(
                                                text = if (prof.active) "Aktif" else "Nonaktif",
                                                textColor = if (prof.active) SaMintAccent else SaRoseAccent,
                                                backgroundColor = if (prof.active) SaMintPillBg else SaRosePillBg
                                            )
                                        }

                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            StatusPill(
                                                text = when {
                                                    hasSessionPwd -> "Sandi Tercatat Sesi Ini"
                                                    prof.mustChangePassword -> "Sandi Awal"
                                                    else -> "Sandi Mandiri"
                                                },
                                                textColor = if (hasSessionPwd) SaMintAccent else SaCreamAccent,
                                                backgroundColor = if (hasSessionPwd) SaMintPillBg else SaCreamPillBg
                                            )
                                            Button(
                                                onClick = { controlProfileTarget = prof },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = SaMintBg,
                                                    contentColor = SaMintAccent
                                                ),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Atur Sandi", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SuperadminTab.CODEBASE -> {
                        item {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    border = BorderStroke(1.dp, SuperadminCardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(16.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = SaMintBg,
                                                modifier = Modifier.size(44.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Filled.CloudSync, contentDescription = null, tint = SaMintAccent)
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Codebase & Sinkronisasi Database",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = pbClient.baseUrl,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                    color = SaMintAccent
                                                )
                                            }
                                        }

                                        Text(
                                            text = "Masuk menggunakan akun Superuser PocketBase Anda melalui pop-up di bawah untuk membuat atau memperbarui seluruh koleksi tabel multi-tenant secara otomatis.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF475569)
                                        )

                                        Button(
                                            onClick = { showDatabaseSyncSheet = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = SaMintAccent),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .testTag("sa_codebase_sync_button")
                                        ) {
                                            Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Buka Pop-Up Login Database & Sinkron")
                                        }
                                    }
                                }

                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    border = BorderStroke(1.dp, SuperadminCardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(16.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = SaMintBg,
                                                modifier = Modifier.size(44.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = SaMintAccent)
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Kontrol Update & Versi Play Store",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                val policySummary = appVersionPolicy?.let { pol ->
                                                    if (pol.updateEnabled) {
                                                        "Aktif • Min Build ${pol.minVersionCode} • Latest v${pol.latestVersionName.ifBlank { "?" }} (${pol.latestVersionCode})"
                                                    } else {
                                                        "Nonaktif • Semua versi diizinkan masuk"
                                                    }
                                                } ?: "Belum dikonfigurasi (mengikuti Play Store)"
                                                Text(
                                                    text = policySummary,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (appVersionPolicy?.updateEnabled == true) SaMintAccent else Color(0xFF64748B)
                                                )
                                            }
                                        }

                                        Text(
                                            text = "Gabungan Play In-App Update (latar belakang / wajib) dan batas versi server agar pengguna selalu aman tanpa terganggu.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF475569)
                                        )

                                        OutlinedButton(
                                            onClick = { showAppVersionSheet = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("sa_codebase_version_btn")
                                        ) {
                                            Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Atur Kebijakan Update Aplikasi")
                                        }
                                    }
                                }

                                Text(
                                    text = "Skema Tabel Terbundel (${schemaCollections.size} Koleksi)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        items(schemaCollections, key = { "cb_col_${it.first}" }) { (colName, fieldCount) ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, SuperadminCardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Filled.Storage, contentDescription = null, tint = SaMintAccent)
                                        Text(
                                            text = colName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    StatusPill(
                                        text = "$fieldCount field",
                                        textColor = SaMintAccent,
                                        backgroundColor = SaMintPillBg
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateBannerSheet) {
        CreateBannerSheet(
            defaultSchoolCode = "",
            allowGlobalTarget = true,
            onDismiss = { showCreateBannerSheet = false },
            onConfirm = { targetCode, badge, title, subtitle, dateLabel, theme ->
                scope.launch {
                    repo.createInfoBanner(targetCode, badge, title, subtitle, dateLabel, theme)
                        .onSuccess {
                            showCreateBannerSheet = false
                            reloadAll()
                            snackbarHostState.showSnackbar("Pengumuman dipublikasikan.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal menyimpan pengumuman.")
                        }
                }
            }
        )
    }

    if (showDatabaseSyncSheet) {
        DatabaseSyncBottomSheet(
            defaultServerUrl = pbClient.baseUrl,
            onDismiss = { showDatabaseSyncSheet = false },
            onSyncCompleted = { report ->
                scope.launch {
                    reloadAll()
                    val totalSynced = report.createdCollections.size + report.updatedCollections.size
                    snackbarHostState.showSnackbar("$totalSynced koleksi berhasil disinkronkan ke PocketBase!")
                }
            }
        )
    }

    if (showAppVersionSheet) {
        AppVersionControlSheet(
            initialPolicy = appVersionPolicy,
            isBusy = isSavingVersionPolicy,
            onDismiss = { showAppVersionSheet = false },
            onSave = { minVer, latestVer, latestName, notes, storeUrl, enabled ->
                scope.launch {
                    isSavingVersionPolicy = true
                    repo.saveAppVersionPolicy(
                        existingId = appVersionPolicy?.id,
                        minVersionCode = minVer,
                        latestVersionCode = latestVer,
                        latestVersionName = latestName,
                        releaseNotes = notes,
                        playStoreUrl = storeUrl,
                        updateEnabled = enabled
                    ).onSuccess { saved ->
                        appVersionPolicy = saved
                        showAppVersionSheet = false
                        snackbarHostState.showSnackbar("Kebijakan update aplikasi berhasil disimpan.")
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.message ?: "Gagal menyimpan kebijakan update.")
                    }
                    isSavingVersionPolicy = false
                }
            }
        )
    }

    if (showSignOutDialog) {
        PortalModalBottomSheet(
            onDismiss = { showSignOutDialog = false },
            title = "Keluar dari Akun Superadmin?",
            subtitle = "Anda akan kembali ke halaman login Portal Sekolah."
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

    rejectTarget?.let { target ->
        RejectProposalSheet(
            registration = target,
            isBusy = busyRegId == target.id,
            onDismiss = { if (busyRegId == null) rejectTarget = null },
            onConfirm = { reason ->
                scope.launch {
                    busyRegId = target.id
                    repo.rejectSchoolRegistration(target.id, reason)
                        .onSuccess {
                            rejectTarget = null
                            reloadAll()
                            snackbarHostState.showSnackbar("Pengajuan ${target.schoolName} ditolak.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal menolak pengajuan.")
                        }
                    busyRegId = null
                }
            }
        )
    }

    approvedCredentials?.let { creds ->
        ApprovedCredentialsSheet(
            credentials = creds,
            onCopy = {
                val copyText = buildString {
                    appendLine("Akun Admin Sekolah - ${creds.registration.schoolName}")
                    appendLine("Kode Sekolah: ${creds.schoolCode}")
                    appendLine("Username / Email: ${creds.loginEmail}")
                    appendLine("Password: ${creds.generatedPassword}")
                }
                clipboardManager.setText(AnnotatedString(copyText))
                scope.launch { snackbarHostState.showSnackbar("User & password disalin ke papan klip.") }
            },
            onSendWhatsApp = {
                val waMessage = buildString {
                    appendLine("*SELAMAT! PENGAJUAN PORTAL SEKOLAH DISETUJUI*")
                    appendLine("Kode Pengajuan: ${creds.registration.regCode}")
                    appendLine("Sekolah: ${creds.registration.schoolName}")
                    appendLine("Kode Sekolah: ${creds.schoolCode}")
                    appendLine("--------------------------------")
                    appendLine("Gunakan akun berikut untuk login sebagai *Admin Sekolah*:")
                    appendLine("Username / Email: ${creds.loginEmail}")
                    appendLine("Password: ${creds.generatedPassword}")
                    appendLine("--------------------------------")
                    appendLine("Silakan login melalui aplikasi Portal Sekolah, lalu tambahkan akun Guru serta Siswa & Orang Tua.")
                }
                val opened = openWhatsAppWithText(context, creds.registration.adminPhone, waMessage)
                if (!opened) {
                    scope.launch { snackbarHostState.showSnackbar("Tidak dapat membuka WhatsApp. Silakan salin info login.") }
                }
            },
            onDismiss = { approvedCredentials = null }
        )
    }

    controlSchoolTarget?.let { targetSchool ->
        val adminInfo = remember(targetSchool, profiles, registrations) {
            MultiTenantRepository.resolveSchoolAdminInfo(targetSchool, profiles, registrations)
        }
        val cachedCred = recentCredsBySchoolId[targetSchool.id]
            ?: adminInfo.userId.takeIf { it.isNotBlank() }?.let { recentCredsByUserId[it] }

        AccountCredentialControlSheet(
            title = "Akun & Sandi Admin Sekolah",
            subtitle = "${targetSchool.name} (${targetSchool.schoolCode})",
            role = PortalRole.SCHOOL_ADMIN,
            displayName = adminInfo.displayName,
            email = adminInfo.email,
            phone = adminInfo.phone,
            schoolCode = targetSchool.schoolCode,
            mustChangePassword = adminInfo.mustChangePassword,
            sessionCredential = cachedCred,
            isBusy = isAccountResetBusy,
            onResetPassword = { customPwd ->
                scope.launch {
                    isAccountResetBusy = true
                    repo.resetSchoolAdminPasswordBySuperadmin(
                        school = targetSchool,
                        adminProfile = adminInfo.profile,
                        customPassword = customPwd,
                        emailFallback = adminInfo.email,
                        phoneFallback = adminInfo.phone,
                        displayNameFallback = adminInfo.displayName
                    ).onSuccess { newCred ->
                        recentCredsBySchoolId = recentCredsBySchoolId + (targetSchool.id to newCred)
                        if (adminInfo.userId.isNotBlank()) {
                            recentCredsByUserId = recentCredsByUserId + (adminInfo.userId to newCred)
                        }
                        reloadAll()
                        snackbarHostState.showSnackbar("Kata sandi Admin ${targetSchool.name} berhasil diperbarui!")
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.message ?: "Gagal memperbarui kata sandi Admin.")
                    }
                    isAccountResetBusy = false
                }
            },
            onSendEmailReset = {
                scope.launch {
                    isAccountResetBusy = true
                    repo.sendManagedUserPasswordResetEmail(adminInfo.email)
                        .onSuccess {
                            snackbarHostState.showSnackbar("Tautan reset sandi dikirim ke ${adminInfo.email}.")
                        }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(err.message ?: "Gagal mengirim email reset sandi.")
                        }
                    isAccountResetBusy = false
                }
            },
            onCopyCredential = { pwd ->
                val text = buildString {
                    appendLine("Akun Admin Sekolah - ${targetSchool.name}")
                    appendLine("Kode Sekolah: ${targetSchool.schoolCode}")
                    if (adminInfo.email.isNotBlank()) appendLine("Username / Email: ${adminInfo.email}")
                    if (pwd.isNotBlank()) appendLine("Password Baru: $pwd")
                }
                clipboardManager.setText(AnnotatedString(text))
                scope.launch { snackbarHostState.showSnackbar("Info akun disalin ke papan klip.") }
            },
            onSendWhatsApp = { pwd ->
                val waMsg = buildString {
                    appendLine("*INFO AKUN ADMIN PORTAL SEKOLAH*")
                    appendLine("Sekolah: ${targetSchool.name} (${targetSchool.schoolCode})")
                    if (adminInfo.email.isNotBlank()) appendLine("Username / Email: ${adminInfo.email}")
                    if (pwd.isNotBlank()) appendLine("Password Baru: $pwd")
                    appendLine("Silakan login melalui aplikasi Portal Sekolah, lalu segera ganti kata sandi Anda di menu Profil.")
                }
                val opened = openWhatsAppWithText(context, adminInfo.phone, waMsg)
                if (!opened) {
                    scope.launch { snackbarHostState.showSnackbar("WhatsApp tidak ditemukan. Silakan gunakan tombol Salin.") }
                }
            },
            onDismiss = { controlSchoolTarget = null }
        )
    }

    controlProfileTarget?.let { targetProf ->
        val roleEnum = PortalRole.fromRaw(targetProf.role)
        val matchedSchool = schools.firstOrNull { it.id == targetProf.schoolId }
            ?: SchoolTenant(id = targetProf.schoolId, schoolCode = targetProf.schoolCode, name = targetProf.schoolName)
        val cachedCred = recentCredsByUserId[targetProf.userId]
            ?: if (roleEnum == PortalRole.SCHOOL_ADMIN) recentCredsBySchoolId[targetProf.schoolId] else null

        AccountCredentialControlSheet(
            title = "Atur Sandi ${roleEnum.label}",
            subtitle = "${targetProf.schoolName} (${targetProf.schoolCode})",
            role = roleEnum,
            displayName = targetProf.displayName,
            email = targetProf.email.orEmpty(),
            phone = targetProf.phone,
            schoolCode = targetProf.schoolCode,
            mustChangePassword = targetProf.mustChangePassword,
            sessionCredential = cachedCred,
            isBusy = isAccountResetBusy,
            onResetPassword = { customPwd ->
                scope.launch {
                    isAccountResetBusy = true
                    repo.resetManagedUserPassword(
                        school = matchedSchool,
                        targetProfile = targetProf,
                        customPassword = customPwd
                    ).onSuccess { newCred ->
                        if (targetProf.userId.isNotBlank()) {
                            recentCredsByUserId = recentCredsByUserId + (targetProf.userId to newCred)
                        }
                        if (roleEnum == PortalRole.SCHOOL_ADMIN && targetProf.schoolId.isNotBlank()) {
                            recentCredsBySchoolId = recentCredsBySchoolId + (targetProf.schoolId to newCred)
                        }
                        reloadAll()
                        snackbarHostState.showSnackbar("Kata sandi ${targetProf.displayName} berhasil diperbarui!")
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.message ?: "Gagal memperbarui kata sandi akun.")
                    }
                    isAccountResetBusy = false
                }
            },
            onSendEmailReset = {
                val targetEmail = targetProf.email.orEmpty()
                if (targetEmail.isNotBlank()) {
                    scope.launch {
                        isAccountResetBusy = true
                        repo.sendManagedUserPasswordResetEmail(targetEmail)
                            .onSuccess {
                                snackbarHostState.showSnackbar("Tautan reset dikirim ke $targetEmail.")
                            }
                            .onFailure { err ->
                                snackbarHostState.showSnackbar(err.message ?: "Gagal mengirim email reset.")
                            }
                        isAccountResetBusy = false
                    }
                }
            },
            onCopyCredential = { pwd ->
                val text = buildString {
                    appendLine("Akun ${roleEnum.label} - ${targetProf.schoolName}")
                    appendLine("Nama: ${targetProf.displayName}")
                    if (!targetProf.email.isNullOrBlank()) appendLine("Username / Email: ${targetProf.email}")
                    if (pwd.isNotBlank()) appendLine("Password Baru: $pwd")
                }
                clipboardManager.setText(AnnotatedString(text))
                scope.launch { snackbarHostState.showSnackbar("Info akun disalin ke papan klip.") }
            },
            onSendWhatsApp = { pwd ->
                val waMsg = buildString {
                    appendLine("*INFO AKUN PORTAL SEKOLAH*")
                    appendLine("Peran: ${roleEnum.label}")
                    appendLine("Sekolah: ${targetProf.schoolName} (${targetProf.schoolCode})")
                    if (!targetProf.email.isNullOrBlank()) appendLine("Username / Email: ${targetProf.email}")
                    if (pwd.isNotBlank()) appendLine("Password Baru: $pwd")
                    appendLine("Silakan login melalui aplikasi Portal Sekolah.")
                }
                val opened = openWhatsAppWithText(context, targetProf.phone, waMsg)
                if (!opened) {
                    scope.launch { snackbarHostState.showSnackbar("WhatsApp tidak ditemukan. Silakan gunakan tombol Salin.") }
                }
            },
            onDismiss = { controlProfileTarget = null }
        )
    }

    suspendSchoolTarget?.let { targetSchool ->
        ConfirmSuspendSchoolSheet(
            school = targetSchool,
            isBusy = isSchoolActionBusy,
            onDismiss = { if (!isSchoolActionBusy) suspendSchoolTarget = null },
            onConfirm = { nextActive ->
                scope.launch {
                    isSchoolActionBusy = true
                    repo.toggleSchoolActive(targetSchool.id, nextActive)
                        .onSuccess {
                            suspendSchoolTarget = null
                            reloadAll()
                            snackbarHostState.showSnackbar(
                                if (nextActive) "${targetSchool.name} diaktifkan kembali."
                                else "${targetSchool.name} disuspend sementara."
                            )
                        }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(err.message ?: "Gagal memperbarui status sekolah.")
                        }
                    isSchoolActionBusy = false
                }
            }
        )
    }

    deleteSchoolTarget?.let { targetSchool ->
        val schoolProfiles = remember(targetSchool.id, profiles) {
            profiles.filter { it.schoolId == targetSchool.id }
        }
        ConfirmDeleteSchoolSheet(
            school = targetSchool,
            teacherCount = schoolProfiles.count { PortalRole.fromRawOrNull(it.role) == PortalRole.TEACHER },
            parentCount = schoolProfiles.count { PortalRole.fromRawOrNull(it.role) == PortalRole.PARENT },
            isBusy = isSchoolActionBusy,
            onDismiss = { if (!isSchoolActionBusy) deleteSchoolTarget = null },
            onConfirmDelete = {
                scope.launch {
                    isSchoolActionBusy = true
                    repo.deleteSchoolCompletely(targetSchool)
                        .onSuccess { report ->
                            recentCredsBySchoolId = recentCredsBySchoolId - targetSchool.id
                            deleteSchoolTarget = null
                            reloadAll()
                            snackbarHostState.showSnackbar(
                                "${report.schoolName} dihapus permanen (${report.deletedRecordsCount} data dibersihkan)."
                            )
                        }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(err.message ?: "Gagal menghapus sekolah.")
                        }
                    isSchoolActionBusy = false
                }
            }
        )
    }
}

@Composable
fun CreateBannerSheet(
    defaultSchoolCode: String,
    allowGlobalTarget: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (schoolCode: String, badge: String, title: String, subtitle: String, dateLabel: String, theme: String) -> Unit
) {
    var schoolCode by remember { mutableStateOf(defaultSchoolCode) }
    var badge by remember { mutableStateOf(if (allowGlobalTarget) "INFO SUPERADMIN" else "PENGUMUMAN SEKOLAH") }
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var dateLabel by remember { mutableStateOf("Hari Ini") }
    var theme by remember { mutableStateOf(BannerThemeStyle.EMERALD.name) }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Buat Pengumuman Baru",
        subtitle = if (allowGlobalTarget) "Kosongkan Kode Sekolah untuk menyiarkan ke seluruh Indonesia" else "Pengumuman akan tampil di Beranda Guru & Wali Murid sekolah Anda"
    ) {
        if (allowGlobalTarget) {
            OutlinedTextField(
                value = schoolCode,
                onValueChange = { schoolCode = it.uppercase() },
                label = { Text("Kode Sekolah Target (Opsional)") },
                placeholder = { Text("Kosong = Semua Sekolah") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        OutlinedTextField(
            value = badge,
            onValueChange = { badge = it },
            label = { Text("Label Badge") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Judul Pengumuman") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = subtitle,
            onValueChange = { subtitle = it },
            label = { Text("Isi Ringkas Pengumuman") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = dateLabel,
            onValueChange = { dateLabel = it },
            label = { Text("Keterangan Waktu") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            BannerThemeStyle.entries.forEach { st ->
                FilterChip(
                    selected = theme == st.name,
                    onClick = { theme = st.name },
                    label = { Text(st.name.take(3)) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("Batal") }
            Button(
                onClick = { onConfirm(schoolCode, badge, title, subtitle, dateLabel, theme) },
                enabled = title.isNotBlank() && badge.isNotBlank(),
                modifier = Modifier.weight(1.3f).heightIn(min = 48.dp)
            ) { Text("Publikasikan") }
        }
    }
}

@Composable
private fun RejectProposalSheet(
    registration: SchoolRegistration,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (reason: String) -> Unit
) {
    var reason by remember { mutableStateOf("") }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Tolak Pengajuan Sekolah?",
        subtitle = "${registration.schoolName} (${registration.regCode})"
    ) {
        Text(
            text = "Masukkan alasan penolakan agar dapat ditindaklanjuti apabila sekolah mengajukan ulang.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text("Alasan Penolakan (Opsional)") },
            placeholder = { Text("Contoh: Data NPSN belum sesuai atau konfirmasi WA belum diterima") },
            minLines = 2,
            maxLines = 4,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sa_reject_reason_input")
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
            Button(
                onClick = { onConfirm(reason) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = StatusAlpha),
                modifier = Modifier
                    .weight(1.2f)
                    .heightIn(min = 48.dp)
                    .testTag("sa_confirm_reject_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Konfirmasi Tolak")
            }
        }
    }
}

@Composable
private fun ApprovedCredentialsSheet(
    credentials: ApprovedSchoolCredentials,
    onCopy: () -> Unit,
    onSendWhatsApp: () -> Unit,
    onDismiss: () -> Unit
) {
    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Akun Sekolah Berhasil Dibuat",
        subtitle = "Kirim user & password awal ke WhatsApp pendaftar (wajib ganti sandi saat login pertama)"
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = StatusHadirBg,
            border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(Icons.Filled.Key, contentDescription = null, tint = StatusHadir)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = credentials.registration.schoolName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = StatusHadir
                    )
                    Text(
                        text = "Kode Sekolah: ${credentials.schoolCode} • Admin: ${credentials.registration.adminName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Username / Email Login",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = credentials.loginEmail,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Password Buatan Sistem",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = credentials.generatedPassword,
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Text(
            text = "Demi keamanan, password buatan sistem ini hanya ditampilkan sekali saat persetujuan. Segera salin atau kirim langsung ke WhatsApp pendaftar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Button(
            onClick = onSendWhatsApp,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("sa_send_creds_wa_btn")
        ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Kirim Akun ke WA (${credentials.registration.adminPhone})")
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onCopy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("sa_copy_creds_btn")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Salin")
            }
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Tutup")
            }
        }
    }
}

