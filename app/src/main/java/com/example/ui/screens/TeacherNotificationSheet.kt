package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.attendance.PickupNotificationHelper
import com.example.notifications.FcmAvailabilityStatus
import com.example.notifications.FcmDiagnostics
import com.example.notifications.PortalNotificationHelper
import com.example.notifications.TeacherNotificationAction
import com.example.notifications.TeacherNotificationCategory
import com.example.notifications.TeacherNotificationItem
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
fun TeacherNotificationSheet(
    items: List<TeacherNotificationItem>,
    fcmDiagnostics: FcmDiagnostics,
    onDismiss: () -> Unit,
    onItemClick: (TeacherNotificationItem) -> Unit,
    onMarkAllRead: () -> Unit,
    onRefreshFcm: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf(TeacherNotificationCategory.ALL) }
    var hasNotifPermission by remember {
        mutableStateOf(PickupNotificationHelper.hasNotificationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            PortalNotificationHelper.ensureAllChannels(context)
            onRefreshFcm()
            onFeedback("Izin notifikasi prioritas tinggi diaktifkan.")
        } else {
            onFeedback("Izin notifikasi ditolak. Aktifkan di Pengaturan perangkat untuk menerima peringatan instan.")
        }
    }

    val unreadCount = remember(items) { items.count { !it.isRead } }
    val filteredItems = remember(items, selectedCategory) {
        if (selectedCategory == TeacherNotificationCategory.ALL) items
        else items.filter { it.category == selectedCategory }
    }

    PortalModalBottomSheet(
        onDismiss = onDismiss,
        title = "Pusat Notifikasi Guru",
        subtitle = if (unreadCount > 0) {
            "$unreadCount pemberitahuan butuh perhatian • Prioritas tinggi aktif"
        } else {
            "Semua pemberitahuan kelas sudah ditinjau"
        }
    ) {
        // 1. High-Priority Push & Permission Status Card
        val fcmReady = fcmDiagnostics.status == FcmAvailabilityStatus.ACTIVE_SYNCED ||
            fcmDiagnostics.status == FcmAvailabilityStatus.ACTIVE_LOCAL_ONLY
        val cardGradient = if (hasNotifPermission && fcmReady) {
            listOf(Color(0xFFECFDF5), Color(0xFFF0FDFA))
        } else {
            listOf(Color(0xFFFFFBEB), Color(0xFFFEF3C7))
        }
        Card(
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(
                1.dp,
                if (hasNotifPermission && fcmReady) Color(0xFFA7F3D0) else Color(0xFFFDE68A)
            ),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(cardGradient))
                    .padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (hasNotifPermission) StatusHadirBg else StatusIzinBg,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (hasNotifPermission) {
                                    Icons.Filled.NotificationsActive
                                } else {
                                    Icons.Filled.NotificationsOff
                                },
                                contentDescription = null,
                                tint = if (hasNotifPermission) StatusHadir else StatusIzin,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasNotifPermission) {
                                "Saluran Notifikasi Prioritas Tinggi Aktif"
                            } else {
                                "Izin Notifikasi Belum Aktif"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = fcmDiagnostics.status.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF475569)
                        )
                    }
                    IconButton(
                        onClick = onRefreshFcm,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("refresh_fcm_status_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Perbarui status FCM",
                            tint = Color(0xFF047857)
                        )
                    }
                }

                if (!fcmDiagnostics.token.isNullOrBlank()) {
                    val masked = if (fcmDiagnostics.token.length > 22) {
                        "${fcmDiagnostics.token.take(12)}...${fcmDiagnostics.token.takeLast(8)}"
                    } else {
                        fcmDiagnostics.token
                    }
                    Text(
                        text = "Token FCM: $masked",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = Color(0xFF065F46)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB45309)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("request_notif_permission_button")
                        ) {
                            Text("Aktifkan Izin", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                PortalNotificationHelper.showHighPriorityAlert(
                                    context = context,
                                    notificationKey = "teacher_test_${System.currentTimeMillis()}",
                                    title = "Uji Notifikasi Prioritas Tinggi",
                                    body = "Notifikasi Portal Sekolah siap berbunyi dan muncul di layar kunci untuk kabar penting kelas.",
                                    channelId = PortalNotificationHelper.URGENT_CHANNEL_ID,
                                    targetRoute = "dashboard"
                                )
                                onFeedback("Notifikasi uji prioritas tinggi dikirim.")
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("test_high_priority_notification_button")
                    ) {
                        Text("Uji Notifikasi", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // 2. Category Filter Chips + Mark All Read
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
            ) {
                TeacherNotificationCategory.entries.forEach { category ->
                    val count = if (category == TeacherNotificationCategory.ALL) {
                        items.count { !it.isRead }
                    } else {
                        items.count { it.category == category && !it.isRead }
                    }
                    val label = if (count > 0) "${category.label} ($count)" else category.label
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFFEF3C7),
                            selectedLabelColor = Color(0xFF78350F)
                        )
                    )
                }
            }
        }

        if (unreadCount > 0) {
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = onMarkAllRead,
                    modifier = Modifier.testTag("mark_all_notifications_read_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DoneAll,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tandai semua dibaca")
                }
            }
        }

        HorizontalDivider(color = Color(0xFFE2E8F0))

        // 3. Notification Items List
        if (filteredItems.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = StatusHadir,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = "Belum ada notifikasi di kategori ini",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Kabar izin siswa, respon jemputan, chat wali murid, dan verifikasi pembayaran akan tampil di sini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                filteredItems.forEach { item ->
                    TeacherNotificationCard(
                        item = item,
                        onClick = { onItemClick(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TeacherNotificationCard(
    item: TeacherNotificationItem,
    onClick: () -> Unit
) {
    val icon = when (item.action) {
        TeacherNotificationAction.OPEN_CHAT_THREAD,
        TeacherNotificationAction.OPEN_CHAT_LIST -> Icons.AutoMirrored.Filled.Chat
        TeacherNotificationAction.OPEN_ATTENDANCE_PICKUP -> Icons.Filled.DirectionsCar
        TeacherNotificationAction.OPEN_ATTENDANCE_LEAVE -> Icons.Filled.EventNote
        TeacherNotificationAction.OPEN_BILLING -> Icons.Filled.AccountBalanceWallet
        TeacherNotificationAction.OPEN_LIAISON -> Icons.AutoMirrored.Filled.MenuBook
        TeacherNotificationAction.OPEN_CALENDAR -> Icons.Filled.CalendarToday
        TeacherNotificationAction.OPEN_NEWS_GALLERY -> Icons.Filled.Campaign
    }

    val (iconTint, iconBg) = when {
        item.isHighPriority && item.category == TeacherNotificationCategory.URGENT ->
            StatusAlpha to StatusAlphaBg
        item.category == TeacherNotificationCategory.COMMUNICATION ->
            Color(0xFF047857) to Color(0xFFD1FAE5)
        else ->
            Color(0xFFB45309) to Color(0xFFFEF3C7)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (!item.isRead) Color.White else Color(0xFFF8FAFC),
        border = BorderStroke(
            width = if (!item.isRead && item.isHighPriority) 1.3.dp else 1.dp,
            color = when {
                !item.isRead && item.isHighPriority -> Color(0xFFFCA5A5)
                !item.isRead -> Color(0xFFA7F3D0)
                else -> Color(0xFFE2E8F0)
            }
        ),
        shadowElevation = if (!item.isRead) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("teacher_notif_item_${item.id}")
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Box {
                Surface(
                    shape = CircleShape,
                    color = iconBg,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (!item.isRead) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(if (item.isHighPriority) StatusAlpha else Color(0xFF047857))
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (!item.isRead) FontWeight.Bold else FontWeight.SemiBold,
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.isHighPriority && !item.isRead) {
                        StatusPill(
                            text = "PENTING",
                            textColor = Color.White,
                            backgroundColor = StatusAlpha
                        )
                    }
                }

                Text(
                    text = item.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF475569),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (item.isHighPriority) {
                        Icon(
                            imageVector = Icons.Filled.PriorityHigh,
                            contentDescription = null,
                            tint = StatusAlpha,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = item.timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF64748B)
                    )
                }
            }
        }
    }
}
