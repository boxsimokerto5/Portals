package com.example.ui.screens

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.liaison.LiaisonFeatureHelpers
import com.example.data.model.LiaisonAckRecord
import com.example.data.model.LiaisonCategory
import com.example.data.model.LiaisonNote
import com.example.data.model.LiaisonReply
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentPhotoHelper
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ParentLiaisonPopupDialog(
    studentName: String,
    notes: List<LiaisonNote>,
    acksByNote: Map<String, LiaisonAckRecord>,
    onDismissAll: () -> Unit,
    onConfirmNote: (note: LiaisonNote, checkedItems: List<String>, replyMessage: String) -> Unit,
    onPreviewImage: (String) -> Unit
) {
    if (notes.isEmpty()) return
    var currentIndex by remember(notes.size) { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, notes.lastIndex)
    val note = notes[safeIndex]
    val cat = LiaisonCategory.fromRaw(note.category)
    val palette = liaisonPastelPalette(cat)
    val deadlineInfo = LiaisonFeatureHelpers.evaluateDeadlineStatus(note.dueDateKey)

    var checkedItems by remember(note.id) {
        mutableStateOf(acksByNote[note.id]?.checkedItems.orEmpty())
    }
    var replyDraft by remember(note.id) { mutableStateOf("") }
    var selectedQuickChip by remember(note.id) { mutableStateOf("") }

    LaunchedEffect(acksByNote[note.id]) {
        val remoteChecked = acksByNote[note.id]?.checkedItems
        if (remoteChecked != null && checkedItems.isEmpty()) {
            checkedItems = remoteChecked
        }
    }

    Dialog(
        onDismissRequest = onDismissAll,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .testTag("parent_liaison_popup_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Header Gradient
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF047857), Color(0xFF0F766E), Color(0xFFB45309))
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.2f), modifier = Modifier.size(40.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = Color(0xFFFDE68A))
                                }
                            }
                            Column {
                                Text(
                                    text = "Buku Penghubung Baru",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Untuk Ananda: $studentName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFDE68A)
                                )
                            }
                        }

                        if (notes.size > 1) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (safeIndex > 0) currentIndex = safeIndex - 1 },
                                    enabled = safeIndex > 0,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = "Catatan sebelumnya",
                                        tint = Color.White.copy(alpha = if (safeIndex > 0) 1f else 0.4f)
                                    )
                                }
                                Text(
                                    text = "${safeIndex + 1}/${notes.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                IconButton(
                                    onClick = { if (safeIndex < notes.lastIndex) currentIndex = safeIndex + 1 },
                                    enabled = safeIndex < notes.lastIndex,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Catatan berikutnya",
                                        tint = Color.White.copy(alpha = if (safeIndex < notes.lastIndex) 1f else 0.4f)
                                    )
                                }
                            }
                        } else {
                            IconButton(onClick = onDismissAll, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "Tutup pop-up", tint = Color.White)
                            }
                        }
                    }
                }

                // Body
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatusPill(cat.label, palette.badgeText, palette.badgeBg)
                        if (note.isPinned) {
                            LiaisonMiniBadge(Icons.Filled.PushPin, "Penting", Color(0xFF92400E), Color(0xFFFEF3C7))
                        }
                        if (deadlineInfo != null) {
                            LiaisonMiniBadge(
                                Icons.Filled.Event,
                                deadlineInfo.first,
                                if (deadlineInfo.second == 2) Color(0xFFBE123C) else Color(0xFFB45309),
                                if (deadlineInfo.second == 2) Color(0xFFFFE4E6) else Color(0xFFFEF3C7)
                            )
                        }
                    }

                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.cardBg,
                        border = BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = note.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF1E293B)
                            )
                            if (note.attachmentUrl.isNotBlank()) {
                                AsyncImage(
                                    model = note.attachmentUrl,
                                    contentDescription = "Foto lampiran dari guru",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(155.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onPreviewImage(note.attachmentUrl) }
                                )
                            }
                        }
                    }

                    // Interactive Supplies Checklist
                    if (note.checklistItems.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Centang Perlengkapan / Tugas yang Sudah Siap:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            note.checklistItems.forEach { item ->
                                val isChecked = checkedItems.any { it.equals(item, ignoreCase = true) }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            checkedItems = if (isChecked) {
                                                checkedItems.filterNot { it.equals(item, ignoreCase = true) }
                                            } else {
                                                checkedItems + item
                                            }
                                        }
                                        .padding(horizontal = 4.dp)
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            checkedItems = if (checked) {
                                                (checkedItems + item).distinct()
                                            } else {
                                                checkedItems.filterNot { it.equals(item, ignoreCase = true) }
                                            }
                                        }
                                    )
                                    Text(item, style = MaterialTheme.typography.bodySmall, color = Color(0xFF1E293B))
                                }
                            }
                        }
                    }

                    // Quick Reply Chips + Custom Reply
                    Text(
                        text = "Balas Cepat ke Guru (Opsional):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF475569)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        LiaisonFeatureHelpers.PARENT_QUICK_REPLIES.forEach { quick ->
                            val selected = selectedQuickChip == quick
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (selected) {
                                        selectedQuickChip = ""
                                    } else {
                                        selectedQuickChip = quick
                                        if (replyDraft.isBlank()) replyDraft = quick
                                    }
                                },
                                label = { Text(quick) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = replyDraft,
                        onValueChange = { replyDraft = it },
                        placeholder = { Text("Tulis komentar atau pertanyaan untuk guru...") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parent_popup_reply_input")
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onDismissAll,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("parent_popup_later_btn")
                        ) {
                            Text("Nanti Saja")
                        }
                        Button(
                            onClick = {
                                val msgToSend = replyDraft.trim().ifBlank { selectedQuickChip }
                                onConfirmNote(note, checkedItems, msgToSend)
                                if (safeIndex < notes.lastIndex) {
                                    currentIndex = safeIndex + 1
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                            modifier = Modifier
                                .weight(1.35f)
                                .heightIn(min = 48.dp)
                                .testTag("parent_popup_confirm_btn")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (replyDraft.isNotBlank() || selectedQuickChip.isNotBlank()) "Konfirmasi & Kirim" else "Sudah Dibaca")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ParentLiaisonNoteCard(
    note: LiaisonNote,
    ackRecord: LiaisonAckRecord?,
    replies: List<LiaisonReply>,
    onQuickAcknowledge: (checkedItems: List<String>) -> Unit,
    onUpdateChecklist: (checkedItems: List<String>) -> Unit,
    onOpenDetail: () -> Unit,
    onPreviewImage: (String) -> Unit
) {
    val cat = LiaisonCategory.fromRaw(note.category)
    val palette = liaisonPastelPalette(cat)
    val isAcked = ackRecord?.acknowledged == true || (note.studentId != "all_class" && note.parentAck)
    val checkedItems = ackRecord?.checkedItems.orEmpty()
    val deadlineInfo = LiaisonFeatureHelpers.evaluateDeadlineStatus(note.dueDateKey)
    val replyCount = maxOf(note.replyCount, replies.size)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = palette.cardBg),
        border = BorderStroke(
            width = if (note.isPinned) 1.6.dp else 1.dp,
            color = if (note.isPinned) Color(0xFFF59E0B) else palette.cardBorder
        ),
        onClick = onOpenDetail,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("parent_liaison_card_${note.id}")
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
                StatusPill(cat.label, palette.badgeText, palette.badgeBg)
                StatusPill(
                    text = if (isAcked) "Sudah Dikonfirmasi" else "Menunggu Baca",
                    textColor = if (isAcked) StatusHadir else StatusSakit,
                    backgroundColor = if (isAcked) StatusHadirBg else StatusSakitBg
                )
            }

            if (note.isPinned || note.showPopup || deadlineInfo != null || note.checklistItems.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (note.isPinned) {
                        LiaisonMiniBadge(Icons.Filled.PushPin, "Penting", Color(0xFF92400E), Color(0xFFFEF3C7))
                    }
                    if (deadlineInfo != null) {
                        LiaisonMiniBadge(
                            Icons.Filled.Event,
                            deadlineInfo.first,
                            if (deadlineInfo.second == 2) Color(0xFFBE123C) else Color(0xFFB45309),
                            if (deadlineInfo.second == 2) Color(0xFFFFE4E6) else Color(0xFFFEF3C7)
                        )
                    }
                    if (note.checklistItems.isNotEmpty()) {
                        LiaisonMiniBadge(
                            Icons.Filled.Checklist,
                            "${checkedItems.size}/${note.checklistItems.size} Siap",
                            Color(0xFF1D4ED8),
                            Color(0xFFDBEAFE)
                        )
                    }
                }
            }

            Text(
                text = note.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A)
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.82f),
                border = BorderStroke(0.8.dp, palette.cardBorder.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(10.dp)
                ) {
                    Text(note.content, style = MaterialTheme.typography.bodySmall, color = Color(0xFF334155))
                    if (note.attachmentUrl.isNotBlank()) {
                        AsyncImage(
                            model = note.attachmentUrl,
                            contentDescription = "Foto lampiran catatan",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPreviewImage(note.attachmentUrl) }
                        )
                    }
                    if (note.checklistItems.isNotEmpty()) {
                        HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.6f))
                        note.checklistItems.forEach { item ->
                            val isChecked = checkedItems.any { it.equals(item, ignoreCase = true) }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val updated = if (isChecked) {
                                            checkedItems.filterNot { it.equals(item, ignoreCase = true) }
                                        } else {
                                            checkedItems + item
                                        }
                                        onUpdateChecklist(updated)
                                    }
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        val updated = if (checked) {
                                            (checkedItems + item).distinct()
                                        } else {
                                            checkedItems.filterNot { it.equals(item, ignoreCase = true) }
                                        }
                                        onUpdateChecklist(updated)
                                    }
                                )
                                Text(item, style = MaterialTheme.typography.bodySmall, color = Color(0xFF1E293B))
                            }
                        }
                    }
                }
            }

            val latest = replies.lastOrNull()
            val previewMsg = latest?.message ?: note.lastReplyPreview
            val previewAuthor = latest?.senderName ?: note.lastReplyAuthor
            if (previewMsg.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = Color(0xFF047857), modifier = Modifier.size(15.dp))
                        Text(
                            text = "${previewAuthor.ifBlank { "Balasan" }}: $previewMsg",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF334155),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Text(
                text = formatTimestampShort(note.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF64748B)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!isAcked) {
                    Button(
                        onClick = { onQuickAcknowledge(checkedItems) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("parent_liaison_ack_btn_${note.id}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Konfirmasi", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedButton(
                    onClick = onOpenDetail,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("parent_liaison_open_btn_${note.id}")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (replyCount > 0) "Balas ($replyCount)" else "Buka & Balas", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun ParentLiaisonDetailSheet(
    note: LiaisonNote,
    ackRecord: LiaisonAckRecord?,
    replies: List<LiaisonReply>,
    onDismiss: () -> Unit,
    onAcknowledge: (checkedItems: List<String>, quickResponse: String) -> Unit,
    onUpdateChecklist: (checkedItems: List<String>) -> Unit,
    onSendReply: (message: String, checkedItems: List<String>, attachmentBytes: Pair<ByteArray, String>?) -> Unit,
    onPreviewImage: (String) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val cat = LiaisonCategory.fromRaw(note.category)
    val palette = liaisonPastelPalette(cat)
    val isAcked = ackRecord?.acknowledged == true || (note.studentId != "all_class" && note.parentAck)
    var checkedItems by remember(note.id, ackRecord?.checkedItems) {
        mutableStateOf(ackRecord?.checkedItems.orEmpty())
    }
    var replyDraft by remember { mutableStateOf("") }
    var replyPhotoBytes by remember { mutableStateOf<Pair<ByteArray, String>?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            StudentPhotoHelper.readAndCompressStudentPhoto(context, uri, maxDimensionPx = 960, quality = 82)
                .onSuccess { replyPhotoBytes = it }
                .onFailure { onShowFeedback(it.message ?: "Gagal membaca foto balasan.") }
        }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = note.title,
        subtitle = "${cat.label} • ${formatTimestampShort(note.createdAt)}"
    ) {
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
                    LiaisonMiniBadge(
                        Icons.Filled.Event,
                        label,
                        if (urgency == 2) Color(0xFFBE123C) else Color(0xFFB45309),
                        if (urgency == 2) Color(0xFFFFE4E6) else Color(0xFFFEF3C7)
                    )
                }
                Text(note.content, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF1E293B))
                if (note.attachmentUrl.isNotBlank()) {
                    AsyncImage(
                        model = note.attachmentUrl,
                        contentDescription = "Foto lampiran guru",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPreviewImage(note.attachmentUrl) }
                    )
                }
                if (note.checklistItems.isNotEmpty()) {
                    HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.7f))
                    Text(
                        text = "Checklist Perlengkapan / Tugas:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent
                    )
                    note.checklistItems.forEach { item ->
                        val isChecked = checkedItems.any { it.equals(item, ignoreCase = true) }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val updated = if (isChecked) {
                                        checkedItems.filterNot { it.equals(item, ignoreCase = true) }
                                    } else {
                                        checkedItems + item
                                    }
                                    checkedItems = updated
                                    onUpdateChecklist(updated)
                                }
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    val updated = if (checked) {
                                        (checkedItems + item).distinct()
                                    } else {
                                        checkedItems.filterNot { it.equals(item, ignoreCase = true) }
                                    }
                                    checkedItems = updated
                                    onUpdateChecklist(updated)
                                }
                            )
                            Text(item, style = MaterialTheme.typography.bodySmall, color = Color(0xFF1E293B))
                        }
                    }
                }
            }
        }

        if (!isAcked) {
            Button(
                onClick = { onAcknowledge(checkedItems, "Sudah Dibaca") },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("parent_detail_ack_btn")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Konfirmasi Sudah Dibaca")
            }
        }

        Text(
            text = "Balasan & Diskusi dengan Wali Kelas (${replies.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )

        if (replies.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Belum ada balasan. Ketuk balasan cepat di bawah atau tulis komentar/pertanyaan untuk guru.",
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
                        viewerIsTeacher = false,
                        onPreviewImage = onPreviewImage
                    )
                }
            }
        }

        // Quick Reply Chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            LiaisonFeatureHelpers.PARENT_QUICK_REPLIES.forEach { quick ->
                FilterChip(
                    selected = replyDraft == quick,
                    onClick = { replyDraft = quick },
                    label = { Text(quick) }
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
                Text("1 foto siap dikirim", style = MaterialTheme.typography.labelMedium, color = Color(0xFF047857), fontWeight = FontWeight.SemiBold)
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
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier
                    .size(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("parent_liaison_reply_photo_btn")
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Lampirkan foto dari galeri")
            }
            OutlinedTextField(
                value = replyDraft,
                onValueChange = { replyDraft = it },
                placeholder = { Text("Tulis balasan ke guru...") },
                maxLines = 3,
                modifier = Modifier
                    .weight(1f)
                    .testTag("parent_liaison_reply_input")
            )
            Surface(
                shape = CircleShape,
                color = if (replyDraft.isNotBlank() || replyPhotoBytes != null) Color(0xFF047857) else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .size(48.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(enabled = replyDraft.isNotBlank() || replyPhotoBytes != null) {
                        val msg = replyDraft
                        val bytes = replyPhotoBytes
                        replyDraft = ""
                        replyPhotoBytes = null
                        onSendReply(msg, checkedItems, bytes)
                    }
                    .testTag("parent_liaison_reply_send")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Kirim balasan orang tua",
                        tint = if (replyDraft.isNotBlank() || replyPhotoBytes != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
