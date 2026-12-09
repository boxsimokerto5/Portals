package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.auth.openWhatsAppWithText
import com.example.data.csv.SchoolCsvHelper
import com.example.data.model.AttendanceStatus
import com.example.data.model.ClassAttendanceProgress
import com.example.data.model.ClassDailyMonitoringSummary
import com.example.data.model.SchoolMonitoringTotals
import com.example.data.model.Student
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.StudentAvatar
import com.example.ui.components.formatRupiah
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusAlpha
import com.example.ui.theme.StatusAlphaBg
import com.example.ui.theme.StatusHadir
import com.example.ui.theme.StatusHadirBg
import com.example.ui.theme.StatusIzin
import com.example.ui.theme.StatusIzinBg
import com.example.ui.theme.StatusSakit
import com.example.ui.theme.StatusSakitBg
import com.example.ui.theme.WalletGradientEnd
import com.example.ui.theme.WalletGradientStart
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class MonitoringClassFilter(val label: String) {
    ALL("Semua Kelas"),
    PENDING("Belum Diabsen"),
    COMPLETE("Sudah Lengkap"),
    SAVINGS_RANK("Tabungan Tertinggi")
}

fun todayMonitoringDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun shiftMonitoringDateKey(currentDateKey: String, deltaDays: Int): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val parsed = runCatching { fmt.parse(currentDateKey) }.getOrNull() ?: Date()
    val cal = Calendar.getInstance().apply {
        time = parsed
        add(Calendar.DAY_OF_MONTH, deltaDays)
    }
    return fmt.format(cal.time)
}

fun formatMonitoringDateLabel(dateKey: String): String {
    val today = todayMonitoringDateKey()
    val yesterday = shiftMonitoringDateKey(today, -1)
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val parsed = runCatching { fmt.parse(dateKey) }.getOrNull()
    val idFmt = SimpleDateFormat("EEE, d MMM yyyy", Locale.forLanguageTag("id-ID"))
    val niceDate = if (parsed != null) idFmt.format(parsed) else dateKey
    return when (dateKey) {
        today -> "Hari Ini • $niceDate"
        yesterday -> "Kemarin • $niceDate"
        else -> niceDate
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrincipalMonitoringSection(
    schoolName: String,
    selectedDateKey: String,
    totals: SchoolMonitoringTotals,
    summaries: List<ClassDailyMonitoringSummary>,
    isLoading: Boolean,
    onChangeDateKey: (String) -> Unit,
    onSelectClassDetail: (ClassDailyMonitoringSummary) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var activeFilter by remember { mutableStateOf(MonitoringClassFilter.ALL) }
    val todayKey = remember { todayMonitoringDateKey() }
    val isToday = selectedDateKey == todayKey

    val csvPayload = remember(schoolName, selectedDateKey, totals, summaries) {
        buildDailyMonitoringCsv(schoolName, selectedDateKey, totals, summaries)
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            SchoolCsvHelper.writeExcelCsvToUri(context, uri, csvPayload)
                .onSuccess {
                    onShowFeedback("Rekap harian lintas kelas disimpan sebagai file Excel (.csv).")
                }
                .onFailure {
                    onShowFeedback(it.message ?: "Gagal menyimpan file rekap CSV.")
                }
        }
    }

    val displayedSummaries = remember(summaries, activeFilter) {
        when (activeFilter) {
            MonitoringClassFilter.ALL -> summaries
            MonitoringClassFilter.PENDING -> summaries.filter {
                it.progress == ClassAttendanceProgress.NOT_TAKEN || it.progress == ClassAttendanceProgress.PARTIAL
            }
            MonitoringClassFilter.COMPLETE -> summaries.filter {
                it.progress == ClassAttendanceProgress.COMPLETE
            }
            MonitoringClassFilter.SAVINGS_RANK -> summaries.sortedByDescending { it.totalSavings }
        }
    }

    val pendingClasses = remember(summaries) {
        summaries.filter {
            it.progress == ClassAttendanceProgress.NOT_TAKEN || it.progress == ClassAttendanceProgress.PARTIAL
        }
    }

    val topSavingsClass = remember(summaries) {
        summaries.filter { it.totalSavings > 0L }.maxByOrNull { it.totalSavings }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        // Section Header + Date Navigation
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Filled.Assessment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Dashboard Kepala Sekolah",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Monitoring rekap kehadiran & tabungan lintas kelas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!isToday) {
                TextButton(
                    onClick = { onChangeDateKey(todayKey) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("adm_monitoring_today_btn")
                ) {
                    Text("Hari Ini")
                }
            }
        }

        // Date Switcher Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                IconButton(
                    onClick = { onChangeDateKey(shiftMonitoringDateKey(selectedDateKey, -1)) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("adm_monitoring_prev_day")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Hari sebelumnya"
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = formatMonitoringDateLabel(selectedDateKey),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = {
                        val nextKey = shiftMonitoringDateKey(selectedDateKey, 1)
                        if (nextKey <= todayKey) {
                            onChangeDateKey(nextKey)
                        }
                    },
                    enabled = !isToday,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("adm_monitoring_next_day")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Hari berikutnya"
                    )
                }
            }
        }

        // Principal Hero Summary Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            0.0f to WalletGradientStart.copy(alpha = 0.55f),
                            1.0f to MaterialTheme.colorScheme.surface
                        )
                    )
                    .padding(16.dp)
            ) {
                // Top 2 KPI Cards
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = StatusHadir,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Kehadiran Hari Ini",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${totals.attendanceRatePercent}%",
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.ExtraBold,
                                color = StatusHadir
                            )
                            Text(
                                text = "${totals.totalHadir}/${totals.totalStudents} siswa hadir",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            StatusPill(
                                text = if (totals.totalClasses == 0) {
                                    "Belum ada siswa"
                                } else if (totals.pendingClassesCount > 0) {
                                    "${totals.pendingClassesCount} kelas belum selesai"
                                } else {
                                    "${totals.completeClasses}/${totals.totalClasses} kelas lengkap"
                                },
                                textColor = if (totals.pendingClassesCount > 0) StatusAlpha else StatusHadir,
                                backgroundColor = if (totals.pendingClassesCount > 0) StatusAlphaBg else StatusHadirBg
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = StatusIzin,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Tabungan Sekolah",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = formatRupiah(totals.totalSavings),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Tersebar di ${summaries.count { it.totalSavings > 0L }} kelas aktif",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            topSavingsClass?.let { topCls ->
                                Spacer(modifier = Modifier.height(2.dp))
                                StatusPill(
                                    text = "Tertinggi: ${topCls.className}",
                                    textColor = StatusIzin,
                                    backgroundColor = StatusIzinBg
                                )
                            }
                        }
                    }
                }

                // Segmented Progress Bar + School Totals Breakdown
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AttendanceSegmentedBar(
                        hadir = totals.totalHadir,
                        sakit = totals.totalSakit,
                        izin = totals.totalIzin,
                        alpha = totals.totalAlpha,
                        belum = totals.totalBelum
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MonitoringMiniCounter("Hadir", totals.totalHadir, StatusHadir, StatusHadirBg)
                        MonitoringMiniCounter("Sakit", totals.totalSakit, StatusSakit, StatusSakitBg)
                        MonitoringMiniCounter("Izin", totals.totalIzin, StatusIzin, StatusIzinBg)
                        MonitoringMiniCounter("Alpha", totals.totalAlpha, StatusAlpha, StatusAlphaBg)
                        MonitoringMiniCounter(
                            "Belum",
                            totals.totalBelum,
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }

                // Share WA & Export Excel Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            val summaryText = buildDailyMonitoringShareText(
                                schoolName = schoolName,
                                dateKey = selectedDateKey,
                                totals = totals,
                                summaries = summaries
                            )
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Rekap Harian $schoolName ($selectedDateKey)")
                                putExtra(Intent.EXTRA_TEXT, summaryText)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, "Bagikan Rekap Sekolah"))
                            }.onFailure {
                                onShowFeedback("Tidak ada aplikasi berbagi yang tersedia.")
                            }
                        },
                        enabled = summaries.isNotEmpty() && !isLoading,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("adm_monitoring_share_wa")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan Rekap", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            exportCsvLauncher.launch("rekap_lintas_kelas_${selectedDateKey}.csv")
                        },
                        enabled = summaries.isNotEmpty() && !isLoading,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("adm_monitoring_export_csv")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Excel (.csv)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Alert Banner for Classes Not Taken Attendance Yet
        if (pendingClasses.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = StatusAlphaBg.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.35f)),
                onClick = { activeFilter = MonitoringClassFilter.PENDING },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("adm_monitoring_pending_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = StatusAlpha,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${pendingClasses.size} Kelas Belum Selesai Absensi",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = StatusAlpha
                        )
                        val classListText = pendingClasses.take(4).joinToString(", ") { cls ->
                            val guru = cls.teacherName.ifBlank { "Belum ada wali" }
                            val tag = if (cls.progress == ClassAttendanceProgress.PARTIAL) {
                                "${cls.markedCount}/${cls.totalStudents}"
                            } else {
                                "0/${cls.totalStudents}"
                            }
                            "${cls.className} ($guru • $tag)"
                        } + if (pendingClasses.size > 4) " +${pendingClasses.size - 4} kelas lainnya" else ""
                        Text(
                            text = classListText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        } else if (totals.totalClasses > 0) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = StatusHadirBg.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, StatusHadir.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusHadir)
                    Text(
                        text = "Seluruh ${totals.totalClasses} kelas sudah selesai diabsen oleh wali kelas pada tanggal ini.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Filter Chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                FilterChip(
                    selected = activeFilter == MonitoringClassFilter.ALL,
                    onClick = { activeFilter = MonitoringClassFilter.ALL },
                    label = { Text("Semua (${summaries.size})") },
                    modifier = Modifier.testTag("adm_monitoring_filter_all")
                )
            }
            item {
                FilterChip(
                    selected = activeFilter == MonitoringClassFilter.PENDING,
                    onClick = { activeFilter = MonitoringClassFilter.PENDING },
                    label = { Text("Belum Diabsen (${pendingClasses.size})") },
                    modifier = Modifier.testTag("adm_monitoring_filter_pending")
                )
            }
            item {
                val completeCount = summaries.count { it.progress == ClassAttendanceProgress.COMPLETE }
                FilterChip(
                    selected = activeFilter == MonitoringClassFilter.COMPLETE,
                    onClick = { activeFilter = MonitoringClassFilter.COMPLETE },
                    label = { Text("Lengkap ($completeCount)") },
                    modifier = Modifier.testTag("adm_monitoring_filter_complete")
                )
            }
            item {
                FilterChip(
                    selected = activeFilter == MonitoringClassFilter.SAVINGS_RANK,
                    onClick = { activeFilter = MonitoringClassFilter.SAVINGS_RANK },
                    label = { Text("Tabungan Tertinggi") },
                    modifier = Modifier.testTag("adm_monitoring_filter_savings")
                )
            }
        }

        // Per-Class Monitoring Cards
        if (displayedSummaries.isEmpty() && !isLoading) {
            EmptyStatePanel(
                icon = Icons.Filled.Assessment,
                title = if (summaries.isEmpty()) "Belum Ada Kelas Terdaftar" else "Tidak Ada Kelas pada Filter Ini",
                message = if (summaries.isEmpty()) {
                    "Tambahkan kelas dan siswa terlebih dahulu untuk memantau rekap kehadiran harian dan tabungan per kelas."
                } else {
                    "Pilih filter 'Semua' untuk melihat seluruh daftar kelas."
                }
            )
        } else {
            displayedSummaries.forEach { summary ->
                ClassMonitoringCard(
                    summary = summary,
                    schoolTotalSavings = totals.totalSavings,
                    selectedDateKey = selectedDateKey,
                    onOpenDetail = { onSelectClassDetail(summary) },
                    onShowFeedback = onShowFeedback
                )
            }
        }
    }
}

@Composable
private fun ClassMonitoringCard(
    summary: ClassDailyMonitoringSummary,
    schoolTotalSavings: Long,
    selectedDateKey: String,
    onOpenDetail: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val (pillText, pillColor, pillBg) = when (summary.progress) {
        ClassAttendanceProgress.COMPLETE -> Triple(
            "Sudah Diabsen (${summary.markedCount}/${summary.totalStudents})",
            StatusHadir,
            StatusHadirBg
        )
        ClassAttendanceProgress.PARTIAL -> Triple(
            "Sebagian (${summary.markedCount}/${summary.totalStudents})",
            StatusSakit,
            StatusSakitBg
        )
        ClassAttendanceProgress.NOT_TAKEN -> Triple(
            "Belum Diabsen",
            StatusAlpha,
            StatusAlphaBg
        )
        ClassAttendanceProgress.NO_STUDENTS -> Triple(
            "0 Siswa",
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceVariant
        )
    }

    val savingsShare = if (schoolTotalSavings > 0L) {
        (summary.totalSavings.toFloat() / schoolTotalSavings.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val savingsSharePct = (savingsShare * 100f).toInt()

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (summary.progress == ClassAttendanceProgress.NOT_TAKEN) {
                StatusAlpha.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("adm_monitoring_card_${summary.classId}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            // Card Header
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.className,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            append("${summary.totalStudents} siswa")
                            append(" • ")
                            append(
                                if (summary.teacherName.isNotBlank()) "Wali: ${summary.teacherName}"
                                else "Wali Kelas belum ditetapkan"
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(text = pillText, textColor = pillColor, backgroundColor = pillBg)
            }

            // Segmented Attendance Bar + 5 Counters
            AttendanceSegmentedBar(
                hadir = summary.hadirCount,
                sakit = summary.sakitCount,
                izin = summary.izinCount,
                alpha = summary.alphaCount,
                belum = summary.belumCount
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ClassStatBox("Hadir", summary.hadirCount, StatusHadir, Modifier.weight(1f))
                ClassStatBox("Sakit", summary.sakitCount, StatusSakit, Modifier.weight(1f))
                ClassStatBox("Izin", summary.izinCount, StatusIzin, Modifier.weight(1f))
                ClassStatBox("Alpha", summary.alphaCount, StatusAlpha, Modifier.weight(1f))
                ClassStatBox("Belum", summary.belumCount, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
            }

            // Class Savings Detail Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = WalletGradientEnd,
                border = BorderStroke(1.dp, StatusIzin.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Saldo Tabungan Kelas",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatRupiah(summary.totalSavings),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Rata-rata / siswa",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatRupiah(summary.averageSavings),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.Bold,
                                color = StatusIzin
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { savingsShare },
                        color = StatusIzin,
                        trackColor = StatusIzinBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = "$savingsSharePct% dari total tabungan sekolah",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Card Actions
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onOpenDetail,
                    enabled = summary.totalStudents > 0,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("adm_monitoring_detail_${summary.classId}")
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Detail Siswa", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if ((summary.progress == ClassAttendanceProgress.NOT_TAKEN || summary.progress == ClassAttendanceProgress.PARTIAL) &&
                    summary.teacherPhone.isNotBlank()
                ) {
                    Button(
                        onClick = {
                            val reminderMsg = buildString {
                                append("Assalamu'alaikum / Selamat pagi ${summary.teacherName.ifBlank { "Bapak/Ibu Guru" }},\n")
                                append("Mohon bantuan untuk melengkapi input absensi *${summary.className}* tanggal ${formatMonitoringDateLabel(selectedDateKey)}.\n")
                                append("Status saat ini: ${summary.markedCount}/${summary.totalStudents} siswa sudah diabsen.\n")
                                append("Terima kasih.")
                            }
                            val opened = openWhatsAppWithText(context, summary.teacherPhone, reminderMsg)
                            if (!opened) {
                                onShowFeedback("WhatsApp tidak tersedia pada perangkat ini.")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A), contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("adm_monitoring_remind_${summary.classId}")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ingatkan WA", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceSegmentedBar(
    hadir: Int,
    sakit: Int,
    izin: Int,
    alpha: Int,
    belum: Int
) {
    val total = hadir + sakit + izin + alpha + belum
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(6.dp))
    ) {
        drawRoundRect(
            color = trackColor,
            size = size,
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        if (total <= 0) return@Canvas
        val segments = listOf(
            hadir to StatusHadir,
            sakit to StatusSakit,
            izin to StatusIzin,
            alpha to StatusAlpha,
            belum to trackColor
        )
        var currentX = 0f
        segments.forEach { (count, color) ->
            if (count > 0) {
                val segWidth = (count.toFloat() / total.toFloat()) * size.width
                drawRect(
                    color = color,
                    topLeft = Offset(currentX, 0f),
                    size = Size(segWidth, size.height)
                )
                currentX += segWidth
            }
        }
    }
}

@Composable
private fun ClassStatBox(
    label: String,
    value: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accentColor.copy(alpha = 0.08f),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.ExtraBold,
                color = accentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MonitoringMiniCounter(
    label: String,
    count: Int,
    textColor: Color,
    bgColor: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(textColor)
            )
            Text(
                text = "$label: $count",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
        }
    }
}

@Composable
fun ClassMonitoringDetailSheet(
    summary: ClassDailyMonitoringSummary,
    dateKey: String,
    onStudentClick: ((Student) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Rekap ${summary.className}",
        subtitle = "${formatMonitoringDateLabel(dateKey)} • Wali: ${summary.teacherName.ifBlank { "-" }}"
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = WalletGradientStart,
            border = BorderStroke(1.dp, StatusIzin.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(12.dp)
            ) {
                Column {
                    Text(
                        text = "Total Tabungan ${summary.className}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatRupiah(summary.totalSavings),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                StatusPill(
                    text = "H:${summary.hadirCount} S:${summary.sakitCount} I:${summary.izinCount} A:${summary.alphaCount}",
                    textColor = StatusHadir,
                    backgroundColor = StatusHadirBg
                )
            }
        }

        if (summary.progress == ClassAttendanceProgress.NOT_TAKEN) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusAlphaBg,
                border = BorderStroke(1.dp, StatusAlpha.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(10.dp)
                ) {
                    Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = StatusAlpha, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Guru kelas ini belum menginput absensi pada tanggal tersebut.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusAlpha,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        summary.students.forEachIndexed { idx, student ->
            val rec = summary.attendanceByStudentId[student.id]
            val status = if (rec != null) AttendanceStatus.fromRaw(rec.status) else AttendanceStatus.BELUM
            val (sColor, sBg) = when (status) {
                AttendanceStatus.HADIR -> StatusHadir to StatusHadirBg
                AttendanceStatus.SAKIT -> StatusSakit to StatusSakitBg
                AttendanceStatus.IZIN -> StatusIzin to StatusIzinBg
                AttendanceStatus.ALPHA -> StatusAlpha to StatusAlphaBg
                AttendanceStatus.BELUM -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (onStudentClick != null) {
                            Modifier.clickable { onStudentClick(student) }
                        } else {
                            Modifier
                        }
                    )
                    .padding(vertical = 6.dp, horizontal = 4.dp)
            ) {
                StudentAvatar(
                    name = student.name,
                    photoUrl = com.example.data.model.StudentBiodataHelper.buildStudentPhotoUrl(student, thumb = "200x200")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "NIS ${student.nis} • Tabungan: ${formatRupiah(student.savingsBalance)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!rec?.note.isNullOrBlank()) {
                        Text(
                            text = "Catatan: ${rec?.note}",
                            style = MaterialTheme.typography.labelSmall,
                            color = sColor
                        )
                    }
                }
                StatusPill(text = status.label, textColor = sColor, backgroundColor = sBg)
            }
            if (idx < summary.students.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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
}

private fun buildDailyMonitoringCsv(
    schoolName: String,
    dateKey: String,
    totals: SchoolMonitoringTotals,
    summaries: List<ClassDailyMonitoringSummary>
): String {
    fun q(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""
    val sb = StringBuilder()
    sb.append("Laporan Monitoring Harian & Tabungan Lintas Kelas;${q(schoolName)};Tanggal;${q(dateKey)}\n")
    sb.append("Kelas;Wali Kelas;Status Absensi;Total Siswa;Hadir;Sakit;Izin;Alpha;Belum;Kehadiran (%);Total Tabungan (Rp);Rata-rata Tabungan (Rp)\n")
    summaries.forEach { s ->
        sb.append(
            listOf(
                q(s.className),
                q(s.teacherName.ifBlank { "-" }),
                q(s.progress.label),
                s.totalStudents.toString(),
                s.hadirCount.toString(),
                s.sakitCount.toString(),
                s.izinCount.toString(),
                s.alphaCount.toString(),
                s.belumCount.toString(),
                s.attendanceRatePercent.toString(),
                s.totalSavings.toString(),
                s.averageSavings.toString()
            ).joinToString(";")
        ).append('\n')
    }
    sb.append(
        listOf(
            q("TOTAL SEKOLAH"),
            q("-"),
            q("${totals.completeClasses}/${totals.totalClasses} Lengkap"),
            totals.totalStudents.toString(),
            totals.totalHadir.toString(),
            totals.totalSakit.toString(),
            totals.totalIzin.toString(),
            totals.totalAlpha.toString(),
            totals.totalBelum.toString(),
            totals.attendanceRatePercent.toString(),
            totals.totalSavings.toString(),
            if (totals.totalStudents > 0) (totals.totalSavings / totals.totalStudents).toString() else "0"
        ).joinToString(";")
    )
    return sb.toString()
}

private fun buildDailyMonitoringShareText(
    schoolName: String,
    dateKey: String,
    totals: SchoolMonitoringTotals,
    summaries: List<ClassDailyMonitoringSummary>
): String = buildString {
    appendLine("*REKAP HARIAN KEPALA SEKOLAH*")
    appendLine(schoolName)
    appendLine("Tanggal: ${formatMonitoringDateLabel(dateKey)}")
    appendLine()
    appendLine("Kehadiran Sekolah: ${totals.attendanceRatePercent}% (${totals.totalHadir}/${totals.totalStudents} hadir)")
    appendLine("Rincian: Hadir ${totals.totalHadir} | Sakit ${totals.totalSakit} | Izin ${totals.totalIzin} | Alpha ${totals.totalAlpha} | Belum ${totals.totalBelum}")
    appendLine("Status Absen Kelas: ${totals.completeClasses}/${totals.totalClasses} kelas lengkap")
    appendLine("Total Tabungan Siswa: ${formatRupiah(totals.totalSavings)}")
    appendLine()
    appendLine("*Rincian Per Kelas:*")
    summaries.forEach { s ->
        appendLine("• *${s.className}* (${s.teacherName.ifBlank { "Tanpa Wali" }}) [${s.progress.label}]")
        appendLine("  Absen: H:${s.hadirCount} S:${s.sakitCount} I:${s.izinCount} A:${s.alphaCount} Belum:${s.belumCount} | Tabungan: ${formatRupiah(s.totalSavings)}")
    }
}
