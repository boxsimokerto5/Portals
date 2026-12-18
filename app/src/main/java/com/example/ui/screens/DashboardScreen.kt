package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AttendanceStatus
import com.example.data.model.BannerThemeStyle
import com.example.data.model.GradeRecord
import com.example.data.model.LiaisonCategory
import com.example.data.model.LiaisonNote
import com.example.data.model.SchoolInfoBanner
import com.example.data.model.Student
import com.example.data.model.TeacherProfile
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HeroServiceCard
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.QuickActionTile
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.attendanceColors
import com.example.ui.components.formatRupiah
import com.example.ui.theme.AmethystContainer
import com.example.ui.theme.AmethystTertiary
import com.example.ui.theme.AubergineInk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LavenderCardBg
import com.example.ui.theme.LavenderCardBorder
import com.example.ui.theme.LavenderContainer
import com.example.ui.theme.LavenderDeep
import com.example.ui.theme.LavenderHighlight
import com.example.ui.theme.LavenderMist
import com.example.ui.theme.LavenderOutlineVariant
import com.example.ui.theme.LavenderRoyal
import com.example.ui.theme.LavenderSoft
import com.example.ui.theme.LavenderSubtitleLight
import com.example.ui.theme.LavenderVivid
import com.example.ui.theme.OrchidContainer
import com.example.ui.theme.OrchidOnContainer
import com.example.ui.theme.OrchidSecondary
import com.example.ui.theme.PeriwinkleAccent
import com.example.ui.theme.PeriwinkleCardBg
import com.example.ui.theme.PeriwinkleCardBorder
import com.example.ui.theme.PeriwinklePillBg
import com.example.ui.theme.PorcelainLavenderBg
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg
import com.example.ui.viewmodel.DashboardSummary
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    isWideScreen: Boolean,
    isAuthenticated: Boolean,
    todayLabel: String,
    profileState: UiState<TeacherProfile?>,
    studentsState: UiState<List<Student>>,
    gradesState: UiState<List<GradeRecord>>,
    liaisonState: UiState<List<LiaisonNote>>,
    summary: DashboardSummary,
    calendarNotesCount: Int,
    infoBanners: List<SchoolInfoBanner>,
    isBusy: Boolean,
    onNavigateAttendance: () -> Unit,
    onNavigateGrades: () -> Unit,
    onNavigateCalendar: () -> Unit,
    onNavigateSavings: () -> Unit,
    onNavigateBilling: () -> Unit = {},
    pendingBillingVerifyCount: Int = 0,
    onNavigateLiaison: () -> Unit,
    onNavigateChat: () -> Unit,
    onNavigateNewsGallery: () -> Unit = {},
    onOpenStudentDetail: (Student) -> Unit,
    onOpenStudentChat: (Student) -> Unit,
    onPopulateStarterClass: () -> Unit,
    onAddStudent: (name: String, nis: String, parentName: String, initialSavings: Long, biodata: com.example.data.model.StudentBiodataInput) -> Unit,
    onUpdateClassInfo: (displayName: String, schoolName: String, className: String) -> Unit,
    onMarkAllPresent: () -> Unit,
    onAddQuickLiaisonNote: (studentId: String, studentName: String, category: LiaisonCategory, title: String, content: String) -> Unit,
    onCloudActionClick: () -> Unit,
    onExitToLogin: () -> Unit,
    unreadNotificationCount: Int = 0,
    onOpenNotifications: () -> Unit = {}
) {
    var showAddStudentDialog by remember { mutableStateOf(false) }
    var showEditClassDialog by remember { mutableStateOf(false) }
    var showClassRecapDialog by remember { mutableStateOf(false) }
    var showMarkAllDialog by remember { mutableStateOf(false) }
    var showQuickNoteDialog by remember { mutableStateOf(false) }
    var showStudentDirectoryDialog by remember { mutableStateOf(false) }
    var selectedBanner by remember { mutableStateOf<SchoolInfoBanner?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val profile = (profileState as? UiState.Success)?.data
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val grades = (gradesState as? UiState.Success)?.data.orEmpty()
    val activeBanners = remember(infoBanners) {
        infoBanners.filter { it.isActive }.sortedBy { it.sortOrder }
    }

    val gradesByStudent = remember(grades) { grades.groupBy { it.studentId } }
    val filteredStudents = remember(students, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) students
        else students.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.parentName.contains(q, ignoreCase = true) ||
                it.nis.contains(q, ignoreCase = true)
        }
    }

    val teacherHeroStart = LavenderDeep
    val teacherHeroMid = LavenderRoyal
    val teacherHeroEnd = LavenderSoft
    val teacherSheetCreamBg = PorcelainLavenderBg
    val teacherWarmAccent = LavenderVivid

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(teacherSheetCreamBg),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Royal-to-Soft Lavender Curved Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                teacherHeroStart,
                                teacherHeroMid,
                                teacherHeroEnd
                            )
                        )
                    )
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    // Top Bar: White Search Pill + Dark Translucent Class Pill + Bell + Circular Action Buttons
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.96f),
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Cari siswa",
                                    tint = teacherHeroMid,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Cari siswa atau wali...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(0xFF64748B),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = Color(0xFF0F172A)
                                        ),
                                        cursorBrush = SolidColor(teacherHeroStart),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("dashboard_search_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Bersihkan pencarian",
                                            tint = Color(0xFF64748B),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Deep Translucent Lavender Class Badge Pill
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = LavenderDeep.copy(alpha = 0.52f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .height(46.dp)
                                .widthIn(max = 108.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showEditClassDialog = true }
                                .testTag("edit_class_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = LavenderHighlight,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = (profile?.className ?: "Kelas 5A").uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Teacher Notification Bell with Unread Badge
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.96f),
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .size(44.dp)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onOpenNotifications)
                                .testTag("teacher_notification_bell_button")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                BadgedBox(
                                    badge = {
                                        if (unreadNotificationCount > 0) {
                                            Badge(
                                                containerColor = com.example.ui.theme.StatusAlpha,
                                                contentColor = Color.White
                                            ) {
                                                Text(
                                                    text = if (unreadNotificationCount > 9) "9+" else "$unreadNotificationCount",
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (unreadNotificationCount > 0) {
                                            Icons.Filled.NotificationsActive
                                        } else {
                                            Icons.Outlined.Notifications
                                        },
                                        contentDescription = if (unreadNotificationCount > 0) {
                                            "Notifikasi guru ($unreadNotificationCount belum dibaca)"
                                        } else {
                                            "Notifikasi guru"
                                        },
                                        tint = if (unreadNotificationCount > 0) teacherWarmAccent else teacherHeroStart,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        if (!isAuthenticated) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.96f),
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .size(44.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable(onClick = onCloudActionClick)
                                    .testTag("cloud_sync_button")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudUpload,
                                        contentDescription = "Sinkron Cloud",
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
                                .size(44.dp)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onExitToLogin)
                                .testTag(if (isAuthenticated) "sign_out_button" else "dashboard_exit_button")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = if (isAuthenticated) "Keluar cloud" else "Keluar ke halaman login",
                                    tint = teacherWarmAccent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    // Teacher Identity Row: Circular Avatar + School / Teacher Name & Date (matching Admin identity row)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 22.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.95f),
                            border = BorderStroke(2.dp, Color.White.copy(alpha = 0.65f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier.size(58.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_portal_hero_1796551896350),
                                contentDescription = "Ilustrasi Portal Sekolah",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Portal Sekolah",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = OrchidSecondary,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.32f))
                                ) {
                                    Text(
                                        text = "GURU",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${profile?.displayName ?: "Ibu Ratna Wijaya"} • ${profile?.schoolName ?: "SDN Nusantara 01"}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = LavenderSubtitleLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = todayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = LavenderHighlight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Overlapping curved cream sheet top edge matching School Admin theme
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = teacherSheetCreamBg,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(22.dp)
                ) {}
            }
        }

        // 2. 3 Soft-Pastel Lavender / Periwinkle / Orchid Hero Feature Cards
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                HeroServiceCard(
                    title = "Kehadiran",
                    badgeText = "${summary.attendancePercent}% Hadir",
                    imageRes = R.drawable.img_menu_absensi,
                    iconBg = LavenderContainer,
                    badgeColor = LavenderDeep,
                    badgeBg = LavenderContainer,
                    cardContainerColor = LavenderCardBg,
                    cardBorderColor = LavenderMist,
                    onClick = onNavigateAttendance,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_card_attendance")
                )
                HeroServiceCard(
                    title = "Nilai Kelas",
                    badgeText = if (summary.totalGrades > 0) "Rata ${String.format("%.1f", summary.averageScore)}" else "Kosong",
                    imageRes = R.drawable.img_menu_nilai,
                    iconBg = PeriwinklePillBg,
                    badgeColor = PeriwinkleAccent,
                    badgeBg = PeriwinklePillBg,
                    cardContainerColor = PeriwinkleCardBg,
                    cardBorderColor = PeriwinkleCardBorder,
                    onClick = onNavigateGrades,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_card_grades")
                )
                HeroServiceCard(
                    title = "Kalender",
                    badgeText = if (calendarNotesCount > 0) "$calendarNotesCount Agenda" else "Hari Ini",
                    imageRes = R.drawable.img_menu_kalender,
                    iconBg = OrchidContainer,
                    badgeColor = OrchidOnContainer,
                    badgeBg = OrchidContainer,
                    cardContainerColor = Color(0xFFFAF5FF),
                    cardBorderColor = LavenderHighlight,
                    onClick = onNavigateCalendar,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_card_calendar")
                )
            }
        }

        // 2. Swipeable 2-Row White Capsule Menu Grid (Gojek-style multi-row horizontal swipe with cute cartoon icons)
        item {
            val menuGridState = rememberLazyGridState()
            val snapFling = rememberSnapFlingBehavior(lazyGridState = menuGridState)

            data class SwipeMenuItem(
                val id: String,
                val label: String,
                @DrawableRes val imageRes: Int,
                val background: Color,
                val badgeCount: Int = 0,
                val onClick: () -> Unit
            )

            val menuItems = listOf(
                SwipeMenuItem(
                    id = "attendance",
                    label = "Absensi",
                    imageRes = R.drawable.img_menu_absensi,
                    background = LavenderContainer,
                    onClick = onNavigateAttendance
                ),
                SwipeMenuItem(
                    id = "liaison",
                    label = "Penghubung",
                    imageRes = R.drawable.img_menu_penghubung,
                    background = PeriwinklePillBg,
                    badgeCount = summary.pendingLiaisonCount,
                    onClick = onNavigateLiaison
                ),
                SwipeMenuItem(
                    id = "news_gallery",
                    label = "Berita & Galeri",
                    imageRes = R.drawable.img_menu_berita_1796841774470,
                    background = OrchidContainer,
                    onClick = onNavigateNewsGallery
                ),
                SwipeMenuItem(
                    id = "grades",
                    label = "Nilai",
                    imageRes = R.drawable.img_menu_nilai,
                    background = AmethystContainer,
                    onClick = onNavigateGrades
                ),
                SwipeMenuItem(
                    id = "chat",
                    label = "Chat Wali",
                    imageRes = R.drawable.img_menu_chat,
                    background = LavenderContainer,
                    badgeCount = summary.unreadChatCount,
                    onClick = onNavigateChat
                ),
                SwipeMenuItem(
                    id = "savings",
                    label = "Tabungan",
                    imageRes = R.drawable.img_menu_tabungan,
                    background = OrchidContainer,
                    onClick = onNavigateSavings
                ),
                SwipeMenuItem(
                    id = "billing",
                    label = "Tagihan & SPP",
                    imageRes = R.drawable.img_menu_tagihan_1796871319208,
                    background = AmethystContainer,
                    badgeCount = pendingBillingVerifyCount,
                    onClick = onNavigateBilling
                ),
                SwipeMenuItem(
                    id = "mark_all",
                    label = "Hadir Semua",
                    imageRes = R.drawable.img_menu_hadir_semua,
                    background = StatusHadirBg,
                    onClick = { showMarkAllDialog = true }
                ),
                SwipeMenuItem(
                    id = "add_student",
                    label = "+ Siswa",
                    imageRes = R.drawable.img_menu_tambah_siswa,
                    background = LavenderContainer,
                    onClick = { showAddStudentDialog = true }
                ),
                SwipeMenuItem(
                    id = "class_recap",
                    label = "Rekap Kelas",
                    imageRes = R.drawable.img_menu_rekap,
                    background = PeriwinklePillBg,
                    onClick = { showClassRecapDialog = true }
                ),
                SwipeMenuItem(
                    id = "quick_note",
                    label = "Buat Catatan",
                    imageRes = R.drawable.img_menu_buat_catatan,
                    background = OrchidContainer,
                    onClick = { showQuickNoteDialog = true }
                ),
                SwipeMenuItem(
                    id = "roster",
                    label = "Daftar Siswa",
                    imageRes = R.drawable.img_menu_daftar_siswa,
                    background = LavenderContainer,
                    onClick = { showStudentDirectoryDialog = true }
                ),
                SwipeMenuItem(
                    id = "class_info",
                    label = "Info Kelas",
                    imageRes = R.drawable.img_menu_info_kelas,
                    background = AmethystContainer,
                    onClick = { showEditClassDialog = true }
                ),
                SwipeMenuItem(
                    id = "cloud_sync",
                    label = if (isAuthenticated) "Akun Cloud" else "Sinkron",
                    imageRes = R.drawable.img_menu_sinkron,
                    background = PeriwinklePillBg,
                    onClick = onCloudActionClick
                )
            )

            val scrollFraction by remember {
                derivedStateOf {
                    val totalCols = (menuItems.size + 1) / 2
                    val visibleCols = (menuGridState.layoutInfo.visibleItemsInfo.size / 2).coerceAtLeast(1)
                    val firstCol = menuGridState.firstVisibleItemIndex / 2
                    val maxCol = (totalCols - visibleCols).coerceAtLeast(1)
                    (firstCol.toFloat() / maxCol.toFloat()).coerceIn(0f, 1f)
                }
            }
            val indicatorOffset by animateDpAsState(
                targetValue = (scrollFraction * 24f).dp,
                label = "menu_grid_indicator"
            )

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, LavenderOutlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 12.dp, bottom = 10.dp)
                ) {
                    LazyHorizontalGrid(
                        rows = GridCells.Fixed(2),
                        state = menuGridState,
                        flingBehavior = snapFling,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(178.dp)
                            .testTag("swipeable_menu_carousel")
                    ) {
                        items(menuItems, key = { it.id }) { menuItem ->
                            QuickActionTile(
                                label = menuItem.label,
                                imageRes = menuItem.imageRes,
                                background = menuItem.background,
                                badgeCount = menuItem.badgeCount,
                                onClick = menuItem.onClick,
                                modifier = Modifier.testTag("quick_action_${menuItem.id}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(LavenderContainer)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(start = indicatorOffset)
                                .width(24.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(LavenderRoyal)
                        )
                    }
                }
            }
        }

        // 3. Conditional Live Search Results (only shown while typing in the top search bar)
        if (searchQuery.isNotBlank()) {
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = "Hasil pencarian \"$searchQuery\" (${filteredStudents.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (filteredStudents.isEmpty()) {
                        EmptyStatePanel(
                            icon = Icons.Filled.Groups,
                            title = "Siswa Tidak Ditemukan",
                            message = "Tidak ada nama siswa atau wali yang cocok dengan \"$searchQuery\"."
                        )
                    }
                }
            }
            if (filteredStudents.isNotEmpty()) {
                items(filteredStudents, key = { "search_${it.id}" }) { student ->
                    StudentQuickCard(
                        student = student,
                        grades = gradesByStudent[student.id].orEmpty(),
                        onOpenDetail = { onOpenStudentDetail(student) },
                        onOpenChat = { onOpenStudentChat(student) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }

        // 4. Auto-Sliding School Information Banner Carousel (every 3 seconds, Superadmin-ready)
        if (activeBanners.isNotEmpty()) {
            item {
                SchoolInfoBannerSection(
                    banners = activeBanners,
                    onBannerClick = { selectedBanner = it },
                    onOpenNewsGallery = onNavigateNewsGallery
                )
            }
        }
    }

    if (showAddStudentDialog) {
        AddStudentDialog(
            onDismiss = { showAddStudentDialog = false },
            onConfirm = { name, nis, parentName, savings, biodata ->
                onAddStudent(name, nis, parentName, savings, biodata)
                showAddStudentDialog = false
            }
        )
    }

    if (showEditClassDialog) {
        EditClassProfileDialog(
            initialName = profile?.displayName ?: "",
            initialSchool = profile?.schoolName ?: "SDN Nusantara 01",
            initialClass = profile?.className ?: "Kelas 5A",
            onDismiss = { showEditClassDialog = false },
            onConfirm = { name, school, cls ->
                onUpdateClassInfo(name, school, cls)
                showEditClassDialog = false
            }
        )
    }

    if (showMarkAllDialog) {
        PortalModalBottomSheet(
            onDismiss = { showMarkAllDialog = false },
            title = "Tandai Semua Hadir?",
            subtitle = "Seluruh ${summary.totalStudents} siswa di kelas akan ditandai Hadir untuk hari ini."
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { showMarkAllDialog = false },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = {
                        onMarkAllPresent()
                        showMarkAllDialog = false
                    },
                    enabled = summary.totalStudents > 0,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Ya, Hadir Semua")
                }
            }
        }
    }

    if (showClassRecapDialog) {
        ClassRecapDialog(
            className = profile?.className ?: "Kelas 5A",
            summary = summary,
            onDismiss = { showClassRecapDialog = false },
            onOpenAttendance = {
                showClassRecapDialog = false
                onNavigateAttendance()
            },
            onOpenGrades = {
                showClassRecapDialog = false
                onNavigateGrades()
            }
        )
    }

    if (showQuickNoteDialog) {
        QuickLiaisonDialog(
            className = profile?.className ?: "Kelas 5A",
            onDismiss = { showQuickNoteDialog = false },
            onConfirm = { title, content ->
                onAddQuickLiaisonNote(
                    "all_class",
                    "Semua Siswa (${profile?.className ?: "Kelas 5A"})",
                    LiaisonCategory.UMUM,
                    title,
                    content
                )
                showQuickNoteDialog = false
            }
        )
    }

    if (showStudentDirectoryDialog) {
        StudentDirectoryDialog(
            className = profile?.className ?: "Kelas 5A",
            students = students,
            gradesByStudent = gradesByStudent,
            isBusy = isBusy,
            onDismiss = { showStudentDirectoryDialog = false },
            onOpenDetail = { student ->
                showStudentDirectoryDialog = false
                onOpenStudentDetail(student)
            },
            onOpenChat = { student ->
                showStudentDirectoryDialog = false
                onOpenStudentChat(student)
            },
            onAddStudent = {
                showStudentDirectoryDialog = false
                showAddStudentDialog = true
            },
            onPopulateStarterClass = onPopulateStarterClass
        )
    }

    selectedBanner?.let { banner ->
        PortalModalBottomSheet(
            onDismiss = { selectedBanner = null },
            title = banner.title,
            subtitle = banner.badge
        ) {
            Text(
                text = banner.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${banner.dateLabel} • Dikelola melalui panel Superadmin",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            Button(
                onClick = { selectedBanner = null },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Tutup")
            }
        }
    }
}

@Composable
private fun SchoolInfoBannerSection(
    banners: List<SchoolInfoBanner>,
    onBannerClick: (SchoolInfoBanner) -> Unit,
    onOpenNewsGallery: () -> Unit = {}
) {
    val pagerState = rememberPagerState(pageCount = { banners.size })

    // Auto-slide every 3 seconds; resets cleanly whenever user manually swipes to another page
    LaunchedEffect(pagerState.currentPage, banners.size) {
        if (banners.size > 1) {
            delay(3000L)
            if (!pagerState.isScrollInProgress) {
                val nextPage = (pagerState.currentPage + 1) % banners.size
                pagerState.animateScrollToPage(
                    page = nextPage,
                    animationSpec = tween(durationMillis = 550)
                )
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Campaign,
                    contentDescription = null,
                    tint = LavenderRoyal,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Info Sekolah",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AubergineInk
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = LavenderContainer,
                border = BorderStroke(1.dp, LavenderCardBorder),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenNewsGallery)
                    .testTag("dashboard_open_news_gallery_pill")
            ) {
                Text(
                    text = "Berita & Galeri →",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = LavenderDeep,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("school_info_banner_pager")
        ) { page ->
            val banner = banners[page]
            SchoolInfoBannerCard(
                banner = banner,
                onClick = { onBannerClick(banner) }
            )
        }

        // Smooth animated page indicator pills
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            banners.indices.forEach { index ->
                val isSelected = pagerState.currentPage == index
                val dotWidth by animateDpAsState(
                    targetValue = if (isSelected) 22.dp else 7.dp,
                    label = "banner_dot_width_$index"
                )
                Box(
                    modifier = Modifier
                        .width(dotWidth)
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        )
                )
            }
        }
    }
}

@Composable
private fun SchoolInfoBannerCard(
    banner: SchoolInfoBanner,
    onClick: () -> Unit
) {
    val style = remember(banner.themeStyle) {
        BannerThemeStyle.entries.firstOrNull { it.name == banner.themeStyle } ?: BannerThemeStyle.EMERALD
    }

    val (gradientStart, gradientEnd, badgeBg, badgeColor, imageRes) = when (style) {
        BannerThemeStyle.EMERALD -> BannerPalette(
            start = Color(0xFFEDE9FE),
            end = Color(0xFFDDD6FE),
            badgeBg = LavenderRoyal,
            badgeColor = Color.White,
            imageRes = R.drawable.img_menu_nilai
        )
        BannerThemeStyle.SKY -> BannerPalette(
            start = Color(0xFFEEF2FF),
            end = Color(0xFFE0E7FF),
            badgeBg = PeriwinkleAccent,
            badgeColor = Color.White,
            imageRes = R.drawable.img_menu_chat
        )
        BannerThemeStyle.AMBER -> BannerPalette(
            start = Color(0xFFF5F3FF),
            end = Color(0xFFE9D5FF),
            badgeBg = AmethystTertiary,
            badgeColor = Color.White,
            imageRes = R.drawable.img_menu_tabungan
        )
        BannerThemeStyle.TEAL -> BannerPalette(
            start = Color(0xFFFAE8FF),
            end = Color(0xFFF3E8FF),
            badgeBg = LavenderDeep,
            badgeColor = Color.White,
            imageRes = R.drawable.img_menu_sinkron
        )
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, badgeBg.copy(alpha = 0.22f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(158.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("banner_card_${banner.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(listOf(gradientStart, gradientEnd)))
        ) {
            // Soft decorative backdrop circles
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .align(Alignment.TopEnd)
                    .offset(x = 24.dp, y = (-26).dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.35f))
            )
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = (-24).dp, y = 26.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.28f))
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .weight(1f)
                        .height(130.dp)
                ) {
                    Column {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = badgeBg
                        ) {
                            Text(
                                text = banner.badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = banner.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = banner.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF334155),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = banner.dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeBg,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(86.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(id = imageRes),
                            contentDescription = banner.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(72.dp)
                        )
                    }
                }
            }
        }
    }
}

private data class BannerPalette(
    val start: Color,
    val end: Color,
    val badgeBg: Color,
    val badgeColor: Color,
    @DrawableRes val imageRes: Int
)

@Composable
private fun StudentQuickCard(
    student: Student,
    grades: List<GradeRecord>,
    onOpenDetail: () -> Unit,
    onOpenChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val avg = if (grades.isNotEmpty()) {
        String.format("%.0f", grades.map { it.score.toDouble() }.average())
    } else "-"
    val status = AttendanceStatus.fromRaw(student.attendanceToday)
    val (statusText, statusBg) = attendanceColors(status)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenDetail)
            .testTag("student_card_${student.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudentAvatar(
                name = student.name,
                photoUrl = com.example.data.model.StudentBiodataHelper.buildStudentPhotoUrl(student, thumb = "200x200")
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusPill(
                        text = status.label,
                        textColor = statusText,
                        backgroundColor = statusBg
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Wali: ${student.parentName} • NIS ${student.nis}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Rata Nilai: $avg",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Tabungan: ${formatRupiah(student.savingsBalance)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            IconButton(
                onClick = onOpenChat,
                modifier = Modifier.testTag("chat_student_${student.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = "Chat wali ${student.name}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun StudentDirectoryDialog(
    className: String,
    students: List<Student>,
    gradesByStudent: Map<String, List<GradeRecord>>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onOpenDetail: (Student) -> Unit,
    onOpenChat: (Student) -> Unit,
    onAddStudent: () -> Unit,
    onPopulateStarterClass: () -> Unit
) {
    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Daftar Siswa $className (${students.size})",
        subtitle = "Ketuk siswa untuk melihat detail lengkap atau membuka chat wali",
        scrollable = false
    ) {
        if (students.isEmpty()) {
            Text(
                text = "Daftar siswa masih kosong. Tambahkan siswa baru atau muat data kelas contoh.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onPopulateStarterClass,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Muat Contoh")
                }
                OutlinedButton(
                    onClick = onAddStudent,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("+ Siswa")
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
            ) {
                items(students, key = { "dir_${it.id}" }) { student ->
                    StudentQuickCard(
                        student = student,
                        grades = gradesByStudent[student.id].orEmpty(),
                        onOpenDetail = { onOpenDetail(student) },
                        onOpenChat = { onOpenChat(student) }
                    )
                }
            }
        }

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
                Text("Tutup")
            }
            Button(
                onClick = onAddStudent,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Tambah Siswa")
            }
        }
    }
}

@Composable
private fun AddStudentDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        nis: String,
        parentName: String,
        initialSavings: Long,
        biodata: com.example.data.model.StudentBiodataInput
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var nis by remember { mutableStateOf("") }
    var parentName by remember { mutableStateOf("") }
    var savingsText by remember { mutableStateOf("0") }
    var biodata by remember { mutableStateOf(com.example.data.model.StudentBiodataInput()) }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Tambah Siswa Baru",
        subtitle = "Daftarkan siswa beserta nama orang tua / wali murid"
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Lengkap Siswa") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = nis,
            onValueChange = { nis = it },
            label = { Text("NIS / NISN") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = parentName,
            onValueChange = { parentName = it },
            label = { Text("Nama Orang Tua / Wali") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = savingsText,
            onValueChange = { savingsText = it.filter { ch -> ch.isDigit() } },
            label = { Text("Saldo Awal Tabungan (Rp)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        com.example.ui.components.StudentBiodataFormFields(
            biodata = biodata,
            onBiodataChange = { biodata = it },
            initiallyExpanded = false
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
                    val savings = savingsText.toLongOrNull() ?: 0L
                    onConfirm(name, nis, parentName, savings, biodata)
                },
                enabled = name.isNotBlank() && nis.isNotBlank() && parentName.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Simpan")
            }
        }
    }
}

@Composable
private fun EditClassProfileDialog(
    initialName: String,
    initialSchool: String,
    initialClass: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, school: String, className: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var school by remember { mutableStateOf(initialSchool) }
    var className by remember { mutableStateOf(initialClass) }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Profil Guru & Kelas",
        subtitle = "Sesuaikan identitas pengajar, sekolah, dan kelas binaan"
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Guru") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = school,
            onValueChange = { school = it },
            label = { Text("Nama Sekolah") },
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
                onClick = { onConfirm(name, school, className) },
                enabled = name.isNotBlank() && school.isNotBlank() && className.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Perbarui")
            }
        }
    }
}

@Composable
private fun ClassRecapDialog(
    className: String,
    summary: DashboardSummary,
    onDismiss: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenGrades: () -> Unit
) {
    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Rekap $className Hari Ini",
        subtitle = "Ringkasan kehadiran, nilai, tabungan, dan komunikasi wali"
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                RecapRow("Total Siswa", "${summary.totalStudents} siswa")
                RecapRow("Hadir", "${summary.presentCount} (${summary.attendancePercent}%)")
                RecapRow("Izin / Sakit / Alpha", "${summary.excusedCount} / ${summary.sickCount} / ${summary.alphaCount}")
                HorizontalDivider()
                RecapRow(
                    "Rata-Rata Nilai",
                    if (summary.totalGrades > 0) String.format("%.1f (%d nilai)", summary.averageScore, summary.totalGrades) else "Belum ada"
                )
                RecapRow("Total Tabungan", formatRupiah(summary.totalSavings))
                RecapRow("Penghubung Pending", "${summary.pendingLiaisonCount} catatan")
                RecapRow("Chat Belum Dibaca", "${summary.unreadChatCount} pesan")
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onOpenGrades,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Buka Nilai")
            }
            Button(
                onClick = onOpenAttendance,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Buka Absensi")
            }
        }
    }
}

@Composable
private fun RecapRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun QuickLiaisonDialog(
    className: String,
    onDismiss: () -> Unit,
    onConfirm: (title: String, content: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Catatan Penghubung ($className)",
        subtitle = "Kirim catatan cepat kepada seluruh orang tua murid di kelas"
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Judul Pengumuman / Catatan") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = content,
            onValueChange = { content = it },
            label = { Text("Isi Catatan untuk Wali Murid") },
            minLines = 3,
            maxLines = 4,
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
                onClick = { onConfirm(title, content) },
                enabled = title.isNotBlank() && content.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Kirim")
            }
        }
    }
}
