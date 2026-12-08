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
import androidx.compose.ui.graphics.Brush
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
    var proposalFilter by remember { mutableStateOf<RegistrationStatus?>(RegistrationStatus.PENDING) }
    var roleFilter by remember { mutableStateOf<String?>(null) }
    var busyRegId by remember { mutableStateOf<String?>(null) }
    var rejectTarget by remember { mutableStateOf<SchoolRegistration?>(null) }
    var approvedCredentials by remember { mutableStateOf<ApprovedSchoolCredentials?>(null) }
    var showCreateBannerSheet by remember { mutableStateOf(false) }
    var showDatabaseSyncSheet by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    suspend fun reloadAll() {
        isLoading = true
        repo.fetchAllSchools().onSuccess { schools = it }
            .onFailure { snackbarHostState.showSnackbar(it.message ?: "Gagal memuat sekolah.") }
        repo.fetchSchoolRegistrations().onSuccess { registrations = it }
        repo.fetchAllProfiles().onSuccess { profiles = it }
        repo.fetchAllInfoBanners().onSuccess { banners = it }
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

    val filteredProposals = remember(registrations, proposalFilter) {
        if (proposalFilter == null) registrations
        else registrations.filter { RegistrationStatus.fromRaw(it.status) == proposalFilter }
    }

    val filteredSchools = remember(schools, schoolQuery) {
        val q = schoolQuery.trim()
        if (q.isEmpty()) schools
        else schools.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.schoolCode.contains(q, ignoreCase = true) ||
                it.city.contains(q, ignoreCase = true)
        }
    }

    val filteredProfiles = remember(profiles, roleFilter) {
        val tenantProfiles = profiles.filterNot {
            PortalRole.fromRawOrNull(it.role) == PortalRole.SUPERADMIN ||
                it.email.equals(PocketBaseClient.SUPERADMIN_EMAIL_ALIAS, ignoreCase = true)
        }
        if (roleFilter == null) tenantProfiles
        else tenantProfiles.filter { it.role.equals(roleFilter, ignoreCase = true) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (activeTab == SuperadminTab.BANNERS) {
                FloatingActionButton(
                    onClick = { showCreateBannerSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("sa_add_banner_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Tambah pengumuman global")
                }
            }
        },
        bottomBar = {
            NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                NavigationBarItem(
                    selected = activeTab == SuperadminTab.SCHOOLS,
                    onClick = { activeTab = SuperadminTab.SCHOOLS },
                    icon = { Icon(Icons.Filled.Apartment, contentDescription = "Sekolah") },
                    label = { Text(SuperadminTab.SCHOOLS.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                NavigationBarItem(
                    selected = activeTab == SuperadminTab.PROPOSALS,
                    onClick = { activeTab = SuperadminTab.PROPOSALS },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (pendingProposalsCount > 0) {
                                    Badge(containerColor = StatusAlpha, contentColor = Color.White) {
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
                    icon = { Icon(Icons.Filled.Campaign, contentDescription = "Pengumuman") },
                    label = { Text(SuperadminTab.BANNERS.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                NavigationBarItem(
                    selected = activeTab == SuperadminTab.ACCOUNTS,
                    onClick = { activeTab = SuperadminTab.ACCOUNTS },
                    icon = { Icon(Icons.Filled.Groups, contentDescription = "Akun") },
                    label = { Text(SuperadminTab.ACCOUNTS.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                NavigationBarItem(
                    selected = activeTab == SuperadminTab.CODEBASE,
                    onClick = { activeTab = SuperadminTab.CODEBASE },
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
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 90.dp),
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
                                .height(190.dp)
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color(0xFF006629),
                                        0.6f to MaterialTheme.colorScheme.primary,
                                        1.0f to EmeraldBright.copy(alpha = 0.35f)
                                    )
                                )
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    StatusPill(
                                        text = "SUPERADMIN NASIONAL",
                                        textColor = StarPillText,
                                        backgroundColor = StarPillBg
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Pusat Multi-Tenant Indonesia",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${session.email} • ${pbClient.baseUrl.removePrefix("https://")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD1FAE5),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(
                                        onClick = { showDatabaseSyncSheet = true },
                                        modifier = Modifier.testTag("sa_header_codebase_btn")
                                    ) {
                                        Icon(Icons.Filled.Code, contentDescription = "Menu Codebase & Sinkron Database", tint = Color.White)
                                    }
                                    IconButton(onClick = { scope.launch { reloadAll() } }) {
                                        Icon(Icons.Filled.Refresh, contentDescription = "Muat ulang", tint = Color.White)
                                    }
                                    IconButton(onClick = { showSignOutDialog = true }) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Keluar", tint = Color.White)
                                    }
                                }
                            }

                            // Summary Strip
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SuperadminMetricChip("Sekolah", "${schools.size}", Modifier.weight(1f))
                                SuperadminMetricChip(
                                    label = "Usulan",
                                    value = "$pendingProposalsCount",
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { activeTab = SuperadminTab.PROPOSALS }
                                )
                                SuperadminMetricChip("Akun", "${profiles.size}", Modifier.weight(1f))
                                SuperadminMetricChip("Siswa", "$totalStudents", Modifier.weight(1f))
                            }
                        }
                    }
                    if (isLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                when (activeTab) {
                    SuperadminTab.SCHOOLS -> {
                        item {
                            OutlinedTextField(
                                value = schoolQuery,
                                onValueChange = { schoolQuery = it },
                                label = { Text("Cari nama sekolah, kode, atau kota...") },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            )
                        }
                        if (filteredSchools.isEmpty() && !isLoading) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.School,
                                    title = "Belum Ada Sekolah Terdaftar",
                                    message = "Admin Sekolah dapat mendaftarkan sekolah langsung dari halaman Login.",
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else {
                            items(filteredSchools, key = { "sa_school_${it.id}" }) { school ->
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
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (school.active) StatusHadirBg else StatusAlphaBg,
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.Apartment,
                                                    contentDescription = null,
                                                    tint = if (school.active) StatusHadir else StatusAlpha
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = school.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Kode: ${school.schoolCode}" +
                                                    (if (school.npsn.isNotBlank()) " • NPSN ${school.npsn}" else ""),
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            if (school.city.isNotBlank() || school.province.isNotBlank()) {
                                                Text(
                                                    text = listOf(school.city, school.province).filter { it.isNotBlank() }.joinToString(", "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = school.active,
                                            onCheckedChange = { checked ->
                                                scope.launch {
                                                    repo.toggleSchoolActive(school.id, checked)
                                                        .onSuccess {
                                                            reloadAll()
                                                            snackbarHostState.showSnackbar(
                                                                if (checked) "${school.name} diaktifkan." else "${school.name} dinonaktifkan."
                                                            )
                                                        }
                                                        .onFailure {
                                                            snackbarHostState.showSnackbar(it.message ?: "Gagal memperbarui status sekolah.")
                                                        }
                                                }
                                            }
                                        )
                                    }
                                }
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
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(
                                        1.dp,
                                        if (statusEnum == RegistrationStatus.PENDING) StatusSakit.copy(alpha = 0.45f)
                                        else MaterialTheme.colorScheme.outlineVariant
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
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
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
                        items(filteredProfiles, key = { "sa_prof_${it.id}" }) { prof ->
                            val roleEnum = PortalRole.fromRaw(prof.role)
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prof.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${roleEnum.label} • ${prof.schoolName} (${prof.schoolCode})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        prof.email?.let {
                                            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    StatusPill(
                                        text = if (prof.active) "Aktif" else "Nonaktif",
                                        textColor = if (prof.active) StatusHadir else StatusAlpha,
                                        backgroundColor = if (prof.active) StatusHadirBg else StatusAlphaBg
                                    )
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
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                                color = StatusHadirBg,
                                                modifier = Modifier.size(44.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Filled.CloudSync, contentDescription = null, tint = StatusHadir)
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
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }

                                        Text(
                                            text = "Masuk menggunakan akun Superuser PocketBase Anda melalui pop-up di bawah untuk membuat atau memperbarui seluruh koleksi tabel multi-tenant secara otomatis.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Button(
                                            onClick = { showDatabaseSyncSheet = true },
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

                                Text(
                                    text = "Skema Tabel Terbundel (${schemaCollections.size} Koleksi)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        items(schemaCollections, key = { "cb_col_${it.first}" }) { (colName, fieldCount) ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                        Icon(Icons.Filled.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = colName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    StatusPill(
                                        text = "$fieldCount field",
                                        textColor = StatusHadir,
                                        backgroundColor = StatusHadirBg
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
}

@Composable
private fun SuperadminMetricChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.94f),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF334155),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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

