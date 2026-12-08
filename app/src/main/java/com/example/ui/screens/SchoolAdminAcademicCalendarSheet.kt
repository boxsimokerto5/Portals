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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CalendarNote
import com.example.data.model.CalendarNoteCategory
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.StarPillBg
import com.example.ui.theme.StarPillText
import com.example.ui.theme.StatusAlpha
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private data class OfficialCalendarPreset(
    val chipLabel: String,
    val category: CalendarNoteCategory,
    val title: String,
    val defaultDescription: String
)

private val OfficialPresets = listOf(
    OfficialCalendarPreset(
        chipLabel = "PTS",
        category = CalendarNoteCategory.UJIAN,
        title = "PTS (Penilaian Tengah Semester)",
        defaultDescription = "Pelaksanaan Penilaian Tengah Semester serentak seluruh kelas."
    ),
    OfficialCalendarPreset(
        chipLabel = "PAS / PAT",
        category = CalendarNoteCategory.UJIAN,
        title = "PAS / PAT Akhir Semester",
        defaultDescription = "Penilaian Akhir Semester / Tahun seluruh mata pelajaran."
    ),
    OfficialCalendarPreset(
        chipLabel = "Rapat Wali",
        category = CalendarNoteCategory.RAPAT,
        title = "Rapat Wali Murid",
        defaultDescription = "Pertemuan orang tua/wali murid dan sosialisasi program sekolah."
    ),
    OfficialCalendarPreset(
        chipLabel = "Bagi Rapor",
        category = CalendarNoteCategory.RAPOR,
        title = "Pembagian Rapor Semester",
        defaultDescription = "Pengambilan rapor hasil belajar siswa oleh orang tua/wali murid."
    ),
    OfficialCalendarPreset(
        chipLabel = "Libur Sekolah",
        category = CalendarNoteCategory.LIBUR,
        title = "Libur Khusus Sekolah",
        defaultDescription = "Kegiatan belajar diliburkan sesuai agenda resmi sekolah."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfficialAcademicCalendarSheet(
    schoolName: String,
    events: List<CalendarNote>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreateEvent: (dateKey: String, category: CalendarNoteCategory, title: String, description: String?) -> Unit,
    onDeleteEvent: (CalendarNote) -> Unit
) {
    val todayKey = remember { offsetDateKey(0) }
    var dateKey by remember { mutableStateOf(todayKey) }
    var selectedCategory by remember { mutableStateOf(CalendarNoteCategory.UJIAN) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    val orderedEvents = remember(events) { events.sortedBy { it.dateKey } }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Kalender Akademik Resmi",
        subtitle = "$schoolName • Jadwal tampil otomatis di kalender seluruh Guru & Wali Murid"
    ) {
        Text(
            text = "Template Cepat Jadwal Sekolah",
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
            OfficialPresets.forEach { preset ->
                AssistChip(
                    onClick = {
                        selectedCategory = preset.category
                        title = preset.title
                        if (description.isBlank()) {
                            description = preset.defaultDescription
                        }
                    },
                    label = { Text(preset.chipLabel, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("adm_cal_preset_${preset.category.name.lowercase()}")
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            listOf(
                CalendarNoteCategory.UJIAN,
                CalendarNoteCategory.RAPAT,
                CalendarNoteCategory.RAPOR,
                CalendarNoteCategory.LIBUR,
                CalendarNoteCategory.AGENDA,
                CalendarNoteCategory.PENGINGAT
            ).forEach { cat ->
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
                    modifier = Modifier.testTag("adm_cal_cat_${cat.name.lowercase()}")
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tanggal Pelaksanaan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatOfficialDateLongId(dateKey),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("adm_cal_pick_date_btn")
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pilih Tanggal")
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    val quickOptions = listOf(
                        "Hari Ini" to offsetDateKey(0),
                        "Besok" to offsetDateKey(1),
                        "+7 Hari" to offsetDateKey(7),
                        "+30 Hari" to offsetDateKey(30)
                    )
                    quickOptions.forEach { (label, key) ->
                        FilterChip(
                            selected = dateKey == key,
                            onClick = { dateKey = key },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Judul Agenda Resmi") },
            placeholder = { Text("Misal: PTS Ganjil / Rapat Wali Murid Kelas 1-6") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_cal_title_input")
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Keterangan / Pengumuman (Opsional)") },
            placeholder = { Text("Misal: Pukul 08.00 WIB di Aula Sekolah") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_cal_desc_input")
        )

        Button(
            onClick = {
                onCreateEvent(dateKey, selectedCategory, title, description)
                title = ""
                description = ""
            },
            enabled = title.trim().isNotEmpty() && !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("adm_cal_save_btn")
        ) {
            Icon(Icons.Filled.EventAvailable, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Terbitkan ke Kalender Guru & Wali")
        }

        HorizontalDivider()

        Text(
            text = "Daftar Jadwal Resmi Terbit (${orderedEvents.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )

        if (orderedEvents.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.CalendarMonth,
                title = "Belum Ada Jadwal Resmi",
                message = "Tambahkan jadwal PTS, PAS, Rapat Wali Murid, Bagi Rapor, atau Libur Sekolah agar langsung muncul di kalender Guru dan Wali Murid."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                orderedEvents.forEach { note ->
                    val category = CalendarNoteCategory.fromRaw(note.category)
                    val palette = calendarCategoryPalette(category)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.cardBg),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("adm_cal_item_${note.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(category.label, palette.badgeText, palette.badgeBg)
                                    StatusPill("Resmi Sekolah", StarPillText, StarPillBg)
                                }
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A)
                                )
                                Text(
                                    text = formatOfficialDateLongId(note.dateKey),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accent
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
                                onClick = { onDeleteEvent(note) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("adm_cal_delete_${note.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Hapus jadwal resmi",
                                    tint = StatusAlpha
                                )
                            }
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Tutup")
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(dateKey) { parseUtcMillis(dateKey) }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            dateKey = formatUtcDateKey(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun offsetDateKey(daysFromToday: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, daysFromToday)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

private fun parseUtcMillis(dateKey: String): Long? {
    val parts = dateKey.split("-")
    if (parts.size != 3) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(y, (m - 1).coerceIn(0, 11), d.coerceIn(1, 31))
    }.timeInMillis
}

private fun formatUtcDateKey(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(millis))

internal fun formatOfficialDateLongId(dateKey: String): String {
    val parts = dateKey.split("-")
    if (parts.size != 3) return dateKey
    val y = parts[0].toIntOrNull() ?: return dateKey
    val m = parts[1].toIntOrNull() ?: return dateKey
    val d = parts[2].toIntOrNull() ?: return dateKey
    val cal = Calendar.getInstance().apply {
        clear()
        set(y, (m - 1).coerceIn(0, 11), d.coerceIn(1, 31))
    }
    return SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID")).format(cal.time)
}
