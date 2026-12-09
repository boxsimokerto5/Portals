package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.export.SchoolReportExportHelper
import com.example.data.model.NewsAudienceRole
import com.example.data.model.NewsGalleryCategory
import com.example.data.model.NewsGalleryPost
import com.example.data.model.NewsPublishStatus
import com.example.data.model.SchoolTenant
import com.example.data.news.NewsBulletinPdfHelper
import com.example.data.news.NewsGalleryStore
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewsPostComposerSheet(
    editingPost: NewsGalleryPost?,
    schoolCode: String,
    defaultClassName: String,
    authorName: String,
    viewerRole: NewsAudienceRole,
    initialCategory: NewsGalleryCategory = NewsGalleryCategory.NEWS,
    onDismiss: () -> Unit,
    onSave: (NewsGalleryPost, Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current

    var category by remember(editingPost, initialCategory) {
        mutableStateOf(editingPost?.category ?: initialCategory)
    }
    var title by remember(editingPost) { mutableStateOf(editingPost?.title.orEmpty()) }
    var summary by remember(editingPost) { mutableStateOf(editingPost?.summary.orEmpty()) }
    var body by remember(editingPost) { mutableStateOf(editingPost?.body.orEmpty()) }
    var targetClass by remember(editingPost, defaultClassName) {
        mutableStateOf(
            editingPost?.targetClass?.ifBlank { null }
                ?: if (viewerRole == NewsAudienceRole.SCHOOL_ADMIN) "Semua Sekolah" else defaultClassName
        )
    }
    var studentCreatorName by remember(editingPost) { mutableStateOf(editingPost?.studentCreatorName.orEmpty()) }
    var achievementLevel by remember(editingPost) { mutableStateOf(editingPost?.achievementLevel.orEmpty()) }
    var videoUrl by remember(editingPost) { mutableStateOf(editingPost?.videoUrl.orEmpty()) }
    var videoDuration by remember(editingPost) { mutableStateOf(editingPost?.videoDurationLabel.orEmpty()) }
    var eventDateKey by remember(editingPost) {
        mutableStateOf(editingPost?.eventDateKey?.ifBlank { null } ?: NewsGalleryStore.todayDateKey())
    }
    var isPinned by remember(editingPost) { mutableStateOf(editingPost?.isPinned ?: false) }
    var alsoPublishBanner by remember { mutableStateOf(false) }
    var photoPaths by remember(editingPost) {
        mutableStateOf(editingPost?.photoPaths.orEmpty())
    }

    val multiPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val added = mutableListOf<String>()
            var failCount = 0
            uris.forEach { uri ->
                NewsGalleryStore.savePickedImageToAppStorage(context, uri)
                    .onSuccess { added.add(it) }
                    .onFailure { failCount++ }
            }
            if (added.isNotEmpty()) {
                photoPaths = (photoPaths.filterNot { it.startsWith("drawable:") } + added).take(6)
            }
            if (failCount > 0) {
                onShowMessage("$failCount foto gagal diproses.")
            }
        }
    }

    val defaultDrawableForCategory = remember(category) {
        when (category) {
            NewsGalleryCategory.NEWS -> "drawable:berita"
            NewsGalleryCategory.ANNOUNCEMENT -> "drawable:info"
            NewsGalleryCategory.PHOTO_ALBUM -> "drawable:album"
            NewsGalleryCategory.VIDEO_HIGHLIGHT -> "drawable:album"
            NewsGalleryCategory.ACHIEVEMENT -> "drawable:prestasi"
            NewsGalleryCategory.STUDENT_WORK -> "drawable:mading"
            NewsGalleryCategory.EVENT_AGENDA -> "drawable:kalender"
        }
    }

    fun buildPost(publishStatus: NewsPublishStatus): NewsGalleryPost {
        val cleanTitle = title.trim()
        val effectivePhotos = photoPaths.ifEmpty { listOf(defaultDrawableForCategory) }
        return (editingPost ?: NewsGalleryPost()).copy(
            schoolCode = schoolCode,
            category = category,
            title = cleanTitle,
            summary = summary.trim().ifBlank { "${category.shortLabel} • $targetClass" },
            body = body.trim().ifBlank { cleanTitle },
            authorName = editingPost?.authorName?.ifBlank { null } ?: authorName.ifBlank { viewerRole.label },
            authorRole = editingPost?.authorRole?.ifBlank { null } ?: viewerRole.label,
            targetClass = targetClass.trim().ifBlank { "Semua Sekolah" },
            academicYear = editingPost?.academicYear?.ifBlank { null } ?: NewsGalleryStore.currentAcademicYear(),
            semester = editingPost?.semester?.ifBlank { null } ?: NewsGalleryStore.currentSemester(),
            eventDateKey = eventDateKey.trim().ifBlank { NewsGalleryStore.todayDateKey() },
            achievementLevel = achievementLevel.trim(),
            studentCreatorName = studentCreatorName.trim(),
            videoUrl = videoUrl.trim(),
            videoDurationLabel = videoDuration.trim(),
            photoPaths = effectivePhotos,
            isPinned = isPinned,
            status = publishStatus
        )
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = if (editingPost != null) "Edit Konten Berita & Galeri" else "Buat Postingan Baru",
        subtitle = "Terbitkan berita, pengumuman, album foto, prestasi, atau mading karya"
    ) {
        Text("Kategori Konten", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NewsGalleryCategory.entries.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(cat.shortLabel) }
                )
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Judul / Nama Album *") },
            placeholder = { Text("Misal: Kegiatan Outing Class & Pojok Baca") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("news_composer_title_input")
        )

        OutlinedTextField(
            value = summary,
            onValueChange = { summary = it },
            label = { Text("Subjudul / Tag Singkat") },
            placeholder = { Text("Misal: Liputan Kelas • Dokumentasi Foto") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text("Isi Berita / Keterangan Lengkap *") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("news_composer_body_input")
        )

        Text("Sasaran Pembaca", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            listOf("Semua Sekolah", defaultClassName).distinct().filter { it.isNotBlank() }.forEach { cls ->
                FilterChip(
                    selected = targetClass.equals(cls, ignoreCase = true),
                    onClick = { targetClass = cls },
                    label = { Text(cls) }
                )
            }
        }

        when (category) {
            NewsGalleryCategory.ACHIEVEMENT -> {
                OutlinedTextField(
                    value = studentCreatorName,
                    onValueChange = { studentCreatorName = it },
                    label = { Text("Nama Siswa / Tim Peraih Prestasi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = achievementLevel,
                    onValueChange = { achievementLevel = it },
                    label = { Text("Tingkat Lomba (Kecamatan / Kota / Provinsi)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            NewsGalleryCategory.STUDENT_WORK -> {
                OutlinedTextField(
                    value = studentCreatorName,
                    onValueChange = { studentCreatorName = it },
                    label = { Text("Nama Siswa Pembuat Karya") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            NewsGalleryCategory.VIDEO_HIGHLIGHT -> {
                OutlinedTextField(
                    value = videoUrl,
                    onValueChange = { videoUrl = it },
                    label = { Text("Tautan Video (YouTube / Drive / Link Sekolah)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = videoDuration,
                    onValueChange = { videoDuration = it },
                    label = { Text("Durasi Video (opsional, mis. 03:15)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            NewsGalleryCategory.EVENT_AGENDA -> {
                OutlinedTextField(
                    value = eventDateKey,
                    onValueChange = { eventDateKey = it },
                    label = { Text("Tanggal Acara (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            else -> Unit
        }

        // Photo Picker section (Android Zero-Permission Photo Picker)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Lampiran Foto (${photoPaths.count { !it.startsWith("drawable:") }} dipilih)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(
                onClick = {
                    multiPhotoLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("news_composer_pick_photos_btn")
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pilih Foto")
            }
        }

        if (photoPaths.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(photoPaths) { idx, path ->
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFF1F5F9))
                    ) {
                        NewsPostMediaImage(
                            path = path,
                            contentDescription = "Foto lampiran ${idx + 1}",
                            contentScale = if (path.startsWith("drawable:")) ContentScale.Fit else ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.68f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable {
                                    photoPaths = photoPaths.toMutableList().also { it.removeAt(idx) }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Hapus foto",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Sematkan (Pin) di Bagian Atas", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("Tampil sebagai sorotan utama untuk wali murid", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = isPinned, onCheckedChange = { isPinned = it })
        }

        if (viewerRole == NewsAudienceRole.SCHOOL_ADMIN && category == NewsGalleryCategory.ANNOUNCEMENT) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sinkronkan ke Banner Info Beranda", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("Tampilkan juga di slider Info Sekolah beranda", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = alsoPublishBanner, onCheckedChange = { alsoPublishBanner = it })
            }
        }

        HorizontalDivider()

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = {
                    if (title.trim().isEmpty()) {
                        onShowMessage("Judul wajib diisi terlebih dahulu.")
                        return@OutlinedButton
                    }
                    onSave(buildPost(NewsPublishStatus.DRAFT), false)
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("news_composer_save_draft_btn")
            ) {
                Text("Simpan Draf", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            if (viewerRole == NewsAudienceRole.TEACHER) {
                OutlinedButton(
                    onClick = {
                        if (title.trim().isEmpty()) {
                            onShowMessage("Judul wajib diisi terlebih dahulu.")
                            return@OutlinedButton
                        }
                        onSave(buildPost(NewsPublishStatus.PENDING_REVIEW), false)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Ajukan Kurasi", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Button(
            onClick = {
                if (title.trim().isEmpty()) {
                    onShowMessage("Judul wajib diisi terlebih dahulu.")
                    return@Button
                }
                onSave(buildPost(NewsPublishStatus.PUBLISHED), alsoPublishBanner)
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("news_composer_publish_btn")
        ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (editingPost != null) "Simpan & Terbitkan" else "Terbitkan Sekarang",
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun NewsBulletinSheet(
    school: SchoolTenant,
    posts: List<NewsGalleryPost>,
    onOpenPost: (NewsGalleryPost) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cal = remember { Calendar.getInstance() }
    var targetYear by remember { mutableIntStateOf(cal.get(Calendar.YEAR)) }
    var targetMonth by remember { mutableIntStateOf(cal.get(Calendar.MONTH) + 1) }

    val editionLabel = remember(targetYear, targetMonth) {
        val c = Calendar.getInstance().apply {
            clear()
            set(targetYear, (targetMonth - 1).coerceIn(0, 11), 1)
        }
        SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("id-ID")).format(c.time)
    }

    val monthPrefix = remember(targetYear, targetMonth) {
        String.format(Locale.US, "%04d-%02d", targetYear, targetMonth)
    }

    val monthlyPosts = remember(posts, monthPrefix) {
        val published = posts.filter { it.status == NewsPublishStatus.PUBLISHED }
        val inMonth = published.filter { p ->
            val fmt = SimpleDateFormat("yyyy-MM", Locale.US).format(java.util.Date(p.createdAt))
            fmt == monthPrefix || p.eventDateKey.startsWith(monthPrefix)
        }
        inMonth.ifEmpty { published }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Buletin Bulanan Sekolah",
        subtitle = "Rangkuman berita, prestasi & karya siap ekspor PDF ber-Kop Sekolah"
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = {
                    if (targetMonth == 1) {
                        targetMonth = 12
                        targetYear--
                    } else {
                        targetMonth--
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("< Bulan Lalu")
            }
            Text(
                text = editionLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF047857)
            )
            OutlinedButton(
                onClick = {
                    if (targetMonth == 12) {
                        targetMonth = 1
                        targetYear++
                    } else {
                        targetMonth++
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Berikutnya >")
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFFFFBEB),
            border = BorderStroke(1.dp, Color(0xFFFDE68A)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Edisi $editionLabel • ${monthlyPosts.size} Konten Pilihan",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF78350F)
                )
                Text(
                    text = "Mencakup ${monthlyPosts.count { it.category == NewsGalleryCategory.NEWS }} berita, ${monthlyPosts.count { it.category == NewsGalleryCategory.ACHIEVEMENT }} prestasi, ${monthlyPosts.count { it.category == NewsGalleryCategory.STUDENT_WORK }} karya siswa, dan ${monthlyPosts.count { it.category == NewsGalleryCategory.ANNOUNCEMENT }} pengumuman.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF92400E)
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = {
                    NewsBulletinPdfHelper.generateMonthlyBulletinPdf(context, school, editionLabel, monthlyPosts)
                        .onSuccess { pdf ->
                            SchoolReportExportHelper.shareExportFile(
                                context = context,
                                file = pdf,
                                mimeType = "application/pdf",
                                chooserTitle = "Bagikan Buletin Sekolah PDF"
                            )
                        }
                        .onFailure { onShowMessage(it.message ?: "Gagal membuat PDF buletin.") }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("news_bulletin_share_pdf_btn")
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Bagikan PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            OutlinedButton(
                onClick = {
                    NewsBulletinPdfHelper.generateMonthlyBulletinPdf(context, school, editionLabel, monthlyPosts)
                        .onSuccess { pdf ->
                            SchoolReportExportHelper.printPdfFile(context, pdf, "Buletin Sekolah $editionLabel")
                        }
                        .onFailure { onShowMessage(it.message ?: "Gagal mencetak buletin.") }
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("news_bulletin_print_pdf_btn")
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Cetak PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (monthlyPosts.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.PictureAsPdf,
                title = "Belum Ada Konten Terbit",
                message = "Terbitkan berita, pengumuman, atau prestasi terlebih dahulu untuk menyusun edisi buletin."
            )
        } else {
            monthlyPosts.take(6).forEach { post ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    onClick = { onOpenPost(post) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                        StatusPill(post.category.shortLabel, StatusHadir, StatusHadirBg)
                        Text(post.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(post.summary, style = MaterialTheme.typography.bodySmall, color = Color(0xFF64748B), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun NewsModerationOrUnreadSheet(
    viewerRole: NewsAudienceRole,
    posts: List<NewsGalleryPost>,
    onOpenPost: (NewsGalleryPost) -> Unit,
    onApprovePost: (NewsGalleryPost) -> Unit,
    onEditPost: (NewsGalleryPost) -> Unit,
    onDeletePost: (NewsGalleryPost) -> Unit,
    onMarkAllRead: () -> Unit,
    onDismiss: () -> Unit
) {
    val isParent = viewerRole == NewsAudienceRole.PARENT
    val itemsList = remember(posts, isParent) {
        if (isParent) {
            posts.filter { it.status == NewsPublishStatus.PUBLISHED && !it.isReadByMe }
        } else {
            posts.filter { it.status != NewsPublishStatus.PUBLISHED }
        }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = if (isParent) "Info & Berita Belum Dibaca" else "Antrean Draf & Kurasi",
        subtitle = if (isParent) {
            "${itemsList.size} publikasi sekolah yang belum Anda buka"
        } else {
            "${itemsList.size} konten menunggu persetujuan atau masih berstatus draf"
        }
    ) {
        if (isParent && itemsList.isNotEmpty()) {
            Button(
                onClick = onMarkAllRead,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("news_mark_all_read_btn")
            ) {
                Icon(Icons.Filled.DoneAll, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tandai Semua Sudah Dibaca (${itemsList.size})")
            }
        }

        if (itemsList.isEmpty()) {
            EmptyStatePanel(
                icon = if (isParent) Icons.Filled.CheckCircle else Icons.Filled.MarkEmailUnread,
                title = if (isParent) "Semua Berita Sudah Dibaca" else "Antrean Draf Kosong",
                message = if (isParent) {
                    "Hebat! Anda tidak melewatkan satu pun pengumuman atau liputan terbaru sekolah."
                } else {
                    "Semua tulisan dan dokumentasi yang Anda buat sudah diterbitkan."
                }
            )
        } else {
            itemsList.forEach { post ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    onClick = { onOpenPost(post) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StatusPill(post.category.shortLabel, StatusIzin, StatusIzinBg)
                            StatusPill(
                                text = if (isParent) "Belum Dibaca" else post.status.label,
                                textColor = StatusAlpha,
                                backgroundColor = StatusAlphaBg
                            )
                        }
                        Text(post.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${post.authorName} • ${post.targetClass}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B)
                        )
                        if (!isParent) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = { onApprovePost(post) },
                                    colors = ButtonDefaults.buttonColors(containerColor = StatusHadir),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Terbitkan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { onEditPost(post) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { onDeletePost(post) },
                                    modifier = Modifier.size(48.dp)
                                ) {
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

@Composable
fun NewsArchiveSheet(
    posts: List<NewsGalleryPost>,
    onOpenPost: (NewsGalleryPost) -> Unit,
    onDismiss: () -> Unit
) {
    val academicYears = remember(posts) {
        posts.map { it.academicYear.ifBlank { NewsGalleryStore.currentAcademicYear() } }
            .distinct()
            .sortedDescending()
            .ifEmpty { listOf(NewsGalleryStore.currentAcademicYear()) }
    }
    var selectedYear by remember(academicYears) { mutableStateOf(academicYears.first()) }
    var selectedSemester by remember { mutableStateOf("Semua") }
    var query by remember { mutableStateOf("") }

    val filtered = remember(posts, selectedYear, selectedSemester, query) {
        val q = query.trim()
        posts.filter { p ->
            p.status == NewsPublishStatus.PUBLISHED &&
                p.academicYear == selectedYear &&
                (selectedSemester == "Semua" || p.semester.equals(selectedSemester, ignoreCase = true)) &&
                (q.isEmpty() || p.title.contains(q, ignoreCase = true) || p.body.contains(q, ignoreCase = true))
        }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Arsip Dokumentasi Angkatan",
        subtitle = "Telusuri berita, foto, & prestasi per Tahun Ajaran dan Semester"
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Cari kata kunci arsip...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            academicYears.forEach { yr ->
                FilterChip(
                    selected = selectedYear == yr,
                    onClick = { selectedYear = yr },
                    label = { Text("T.A. $yr") }
                )
            }
            listOf("Semua", "Ganjil", "Genap").forEach { sem ->
                FilterChip(
                    selected = selectedSemester == sem,
                    onClick = { selectedSemester = sem },
                    label = { Text(if (sem == "Semua") "Semua Sem." else "Sem. $sem") }
                )
            }
        }

        if (filtered.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.Archive,
                title = "Arsip Tidak Ditemukan",
                message = "Belum ada publikasi tersimpan pada T.A. $selectedYear ($selectedSemester)."
            )
        } else {
            filtered.forEach { post ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    onClick = { onOpenPost(post) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(post.category.shortLabel, StatusHadir, StatusHadirBg)
                                StatusPill("Sem. ${post.semester}", StatusIzin, StatusIzinBg)
                            }
                            Text(post.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${post.targetClass} • ${post.likesCount} apresiasi", style = MaterialTheme.typography.labelSmall, color = Color(0xFF64748B))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewsStatsAndShareSheet(
    school: SchoolTenant,
    posts: List<NewsGalleryPost>,
    onOpenBulletin: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val published = remember(posts) { posts.filter { it.status == NewsPublishStatus.PUBLISHED } }
    val totalViews = remember(published) { published.sumOf { it.viewsCount } }
    val totalLikes = remember(published) { published.sumOf { it.likesCount } }
    val topPost = remember(published) { published.maxByOrNull { it.viewsCount + it.likesCount * 2 } }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Statistik Pembaca & Bagikan",
        subtitle = "Pantau jangkauan info sekolah dan bagikan rangkuman ke grup wali murid"
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFECFDF5),
                border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "$totalViews",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF047857)
                    )
                    Text("Total Pembaca", style = MaterialTheme.typography.labelSmall, color = Color(0xFF065F46))
                }
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFFFF1F2),
                border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "$totalLikes",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFBE123C)
                    )
                    Text("Total Apresiasi", style = MaterialTheme.typography.labelSmall, color = Color(0xFF881337))
                }
            }
        }

        topPost?.let { top ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFFFFBEB),
                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(14.dp)) {
                    Text("Konten Paling Diminati", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                    Text(top.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF78350F))
                    Text("${top.viewsCount} kali dibaca • ${top.likesCount} apresiasi • ${top.category.title}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF92400E))
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Text("Distribusi Konten Sekolah", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            val maxCount = NewsGalleryCategory.entries.maxOf { cat -> published.count { it.category == cat } }.coerceAtLeast(1)
            NewsGalleryCategory.entries.forEach { cat ->
                val cnt = published.count { it.category == cat }
                val (fg, _, _) = newsCategoryStyle(cat)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(cat.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text("$cnt", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = fg)
                    }
                    LinearProgressIndicator(
                        progress = { cnt.toFloat() / maxCount.toFloat() },
                        color = fg,
                        trackColor = Color(0xFFE2E8F0),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
            }
        }

        Button(
            onClick = {
                val digest = buildString {
                    append("*KABAR & GALERI ${school.name.ifBlank { "PORTAL SEKOLAH" }.uppercase()}*\n\n")
                    published.take(5).forEachIndexed { idx, p ->
                        append("${idx + 1}. *[${p.category.shortLabel}]* ${p.title}\n")
                    }
                    append("\nBuka aplikasi Portal Sekolah untuk melihat foto galeri & info lengkap.")
                }
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Rangkuman Berita ${school.name}")
                    putExtra(Intent.EXTRA_TEXT, digest)
                }
                context.startActivity(Intent.createChooser(intent, "Bagikan Rangkuman Berita"))
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("news_stats_share_digest_btn")
        ) {
            Icon(Icons.Filled.Share, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Bagikan Rangkuman ke WhatsApp / Wali")
        }

        OutlinedButton(
            onClick = {
                onDismiss()
                onOpenBulletin()
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Buka Ekspor Buletin Sekolah PDF")
        }
    }
}
