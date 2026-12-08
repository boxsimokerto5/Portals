package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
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
import com.example.data.model.GeneratedAccountCredential
import com.example.data.model.PortalRole
import com.example.data.model.SchoolClassRoom
import com.example.data.model.Student
import com.example.data.model.TeacherProfile
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg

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
                    text = "Password dibuat otomatis. Email boleh dikosongkan jika ingin dibuatkan otomatis oleh sistem.",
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
            label = { Text("Email Login (Opsional = Otomatis)") },
            placeholder = { Text("Kosongkan untuk email otomatis") },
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
        parentPhone: String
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
                        parentPhone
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

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            SchoolCsvHelper.readTextFromUri(context, uri)
                .onSuccess { text ->
                    csvText = text
                    fileNote = "File CSV berhasil dimuat."
                }
                .onFailure { err ->
                    fileNote = err.message ?: "Gagal membaca file CSV."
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
            text = "Format kolom: Nama Guru ; Email (opsional) ; No WA ; Kelas. Pemisah boleh koma (,) atau titik koma (;).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    launcher.launch(arrayOf("text/*", "text/csv", "application/csv", "application/vnd.ms-excel"))
                },
                enabled = !isBusy,
                modifier = Modifier.weight(1.2f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pilih File CSV")
            }
            OutlinedButton(
                onClick = {
                    csvText = SchoolCsvHelper.TEACHER_CSV_TEMPLATE
                    fileNote = "Contoh template dimuat. Silakan ubah sesuai data sekolah."
                },
                enabled = !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text("Contoh CSV")
            }
        }

        OutlinedButton(
            onClick = {
                clipboardManager.setText(AnnotatedString(SchoolCsvHelper.TEACHER_CSV_TEMPLATE))
                fileNote = "Template header CSV guru disalin ke papan klip."
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
        ) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Salin Template Format CSV")
        }

        fileNote?.let { note ->
            Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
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

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            SchoolCsvHelper.readTextFromUri(context, uri)
                .onSuccess { text ->
                    csvText = text
                    fileNote = "File CSV siswa berhasil dimuat."
                }
                .onFailure { err ->
                    fileNote = err.message ?: "Gagal membaca file CSV."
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
            text = "Format kolom: NIS ; Nama Siswa ; Kelas ; Nama Wali ; Email Wali (opsional) ; No WA Wali ; Tabungan Awal.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    launcher.launch(arrayOf("text/*", "text/csv", "application/csv", "application/vnd.ms-excel"))
                },
                enabled = !isBusy,
                modifier = Modifier.weight(1.2f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pilih File CSV")
            }
            OutlinedButton(
                onClick = {
                    csvText = SchoolCsvHelper.STUDENT_CSV_TEMPLATE
                    fileNote = "Contoh template dimuat. Silakan ubah sesuai data sekolah."
                },
                enabled = !isBusy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text("Contoh CSV")
            }
        }

        OutlinedButton(
            onClick = {
                clipboardManager.setText(AnnotatedString(SchoolCsvHelper.STUDENT_CSV_TEMPLATE))
                fileNote = "Template header CSV siswa & wali disalin ke papan klip."
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
        ) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Salin Template Format CSV")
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
                        Text(
                            text = "• ${r.studentName} (${r.className}) — Wali: ${r.parentName}",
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
    schoolName: String,
    credentials: List<GeneratedAccountCredential>,
    errors: List<String>,
    onShowFeedback: (String) -> Unit,
    onDismiss: () -> Unit
) {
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
                    text = "Password buatan sistem hanya ditampilkan sekarang. Segera bagikan ke WA atau salin daftar akun di bawah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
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
                        Text("Username / Email:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = cred.email,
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
