package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.GeneratedAccountCredential
import com.example.data.model.PortalRole
import com.example.data.model.ResolvedSchoolAdminInfo
import com.example.data.model.SchoolTenant
import com.example.data.pocketbase.PocketBaseSession
import com.example.ui.components.PortalModalBottomSheet
import com.example.ui.theme.JetBrainsMonoFamily

// Shared Warm Emerald-to-Amber Hero & Cream/Pastel Palette matching School Admin theme
internal val SuperadminHeroStart = Color(0xFF047857)
internal val SuperadminHeroMid = Color(0xFF0F766E)
internal val SuperadminHeroEnd = Color(0xFFB45309)

internal val SuperadminSheetCreamBg = Color(0xFFFDFCFB)
internal val SuperadminCardBorder = Color(0xFFE6ECE8)
internal val SuperadminNoticeBg = Color(0xFFFFFBEB)
internal val SuperadminNoticeBorder = Color(0xFFF59E0B)
internal val SuperadminNoticeBadgeBg = Color(0xFFD97706)
internal val SuperadminNoticeIconBg = Color(0xFFFEF3C7)
internal val SuperadminNoticeIconTint = Color(0xFFB45309)
internal val SuperadminWarmHeadline = Color(0xFF9A3412)

internal val SaMintBg = Color(0xFFECFDF5)
internal val SaMintPillBg = Color(0xFFD1FAE5)
internal val SaMintAccent = Color(0xFF047857)

internal val SaRoseBg = Color(0xFFFFF1F2)
internal val SaRoseBorder = Color(0xFFFECDD3)
internal val SaRosePillBg = Color(0xFFFFE4E6)
internal val SaRoseAccent = Color(0xFFBE123C)

internal val SaCreamPillBg = Color(0xFFFEF3C7)
internal val SaCreamAccent = Color(0xFFB45309)

@Composable
fun SuperadminHeroHeader(
    session: PocketBaseSession,
    serverUrl: String,
    schoolsCount: Int,
    profilesCount: Int,
    totalStudents: Int,
    onOpenCodebase: () -> Unit,
    onRefresh: () -> Unit,
    onSignOutClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        SuperadminHeroStart,
                        SuperadminHeroMid,
                        SuperadminHeroEnd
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
            // Top bar: Circular White Codebase button, Dark Translucent Pill, Circular Refresh + Logout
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
                        .clickable(onClick = onOpenCodebase)
                        .testTag("sa_header_codebase_btn")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Filled.Code,
                            contentDescription = "Menu Codebase & Sinkron Database",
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
                        .padding(horizontal = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "SUPERADMIN NASIONAL",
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
                            .clickable(onClick = onRefresh)
                            .testTag("sa_header_refresh_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Muat ulang data",
                                tint = SaMintAccent,
                                modifier = Modifier.size(21.dp)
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
                            .testTag("sa_header_logout_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Keluar akun Superadmin",
                                tint = SuperadminNoticeIconTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Identity row: Circular white-framed crest + Title & live summary
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 22.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.96f),
                    border = BorderStroke(2.dp, Color.White.copy(alpha = 0.7f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(58.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.logo_portal_sekolah),
                            contentDescription = "Logo Portal Sekolah Indonesia",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Pusat Multi-Tenant Indonesia",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$schoolsCount Sekolah • $profilesCount Akun • $totalStudents Siswa",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFECFDF5),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${session.email} • ${serverUrl.removePrefix("https://").removePrefix("http://")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Curved cream sheet overlap matching reference visual style
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = SuperadminSheetCreamBg,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(22.dp)
        ) {}
    }
}

@Composable
fun SuperadminNoticeBanner(
    schoolsCount: Int,
    suspendedCount: Int,
    pendingProposalsCount: Int,
    onOpenProposals: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (badgeLabel, bodyText, isActionable) = when {
        pendingProposalsCount > 0 -> Triple(
            "USULAN SEKOLAH BARU",
            "Terdapat $pendingProposalsCount pendaftaran sekolah baru menunggu persetujuan. Ketuk kartu ini untuk meninjau dan menerbitkan akun Admin Sekolah.",
            true
        )
        suspendedCount > 0 -> Triple(
            "STATUS KONTROL TENANT",
            "$suspendedCount sekolah sedang dalam status disuspend sementara. Login Admin Sekolah, Guru, dan Wali pada sekolah tersebut ditangguhkan sampai diaktifkan kembali.",
            false
        )
        else -> Triple(
            "KONTROL MULTI-TENANT AKTIF",
            "Seluruh $schoolsCount sekolah aktif beroperasi normal. Ketuk 'Akun & Sandi' pada kartu sekolah untuk atur ulang kata sandi Admin atau kirim ulang ke WhatsApp.",
            false
        )
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SuperadminNoticeBg,
        border = BorderStroke(1.dp, SuperadminNoticeBorder.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .then(if (isActionable) Modifier.clickable(onClick = onOpenProposals) else Modifier)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = SuperadminNoticeIconBg,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = if (pendingProposalsCount > 0 || suspendedCount > 0) {
                            Icons.Filled.NotificationsActive
                        } else {
                            Icons.Filled.CheckCircle
                        },
                        contentDescription = null,
                        tint = SuperadminNoticeIconTint,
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
                    color = SuperadminNoticeBadgeBg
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
fun SuperadminSummaryCard(
    totalSchools: Int,
    activeSchools: Int,
    suspendedSchools: Int,
    pendingProposalsCount: Int,
    totalAccounts: Int,
    totalStudents: Int,
    onOpenProposals: () -> Unit,
    onSelectActiveFilter: () -> Unit,
    onSelectSuspendedFilter: () -> Unit,
    onOpenAccounts: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SuperadminCardBorder),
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
                        text = "Ringkasan Jaringan Nasional",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF475569)
                    )
                    Text(
                        text = "$totalSchools Sekolah Terdaftar",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = SuperadminWarmHeadline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$totalAccounts akun terdaftar (Admin, Guru & Wali Murid)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF64748B)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SaCreamPillBg,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenProposals)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Apartment,
                            contentDescription = null,
                            tint = SaCreamAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "$pendingProposalsCount Usulan",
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
                SaPastelStatTile(
                    value = "$activeSchools",
                    label = "Aktif",
                    bgColor = SaMintBg,
                    accentColor = SaMintAccent,
                    onClick = onSelectActiveFilter,
                    modifier = Modifier.weight(1f)
                )
                SaPastelStatTile(
                    value = "$suspendedSchools",
                    label = "Disuspend",
                    bgColor = SaRosePillBg.copy(alpha = 0.72f),
                    accentColor = SaRoseAccent,
                    onClick = onSelectSuspendedFilter,
                    modifier = Modifier.weight(1f)
                )
                SaPastelStatTile(
                    value = "$totalStudents",
                    label = "Total Siswa",
                    bgColor = SaCreamPillBg.copy(alpha = 0.8f),
                    accentColor = SaCreamAccent,
                    onClick = onOpenAccounts,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SaPastelStatTile(
    value: String,
    label: String,
    bgColor: Color,
    accentColor: Color,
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
                color = accentColor,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SuperadminSchoolControlCard(
    school: SchoolTenant,
    adminInfo: ResolvedSchoolAdminInfo,
    teacherCount: Int,
    parentCount: Int,
    hasSessionCredential: Boolean,
    onOpenAccountControl: () -> Unit,
    onToggleSuspendClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (school.active) SuperadminCardBorder else SaRoseBorder
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("sa_school_card_${school.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            // Top school identity + status pill
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (school.active) SaMintBg else SaRoseBg,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Filled.Apartment,
                            contentDescription = null,
                            tint = if (school.active) SaMintAccent else SaRoseAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = school.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Kode: ${school.schoolCode}" +
                            (if (school.npsn.isNotBlank()) " • NPSN ${school.npsn}" else ""),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = SaMintAccent
                    )
                    val location = listOf(school.city, school.province).filter { it.isNotBlank() }.joinToString(", ")
                    if (location.isNotBlank()) {
                        Text(
                            text = location,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (school.active) SaMintPillBg else SaRosePillBg
                ) {
                    Text(
                        text = if (school.active) "AKTIF" else "DISUSPEND",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (school.active) SaMintAccent else SaRoseAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Linked Admin Sekolah & password status summary
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (school.active) Color(0xFFF8FAFC) else SaRoseBg.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Admin: ${adminInfo.displayName}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val pwdBadge = when {
                            hasSessionCredential -> Triple("Sandi Tercatat", SaMintAccent, SaMintPillBg)
                            adminInfo.mustChangePassword == true -> Triple("Sandi Awal", SaCreamAccent, SaCreamPillBg)
                            else -> Triple("Sandi Mandiri", Color(0xFF0369A1), Color(0xFFE0F2FE))
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = pwdBadge.third
                        ) {
                            Text(
                                text = pwdBadge.first,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = pwdBadge.second,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (adminInfo.email.isNotBlank()) {
                        Text(
                            text = "Login: ${adminInfo.email}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = SaMintAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (adminInfo.phone.isNotBlank()) {
                            Text(
                                text = "WA: ${adminInfo.phone}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF475569)
                            )
                        }
                        Text(
                            text = "$teacherCount Guru • $parentCount Wali",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            }

            // Action row: Akun & Sandi | Suspend / Aktifkan | Hapus Permanen
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onOpenAccountControl,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SaMintBg,
                        contentColor = SaMintAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1.15f)
                        .heightIn(min = 48.dp)
                        .testTag("sa_school_creds_btn_${school.id}")
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Akun & Sandi", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                }

                Button(
                    onClick = onToggleSuspendClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (school.active) SaCreamPillBg else SaMintPillBg,
                        contentColor = if (school.active) SaCreamAccent else SaMintAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("sa_school_suspend_btn_${school.id}")
                ) {
                    Icon(
                        imageVector = if (school.active) Icons.Filled.Block else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (school.active) "Suspend" else "Aktifkan",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SaRoseBg,
                    border = BorderStroke(1.dp, SaRoseBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onDeleteClick)
                        .testTag("sa_school_delete_btn_${school.id}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Hapus permanen ${school.name}",
                            tint = SaRoseAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AccountCredentialControlSheet(
    title: String,
    subtitle: String,
    role: PortalRole,
    displayName: String,
    email: String,
    phone: String,
    schoolCode: String,
    mustChangePassword: Boolean?,
    sessionCredential: GeneratedAccountCredential?,
    isBusy: Boolean,
    onResetPassword: (customPassword: String?) -> Unit,
    onSendEmailReset: () -> Unit,
    onCopyCredential: (password: String) -> Unit,
    onSendWhatsApp: (password: String) -> Unit,
    onDismiss: () -> Unit
) {
    var customPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    val trimmed = customPassword.trim()
    val customInvalid = trimmed.isNotEmpty() && trimmed.length < 8

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = title,
        subtitle = subtitle
    ) {
        // Account summary card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFF8FAFC),
            border = BorderStroke(1.dp, SuperadminCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SaCreamPillBg
                    ) {
                        Text(
                            text = role.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = SaCreamAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (email.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Username / Email Login", style = MaterialTheme.typography.labelSmall, color = Color(0xFF64748B))
                            Text(
                                text = email,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.Bold,
                                color = SaMintAccent
                            )
                        }
                        IconButton(onClick = { onCopyCredential(sessionCredential?.password.orEmpty()) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Salin info akun", tint = SaMintAccent)
                        }
                    }
                }

                if (phone.isNotBlank()) {
                    Text(
                        text = "WhatsApp: $phone • Kode Sekolah: $schoolCode",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF475569)
                    )
                }

                val statusLabel = when {
                    mustChangePassword == true -> "Status: Menggunakan sandi awal / sementara (wajib ganti saat login)."
                    mustChangePassword == false -> "Status: Pengguna sudah mengganti kata sandinya secara mandiri."
                    else -> "Status: Siap diatur ulang kata sandinya oleh Superadmin."
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = SuperadminWarmHeadline
                )
            }
        }

        // Session-stored password (when newly approved or just reset in this session)
        if (sessionCredential != null && sessionCredential.password.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SaMintBg,
                border = BorderStroke(1.dp, SaMintAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = "Kata Sandi Terakhir Diterbitkan (Sesi Ini)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = SaMintAccent
                    )
                    Text(
                        text = sessionCredential.password,
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { onCopyCredential(sessionCredential.password) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Salin")
                        }
                        Button(
                            onClick = { onSendWhatsApp(sessionCredential.password) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                            modifier = Modifier
                                .weight(1.2f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kirim ke WA")
                        }
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SuperadminNoticeBg,
                border = BorderStroke(1.dp, SuperadminNoticeBorder.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = SuperadminNoticeIconTint, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Demi keamanan enkripsi database, kata sandi lama tidak disimpan dalam teks terbuka. Jika pengguna lupa sandi, buat atau ketik sandi sementara baru di bawah agar langsung bisa masuk kembali.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF451A03)
                    )
                }
            }
        }

        HorizontalDivider()

        Text(
            text = "Buat / Tetapkan Kata Sandi Baru",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A)
        )

        OutlinedTextField(
            value = customPassword,
            onValueChange = { customPassword = it },
            label = { Text("Sandi Baru Opsional (min. 8 karakter)") },
            placeholder = { Text("Kosongkan = buat otomatis acak sistem") },
            singleLine = true,
            isError = customInvalid,
            supportingText = {
                Text(
                    if (customInvalid) "Kata sandi minimal 8 karakter."
                    else "Kosongkan untuk sandi otomatis, atau ketik sandi khusus."
                )
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (showPassword) "Sembunyikan sandi" else "Lihat sandi"
                    )
                }
            },
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sa_reset_custom_password_input")
        )

        Button(
            onClick = { onResetPassword(trimmed.takeIf { it.isNotEmpty() }) },
            enabled = !isBusy && !customInvalid,
            colors = ButtonDefaults.buttonColors(containerColor = SaMintAccent),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("sa_reset_password_submit_btn")
        ) {
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Memperbarui Sandi...")
            } else {
                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (trimmed.isEmpty()) "Buat Sandi Otomatis Baru" else "Terapkan Sandi Baru Ini")
            }
        }

        if (email.isNotBlank() && !email.endsWith("@portalsekolah.id", ignoreCase = true)) {
            OutlinedButton(
                onClick = onSendEmailReset,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Kirim Tautan Reset ke Email")
            }
        }
    }
}

@Composable
fun ConfirmSuspendSchoolSheet(
    school: SchoolTenant,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (nextActive: Boolean) -> Unit
) {
    val nextActive = !school.active
    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = if (nextActive) "Aktifkan Kembali Sekolah?" else "Suspend Sekolah Ini?",
        subtitle = "${school.name} (${school.schoolCode})"
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (nextActive) SaMintBg else SuperadminNoticeBg,
            border = BorderStroke(1.dp, if (nextActive) SaMintAccent.copy(alpha = 0.35f) else SuperadminNoticeBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (nextActive) {
                    "Sekolah akan diaktifkan kembali. Admin Sekolah, Guru, dan Wali Murid dapat login normal dengan data siswa dan tabungan tetap utuh."
                } else {
                    "Saat disuspend, Admin Sekolah, seluruh Guru, dan Wali Murid pada sekolah ini akan diblokir akses masuknya sementara tanpa menghapus data apa pun."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (nextActive) Color(0xFF064E3B) else Color(0xFF451A03),
                modifier = Modifier.padding(14.dp)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) { Text("Batal") }

            Button(
                onClick = { onConfirm(nextActive) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (nextActive) SaMintAccent else SaCreamAccent
                ),
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 48.dp)
                    .testTag("sa_confirm_suspend_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (nextActive) "Aktifkan Sekolah" else "Ya, Suspend Sekolah")
            }
        }
    }
}

@Composable
fun ConfirmDeleteSchoolSheet(
    school: SchoolTenant,
    teacherCount: Int,
    parentCount: Int,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    var confirmCode by remember(school.id) { mutableStateOf("") }
    val matchesCode = confirmCode.trim().equals(school.schoolCode.trim(), ignoreCase = true)

    PortalModalBottomSheet(
        onDismiss = { if (!isBusy) onDismiss() },
        title = "Hapus Sekolah Permanen?",
        subtitle = "${school.name} • Kode: ${school.schoolCode}"
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SaRoseBg,
            border = BorderStroke(1.dp, SaRoseBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = SaRoseAccent)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Tindakan ini tidak dapat dibatalkan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = SaRoseAccent
                    )
                    Text(
                        text = "Seluruh data kelas, siswa, absensi, nilai, tabungan, pesan, serta akses login Admin Sekolah ($teacherCount guru & $parentCount wali) akan dihapus dan dikunci permanen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF881337)
                    )
                }
            }
        }

        OutlinedTextField(
            value = confirmCode,
            onValueChange = { confirmCode = it.uppercase() },
            label = { Text("Ketik Kode Sekolah untuk Konfirmasi") },
            placeholder = { Text(school.schoolCode) },
            singleLine = true,
            enabled = !isBusy,
            supportingText = { Text("Ketik persis: ${school.schoolCode}") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sa_delete_school_code_input")
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) { Text("Batal") }

            Button(
                onClick = onConfirmDelete,
                enabled = !isBusy && matchesCode,
                colors = ButtonDefaults.buttonColors(containerColor = SaRoseAccent),
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 48.dp)
                    .testTag("sa_confirm_delete_school_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Menghapus...")
                } else {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Hapus Permanen")
                }
            }
        }
    }
}
