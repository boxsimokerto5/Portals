package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.export.SchoolLetterheadStore
import com.example.data.model.SchoolMonitoringTotals
import com.example.data.model.SchoolTenant
import com.example.data.pocketbase.PocketBaseSession
import com.example.ui.components.formatRupiah
import com.example.ui.theme.JetBrainsMonoFamily

// Warm Emerald-to-Amber Hero & Pastel Surface Palette for School Admin
private val AdminHeroGradientStart = Color(0xFF047857)
private val AdminHeroGradientMid = Color(0xFF0F766E)
private val AdminHeroGradientEnd = Color(0xFFB45309)

private val AdminSheetCreamBg = Color(0xFFFDFCFB)
private val AdminNoticeBg = Color(0xFFFFFBEB)
private val AdminNoticeBorder = Color(0xFFF59E0B)
private val AdminNoticeBadgeBg = Color(0xFFD97706)
private val AdminNoticeIconBg = Color(0xFFFEF3C7)
private val AdminNoticeIconTint = Color(0xFFB45309)
private val AdminWarmHeadline = Color(0xFF9A3412)

private val MintTileBg = Color(0xFFECFDF5)
private val MintTileBorder = Color(0xFFA7F3D0)
private val MintPillBg = Color(0xFFD1FAE5)
private val MintAccent = Color(0xFF047857)

private val RoseTileBg = Color(0xFFFFF1F2)
private val RoseTileBorder = Color(0xFFFECDD3)
private val RosePillBg = Color(0xFFFFE4E6)
private val RoseAccent = Color(0xFFBE123C)

private val CreamTileBg = Color(0xFFFFFBEB)
private val CreamTileBorder = Color(0xFFFDE68A)
private val CreamPillBg = Color(0xFFFEF3C7)
private val CreamAccent = Color(0xFFB45309)

private val LavenderTileBg = Color(0xFFF5F3FF)
private val LavenderTileBorder = Color(0xFFDDD6FE)
private val LavenderPillBg = Color(0xFFEDE9FE)
private val LavenderAccent = Color(0xFF6D28D9)

private val SkyTileBg = Color(0xFFF0F9FF)
private val SkyTileBorder = Color(0xFFBAE6FD)
private val SkyPillBg = Color(0xFFE0F2FE)
private val SkyAccent = Color(0xFF0369A1)

private val PeachTileBg = Color(0xFFFFF7ED)
private val PeachTileBorder = Color(0xFFFED7AA)
private val PeachPillBg = Color(0xFFFFEDD5)
private val PeachAccent = Color(0xFFC2410C)

private val TealTileBg = Color(0xFFF0FDFA)
private val TealTileBorder = Color(0xFF99F6E4)
private val TealPillBg = Color(0xFFCCFBF1)
private val TealAccent = Color(0xFF0F766E)

private val IndigoTileBg = Color(0xFFEEF2FF)
private val IndigoTileBorder = Color(0xFFC7D2FE)
private val IndigoPillBg = Color(0xFFE0E7FF)
private val IndigoAccent = Color(0xFF4338CA)

data class AdminPastelMenuItem(
    val title: String,
    val subtitle: String,
    val pillLabel: String,
    @DrawableRes val imageRes: Int,
    val cardBg: Color,
    val borderColor: Color,
    val pillBg: Color,
    val accentColor: Color,
    val testTag: String? = null,
    val onClick: () -> Unit
)

@Composable
fun SchoolAdminHeroHeader(
    school: SchoolTenant,
    session: PocketBaseSession,
    classesCount: Int,
    studentsCount: Int,
    onRefresh: () -> Unit,
    onChangePasswordClick: () -> Unit = {},
    onSignOutClick: () -> Unit
) {
    val logoBitmap = remember(school.logoBase64) {
        SchoolLetterheadStore.decodeLogoBitmap(school.logoBase64)
    }
    val pillText = buildString {
        append(school.schoolCode.ifBlank { session.schoolCode.ifBlank { "SEKOLAH" } })
        val city = school.city.trim()
        if (city.isNotBlank()) {
            append(" • ")
            append(city)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        AdminHeroGradientStart,
                        AdminHeroGradientMid,
                        AdminHeroGradientEnd
                    )
                )
            )
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Top bar: Circular White Refresh, Dark Translucent School Pill, Circular White Key & Logout
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.96f),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onRefresh)
                        .testTag("adm_header_refresh_btn")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Muat ulang data sekolah",
                            tint = Color(0xFF0F172A),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.34f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = pillText.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.96f),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onChangePasswordClick)
                            .testTag("adm_header_change_pw_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Filled.Key,
                                contentDescription = "Ganti kata sandi akun admin",
                                tint = Color(0xFF0F172A),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.96f),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onSignOutClick)
                            .testTag("adm_header_logout_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Keluar akun admin sekolah",
                                tint = AdminNoticeIconTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // School identity row: Circular avatar + School Name & Admin subtitle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 22.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.95f),
                    border = BorderStroke(2.dp, Color.White.copy(alpha = 0.65f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(58.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        if (logoBitmap != null) {
                            Image(
                                bitmap = logoBitmap.asImageBitmap(),
                                contentDescription = "Logo ${school.name}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.logo_portal_sekolah),
                                contentDescription = "Logo Portal Sekolah",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = school.name.ifBlank { "Portal Sekolah Indonesia" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Admin: ${session.displayName} • $classesCount Kelas • $studentsCount Siswa",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFECFDF5),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Overlapping curved cream sheet top edge matching reference design
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = AdminSheetCreamBg,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(22.dp)
        ) {}
    }
}

@Composable
fun SchoolAdminNoticeBanner(
    school: SchoolTenant,
    totals: SchoolMonitoringTotals,
    selectedDateKey: String,
    onEditKopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kopReady = school.logoBase64.isNotBlank() &&
        school.principalName.isNotBlank() &&
        school.address.isNotBlank()

    val (badgeLabel, bodyText, isActionableKop) = when {
        totals.totalClasses > 0 && totals.pendingClassesCount > 0 -> Triple(
            "PANTAUAN HARIAN",
            "${totals.pendingClassesCount} dari ${totals.totalClasses} kelas belum menyelesaikan absensi (${formatMonitoringDateLabel(selectedDateKey)}). Ketuk kelas di bagian pantauan untuk melihat rincian atau kirim pengingat.",
            false
        )
        !kopReady -> Triple(
            "LENGKAPI KOP SEKOLAH",
            "Logo, alamat surat, atau nama Kepala Sekolah belum lengkap. Ketuk kartu ini untuk melengkapi Kop Surat agar laporan PDF siap cetak.",
            true
        )
        else -> Triple(
            "SEKOLAH TERKENDALI",
            "Seluruh ${totals.completeClasses} kelas telah melengkapi absensi (${totals.attendanceRatePercent}% hadir) dan Kop Surat resmi sekolah siap untuk ekspor PDF.",
            false
        )
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = AdminNoticeBg,
        border = BorderStroke(1.dp, AdminNoticeBorder.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isActionableKop) {
                    Modifier.clickable(onClick = onEditKopClick)
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = AdminNoticeIconBg,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = if (isActionableKop || totals.pendingClassesCount > 0) {
                            Icons.Filled.NotificationsActive
                        } else {
                            Icons.Filled.CheckCircle
                        },
                        contentDescription = null,
                        tint = AdminNoticeIconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AdminNoticeBadgeBg
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = bodyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF451A03),
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
fun SchoolAdminSummaryCard(
    classesCount: Int,
    teachersCount: Int,
    studentsCount: Int,
    parentsCount: Int,
    totals: SchoolMonitoringTotals,
    onOpenClasses: () -> Unit,
    onOpenTeachers: () -> Unit,
    onOpenStudentsParents: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE6ECE8)),
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Total Tabungan & Kehadiran Sekolah",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF475569)
                    )
                    Text(
                        text = formatRupiah(totals.totalSavings),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.ExtraBold,
                        color = AdminWarmHeadline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Kehadiran hari ini: ${totals.attendanceRatePercent}% (${totals.totalHadir}/${totals.totalStudents} siswa)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF64748B)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CreamPillBg,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenClasses)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = null,
                            tint = CreamAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "$classesCount Kelas",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF78350F)
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PastelStatTile(
                    value = "$teachersCount",
                    label = "Guru Aktif",
                    bgColor = MintTileBg,
                    pillColor = MintAccent,
                    onClick = onOpenTeachers,
                    modifier = Modifier.weight(1f)
                )
                PastelStatTile(
                    value = "$studentsCount",
                    label = "Total Siswa",
                    bgColor = RosePillBg.copy(alpha = 0.72f),
                    pillColor = RoseAccent,
                    onClick = onOpenStudentsParents,
                    modifier = Modifier.weight(1f)
                )
                PastelStatTile(
                    value = "$parentsCount",
                    label = "Wali Murid",
                    bgColor = CreamPillBg.copy(alpha = 0.8f),
                    pillColor = CreamAccent,
                    onClick = onOpenStudentsParents,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PastelStatTile(
    value: String,
    label: String,
    bgColor: Color,
    pillColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.ExtraBold,
                color = pillColor,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = pillColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SchoolAdminPastelMenuGrid(
    teachersCount: Int,
    classesCount: Int,
    activeSubjectsCount: Int,
    officialEventsCount: Int,
    onCreateTeacher: () -> Unit,
    onUploadTeachersCsv: () -> Unit,
    onCreateClass: () -> Unit,
    onUploadStudentsCsv: () -> Unit,
    onOpenPromotion: () -> Unit,
    onOpenSubjects: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenExportCenter: () -> Unit,
    onOpenNewsGallery: () -> Unit = {},
    onOpenBanners: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val items = listOf(
        AdminPastelMenuItem(
            title = "+ Akun Guru",
            subtitle = "$teachersCount guru aktif",
            pillLabel = "Buat Akun",
            imageRes = R.drawable.img_savings_students,
            cardBg = MintTileBg,
            borderColor = MintTileBorder,
            pillBg = MintPillBg,
            accentColor = MintAccent,
            testTag = "adm_overview_add_teacher_card",
            onClick = onCreateTeacher
        ),
        AdminPastelMenuItem(
            title = "CSV Guru",
            subtitle = "Impor massal guru",
            pillLabel = "Upload CSV",
            imageRes = R.drawable.img_menu_sinkron,
            cardBg = RoseTileBg,
            borderColor = RoseTileBorder,
            pillBg = RosePillBg,
            accentColor = RoseAccent,
            testTag = "adm_overview_csv_teacher_card",
            onClick = onUploadTeachersCsv
        ),
        AdminPastelMenuItem(
            title = "+ Buat Kelas",
            subtitle = "$classesCount rombel aktif",
            pillLabel = "Kelola Kelas",
            imageRes = R.drawable.img_menu_info_kelas,
            cardBg = CreamTileBg,
            borderColor = CreamTileBorder,
            pillBg = CreamPillBg,
            accentColor = CreamAccent,
            testTag = "adm_overview_add_class_card",
            onClick = onCreateClass
        ),
        AdminPastelMenuItem(
            title = "CSV Siswa & Wali",
            subtitle = "Buat akun wali masal",
            pillLabel = "Upload CSV",
            imageRes = R.drawable.img_menu_tambah_siswa,
            cardBg = LavenderTileBg,
            borderColor = LavenderTileBorder,
            pillBg = LavenderPillBg,
            accentColor = LavenderAccent,
            testTag = "adm_overview_csv_student_card",
            onClick = onUploadStudentsCsv
        ),
        AdminPastelMenuItem(
            title = "Kenaikan Kelas",
            subtitle = "Tahun ajaran baru",
            pillLabel = "Proses Naik",
            imageRes = R.drawable.img_savings_deposit,
            cardBg = SkyTileBg,
            borderColor = SkyTileBorder,
            pillBg = SkyPillBg,
            accentColor = SkyAccent,
            testTag = "adm_overview_promotion_btn",
            onClick = onOpenPromotion
        ),
        AdminPastelMenuItem(
            title = "Mapel & KKM",
            subtitle = if (activeSubjectsCount == 0) "Standar nilai sekolah" else "$activeSubjectsCount mapel aktif",
            pillLabel = "Atur KKM",
            imageRes = R.drawable.img_menu_nilai,
            cardBg = PeachTileBg,
            borderColor = PeachTileBorder,
            pillBg = PeachPillBg,
            accentColor = PeachAccent,
            testTag = "adm_overview_subjects_btn",
            onClick = onOpenSubjects
        ),
        AdminPastelMenuItem(
            title = "Kalender Resmi",
            subtitle = if (officialEventsCount == 0) "Agenda akademik" else "$officialEventsCount agenda resmi",
            pillLabel = "Buka Agenda",
            imageRes = R.drawable.img_menu_kalender,
            cardBg = TealTileBg,
            borderColor = TealTileBorder,
            pillBg = TealPillBg,
            accentColor = TealAccent,
            testTag = "adm_overview_calendar_btn",
            onClick = onOpenCalendar
        ),
        AdminPastelMenuItem(
            title = "Ekspor PDF Kop",
            subtitle = "Absen, tabungan & kartu",
            pillLabel = "Cetak / CSV",
            imageRes = R.drawable.img_menu_rekap,
            cardBg = IndigoTileBg,
            borderColor = IndigoTileBorder,
            pillBg = IndigoPillBg,
            accentColor = IndigoAccent,
            testTag = "adm_overview_export_btn",
            onClick = onOpenExportCenter
        ),
        AdminPastelMenuItem(
            title = "Berita & Galeri",
            subtitle = "Kurasi, album & buletin",
            pillLabel = "Buka Galeri",
            imageRes = R.drawable.img_menu_berita_1796841774470,
            cardBg = CreamTileBg,
            borderColor = CreamTileBorder,
            pillBg = CreamPillBg,
            accentColor = CreamAccent,
            testTag = "adm_overview_news_gallery_btn",
            onClick = onOpenNewsGallery
        ),
        AdminPastelMenuItem(
            title = "Banner Info",
            subtitle = "Slider pengumuman",
            pillLabel = "Kelola Info",
            imageRes = R.drawable.img_menu_buat_catatan,
            cardBg = MintTileBg,
            borderColor = MintTileBorder,
            pillBg = MintPillBg,
            accentColor = MintAccent,
            testTag = "adm_overview_banners_btn",
            onClick = onOpenBanners
        )
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = "Menu Pengelolaan Sekolah",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1E293B)
        )

        items.chunked(2).forEach { pair ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                pair.forEach { item ->
                    AdminPastelMenuCard(
                        item = item,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AdminPastelMenuCard(
    item: AdminPastelMenuItem,
    modifier: Modifier = Modifier
) {
    val baseMod = modifier
        .heightIn(min = 166.dp)
        .clip(RoundedCornerShape(22.dp))
        .clickable(onClick = item.onClick)
        .let { m -> if (!item.testTag.isNullOrBlank()) m.testTag(item.testTag) else m }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = item.cardBg,
        border = BorderStroke(1.dp, item.borderColor),
        modifier = baseMod
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 2.dp,
                border = BorderStroke(1.5.dp, Color.White),
                modifier = Modifier.size(62.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = item.imageRes),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF64748B),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = item.pillBg
            ) {
                Text(
                    text = item.pillLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = item.accentColor,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}
