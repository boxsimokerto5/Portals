package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.auth.openWhatsAppWithText
import com.example.data.csv.SchoolCsvHelper
import com.example.data.csv.StudentCsvRow
import com.example.data.csv.TeacherCsvRow
import com.example.data.export.SchoolReportExportHelper
import com.example.data.model.GeneratedAccountCredential
import com.example.data.model.PortalRole
import com.example.data.model.PrintableAccountCard
import com.example.data.model.SchoolClassRoom
import com.example.data.model.SchoolTenant
import com.example.data.model.Student
import com.example.data.model.StudentBiodataInput
import com.example.data.model.TeacherProfile
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentBiodataFormFields
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg

@Composable
fun CreateTeacherAutoSheet(
    classes: List<SchoolClassRoom>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, email: String, phone: String, className: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var className by remember { mutableStateOf(classes.firstOrNull()?.className ?: "Kelas 5A") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = "Tambah Guru (Akun Otomatis)",
        subtitle = "Sistem otomatis membuatkan password aman untuk dibagikan ke guru"
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = StatusHadirBg.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(10.dp)
            ) {
                Icon(Icons.Filled.Key, contentDescription = null, tint = StatusHadir, modifier = Modifier.size(18.dp))
                Text(
                    text = "Username pendek (contoh: guru.ratna.1) & password dibuat otomatis agar mudah dihafal. Kosongkan kolom email bila memakai username otomatis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Lengkap & Gelar Guru") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_teacher_name_input")
        )
        OutlinedTextField(
            value = className,
            onValueChange = { className = it },
            label = { Text("Kelas Binaan") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_teacher_class_input")
        )
        if (classes.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                classes.take(4).forEach { cls ->
                    FilterChip(
                        selected = className.equals(cls.className, ignoreCase = true),
                        onClick = { className = cls.className },
                        label = { Text(cls.className, maxLines = 1) }
                    )
                }
            }
        }
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' } },
            label = { Text("No. WhatsApp Guru (Opsional)") },
            placeholder = { Text("0812xxxxxxxx") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Username / Email Login (Opsional = Otomatis)") },
            placeholder = { Text("Kosongkan = otomatis guru.nama.1") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("Batal") }
            Button(
                onClick = { onConfirm(name, email, phone, className) },
                enabled = !isBusy && name.trim().isNotEmpty() && className.trim().isNotEmpty(),
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_create_teacher_submit")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Buat Akun")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAddStudentAutoSheet(
    teachers: List<TeacherProfile>,
    classes: List<SchoolClassRoom>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        teacher: TeacherProfile?,
        name: String,
        nis: String,
        className: String,
        parentName: String,
        savings: Long,
        autoCreateParent: Boolean,
        parentEmail: String,
        parentPhone: String,
        biodata: StudentBiodataInput
    ) -> Unit
) {
    var selectedTeacher by remember { mutableStateOf(teachers.firstOrNull()) }
    var expanded by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var nis by remember { mutableStateOf("") }
    var className by remember {
        mutableStateOf(
            selectedTeacher?.className?.ifBlank { null }
                ?: classes.firstOrNull()?.className
                ?: "Kelas 5A"
        )
    }
    var parentName by remember { mutableStateOf("") }
    var savingsText by remember { mutableStateOf("0") }
    var autoCreateParent by remember { mutableStateOf(true) }
    var parentPhone by remember { mutableStateOf("") }
    var parentEmail by remember { mutableStateOf("") }
    var biodata by remember { mutableStateOf(StudentBiodataInput()) }

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = "Tambah Data Siswa",
        subtitle = "Sekaligus buatkan akun Wali Murid otomatis bila diperlukan"
    ) {
        if (teachers.isNotEmpty()) {
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                OutlinedTextField(
                    value = selectedTeacher?.let { "${it.displayName} (${it.className})" } ?: "Belum ada wali kelas",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Wali Kelas") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    teachers.forEach { t ->
                        DropdownMenuItem(
                            text = { Text("${t.displayName} (${t.className})") },
                            onClick = {
                                selectedTeacher = t
                                className = t.className
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Lengkap Siswa") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = nis,
            onValueChange = { nis = it },
            label = { Text("NIS") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = className,
            onValueChange = { className = it },
            label = { Text("Kelas") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = parentName,
            onValueChange = { parentName = it },
            label = { Text("Nama Orang Tua / Wali") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = savingsText,
            onValueChange = { savingsText = it.filter { ch -> ch.isDigit() } },
            label = { Text("Saldo Awal Tabungan (Rp)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth()
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Otomatis Buat Akun Wali Murid", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Password dibuat sistem & langsung siap dikirim ke WA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = autoCreateParent, onCheckedChange = { autoCreateParent = it })
            }
        }

        if (autoCreateParent) {
            OutlinedTextField(
                value = parentPhone,
                onValueChange = { parentPhone = it.filter { ch -> ch.isDigit() || ch == '+' } },
                label = { Text("No. WA Wali Murid (Opsional)") },
                placeholder = { Text("0812xxxxxxxx") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = parentEmail,
                onValueChange = { parentEmail = it },
                label = { Text("Email Wali (Opsional = Otomatis)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth()
            )
        }

        StudentBiodataFormFields(
            biodata = biodata,
            onBiodataChange = { biodata = it },
            enabled = !isBusy,
            initiallyExpanded = false
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("Batal") }
            Button(
                onClick = {
                    onConfirm(
                        selectedTeacher,
                        name,
                        nis,
                        className,
                        parentName,
                        savingsText.toLongOrNull() ?: 0L,
                        autoCreateParent,
                        parentEmail,
                        parentPhone,
                        biodata
                    )
                },
                enabled = !isBusy && name.isNotBlank() && nis.isNotBlank() && className.isNotBlank() && parentName.isNotBlank(),
                modifier = Modifier.weight(1.3f).heightIn(min = 48.dp)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Simpan Siswa")
            }
        }
    }
}

@Composable
fun CreateParentAutoSheet(
    student: Student,
    existingParents: List<TeacherProfile>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreateAuto: (parentName: String, email: String, phone: String) -> Unit,
    onLinkExisting: (TeacherProfile) -> Unit
) {
    var parentName by remember { mutableStateOf(student.parentName) }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = "Buat Akun Wali Otomatis",
        subtitle = "Untuk siswa: ${student.name} (${student.className})"
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = StatusHadirBg.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(10.dp)
            ) {
                Icon(Icons.Filled.Key, contentDescription = null, tint = StatusHadir, modifier = Modifier.size(18.dp))
                Text(
                    text = "Password akan dibuat otomatis oleh sistem dan langsung siap dikirim ke WhatsApp Wali Murid.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        OutlinedTextField(
            value = parentName,
            onValueChange = { parentName = it },
            label = { Text("Nama Orang Tua / Wali") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' } },
            label = { Text("No. WhatsApp Wali (Opsional)") },
            placeholder = { Text("0812xxxxxxxx") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Login Wali (Opsional = Otomatis)") },
            placeholder = { Text("Kosongkan untuk email otomatis") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { onCreateAuto(parentName, email, phone) },
            enabled = !isBusy && parentName.isNotBlank(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text("Buat Akun & Tampilkan Password")
        }

        if (existingParents.isNotEmpty()) {
            Text(
                text = "Atau tautkan ke akun wali yang sudah ada (untuk adik/kakak):",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            existingParents.take(5).forEach { p ->
                OutlinedButton(
                    onClick = { onLinkExisting(p) },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                ) {
                    Text("Tautkan ke ${p.displayName} (${p.email ?: ""})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateOrEditClassSheet(
    editingClass: SchoolClassRoom?,
    teachers: List<TeacherProfile>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (className: String, academicYear: String, teacher: TeacherProfile?) -> Unit
) {
    var className by remember { mutableStateOf(editingClass?.className ?: "") }
    var academicYear by remember { mutableStateOf(editingClass?.academicYear?.ifBlank { null } ?: "2025/2026") }
    var selectedTeacher by remember {
        mutableStateOf(
            teachers.firstOrNull { it.userId == editingClass?.teacherUserId }
        )
    }
    var teacherDropdownOpen by remember { mutableStateOf(false) }

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = if (editingClass == null) "Buat Kelas Baru" else "Ubah Kelas & Wali Kelas",
        subtitle = "Tetapkan nama kelas dan guru wali kelasnya"
    ) {
        OutlinedTextField(
            value = className,
            onValueChange = { className = it },
            label = { Text("Nama Kelas (contoh: Kelas 5A)") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_class_name_input")
        )
        OutlinedTextField(
            value = academicYear,
            onValueChange = { academicYear = it },
            label = { Text("Tahun Ajaran") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth()
        )

        ExposedDropdownMenuBox(
            expanded = teacherDropdownOpen,
            onExpandedChange = { teacherDropdownOpen = !teacherDropdownOpen }
        ) {
            OutlinedTextField(
                value = selectedTeacher?.let { "${it.displayName} (${it.email ?: ""})" } ?: "Belum ditetapkan",
                onValueChange = {},
                readOnly = true,
                label = { Text("Wali Kelas / Guru") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = teacherDropdownOpen) },
                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = teacherDropdownOpen,
                onDismissRequest = { teacherDropdownOpen = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Belum ditetapkan") },
                    onClick = {
                        selectedTeacher = null
                        teacherDropdownOpen = false
                    }
                )
                teachers.forEach { t ->
                    DropdownMenuItem(
                        text = { Text("${t.displayName} • ${t.className}") },
                        onClick = {
                            selectedTeacher = t
                            teacherDropdownOpen = false
                        }
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("Batal") }
            Button(
                onClick = { onConfirm(className, academicYear, selectedTeacher) },
                enabled = !isBusy && className.trim().isNotEmpty(),
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_save_class_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Simpan Kelas")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageClassRosterSheet(
    classRoom: SchoolClassRoom,
    teachers: List<TeacherProfile>,
    allStudents: List<Student>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (selectedTeacher: TeacherProfile?, selectedStudentIds: List<String>) -> Unit
) {
    var selectedTeacher by remember {
        mutableStateOf(teachers.firstOrNull { it.userId == classRoom.teacherUserId })
    }
    var teacherDropdownOpen by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var selectedIds by remember(classRoom.id, allStudents) {
        mutableStateOf(
            allStudents.filter { it.className.equals(classRoom.className, ignoreCase = true) }
                .map { it.id }
                .toSet()
        )
    }

    val filteredStudents = remember(allStudents, search) {
        val q = search.trim()
        if (q.isEmpty()) allStudents
        else allStudents.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.nis.contains(q, ignoreCase = true) ||
                it.className.contains(q, ignoreCase = true)
        }
    }

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = "Kelola ${classRoom.className}",
        subtitle = "Pilih wali kelas & masukkan siswa ke dalam kelas ini"
    ) {
        ExposedDropdownMenuBox(
            expanded = teacherDropdownOpen,
            onExpandedChange = { teacherDropdownOpen = !teacherDropdownOpen }
        ) {
            OutlinedTextField(
                value = selectedTeacher?.displayName ?: "Belum ada wali kelas",
                onValueChange = {},
                readOnly = true,
                label = { Text("Guru / Wali Kelas") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = teacherDropdownOpen) },
                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = teacherDropdownOpen,
                onDismissRequest = { teacherDropdownOpen = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Belum ada wali kelas") },
                    onClick = {
                        selectedTeacher = null
                        teacherDropdownOpen = false
                    }
                )
                teachers.forEach { t ->
                    DropdownMenuItem(
                        text = { Text("${t.displayName} (saat ini: ${t.className})") },
                        onClick = {
                            selectedTeacher = t
                            teacherDropdownOpen = false
                        }
                    )
                }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Cari siswa untuk dimasukkan ke kelas...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Dipilih: ${selectedIds.size} siswa",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedButton(
                onClick = {
                    val visibleIds = filteredStudents.map { it.id }.toSet()
                    selectedIds = if (visibleIds.all { it in selectedIds }) {
                        selectedIds - visibleIds
                    } else {
                        selectedIds + visibleIds
                    }
                },
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Text(
                    if (filteredStudents.isNotEmpty() && filteredStudents.all { it.id in selectedIds }) "Batal Pilih"
                    else "Pilih Semua"
                )
            }
        }

        if (filteredStudents.isEmpty()) {
            Text(
                text = "Belum ada data siswa. Tambahkan atau upload CSV siswa terlebih dahulu.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                filteredStudents.take(40).forEach { st ->
                    val checked = st.id in selectedIds
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (checked) StatusHadirBg.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, if (checked) StatusHadir.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedIds = if (checked) selectedIds - st.id else selectedIds + st.id
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedIds = if (isChecked) selectedIds + st.id else selectedIds - st.id
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "NIS ${st.nis} • Kelas saat ini: ${st.className.ifBlank { "-" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (filteredStudents.size > 40) {
                    Text(
                        text = "Menampilkan 40 siswa pertama. Gunakan kotak pencarian untuk siswa lainnya.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("Batal") }
            Button(
                onClick = { onSave(selectedTeacher, selectedIds.toList()) },
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_save_roster_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Simpan Kelas & Siswa")
            }
        }
    }
}

@Composable
fun CsvUploadTeachersSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onImport: (List<TeacherCsvRow>) -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    var csvText by remember { mutableStateOf("") }
    var fileNote by remember { mutableStateOf<String?>(null) }
    var lastSavedUri by remember { mutableStateOf<Uri?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            SchoolCsvHelper.readTextFromUri(context, uri)
                .onSuccess { text ->
                    csvText = text
                    lastSavedUri = null
                    fileNote = "File CSV berhasil dimuat."
                }
                .onFailure { err ->
                    fileNote = err.message ?: "Gagal membaca file CSV."
                }
        }
    }

    val downloadTemplateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            SchoolCsvHelper.writeExcelCsvToUri(context, uri, SchoolCsvHelper.TEACHER_CSV_TEMPLATE)
                .onSuccess {
                    lastSavedUri = uri
                    fileNote = "Template Excel CSV guru berhasil disimpan (${SchoolCsvHelper.TEACHER_TEMPLATE_FILENAME})."
                }
                .onFailure { err ->
                    fileNote = err.message ?: "Gagal menyimpan file template CSV."
                }
        }
    }

    val parsedRows = remember(csvText) { SchoolCsvHelper.parseTeachersCsv(csvText) }

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = "Upload Data Guru (CSV)",
        subtitle = "Impor banyak guru sekaligus & buat akun + password otomatis"
    ) {
        Text(
            text = "Format kolom: Nama Guru ; Email (opsional) ; No WA ; Kelas. File unduhan sudah memakai format Excel CSV (UTF-8 BOM).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    launcher.launch(
                        arrayOf(
                            "text/*",
                            "text/csv",
                            "text/comma-separated-values",
                            "application/csv",
                            "application/vnd.ms-excel"
                        )
                    )
                },
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_csv_teachers_pick")
            ) {
                Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pilih CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton(
                onClick = {
                    runCatching {
                        downloadTemplateLauncher.launch(SchoolCsvHelper.TEACHER_TEMPLATE_FILENAME)
                    }.onFailure {
                        fileNote = "Tidak dapat membuka pemilih penyimpanan file."
                    }
                },
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1.15f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_csv_teachers_download")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Download CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    csvText = SchoolCsvHelper.TEACHER_CSV_TEMPLATE
                    fileNote = "Contoh template dimuat. Silakan ubah sesuai data sekolah."
                },
                enabled = !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text("Contoh CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = {
                    clipboardManager.setText(AnnotatedString(SchoolCsvHelper.TEACHER_CSV_TEMPLATE))
                    fileNote = "Template format CSV guru disalin ke papan klip."
                },
                enabled = !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Salin Format", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        fileNote?.let { note ->
            Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }

        lastSavedUri?.let { savedUri ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusHadirBg.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Siap dibuka di Microsoft Excel / Sheets",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusHadir,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val openIntent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(savedUri, "text/csv")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(openIntent) }
                                .onFailure {
                                    fileNote = "File tersimpan. Silakan buka dari aplikasi Microsoft Excel, WPS, atau File Manager."
                                }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Buka Excel")
                    }
                }
            }
        }

        OutlinedTextField(
            value = csvText,
            onValueChange = { csvText = it },
            label = { Text("Isi / Tempel Data CSV Guru") },
            placeholder = { Text(SchoolCsvHelper.TEACHER_CSV_TEMPLATE) },
            minLines = 4,
            maxLines = 7,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_csv_teachers_input")
        )

        if (parsedRows.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = StatusHadirBg.copy(alpha = 0.55f)),
                border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Pratinjau: ${parsedRows.size} guru siap diimpor",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = StatusHadir
                    )
                    parsedRows.take(4).forEach { r ->
                        Text(
                            text = "• ${r.displayName} (${r.className}) — ${r.email.ifBlank { "Email otomatis" }}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (parsedRows.size > 4) {
                        Text("... dan ${parsedRows.size - 4} guru lainnya", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("Batal") }
            Button(
                onClick = { onImport(parsedRows) },
                enabled = !isBusy && parsedRows.isNotEmpty(),
                modifier = Modifier
                    .weight(1.5f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_csv_teachers_submit")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mengimpor...")
                } else {
                    Text("Impor ${parsedRows.size} Guru")
                }
            }
        }
    }
}

@Composable
fun CsvUploadStudentsSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onImport: (rows: List<StudentCsvRow>, autoCreateParents: Boolean) -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    var csvText by remember { mutableStateOf("") }
    var autoCreateParents by remember { mutableStateOf(true) }
    var fileNote by remember { mutableStateOf<String?>(null) }
    var lastSavedUri by remember { mutableStateOf<Uri?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            SchoolCsvHelper.readTextFromUri(context, uri)
                .onSuccess { text ->
                    csvText = text
                    lastSavedUri = null
                    fileNote = "File CSV siswa berhasil dimuat."
                }
                .onFailure { err ->
                    fileNote = err.message ?: "Gagal membaca file CSV."
                }
        }
    }

    val downloadTemplateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            SchoolCsvHelper.writeExcelCsvToUri(context, uri, SchoolCsvHelper.STUDENT_CSV_TEMPLATE)
                .onSuccess {
                    lastSavedUri = uri
                    fileNote = "Template Excel CSV siswa & wali berhasil disimpan (${SchoolCsvHelper.STUDENT_TEMPLATE_FILENAME})."
                }
                .onFailure { err ->
                    fileNote = err.message ?: "Gagal menyimpan file template CSV."
                }
        }
    }

    val parsedRows = remember(csvText) { SchoolCsvHelper.parseStudentsCsv(csvText) }

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = "Upload Data Siswa & Wali (CSV)",
        subtitle = "Impor banyak siswa & otomatis buatkan akun Wali Murid"
    ) {
        Text(
            text = "Mendukung format Template Portal Sekolah maupun ekspor Database Siswa (No, Nama, Kelas, Jenjang, Alamat, Jenis Kelamin, NIK, NO KK, Tempat/Tanggal Lahir, Nama Ibu, NISN, Kecamatan). File unduhan memakai Excel CSV (UTF-8 BOM).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    launcher.launch(
                        arrayOf(
                            "text/*",
                            "text/csv",
                            "text/comma-separated-values",
                            "application/csv",
                            "application/vnd.ms-excel"
                        )
                    )
                },
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_csv_students_pick")
            ) {
                Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pilih CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton(
                onClick = {
                    runCatching {
                        downloadTemplateLauncher.launch(SchoolCsvHelper.STUDENT_TEMPLATE_FILENAME)
                    }.onFailure {
                        fileNote = "Tidak dapat membuka pemilih penyimpanan file."
                    }
                },
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1.15f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_csv_students_download")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Download CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    csvText = SchoolCsvHelper.STUDENT_CSV_TEMPLATE
                    fileNote = "Contoh template dimuat. Silakan ubah sesuai data sekolah."
                },
                enabled = !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text("Contoh CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = {
                    clipboardManager.setText(AnnotatedString(SchoolCsvHelper.STUDENT_CSV_TEMPLATE))
                    fileNote = "Template format CSV siswa & wali disalin ke papan klip."
                },
                enabled = !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Salin Format", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        lastSavedUri?.let { savedUri ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusHadirBg.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Siap dibuka di Microsoft Excel / Sheets",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusHadir,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val openIntent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(savedUri, "text/csv")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(openIntent) }
                                .onFailure {
                                    fileNote = "File tersimpan. Silakan buka dari aplikasi Microsoft Excel, WPS, atau File Manager."
                                }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Buka Excel")
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Otomatis Buat Akun Wali Murid", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Setiap siswa langsung dibuatkan akun Wali + password acak",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = autoCreateParents, onCheckedChange = { autoCreateParents = it })
            }
        }

        fileNote?.let { note ->
            Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }

        OutlinedTextField(
            value = csvText,
            onValueChange = { csvText = it },
            label = { Text("Isi / Tempel Data CSV Siswa & Wali") },
            placeholder = { Text(SchoolCsvHelper.STUDENT_CSV_TEMPLATE) },
            minLines = 4,
            maxLines = 7,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_csv_students_input")
        )

        if (parsedRows.isNotEmpty()) {
            val warningRows = parsedRows.count { it.warnings.isNotEmpty() }
            if (warningRows > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusSakitBg,
                    border = BorderStroke(1.dp, StatusSakit.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = StatusSakit, modifier = Modifier.size(18.dp))
                        Text(
                            text = "$warningRows baris memiliki NIK/No. KK berformat ilmiah Excel (misal 3.51E+15). Data tetap dapat diimpor & dilengkapi nanti, atau ubah format kolom ke Text di Excel.",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusSakit
                        )
                    }
                }
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = StatusHadirBg.copy(alpha = 0.55f)),
                border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Pratinjau: ${parsedRows.size} siswa siap diimpor",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = StatusHadir
                    )
                    parsedRows.take(4).forEach { r ->
                        val scopeTag = listOf(r.jenjang, r.className).filter { it.isNotBlank() }.joinToString(" • ")
                        val extraInfo = listOfNotNull(
                            r.nisn.takeIf { it.isNotBlank() }?.let { "NISN $it" },
                            r.district.takeIf { it.isNotBlank() }
                        ).joinToString(" • ").ifBlank { "Wali: ${r.parentName}" }
                        Text(
                            text = "• ${r.studentName} ($scopeTag) — $extraInfo",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (parsedRows.size > 4) {
                        Text("... dan ${parsedRows.size - 4} siswa lainnya", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("Batal") }
            Button(
                onClick = { onImport(parsedRows, autoCreateParents) },
                enabled = !isBusy && parsedRows.isNotEmpty(),
                modifier = Modifier
                    .weight(1.5f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_csv_students_submit")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mengimpor...")
                } else {
                    Text("Impor ${parsedRows.size} Siswa")
                }
            }
        }
    }
}

@Composable
fun GeneratedCredentialsBatchSheet(
    school: SchoolTenant,
    credentials: List<GeneratedAccountCredential>,
    errors: List<String>,
    onShowFeedback: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val schoolName = school.name
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    fun sharePlainText(text: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, title)) }
            .onFailure { onShowFeedback("Tidak ada aplikasi berbagi yang tersedia.") }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Akun Otomatis Siap Dibagikan",
        subtitle = "${credentials.size} akun baru berhasil dibuat untuk $schoolName"
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StatusHadirBg,
            border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusHadir)
                Text(
                    text = "Password awal hanya ditampilkan sekarang. Bagikan ke WA/salin di bawah; pengguna wajib mengganti kata sandi saat login pertama kali.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (credentials.isNotEmpty()) {
            OutlinedButton(
                onClick = {
                    val cards = credentials.map { c ->
                        PrintableAccountCard(
                            roleLabel = if (c.role == PortalRole.TEACHER) "GURU" else "WALI MURID",
                            displayName = c.displayName,
                            studentName = c.studentName,
                            className = c.className,
                            email = SchoolCsvHelper.formatDisplayLoginHandle(c.email),
                            phone = c.phone,
                            password = c.password,
                            schoolCode = c.schoolCode.ifBlank { school.schoolCode }
                        )
                    }
                    SchoolReportExportHelper.generateAccountCardsPdf(
                        context = context,
                        school = school,
                        titleLabel = "KARTU AKUN PORTAL SEKOLAH SIAP CETAK",
                        cards = cards
                    ).onSuccess { pdfFile ->
                        SchoolReportExportHelper.printPdfFile(context, pdfFile, "Kartu Akun - ${school.name}")
                    }.onFailure { err ->
                        onShowFeedback(err.message ?: "Gagal membuat PDF kartu akun.")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("adm_batch_print_cards_btn")
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Cetak / PDF Kartu Akun (${credentials.size})")
            }
        }

        if (credentials.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val allText = SchoolCsvHelper.formatCredentialsForShare(schoolName, credentials)
                        clipboardManager.setText(AnnotatedString(allText))
                        onShowFeedback("Semua akun (${credentials.size}) disalin ke papan klip.")
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Salin Semua")
                }
                Button(
                    onClick = {
                        val allText = SchoolCsvHelper.formatCredentialsForShare(schoolName, credentials)
                        sharePlainText(allText, "Bagikan Daftar Akun $schoolName")
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bagikan Semua")
                }
            }
        }

        credentials.forEach { cred ->
            val roleLabel = if (cred.role == PortalRole.TEACHER) "GURU" else "WALI MURID"
            val pillColor = if (cred.role == PortalRole.TEACHER) StatusHadir else StatusIzin
            val pillBg = if (cred.role == PortalRole.TEACHER) StatusHadirBg else StatusIzinBg
            val singleMsg = SchoolCsvHelper.formatSingleCredentialMessage(schoolName, cred)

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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cred.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val sub = buildString {
                                if (cred.studentName.isNotBlank()) append("Siswa: ${cred.studentName}")
                                if (cred.className.isNotBlank()) {
                                    if (isNotEmpty()) append(" • ")
                                    append(cred.className)
                                }
                            }
                            if (sub.isNotBlank()) {
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        StatusPill(text = roleLabel, textColor = pillColor, backgroundColor = pillBg)
                    }

                    HorizontalDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val loginDisplay = SchoolCsvHelper.formatDisplayLoginHandle(cred.email)
                        val loginLabel = if (loginDisplay != cred.email.trim()) "Username Login:" else "Username / Email:"
                        Text(loginLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = loginDisplay,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text("Password:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = cred.password,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (cred.phone.isNotBlank()) {
                                    val opened = openWhatsAppWithText(context, cred.phone, singleMsg)
                                    if (!opened) {
                                        sharePlainText(singleMsg, "Kirim Akun ${cred.displayName}")
                                    }
                                } else {
                                    sharePlainText(singleMsg, "Kirim Akun ${cred.displayName}")
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                            modifier = Modifier.weight(1.3f).heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (cred.phone.isNotBlank()) "Kirim WA (${cred.phone})" else "Kirim ke WA / Share",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(singleMsg))
                                onShowFeedback("Akun ${cred.displayName} disalin.")
                            }
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Salin akun")
                        }
                    }
                }
            }
        }

        if (errors.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusAlphaBg,
                border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "${errors.size} baris dilewati:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = StatusAlpha
                    )
                    errors.take(5).forEach { err ->
                        Text("• $err", style = MaterialTheme.typography.labelSmall, color = StatusAlpha)
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text("Selesai & Tutup")
        }
    }
}

@Composable
fun ResetUserPasswordSheet(
    profile: TeacherProfile,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onResetWithTempPassword: (customPassword: String?) -> Unit,
    onSendResetEmail: () -> Unit
) {
    val roleLabel = if (PortalRole.fromRaw(profile.role) == PortalRole.PARENT) "Wali Murid" else "Guru"
    var useCustomPassword by remember { mutableStateOf(false) }
    var customPassword by remember { mutableStateOf("") }
    val customError = useCustomPassword && customPassword.trim().length < 8

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = "Reset Kata Sandi $roleLabel",
        subtitle = "${profile.displayName}${profile.email?.let { " • $it" }.orEmpty()}"
    ) {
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
                Icon(Icons.Filled.LockReset, contentDescription = null, tint = StatusIzin)
                Text(
                    text = "Pengguna akan menerima sandi sementara baru dan otomatis dipaksa mengganti kata sandi saat login berikutnya.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = !useCustomPassword,
                onClick = { if (!isBusy) useCustomPassword = false },
                label = { Text("Acak Otomatis") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = useCustomPassword,
                onClick = { if (!isBusy) useCustomPassword = true },
                label = { Text("Tentukan Sandi") },
                modifier = Modifier.weight(1f)
            )
        }

        if (useCustomPassword) {
            OutlinedTextField(
                value = customPassword,
                onValueChange = { customPassword = it },
                label = { Text("Kata Sandi Sementara (min. 8 karakter)") },
                placeholder = { Text("Contoh: SandiBaru2025") },
                singleLine = true,
                isError = customPassword.isNotEmpty() && customError,
                supportingText = if (customPassword.isNotEmpty() && customError) {
                    { Text("Minimal 8 karakter.") }
                } else null,
                enabled = !isBusy,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("adm_reset_custom_pw_input")
            )
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = StatusHadir, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Sistem akan membuat kata sandi acak 10 karakter yang langsung bisa disalin atau dikirim ke WhatsApp.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Button(
            onClick = {
                onResetWithTempPassword(if (useCustomPassword) customPassword.trim() else null)
            },
            enabled = !isBusy && !customError,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("adm_reset_pw_confirm_btn")
        ) {
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Memproses Reset...")
            } else {
                Icon(Icons.Filled.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Reset ke Sandi Sementara")
            }
        }

        if (!profile.email.isNullOrBlank()) {
            OutlinedButton(
                onClick = onSendResetEmail,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("adm_reset_pw_email_btn")
            ) {
                Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Kirim Tautan Reset ke Email")
            }
        }

        TextButton(
            onClick = onDismiss,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Batal")
        }
    }
}

@Composable
fun EditTeacherSheet(
    teacher: TeacherProfile,
    classes: List<SchoolClassRoom>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, className: String, phone: String, email: String) -> Unit,
    onDeleteRequest: () -> Unit
) {
    var name by remember(teacher.id) { mutableStateOf(teacher.displayName) }
    var className by remember(teacher.id) { mutableStateOf(teacher.className) }
    var phone by remember(teacher.id) { mutableStateOf(teacher.phone) }
    var email by remember(teacher.id) {
        mutableStateOf(SchoolCsvHelper.formatDisplayLoginHandle(teacher.email.orEmpty()))
    }
    val valid = name.trim().isNotEmpty() && className.trim().isNotEmpty()

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = "Edit Data Guru",
        subtitle = "Perbarui nama, kelas ampuan, WhatsApp, atau username/email login guru"
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Lengkap Guru *") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_edit_teacher_name_input")
        )

        if (classes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Pilih dari Kelas Terdaftar",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(classes, key = { "edit_t_cls_${it.id}" }) { cls ->
                        FilterChip(
                            selected = className.equals(cls.className, ignoreCase = true),
                            onClick = { if (!isBusy) className = cls.className },
                            label = { Text(cls.className) }
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = className,
            onValueChange = { className = it },
            label = { Text("Kelas Ampuan *") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_edit_teacher_class_input")
        )

        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Nomor WhatsApp / Telepon") },
            singleLine = true,
            enabled = !isBusy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_edit_teacher_phone_input")
        )

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Username / Email Login Guru") },
            singleLine = true,
            enabled = !isBusy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_edit_teacher_email_input")
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
            Button(
                onClick = { onSave(name.trim(), className.trim(), phone.trim(), email.trim()) },
                enabled = !isBusy && valid,
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_edit_teacher_save")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Menyimpan...")
                } else {
                    Text("Simpan Perubahan")
                }
            }
        }

        OutlinedButton(
            onClick = onDeleteRequest,
            enabled = !isBusy,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAlpha),
            border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("adm_edit_teacher_delete_btn")
        ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Hapus Guru dari Sekolah")
        }
    }
}

@Composable
fun EditStudentSheet(
    student: Student,
    classes: List<SchoolClassRoom>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        nis: String,
        className: String,
        parentName: String,
        biodata: StudentBiodataInput
    ) -> Unit,
    onDeleteRequest: (() -> Unit)? = null
) {
    var name by remember(student.id) { mutableStateOf(student.name) }
    var nis by remember(student.id) { mutableStateOf(student.nis) }
    var className by remember(student.id) { mutableStateOf(student.className) }
    var parentName by remember(student.id) { mutableStateOf(student.parentName) }
    var biodata by remember(student.id) {
        mutableStateOf(
            StudentBiodataInput(
                jenjang = student.jenjang,
                gender = student.gender,
                nik = student.nik,
                noKk = student.noKk,
                nisn = student.nisn,
                birthPlace = student.birthPlace,
                birthDate = student.birthDate,
                motherName = student.motherName,
                address = student.address,
                district = student.district
            )
        )
    }
    val valid = name.trim().isNotEmpty() && nis.trim().isNotEmpty() &&
        className.trim().isNotEmpty() && parentName.trim().isNotEmpty()

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = "Edit Data Siswa",
        subtitle = "${student.name} • NIS ${student.nis}"
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Lengkap Siswa *") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_edit_student_name_input")
        )

        OutlinedTextField(
            value = nis,
            onValueChange = { nis = it },
            label = { Text("NIS / NISN *") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_edit_student_nis_input")
        )

        if (classes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Pilih Kelas (otomatis menyesuaikan wali kelas)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(classes, key = { "edit_s_cls_${it.id}" }) { cls ->
                        FilterChip(
                            selected = className.equals(cls.className, ignoreCase = true),
                            onClick = { if (!isBusy) className = cls.className },
                            label = { Text(cls.className) }
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = className,
            onValueChange = { className = it },
            label = { Text("Kelas *") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_edit_student_class_input")
        )

        OutlinedTextField(
            value = parentName,
            onValueChange = { parentName = it },
            label = { Text("Nama Orang Tua / Wali *") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_edit_student_parent_input")
        )

        StudentBiodataFormFields(
            biodata = biodata,
            onBiodataChange = { biodata = it },
            enabled = !isBusy,
            initiallyExpanded = true
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
            Button(
                onClick = { onSave(name.trim(), nis.trim(), className.trim(), parentName.trim(), biodata) },
                enabled = !isBusy && valid,
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_edit_student_save")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Menyimpan...")
                } else {
                    Text("Simpan Data Siswa")
                }
            }
        }

        if (onDeleteRequest != null) {
            OutlinedButton(
                onClick = onDeleteRequest,
                enabled = !isBusy,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAlpha),
                border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("adm_edit_student_delete_btn")
            ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Hapus Data Siswa")
            }
        }
    }
}

@Composable
fun EditParentSheet(
    parent: TeacherProfile,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, email: String) -> Unit,
    onDeleteRequest: () -> Unit
) {
    var name by remember(parent.id) { mutableStateOf(parent.displayName) }
    var phone by remember(parent.id) { mutableStateOf(parent.phone) }
    var email by remember(parent.id) { mutableStateOf(parent.email.orEmpty()) }
    val valid = name.trim().isNotEmpty()

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = "Edit Akun Wali Murid",
        subtitle = "Perbarui nama, nomor WhatsApp, atau email login wali murid"
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Wali Murid *") },
            singleLine = true,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_edit_parent_name_input")
        )

        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Nomor WhatsApp / Telepon") },
            singleLine = true,
            enabled = !isBusy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_edit_parent_phone_input")
        )

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Login Wali") },
            singleLine = true,
            enabled = !isBusy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adm_edit_parent_email_input")
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
            Button(
                onClick = { onSave(name.trim(), phone.trim(), email.trim()) },
                enabled = !isBusy && valid,
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_edit_parent_save")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Menyimpan...")
                } else {
                    Text("Simpan Akun Wali")
                }
            }
        }

        OutlinedButton(
            onClick = onDeleteRequest,
            enabled = !isBusy,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAlpha),
            border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("adm_edit_parent_delete_btn")
        ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Cabut & Hapus Akun Wali")
        }
    }
}

@Composable
fun ConfirmDeleteBottomSheet(
    title: String,
    message: String,
    confirmLabel: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = title,
        subtitle = "Tindakan ini bersifat permanen"
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StatusAlphaBg,
            border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = StatusAlpha)
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
            Button(
                onClick = onConfirm,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = StatusAlpha, contentColor = Color.White),
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 48.dp)
                    .testTag("adm_confirm_delete_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Menghapus...")
                } else {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(confirmLabel)
                }
            }
        }
    }
}

