package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SchoolClassRoom
import com.example.data.model.Student
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg

private enum class PromotionSheetMode {
    PROMOTE_GRADUATE,
    ACADEMIC_YEAR_ROLLOVER
}

private data class PromotionSuggestion(
    val suggestGraduation: Boolean,
    val suggestedTargetClass: String,
    val suggestedNextAcademicYear: String,
    val suggestedAlumniLabel: String
)

private fun suggestNextAcademicYear(currentYear: String): String {
    val match = Regex("(\\d{4})\\s*/\\s*(\\d{4})").find(currentYear)
    return if (match != null) {
        val y1 = match.groupValues[1].toIntOrNull() ?: 2025
        val y2 = match.groupValues[2].toIntOrNull() ?: 2026
        "${y1 + 1}/${y2 + 1}"
    } else {
        "2026/2027"
    }
}

private fun suggestPromotionForClass(sourceClassName: String, currentAcademicYear: String): PromotionSuggestion {
    val cleanCurrentYear = currentAcademicYear.trim().ifBlank { "2025/2026" }
    val nextYear = suggestNextAcademicYear(cleanCurrentYear)
    val numMatch = Regex("\\d+").find(sourceClassName)
    val grade = numMatch?.value?.toIntOrNull()
    val suggestGraduation = grade == 6 || grade == 9 || grade == 12
    val nextClass = if (numMatch != null && grade != null) {
        sourceClassName.replaceRange(numMatch.range, (grade + 1).toString())
    } else {
        "$sourceClassName Lanjut"
    }
    return PromotionSuggestion(
        suggestGraduation = suggestGraduation,
        suggestedTargetClass = nextClass,
        suggestedNextAcademicYear = nextYear,
        suggestedAlumniLabel = "Alumni $cleanCurrentYear"
    )
}

@Composable
fun ClassPromotionAndAcademicYearSheet(
    classes: List<SchoolClassRoom>,
    allStudents: List<Student>,
    initialSourceClass: SchoolClassRoom? = null,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmPromotion: (
        sourceClass: SchoolClassRoom?,
        sourceClassName: String,
        selectedStudentIds: Set<String>,
        classStudents: List<Student>,
        isGraduation: Boolean,
        targetClassName: String,
        newAcademicYear: String,
        updateClassAcademicYear: Boolean
    ) -> Unit,
    onConfirmRolloverYear: (
        classIds: List<String>,
        newAcademicYear: String
    ) -> Unit
) {
    // Combine registered active non-Alumni classes with any active student class names
    val activeSourceOptions = remember(classes, allStudents) {
        val activeRegistered = classes.filter { !it.className.trim().startsWith("Alumni", ignoreCase = true) }
        val registeredKeys = activeRegistered.map { it.className.trim().lowercase() }.toSet()
        val extra = allStudents
            .map { it.className.trim() }
            .filter {
                it.isNotEmpty() &&
                    !it.startsWith("Alumni", ignoreCase = true) &&
                    !registeredKeys.contains(it.lowercase())
            }
            .distinctBy { it.lowercase() }
            .map { name -> SchoolClassRoom(id = "unregistered_${name.lowercase()}", className = name) }
        (activeRegistered + extra).sortedBy { it.className.lowercase() }
    }

    var sheetMode by remember { mutableStateOf(PromotionSheetMode.PROMOTE_GRADUATE) }
    var selectedSourceName by remember {
        mutableStateOf(
            initialSourceClass?.className
                ?: activeSourceOptions.firstOrNull { cls ->
                    allStudents.any { it.className.equals(cls.className, ignoreCase = true) }
                }?.className
                ?: activeSourceOptions.firstOrNull()?.className
                ?: ""
        )
    }
    val selectedSourceClass = remember(selectedSourceName, activeSourceOptions) {
        activeSourceOptions.firstOrNull { it.className.equals(selectedSourceName, ignoreCase = true) }
    }
    val classStudents = remember(selectedSourceName, allStudents) {
        if (selectedSourceName.isBlank()) emptyList()
        else allStudents
            .filter { it.className.equals(selectedSourceName, ignoreCase = true) }
            .sortedBy { it.name.lowercase() }
    }

    var isGraduation by remember { mutableStateOf(false) }
    var targetClassName by remember { mutableStateOf("") }
    var alumniLabel by remember { mutableStateOf("Alumni 2025/2026") }
    var newAcademicYear by remember { mutableStateOf("2026/2027") }
    var updateClassYear by remember { mutableStateOf(true) }
    var studentFilterQuery by remember { mutableStateOf("") }
    var selectedStudentIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    // Re-initialize smart defaults & pre-select ALL students whenever source class changes
    LaunchedEffect(selectedSourceName, classStudents.size) {
        if (selectedSourceName.isNotBlank()) {
            val suggestion = suggestPromotionForClass(
                sourceClassName = selectedSourceName,
                currentAcademicYear = selectedSourceClass?.academicYear.orEmpty()
            )
            isGraduation = suggestion.suggestGraduation
            targetClassName = suggestion.suggestedTargetClass
            alumniLabel = suggestion.suggestedAlumniLabel
            newAcademicYear = suggestion.suggestedNextAcademicYear
            selectedStudentIds = classStudents.map { it.id }.toSet()
            studentFilterQuery = ""
        }
    }

    // Rollover mode state
    val registeredActiveClasses = remember(classes) {
        classes.filter { !it.className.trim().startsWith("Alumni", ignoreCase = true) && !it.id.startsWith("unregistered_") }
    }
    var rolloverAcademicYear by remember {
        mutableStateOf(
            suggestNextAcademicYear(
                registeredActiveClasses.firstOrNull()?.academicYear.orEmpty().ifBlank { "2025/2026" }
            )
        )
    }
    var rolloverClassIds by remember(registeredActiveClasses) {
        mutableStateOf(registeredActiveClasses.map { it.id }.toSet())
    }

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = "Kenaikan Kelas & Tahun Ajaran",
        subtitle = "Naikkan satu kelas sekaligus, tandai kelulusan/alumni, atau perbarui tahun ajaran"
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = sheetMode == PromotionSheetMode.PROMOTE_GRADUATE,
                onClick = { if (!isBusy) sheetMode = PromotionSheetMode.PROMOTE_GRADUATE },
                leadingIcon = { Icon(Icons.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Naik Kelas / Lulus") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("adm_promo_mode_promote")
            )
            FilterChip(
                selected = sheetMode == PromotionSheetMode.ACADEMIC_YEAR_ROLLOVER,
                onClick = { if (!isBusy) sheetMode = PromotionSheetMode.ACADEMIC_YEAR_ROLLOVER },
                leadingIcon = { Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Tahun Ajaran") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("adm_promo_mode_rollover")
            )
        }

        if (sheetMode == PromotionSheetMode.PROMOTE_GRADUATE) {
            if (activeSourceOptions.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StatusSakitBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada kelas aktif yang dapat dinaikkan. Buat kelas dan tambahkan siswa terlebih dahulu.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Tutup") }
                return@PortalModalBottomSheet
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "1. Pilih Kelas Asal",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(activeSourceOptions, key = { "promo_src_${it.className}" }) { cls ->
                        val count = allStudents.count { it.className.equals(cls.className, ignoreCase = true) }
                        FilterChip(
                            selected = selectedSourceName.equals(cls.className, ignoreCase = true),
                            onClick = { if (!isBusy) selectedSourceName = cls.className },
                            label = { Text("${cls.className} ($count)") }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "2. Tujuan Pergantian Kelas",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = !isGraduation,
                        onClick = { if (!isBusy) isGraduation = false },
                        leadingIcon = { Icon(Icons.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Naik ke Kelas Baru") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adm_promo_action_promote")
                    )
                    FilterChip(
                        selected = isGraduation,
                        onClick = { if (!isBusy) isGraduation = true },
                        leadingIcon = { Icon(Icons.Filled.School, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Tandai Lulus / Alumni") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adm_promo_action_graduate")
                    )
                }
            }

            if (!isGraduation) {
                val otherClasses = activeSourceOptions.filter {
                    !it.className.equals(selectedSourceName, ignoreCase = true)
                }
                if (otherClasses.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(otherClasses, key = { "promo_dst_${it.className}" }) { cls ->
                            FilterChip(
                                selected = targetClassName.equals(cls.className, ignoreCase = true),
                                onClick = { if (!isBusy) targetClassName = cls.className },
                                label = { Text(cls.className) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = targetClassName,
                    onValueChange = { targetClassName = it },
                    label = { Text("Kelas Tujuan *") },
                    placeholder = { Text("Misal: Kelas 5A") },
                    singleLine = true,
                    enabled = !isBusy,
                    supportingText = {
                        val exists = activeSourceOptions.any { it.className.equals(targetClassName.trim(), ignoreCase = true) }
                        Text(
                            if (targetClassName.trim().equals(selectedSourceName.trim(), ignoreCase = true)) {
                                "Kelas tujuan harus berbeda dari kelas asal."
                            } else if (!exists && targetClassName.isNotBlank()) {
                                "Kelas '$targetClassName' belum terdaftar — akan dibuat otomatis saat diproses."
                            } else {
                                "Siswa yang dipilih akan dipindahkan ke $targetClassName beserta wali kelasnya."
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adm_promo_target_input")
                )
            } else {
                OutlinedTextField(
                    value = alumniLabel,
                    onValueChange = { alumniLabel = it },
                    label = { Text("Label Kelulusan / Alumni *") },
                    placeholder = { Text("Misal: Alumni 2025/2026") },
                    singleLine = true,
                    enabled = !isBusy,
                    supportingText = {
                        Text("Siswa lulus dipindahkan ke status Alumni agar tidak memicu pengingat absen harian, namun riwayat nilai & tabungan tetap tersimpan.")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adm_promo_alumni_input")
                )
            }

            OutlinedTextField(
                value = newAcademicYear,
                onValueChange = { newAcademicYear = it },
                label = { Text("Tahun Ajaran Baru") },
                placeholder = { Text("2026/2027") },
                singleLine = true,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("adm_promo_year_input")
            )

            if (!isGraduation) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Perbarui Tahun Ajaran Kelas",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Atur tahun ajaran kelas asal & tujuan ke $newAcademicYear",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = updateClassYear, onCheckedChange = { updateClassYear = it })
                    }
                }
            }

            // Student selection list (pre-selected by default, uncheck to keep student in current grade!)
            val retainedCount = (classStudents.size - selectedStudentIds.size).coerceAtLeast(0)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "3. Pilih Siswa (${selectedStudentIds.size}/${classStudents.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (retainedCount > 0) {
                            "$retainedCount siswa tidak dicentang (Tinggal Kelas di $selectedSourceName)"
                        } else {
                            "Semua siswa dicentang otomatis. Hapus centang jika ada yang tinggal kelas."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (retainedCount > 0) StatusSakit else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (classStudents.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            selectedStudentIds = if (selectedStudentIds.size == classStudents.size) {
                                emptySet()
                            } else {
                                classStudents.map { it.id }.toSet()
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (selectedStudentIds.size == classStudents.size) "Kosongkan" else "Pilih Semua")
                    }
                }
            }

            if (classStudents.size > 6) {
                OutlinedTextField(
                    value = studentFilterQuery,
                    onValueChange = { studentFilterQuery = it },
                    label = { Text("Cari nama atau NIS siswa di $selectedSourceName...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val visibleStudents = remember(classStudents, studentFilterQuery) {
                val q = studentFilterQuery.trim()
                if (q.isEmpty()) classStudents
                else classStudents.filter {
                    it.name.contains(q, ignoreCase = true) || it.nis.contains(q, ignoreCase = true)
                }
            }

            if (classStudents.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada siswa di kelas $selectedSourceName.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        visibleStudents.forEachIndexed { idx, student ->
                            val isChecked = selectedStudentIds.contains(student.id)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable(enabled = !isBusy) {
                                        selectedStudentIds = if (isChecked) {
                                            selectedStudentIds - student.id
                                        } else {
                                            selectedStudentIds + student.id
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        selectedStudentIds = if (checked) {
                                            selectedStudentIds + student.id
                                        } else {
                                            selectedStudentIds - student.id
                                        }
                                    },
                                    enabled = !isBusy
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = student.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "NIS ${student.nis}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = when {
                                        !isChecked -> "Tinggal Kelas"
                                        isGraduation -> "Lulus / Alumni"
                                        else -> "Naik → ${targetClassName.trim().ifBlank { "?" }}"
                                    },
                                    textColor = when {
                                        !isChecked -> StatusSakit
                                        isGraduation -> StatusIzin
                                        else -> StatusHadir
                                    },
                                    backgroundColor = when {
                                        !isChecked -> StatusSakitBg
                                        isGraduation -> StatusIzinBg
                                        else -> StatusHadirBg
                                    }
                                )
                            }
                            if (idx < visibleStudents.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }

            val resolvedTarget = if (isGraduation) alumniLabel.trim() else targetClassName.trim()
            val canSubmit = !isBusy &&
                selectedStudentIds.isNotEmpty() &&
                resolvedTarget.isNotEmpty() &&
                (isGraduation || !resolvedTarget.equals(selectedSourceName.trim(), ignoreCase = true))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) { Text("Batal") }
                Button(
                    onClick = {
                        onConfirmPromotion(
                            selectedSourceClass,
                            selectedSourceName,
                            selectedStudentIds,
                            classStudents,
                            isGraduation,
                            resolvedTarget,
                            newAcademicYear.trim(),
                            updateClassYear
                        )
                    },
                    enabled = canSubmit,
                    modifier = Modifier
                        .weight(1.5f)
                        .heightIn(min = 48.dp)
                        .testTag("adm_promo_submit_btn")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Memproses...")
                    } else {
                        Text(
                            text = if (isGraduation) {
                                "Luluskan ${selectedStudentIds.size} Siswa"
                            } else {
                                "Naikkan ${selectedStudentIds.size} Siswa"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            // ACADEMIC YEAR ROLLOVER MODE
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StatusIzinBg,
                border = BorderStroke(1.dp, StatusIzin.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = StatusIzin)
                    Text(
                        text = "Perbarui label Tahun Ajaran untuk kelas terpilih secara serentak tanpa menghapus siswa, absensi, atau catatan tabungan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            val suggestions = remember { listOf("2025/2026", "2026/2027", "2027/2028") }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(suggestions) { yr ->
                    FilterChip(
                        selected = rolloverAcademicYear.trim() == yr,
                        onClick = { if (!isBusy) rolloverAcademicYear = yr },
                        label = { Text("T.A. $yr") }
                    )
                }
            }

            OutlinedTextField(
                value = rolloverAcademicYear,
                onValueChange = { rolloverAcademicYear = it },
                label = { Text("Tahun Ajaran Baru *") },
                placeholder = { Text("2026/2027") },
                singleLine = true,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("adm_rollover_year_input")
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Pilih Kelas (${rolloverClassIds.size}/${registeredActiveClasses.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                if (registeredActiveClasses.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            rolloverClassIds = if (rolloverClassIds.size == registeredActiveClasses.size) {
                                emptySet()
                            } else {
                                registeredActiveClasses.map { it.id }.toSet()
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (rolloverClassIds.size == registeredActiveClasses.size) "Kosongkan" else "Pilih Semua")
                    }
                }
            }

            if (registeredActiveClasses.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada kelas terdaftar di daftar kelas.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        registeredActiveClasses.forEachIndexed { idx, cls ->
                            val isChecked = rolloverClassIds.contains(cls.id)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable(enabled = !isBusy) {
                                        rolloverClassIds = if (isChecked) {
                                            rolloverClassIds - cls.id
                                        } else {
                                            rolloverClassIds + cls.id
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        rolloverClassIds = if (checked) rolloverClassIds + cls.id else rolloverClassIds - cls.id
                                    },
                                    enabled = !isBusy
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cls.className, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "Saat ini: T.A. ${cls.academicYear.ifBlank { "-" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (idx < registeredActiveClasses.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) { Text("Batal") }
                Button(
                    onClick = {
                        onConfirmRolloverYear(rolloverClassIds.toList(), rolloverAcademicYear.trim())
                    },
                    enabled = !isBusy && rolloverClassIds.isNotEmpty() && rolloverAcademicYear.trim().isNotEmpty(),
                    modifier = Modifier
                        .weight(1.5f)
                        .heightIn(min = 48.dp)
                        .testTag("adm_rollover_submit_btn")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Menyimpan...")
                    } else {
                        Text("Simpan T.A. (${rolloverClassIds.size} Kelas)")
                    }
                }
            }
        }
    }
}
