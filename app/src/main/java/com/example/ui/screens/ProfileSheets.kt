package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.AttendanceStatus
import com.example.data.model.GradeRecord
import com.example.data.model.Student
import com.example.data.pocketbase.PocketBaseClient
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.attendanceColors
import com.example.ui.components.formatRupiah
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.viewmodel.DashboardSummary

@Composable
fun ProfileEditTeacherSheet(
    initialName: String,
    initialSchool: String,
    initialClass: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, school: String, className: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var school by remember { mutableStateOf(initialSchool) }
    var className by remember { mutableStateOf(initialClass) }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Edit Profil Guru & Kelas",
        subtitle = "Perbarui nama pengajar, instansi sekolah, dan kelas binaan aktif"
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Lengkap & Gelar Guru") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_input_teacher_name")
        )
        OutlinedTextField(
            value = school,
            onValueChange = { school = it },
            label = { Text("Nama Sekolah") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_input_school_name")
        )
        OutlinedTextField(
            value = className,
            onValueChange = { className = it },
            label = { Text("Kelas Binaan") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_input_class_name")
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
                Text("Batal")
            }
            Button(
                onClick = { onConfirm(name, school, className) },
                enabled = name.isNotBlank() && school.isNotBlank() && className.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("profile_save_identity_button")
            ) {
                Text("Simpan Perubahan")
            }
        }
    }
}

@Composable
fun ProfileAddStudentSheet(
    onDismiss: () -> Unit,
    onConfirm: (name: String, nis: String, parentName: String, initialSavings: Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var nis by remember { mutableStateOf("") }
    var parentName by remember { mutableStateOf("") }
    var savingsText by remember { mutableStateOf("0") }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Tambah Siswa Baru",
        subtitle = "Daftarkan siswa baru beserta nama orang tua / wali murid"
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Lengkap Siswa") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_add_student_name")
        )
        OutlinedTextField(
            value = nis,
            onValueChange = { nis = it },
            label = { Text("NIS") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_add_student_nis")
        )
        OutlinedTextField(
            value = parentName,
            onValueChange = { parentName = it },
            label = { Text("Nama Orang Tua / Wali") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_add_student_parent")
        )
        OutlinedTextField(
            value = savingsText,
            onValueChange = { savingsText = it.filter { ch -> ch.isDigit() } },
            label = { Text("Saldo Awal Tabungan (Rp)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_add_student_savings")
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
                Text("Batal")
            }
            Button(
                onClick = {
                    val savings = savingsText.toLongOrNull() ?: 0L
                    onConfirm(name, nis, parentName, savings)
                },
                enabled = name.isNotBlank() && nis.isNotBlank() && parentName.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("profile_confirm_add_student")
            ) {
                Text("Simpan Siswa")
            }
        }
    }
}

@Composable
fun ProfileStudentRosterSheet(
    className: String,
    students: List<Student>,
    gradesByStudent: Map<String, List<GradeRecord>>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onOpenDetail: (Student) -> Unit,
    onOpenChat: (Student) -> Unit,
    onAddStudent: () -> Unit,
    onPopulateStarterClass: () -> Unit
) {
    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Daftar Siswa $className (${students.size})",
        subtitle = "Ketuk siswa untuk membuka detail lengkap atau chat wali murid",
        scrollable = false
    ) {
        if (students.isEmpty()) {
            Text(
                text = "Belum ada data siswa terdaftar. Anda dapat menambahkan siswa atau memuat data kelas contoh.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onPopulateStarterClass,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Muat Contoh")
                }
                OutlinedButton(
                    onClick = onAddStudent,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("+ Siswa")
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
            ) {
                items(students, key = { "profile_roster_${it.id}" }) { student ->
                    val status = AttendanceStatus.fromRaw(student.attendanceToday)
                    val (statusColor, statusBg) = attendanceColors(status)
                    val stGrades = gradesByStudent[student.id].orEmpty()
                    val avg = if (stGrades.isNotEmpty()) {
                        String.format("%.0f", stGrades.map { it.score.toDouble() }.average())
                    } else "-"

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        onClick = { onOpenDetail(student) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        ) {
                            StudentAvatar(
                                name = student.name,
                                photoUrl = com.example.data.model.StudentBiodataHelper.buildStudentPhotoUrl(student, thumb = "200x200")
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = student.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    StatusPill(
                                        text = status.label,
                                        textColor = statusColor,
                                        backgroundColor = statusBg
                                    )
                                }
                                Text(
                                    text = "Wali: ${student.parentName} • NIS ${student.nis}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Nilai: $avg • Tabungan: ${formatRupiah(student.savingsBalance)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { onOpenChat(student) }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = "Chat wali ${student.name}",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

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
                onClick = onAddStudent,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Tambah Siswa")
            }
        }
    }
}

@Composable
fun ProfileClassRecapSheet(
    schoolName: String,
    className: String,
    todayLabel: String,
    summary: DashboardSummary,
    savingsTxCount: Int,
    liaisonTotalCount: Int,
    onDismiss: () -> Unit,
    onShareReport: () -> Unit,
    onCopyReport: () -> Unit
) {
    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Rekap Lengkap $className",
        subtitle = "$schoolName • $todayLabel"
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                ProfileRecapLine("Total Siswa Aktif", "${summary.totalStudents} siswa")
                ProfileRecapLine("Hadir Hari Ini", "${summary.presentCount} siswa (${summary.attendancePercent}%)")
                ProfileRecapLine("Izin / Sakit / Alpha", "${summary.excusedCount} / ${summary.sickCount} / ${summary.alphaCount}")
                HorizontalDivider()
                ProfileRecapLine(
                    "Rata-Rata Nilai Kelas",
                    if (summary.totalGrades > 0) String.format("%.1f (%d entri)", summary.averageScore, summary.totalGrades) else "Belum ada nilai"
                )
                ProfileRecapLine("Saldo Tabungan Kelas", "${formatRupiah(summary.totalSavings)} ($savingsTxCount mutasi)")
                ProfileRecapLine("Buku Penghubung", "$liaisonTotalCount catatan (${summary.pendingLiaisonCount} menunggu konfirmasi)")
                ProfileRecapLine("Pesan Chat Belum Dibaca", "${summary.unreadChatCount} pesan")
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onCopyReport,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Salin Teks")
            }
            Button(
                onClick = onShareReport,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Bagikan Laporan")
            }
        }
    }
}

@Composable
private fun ProfileRecapLine(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun ProfilePrivacySecuritySheet(
    isAuthenticated: Boolean,
    email: String?,
    schoolCode: String,
    onDismiss: () -> Unit
) {
    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Keamanan & Privasi Data",
        subtitle = "Perlindungan akses multi-tenant sekolah, guru, & wali murid"
    ) {
        ProfileInfoHighlightRow(
            icon = Icons.Filled.Lock,
            title = "Isolasi Data Sekolah & Guru ($schoolCode)",
            description = "Seluruh data siswa, absensi, nilai, penghubung, chat wali, dan tabungan divalidasi per ID akun guru dan relasi wali murid."
        )
        ProfileInfoHighlightRow(
            icon = Icons.Filled.VerifiedUser,
            title = "Autentikasi JWT & PocketBase VPS",
            description = if (isAuthenticated) {
                "Akun terverifikasi (${email ?: "PocketBase Aktif"}) di ${PocketBaseClient.DEFAULT_BASE_URL.removePrefix("https://")}. Setiap permintaan dilindungi API Rules server."
            } else {
                "Saat ini Anda menggunakan mode pratinjau lokal. Masuk atau daftarkan sekolah Anda untuk menyinkronkan data ke PocketBase secara real-time."
            }
        )
        ProfileInfoHighlightRow(
            icon = Icons.Filled.CloudDone,
            title = "Audit Saldo Tabungan Aman",
            description = "Setoran, penarikan, dan pembatalan mutasi tabungan memeriksa saldo siswa terlebih dahulu agar saldo tidak pernah minus."
        )

        Button(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Mengerti")
        }
    }
}

@Composable
fun ProfileAboutAppSheet(
    activeBannersCount: Int,
    isAuthenticated: Boolean,
    schoolCode: String,
    onDismiss: () -> Unit
) {
    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Tentang Portal Sekolah",
        subtitle = "Aplikasi pendamping guru & wali murid multi-tenant Indonesia"
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = StatusHadirBg.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                ProfileRecapLine("Nama Aplikasi", "Portal Sekolah")
                ProfileRecapLine("Versi Aplikasi", "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
                ProfileRecapLine("Kode Sekolah", schoolCode)
                ProfileRecapLine("Server Backend", PocketBaseClient.DEFAULT_BASE_URL.removePrefix("https://"))
                ProfileRecapLine("Mode Penyimpanan", if (isAuthenticated) "PocketBase Cloud + SSE" else "Pratinjau Lokal")
                ProfileRecapLine("Banner Info Aktif", "$activeBannersCount pengumuman")
            }
        }

        ProfileInfoHighlightRow(
            icon = Icons.Filled.Info,
            title = "Panduan Navigasi Cepat",
            description = "Gunakan Beranda untuk akses cepat Absensi, Nilai Kelas, Rekap, dan Daftar Siswa. Gunakan menu bawah Penghubung, Tabungan, Chat, dan Profil untuk pengelolaan harian."
        )
        ProfileInfoHighlightRow(
            icon = Icons.Filled.CheckCircle,
            title = "Siap Sinkronisasi & Berbagi Laporan",
            description = "Anda dapat membagikan ringkasan harian kelas ke WhatsApp atau menyalin laporan kapan saja langsung dari tab Profil."
        )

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

@Composable
private fun ProfileInfoHighlightRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
