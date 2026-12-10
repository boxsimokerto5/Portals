package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.attendance.StudentQrHelper
import com.example.data.export.SchoolReportExportHelper
import com.example.data.export.StudentIdCardPdfHelper
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.model.StudentCardCodeMode
import com.example.data.model.StudentCardLevelTheme
import com.example.data.model.StudentCardOrientation
import com.example.data.model.StudentCardPrintConfig
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class CardStudentFilterMode(val label: String) {
    ALL("Semua Siswa"),
    NIK_READY("NIK Lengkap"),
    CUSTOM("Pilih Siswa")
}

/**
 * Full-featured Student ID Card Studio & PDF Generator for Teachers and School Admins.
 * Uses School Logo/Name/NPSN/Principal from SchoolTenant and Student NIK Code-128 Barcode + QR.
 */
@Composable
fun StudentIdCardStudioSheet(
    school: SchoolTenant,
    scopeLabel: String,
    students: List<Student>,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(StudentCardPrintConfig()) }
    var showBackSide by remember { mutableStateOf(false) }
    var sampleIndex by remember { mutableIntStateOf(0) }
    var filterMode by remember { mutableStateOf(CardStudentFilterMode.ALL) }
    var selectedIds by remember(students) { mutableStateOf(students.map { it.id }.toSet()) }
    var isGenerating by remember { mutableStateOf(false) }
    var pendingPdfFile by remember { mutableStateOf<File?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val src = pendingPdfFile
        pendingPdfFile = null
        if (uri != null && src != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            src.inputStream().use { inp -> inp.copyTo(out) }
                        } ?: error("Tidak dapat menulis file PDF.")
                    }
                }
                res.onSuccess { onShowMessage("PDF Kartu Siswa berhasil disimpan.") }
                    .onFailure { onShowMessage(it.message ?: "Gagal menyimpan PDF.") }
            }
        }
    }

    val nikReadyCount = remember(students) { students.count { StudentQrHelper.hasValidNik(it) } }
    val missingNikCount = (students.size - nikReadyCount).coerceAtLeast(0)

    val targetStudents = remember(students, filterMode, selectedIds) {
        when (filterMode) {
            CardStudentFilterMode.ALL -> students
            CardStudentFilterMode.NIK_READY -> students.filter { StudentQrHelper.hasValidNik(it) }
            CardStudentFilterMode.CUSTOM -> students.filter { it.id in selectedIds }
        }
    }

    val previewPool = if (targetStudents.isNotEmpty()) targetStudents else students
    val activeSample = previewPool.getOrNull(sampleIndex.coerceIn(0, (previewPool.size - 1).coerceAtLeast(0)))

    val cardsPerPage = if (config.orientation == StudentCardOrientation.LANDSCAPE) 8 else 9

    fun runExport(onReady: (File) -> Unit) {
        if (targetStudents.isEmpty()) {
            onShowMessage("Pilih minimal 1 siswa terlebih dahulu.")
            return
        }
        scope.launch {
            isGenerating = true
            val res = withContext(Dispatchers.IO) {
                StudentIdCardPdfHelper.generateStudentIdCardsPdf(
                    context = context,
                    school = school,
                    scopeLabel = scopeLabel,
                    students = targetStudents,
                    config = config
                )
            }
            isGenerating = false
            res.onSuccess(onReady)
                .onFailure { onShowMessage(it.message ?: "Gagal membuat PDF Kartu Siswa.") }
        }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Cetak Kartu Siswa & Barcode NIK",
        subtitle = "${school.name} • Logo sekolah otomatis, desain TK/SD/SMP/SMA ($cardsPerPage kartu/halaman A4)"
    ) {
        if (students.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.Badge,
                title = "Belum Ada Siswa",
                message = "Tambahkan data siswa terlebih dahulu untuk membuat Kartu Pelajar & Barcode NIK."
            )
        } else {
            // 1. Live Interactive Preview + Sample Carousel
            if (activeSample != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                val size = previewPool.size.coerceAtLeast(1)
                                sampleIndex = (sampleIndex - 1 + size) % size
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Siswa sebelumnya")
                        }
                        Text(
                            text = "Pratinjau (${(sampleIndex % previewPool.size.coerceAtLeast(1)) + 1}/${previewPool.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = {
                                val size = previewPool.size.coerceAtLeast(1)
                                sampleIndex = (sampleIndex + 1) % size
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Siswa berikutnya")
                        }
                    }

                    OutlinedButton(
                        onClick = { showBackSide = !showBackSide },
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("card_studio_flip_btn")
                    ) {
                        Icon(Icons.Filled.FlipCameraAndroid, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (showBackSide) "Lihat Depan" else "Lihat Belakang")
                    }
                }

                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    StudentIdCardVisualPreview(
                        school = school,
                        student = activeSample,
                        config = config,
                        showBackSide = showBackSide,
                        onToggleSide = { showBackSide = !showBackSide }
                    )
                }
            }

            // 2. NIK Completeness Status Banner
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (missingNikCount == 0) StatusHadirBg.copy(alpha = 0.65f) else StatusIzinBg.copy(alpha = 0.65f)
                ),
                border = BorderStroke(
                    1.dp,
                    if (missingNikCount == 0) StatusHadir.copy(alpha = 0.35f) else StatusIzin.copy(alpha = 0.35f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = if (missingNikCount == 0) Icons.Filled.Badge else Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = if (missingNikCount == 0) StatusHadir else StatusIzin
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$nikReadyCount/${students.size} Siswa Memiliki NIK Valid",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (missingNikCount == 0) StatusHadir else Color(0xFF92400E)
                        )
                        Text(
                            text = if (missingNikCount == 0) {
                                "Semua barcode memakai 16 digit NIK resmi & langsung dikenali Scanner."
                            } else {
                                "$missingNikCount siswa belum punya NIK lengkap (otomatis cadangan NISN/NIS pada barcode)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 3. Jenjang Theme Selection
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tema Desain Jenjang Sekolah",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    StudentCardLevelTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = config.themeOverride == theme,
                            onClick = { config = config.copy(themeOverride = theme) },
                            label = { Text(theme.label) }
                        )
                    }
                }
            }

            // 4. Orientation & Scan Code Mode
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Orientasi & Mode Barcode",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    StudentCardOrientation.entries.forEach { ori ->
                        FilterChip(
                            selected = config.orientation == ori,
                            onClick = { config = config.copy(orientation = ori) },
                            label = { Text(ori.label) }
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    StudentCardCodeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = config.codeMode == mode,
                            onClick = { config = config.copy(codeMode = mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }

            // 5. Privacy Mask, Duplex Back-Side & Validity Fields
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sensor Digit Tengah NIK", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Tampilkan 3578••••••••0012 di teks (barcode tetap 16 digit NIK penuh)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = config.maskNikDigits,
                            onCheckedChange = { config = config.copy(maskNikDigits = it) }
                        )
                    }
                    HorizontalDivider()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sertakan Sisi Belakang (2 Sisi)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Berisi Tata Tertib, Kontak Sekolah & TTD Kepala Sekolah sejajar cetak bolak-balik",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = config.includeBackSide,
                            onCheckedChange = { config = config.copy(includeBackSide = it) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = config.academicYear,
                            onValueChange = { config = config.copy(academicYear = it.take(20)) },
                            label = { Text("Tahun Ajaran") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = config.validUntilLabel,
                            onValueChange = { config = config.copy(validUntilLabel = it.take(30)) },
                            label = { Text("Masa Berlaku") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 6. Student Selection Filter
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Daftar Siswa Siap Cetak (${targetStudents.size} dipilih)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    CardStudentFilterMode.entries.forEach { mode ->
                        FilterChip(
                            selected = filterMode == mode,
                            onClick = { filterMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }

                if (filterMode == CardStudentFilterMode.CUSTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { selectedIds = students.map { it.id }.toSet() },
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) { Text("Pilih Semua") }
                        OutlinedButton(
                            onClick = { selectedIds = emptySet() },
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) { Text("Kosongkan") }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        students.forEach { st ->
                            val checked = st.id in selectedIds
                            val (token, isNik) = remember(st) { StudentQrHelper.resolveBarcodeToken(st) }
                            val hasNik = remember(st) { StudentQrHelper.hasValidNik(st) }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (checked) StatusHadirBg.copy(alpha = 0.45f) else Color.White,
                                border = BorderStroke(
                                    1.dp,
                                    if (checked) StatusHadir.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedIds = if (checked) selectedIds - st.id else selectedIds + st.id
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { next ->
                                            selectedIds = if (next) selectedIds + st.id else selectedIds - st.id
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = st.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${st.className} • ${if (isNik) "NIK" else "Fallback"}: $token",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = if (hasNik) StatusHadir else StatusAlpha,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    StatusPill(
                                        text = if (hasNik) "NIK OK" else "Non-NIK",
                                        textColor = if (hasNik) StatusHadir else StatusIzin,
                                        backgroundColor = if (hasNik) StatusHadirBg else StatusIzinBg
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isGenerating) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // 7. Action Buttons (Print / Save PDF / Share PDF)
            Button(
                onClick = {
                    runExport { file ->
                        SchoolReportExportHelper.printPdfFile(context, file, "Kartu Siswa $scopeLabel")
                            .onFailure { onShowMessage(it.message ?: "Gagal membuka cetak PDF.") }
                    }
                },
                enabled = !isGenerating && targetStudents.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0369A1)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("student_cards_print_btn")
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Cetak Kartu Siswa (${targetStudents.size} Kartu)")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        runExport { file ->
                            pendingPdfFile = file
                            savePdfLauncher.launch(file.name)
                        }
                    },
                    enabled = !isGenerating && targetStudents.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("student_cards_save_pdf_btn")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan PDF")
                }
                OutlinedButton(
                    onClick = {
                        runExport { file ->
                            SchoolReportExportHelper.shareExportFile(
                                context,
                                file,
                                "application/pdf",
                                "Bagikan PDF Kartu Siswa"
                            ).onFailure { onShowMessage(it.message ?: "Gagal membagikan PDF.") }
                        }
                    },
                    enabled = !isGenerating && targetStudents.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("student_cards_share_btn")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bagikan PDF")
                }
            }
        }

        OutlinedButton(
            onClick = onDismiss,
            enabled = !isGenerating,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Tutup")
        }
    }
}
