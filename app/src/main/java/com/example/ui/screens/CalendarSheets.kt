package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CalendarNote
import com.example.data.model.CalendarNoteCategory
import com.example.ui.components.PortalModalBottomSheet

data class CalendarCategoryPalette(
    val cardBg: Color,
    val cardBorder: Color,
    val accent: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val icon: ImageVector
)

fun calendarCategoryPalette(category: CalendarNoteCategory): CalendarCategoryPalette = when (category) {
    CalendarNoteCategory.AGENDA -> CalendarCategoryPalette(
        cardBg = Color(0xFFF0FDF4),
        cardBorder = Color(0xFFBBF7D0),
        accent = Color(0xFF059669),
        badgeBg = Color(0xFFDCFCE7),
        badgeText = Color(0xFF047857),
        icon = Icons.Filled.EventNote
    )
    CalendarNoteCategory.UJIAN -> CalendarCategoryPalette(
        cardBg = Color(0xFFEFF6FF),
        cardBorder = Color(0xFFBFDBFE),
        accent = Color(0xFF0284C7),
        badgeBg = Color(0xFFDBEAFE),
        badgeText = Color(0xFF1D4ED8),
        icon = Icons.Filled.Quiz
    )
    CalendarNoteCategory.PENGINGAT -> CalendarCategoryPalette(
        cardBg = Color(0xFFFFFBEB),
        cardBorder = Color(0xFFFDE68A),
        accent = Color(0xFFD97706),
        badgeBg = Color(0xFFFEF3C7),
        badgeText = Color(0xFFB45309),
        icon = Icons.Filled.NotificationsActive
    )
    CalendarNoteCategory.LIBUR -> CalendarCategoryPalette(
        cardBg = Color(0xFFFFF1F2),
        cardBorder = Color(0xFFFECDD3),
        accent = Color(0xFFE11D48),
        badgeBg = Color(0xFFFFE4E6),
        badgeText = Color(0xFFBE123C),
        icon = Icons.Filled.BeachAccess
    )
}

@Composable
fun CalendarDateNoteSheet(
    dateKey: String,
    formattedDate: String,
    existingNotes: List<CalendarNote>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAddNote: (category: CalendarNoteCategory, title: String, description: String?) -> Unit,
    onToggleDone: (CalendarNote) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    var selectedCategory by remember(dateKey) { mutableStateOf(CalendarNoteCategory.AGENDA) }
    var title by remember(dateKey) { mutableStateOf("") }
    var description by remember(dateKey) { mutableStateOf("") }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Catatan • $formattedDate",
        subtitle = "Tambah agenda kelas, jadwal ulangan, pengingat, atau hari libur"
    ) {
        if (existingNotes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Catatan Tersimpan (${existingNotes.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                existingNotes.forEach { note ->
                    CalendarNoteCompactCard(
                        note = note,
                        onToggleDone = { onToggleDone(note) },
                        onDelete = { onDeleteNote(note.id) }
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        Text(
            text = "Tambah Catatan Baru",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            CalendarNoteCategory.entries.forEach { cat ->
                val palette = calendarCategoryPalette(cat)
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
                    ),
                    modifier = Modifier.testTag("calendar_cat_${cat.name.lowercase()}")
                )
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Judul Catatan / Kegiatan") },
            placeholder = { Text("Misal: Ulangan Harian Matematika Bab 3") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calendar_input_title")
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Keterangan Tambahan (Opsional)") },
            placeholder = { Text("Tulis jam, perlengkapan siswa, atau pengingat singkat...") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calendar_input_description")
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
                Text("Tutup")
            }
            Button(
                onClick = {
                    onAddNote(selectedCategory, title, description)
                    title = ""
                    description = ""
                },
                enabled = title.isNotBlank() && !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("calendar_save_note_button")
            ) {
                Text("Simpan Catatan")
            }
        }
    }
}

@Composable
fun CalendarNoteCompactCard(
    note: CalendarNote,
    onToggleDone: () -> Unit,
    onDelete: () -> Unit,
    dateSubtitle: String? = null
) {
    val category = CalendarNoteCategory.fromRaw(note.category)
    val palette = calendarCategoryPalette(category)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette.cardBg),
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_note_item_${note.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            IconButton(
                onClick = onToggleDone,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("calendar_toggle_done_${note.id}")
            ) {
                Icon(
                    imageVector = if (note.done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = if (note.done) "Tandai belum selesai" else "Tandai selesai",
                    tint = if (note.done) Color(0xFF059669) else palette.accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.badgeBg
                    ) {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.badgeText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (!dateSubtitle.isNullOrBlank()) {
                        Text(
                            text = dateSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF64748B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (note.done) Color(0xFF64748B) else Color(0xFF0F172A),
                    textDecoration = if (note.done) TextDecoration.LineThrough else TextDecoration.None
                )

                if (!note.description.isNullOrBlank()) {
                    Text(
                        text = note.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF475569)
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("calendar_delete_note_${note.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Hapus catatan kalender",
                    tint = Color(0xFF64748B),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun CalendarAgendaOverviewSheet(
    monthTitle: String,
    monthNotes: List<CalendarNote>,
    formatDateShort: (String) -> String,
    onDismiss: () -> Unit,
    onToggleDone: (CalendarNote) -> Unit,
    onDeleteNote: (String) -> Unit,
    onSelectDate: (String) -> Unit
) {
    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Agenda $monthTitle (${monthNotes.size})",
        subtitle = "Daftar seluruh catatan dan agenda sekolah pada bulan ini"
    ) {
        if (monthNotes.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFF0FDF4),
                border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Belum ada catatan pada bulan $monthTitle. Ketuk salah satu tanggal di kalender untuk menambahkan agenda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF047857),
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                monthNotes.forEach { note ->
                    CalendarNoteCompactCard(
                        note = note,
                        dateSubtitle = formatDateShort(note.dateKey),
                        onToggleDone = { onToggleDone(note) },
                        onDelete = { onDeleteNote(note.id) }
                    )
                }
            }
        }

        Button(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Tutup")
        }
    }
}

data class ImportantSchoolDate(
    val dateKey: String,
    val displayDate: String,
    val title: String,
    val category: CalendarNoteCategory
)

@Composable
fun CalendarImportantDatesSheet(
    onDismiss: () -> Unit,
    onQuickAddDate: (ImportantSchoolDate) -> Unit
) {
    val highlights = remember {
        listOf(
            ImportantSchoolDate("2026-12-07", "Senin, 7 Des 2026", "Pekan Evaluasi & Latihan Kelas", CalendarNoteCategory.AGENDA),
            ImportantSchoolDate("2026-12-12", "Sabtu, 12 Des 2026", "Pertemuan Wali Murid Semester Ganjil", CalendarNoteCategory.AGENDA),
            ImportantSchoolDate("2026-12-18", "Jumat, 18 Des 2026", "Batas Input Nilai Rapor Ganjil", CalendarNoteCategory.UJIAN),
            ImportantSchoolDate("2026-12-19", "Sabtu, 19 Des 2026", "Pembagian Rapor Semester Ganjil", CalendarNoteCategory.AGENDA),
            ImportantSchoolDate("2026-12-25", "Jumat, 25 Des 2026", "Libur Nasional Hari Raya Natal", CalendarNoteCategory.LIBUR),
            ImportantSchoolDate("2027-01-01", "Jumat, 1 Jan 2027", "Libur Tahun Baru Masehi", CalendarNoteCategory.LIBUR)
        )
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Hari Penting & Libur Sekolah",
        subtitle = "Ketuk Tambah untuk langsung memasukkan agenda ke kalender Anda"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            highlights.forEach { item ->
                val palette = calendarCategoryPalette(item.category)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = palette.cardBg),
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.displayDate,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.accent
                            )
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                        }
                        OutlinedButton(
                            onClick = { onQuickAddDate(item) },
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Text("Buka")
                        }
                    }
                }
            }
        }

        Button(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Tutup")
        }
    }
}
