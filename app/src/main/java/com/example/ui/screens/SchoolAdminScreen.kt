package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EscalatorWarning
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PortalRole
import com.example.data.model.SchoolInfoBanner
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.model.TeacherProfile
import com.example.data.pocketbase.PocketBaseClient
import com.example.data.pocketbase.PocketBaseSession
import com.example.data.repository.MultiTenantRepository
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.formatRupiah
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

private enum class SchoolAdminTab(val label: String) {
    OVERVIEW("Ringkasan"),
    TEACHERS("Guru"),
    STUDENTS_PARENTS("Siswa & Wali"),
    BANNERS("Info")
}

@Composable
fun SchoolAdminScreen(
    pbClient: PocketBaseClient,
    session: PocketBaseSession,
    onSignedOut: () -> Unit
) {
    val repo = remember(pbClient) { MultiTenantRepository(pbClient) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(SchoolAdminTab.OVERVIEW) }
    var school by remember {
        mutableStateOf(
            SchoolTenant(
                id = session.schoolId,
                ownerId = session.userId,
                schoolCode = session.schoolCode,
                name = session.schoolName.ifBlank { "Sekolah Terdaftar" }
            )
        )
    }
    var profiles by remember { mutableStateOf<List<TeacherProfile>>(emptyList()) }
    var students by remember { mutableStateOf<List<Student>>(emptyList()) }
    var banners by remember { mutableStateOf<List<SchoolInfoBanner>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var studentQuery by remember { mutableStateOf("") }

    var showCreateTeacherSheet by remember { mutableStateOf(false) }
    var showCreateStudentSheet by remember { mutableStateOf(false) }
    var targetStudentForParent by remember { mutableStateOf<Student?>(null) }
    var showCreateBannerSheet by remember { mutableStateOf(false) }
    var showEditSchoolSheet by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val teachers = remember(profiles) {
        profiles.filter { it.role.equals(PortalRole.TEACHER.raw, ignoreCase = true) }
    }
    val parents = remember(profiles) {
        profiles.filter { it.role.equals(PortalRole.PARENT.raw, ignoreCase = true) }
    }
    val filteredStudents = remember(students, studentQuery) {
        val q = studentQuery.trim()
        if (q.isEmpty()) students
        else students.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.nis.contains(q, ignoreCase = true) ||
                it.className.contains(q, ignoreCase = true) ||
                it.parentName.contains(q, ignoreCase = true)
        }
    }

    suspend fun reloadSchoolData() {
        isLoading = true
        repo.fetchSchoolByContext(session.schoolId, session.userId).onSuccess { loaded ->
            if (loaded != null) school = loaded
        }
        val activeSchoolId = school.id.ifBlank { session.schoolId }
        if (activeSchoolId.isNotBlank()) {
            repo.fetchSchoolProfiles(activeSchoolId).onSuccess { profiles = it }
            repo.fetchSchoolStudents(activeSchoolId).onSuccess { students = it }
        }
        repo.fetchAllInfoBanners(school.schoolCode.ifBlank { session.schoolCode })
            .onSuccess { list ->
                banners = list.filter { it.schoolCode.equals(school.schoolCode, ignoreCase = true) }
            }
        isLoading = false
    }

    LaunchedEffect(session.userId) {
        reloadSchoolData()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            when (activeTab) {
                SchoolAdminTab.TEACHERS -> FloatingActionButton(
                    onClick = { showCreateTeacherSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = "Buat akun guru")
                }
                SchoolAdminTab.STUDENTS_PARENTS -> FloatingActionButton(
                    onClick = {
                        if (teachers.isEmpty()) {
                            scope.launch {
                                snackbarHostState.showSnackbar("Buat minimal 1 akun Guru terlebih dahulu.")
                            }
                        } else {
                            showCreateStudentSheet = true
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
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
        },
        bottomBar = {
            NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                NavigationBarItem(
                    selected = activeTab == SchoolAdminTab.OVERVIEW,
                    onClick = { activeTab = SchoolAdminTab.OVERVIEW },
                    icon = { Icon(Icons.Filled.Home, contentDescription = "Ringkasan") },
                    label = { Text("Beranda") }
                )
                NavigationBarItem(
                    selected = activeTab == SchoolAdminTab.TEACHERS,
                    onClick = { activeTab = SchoolAdminTab.TEACHERS },
                    icon = { Icon(Icons.Filled.Groups, contentDescription = "Guru") },
                    label = { Text("Guru (${teachers.size})") }
                )
                NavigationBarItem(
                    selected = activeTab == SchoolAdminTab.STUDENTS_PARENTS,
                    onClick = { activeTab = SchoolAdminTab.STUDENTS_PARENTS },
                    icon = { Icon(Icons.Filled.EscalatorWarning, contentDescription = "Siswa & Wali") },
                    label = { Text("Siswa/Wali") }
                )
                NavigationBarItem(
                    selected = activeTab == SchoolAdminTab.BANNERS,
                    onClick = { activeTab = SchoolAdminTab.BANNERS },
                    icon = { Icon(Icons.Filled.Campaign, contentDescription = "Info Sekolah") },
                    label = { Text("Info (${banners.size})") }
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
                contentPadding = PaddingValues(bottom = 96.dp),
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
                                .height(195.dp)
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
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill("ADMIN SEKOLAH", StarPillText, StarPillBg)
                                        StatusPill(school.schoolCode.ifBlank { session.schoolCode }, Color(0xFF065F46), Color(0xFFD1FAE5))
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = school.name.ifBlank { "Portal Sekolah" },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Admin: ${session.displayName} • ${session.email}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD1FAE5),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(onClick = { scope.launch { reloadSchoolData() } }) {
                                        Icon(Icons.Filled.Refresh, contentDescription = "Muat ulang", tint = Color.White)
                                    }
                                    IconButton(onClick = { showSignOutDialog = true }) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Keluar", tint = Color.White)
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                SchoolMetricPill("Guru", "${teachers.size}", Modifier.weight(1f))
                                SchoolMetricPill("Siswa", "${students.size}", Modifier.weight(1f))
                                SchoolMetricPill("Wali Murid", "${parents.size}", Modifier.weight(1f))
                                SchoolMetricPill(
                                    "Tertaut",
                                    "${students.count { it.parentUserId.isNotBlank() }}",
                                    Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    if (isLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                when (activeTab) {
                    SchoolAdminTab.OVERVIEW -> {
                        item {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                Text(
                                    text = "Aksi Pengelolaan Sekolah",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { showCreateTeacherSheet = true },
                                        modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                                    ) {
                                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("+ Akun Guru")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (teachers.isEmpty()) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Buat minimal 1 akun Guru terlebih dahulu.")
                                                }
                                            } else {
                                                showCreateStudentSheet = true
                                            }
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("+ Data Siswa")
                                    }
                                }

                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                            Text("Identitas Sekolah", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            IconButton(onClick = { showEditSchoolSheet = true }) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Ubah info sekolah")
                                            }
                                        }
                                        AdminInfoRow("Nama Sekolah", school.name)
                                        AdminInfoRow("Kode Multi-Tenant", school.schoolCode)
                                        AdminInfoRow("NPSN", school.npsn.ifBlank { "-" })
                                        AdminInfoRow(
                                            "Wilayah",
                                            listOf(school.city, school.province).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "-" }
                                        )
                                        AdminInfoRow(
                                            "Total Tabungan Siswa",
                                            formatRupiah(students.sumOf { it.savingsBalance })
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = StatusHadirBg.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = "Panduan Cepat Admin Sekolah",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusHadir
                                        )
                                        Text(
                                            text = "1. Buat akun Guru (Wali Kelas) di tab Guru.\n2. Tambahkan data siswa (atau guru menambahkannya sendiri di Halaman Guru).\n3. Buka tab Siswa & Wali untuk membuatkan akun Orang Tua & menautkannya langsung ke siswa agar wali murid bisa login memantau anaknya.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SchoolAdminTab.TEACHERS -> {
                        if (teachers.isEmpty() && !isLoading) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.Groups,
                                    title = "Belum Ada Akun Guru",
                                    message = "Buatkan akun Guru agar wali kelas dapat login dan mengelola absensi, nilai, tabungan, serta chat wali murid.",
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        StudentAvatar(name = teacher.displayName)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(teacher.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = "Wali ${teacher.className} • ${students.count { it.userId == teacher.userId }} siswa",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            teacher.email?.let {
                                                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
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
                                }
                            }
                        }
                    }

                    SchoolAdminTab.STUDENTS_PARENTS -> {
                        item {
                            OutlinedTextField(
                                value = studentQuery,
                                onValueChange = { studentQuery = it },
                                label = { Text("Cari nama siswa, NIS, kelas, atau nama wali...") },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            )
                        }
                        if (filteredStudents.isEmpty() && !isLoading) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.School,
                                    title = "Belum Ada Siswa di Sekolah Ini",
                                    message = "Tambahkan siswa lewat tombol + atau biarkan Guru menambahkan siswa dari akunnya, lalu buatkan akun Orang Tua dari sini.",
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
                                            StudentAvatar(name = student.name)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(student.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text(
                                                    text = "${student.className} • NIS ${student.nis}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "Wali: ${student.parentName}",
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

                                        if (!hasParentAccount) {
                                            Button(
                                                onClick = { targetStudentForParent = student },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Buatkan Akun Orang Tua")
                                            }
                                        } else {
                                            val linkedParent = parents.firstOrNull { it.userId == student.parentUserId }
                                            if (linkedParent?.email != null) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusHadir, modifier = Modifier.size(16.dp))
                                                    Text(
                                                        text = "Login Wali: ${linkedParent.email}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = StatusHadir
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SchoolAdminTab.BANNERS -> {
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

    if (showCreateTeacherSheet) {
        CreateTeacherAccountSheet(
            onDismiss = { showCreateTeacherSheet = false },
            onConfirm = { name, email, password, className ->
                scope.launch {
                    repo.createTeacherBySchoolAdmin(session.userId, school, name, email, password, className)
                        .onSuccess {
                            showCreateTeacherSheet = false
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Akun guru $name ($email) berhasil dibuat.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal membuat akun guru.")
                        }
                }
            }
        )
    }

    if (showCreateStudentSheet) {
        AdminAddStudentSheet(
            teachers = teachers,
            onDismiss = { showCreateStudentSheet = false },
            onConfirm = { teacher, name, nis, className, parentName, savings ->
                scope.launch {
                    repo.createStudentBySchoolAdmin(school, teacher.userId, name, nis, className, parentName, savings)
                        .onSuccess {
                            showCreateStudentSheet = false
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Siswa $name ditambahkan.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal menambahkan siswa.")
                        }
                }
            }
        )
    }

    targetStudentForParent?.let { student ->
        CreateParentForStudentSheet(
            student = student,
            existingParents = parents,
            onDismiss = { targetStudentForParent = null },
            onCreateNew = { parentName, email, password ->
                scope.launch {
                    repo.createParentAccountAndLinkStudent(session.userId, school, parentName, email, password, student)
                        .onSuccess {
                            targetStudentForParent = null
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Akun wali murid $parentName dibuat & ditautkan ke ${student.name}.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal membuat akun orang tua.")
                        }
                }
            },
            onLinkExisting = { existingParent ->
                scope.launch {
                    repo.linkExistingParentToStudent(student.id, existingParent)
                        .onSuccess {
                            targetStudentForParent = null
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("${student.name} ditautkan ke ${existingParent.displayName}.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal menautkan akun wali.")
                        }
                }
            }
        )
    }

    if (showCreateBannerSheet) {
        CreateBannerSheet(
            defaultSchoolCode = school.schoolCode,
            allowGlobalTarget = false,
            onDismiss = { showCreateBannerSheet = false },
            onConfirm = { _, badge, title, subtitle, dateLabel, theme ->
                scope.launch {
                    repo.createInfoBanner(school.schoolCode, badge, title, subtitle, dateLabel, theme)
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
        EditSchoolDetailsSheet(
            school = school,
            onDismiss = { showEditSchoolSheet = false },
            onConfirm = { name, npsn, city, province ->
                scope.launch {
                    repo.updateSchoolDetails(school.id, name, npsn, city, province)
                        .onSuccess {
                            showEditSchoolSheet = false
                            reloadSchoolData()
                            snackbarHostState.showSnackbar("Profil sekolah diperbarui.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar(it.message ?: "Gagal memperbarui profil sekolah.")
                        }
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
private fun SchoolMetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(14.dp), color = Color.White.copy(alpha = 0.94f), modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF334155), maxLines = 1)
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

@Composable
private fun CreateTeacherAccountSheet(
    onDismiss: () -> Unit,
    onConfirm: (name: String, email: String, password: String, className: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var className by remember { mutableStateOf("Kelas 5A") }
    var showPwd by remember { mutableStateOf(false) }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Buat Akun Guru Baru",
        subtitle = "Guru dapat langsung login dengan email & kata sandi ini"
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Lengkap & Gelar Guru") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = className,
            onValueChange = { className = it },
            label = { Text("Kelas Binaan") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Login Guru") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Kata Sandi Awal (min. 8 karakter)") },
            trailingIcon = {
                IconButton(onClick = { showPwd = !showPwd }) {
                    Icon(if (showPwd) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = null)
                }
            },
            visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Batal") }
            Button(
                onClick = { onConfirm(name, email, password, className) },
                enabled = name.isNotBlank() && className.isNotBlank() && email.contains("@") && password.length >= 8,
                modifier = Modifier.weight(1.3f).heightIn(min = 48.dp)
            ) { Text("Buat Akun Guru") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminAddStudentSheet(
    teachers: List<TeacherProfile>,
    onDismiss: () -> Unit,
    onConfirm: (teacher: TeacherProfile, name: String, nis: String, className: String, parentName: String, savings: Long) -> Unit
) {
    val initialTeacher = teachers.firstOrNull() ?: return
    var selectedTeacher by remember { mutableStateOf(initialTeacher) }
    var expanded by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var nis by remember { mutableStateOf("") }
    var className by remember { mutableStateOf(initialTeacher.className) }
    var parentName by remember { mutableStateOf("") }
    var savingsText by remember { mutableStateOf("0") }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Tambah Data Siswa",
        subtitle = "Tentukan wali kelas dan data siswa"
    ) {
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
            OutlinedTextField(
                value = "${selectedTeacher.displayName} (${selectedTeacher.className})",
                onValueChange = {},
                readOnly = true,
                label = { Text("Wali Kelas") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                teachers.forEach { t ->
                    DropdownMenuItem(
                        text = { Text("${t.displayName} (${t.className})") },
                        onClick = {
                            selectedTeacher = t
                            className = t.className
                            expanded = false
                        }
                    )
                }
            }
        }
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Lengkap Siswa") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = nis, onValueChange = { nis = it }, label = { Text("NIS") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = className, onValueChange = { className = it }, label = { Text("Kelas") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = parentName, onValueChange = { parentName = it }, label = { Text("Nama Orang Tua / Wali") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = savingsText,
            onValueChange = { savingsText = it.filter { ch -> ch.isDigit() } },
            label = { Text("Saldo Awal Tabungan (Rp)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Batal") }
            Button(
                onClick = { onConfirm(selectedTeacher, name, nis, className, parentName, savingsText.toLongOrNull() ?: 0L) },
                enabled = name.isNotBlank() && nis.isNotBlank() && className.isNotBlank() && parentName.isNotBlank(),
                modifier = Modifier.weight(1.3f).heightIn(min = 48.dp)
            ) { Text("Simpan Siswa") }
        }
    }
}

@Composable
private fun CreateParentForStudentSheet(
    student: Student,
    existingParents: List<TeacherProfile>,
    onDismiss: () -> Unit,
    onCreateNew: (parentName: String, email: String, password: String) -> Unit,
    onLinkExisting: (TeacherProfile) -> Unit
) {
    var parentName by remember { mutableStateOf(student.parentName) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPwd by remember { mutableStateOf(false) }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Akun Orang Tua / Wali Murid",
        subtitle = "Untuk siswa: ${student.name} (${student.className})"
    ) {
        OutlinedTextField(
            value = parentName,
            onValueChange = { parentName = it },
            label = { Text("Nama Orang Tua / Wali") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Login Orang Tua") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Kata Sandi Awal (min. 8 karakter)") },
            trailingIcon = {
                IconButton(onClick = { showPwd = !showPwd }) {
                    Icon(if (showPwd) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = null)
                }
            },
            visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { onCreateNew(parentName, email, password) },
            enabled = parentName.isNotBlank() && email.contains("@") && password.length >= 8,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text("Buat Akun Baru & Tautkan")
        }

        if (existingParents.isNotEmpty()) {
            Text(
                text = "Atau tautkan ke akun wali yang sudah ada (untuk adik/kakak):",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            existingParents.take(5).forEach { p ->
                OutlinedButton(
                    onClick = { onLinkExisting(p) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                ) {
                    Text("Tautkan ke ${p.displayName} (${p.email ?: ""})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun EditSchoolDetailsSheet(
    school: SchoolTenant,
    onDismiss: () -> Unit,
    onConfirm: (name: String, npsn: String, city: String, province: String) -> Unit
) {
    var name by remember { mutableStateOf(school.name) }
    var npsn by remember { mutableStateOf(school.npsn) }
    var city by remember { mutableStateOf(school.city) }
    var province by remember { mutableStateOf(school.province) }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Edit Profil Sekolah",
        subtitle = "Kode Sekolah: ${school.schoolCode}"
    ) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Sekolah") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = npsn, onValueChange = { npsn = it }, label = { Text("NPSN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("Kota / Kab.") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = province, onValueChange = { province = it }, label = { Text("Provinsi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Batal") }
            Button(
                onClick = { onConfirm(name, npsn, city, province) },
                enabled = name.trim().length >= 3,
                modifier = Modifier.weight(1.3f).heightIn(min = 48.dp)
            ) { Text("Simpan") }
        }
    }
}
