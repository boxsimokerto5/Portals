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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.export.SchoolSubjectsStore
import com.example.data.model.SchoolSubject
import com.example.data.model.SchoolTenant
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
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg
import kotlin.math.roundToInt

private val quickKkmOptions = listOf(70, 75, 78, 80, 85)

@Composable
fun SchoolAdminSubjectsSheet(
    school: SchoolTenant,
    subjects: List<SchoolSubject>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSaveSubject: (name: String, code: String, kkm: Int, active: Boolean, existingId: String?) -> Unit,
    onToggleActive: (SchoolSubject, Boolean) -> Unit,
    onDeleteSubject: (SchoolSubject) -> Unit,
    onApplyDefaultPreset: () -> Unit,
    onBulkUpdateKkm: (Int) -> Unit
) {
    var editingSubject by remember { mutableStateOf<SchoolSubject?>(null) }
    var deletingSubject by remember { mutableStateOf<SchoolSubject?>(null) }

    var nameInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }
    var kkmInput by remember { mutableStateOf("75") }
    var activeInput by remember { mutableStateOf(true) }

    var showBulkKkmPanel by remember { mutableStateOf(false) }
    var bulkKkmInput by remember { mutableStateOf("75") }

    val orderedSubjects = remember(subjects) {
        subjects.sortedWith(compareBy<SchoolSubject> { it.sortOrder }.thenBy { it.name.lowercase() })
    }
    val activeCount = orderedSubjects.count { it.active }
    val avgKkm = remember(orderedSubjects) {
        if (orderedSubjects.isEmpty()) 75
        else orderedSubjects.map { it.kkm }.average().roundToInt()
    }

    val cleanName = nameInput.trim().replace(Regex("\\s+"), " ")
    val parsedKkm = kkmInput.toIntOrNull()
    val duplicateExists = orderedSubjects.any {
        it.name.equals(cleanName, ignoreCase = true) && it.id != editingSubject?.id
    }
    val canSave = cleanName.length >= 2 && parsedKkm != null && parsedKkm in 0..100 && !duplicateExists && !isBusy

    val parsedBulkKkm = bulkKkmInput.toIntOrNull()
    val canApplyBulk = parsedBulkKkm != null && parsedBulkKkm in 0..100 && orderedSubjects.isNotEmpty() && !isBusy

    fun clearForm() {
        editingSubject = null
        nameInput = ""
        codeInput = ""
        kkmInput = "75"
        activeInput = true
    }

    fun startEditing(subj: SchoolSubject) {
        editingSubject = subj
        deletingSubject = null
        nameInput = subj.name
        codeInput = subj.code
        kkmInput = subj.kkm.toString()
        activeInput = subj.active
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Master Mata Pelajaran & KKM Sekolah",
        subtitle = "${school.name.ifBlank { "Sekolah" }} • Daftar mapel baku agar penulisan nama mapel seragam antar kelas"
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StatusIzinBg.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, StatusIzin.copy(alpha = 0.28f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = StatusIzin,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Mata pelajaran yang aktif otomatis muncul di dropdown input nilai Guru seluruh kelas. Nilai KKM menentukan status ketuntasan siswa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Summary metrics row
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            SubjectStatChip(
                label = "Mapel Aktif",
                value = "$activeCount",
                accent = StatusHadir,
                bg = StatusHadirBg,
                modifier = Modifier.weight(1f)
            )
            SubjectStatChip(
                label = "Total Mapel",
                value = "${orderedSubjects.size}",
                accent = MaterialTheme.colorScheme.primary,
                bg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.weight(1f)
            )
            SubjectStatChip(
                label = "Rata-Rata KKM",
                value = "$avgKkm",
                accent = StatusIzin,
                bg = StatusIzinBg,
                modifier = Modifier.weight(1f)
            )
        }

        // Quick preset & bulk KKM actions
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onApplyDefaultPreset,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_subj_load_preset_btn")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Muat Paket Baku",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = { showBulkKkmPanel = !showBulkKkmPanel },
                enabled = orderedSubjects.isNotEmpty() && !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_subj_bulk_toggle_btn")
            ) {
                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Atur KKM Massal",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (showBulkKkmPanel) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Text(
                        text = "Samakan KKM Semua Mata Pelajaran",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        quickKkmOptions.forEach { preset ->
                            FilterChip(
                                selected = bulkKkmInput == preset.toString(),
                                onClick = { bulkKkmInput = preset.toString() },
                                label = { Text("KKM $preset") }
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = bulkKkmInput,
                            onValueChange = { bulkKkmInput = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("KKM (0-100)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = parsedBulkKkm == null || parsedBulkKkm !in 0..100,
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("adm_subj_bulk_kkm_input")
                        )
                        Button(
                            onClick = {
                                val target = parsedBulkKkm ?: return@Button
                                onBulkUpdateKkm(target.coerceIn(0, 100))
                                showBulkKkmPanel = false
                            },
                            enabled = canApplyBulk,
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 48.dp)
                                .testTag("adm_subj_bulk_apply_btn")
                        ) {
                            Text("Terapkan Semua", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Add / Edit Subject Form
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(
                width = 1.dp,
                color = if (editingSubject != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            ),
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
                        text = editingSubject?.let { "Ubah Mapel: ${it.name}" } ?: "Tambah Mata Pelajaran Baru",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (editingSubject != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    if (editingSubject != null) {
                        IconButton(
                            onClick = { clearForm() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("adm_subj_cancel_edit_btn")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Batal ubah mata pelajaran")
                        }
                    }
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Nama Mata Pelajaran Baku *") },
                    placeholder = { Text("Misal: Matematika, B. Indonesia, IPAS") },
                    singleLine = true,
                    isError = duplicateExists,
                    supportingText = if (duplicateExists) {
                        { Text("Nama mata pelajaran sudah terdaftar di sekolah ini.") }
                    } else null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adm_subj_name_input")
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { raw ->
                            codeInput = raw.uppercase().filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(12)
                        },
                        label = { Text("Kode (Opsional)") },
                        placeholder = { Text("MTK") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adm_subj_code_input")
                    )
                    OutlinedTextField(
                        value = kkmInput,
                        onValueChange = { kkmInput = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Nilai KKM *") },
                        placeholder = { Text("75") },
                        singleLine = true,
                        isError = parsedKkm == null || parsedKkm !in 0..100,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adm_subj_kkm_input")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    quickKkmOptions.forEach { preset ->
                        FilterChip(
                            selected = kkmInput == preset.toString(),
                            onClick = { kkmInput = preset.toString() },
                            label = { Text("KKM $preset") },
                            modifier = Modifier.testTag("adm_subj_kkm_chip_$preset")
                        )
                    }
                }

                Button(
                    onClick = {
                        val validKkm = (parsedKkm ?: 75).coerceIn(0, 100)
                        onSaveSubject(
                            cleanName,
                            codeInput.trim(),
                            validKkm,
                            activeInput,
                            editingSubject?.id
                        )
                        clearForm()
                    },
                    enabled = canSave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("adm_subj_save_btn")
                ) {
                    Icon(
                        imageVector = if (editingSubject != null) Icons.Filled.CheckCircle else Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (editingSubject != null) "Simpan Perubahan Mapel" else "Tambahkan ke Master Sekolah")
                }
            }
        }

        // Delete confirmation banner if triggered
        deletingSubject?.let { target ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = StatusAlphaBg.copy(alpha = 0.65f)),
                border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Text(
                        text = "Hapus \"${target.name}\" dari Master Sekolah?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = StatusAlpha
                    )
                    Text(
                        text = "Riwayat nilai lama tetap aman, namun mapel ini tidak lagi muncul di pilihan input nilai Guru.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { deletingSubject = null },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Batal")
                        }
                        Button(
                            onClick = {
                                if (editingSubject?.id == target.id) clearForm()
                                onDeleteSubject(target)
                                deletingSubject = null
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusAlpha, contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("adm_subj_confirm_delete_btn")
                        ) {
                            Text("Hapus Mapel")
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        Text(
            text = "Daftar Mata Pelajaran & KKM (${orderedSubjects.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )

        if (orderedSubjects.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                title = "Belum Ada Mapel Khusus Sekolah",
                message = "Ketuk \"Muat Paket Baku\" untuk langsung mengisi 10 mapel standar (KKM 75) atau tambahkan mapel satu per satu."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                orderedSubjects.forEach { subj ->
                    val badgeLabel = subj.code.ifBlank {
                        subj.name.split(" ")
                            .filter { it.isNotBlank() }
                            .take(3)
                            .joinToString("") { it.first().uppercaseChar().toString() }
                            .ifBlank { "MP" }
                    }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (subj.active) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            }
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (editingSubject?.id == subj.id) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("adm_subj_item_${subj.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatusPill(
                                        text = badgeLabel,
                                        textColor = MaterialTheme.colorScheme.primary,
                                        backgroundColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                    StatusPill(
                                        text = "KKM ${subj.kkm}",
                                        textColor = StatusIzin,
                                        backgroundColor = StatusIzinBg
                                    )
                                    if (!subj.active) {
                                        StatusPill(
                                            text = "Nonaktif",
                                            textColor = StatusSakit,
                                            backgroundColor = StatusSakitBg
                                        )
                                    }
                                }
                                Text(
                                    text = subj.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (subj.active) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Switch(
                                checked = subj.active,
                                onCheckedChange = { onToggleActive(subj, it) },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("adm_subj_switch_${subj.id}")
                            )

                            IconButton(
                                onClick = { startEditing(subj) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("adm_subj_edit_${subj.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Ubah ${subj.name}",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            IconButton(
                                onClick = { deletingSubject = subj },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("adm_subj_delete_${subj.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Hapus ${subj.name}",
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
                .testTag("adm_subj_close_btn")
        ) {
            Text("Tutup")
        }
    }
}

@Composable
private fun SubjectStatChip(
    label: String,
    value: String,
    accent: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
