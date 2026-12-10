package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CalendarNote
import com.example.data.model.NewsAudienceRole
import com.example.data.model.NewsGalleryCategory
import com.example.data.model.NewsGalleryHubMenu
import com.example.data.model.NewsGalleryPost
import com.example.data.model.NewsPublishStatus
import com.example.data.model.SchoolInfoBanner
import com.example.data.model.SchoolTenant
import com.example.data.news.NewsGalleryPocketBaseSync
import com.example.data.news.NewsGalleryStore
import com.example.data.pocketbase.PocketBaseClient
import com.example.ui.components.EmptyStatePanel
import kotlinx.coroutines.launch

private enum class NewsActiveToolSheet {
    BULLETIN,
    MODERATION_OR_UNREAD,
    ARCHIVE,
    STATS_SHARE
}

private data class NewsBentoTileSpec(
    val menu: NewsGalleryHubMenu,
    val title: String,
    val subtitle: String,
    val badgeText: String,
    @DrawableRes val imageRes: Int,
    val cardBg: Color,
    val cardBorder: Color,
    val badgeBg: Color,
    val badgeColor: Color,
    val testTag: String
)

@Composable
fun NewsGalleryHubScreen(
    school: SchoolTenant,
    className: String,
    userId: String,
    authorName: String,
    viewerRole: NewsAudienceRole,
    pbClient: PocketBaseClient? = null,
    liveInfoBanners: List<SchoolInfoBanner> = emptyList(),
    liveCalendarNotes: List<CalendarNote> = emptyList(),
    handleSystemBack: Boolean = false,
    onPublishOfficialBanner: ((title: String, subtitle: String, badge: String) -> Unit)? = null,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    if (handleSystemBack) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val effectiveSchoolCode = school.schoolCode.ifBlank { "SDN-NUSANTARA-01" }
    val effectiveSchoolName = school.name.ifBlank { "SDN Nusantara 01" }
    val effectiveClassName = className.ifBlank { "Kelas 1 A" }

    var refreshTick by remember { mutableIntStateOf(0) }
    var allPosts by remember { mutableStateOf<List<NewsGalleryPost>>(emptyList()) }
    var isCloudSynced by remember { mutableStateOf(false) }
    var isSyncing by remember { mutableStateOf(false) }

    LaunchedEffect(effectiveSchoolCode, school.id, userId, refreshTick, liveInfoBanners, liveCalendarNotes, pbClient) {
        isSyncing = true
        val res = NewsGalleryPocketBaseSync.fetchPostsWithCloudSync(
            context = context,
            pb = pbClient,
            school = school,
            defaultClassName = effectiveClassName,
            userId = userId,
            liveInfoBanners = liveInfoBanners,
            liveCalendarNotes = liveCalendarNotes
        )
        allPosts = res.posts
        isCloudSynced = res.syncedFromCloud
        isSyncing = false
    }

    LaunchedEffect(pbClient) {
        val client = pbClient ?: return@LaunchedEffect
        client.runRealtimeLoop(listOf(NewsGalleryPocketBaseSync.COLLECTION_NEWS_GALLERY)) {
            refreshTick++
        }
    }

    var selectedCategory by remember { mutableStateOf<NewsGalleryCategory?>(null) }
    var onlyFavorites by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var selectedPostForDetail by remember { mutableStateOf<NewsGalleryPost?>(null) }
    var composerVisible by remember { mutableStateOf(false) }
    var composerInitialCategory by remember { mutableStateOf(NewsGalleryCategory.NEWS) }
    var editingPost by remember { mutableStateOf<NewsGalleryPost?>(null) }
    var activeToolSheet by remember { mutableStateOf<NewsActiveToolSheet?>(null) }

    val publishedPosts = remember(allPosts) {
        allPosts.filter { it.status == NewsPublishStatus.PUBLISHED }
    }
    val pendingOrDraftCount = remember(allPosts) {
        allPosts.count { it.status != NewsPublishStatus.PUBLISHED }
    }
    val unreadCount = remember(publishedPosts) {
        publishedPosts.count { !it.isReadByMe }
    }
    val favoritesCount = remember(publishedPosts) {
        publishedPosts.count { it.isBookmarkedByMe || it.isLikedByMe }
    }

    val filteredFeed = remember(publishedPosts, selectedCategory, onlyFavorites, searchQuery) {
        val q = searchQuery.trim()
        publishedPosts.filter { p ->
            val matchCat = selectedCategory == null || p.category == selectedCategory
            val matchFav = !onlyFavorites || p.isBookmarkedByMe || p.isLikedByMe
            val matchQ = q.isEmpty() ||
                p.title.contains(q, ignoreCase = true) ||
                p.summary.contains(q, ignoreCase = true) ||
                p.body.contains(q, ignoreCase = true) ||
                p.studentCreatorName.contains(q, ignoreCase = true) ||
                p.targetClass.contains(q, ignoreCase = true)
            matchCat && matchFav && matchQ
        }
    }

    val warmCreamBg = Color(0xFFFDFCFB)
    val warmHeroStart = Color(0xFF047857)
    val warmHeroMid = Color(0xFF0F766E)
    val warmHeroEnd = Color(0xFFB45309)

    val bentoTiles = remember(publishedPosts, pendingOrDraftCount, unreadCount, favoritesCount, viewerRole) {
        fun countCat(cat: NewsGalleryCategory): Int = publishedPosts.count { it.category == cat }
        val isParent = viewerRole == NewsAudienceRole.PARENT

        listOf(
            NewsBentoTileSpec(
                menu = NewsGalleryHubMenu.NEWS,
                title = "Berita & Liputan",
                subtitle = "Kegiatan kelas & sekolah",
                badgeText = "${countCat(NewsGalleryCategory.NEWS)} Berita",
                imageRes = R.drawable.img_menu_berita_1796841774470,
                cardBg = Color(0xFFECFDF5),
                cardBorder = Color(0xFFA7F3D0),
                badgeBg = Color(0xFFD1FAE5),
                badgeColor = Color(0xFF047857),
                testTag = "ng_menu_news"
            ),
            NewsBentoTileSpec(
                menu = NewsGalleryHubMenu.ANNOUNCEMENT,
                title = "Pengumuman",
                subtitle = "Surat edaran & info resmi",
                badgeText = "${countCat(NewsGalleryCategory.ANNOUNCEMENT)} Info",
                imageRes = R.drawable.img_menu_info_kelas,
                cardBg = Color(0xFFFFFBEB),
                cardBorder = Color(0xFFFDE68A),
                badgeBg = Color(0xFFFEF3C7),
                badgeColor = Color(0xFFB45309),
                testTag = "ng_menu_announcement"
            ),
            NewsBentoTileSpec(
                menu = NewsGalleryHubMenu.PHOTO_ALBUM,
                title = "Album Foto",
                subtitle = "Dokumentasi momen siswa",
                badgeText = "${countCat(NewsGalleryCategory.PHOTO_ALBUM)} Album",
                imageRes = R.drawable.img_galeri_album_1796841774413,
                cardBg = Color(0xFFF0F9FF),
                cardBorder = Color(0xFFBAE6FD),
                badgeBg = Color(0xFFE0F2FE),
                badgeColor = Color(0xFF0369A1),
                testTag = "ng_menu_album"
            ),
            NewsBentoTileSpec(
                menu = NewsGalleryHubMenu.VIDEO_HIGHLIGHT,
                title = "Video & Sorotan",
                subtitle = "Liputan acara & senam",
                badgeText = "${countCat(NewsGalleryCategory.VIDEO_HIGHLIGHT)} Video",
                imageRes = R.drawable.img_portal_hero_1796551896350,
                cardBg = Color(0xFFFFF1F2),
                cardBorder = Color(0xFFFECDD3),
                badgeBg = Color(0xFFFFE4E6),
                badgeColor = Color(0xFFBE123C),
                testTag = "ng_menu_video"
            ),
            NewsBentoTileSpec(
                menu = NewsGalleryHubMenu.ACHIEVEMENT,
                title = "Papan Prestasi",
                subtitle = "Piala, medali & juara",
                badgeText = "${countCat(NewsGalleryCategory.ACHIEVEMENT)} Prestasi",
                imageRes = R.drawable.img_papan_prestasi_1796841774986,
                cardBg = Color(0xFFFFF7ED),
                cardBorder = Color(0xFFFED7AA),
                badgeBg = Color(0xFFFFEDD5),
                badgeColor = Color(0xFFC2410C),
                testTag = "ng_menu_achievement"
            ),
            NewsBentoTileSpec(
                menu = NewsGalleryHubMenu.STUDENT_WORK,
                title = "Mading Karya",
                subtitle = "Gambar, puisi & prakarya",
                badgeText = "${countCat(NewsGalleryCategory.STUDENT_WORK)} Karya",
                imageRes = R.drawable.img_mading_karya_1796841774424,
                cardBg = Color(0xFFF5F3FF),
                cardBorder = Color(0xFFDDD6FE),
                badgeBg = Color(0xFFEDE9FE),
                badgeColor = Color(0xFF6D28D9),
                testTag = "ng_menu_mading"
            ),
            NewsBentoTileSpec(
                menu = NewsGalleryHubMenu.EVENT_AGENDA,
                title = "Agenda Acara",
                subtitle = "Kalender & event sekolah",
                badgeText = "${countCat(NewsGalleryCategory.EVENT_AGENDA)} Agenda",
                imageRes = R.drawable.img_menu_kalender,
                cardBg = Color(0xFFF0FDFA),
                cardBorder = Color(0xFF99F6E4),
                badgeBg = Color(0xFFCCFBF1),
                badgeColor = Color(0xFF0F766E),
                testTag = "ng_menu_agenda"
            ),
            NewsBentoTileSpec(
                menu = NewsGalleryHubMenu.BULLETIN,
                title = "Buletin Bulanan",
                subtitle = "Rangkuman & ekspor PDF",
                badgeText = "Edisi PDF",
                imageRes = R.drawable.img_menu_rekap,
                cardBg = Color(0xFFEEF2FF),
                cardBorder = Color(0xFFC7D2FE),
                badgeBg = Color(0xFFE0E7FF),
                badgeColor = Color(0xFF4338CA),
                testTag = "ng_menu_bulletin"
            ),
            NewsBentoTileSpec(
                menu = NewsGalleryHubMenu.CREATE_OR_FAVORITES,
                title = if (isParent) "Favorit Saya" else "Buat Postingan",
                subtitle = if (isParent) "Berita & foto tersimpan" else "Unggah berita atau foto",
                badgeText = if (isParent) "$favoritesCount Disimpan" else "+ Post Baru",
                imageRes = R.drawable.img_menu_buat_catatan,
                cardBg = Color(0xFFECFDF5),
                cardBorder = Color(0xFFA7F3D0),
                badgeBg = Color(0xFFD1FAE5),
                badgeColor = Color(0xFF047857),
                testTag = "ng_menu_create_or_fav"
            ),
            NewsBentoTileSpec(
                menu = NewsGalleryHubMenu.MODERATION_OR_UNREAD,
                title = if (isParent) "Belum Dibaca" else "Draf & Kurasi",
                subtitle = if (isParent) "Info penting terbaru" else "Tinjau antrean & draf",
                badgeText = if (isParent) "$unreadCount Belum" else "$pendingOrDraftCount Antrean",
                imageRes = R.drawable.img_surat_izin_1796837059652,
                cardBg = Color(0xFFFFF1F2),
                cardBorder = Color(0xFFFECDD3),
                badgeBg = Color(0xFFFFE4E6),
                badgeColor = Color(0xFFBE123C),
                testTag = "ng_menu_moderation_or_unread"
            ),
            NewsBentoTileSpec(
                menu = NewsGalleryHubMenu.ARCHIVE,
                title = "Arsip Angkatan",
                subtitle = "Per tahun ajaran & smt.",
                badgeText = NewsGalleryStore.currentAcademicYear(),
                imageRes = R.drawable.img_menu_daftar_siswa,
                cardBg = Color(0xFFF0F9FF),
                cardBorder = Color(0xFFBAE6FD),
                badgeBg = Color(0xFFE0F2FE),
                badgeColor = Color(0xFF0369A1),
                testTag = "ng_menu_archive"
            ),
            NewsBentoTileSpec(
                menu = NewsGalleryHubMenu.STATS_SHARE,
                title = "Statistik & Bagikan",
                subtitle = "Pembaca & kirim ke WA",
                badgeText = "${publishedPosts.sumOf { it.viewsCount }} Dibaca",
                imageRes = R.drawable.img_menu_sinkron,
                cardBg = Color(0xFFFFFBEB),
                cardBorder = Color(0xFFFDE68A),
                badgeBg = Color(0xFFFEF3C7),
                badgeColor = Color(0xFFB45309),
                testTag = "ng_menu_stats"
            )
        )
    }

    fun handleMenuClick(menu: NewsGalleryHubMenu) {
        when (menu) {
            NewsGalleryHubMenu.NEWS -> {
                onlyFavorites = false
                selectedCategory = if (selectedCategory == NewsGalleryCategory.NEWS) null else NewsGalleryCategory.NEWS
                scope.launch { listState.animateScrollToItem(3) }
            }
            NewsGalleryHubMenu.ANNOUNCEMENT -> {
                onlyFavorites = false
                selectedCategory = if (selectedCategory == NewsGalleryCategory.ANNOUNCEMENT) null else NewsGalleryCategory.ANNOUNCEMENT
                scope.launch { listState.animateScrollToItem(3) }
            }
            NewsGalleryHubMenu.PHOTO_ALBUM -> {
                onlyFavorites = false
                selectedCategory = if (selectedCategory == NewsGalleryCategory.PHOTO_ALBUM) null else NewsGalleryCategory.PHOTO_ALBUM
                scope.launch { listState.animateScrollToItem(3) }
            }
            NewsGalleryHubMenu.VIDEO_HIGHLIGHT -> {
                onlyFavorites = false
                selectedCategory = if (selectedCategory == NewsGalleryCategory.VIDEO_HIGHLIGHT) null else NewsGalleryCategory.VIDEO_HIGHLIGHT
                scope.launch { listState.animateScrollToItem(3) }
            }
            NewsGalleryHubMenu.ACHIEVEMENT -> {
                onlyFavorites = false
                selectedCategory = if (selectedCategory == NewsGalleryCategory.ACHIEVEMENT) null else NewsGalleryCategory.ACHIEVEMENT
                scope.launch { listState.animateScrollToItem(3) }
            }
            NewsGalleryHubMenu.STUDENT_WORK -> {
                onlyFavorites = false
                selectedCategory = if (selectedCategory == NewsGalleryCategory.STUDENT_WORK) null else NewsGalleryCategory.STUDENT_WORK
                scope.launch { listState.animateScrollToItem(3) }
            }
            NewsGalleryHubMenu.EVENT_AGENDA -> {
                onlyFavorites = false
                selectedCategory = if (selectedCategory == NewsGalleryCategory.EVENT_AGENDA) null else NewsGalleryCategory.EVENT_AGENDA
                scope.launch { listState.animateScrollToItem(3) }
            }
            NewsGalleryHubMenu.BULLETIN -> activeToolSheet = NewsActiveToolSheet.BULLETIN
            NewsGalleryHubMenu.CREATE_OR_FAVORITES -> {
                if (viewerRole == NewsAudienceRole.PARENT) {
                    selectedCategory = null
                    onlyFavorites = !onlyFavorites
                    scope.launch { listState.animateScrollToItem(3) }
                } else {
                    editingPost = null
                    composerInitialCategory = selectedCategory ?: NewsGalleryCategory.NEWS
                    composerVisible = true
                }
            }
            NewsGalleryHubMenu.MODERATION_OR_UNREAD -> activeToolSheet = NewsActiveToolSheet.MODERATION_OR_UNREAD
            NewsGalleryHubMenu.ARCHIVE -> activeToolSheet = NewsActiveToolSheet.ARCHIVE
            NewsGalleryHubMenu.STATS_SHARE -> activeToolSheet = NewsActiveToolSheet.STATS_SHARE
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(warmCreamBg),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Warm Emerald-to-Amber Curved Hero Header
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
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
                            .height(24.dp)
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
                                .testTag("news_gallery_back_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Tutup Berita & Galeri",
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
                                    text = "${effectiveSchoolName.uppercase()} • ${viewerRole.label.uppercase()}",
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
                                    if (viewerRole == NewsAudienceRole.PARENT) {
                                        selectedCategory = null
                                        onlyFavorites = !onlyFavorites
                                    } else {
                                        editingPost = null
                                        composerInitialCategory = selectedCategory ?: NewsGalleryCategory.NEWS
                                        composerVisible = true
                                    }
                                }
                                .testTag("news_gallery_quick_action_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (viewerRole == NewsAudienceRole.PARENT) Icons.Filled.Bookmark else Icons.Filled.Add,
                                    contentDescription = if (viewerRole == NewsAudienceRole.PARENT) "Filter Favorit" else "Buat Postingan Berita & Galeri",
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
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_menu_berita_1796841774470),
                                    contentDescription = "Berita & Galeri Sekolah",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Berita & Galeri Sekolah",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${publishedPosts.size} Publikasi Aktif • $effectiveClassName",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFDE68A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 2. Warm Cream Notice Card + Quick Search Pill
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                val pinnedHeadline = publishedPosts.firstOrNull { it.isPinned } ?: publishedPosts.firstOrNull()
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                    onClick = {
                        if (pinnedHeadline != null) {
                            selectedPostForDetail = pinnedHeadline
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFEF3C7),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Campaign,
                                    contentDescription = null,
                                    tint = Color(0xFFB45309),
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
                                Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF047857)) {
                                    Text(
                                        text = "${publishedPosts.size} TERBIT",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isCloudSynced) Color(0xFF0F766E) else Color(0xFF64748B)
                                ) {
                                    Text(
                                        text = when {
                                            isSyncing -> "SINKRON..."
                                            isCloudSynced -> "CLOUD POCKETBASE"
                                            else -> "CACHE LOKAL"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if (viewerRole == NewsAudienceRole.PARENT && unreadCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFD97706),
                                        modifier = Modifier.clickable {
                                            activeToolSheet = NewsActiveToolSheet.MODERATION_OR_UNREAD
                                        }
                                    ) {
                                        Text(
                                            text = "$unreadCount BELUM DIBACA",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                } else if (viewerRole != NewsAudienceRole.PARENT && pendingOrDraftCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFD97706),
                                        modifier = Modifier.clickable {
                                            activeToolSheet = NewsActiveToolSheet.MODERATION_OR_UNREAD
                                        }
                                    ) {
                                        Text(
                                            text = "$pendingOrDraftCount DRAF / ANTREAN",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = pinnedHeadline?.let { "Sorotan: ${it.title}" }
                                    ?: "Pusat kabar kegiatan, album foto, papan prestasi, dan mading karya sekolah.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF78350F),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Search bar
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Cari berita atau galeri",
                            tint = Color(0xFF0F766E),
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Cari berita, album foto, prestasi, atau nama siswa...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF94A3B8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFF0F172A)),
                                cursorBrush = SolidColor(Color(0xFF047857)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("news_gallery_search_input")
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(32.dp)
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
            }
        }

        // 3. 12-Menu 2-Column Pastel Bento Hub
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Menu Berita & Galeri Sekolah",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E293B)
                    )
                    Surface(shape = RoundedCornerShape(50), color = Color(0xFFFEF3C7)) {
                        Text(
                            text = "12 Layanan",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF78350F),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                bentoTiles.chunked(2).forEach { rowTiles ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowTiles.forEach { tile ->
                            val isSelectedFilter = when (tile.menu) {
                                NewsGalleryHubMenu.NEWS -> selectedCategory == NewsGalleryCategory.NEWS
                                NewsGalleryHubMenu.ANNOUNCEMENT -> selectedCategory == NewsGalleryCategory.ANNOUNCEMENT
                                NewsGalleryHubMenu.PHOTO_ALBUM -> selectedCategory == NewsGalleryCategory.PHOTO_ALBUM
                                NewsGalleryHubMenu.VIDEO_HIGHLIGHT -> selectedCategory == NewsGalleryCategory.VIDEO_HIGHLIGHT
                                NewsGalleryHubMenu.ACHIEVEMENT -> selectedCategory == NewsGalleryCategory.ACHIEVEMENT
                                NewsGalleryHubMenu.STUDENT_WORK -> selectedCategory == NewsGalleryCategory.STUDENT_WORK
                                NewsGalleryHubMenu.EVENT_AGENDA -> selectedCategory == NewsGalleryCategory.EVENT_AGENDA
                                NewsGalleryHubMenu.CREATE_OR_FAVORITES -> viewerRole == NewsAudienceRole.PARENT && onlyFavorites
                                else -> false
                            }

                            NewsBentoMenuCard(
                                spec = tile,
                                isActive = isSelectedFilter,
                                onClick = { handleMenuClick(tile.menu) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 4. Filter Bar & Highlight Feed
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = buildString {
                            append(selectedCategory?.title ?: if (onlyFavorites) "Konten Favorit & Tersimpan" else "Sorotan & Galeri Terbaru")
                            append(" (${filteredFeed.size})")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E293B),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (selectedCategory != null || onlyFavorites || searchQuery.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFE2E8F0),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    selectedCategory = null
                                    onlyFavorites = false
                                    searchQuery = ""
                                }
                        ) {
                            Text(
                                text = "Tampilkan Semua",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF334155),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedCategory == null && !onlyFavorites,
                        onClick = {
                            selectedCategory = null
                            onlyFavorites = false
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFD1FAE5),
                            selectedLabelColor = Color(0xFF065F46)
                        ),
                        label = { Text("Semua (${publishedPosts.size})") }
                    )
                    NewsGalleryCategory.entries.forEach { cat ->
                        val c = publishedPosts.count { it.category == cat }
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                onlyFavorites = false
                                selectedCategory = if (selectedCategory == cat) null else cat
                            },
                            label = { Text("${cat.shortLabel} ($c)") }
                        )
                    }
                }
            }
        }

        if (filteredFeed.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Newspaper,
                    title = "Belum Ada Konten di Kategori Ini",
                    message = if (viewerRole == NewsAudienceRole.PARENT) {
                        "Pilih kategori lain atau tampilkan semua untuk melihat kabar terbaru dari sekolah."
                    } else {
                        "Ketuk tombol + di pojok kanan atas untuk menambahkan berita, pengumuman, album foto, atau karya siswa."
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            items(filteredFeed, key = { "ng_feed_${it.id}" }) { post ->
                NewsPostHighlightCard(
                    post = post,
                    onOpenDetail = { selectedPostForDetail = post },
                    onToggleLike = {
                        scope.launch {
                            NewsGalleryPocketBaseSync.toggleLikeWithCloudSync(
                                context = context,
                                pb = pbClient,
                                schoolCode = effectiveSchoolCode,
                                userId = userId,
                                post = post
                            )
                            refreshTick++
                        }
                    },
                    onToggleBookmark = {
                        NewsGalleryStore.toggleBookmark(context, effectiveSchoolCode, userId, post.id)
                        refreshTick++
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }

    // Detail Sheet
    selectedPostForDetail?.let { current ->
        val fresh = allPosts.firstOrNull { it.id == current.id } ?: current
        NewsPostDetailSheet(
            post = fresh,
            school = school,
            viewerRole = viewerRole,
            onDismiss = { selectedPostForDetail = null },
            onMarkRead = { p ->
                scope.launch {
                    NewsGalleryPocketBaseSync.markReadWithCloudSync(
                        context = context,
                        pb = pbClient,
                        schoolCode = effectiveSchoolCode,
                        userId = userId,
                        post = p
                    )
                    refreshTick++
                }
            },
            onToggleLike = { p ->
                scope.launch {
                    NewsGalleryPocketBaseSync.toggleLikeWithCloudSync(
                        context = context,
                        pb = pbClient,
                        schoolCode = effectiveSchoolCode,
                        userId = userId,
                        post = p
                    )
                    refreshTick++
                }
            },
            onToggleBookmark = { p ->
                NewsGalleryStore.toggleBookmark(context, effectiveSchoolCode, userId, p.id)
                refreshTick++
            },
            onTogglePin = { p ->
                scope.launch {
                    val res = NewsGalleryPocketBaseSync.togglePinnedWithCloudSync(
                        context = context,
                        pb = pbClient,
                        schoolCode = effectiveSchoolCode,
                        postId = p.id
                    )
                    refreshTick++
                    val baseMsg = if (p.isPinned) "Pin dilepas." else "Konten disematkan di atas."
                    onShowMessage(if (res.syncedToCloud) "$baseMsg (Tersinkron PocketBase)" else baseMsg)
                }
            },
            onApprovePublish = { p ->
                scope.launch {
                    val res = NewsGalleryPocketBaseSync.updatePublishStatusWithCloudSync(
                        context = context,
                        pb = pbClient,
                        schoolCode = effectiveSchoolCode,
                        postId = p.id,
                        newStatus = NewsPublishStatus.PUBLISHED
                    )
                    refreshTick++
                    onShowMessage(
                        if (res.syncedToCloud) "Konten disetujui & diterbitkan ke PocketBase!"
                        else "Konten diterbitkan lokal."
                    )
                }
            },
            onEditPost = { p ->
                selectedPostForDetail = null
                editingPost = p
                composerVisible = true
            },
            onDeletePost = { p ->
                scope.launch {
                    val res = NewsGalleryPocketBaseSync.deletePostWithCloudSync(
                        context = context,
                        pb = pbClient,
                        schoolCode = effectiveSchoolCode,
                        postId = p.id
                    )
                    selectedPostForDetail = null
                    refreshTick++
                    onShowMessage(
                        if (res.syncedToCloud) "Konten dihapus dari PocketBase."
                        else "Konten dihapus."
                    )
                }
            },
            onShowMessage = onShowMessage
        )
    }

    // Composer Sheet
    if (composerVisible) {
        NewsPostComposerSheet(
            editingPost = editingPost,
            schoolCode = effectiveSchoolCode,
            defaultClassName = effectiveClassName,
            authorName = authorName,
            viewerRole = viewerRole,
            initialCategory = composerInitialCategory,
            onDismiss = {
                composerVisible = false
                editingPost = null
            },
            onSave = { postToSave, syncBanner ->
                composerVisible = false
                editingPost = null
                scope.launch {
                    val res = NewsGalleryPocketBaseSync.upsertPostWithCloudSync(
                        context = context,
                        pb = pbClient,
                        school = school,
                        post = postToSave
                    )
                    if (syncBanner && onPublishOfficialBanner != null) {
                        onPublishOfficialBanner(
                            postToSave.title,
                            postToSave.body,
                            postToSave.summary.ifBlank { "PENGUMUMAN" }
                        )
                    }
                    refreshTick++
                    val label = when (postToSave.status) {
                        NewsPublishStatus.PUBLISHED -> "Konten berhasil diterbitkan"
                        NewsPublishStatus.PENDING_REVIEW -> "Dikirim ke antrean kurasi sekolah"
                        NewsPublishStatus.DRAFT -> "Tersimpan sebagai draf"
                    }
                    val suffix = when {
                        res.syncedToCloud -> " & tersinkron ke PocketBase!"
                        !res.errorMessage.isNullOrBlank() -> " (Lokal; PocketBase: ${res.errorMessage})"
                        else -> " (Lokal)."
                    }
                    onShowMessage("$label$suffix")
                }
            },
            onShowMessage = onShowMessage
        )
    }

    // Tool Sheets
    when (activeToolSheet) {
        NewsActiveToolSheet.BULLETIN -> {
            NewsBulletinSheet(
                school = school,
                posts = allPosts,
                onOpenPost = { p ->
                    activeToolSheet = null
                    selectedPostForDetail = p
                },
                onShowMessage = onShowMessage,
                onDismiss = { activeToolSheet = null }
            )
        }
        NewsActiveToolSheet.MODERATION_OR_UNREAD -> {
            NewsModerationOrUnreadSheet(
                viewerRole = viewerRole,
                posts = allPosts,
                onOpenPost = { p ->
                    activeToolSheet = null
                    selectedPostForDetail = p
                },
                onApprovePost = { p ->
                    scope.launch {
                        val res = NewsGalleryPocketBaseSync.updatePublishStatusWithCloudSync(
                            context = context,
                            pb = pbClient,
                            schoolCode = effectiveSchoolCode,
                            postId = p.id,
                            newStatus = NewsPublishStatus.PUBLISHED
                        )
                        refreshTick++
                        onShowMessage(
                            if (res.syncedToCloud) "${p.title} diterbitkan ke PocketBase."
                            else "${p.title} berhasil diterbitkan."
                        )
                    }
                },
                onEditPost = { p ->
                    activeToolSheet = null
                    editingPost = p
                    composerVisible = true
                },
                onDeletePost = { p ->
                    scope.launch {
                        NewsGalleryPocketBaseSync.deletePostWithCloudSync(
                            context = context,
                            pb = pbClient,
                            schoolCode = effectiveSchoolCode,
                            postId = p.id
                        )
                        refreshTick++
                        onShowMessage("Draf dihapus.")
                    }
                },
                onMarkAllRead = {
                    scope.launch {
                        publishedPosts.forEach { p ->
                            NewsGalleryPocketBaseSync.markReadWithCloudSync(
                                context = context,
                                pb = pbClient,
                                schoolCode = effectiveSchoolCode,
                                userId = userId,
                                post = p
                            )
                        }
                        refreshTick++
                        activeToolSheet = null
                        onShowMessage("Semua berita & pengumuman ditandai sudah dibaca.")
                    }
                },
                onDismiss = { activeToolSheet = null }
            )
        }
        NewsActiveToolSheet.ARCHIVE -> {
            NewsArchiveSheet(
                posts = allPosts,
                onOpenPost = { p ->
                    activeToolSheet = null
                    selectedPostForDetail = p
                },
                onDismiss = { activeToolSheet = null }
            )
        }
        NewsActiveToolSheet.STATS_SHARE -> {
            NewsStatsAndShareSheet(
                school = school,
                posts = allPosts,
                onOpenBulletin = { activeToolSheet = NewsActiveToolSheet.BULLETIN },
                onDismiss = { activeToolSheet = null }
            )
        }
        null -> Unit
    }
}

@Composable
private fun NewsBentoMenuCard(
    spec: NewsBentoTileSpec,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = spec.cardBg),
        border = BorderStroke(
            width = if (isActive) 2.2.dp else 1.2.dp,
            color = if (isActive) spec.badgeColor else spec.cardBorder
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isActive) 4.dp else 2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(spec.testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(id = spec.imageRes),
                        contentDescription = spec.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                    )
                }
            }

            Text(
                text = spec.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            Text(
                text = spec.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF475569),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isActive) spec.badgeColor else spec.badgeBg
            ) {
                Text(
                    text = spec.badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) Color.White else spec.badgeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}
