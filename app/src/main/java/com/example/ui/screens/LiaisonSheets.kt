package com.example.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.export.LiaisonPdfExportHelper
import com.example.data.export.SchoolReportExportHelper
import com.example.data.liaison.LiaisonFeatureHelpers
import com.example.data.model.ChatSenderRole
import com.example.data.model.LiaisonAckRecord
import com.example.data.model.LiaisonCategory
import com.example.data.model.LiaisonNote
import com.example.data.model.LiaisonReply
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StudentPhotoHelper
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg
import java.io.File

internal data class LiaisonPastelPalette(
    val cardBg: Color,
    val cardBorder: Color,
    val accent: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val icon: ImageVector
)

internal fun liaisonPastelPalette(category: LiaisonCategory): LiaisonPastelPalette = when (category) {
    LiaisonCategory.UMUM -> LiaisonPastelPalette(
        cardBg = Color(0xFFECFDF5),
        cardBorder = Color(0xFFA7F3D0),
        accent = Color(0xFF047857),
        badgeBg = Color(0xFFD1FAE5),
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AddLiaisonDialog(
    students: List<Student>,
    onDismiss: () -> Unit,
    onShowError: (String) -> Unit = {},
    onConfirm: (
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
    ) -> Unit
) {
    val context = LocalContext.current
    val allTarget = Pair("all_class", "Semua Siswa (Pengumuman Kelas)")
    val options = remember(students) {
        listOf(allTarget) + students.sortedBy { it.name.lowercase() }.map { it.id to it.name }
    }
    var selectedTarget by remember { mutableStateOf(options.first()) }
    var targetExpanded by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(LiaisonCategory.UMUM) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var dueDateKey by remember { mutableStateOf("") }
    var checklistItems by remember { mutableStateOf<List<String>>(emptyList()) }
    var checklistDraft by remember { mutableStateOf("") }
    var isPinned by remember { mutableStateOf(false) }
    var showPopup by remember { mutableStateOf(false) }
    var attachmentBytes by remember { mutableStateOf<Pair<ByteArray, String>?>(null) }

    val attachmentPreviewBitmap = remember(attachmentBytes) {
        attachmentBytes?.first?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            StudentPhotoHelper.readAndCompressStudentPhoto(context, uri, maxDimensionPx = 1080, quality = 82)
                .onSuccess { pair -> attachmentBytes = pair }
                .onFailure { err -> onShowError(err.message ?: "Gagal membaca foto lampiran.") }
        }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Tulis Buku Penghubung",
        subtitle = "Lengkap dengan template cepat, tenggat, daftar bawaan, foto & pop-up wali"
    ) {
        // Quick Templates
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Template Cepat",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                LiaisonFeatureHelpers.DEFAULT_TEMPLATES.forEach { tpl ->
                    val palette = liaisonPastelPalette(tpl.category)
                    FilterChip(
                        selected = title == tpl.defaultTitle,
                        onClick = {
                            selectedCategory = tpl.category
                            title = tpl.defaultTitle
                            content = tpl.defaultContent
                            checklistItems = tpl.defaultChecklist
                            showPopup = tpl.defaultShowPopup
                            if (tpl.targetAllClass) {
                                selectedTarget = allTarget
                            }
                            if (tpl.category == LiaisonCategory.TUGAS && dueDateKey.isBlank()) {
                                dueDateKey = LiaisonFeatureHelpers.dateKeyDaysFromToday(1)
                            }
                        },
                        leadingIcon = {
                            Icon(palette.icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(tpl.label) },
                        modifier = Modifier.testTag("liaison_tpl_${tpl.id}")
                    )
                }
            }
        }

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

        // Deadline Presets + Input
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Event, contentDescription = null, tint = Color(0xFF047857), modifier = Modifier.size(16.dp))
                Text(
                    text = "Tenggat / Jadwal (Opsional)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            val tomorrow = remember { LiaisonFeatureHelpers.dateKeyDaysFromToday(1) }
            val twoDays = remember { LiaisonFeatureHelpers.dateKeyDaysFromToday(2) }
            val friday = remember { LiaisonFeatureHelpers.nextFridayDateKey() }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = dueDateKey.isBlank(),
                    onClick = { dueDateKey = "" },
                    label = { Text("Tanpa Tenggat") }
                )
                FilterChip(
                    selected = dueDateKey == tomorrow,
                    onClick = { dueDateKey = tomorrow },
                    label = { Text("Besok") }
                )
                FilterChip(
                    selected = dueDateKey == twoDays,
                    onClick = { dueDateKey = twoDays },
                    label = { Text("Lusa") }
                )
                FilterChip(
                    selected = dueDateKey == friday,
                    onClick = { dueDateKey = friday },
                    label = { Text("Jumat") }
                )
            }
            if (dueDateKey.isNotBlank()) {
                OutlinedTextField(
                    value = dueDateKey,
                    onValueChange = { dueDateKey = it.take(10) },
                    label = { Text("Tanggal Tenggat (YYYY-MM-DD)") },
                    supportingText = {
                        val pretty = LiaisonFeatureHelpers.formatDueDateLabel(dueDateKey)
                        if (pretty.isNotBlank()) Text("Terjadwal: $pretty")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("liaison_input_duedate")
                )
            }
        }

        // Supplies / Checklist Builder
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Checklist, contentDescription = null, tint = Color(0xFF0284C7), modifier = Modifier.size(16.dp))
                Text(
                    text = "Checklist Perlengkapan / Tugas (${checklistItems.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                LiaisonFeatureHelpers.QUICK_CHECKLIST_PRESETS.forEach { preset ->
                    val alreadyAdded = checklistItems.any { it.equals(preset, ignoreCase = true) }
                    FilterChip(
                        selected = alreadyAdded,
                        onClick = {
                            checklistItems = if (alreadyAdded) {
                                checklistItems.filterNot { it.equals(preset, ignoreCase = true) }
                            } else {
                                checklistItems + preset
                            }
                        },
                        label = { Text(preset) }
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = checklistDraft,
                    onValueChange = { checklistDraft = it },
                    placeholder = { Text("Tambah item bawaan / tugas...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("liaison_checklist_input")
                )
                Button(
                    onClick = {
                        val clean = checklistDraft.trim()
                        if (clean.isNotEmpty() && checklistItems.none { it.equals(clean, ignoreCase = true) }) {
                            checklistItems = checklistItems + clean
                            checklistDraft = ""
                        }
                    },
                    enabled = checklistDraft.isNotBlank(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("liaison_checklist_add_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Tambah item checklist")
                }
            }
            if (checklistItems.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    checklistItems.forEach { item ->
                        InputChip(
                            selected = true,
                            onClick = { checklistItems = checklistItems - item },
                            label = { Text(item) },
                            trailingIcon = {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Hapus $item",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }
        }

        // Photo Attachment Picker
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("liaison_pick_photo_btn")
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (attachmentBytes == null) "Lampirkan Foto (Opsional)" else "Ganti Foto")
                }
                if (attachmentBytes != null) {
                    OutlinedButton(
                        onClick = { attachmentBytes = null },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Hapus Foto")
                    }
                }
            }
            if (attachmentPreviewBitmap != null) {
                Image(
                    bitmap = attachmentPreviewBitmap,
                    contentDescription = "Pratinjau foto lampiran",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }
        }

        // Pop-up & Pin Options
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tampilkan Pop-up di Akun Wali", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Muncul otomatis saat orang tua membuka aplikasi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = showPopup,
                        onCheckedChange = { showPopup = it },
                        modifier = Modifier.testTag("liaison_switch_popup")
                    )
                }
                HorizontalDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sematkan di Atas (Pin)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Catatan penting tetap berada di urutan teratas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = isPinned,
                        onCheckedChange = { isPinned = it },
                        modifier = Modifier.testTag("liaison_switch_pin")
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
                Text("Batal")
            }
            Button(
                onClick = {
                    onConfirm(
                        selectedTarget.first,
                        selectedTarget.second,
                        selectedCategory,
                        title,
                        content,
                        isPinned,
                        showPopup,
                        dueDateKey,
                        checklistItems,
                        attachmentBytes
                    )
                },
                enabled = title.isNotBlank() && content.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF047857),
                    contentColor = Color.White
                ),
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

@Composable
internal fun LiaisonNoteDetailSheet(
    note: LiaisonNote,
    replies: List<LiaisonReply>,
    acks: List<LiaisonAckRecord>,
    students: List<Student>,
    onDismiss: () -> Unit,
    onTogglePin: (LiaisonNote) -> Unit,
    onTogglePopup: (LiaisonNote) -> Unit,
    onOpenReadReceipts: (LiaisonNote) -> Unit,
    onSendReply: (message: String, attachmentBytes: Pair<ByteArray, String>?) -> Unit,
    onPreviewImage: (String) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val cat = LiaisonCategory.fromRaw(note.category)
    val palette = liaisonPastelPalette(cat)

    var replyText by remember { mutableStateOf("") }
    var replyPhotoBytes by remember { mutableStateOf<Pair<ByteArray, String>?>(null) }

    val replyPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            StudentPhotoHelper.readAndCompressStudentPhoto(context, uri, maxDimensionPx = 960, quality = 82)
                .onSuccess { replyPhotoBytes = it }
                .onFailure { onShowFeedback(it.message ?: "Gagal memilih foto balasan.") }
        }
    }

    val teacherQuickSuggestions = remember {
        listOf(
            "Terima kasih konfirmasinya, Ayah/Bunda.",
            "Sudah kami catat dan pantau di kelas.",
            "Silakan lengkapi perlengkapan sesuai jadwal ya."
        )
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = note.title,
        subtitle = "${cat.label} • Untuk: ${note.studentName} • ${formatTimestampShort(note.createdAt)}"
    ) {
        // Quick Action Pills: Pin, Popup, Read Receipts
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = note.isPinned,
                onClick = { onTogglePin(note) },
                leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(if (note.isPinned) "Disematkan" else "Sematkan") },
                modifier = Modifier.testTag("detail_toggle_pin_btn")
            )
            FilterChip(
                selected = note.showPopup,
                onClick = { onTogglePopup(note) },
                leadingIcon = { Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(if (note.showPopup) "Pop-up Aktif" else "Aktifkan Pop-up") },
                modifier = Modifier.testTag("detail_toggle_popup_btn")
            )
            val confirmedCount = if (note.studentId == "all_class") {
                maxOf(note.ackCount, acks.count { it.acknowledged })
            } else {
                if (note.parentAck || acks.any { it.acknowledged }) 1 else 0
            }
            val totalTarget = if (note.studentId == "all_class") maxOf(students.size, confirmedCount) else 1
            FilterChip(
                selected = false,
                onClick = { onOpenReadReceipts(note) },
                leadingIcon = { Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusHadir, modifier = Modifier.size(16.dp)) },
                label = { Text("Dibaca $confirmedCount/$totalTarget") },
                modifier = Modifier.testTag("detail_read_receipts_btn")
            )
        }

        // Content Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.cardBg,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                LiaisonFeatureHelpers.evaluateDeadlineStatus(note.dueDateKey)?.let { (label, urgency) ->
                    val (fg, bg) = when (urgency) {
                        2 -> Color(0xFFBE123C) to Color(0xFFFFE4E6)
                        1 -> Color(0xFFB45309) to Color(0xFFFEF3C7)
                        else -> palette.accent to palette.badgeBg
                    }
                    Surface(shape = RoundedCornerShape(50), color = bg) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = note.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF1E293B)
                )
                if (note.attachmentUrl.isNotBlank()) {
                    AsyncImage(
                        model = note.attachmentUrl,
                        contentDescription = "Foto lampiran catatan",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPreviewImage(note.attachmentUrl) }
                            .testTag("detail_note_attachment_img")
                    )
                }
                if (note.checklistItems.isNotEmpty()) {
                    HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.7f))
                    Text(
                        text = "Daftar Perlengkapan / Tugas:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent
                    )
                    note.checklistItems.forEach { item ->
                        val checkedByCount = acks.count { rec ->
                            rec.checkedItems.any { it.equals(item, ignoreCase = true) }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("• $item", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            if (checkedByCount > 0) {
                                Text(
                                    text = "$checkedByCount siap",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StatusHadir
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2-Way Discussion Thread
        Text(
            text = "Diskusi & Balasan Wali (${replies.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )

        if (replies.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Belum ada komentar dari orang tua atau guru. Anda bisa memberi catatan tindak lanjut di bawah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                replies.forEach { reply ->
                    LiaisonReplyBubble(
                        reply = reply,
                        viewerIsTeacher = true,
                        onPreviewImage = onPreviewImage
                    )
                }
            }
        }

        // Quick suggestions for teacher
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            teacherQuickSuggestions.forEach { suggestion ->
                FilterChip(
                    selected = false,
                    onClick = { replyText = suggestion },
                    label = { Text(suggestion, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        if (replyPhotoBytes != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFECFDF5), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text("1 foto siap dilampirkan", style = MaterialTheme.typography.labelMedium, color = Color(0xFF047857), fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = { replyPhotoBytes = null }, modifier = Modifier.heightIn(min = 40.dp)) {
                    Text("Hapus")
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = {
                    replyPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier
                    .size(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("teacher_liaison_reply_photo_btn")
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Lampirkan foto balasan")
            }
            OutlinedTextField(
                value = replyText,
                onValueChange = { replyText = it },
                placeholder = { Text("Tulis balasan atau tanggapan...") },
                maxLines = 3,
                modifier = Modifier
                    .weight(1f)
                    .testTag("teacher_liaison_reply_input")
            )
            Surface(
                shape = CircleShape,
                color = if (replyText.isNotBlank() || replyPhotoBytes != null) Color(0xFF047857) else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .size(48.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(enabled = replyText.isNotBlank() || replyPhotoBytes != null) {
                        val msg = replyText
                        val bytes = replyPhotoBytes
                        replyText = ""
                        replyPhotoBytes = null
                        onSendReply(msg, bytes)
                    }
                    .testTag("teacher_liaison_reply_send")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Kirim balasan guru",
                        tint = if (replyText.isNotBlank() || replyPhotoBytes != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun LiaisonReplyBubble(
    reply: LiaisonReply,
    viewerIsTeacher: Boolean,
    onPreviewImage: (String) -> Unit
) {
    val isMine = if (viewerIsTeacher) {
        reply.senderRole == ChatSenderRole.TEACHER.name
    } else {
        reply.senderRole != ChatSenderRole.TEACHER.name
    }
    val bubbleBg = if (isMine) Color(0xFF047857) else Color.White
    val bubbleBorder = if (isMine) null else BorderStroke(1.dp, Color(0xFFE2E8F0))
    val titleColor = if (isMine) Color(0xFFFDE68A) else Color(0xFF047857)
    val bodyColor = if (isMine) Color.White else Color(0xFF0F172A)
    val timeColor = if (isMine) Color.White.copy(alpha = 0.78f) else Color(0xFF64748B)

    Row(
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMine) 16.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 16.dp
            ),
            color = bubbleBg,
            border = bubbleBorder,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    text = reply.senderName.ifBlank { if (reply.senderRole == ChatSenderRole.TEACHER.name) "Wali Kelas" else "Wali Murid" },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = titleColor
                )
                if (reply.attachmentUrl.isNotBlank()) {
                    AsyncImage(
                        model = reply.attachmentUrl,
                        contentDescription = "Foto balasan",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onPreviewImage(reply.attachmentUrl) }
                    )
                }
                if (reply.message.isNotBlank()) {
                    Text(
                        text = reply.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = bodyColor
                    )
                }
                Text(
                    text = formatTimestampShort(reply.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = timeColor
                )
            }
        }
    }
}

@Composable
internal fun LiaisonReadReceiptsSheet(
    note: LiaisonNote,
    students: List<Student>,
    acks: List<LiaisonAckRecord>,
    onDismiss: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val targetStudents = remember(note, students) {
        if (note.studentId == "all_class") {
            students.sortedBy { it.name.lowercase() }
        } else {
            students.filter { it.id == note.studentId }.ifEmpty {
                listOf(Student(id = note.studentId, name = note.studentName))
            }
        }
    }
    val ackByStudentId = remember(acks) { acks.associateBy { it.studentId } }
    val confirmedStudents = remember(targetStudents, ackByStudentId, note) {
        targetStudents.filter { st ->
            ackByStudentId[st.id]?.acknowledged == true ||
                (note.studentId != "all_class" && note.parentAck)
        }
    }
    val unreadStudents = remember(targetStudents, confirmedStudents) {
        val doneIds = confirmedStudents.map { it.id }.toSet()
        targetStudents.filterNot { it.id in doneIds }
    }

    val waText = remember(note, unreadStudents) {
        LiaisonFeatureHelpers.buildWhatsAppReminderText(note, unreadStudents.map { it.name })
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Status Pembacaan & Konfirmasi Wali",
        subtitle = "${note.title} • ${confirmedStudents.size} dari ${targetStudents.size} wali sudah membaca"
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StatusHadirBg,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Sudah Konfirmasi", style = MaterialTheme.typography.labelSmall, color = StatusHadir)
                    Text("${confirmedStudents.size} Wali", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = StatusHadir)
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StatusSakitBg,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Belum Membaca", style = MaterialTheme.typography.labelSmall, color = StatusSakit)
                    Text("${unreadStudents.size} Wali", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = StatusSakit)
                }
            }
        }

        if (unreadStudents.isNotEmpty()) {
            Text(
                text = "Menunggu Konfirmasi (${unreadStudents.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = StatusSakit
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                unreadStudents.forEach { st ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusSakitBg.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = StatusSakit, modifier = Modifier.size(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                if (st.parentName.isNotBlank()) {
                                    Text("Wali: ${st.parentName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (confirmedStudents.isNotEmpty()) {
            Text(
                text = "Sudah Membaca (${confirmedStudents.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = StatusHadir
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                confirmedStudents.forEach { st ->
                    val ackRec = ackByStudentId[st.id]
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusHadirBg.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusHadir, modifier = Modifier.size(16.dp))
                                Text(st.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                if (note.checklistItems.isNotEmpty() && ackRec != null) {
                                    Text(
                                        text = "${ackRec.checkedItems.size}/${note.checklistItems.size} item",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusHadir,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (ackRec != null && ackRec.quickResponse.isNotBlank()) {
                                Text(
                                    text = "Respon: \"${ackRec.quickResponse}\"",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF334155)
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(waText))
                    onShowFeedback("Pengingat WhatsApp berhasil disalin.")
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("copy_wa_reminder_btn")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Salin Teks WA")
            }
            Button(
                onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, waText)
                    }
                    context.startActivity(Intent.createChooser(intent, "Bagikan Pengingat Wali"))
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("share_wa_reminder_btn")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Bagikan WA")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiaisonExportPdfSheet(
    school: SchoolTenant,
    className: String,
    teacherName: String,
    students: List<Student>,
    notes: List<LiaisonNote>,
    repliesByNote: Map<String, List<LiaisonReply>>,
    acksByNote: Map<String, List<LiaisonAckRecord>>,
    onDismiss: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedStudent by remember { mutableStateOf<Student?>(null) }
    var studentMenuExpanded by remember { mutableStateOf(false) }
    var characterHighlightsOnly by remember { mutableStateOf(false) }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val file = pendingSaveFile
        pendingSaveFile = null
        if (uri != null && file != null) {
            SchoolReportExportHelper.copyFileToUri(context, file, uri)
                .onSuccess { onShowFeedback("PDF rekap buku penghubung disimpan.") }
                .onFailure { onShowFeedback(it.message ?: "Gagal menyimpan PDF.") }
        }
    }

    fun generatePdf(): File? {
        val result = LiaisonPdfExportHelper.generateLiaisonRecapPdf(
            context = context,
            school = school,
            className = className,
            teacherName = teacherName,
            notes = notes,
            repliesByNote = repliesByNote,
            acksByNote = acksByNote,
            selectedStudent = selectedStudent,
            characterHighlightsOnly = characterHighlightsOnly
        )
        return result.getOrElse {
            onShowFeedback(it.message ?: "Gagal membuat PDF rekap.")
            null
        }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Ekspor PDF Buku Penghubung",
        subtitle = "Cetak laporan catatan kelas, per siswa, atau rekap karakter/prestasi"
    ) {
        Text("Cakupan Data", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selectedStudent == null,
                onClick = { selectedStudent = null },
                label = { Text("Semua Siswa Kelas") }
            )
            FilterChip(
                selected = selectedStudent != null,
                onClick = {
                    if (selectedStudent == null) {
                        selectedStudent = students.firstOrNull()
                    }
                },
                enabled = students.isNotEmpty(),
                label = { Text("Pilih 1 Siswa") }
            )
        }

        if (selectedStudent != null && students.isNotEmpty()) {
            ExposedDropdownMenuBox(
                expanded = studentMenuExpanded,
                onExpandedChange = { studentMenuExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedStudent?.name.orEmpty(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Siswa") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = studentMenuExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = studentMenuExpanded,
                    onDismissRequest = { studentMenuExpanded = false }
                ) {
                    students.sortedBy { it.name.lowercase() }.forEach { st ->
                        DropdownMenuItem(
                            text = { Text("${st.name} (NIS ${st.nis})") },
                            onClick = {
                                selectedStudent = st
                                studentMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        Text("Jenis Catatan", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !characterHighlightsOnly,
                onClick = { characterHighlightsOnly = false },
                label = { Text("Semua Catatan") }
            )
            FilterChip(
                selected = characterHighlightsOnly,
                onClick = { characterHighlightsOnly = true },
                label = { Text("Prestasi & Perhatian Saja") }
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    generatePdf()?.let { file ->
                        SchoolReportExportHelper.shareExportFile(
                            context = context,
                            file = file,
                            mimeType = "application/pdf",
                            chooserTitle = "Bagikan Rekap Buku Penghubung"
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("export_pdf_share_btn")
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Bagikan PDF (WhatsApp / Email)")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        generatePdf()?.let { file ->
                            pendingSaveFile = file
                            saveLauncher.launch(file.name)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_pdf_save_btn")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan PDF")
                }
                OutlinedButton(
                    onClick = {
                        generatePdf()?.let { file ->
                            SchoolReportExportHelper.printPdfFile(context, file, "Rekap Buku Penghubung")
                                .onFailure { onShowFeedback(it.message ?: "Gagal mencetak PDF.") }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_pdf_print_btn")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cetak")
                }
            }
        }
    }
}

@Composable
internal fun LiaisonImagePreviewDialog(
    imageUrl: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = "Pratinjau foto ukuran penuh",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = newScale
                            offset = if (newScale > 1f) offset + pan else Offset.Zero
                        }
                    }
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(48.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss)
                    .testTag("close_image_preview_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Tutup pratinjau foto",
                        tint = Color.White
                    )
                }
            }
        }
    }
}
