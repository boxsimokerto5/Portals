package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.liaison.LiaisonFeatureHelpers
import com.example.data.model.LiaisonAckRecord
import com.example.data.model.LiaisonCategory
import com.example.data.model.LiaisonNote
import com.example.data.model.LiaisonReply
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg

private enum class LiaisonStatusFilter(val label: String) {
    ALL("Semua Status"),
    PENDING("Menunggu"),
    CONFIRMED("Terkonfirmasi"),
    HIGHLIGHT("Pin & Pop-up")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiaisonScreen(
    schoolName: String = "SDN Nusantara 01",
    className: String = "Kelas 5A",
    teacherName: String = "Wali Kelas",
    schoolTenant: SchoolTenant = SchoolTenant(name = schoolName),
    isAuthenticated: Boolean = false,
    studentsState: UiState<List<Student>>,
    notesState: UiState<List<LiaisonNote>>,
    repliesByNote: Map<String, List<LiaisonReply>> = emptyMap(),
    acksByNote: Map<String, List<LiaisonAckRecord>> = emptyMap(),
    onAddNote: (
        studentId: String,
        studentName: String,
        category: LiaisonCategory,
        title: String,
        content: String,
        isPinned: Boolean,
        showPopup: Boolean,
        dueDateKey: String,
        checklistItems: List<String>,
        attachmentBytes: Pair<ByteArray, String>?
    ) -> Unit,
    onToggleAck: (LiaisonNote) -> Unit,
    onTogglePin: (LiaisonNote) -> Unit = {},
    onTogglePopup: (LiaisonNote) -> Unit = {},
    onSendReply: (note: LiaisonNote, message: String, attachmentBytes: Pair<ByteArray, String>?) -> Unit = { _, _, _ -> },
    onDeleteNote: (String) -> Unit,
    onShowFeedback: (String) -> Unit = {},
    onCloudActionClick: () -> Unit = {}
) {
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()

    var selectedCategory by remember { mutableStateOf<LiaisonCategory?>(null) }
    var statusFilter by remember { mutableStateOf(LiaisonStatusFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showExportPdfSheet by remember { mutableStateOf(false) }
    var activeDetailNoteId by remember { mutableStateOf<String?>(null) }
    var activeReceiptNoteId by remember { mutableStateOf<String?>(null) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    val confirmedCount = remember(notes, acksByNote) {
        notes.count { n -> n.parentAck || acksByNote[n.id].orEmpty().any { it.acknowledged } }
    }
    val pendingCount = remember(notes, confirmedCount) {
        (notes.size - confirmedCount).coerceAtLeast(0)
    }

    val filteredNotes = remember(notes, selectedCategory, statusFilter, searchQuery, acksByNote) {
        val query = searchQuery.trim().lowercase()
        notes.filter { note ->
            val matchCategory = selectedCategory == null || note.category == selectedCategory?.name
            val isConfirmed = note.parentAck || acksByNote[note.id].orEmpty().any { it.acknowledged }
            val matchStatus = when (statusFilter) {
                LiaisonStatusFilter.ALL -> true
                LiaisonStatusFilter.PENDING -> !isConfirmed
                LiaisonStatusFilter.CONFIRMED -> isConfirmed
                LiaisonStatusFilter.HIGHLIGHT -> note.isPinned || note.showPopup
            }
            val matchSearch = query.isEmpty() ||
                note.title.lowercase().contains(query) ||
                note.content.lowercase().contains(query) ||
                note.studentName.lowercase().contains(query)
            matchCategory && matchStatus && matchSearch
        }.sortedWith(
            compareByDescending<LiaisonNote> { it.isPinned }
                .thenByDescending { it.createdAt ?: 0L }
        )
    }

    val activeDetailNote = remember(notes, activeDetailNoteId) {
        activeDetailNoteId?.let { id -> notes.firstOrNull { it.id == id } }
    }
    val activeReceiptNote = remember(notes, activeReceiptNoteId) {
        activeReceiptNoteId?.let { id -> notes.firstOrNull { it.id == id } }
    }

    val warmCreamBg = Color(0xFFFDFCFB)
    val warmHeroStart = Color(0xFF047857)
    val warmHeroMid = Color(0xFF0F766E)
    val warmHeroEnd = Color(0xFFB45309)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(warmCreamBg)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Warm Emerald-to-Amber Curved Hero Header + Elevated Summary Card
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        warmHeroStart,
                                        warmHeroMid,
                                        warmHeroEnd
                                    )
                                )
                            )
                    ) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                            color = warmCreamBg,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(26.dp)
                        ) {}
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.96f),
                                    border = BorderStroke(2.dp, Color(0xFFFDE68A)),
                                    shadowElevation = 3.dp,
                                    modifier = Modifier.size(50.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_menu_penghubung),
                                            contentDescription = "Ikon Buku Penghubung",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(36.dp)
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Buku Penghubung",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$schoolName • $className",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFFDE68A),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.96f),
                                    shadowElevation = 3.dp,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable { showExportPdfSheet = true }
                                        .testTag("liaison_export_pdf_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.PictureAsPdf,
                                            contentDescription = "Ekspor PDF Buku Penghubung",
                                            tint = Color(0xFF047857),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.96f),
                                    shadowElevation = 3.dp,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable(onClick = onCloudActionClick)
                                        .testTag(if (isAuthenticated) "liaison_sign_out_button" else "liaison_cloud_sync_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isAuthenticated) Icons.AutoMirrored.Filled.Logout else Icons.Filled.CloudUpload,
                                            contentDescription = if (isAuthenticated) "Keluar cloud" else "Sinkron Cloud",
                                            tint = if (isAuthenticated) Color(0xFFB45309) else Color(0xFF0F172A),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Elevated Overview Summary Card with 3 Soft Pastel Pills
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, Color(0xFFE6ECE8)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                            modifier = Modifier.fillMaxWidth()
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
                                        text = "Catatan Harian & Konfirmasi Wali",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F172A)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xFFFEF3C7)
                                    ) {
                                        Text(
                                            text = "2 Arah",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF78350F),
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    LiaisonSummaryPill(
                                        label = "Total Catatan",
                                        value = "${notes.size}",
                                        bg = Color(0xFFECFDF5),
                                        border = Color(0xFFA7F3D0),
                                        valueColor = Color(0xFF047857),
                                        onClick = { statusFilter = LiaisonStatusFilter.ALL; selectedCategory = null },
                                        modifier = Modifier.weight(1f)
                                    )
                                    LiaisonSummaryPill(
                                        label = "Terkonfirmasi",
                                        value = "$confirmedCount",
                                        bg = Color(0xFFF0F9FF),
                                        border = Color(0xFFBAE6FD),
                                        valueColor = Color(0xFF0369A1),
                                        onClick = { statusFilter = LiaisonStatusFilter.CONFIRMED },
                                        modifier = Modifier.weight(1f)
                                    )
                                    LiaisonSummaryPill(
                                        label = "Menunggu",
                                        value = "$pendingCount",
                                        bg = Color(0xFFFFFBEB),
                                        border = Color(0xFFFDE68A),
                                        valueColor = Color(0xFFB45309),
                                        onClick = { statusFilter = LiaisonStatusFilter.PENDING },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Search Bar + Status Filter
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari judul, isi catatan, atau nama siswa...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Bersihkan pencarian")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("liaison_search_input")
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(LiaisonStatusFilter.entries) { st ->
                            val selected = statusFilter == st
                            FilterChip(
                                selected = selected,
                                onClick = { statusFilter = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                }
            }

            // 3. Soft-Pastel Horizontal Category Filter Chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        val isSelected = selectedCategory == null
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategory = null },
                            label = {
                                Text(
                                    text = "Semua (${notes.size})",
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

                    items(LiaisonCategory.entries) { category ->
                        val isSelected = selectedCategory == category
                        val palette = liaisonPastelPalette(category)
                        val count = notes.count { it.category == category.name }
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedCategory = if (isSelected) null else category
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = palette.icon,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (count > 0) "${category.label} ($count)" else category.label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = palette.cardBg.copy(alpha = 0.72f),
                                labelColor = Color(0xFF334155),
                                selectedContainerColor = palette.badgeBg,
                                selectedLabelColor = palette.badgeText
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = palette.cardBorder.copy(alpha = 0.7f),
                                selectedBorderColor = palette.accent.copy(alpha = 0.55f)
                            )
                        )
                    }
                }
            }

            // 4. Soft-Pastel Note Cards or Friendly Empty State
            if (filteredNotes.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        EmptyStatePanel(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            title = if (notes.isEmpty()) "Belum Ada Catatan Penghubung" else "Tidak Ada Catatan Sesuai Filter",
                            message = if (notes.isEmpty()) {
                                "Ketuk tombol + di pojok kanan bawah untuk menulis catatan tugas, prestasi, atau pengingat bagi orang tua."
                            } else {
                                "Coba ubah kata kunci pencarian atau pilih filter status dan kategori lainnya."
                            }
                        )
                    }
                }
            } else {
                items(filteredNotes, key = { it.id }) { note ->
                    val cat = LiaisonCategory.fromRaw(note.category)
                    val palette = liaisonPastelPalette(cat)
                    val isAllClass = note.studentId == "all_class"
                    val noteReplies = repliesByNote[note.id].orEmpty()
                    val noteAcks = acksByNote[note.id].orEmpty()
                    val replyCount = maxOf(note.replyCount, noteReplies.size)
                    val confirmedWaliCount = if (isAllClass) {
                        maxOf(note.ackCount, noteAcks.count { it.acknowledged })
                    } else {
                        if (note.parentAck || noteAcks.any { it.acknowledged }) 1 else 0
                    }
                    val totalTarget = if (isAllClass) maxOf(students.size, confirmedWaliCount) else 1
                    val deadlineInfo = LiaisonFeatureHelpers.evaluateDeadlineStatus(note.dueDateKey)

                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.cardBg),
                        border = BorderStroke(
                            width = if (note.isPinned) 1.8.dp else 1.2.dp,
                            color = if (note.isPinned) Color(0xFFF59E0B) else palette.cardBorder
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = if (note.isPinned) 4.dp else 2.dp),
                        onClick = { activeDetailNoteId = note.id },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("liaison_note_card_${note.id}")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            // Top Row: Category Badge + Timestamp + Pin & Delete Icons
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = palette.badgeBg
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = palette.icon,
                                                contentDescription = null,
                                                tint = palette.badgeText,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = cat.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.badgeText
                                            )
                                        }
                                    }
                                    Text(
                                        text = formatTimestampShort(note.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF64748B),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onTogglePin(note) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("pin_liaison_${note.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                            contentDescription = if (note.isPinned) "Lepas sematkan catatan" else "Sematkan catatan",
                                            tint = if (note.isPinned) Color(0xFFD97706) else Color(0xFF64748B),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteNote(note.id) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("delete_liaison_${note.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Hapus catatan",
                                            tint = Color(0xFF64748B),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // Feature badges (Pinned, Pop-up, Deadline, Checklist)
                            if (note.isPinned || note.showPopup || deadlineInfo != null || note.checklistItems.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (note.isPinned) {
                                        LiaisonMiniBadge(
                                            icon = Icons.Filled.PushPin,
                                            text = "Disematkan",
                                            fg = Color(0xFF92400E),
                                            bg = Color(0xFFFEF3C7)
                                        )
                                    }
                                    if (note.showPopup) {
                                        LiaisonMiniBadge(
                                            icon = Icons.Filled.NotificationsActive,
                                            text = "Pop-up Wali",
                                            fg = Color(0xFFBE123C),
                                            bg = Color(0xFFFFE4E6)
                                        )
                                    }
                                    if (deadlineInfo != null) {
                                        val (dLabel, urgency) = deadlineInfo
                                        LiaisonMiniBadge(
                                            icon = Icons.Filled.Event,
                                            text = dLabel,
                                            fg = when (urgency) {
                                                2 -> Color(0xFFBE123C)
                                                1 -> Color(0xFFB45309)
                                                else -> palette.accent
                                            },
                                            bg = when (urgency) {
                                                2 -> Color(0xFFFFE4E6)
                                                1 -> Color(0xFFFEF3C7)
                                                else -> palette.badgeBg
                                            }
                                        )
                                    }
                                    if (note.checklistItems.isNotEmpty()) {
                                        LiaisonMiniBadge(
                                            icon = Icons.Filled.Checklist,
                                            text = "${note.checklistItems.size} Perlengkapan",
                                            fg = Color(0xFF1D4ED8),
                                            bg = Color(0xFFDBEAFE)
                                        )
                                    }
                                }
                            }

                            // Title & Recipient Pill
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isAllClass) Icons.Filled.Groups else Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Untuk: ${note.studentName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.accent
                                    )
                                }
                            }

                            // Crisp Inner White Surface for Easy Reading
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.82f),
                                border = BorderStroke(0.8.dp, palette.cardBorder.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = note.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFF334155)
                                    )
                                    if (note.attachmentUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = note.attachmentUrl,
                                            contentDescription = "Foto lampiran ${note.title}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(145.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { previewImageUrl = note.attachmentUrl }
                                        )
                                    }
                                }
                            }

                            // Latest Reply Preview
                            val lastReply = noteReplies.lastOrNull()
                            val lastPreviewText = lastReply?.message ?: note.lastReplyPreview
                            val lastPreviewAuthor = lastReply?.senderName ?: note.lastReplyAuthor
                            if (lastPreviewText.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Chat,
                                            contentDescription = null,
                                            tint = Color(0xFF047857),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = lastPreviewAuthor.ifBlank { "Balasan terbaru" },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF047857),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = lastPreviewText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFF334155),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // Bottom Actions: Read Receipt Summary + Reply Button
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val isConfirmed = confirmedWaliCount > 0
                                FilterChip(
                                    selected = isConfirmed,
                                    onClick = {
                                        if (isAllClass || noteAcks.isNotEmpty()) {
                                            activeReceiptNoteId = note.id
                                        } else {
                                            onToggleAck(note)
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isConfirmed) Icons.Filled.CheckCircle else Icons.Filled.Schedule,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        val ackLabel = if (isAllClass) {
                                            "Dibaca $confirmedWaliCount/$totalTarget wali"
                                        } else if (isConfirmed) {
                                            "Dikonfirmasi Wali"
                                        } else {
                                            "Menunggu Wali"
                                        }
                                        Text(
                                            text = ackLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = StatusSakitBg,
                                        labelColor = StatusSakit,
                                        iconColor = StatusSakit,
                                        selectedContainerColor = Color(0xFFECFDF5),
                                        selectedLabelColor = Color(0xFF047857),
                                        selectedLeadingIconColor = Color(0xFF047857)
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isConfirmed,
                                        borderColor = StatusSakit.copy(alpha = 0.35f),
                                        selectedBorderColor = Color(0xFF047857).copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("toggle_ack_${note.id}")
                                )

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF047857),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { activeDetailNoteId = note.id }
                                        .testTag("liaison_reply_btn_${note.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Chat,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (replyCount > 0) "Balas ($replyCount)" else "Balas / Detail",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Floating Circular "+" Action Button (bottom-end)
        Surface(
            shape = CircleShape,
            shadowElevation = 8.dp,
            border = BorderStroke(2.dp, Color(0xFFFDE68A)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp)
                .size(60.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable { showCreateDialog = true }
                .testTag("add_liaison_button")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                warmHeroStart,
                                warmHeroMid,
                                warmHeroEnd
                            )
                        )
                    )
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Tulis catatan buku penghubung",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }

    if (showCreateDialog) {
        AddLiaisonDialog(
            students = students,
            onDismiss = { showCreateDialog = false },
            onShowError = onShowFeedback,
            onConfirm = { stId, stName, cat, title, content, pinned, popup, due, checklist, photoBytes ->
                onAddNote(stId, stName, cat, title, content, pinned, popup, due, checklist, photoBytes)
                showCreateDialog = false
            }
        )
    }

    if (activeDetailNote != null) {
        LiaisonNoteDetailSheet(
            note = activeDetailNote,
            replies = repliesByNote[activeDetailNote.id].orEmpty(),
            acks = acksByNote[activeDetailNote.id].orEmpty(),
            students = students,
            onDismiss = { activeDetailNoteId = null },
            onTogglePin = onTogglePin,
            onTogglePopup = onTogglePopup,
            onOpenReadReceipts = { n ->
                activeDetailNoteId = null
                activeReceiptNoteId = n.id
            },
            onSendReply = { message, bytes ->
                onSendReply(activeDetailNote, message, bytes)
            },
            onPreviewImage = { url -> previewImageUrl = url },
            onShowFeedback = onShowFeedback
        )
    }

    if (activeReceiptNote != null) {
        LiaisonReadReceiptsSheet(
            note = activeReceiptNote,
            students = students,
            acks = acksByNote[activeReceiptNote.id].orEmpty(),
            onDismiss = { activeReceiptNoteId = null },
            onShowFeedback = onShowFeedback
        )
    }

    if (showExportPdfSheet) {
        LiaisonExportPdfSheet(
            school = schoolTenant,
            className = className,
            teacherName = teacherName,
            students = students,
            notes = notes,
            repliesByNote = repliesByNote,
            acksByNote = acksByNote,
            onDismiss = { showExportPdfSheet = false },
            onShowFeedback = onShowFeedback
        )
    }

    if (!previewImageUrl.isNullOrBlank()) {
        LiaisonImagePreviewDialog(
            imageUrl = previewImageUrl!!,
            onDismiss = { previewImageUrl = null }
        )
    }
}

@Composable
internal fun LiaisonMiniBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    fg: Color,
    bg: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LiaisonSummaryPill(
    label: String,
    value: String,
    bg: Color,
    border: Color,
    valueColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF475569),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
