package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.export.SchoolReportExportHelper
import com.example.data.model.NewsAudienceRole
import com.example.data.model.NewsGalleryCategory
import com.example.data.model.NewsGalleryPost
import com.example.data.model.NewsPublishStatus
import com.example.data.model.SchoolTenant
import com.example.data.news.NewsBulletinPdfHelper
import com.example.data.news.NewsGalleryStore
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg
import java.io.File

internal fun newsCategoryStyle(category: NewsGalleryCategory): Triple<Color, Color, Color> = when (category) {
    NewsGalleryCategory.NEWS -> Triple(Color(0xFF047857), Color(0xFFD1FAE5), Color(0xFFECFDF5))
    NewsGalleryCategory.ANNOUNCEMENT -> Triple(Color(0xFFB45309), Color(0xFFFEF3C7), Color(0xFFFFFBEB))
    NewsGalleryCategory.PHOTO_ALBUM -> Triple(Color(0xFF0369A1), Color(0xFFE0F2FE), Color(0xFFF0F9FF))
    NewsGalleryCategory.VIDEO_HIGHLIGHT -> Triple(Color(0xFFBE123C), Color(0xFFFFE4E6), Color(0xFFFFF1F2))
    NewsGalleryCategory.ACHIEVEMENT -> Triple(Color(0xFFC2410C), Color(0xFFFFEDD5), Color(0xFFFFF7ED))
    NewsGalleryCategory.STUDENT_WORK -> Triple(Color(0xFF6D28D9), Color(0xFFEDE9FE), Color(0xFFF5F3FF))
    NewsGalleryCategory.EVENT_AGENDA -> Triple(Color(0xFF0F766E), Color(0xFFCCFBF1), Color(0xFFF0FDFA))
}

@Composable
fun NewsPostMediaImage(
    path: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val drawableId = remember(path) { NewsGalleryStore.resolveDrawableRes(path) }
    if (drawableId != null) {
        Image(
            painter = painterResource(id = drawableId),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        val imageModel: Any = remember(path) {
            if (path.startsWith("http://", ignoreCase = true) || path.startsWith("https://", ignoreCase = true)) {
                path
            } else {
                File(path)
            }
        }
        AsyncImage(
            model = imageModel,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

@Composable
fun NewsPostHighlightCard(
    post: NewsGalleryPost,
    onOpenDetail: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleBookmark: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (fg, pillBg, tintBg) = newsCategoryStyle(post.category)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(
            width = if (post.isPinned) 1.5.dp else 1.dp,
            color = if (post.isPinned) Color(0xFFF59E0B) else Color(0xFFE6ECE8)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        onClick = onOpenDetail,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    StatusPill(post.category.shortLabel, fg, pillBg)
                    if (post.isPinned) {
                        StatusPill("TERPIN", Color(0xFF78350F), Color(0xFFFEF3C7))
                    }
                    if (post.status != NewsPublishStatus.PUBLISHED) {
                        StatusPill(post.status.label, StatusAlpha, StatusAlphaBg)
                    }
                }
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (post.isBookmarkedByMe) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = if (post.isBookmarkedByMe) "Hapus dari tersimpan" else "Simpan konten",
                        tint = if (post.isBookmarkedByMe) Color(0xFFB45309) else Color(0xFF64748B)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                val thumb = post.photoPaths.firstOrNull()
                if (thumb != null) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(tintBg)
                    ) {
                        NewsPostMediaImage(
                            path = thumb,
                            contentDescription = post.title,
                            contentScale = if (thumb.startsWith("drawable:")) ContentScale.Fit else ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(if (thumb.startsWith("drawable:")) 6.dp else 0.dp)
                        )
                        if (post.photoPaths.size > 1) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.68f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                            ) {
                                Text(
                                    text = "+${post.photoPaths.size - 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        } else if (post.category == NewsGalleryCategory.VIDEO_HIGHLIGHT) {
                            Icon(
                                imageVector = Icons.Filled.PlayCircleFilled,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(28.dp)
                            )
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = post.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (post.summary.isNotBlank()) {
                        Text(
                            text = post.summary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = post.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF475569),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = Color(0xFFF1F5F9))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${post.authorName.ifBlank { "Tim Sekolah" }} • ${post.targetClass}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF475569),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatTimestampShort(post.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Visibility,
                            contentDescription = "Jumlah pembaca",
                            tint = if (post.isReadByMe) Color(0xFF047857) else Color(0xFF94A3B8),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${post.viewsCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF64748B)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (post.isLikedByMe) Color(0xFFFFE4E6) else Color(0xFFF8FAFC),
                        border = BorderStroke(
                            1.dp,
                            if (post.isLikedByMe) Color(0xFFFECDD3) else Color(0xFFE2E8F0)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onToggleLike)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = if (post.isLikedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = "Apresiasi konten",
                                tint = if (post.isLikedByMe) Color(0xFFBE123C) else Color(0xFF64748B),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${post.likesCount}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (post.isLikedByMe) Color(0xFFBE123C) else Color(0xFF475569)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewsPostDetailSheet(
    post: NewsGalleryPost,
    school: SchoolTenant,
    viewerRole: NewsAudienceRole,
    onDismiss: () -> Unit,
    onMarkRead: (NewsGalleryPost) -> Unit,
    onToggleLike: (NewsGalleryPost) -> Unit,
    onToggleBookmark: (NewsGalleryPost) -> Unit,
    onTogglePin: (NewsGalleryPost) -> Unit,
    onApprovePublish: (NewsGalleryPost) -> Unit,
    onEditPost: (NewsGalleryPost) -> Unit,
    onDeletePost: (NewsGalleryPost) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var fullscreenPhotoIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(post.id) {
        onMarkRead(post)
    }

    val (fg, pillBg, tintBg) = newsCategoryStyle(post.category)
    val canEditOrDelete = viewerRole == NewsAudienceRole.SCHOOL_ADMIN ||
        (viewerRole == NewsAudienceRole.TEACHER && post.fromInfoBannerId.isBlank() && !post.id.startsWith("cal_"))

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = post.title,
        subtitle = "${post.category.title} • ${post.targetClass}"
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(post.category.shortLabel, fg, pillBg)
            StatusPill(post.status.label, if (post.status == NewsPublishStatus.PUBLISHED) StatusHadir else StatusAlpha, if (post.status == NewsPublishStatus.PUBLISHED) StatusHadirBg else StatusAlphaBg)
            if (post.isPinned) {
                StatusPill("Disematkan", Color(0xFF78350F), Color(0xFFFEF3C7))
            }
            if (post.achievementLevel.isNotBlank()) {
                StatusPill(post.achievementLevel, Color(0xFFC2410C), Color(0xFFFFEDD5))
            }
            StatusPill("T.A. ${post.academicYear} • ${post.semester}", StatusIzin, StatusIzinBg)
        }

        if (post.photoPaths.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(post.photoPaths) { idx, path ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = tintBg),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier
                            .width(if (post.photoPaths.size == 1) 280.dp else 210.dp)
                            .height(170.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { fullscreenPhotoIndex = idx }
                            .testTag("news_detail_photo_$idx")
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            NewsPostMediaImage(
                                path = path,
                                contentDescription = "${post.title} foto ${idx + 1}",
                                contentScale = if (path.startsWith("drawable:")) ContentScale.Fit else ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(if (path.startsWith("drawable:")) 12.dp else 0.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}/${post.photoPaths.size} • Perbesar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (post.studentCreatorName.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFFFF7ED),
                border = BorderStroke(1.dp, Color(0xFFFED7AA)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = Color(0xFFC2410C))
                    Text(
                        text = if (post.category == NewsGalleryCategory.ACHIEVEMENT) {
                            "Peraih Prestasi: ${post.studentCreatorName}"
                        } else {
                            "Kreator Karya: ${post.studentCreatorName}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9A3412)
                    )
                }
            }
        }

        if (post.summary.isNotBlank()) {
            Text(
                text = post.summary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = fg
            )
        }

        Text(
            text = post.body,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF1E293B)
        )

        if (post.videoUrl.isNotBlank()) {
            Button(
                onClick = {
                    runCatching {
                        val safeUrl = if (post.videoUrl.startsWith("http://") || post.videoUrl.startsWith("https://")) {
                            post.videoUrl
                        } else {
                            "https://${post.videoUrl}"
                        }
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                    }.onFailure {
                        onShowMessage("Tautan video tidak dapat dibuka: ${it.message}")
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFBE123C)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("news_detail_open_video_btn")
            ) {
                Icon(Icons.Filled.PlayCircleFilled, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Putar Video Sorotan (${post.videoDurationLabel.ifBlank { "Tautan" }})",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFF8FAFC),
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "Penulis: ${post.authorName.ifBlank { "Tim Sekolah" }} (${post.authorRole.ifBlank { "Sekolah" }})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Dipublikasikan ${formatTimestampShort(post.createdAt)} • ${post.viewsCount} kali dibaca • ${post.likesCount} apresiasi",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF64748B)
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilledTonalButton(
                onClick = { onToggleLike(post) },
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (post.isLikedByMe) Color(0xFFFFE4E6) else Color(0xFFF1F5F9),
                    contentColor = if (post.isLikedByMe) Color(0xFFBE123C) else Color(0xFF334155)
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("news_detail_like_btn")
            ) {
                Icon(
                    imageVector = if (post.isLikedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Apresiasi (${post.likesCount})", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            OutlinedButton(
                onClick = { onToggleBookmark(post) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("news_detail_bookmark_btn")
            ) {
                Icon(
                    imageVector = if (post.isBookmarkedByMe) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (post.isBookmarkedByMe) "Tersimpan" else "Simpan", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = {
                    val shareBody = buildString {
                        append("*[${post.category.title.uppercase()}]*\n")
                        append("*${post.title}*\n")
                        if (post.summary.isNotBlank()) append("${post.summary}\n")
                        append("\n${post.body}\n\n")
                        append("— ${school.name.ifBlank { "Portal Sekolah" }} (${post.targetClass})")
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, post.title)
                        putExtra(Intent.EXTRA_TEXT, shareBody)
                    }
                    context.startActivity(Intent.createChooser(intent, "Bagikan ke Wali / Grup Kelas"))
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("news_detail_share_text_btn")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Bagikan WA", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            Button(
                onClick = {
                    NewsBulletinPdfHelper.generateSinglePostPosterPdf(context, school, post)
                        .onSuccess { pdf ->
                            SchoolReportExportHelper.shareExportFile(
                                context = context,
                                file = pdf,
                                mimeType = "application/pdf",
                                chooserTitle = "Bagikan Poster PDF"
                            )
                        }
                        .onFailure { onShowMessage(it.message ?: "Gagal membuat poster PDF.") }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("news_detail_export_pdf_btn")
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Poster PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (canEditOrDelete) {
            HorizontalDivider()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (viewerRole == NewsAudienceRole.SCHOOL_ADMIN && post.status != NewsPublishStatus.PUBLISHED) {
                    Button(
                        onClick = { onApprovePublish(post) },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusHadir),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Setujui & Terbitkan")
                    }
                }
                OutlinedButton(
                    onClick = { onTogglePin(post) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (post.isPinned) "Lepas Pin" else "Pin di Atas")
                }
                OutlinedButton(
                    onClick = { onEditPost(post) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit")
                }
                OutlinedButton(
                    onClick = { onDeletePost(post) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAlpha),
                    border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.45f)),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Hapus")
                }
            }
        }
    }

    fullscreenPhotoIndex?.let { startIndex ->
        FullScreenPhotoViewerDialog(
            title = post.title,
            photoPaths = post.photoPaths,
            initialIndex = startIndex,
            onDismiss = { fullscreenPhotoIndex = null }
        )
    }
}

@Composable
fun FullScreenPhotoViewerDialog(
    title: String,
    photoPaths: List<String>,
    initialIndex: Int,
    onDismiss: () -> Unit
) {
    val safeStart = initialIndex.coerceIn(0, (photoPaths.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeStart, pageCount = { photoPaths.size })

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0F172A))
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                var scale by remember(page) { mutableFloatStateOf(1f) }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(page) {
                            detectTransformGestures { _, _, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 3.5f)
                            }
                        }
                ) {
                    NewsPostMediaImage(
                        path = photoPaths[page],
                        contentDescription = "$title foto ${page + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale
                            )
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 32.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${photoPaths.size}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Tutup galeri foto",
                            tint = Color(0xFF0F172A)
                        )
                    }
                }
            }
        }
    }
}
