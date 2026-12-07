package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LiaisonCategory
import com.example.data.model.LiaisonNote
import com.example.data.model.Student
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg

private data class LiaisonPastelPalette(
    val cardBg: Color,
    val cardBorder: Color,
    val accent: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val icon: ImageVector
)

private fun liaisonPastelPalette(category: LiaisonCategory): LiaisonPastelPalette = when (category) {
    LiaisonCategory.UMUM -> LiaisonPastelPalette(
        cardBg = Color(0xFFF1FCF5),
        cardBorder = Color(0xFFBBF7D0),
        accent = Color(0xFF059669),
        badgeBg = Color(0xFFDCFCE7),
        badgeText = Color(0xFF047857),
        icon = Icons.AutoMirrored.Filled.MenuBook
    )
    LiaisonCategory.TUGAS -> LiaisonPastelPalette(
        cardBg = Color(0xFFF0F7FF),
        cardBorder = Color(0xFFBFDBFE),
        accent = Color(0xFF0284C7),
        badgeBg = Color(0xFFDBEAFE),
        badgeText = Color(0xFF1D4ED8),
        icon = Icons.Filled.TaskAlt
    )
    LiaisonCategory.PRESTASI -> LiaisonPastelPalette(
        cardBg = Color(0xFFFFFCF0),
        cardBorder = Color(0xFFFDE68A),
        accent = Color(0xFFD97706),
        badgeBg = Color(0xFFFEF3C7),
        badgeText = Color(0xFFB45309),
        icon = Icons.Filled.EmojiEvents
    )
    LiaisonCategory.PERHATIAN -> LiaisonPastelPalette(
        cardBg = Color(0xFFFFF4F6),
        cardBorder = Color(0xFFFECDD3),
        accent = Color(0xFFE11D48),
        badgeBg = Color(0xFFFFE4E6),
        badgeText = Color(0xFFBE123C),
        icon = Icons.Filled.NotificationsActive
    )
}

@Composable
fun LiaisonScreen(
    schoolName: String = "SDN Nusantara 01",
    className: String = "Kelas 5A",
    isAuthenticated: Boolean = false,
    studentsState: UiState<List<Student>>,
    notesState: UiState<List<LiaisonNote>>,
    onAddNote: (studentId: String, studentName: String, category: LiaisonCategory, title: String, content: String) -> Unit,
    onToggleAck: (LiaisonNote) -> Unit,
    onDeleteNote: (String) -> Unit,
    onCloudActionClick: () -> Unit = {}
) {
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()

    var selectedCategory by remember { mutableStateOf<LiaisonCategory?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val confirmedCount = remember(notes) { notes.count { it.parentAck } }
    val pendingCount = remember(notes) { notes.count { !it.parentAck } }

    val filteredNotes = remember(notes, selectedCategory) {
        if (selectedCategory == null) notes else notes.filter { it.category == selectedCategory?.name }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Attractive Gojek-Inspired Gradient Header + Pastel Summary Strip
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(225.dp)
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color(0xFF006629),
                                    0.52f to MaterialTheme.colorScheme.primary,
                                    0.82f to EmeraldBright.copy(alpha = 0.56f),
                                    1.0f to MaterialTheme.colorScheme.background
                                )
                            )
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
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
                                    color = Color.White,
                                    border = BorderStroke(2.dp, Color(0xFFBBF7D0)),
                                    shadowElevation = 3.dp,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_menu_penghubung),
                                            contentDescription = "Ikon Buku Penghubung",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Buku Penghubung",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            shadow = Shadow(
                                                color = Color(0xFF003D18).copy(alpha = 0.48f),
                                                offset = Offset(0f, 2f),
                                                blurRadius = 6f
                                            )
                                        ),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$schoolName • $className",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFFD1FAE5),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.22f),
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onCloudActionClick)
                                    .testTag(if (isAuthenticated) "liaison_sign_out_button" else "liaison_cloud_sync_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isAuthenticated) Icons.AutoMirrored.Filled.Logout else Icons.Filled.CloudUpload,
                                        contentDescription = if (isAuthenticated) "Keluar cloud" else "Sinkron Cloud",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // Elevated Overview Summary Card with 3 Soft Pastel Pills
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xFFDCFCE7)
                                    ) {
                                        Text(
                                            text = "Digital",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF047857),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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
                                        bg = Color(0xFFF0FDF4),
                                        border = Color(0xFFBBF7D0),
                                        valueColor = Color(0xFF059669),
                                        onClick = { selectedCategory = null },
                                        modifier = Modifier.weight(1f)
                                    )
                                    LiaisonSummaryPill(
                                        label = "Terkonfirmasi",
                                        value = "$confirmedCount",
                                        bg = Color(0xFFEFF6FF),
                                        border = Color(0xFFBFDBFE),
                                        valueColor = Color(0xFF1D4ED8),
                                        onClick = { selectedCategory = null },
                                        modifier = Modifier.weight(1f)
                                    )
                                    LiaisonSummaryPill(
                                        label = "Menunggu",
                                        value = "$pendingCount",
                                        bg = Color(0xFFFFFBEB),
                                        border = Color(0xFFFDE68A),
                                        valueColor = Color(0xFFB45309),
                                        onClick = { selectedCategory = null },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Soft-Pastel Horizontal Category Filter Chips (unclipped padding)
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
                                containerColor = Color(0xFFF8FAFC),
                                labelColor = Color(0xFF475569),
                                selectedContainerColor = Color(0xFFDCFCE7),
                                selectedLabelColor = Color(0xFF047857)
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = Color(0xFFE2E8F0),
                                selectedBorderColor = Color(0xFF86EFAC)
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

            // 3. Soft-Pastel Note Cards or Friendly Empty State
            if (filteredNotes.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        EmptyStatePanel(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            title = "Belum Ada Catatan Penghubung",
                            message = "Ketuk tombol + di pojok kanan bawah untuk menulis catatan tugas, prestasi, atau pengingat bagi orang tua."
                        )
                    }
                }
            } else {
                items(filteredNotes, key = { it.id }) { note ->
                    val cat = LiaisonCategory.fromRaw(note.category)
                    val palette = liaisonPastelPalette(cat)
                    val isAllClass = note.studentId == "all_class"

                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.cardBg),
                        border = BorderStroke(1.2.dp, palette.cardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
                            // Top Row: Category Badge + Timestamp + Delete Icon
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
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
                                        color = Color(0xFF64748B)
                                    )
                                }

                                IconButton(
                                    onClick = { onDeleteNote(note.id) },
                                    modifier = Modifier
                                        .size(36.dp)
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
                                color = Color.White.copy(alpha = 0.78f),
                                border = BorderStroke(0.8.dp, palette.cardBorder.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = note.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF334155),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }

                            // Parent Acknowledgement Status Chip
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FilterChip(
                                    selected = note.parentAck,
                                    onClick = { onToggleAck(note) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (note.parentAck) Icons.Filled.CheckCircle else Icons.Filled.Schedule,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = if (note.parentAck) "Sudah Dikonfirmasi Orang Tua" else "Menunggu Konfirmasi Wali",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = StatusSakitBg,
                                        labelColor = StatusSakit,
                                        iconColor = StatusSakit,
                                        selectedContainerColor = StatusHadirBg,
                                        selectedLabelColor = StatusHadir,
                                        selectedLeadingIconColor = StatusHadir
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = note.parentAck,
                                        borderColor = StatusSakit.copy(alpha = 0.35f),
                                        selectedBorderColor = StatusHadir.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier.testTag("toggle_ack_${note.id}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Floating Circular "+" Action Button (bottom-end)
        Surface(
            shape = CircleShape,
            shadowElevation = 8.dp,
            border = BorderStroke(2.dp, Color.White),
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
                        Brush.verticalGradient(
                            colors = listOf(
                                EmeraldBright,
                                MaterialTheme.colorScheme.primary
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
            onConfirm = { stId, stName, cat, title, content ->
                onAddNote(stId, stName, cat, title, content)
                showCreateDialog = false
            }
        )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddLiaisonDialog(
    students: List<Student>,
    onDismiss: () -> Unit,
    onConfirm: (studentId: String, studentName: String, category: LiaisonCategory, title: String, content: String) -> Unit
) {
    val allTarget = Pair("all_class", "Semua Siswa (Pengumuman Kelas)")
    val options = remember(students) {
        listOf(allTarget) + students.map { it.id to it.name }
    }
    var selectedTarget by remember { mutableStateOf(options.first()) }
    var targetExpanded by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(LiaisonCategory.UMUM) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Tulis Buku Penghubung",
        subtitle = "Kirim pengumuman kelas atau catatan khusus ke orang tua murid"
    ) {
        ExposedDropdownMenuBox(
            expanded = targetExpanded,
            onExpandedChange = { targetExpanded = it }
        ) {
            OutlinedTextField(
                value = selectedTarget.second,
                onValueChange = {},
                readOnly = true,
                label = { Text("Penerima") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = targetExpanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
            )
            ExposedDropdownMenu(
                expanded = targetExpanded,
                onDismissRequest = { targetExpanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.second) },
                        onClick = {
                            selectedTarget = option
                            targetExpanded = false
                        }
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            LiaisonCategory.entries.forEach { cat ->
                val palette = liaisonPastelPalette(cat)
                val isSelected = selectedCategory == cat
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedCategory = cat },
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
                            text = cat.label,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = palette.cardBg,
                        labelColor = Color(0xFF334155),
                        selectedContainerColor = palette.badgeBg,
                        selectedLabelColor = palette.badgeText
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = palette.cardBorder,
                        selectedBorderColor = palette.accent
                    )
                )
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Judul Catatan") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("liaison_input_title")
        )

        OutlinedTextField(
            value = content,
            onValueChange = { content = it },
            label = { Text("Isi Catatan untuk Orang Tua") },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("liaison_input_content")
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
                    onConfirm(selectedTarget.first, selectedTarget.second, selectedCategory, title, content)
                },
                enabled = title.isNotBlank() && content.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("liaison_submit_button")
            ) {
                Text("Kirim Catatan")
            }
        }
    }
}
