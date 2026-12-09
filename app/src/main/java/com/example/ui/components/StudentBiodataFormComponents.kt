package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.StudentBiodataHelper
import com.example.data.model.StudentBiodataInput
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusSakit

private val JENJANG_OPTIONS = listOf("SD", "SMP", "SMA", "SMK")

@Composable
fun StudentBiodataFormFields(
    biodata: StudentBiodataInput,
    onBiodataChange: (StudentBiodataInput) -> Unit,
    enabled: Boolean = true,
    initiallyExpanded: Boolean = false
) {
    var expanded by remember(initiallyExpanded) { mutableStateOf(initiallyExpanded) }
    val filledCount = remember(biodata) {
        listOf(
            biodata.jenjang,
            biodata.gender,
            biodata.nisn,
            biodata.nik,
            biodata.noKk,
            biodata.birthPlace,
            biodata.birthDate,
            biodata.motherName,
            biodata.address,
            biodata.district
        ).count { it.isNotBlank() }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Badge,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Biodata & Kependudukan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (filledCount > 0) "$filledCount/10 kolom terisi" else "Opsional — NIK, KK, NISN, TTL, Ibu, Alamat",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (filledCount > 0) StatusHadir else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Tutup bagian biodata" else "Buka bagian biodata"
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Jenjang Pendidikan",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(JENJANG_OPTIONS) { item ->
                                FilterChip(
                                    selected = biodata.jenjang.equals(item, ignoreCase = true),
                                    onClick = {
                                        if (enabled) onBiodataChange(biodata.copy(jenjang = item))
                                    },
                                    label = { Text(item) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = biodata.jenjang,
                            onValueChange = { onBiodataChange(biodata.copy(jenjang = it)) },
                            label = { Text("Jenjang (misal SD / SMP / SMA X)") },
                            singleLine = true,
                            enabled = enabled,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Jenis Kelamin",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = StudentBiodataHelper.normalizeGender(biodata.gender) == "L",
                                onClick = { if (enabled) onBiodataChange(biodata.copy(gender = "L")) },
                                label = { Text("Putra (L)") }
                            )
                            FilterChip(
                                selected = StudentBiodataHelper.normalizeGender(biodata.gender) == "P",
                                onClick = { if (enabled) onBiodataChange(biodata.copy(gender = "P")) },
                                label = { Text("Putri (P)") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = biodata.nisn,
                        onValueChange = { onBiodataChange(biodata.copy(nisn = it)) },
                        label = { Text("NISN (10 digit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = biodata.nik,
                        onValueChange = { onBiodataChange(biodata.copy(nik = it)) },
                        label = { Text("NIK Siswa (16 digit)") },
                        supportingText = if (StudentBiodataHelper.isCorruptedScientificNumber(biodata.nik)) {
                            { Text("Terdeteksi format ilmiah Excel (${biodata.nik}) — perbarui ke 16 digit asli", color = StatusSakit) }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = biodata.noKk,
                        onValueChange = { onBiodataChange(biodata.copy(noKk = it)) },
                        label = { Text("No. Kartu Keluarga (No. KK)") },
                        supportingText = if (StudentBiodataHelper.isCorruptedScientificNumber(biodata.noKk)) {
                            { Text("Terdeteksi format ilmiah Excel (${biodata.noKk}) — perbarui ke 16 digit asli", color = StatusSakit) }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = biodata.birthPlace,
                        onValueChange = { onBiodataChange(biodata.copy(birthPlace = it)) },
                        label = { Text("Tempat Lahir") },
                        placeholder = { Text("Kediri") },
                        singleLine = true,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val previewAge = remember(biodata.birthDate) {
                        StudentBiodataHelper.calculateAgeYears(biodata.birthDate)
                    }
                    OutlinedTextField(
                        value = biodata.birthDate,
                        onValueChange = { onBiodataChange(biodata.copy(birthDate = it)) },
                        label = { Text("Tanggal Lahir (dd-mm-yyyy)") },
                        placeholder = { Text("05-07-2010") },
                        supportingText = previewAge?.let { age ->
                            { Text("Usia otomatis: $age Tahun", color = StatusHadir) }
                        },
                        singleLine = true,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = biodata.motherName,
                        onValueChange = { onBiodataChange(biodata.copy(motherName = it)) },
                        label = { Text("Nama Ibu Kandung") },
                        singleLine = true,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = biodata.address,
                        onValueChange = { onBiodataChange(biodata.copy(address = it)) },
                        label = { Text("Alamat Lengkap") },
                        minLines = 2,
                        maxLines = 3,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = biodata.district,
                        onValueChange = { onBiodataChange(biodata.copy(district = it)) },
                        label = { Text("Kecamatan") },
                        placeholder = { Text("Kepung") },
                        singleLine = true,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
