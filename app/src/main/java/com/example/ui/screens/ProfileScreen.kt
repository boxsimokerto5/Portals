package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.auth.ChangeOwnPasswordSheet
import com.example.data.model.AttendanceStatus
import com.example.data.model.GradeRecord
import com.example.data.model.LiaisonNote
import com.example.data.model.SavingsTransaction
import com.example.data.model.Student
import com.example.data.model.TeacherProfile
import com.example.data.model.UiState
import com.example.data.pocketbase.PocketBaseClient
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.formatRupiah
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg
import com.example.ui.viewmodel.DashboardSummary

private enum class ProfileSheetState {
    EDIT_TEACHER,
    ADD_STUDENT,
    STUDENT_ROSTER,
    CLASS_RECAP,
    MARK_ALL_PRESENT,
    CHANGE_PASSWORD,
    PRIVACY_SECURITY,
    ABOUT_APP
}

@Composable
fun ProfileScreen(
    pbClient: PocketBaseClient,
    isAuthenticated: Boolean,
    userEmail: String?,
    todayLabel: String,
    profileState: UiState<TeacherProfile?>,
    studentsState: UiState<List<Student>>,
    gradesState: UiState<List<GradeRecord>>,
    savingsState: UiState<List<SavingsTransaction>>,
    liaisonState: UiState<List<LiaisonNote>>,
    summary: DashboardSummary,
    activeBannersCount: Int,
    isBusy: Boolean,
    onNavigateAttendance: () -> Unit,
    onNavigateGrades: () -> Unit,
    onNavigateSavings: () -> Unit,
    onNavigateLiaison: () -> Unit,
    onNavigateChat: () -> Unit,
    onOpenStudentDetail: (Student) -> Unit,
    onOpenStudentChat: (Student) -> Unit,
    onUpdateClassInfo: (displayName: String, schoolName: String, className: String) -> Unit,
    onAddStudent: (name: String, nis: String, parentName: String, initialSavings: Long) -> Unit,
    onPopulateStarterClass: () -> Unit,
    onMarkAllPresent: () -> Unit,
    onRefreshSync: () -> Unit,
    onCloudActionClick: () -> Unit,
    onExitToLogin: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    val profile = (profileState as? UiState.Success)?.data
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val grades = (gradesState as? UiState.Success)?.data.orEmpty()
    val savingsTx = (savingsState as? UiState.Success)?.data.orEmpty()
    val liaisonNotes = (liaisonState as? UiState.Success)?.data.orEmpty()
    val gradesByStudent = remember(grades) { grades.groupBy { it.studentId } }

    val teacherName = profile?.displayName?.ifBlank { null } ?: "Ibu Ratna Wijaya, S.Pd."
    val schoolName = profile?.schoolName?.ifBlank { null } ?: "SDN Nusantara 01"
    val schoolCode = profile?.schoolCode?.ifBlank { null } ?: "SDN-NUSANTARA-01"
    val className = profile?.className?.ifBlank { null } ?: "Kelas 5A"
    val resolvedEmail = profile?.email?.ifBlank { null } ?: userEmail

    var activeSheet by remember { mutableStateOf<ProfileSheetState?>(null) }

    fun buildDailyClassReport(): String {
        val avgText = if (summary.totalGrades > 0) String.format("%.1f", summary.averageScore) else "-"
        val header = buildString {
            appendLine("LAPORAN HARIAN PORTAL SEKOLAH")
            appendLine("$schoolName • $className")
            appendLine("Wali Kelas: $teacherName")
            appendLine("Tanggal: $todayLabel")
            appendLine("--------------------------------")
            appendLine("Kehadiran: ${summary.presentCount}/${summary.totalStudents} Hadir (${summary.attendancePercent}%)")
            appendLine("Izin: ${summary.excusedCount} | Sakit: ${summary.sickCount} | Alpha: ${summary.alphaCount}")
            appendLine("Rata-rata Nilai: $avgText (${summary.totalGrades} entri)")
            appendLine("Total Tabungan Kelas: ${formatRupiah(summary.totalSavings)}")
            appendLine("Penghubung Pending: ${summary.pendingLiaisonCount} | Chat Belum Dibaca: ${summary.unreadChatCount}")
        }
        if (students.isEmpty()) return header.trim()
        val roster = students.joinToString("\n") { st ->
            val stStatus = AttendanceStatus.fromRaw(st.attendanceToday).label
            "• ${st.name} ($stStatus, Tabungan ${formatRupiah(st.savingsBalance)})"
        }
        return "$header\nDaftar Siswa:\n$roster".trim()
    }

    fun shareDailyReport() {
        val report = buildDailyClassReport()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Laporan Harian $className - $schoolName")
            putExtra(Intent.EXTRA_TEXT, report)
        }
        val chooser = Intent.createChooser(intent, "Bagikan Laporan Harian Kelas")
        runCatching { context.startActivity(chooser) }
            .onFailure { onShowFeedback("Tidak ada aplikasi berbagi yang tersedia.") }
    }

    fun copyDailyReport() {
        clipboardManager.setText(AnnotatedString(buildDailyClassReport()))
        onShowFeedback("Ringkasan laporan kelas disalin ke papan klip.")
    }

    val warmCreamBg = Color(0xFFFDFCFB)
    val warmHeroStart = Color(0xFF047857)
    val warmHeroMid = Color(0xFF0F766E)
    val warmHeroEnd = Color(0xFFB45309)
    val warmMintBg = Color(0xFFECFDF5)
    val warmMintBorder = Color(0xFFA7F3D0)
    val warmMintAccent = Color(0xFF047857)
    val warmCreamPillBg = Color(0xFFFEF3C7)
    val warmCreamPillText = Color(0xFF78350F)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(warmCreamBg),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Warm Emerald-to-Amber Curved Hero Header + Elevated Teacher Identity Card
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    warmHeroStart,
                                    warmHeroMid,
                                    warmHeroEnd
                                )
                            )
                        )
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = warmCreamBg,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(26.dp)
                    ) {}
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Profil Guru & Kelas",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Pusat identitas, akun cloud, & laporan kelas",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFFDE68A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isAuthenticated) Color.Black.copy(alpha = 0.34f) else warmCreamPillBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (isAuthenticated) Color.White.copy(alpha = 0.16f) else Color.Transparent
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isAuthenticated) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                        contentDescription = null,
                                        tint = if (isAuthenticated) Color(0xFFFDE68A) else warmCreamPillText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (isAuthenticated) "Cloud Aktif" else "Mode Lokal",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAuthenticated) Color.White else warmCreamPillText
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.96f),
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onExitToLogin)
                                    .testTag("profile_header_exit_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = "Keluar",
                                        tint = Color(0xFFB45309),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Elevated Teacher Profile Hero Card
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE6ECE8)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TeacherInitialsBadge(name = teacherName)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = warmMintBg
                                        ) {
                                            Text(
                                                text = "WALI KELAS",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = warmMintAccent,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = warmCreamPillBg
                                        ) {
                                            Text(
                                                text = className,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = warmCreamPillText,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = teacherName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F172A),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = schoolName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF475569),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!resolvedEmail.isNullOrBlank()) {
                                        Text(
                                            text = resolvedEmail,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = warmMintAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = Color(0xFFE6ECE8))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = { activeSheet = ProfileSheetState.EDIT_TEACHER },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = warmMintAccent),
                                    border = BorderStroke(1.dp, warmMintAccent.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("profile_edit_identity_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Ubah Profil")
                                }
                                Button(
                                    onClick = { shareDailyReport() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = warmMintAccent,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("profile_hero_share_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Bagikan Rekap")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Class Performance Summary Grid (2x2 Pastel Tiles)
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "Ringkasan Kinerja Kelas",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E293B)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ProfileStatTile(
                        title = "Kehadiran Hari Ini",
                        value = "${summary.attendancePercent}%",
                        subtitle = "${summary.presentCount}/${summary.totalStudents} siswa hadir",
                        accent = warmMintAccent,
                        bg = warmMintBg,
                        border = warmMintBorder,
                        icon = Icons.AutoMirrored.Filled.FactCheck,
                        onClick = onNavigateAttendance,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_stat_attendance")
                    )
                    ProfileStatTile(
                        title = "Rata-Rata Nilai",
                        value = if (summary.totalGrades > 0) String.format("%.1f", summary.averageScore) else "-",
                        subtitle = "${summary.totalGrades} nilai tercatat",
                        accent = Color(0xFF0369A1),
                        bg = Color(0xFFF0F9FF),
                        border = Color(0xFFBAE6FD),
                        icon = Icons.Filled.Star,
                        onClick = onNavigateGrades,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_stat_grades")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ProfileStatTile(
                        title = "Tabungan Kelas",
                        value = formatRupiah(summary.totalSavings),
                        subtitle = "${savingsTx.size} mutasi tercatat",
                        accent = Color(0xFF0F766E),
                        bg = Color(0xFFF0FDFA),
                        border = Color(0xFF99F6E4),
                        icon = Icons.Filled.AccountBalanceWallet,
                        onClick = onNavigateSavings,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_stat_savings")
                    )
                    ProfileStatTile(
                        title = "Komunikasi Wali",
                        value = "${summary.pendingLiaisonCount + summary.unreadChatCount}",
                        subtitle = "${summary.pendingLiaisonCount} penghubung • ${summary.unreadChatCount} chat",
                        accent = Color(0xFFB45309),
                        bg = Color(0xFFFFFBEB),
                        border = Color(0xFFFDE68A),
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        onClick = if (summary.unreadChatCount > summary.pendingLiaisonCount) onNavigateChat else onNavigateLiaison,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_stat_comms")
                    )
                }
            }
        }

        // 3. Identitas Pengajar & Kelas
        item {
            ProfileSectionCard(
                title = "Identitas Guru & Kelas",
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                ProfileDetailItem(
                    icon = Icons.Filled.Badge,
                    iconBg = warmMintBg,
                    iconTint = warmMintAccent,
                    title = "Nama Pengajar",
                    subtitle = teacherName,
                    onClick = { activeSheet = ProfileSheetState.EDIT_TEACHER }
                )
                ProfileDivider()
                ProfileDetailItem(
                    icon = Icons.Filled.School,
                    iconBg = StatusIzinBg,
                    iconTint = StatusIzin,
                    title = "Sekolah & Kode Multi-Tenant",
                    subtitle = "$schoolName • Kode: $schoolCode",
                    onClick = { activeSheet = ProfileSheetState.EDIT_TEACHER }
                )
                ProfileDivider()
                ProfileDetailItem(
                    icon = Icons.Filled.Groups,
                    iconBg = StatusSakitBg,
                    iconTint = StatusSakit,
                    title = "Kelas Binaan & Jumlah Siswa",
                    subtitle = "$className • ${summary.totalStudents} siswa terdaftar",
                    onClick = { activeSheet = ProfileSheetState.STUDENT_ROSTER }
                )
                ProfileDivider()
                ProfileDetailItem(
                    icon = Icons.Filled.CalendarToday,
                    iconBg = Color(0xFFF1F5F9),
                    iconTint = Color(0xFF475569),
                    title = "Tanggal Operasional",
                    subtitle = todayLabel,
                    showChevron = false,
                    onClick = null
                )
            }
        }

        // 4. PocketBase Multi-Tenant & Sinkronisasi Cloud
        item {
            ProfileSectionCard(
                title = "PocketBase Multi-Tenant & Cloud",
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isAuthenticated) warmMintBg else StatusSakitBg)
                        ) {
                            Icon(
                                imageVector = if (isAuthenticated) Icons.Filled.CloudDone else Icons.Filled.CloudUpload,
                                contentDescription = null,
                                tint = if (isAuthenticated) warmMintAccent else StatusSakit,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAuthenticated) "Tersinkron ke PocketBase" else "Belum Terhubung ke PocketBase",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isAuthenticated) {
                                    "Akun: ${resolvedEmail ?: "Aktif"} • Sekolah $schoolCode • Pembaruan ${formatTimestampShort(profile?.updatedAt)}"
                                } else {
                                    "Data tersimpan sementara di perangkat. Masuk atau daftarkan sekolah ke server PocketBase agar data tersinkron real-time."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = onCloudActionClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isAuthenticated) StatusAlpha else warmMintAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_cloud_action_button")
                    ) {
                        Icon(
                            imageVector = if (isAuthenticated) Icons.AutoMirrored.Filled.Logout else Icons.Filled.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isAuthenticated) "Keluar dari PocketBase" else "Masuk / Daftar ke PocketBase")
                    }

                    if (!isAuthenticated) {
                        OutlinedButton(
                            onClick = onExitToLogin,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAlpha),
                            border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_exit_login_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Keluar ke Halaman Login")
                        }
                    }

                    if (isAuthenticated) {
                        OutlinedButton(
                            onClick = onRefreshSync,
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_refresh_sync_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sinkronkan Data Sekarang")
                        }
                    }

                    if (isAuthenticated && students.isEmpty()) {
                        OutlinedButton(
                            onClick = onPopulateStarterClass,
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_populate_starter_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DownloadForOffline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Muat 5 Data Siswa Contoh ke PocketBase")
                        }
                    }
                }
            }
        }

        // 5. Kelola Siswa & Akses Cepat Akademik
        item {
            ProfileSectionCard(
                title = "Manajemen Kelas & Akademik",
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                ProfileDetailItem(
                    icon = Icons.Filled.Groups,
                    iconBg = warmMintBg,
                    iconTint = warmMintAccent,
                    title = "Daftar Siswa ($className)",
                    subtitle = "${students.size} siswa terdaftar • ketuk untuk detail & chat wali",
                    onClick = { activeSheet = ProfileSheetState.STUDENT_ROSTER },
                    testTag = "profile_menu_roster"
                )
                ProfileDivider()
                ProfileDetailItem(
                    icon = Icons.Filled.PersonAdd,
                    iconBg = StatusSakitBg,
                    iconTint = StatusSakit,
                    title = "Tambah Siswa Baru",
                    subtitle = "Daftarkan siswa beserta nama orang tua & saldo awal",
                    onClick = { activeSheet = ProfileSheetState.ADD_STUDENT },
                    testTag = "profile_menu_add_student"
                )
                ProfileDivider()
                ProfileDetailItem(
                    icon = Icons.Filled.CheckCircle,
                    iconBg = warmMintBg,
                    iconTint = warmMintAccent,
                    title = "Tandai Semua Siswa Hadir",
                    subtitle = "Presensi massal hari ini (${summary.presentCount}/${summary.totalStudents} sudah hadir)",
                    onClick = { activeSheet = ProfileSheetState.MARK_ALL_PRESENT },
                    testTag = "profile_menu_mark_all"
                )
                ProfileDivider()
                ProfileDetailItem(
                    icon = Icons.AutoMirrored.Filled.FactCheck,
                    iconBg = StatusIzinBg,
                    iconTint = StatusIzin,
                    title = "Buka Absensi Harian",
                    subtitle = "Kelola status Hadir, Izin, Sakit, dan Alpha",
                    onClick = onNavigateAttendance,
                    testTag = "profile_menu_attendance"
                )
                ProfileDivider()
                ProfileDetailItem(
                    icon = Icons.Filled.Star,
                    iconBg = StatusSakitBg,
                    iconTint = StatusSakit,
                    title = "Buka Buku Nilai Kelas",
                    subtitle = "Input dan pantau nilai ulangan serta tugas siswa",
                    onClick = onNavigateGrades,
                    testTag = "profile_menu_grades"
                )
            }
        }

        // 6. Laporan & Ekspor Ringkasan
        item {
            ProfileSectionCard(
                title = "Laporan & Ekspor Data Kelas",
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                ProfileDetailItem(
                    icon = Icons.Filled.Assessment,
                    iconBg = StatusIzinBg,
                    iconTint = StatusIzin,
                    title = "Lihat Rekap Lengkap Hari Ini",
                    subtitle = "Rincian absensi, nilai, tabungan, & buku penghubung",
                    onClick = { activeSheet = ProfileSheetState.CLASS_RECAP },
                    testTag = "profile_menu_recap"
                )
                ProfileDivider()
                ProfileDetailItem(
                    icon = Icons.Filled.Share,
                    iconBg = warmMintBg,
                    iconTint = warmMintAccent,
                    title = "Bagikan Laporan Harian Kelas",
                    subtitle = "Kirim rekap kelas via WhatsApp, Email, atau aplikasi lain",
                    onClick = { shareDailyReport() },
                    testTag = "profile_menu_share"
                )
                ProfileDivider()
                ProfileDetailItem(
                    icon = Icons.Filled.ContentCopy,
                    iconBg = Color(0xFFF1F5F9),
                    iconTint = Color(0xFF475569),
                    title = "Salin Ringkasan ke Papan Klip",
                    subtitle = "Salin teks laporan rapi untuk ditempel di grup wali murid",
                    onClick = { copyDailyReport() },
                    testTag = "profile_menu_copy"
                )
            }
        }

        // 7. Privasi, Keamanan & Tentang Aplikasi
        item {
            ProfileSectionCard(
                title = "Keamanan & Informasi Aplikasi",
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                ProfileDetailItem(
                    icon = Icons.Filled.Key,
                    iconBg = warmMintBg,
                    iconTint = warmMintAccent,
                    title = "Ganti Kata Sandi",
                    subtitle = if (isAuthenticated) {
                        "Perbarui kata sandi akun guru Anda kapan saja"
                    } else {
                        "Masuk ke akun cloud terlebih dahulu untuk mengganti kata sandi"
                    },
                    onClick = {
                        if (isAuthenticated) {
                            activeSheet = ProfileSheetState.CHANGE_PASSWORD
                        } else {
                            onCloudActionClick()
                        }
                    },
                    testTag = "profile_menu_change_password"
                )
                ProfileDivider()
                ProfileDetailItem(
                    icon = Icons.Filled.Lock,
                    iconBg = StatusSakitBg,
                    iconTint = StatusSakit,
                    title = "Keamanan & Privasi Data",
                    subtitle = "Isolasi data guru, validasi tabungan, & enkripsi akses",
                    onClick = { activeSheet = ProfileSheetState.PRIVACY_SECURITY },
                    testTag = "profile_menu_privacy"
                )
                ProfileDivider()
                ProfileDetailItem(
                    icon = Icons.Filled.Info,
                    iconBg = StatusIzinBg,
                    iconTint = StatusIzin,
                    title = "Tentang Portal Sekolah",
                    subtitle = "Versi ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • Panduan singkat",
                    onClick = { activeSheet = ProfileSheetState.ABOUT_APP },
                    testTag = "profile_menu_about"
                )
            }
        }
    }

    when (activeSheet) {
        ProfileSheetState.EDIT_TEACHER -> {
            ProfileEditTeacherSheet(
                initialName = teacherName,
                initialSchool = schoolName,
                initialClass = className,
                onDismiss = { activeSheet = null },
                onConfirm = { name, school, cls ->
                    onUpdateClassInfo(name, school, cls)
                    activeSheet = null
                }
            )
        }
        ProfileSheetState.ADD_STUDENT -> {
            ProfileAddStudentSheet(
                onDismiss = { activeSheet = null },
                onConfirm = { name, nis, parentName, savings ->
                    onAddStudent(name, nis, parentName, savings)
                    activeSheet = null
                }
            )
        }
        ProfileSheetState.STUDENT_ROSTER -> {
            ProfileStudentRosterSheet(
                className = className,
                students = students,
                gradesByStudent = gradesByStudent,
                isBusy = isBusy,
                onDismiss = { activeSheet = null },
                onOpenDetail = { student ->
                    activeSheet = null
                    onOpenStudentDetail(student)
                },
                onOpenChat = { student ->
                    activeSheet = null
                    onOpenStudentChat(student)
                },
                onAddStudent = { activeSheet = ProfileSheetState.ADD_STUDENT },
                onPopulateStarterClass = onPopulateStarterClass
            )
        }
        ProfileSheetState.CLASS_RECAP -> {
            ProfileClassRecapSheet(
                schoolName = schoolName,
                className = className,
                todayLabel = todayLabel,
                summary = summary,
                savingsTxCount = savingsTx.size,
                liaisonTotalCount = liaisonNotes.size,
                onDismiss = { activeSheet = null },
                onShareReport = {
                    activeSheet = null
                    shareDailyReport()
                },
                onCopyReport = {
                    copyDailyReport()
                }
            )
        }
        ProfileSheetState.MARK_ALL_PRESENT -> {
            PortalModalBottomSheet(
                onDismiss = { activeSheet = null },
                title = "Tandai Semua Siswa Hadir?",
                subtitle = "Seluruh ${summary.totalStudents} siswa di $className akan ditandai Hadir untuk hari ini."
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { activeSheet = null },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Batal")
                    }
                    Button(
                        onClick = {
                            onMarkAllPresent()
                            activeSheet = null
                        },
                        enabled = summary.totalStudents > 0,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Ya, Hadir Semua")
                    }
                }
            }
        }
        ProfileSheetState.CHANGE_PASSWORD -> {
            ChangeOwnPasswordSheet(
                pbClient = pbClient,
                session = pbClient.session.value,
                onDismiss = { activeSheet = null },
                onPasswordChanged = {
                    activeSheet = null
                    onShowFeedback("Kata sandi akun guru berhasil diperbarui!")
                }
            )
        }
        ProfileSheetState.PRIVACY_SECURITY -> {
            ProfilePrivacySecuritySheet(
                isAuthenticated = isAuthenticated,
                email = resolvedEmail,
                schoolCode = schoolCode,
                onDismiss = { activeSheet = null }
            )
        }
        ProfileSheetState.ABOUT_APP -> {
            ProfileAboutAppSheet(
                activeBannersCount = activeBannersCount,
                isAuthenticated = isAuthenticated,
                schoolCode = schoolCode,
                onDismiss = { activeSheet = null }
            )
        }
        null -> Unit
    }
}

@Composable
private fun TeacherInitialsBadge(name: String) {
    val initials = name.trim()
        .split(" ")
        .filter { it.isNotBlank() && !it.contains(".") }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "GR" }

    Surface(
        shape = CircleShape,
        color = Color(0xFFECFDF5),
        border = BorderStroke(2.dp, Color(0xFF047857).copy(alpha = 0.35f)),
        modifier = Modifier.size(62.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF047857)
            )
        }
    }
}

@Composable
private fun ProfileStatTile(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    bg: Color,
    border: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF334155),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF475569),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProfileSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1E293B)
        )
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, Color(0xFFE6ECE8)),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun ProfileDetailItem(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    showChevron: Boolean = onClick != null,
    testTag: String? = null
) {
    val baseModifier = Modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .padding(horizontal = 14.dp, vertical = 12.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = baseModifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showChevron) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ProfileDivider() {
    HorizontalDivider(
        color = Color(0xFFE6ECE8),
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}
