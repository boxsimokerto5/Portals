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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.export.SchoolSubjectsStore
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.GradeRecord
import com.example.data.model.LiaisonCategory
import com.example.data.model.LiaisonNote
import com.example.data.model.SavingsTransaction
import com.example.data.model.SavingsTxType
import com.example.data.model.SchoolSubject
import com.example.data.model.Student
import com.example.data.model.StudentBiodataHelper
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.StudentPhotoHelper
import com.example.ui.components.attendanceColors
import com.example.ui.components.categoryColors
import com.example.ui.components.formatRupiah
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg
import kotlinx.coroutines.delay

private enum class StudentProfileTab(val label: String) {
    BIODATA("Biodata"),
    GRADES("Nilai"),
    ATTENDANCE("Absensi"),
    SAVINGS("Tabungan"),
    LIAISON("Penghubung")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudentDetailSheet(
    student: Student,
    studentGrades: List<GradeRecord>,
    studentNotes: List<LiaisonNote>,
    schoolSubjects: List<SchoolSubject> = emptyList(),
    studentSavings: List<SavingsTransaction> = emptyList(),
    studentAttendance: List<AttendanceRecord> = emptyList(),
    parentPhone: String = "",
    parentEmail: String = "",
    onDismiss: () -> Unit,
    onOpenChat: ((Student) -> Unit)? = null,
    onEditStudent: ((Student) -> Unit)? = null,
    onUploadPhoto: ((Student, ByteArray, String) -> Unit)? = null,
    isPhotoUploading: Boolean = false,
    isSummaryLoading: Boolean = false
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var activeTab by remember(student.id) { mutableStateOf(StudentProfileTab.BIODATA) }
    var copiedMessage by remember { mutableStateOf<String?>(null) }
    var photoPickError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(copiedMessage) {
        if (copiedMessage != null) {
            delay(2200)
            copiedMessage = null
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && onUploadPhoto != null) {
            StudentPhotoHelper.readAndCompressStudentPhoto(context, uri)
                .onSuccess { (bytes, fileName) ->
                    photoPickError = null
                    onUploadPhoto(student, bytes, fileName)
                }
                .onFailure { err ->
                    photoPickError = err.message ?: "Gagal memproses foto siswa."
                }
        }
    }

    val photoUrl = remember(student.id, student.photo) {
        StudentBiodataHelper.buildStudentPhotoUrl(student)
    }
    val status = AttendanceStatus.fromRaw(student.attendanceToday)
    val (statusFg, statusBg) = attendanceColors(status)
    val genderNormalized = StudentBiodataHelper.normalizeGender(student.gender)
    val genderPillLabel = StudentBiodataHelper.formatGenderPill(student.gender)
    val resolvedJenjang = StudentBiodataHelper.inferJenjangFromClass(student.className, student.jenjang)
    val nisNisnSubtitle = StudentBiodataHelper.formatNisNisnLine(student.nis, student.nisn)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // --- Header Section (matching user reference adapted to M3) ---
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                StudentAvatar(
                    name = student.name,
                    photoUrl = photoUrl,
                    modifier = Modifier.size(58.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (genderPillLabel.isNotBlank()) {
                            val isGirl = genderNormalized == "P"
                            StatusPill(
                                text = genderPillLabel,
                                textColor = if (isGirl) Color(0xFFBE185D) else Color(0xFF1D4ED8),
                                backgroundColor = if (isGirl) Color(0xFFFCE7F3) else Color(0xFFDBEAFE)
                            )
                        }
                        if (resolvedJenjang.isNotBlank()) {
                            StatusPill(
                                text = resolvedJenjang,
                                textColor = StatusHadir,
                                backgroundColor = StatusHadirBg
                            )
                        }
                        if (student.className.isNotBlank()) {
                            StatusPill(
                                text = student.className,
                                textColor = StatusHadir,
                                backgroundColor = StatusHadirBg
                            )
                        }
                        StatusPill(
                            text = status.label,
                            textColor = statusFg,
                            backgroundColor = statusBg
                        )
                    }
                    Text(
                        text = "NIS / NISN: $nisNisnSubtitle",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onEditStudent != null) {
                        IconButton(
                            onClick = { onEditStudent(student) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("student_detail_edit_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit Biodata Siswa",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("student_detail_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Tutup Profil Siswa"
                        )
                    }
                }
            }

            // --- Horizontal Scrollable Pill Tabs (No Kamar / Asrama) ---
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                StudentProfileTabPill(
                    icon = Icons.Filled.Badge,
                    label = StudentProfileTab.BIODATA.label,
                    badge = null,
                    selected = activeTab == StudentProfileTab.BIODATA,
                    onClick = { activeTab = StudentProfileTab.BIODATA }
                )
                StudentProfileTabPill(
                    icon = Icons.Filled.Grade,
                    label = StudentProfileTab.GRADES.label,
                    badge = studentGrades.size.toString(),
                    selected = activeTab == StudentProfileTab.GRADES,
                    onClick = { activeTab = StudentProfileTab.GRADES }
                )
                StudentProfileTabPill(
                    icon = Icons.Filled.EventAvailable,
                    label = StudentProfileTab.ATTENDANCE.label,
                    badge = studentAttendance.size.takeIf { it > 0 }?.toString(),
                    selected = activeTab == StudentProfileTab.ATTENDANCE,
                    onClick = { activeTab = StudentProfileTab.ATTENDANCE }
                )
                StudentProfileTabPill(
                    icon = Icons.Filled.AccountBalanceWallet,
                    label = StudentProfileTab.SAVINGS.label,
                    badge = studentSavings.size.takeIf { it > 0 }?.toString(),
                    selected = activeTab == StudentProfileTab.SAVINGS,
                    onClick = { activeTab = StudentProfileTab.SAVINGS }
                )
                StudentProfileTabPill(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    label = StudentProfileTab.LIAISON.label,
                    badge = studentNotes.size.toString(),
                    selected = activeTab == StudentProfileTab.LIAISON,
                    onClick = { activeTab = StudentProfileTab.LIAISON }
                )
            }

            copiedMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusHadirBg,
                    border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusHadir, modifier = Modifier.size(16.dp))
                        Text(msg, style = MaterialTheme.typography.labelMedium, color = StatusHadir, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            when (activeTab) {
                StudentProfileTab.BIODATA -> {
                    BiodataTabContent(
                        student = student,
                        photoUrl = photoUrl,
                        resolvedJenjang = resolvedJenjang,
                        parentPhone = parentPhone,
                        parentEmail = parentEmail,
                        isPhotoUploading = isPhotoUploading,
                        photoPickError = photoPickError,
                        canUploadPhoto = onUploadPhoto != null,
                        onPickPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onCopyField = { label, value ->
                            clipboard.setText(AnnotatedString(value))
                            copiedMessage = "$label berhasil disalin: $value"
                        },
                        onOpenChat = onOpenChat,
                        onDismiss = onDismiss
                    )
                }

                StudentProfileTab.GRADES -> {
                    GradesTabContent(
                        studentGrades = studentGrades,
                        schoolSubjects = schoolSubjects,
                        isSummaryLoading = isSummaryLoading
                    )
                }

                StudentProfileTab.ATTENDANCE -> {
                    AttendanceTabContent(
                        student = student,
                        studentAttendance = studentAttendance,
                        isSummaryLoading = isSummaryLoading
                    )
                }

                StudentProfileTab.SAVINGS -> {
                    SavingsTabContent(
                        student = student,
                        studentSavings = studentSavings,
                        isSummaryLoading = isSummaryLoading
                    )
                }

                StudentProfileTab.LIAISON -> {
                    LiaisonTabContent(
                        studentNotes = studentNotes,
                        isSummaryLoading = isSummaryLoading
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StudentProfileTabPill(
    icon: ImageVector,
    label: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val bgColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface
    val fgColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 1.4.dp else 1.dp, borderColor),
        modifier = Modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fgColor, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fgColor,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
            if (!badge.isNullOrBlank()) {
                Surface(
                    shape = CircleShape,
                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = fgColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BiodataTabContent(
    student: Student,
    photoUrl: String?,
    resolvedJenjang: String,
    parentPhone: String,
    parentEmail: String,
    isPhotoUploading: Boolean,
    photoPickError: String?,
    canUploadPhoto: Boolean,
    onPickPhoto: () -> Unit,
    onCopyField: (label: String, value: String) -> Unit,
    onOpenChat: ((Student) -> Unit)?,
    onDismiss: () -> Unit
) {
    // 1. Photo Card
    Surface(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            if (!photoUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .size(156.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = "Foto Profil ${student.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(156.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.74f)
                        .height(148.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFFE0F2FE),
                                    Color(0xFFBAE6FD).copy(alpha = 0.85f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = Color(0xFF0369A1),
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Text(
                            text = "Belum ada foto profil siswa",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF0369A1)
                        )
                    }
                }
            }

            if (canUploadPhoto) {
                FilledTonalButton(
                    onClick = onPickPhoto,
                    enabled = !isPhotoUploading,
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("student_detail_upload_photo_btn")
                ) {
                    if (isPhotoUploading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Mengunggah Foto...")
                    } else {
                        Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (photoUrl.isNullOrBlank()) "Unggah Foto Profil" else "Ganti Foto Profil")
                    }
                }
            }

            photoPickError?.let { err ->
                Text(err, style = MaterialTheme.typography.labelSmall, color = StatusAlpha)
            }
        }
    }

    // 2. Identitas Kependudukan & Sekolah Card
    val nikCorrupted = StudentBiodataHelper.isCorruptedScientificNumber(student.nik)
    val kkCorrupted = StudentBiodataHelper.isCorruptedScientificNumber(student.noKk)
    val birthDisplay = StudentBiodataHelper.formatBirthPlaceAndDate(student.birthPlace, student.birthDate)
    val ageDisplay = StudentBiodataHelper.formatAgeLabel(student.birthDate)
    val nisNisnDisplay = StudentBiodataHelper.formatNisNisnLine(student.nis, student.nisn)
    val jenjangClassDisplay = StudentBiodataHelper.formatJenjangClassLine(resolvedJenjang, student.className)
    val genderDisplay = StudentBiodataHelper.formatGenderFull(student.gender)

    Surface(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Badge,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Identitas Kependudukan & Sekolah",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (nikCorrupted || kkCorrupted) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusSakitBg,
                    border = BorderStroke(1.dp, StatusSakit.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = StatusSakit, modifier = Modifier.size(16.dp))
                        Text(
                            text = "NIK / No. KK tersimpan dalam format ilmiah Excel (E+15). Edit biodata untuk memperbarui 16 digit asli.",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusSakit
                        )
                    }
                }
            }

            BiodataIdentityRow(
                label = "NIK",
                value = student.nik,
                mono = true,
                copyable = true,
                warning = nikCorrupted,
                onCopy = onCopyField
            )
            BiodataIdentityRow(
                label = "No. KK",
                value = student.noKk,
                mono = true,
                copyable = true,
                warning = kkCorrupted,
                onCopy = onCopyField
            )
            BiodataIdentityRow(
                label = "NIS / NISN",
                value = nisNisnDisplay,
                mono = true,
                copyable = nisNisnDisplay != "-",
                onCopy = { label, _ ->
                    onCopyField(label, student.nisn.ifBlank { student.nis })
                }
            )
            BiodataIdentityRow(
                label = "Jenjang / Kelas",
                value = jenjangClassDisplay
            )
            BiodataIdentityRow(
                label = "Jenis Kelamin",
                value = genderDisplay
            )
            BiodataIdentityRow(
                label = "Tempat, Tgl Lahir",
                value = birthDisplay
            )
            BiodataIdentityRow(
                label = "Usia",
                value = ageDisplay
            )
            BiodataIdentityRow(
                label = "Nama Ibu Kandung",
                value = student.motherName
            )
            BiodataIdentityRow(
                label = "Alamat Lengkap",
                value = student.address,
                copyable = student.address.isNotBlank(),
                onCopy = onCopyField
            )
            BiodataIdentityRow(
                label = "Kecamatan",
                value = student.district
            )
        }
    }

    // 3. Orang Tua / Wali & Kontak Card
    Surface(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.FamilyRestroom,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Orang Tua / Wali & Kontak",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            BiodataIdentityRow(label = "Nama Wali", value = student.parentName)
            if (parentPhone.isNotBlank()) {
                BiodataIdentityRow(
                    label = "No. WhatsApp",
                    value = parentPhone,
                    mono = true,
                    copyable = true,
                    onCopy = onCopyField
                )
            }
            if (parentEmail.isNotBlank()) {
                BiodataIdentityRow(label = "Akun Wali", value = parentEmail)
            }

            if (onOpenChat != null) {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenChat(student)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("student_detail_chat_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Chat dengan ${student.parentName}")
                }
            }
        }
    }
}

@Composable
private fun BiodataIdentityRow(
    label: String,
    value: String,
    mono: Boolean = false,
    copyable: Boolean = false,
    warning: Boolean = false,
    onCopy: ((label: String, value: String) -> Unit)? = null
) {
    val cleanValue = value.trim().ifBlank { "-" }
    val showCopy = copyable && cleanValue != "-" && onCopy != null
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f)
        )
        Text(
            text = ": ",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = cleanValue,
            style = if (mono) {
                MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            fontWeight = FontWeight.SemiBold,
            color = if (warning) StatusSakit else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.56f)
        )
        if (showCopy) {
            IconButton(
                onClick = { onCopy?.invoke(label, cleanValue) },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Salin $label",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun GradesTabContent(
    studentGrades: List<GradeRecord>,
    schoolSubjects: List<SchoolSubject>,
    isSummaryLoading: Boolean
) {
    val avg = if (studentGrades.isNotEmpty()) {
        String.format("%.1f", studentGrades.map { it.score.toDouble() }.average())
    } else "-"

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        SummaryMetricTile(
            label = "Rata-Rata Nilai",
            value = avg,
            accent = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        SummaryMetricTile(
            label = "Total Penilaian",
            value = "${studentGrades.size} data",
            accent = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f)
        )
    }

    if (isSummaryLoading && studentGrades.isEmpty()) {
        LoadingTabNotice("Memuat riwayat nilai siswa...")
    } else if (studentGrades.isEmpty()) {
        EmptyTabNotice("Belum ada catatan nilai akademik untuk siswa ini.")
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            studentGrades.take(20).forEach { grade ->
                val kkm = SchoolSubjectsStore.resolveKkm(schoolSubjects, grade.subject)
                val isPassing = grade.score >= kkm
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(grade.subject, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${grade.assessmentTitle} • KKM $kkm",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            grade.notes?.takeIf { it.isNotBlank() }?.let { note ->
                                Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(
                            text = "${grade.score}/100",
                            textColor = if (isPassing) StatusHadir else StatusAlpha,
                            backgroundColor = if (isPassing) StatusHadirBg else StatusAlphaBg
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceTabContent(
    student: Student,
    studentAttendance: List<AttendanceRecord>,
    isSummaryLoading: Boolean
) {
    val todayStatus = AttendanceStatus.fromRaw(student.attendanceToday)
    val (todayFg, todayBg) = attendanceColors(todayStatus)

    val hadirCount = studentAttendance.count { AttendanceStatus.fromRaw(it.status) == AttendanceStatus.HADIR }
    val izinSakitCount = studentAttendance.count {
        val st = AttendanceStatus.fromRaw(it.status)
        st == AttendanceStatus.IZIN || st == AttendanceStatus.SAKIT
    }
    val alphaCount = studentAttendance.count { AttendanceStatus.fromRaw(it.status) == AttendanceStatus.ALPHA }

    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, todayFg.copy(alpha = 0.25f)),
        color = todayBg.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Column {
                Text("Status Kehadiran Hari Ini", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(todayStatus.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = todayFg)
            }
            StatusPill(text = todayStatus.label, textColor = todayFg, backgroundColor = Color.White.copy(alpha = 0.85f))
        }
    }

    if (studentAttendance.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SummaryMetricTile("Hadir", "$hadirCount", StatusHadir, Modifier.weight(1f))
            SummaryMetricTile("Izin/Sakit", "$izinSakitCount", StatusIzin, Modifier.weight(1f))
            SummaryMetricTile("Alpha", "$alphaCount", StatusAlpha, Modifier.weight(1f))
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            studentAttendance.take(15).forEach { rec ->
                val st = AttendanceStatus.fromRaw(rec.status)
                val (fg, bg) = attendanceColors(st)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                rec.dateKey.ifBlank { formatTimestampShort(rec.createdAt) },
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                            )
                            rec.note?.takeIf { it.isNotBlank() }?.let { note ->
                                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        StatusPill(text = st.label, textColor = fg, backgroundColor = bg)
                    }
                }
            }
        }
    } else if (isSummaryLoading) {
        LoadingTabNotice("Memuat riwayat absensi...")
    } else {
        EmptyTabNotice("Belum ada riwayat absensi harian tersimpan.")
    }
}

@Composable
private fun SavingsTabContent(
    student: Student,
    studentSavings: List<SavingsTransaction>,
    isSummaryLoading: Boolean
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Saldo Tabungan Siswa Saat Ini", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = formatRupiah(student.savingsBalance),
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }

    if (studentSavings.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            studentSavings.take(15).forEach { tx ->
                val isDeposit = tx.txType.equals(SavingsTxType.DEPOSIT.name, ignoreCase = true)
                val fg = if (isDeposit) StatusHadir else StatusAlpha
                val bg = if (isDeposit) StatusHadirBg else StatusAlphaBg
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isDeposit) "Setoran Tabungan" else "Penarikan Tabungan", style = MaterialTheme.typography.labelLarge)
                            Text(
                                tx.note?.takeIf { it.isNotBlank() } ?: formatTimestampShort(tx.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = "${if (isDeposit) "+" else "-"}${formatRupiah(tx.amount)}",
                            textColor = fg,
                            backgroundColor = bg
                        )
                    }
                }
            }
        }
    } else if (isSummaryLoading) {
        LoadingTabNotice("Memuat mutasi tabungan...")
    } else {
        EmptyTabNotice("Belum ada riwayat transaksi tabungan.")
    }
}

@Composable
private fun LiaisonTabContent(
    studentNotes: List<LiaisonNote>,
    isSummaryLoading: Boolean
) {
    if (studentNotes.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            studentNotes.take(20).forEach { note ->
                val cat = LiaisonCategory.fromRaw(note.category)
                val (fg, bg) = categoryColors(cat)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StatusPill(text = cat.label, textColor = fg, backgroundColor = bg)
                            Text(
                                text = if (note.parentAck) "Sudah dibaca wali" else formatTimestampShort(note.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (note.parentAck) StatusHadir else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(note.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = note.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    } else if (isSummaryLoading) {
        LoadingTabNotice("Memuat catatan buku penghubung...")
    } else {
        EmptyTabNotice("Belum ada catatan buku penghubung untuk siswa ini.")
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LoadingTabNotice(message: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyTabNotice(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp)
        )
    }
}
