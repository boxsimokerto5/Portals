package com.example.notifications

import android.content.Context
import com.example.data.model.AttendanceLeaveRequest
import com.example.data.model.BillingPayment
import com.example.data.model.BillingPaymentStatus
import com.example.data.model.CalendarNote
import com.example.data.model.ChatThread
import com.example.data.model.LeaveRequestStatus
import com.example.data.model.LiaisonNote
import com.example.data.model.PickupResponse
import com.example.data.model.PickupResponseStatus
import com.example.data.model.SchoolInfoBanner
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TeacherNotificationCategory(val label: String) {
    ALL("Semua"),
    URGENT("Prioritas Tinggi"),
    COMMUNICATION("Komunikasi"),
    INFO("Info & Agenda")
}

enum class TeacherNotificationAction {
    OPEN_CHAT_THREAD,
    OPEN_CHAT_LIST,
    OPEN_ATTENDANCE_LEAVE,
    OPEN_ATTENDANCE_PICKUP,
    OPEN_BILLING,
    OPEN_LIAISON,
    OPEN_CALENDAR,
    OPEN_NEWS_GALLERY
}

data class TeacherNotificationItem(
    val id: String,
    val category: TeacherNotificationCategory,
    val title: String,
    val message: String,
    val timeLabel: String,
    val timestampMillis: Long,
    val isHighPriority: Boolean,
    val isRead: Boolean,
    val action: TeacherNotificationAction,
    val threadId: String? = null
)

object TeacherNotificationPrefs {
    private const val PREFS_NAME = "teacher_notif_center_prefs"
    private const val KEY_PREFIX = "read_ids_"

    fun loadReadIds(context: Context, userKey: String): Set<String> {
        val safeKey = KEY_PREFIX + userKey.ifBlank { "local_preview" }
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(safeKey, emptySet())
            .orEmpty()
    }

    fun markRead(context: Context, userKey: String, ids: Collection<String>): Set<String> {
        val safeKey = KEY_PREFIX + userKey.ifBlank { "local_preview" }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(safeKey, emptySet()).orEmpty()
        val updated = (current.toList() + ids).distinct().takeLast(250).toSet()
        prefs.edit().putStringSet(safeKey, updated).apply()
        return updated
    }
}

fun buildTeacherNotificationItems(
    chatThreads: List<ChatThread>,
    leaveRequests: List<AttendanceLeaveRequest>,
    billingPayments: List<BillingPayment>,
    pickupResponses: List<PickupResponse>,
    liaisonNotes: List<LiaisonNote>,
    calendarNotes: List<CalendarNote>,
    infoBanners: List<SchoolInfoBanner>,
    todayDateKey: String,
    readIds: Set<String>
): List<TeacherNotificationItem> {
    val items = mutableListOf<TeacherNotificationItem>()

    // 1. Active Parent Pickup Responses (Arrived / Delayed / OTW)
    pickupResponses.forEach { resp ->
        val status = PickupResponseStatus.fromRaw(resp.status)
        if (status != PickupResponseStatus.PICKED_UP) {
            val id = "pickup_${resp.id}_${resp.status}"
            val isUrgent = status == PickupResponseStatus.ARRIVED_GATE || status == PickupResponseStatus.DELAYED
            val picker = resp.pickerName.ifBlank { resp.parentName.ifBlank { "Wali Murid" } }
            val title = when (status) {
                PickupResponseStatus.ARRIVED_GATE -> "Penjemput di Gerbang • ${resp.studentName}"
                PickupResponseStatus.DELAYED -> "Penjemput Terlambat • ${resp.studentName}"
                else -> "Penjemput OTW • ${resp.studentName}"
            }
            val detail = buildString {
                append("$picker (${status.label})")
                if (status == PickupResponseStatus.OTW && resp.etaMinutes > 0) {
                    append(" • Estimasi ${resp.etaMinutes} menit")
                }
                if (resp.note.isNotBlank()) {
                    append(" • ${resp.note}")
                }
            }
            val ts = resp.createdAt ?: System.currentTimeMillis()
            items += TeacherNotificationItem(
                id = id,
                category = TeacherNotificationCategory.URGENT,
                title = title,
                message = detail,
                timeLabel = formatNotifTime(resp.createdAt),
                timestampMillis = ts,
                isHighPriority = isUrgent,
                isRead = id in readIds,
                action = TeacherNotificationAction.OPEN_ATTENDANCE_PICKUP
            )
        }
    }

    // 2. Pending Leave Requests (Izin / Sakit)
    leaveRequests.filter { it.status == LeaveRequestStatus.PENDING }.forEach { req ->
        val id = "leave_${req.id}_${req.status.name}"
        val parentLabel = req.parentName.ifBlank { "Wali Murid" }
        val reasonText = req.reason.ifBlank { "Menunggu persetujuan guru." }
        items += TeacherNotificationItem(
            id = id,
            category = TeacherNotificationCategory.URGENT,
            title = "Pengajuan ${req.requestedStatus.label} • ${req.studentName}",
            message = "Dari $parentLabel (${req.dateKey}) • $reasonText",
            timeLabel = formatNotifTime(req.createdAt),
            timestampMillis = req.createdAt ?: System.currentTimeMillis(),
            isHighPriority = true,
            isRead = id in readIds,
            action = TeacherNotificationAction.OPEN_ATTENDANCE_LEAVE
        )
    }

    // 3. Pending Billing Payment Verifications
    billingPayments.filter { BillingPaymentStatus.fromRaw(it.status) == BillingPaymentStatus.PENDING }
        .forEach { pay ->
            val id = "billing_pay_${pay.id}_${pay.status}"
            val payer = pay.payerName.ifBlank { "Wali Murid" }
            items += TeacherNotificationItem(
                id = id,
                category = TeacherNotificationCategory.URGENT,
                title = "Verifikasi Pembayaran • ${pay.studentName}",
                message = "$payer mengirim bukti ${formatRupiahCompact(pay.amount)} (menunggu verifikasi).",
                timeLabel = pay.paidAtKey.ifBlank { formatNotifTime(pay.createdAt) },
                timestampMillis = pay.createdAt ?: System.currentTimeMillis(),
                isHighPriority = true,
                isRead = id in readIds,
                action = TeacherNotificationAction.OPEN_BILLING
            )
        }

    // 4. Unread Parent Chat Threads
    chatThreads.filter { it.unreadCount > 0 }.forEach { thread ->
        val id = "chat_${thread.id}_${thread.unreadCount}_${thread.updatedAt ?: 0L}"
        val parent = thread.parentName.ifBlank { "Wali Murid" }
        val preview = thread.lastMessage.ifBlank { "Mengirim pesan baru." }
        items += TeacherNotificationItem(
            id = id,
            category = TeacherNotificationCategory.COMMUNICATION,
            title = "${thread.unreadCount} Chat Baru • ${thread.studentName}",
            message = "$parent: $preview",
            timeLabel = formatNotifTime(thread.updatedAt),
            timestampMillis = thread.updatedAt ?: System.currentTimeMillis(),
            isHighPriority = true,
            isRead = id in readIds,
            action = TeacherNotificationAction.OPEN_CHAT_THREAD,
            threadId = thread.id
        )
    }

    // 5. Liaison Replies & Unacknowledged Notes
    liaisonNotes.filter { it.replyCount > 0 }.take(5).forEach { note ->
        val id = "liaison_reply_${note.id}_${note.replyCount}"
        val author = note.lastReplyAuthor.ifBlank { "Wali Murid" }
        val preview = note.lastReplyPreview.ifBlank { "Membalas catatan '${note.title}'." }
        items += TeacherNotificationItem(
            id = id,
            category = TeacherNotificationCategory.COMMUNICATION,
            title = "Balasan Penghubung • ${note.studentName}",
            message = "$author: $preview",
            timeLabel = formatNotifTime(note.updatedAt ?: note.createdAt),
            timestampMillis = note.updatedAt ?: note.createdAt ?: 0L,
            isHighPriority = false,
            isRead = id in readIds,
            action = TeacherNotificationAction.OPEN_LIAISON
        )
    }

    val pendingLiaison = liaisonNotes.filter { !it.parentAck }
    if (pendingLiaison.isNotEmpty()) {
        val newestTs = pendingLiaison.maxOfOrNull { it.updatedAt ?: it.createdAt ?: 0L } ?: 0L
        val id = "liaison_pending_${pendingLiaison.size}_${newestTs}"
        items += TeacherNotificationItem(
            id = id,
            category = TeacherNotificationCategory.COMMUNICATION,
            title = "${pendingLiaison.size} Catatan Penghubung Belum Dikonfirmasi",
            message = "Ketuk untuk memantau status baca & konfirmasi wali murid.",
            timeLabel = if (newestTs > 0L) formatNotifTime(newestTs) else "Hari ini",
            timestampMillis = newestTs,
            isHighPriority = false,
            isRead = id in readIds,
            action = TeacherNotificationAction.OPEN_LIAISON
        )
    }

    // 6. Today's Calendar Reminders
    calendarNotes.filter { it.dateKey == todayDateKey && !it.done }.forEach { cal ->
        val id = "cal_${cal.id}_${cal.dateKey}"
        items += TeacherNotificationItem(
            id = id,
            category = TeacherNotificationCategory.INFO,
            title = "Agenda Hari Ini • ${cal.title}",
            message = cal.description?.takeIf { it.isNotBlank() } ?: "Jadwal kelas (${cal.category}) hari ini.",
            timeLabel = cal.dateKey,
            timestampMillis = cal.updatedAt ?: cal.createdAt ?: 0L,
            isHighPriority = false,
            isRead = id in readIds,
            action = TeacherNotificationAction.OPEN_CALENDAR
        )
    }

    // 7. Active School Banners / Announcements
    infoBanners.filter { it.isActive }.take(3).forEach { banner ->
        val id = "banner_${banner.id}_${banner.title}"
        items += TeacherNotificationItem(
            id = id,
            category = TeacherNotificationCategory.INFO,
            title = "${banner.badge.ifBlank { "PENGUMUMAN" }} • ${banner.title}",
            message = banner.subtitle.ifBlank { banner.dateLabel.ifBlank { "Info resmi sekolah" } },
            timeLabel = banner.dateLabel.ifBlank { "Aktif" },
            timestampMillis = 0L,
            isHighPriority = false,
            isRead = id in readIds,
            action = TeacherNotificationAction.OPEN_NEWS_GALLERY
        )
    }

    return items.sortedWith(
        compareBy<TeacherNotificationItem> { it.isRead }
            .thenByDescending { it.isHighPriority }
            .thenByDescending { it.timestampMillis }
    )
}

private fun formatNotifTime(millis: Long?): String {
    if (millis == null || millis <= 0L) return "Baru saja"
    return runCatching {
        SimpleDateFormat("d MMM, HH:mm", Locale.forLanguageTag("id-ID")).format(Date(millis))
    }.getOrDefault("Baru saja")
}

private fun formatRupiahCompact(amount: Long): String {
    val fmt = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID")).apply {
        maximumFractionDigits = 0
    }
    return fmt.format(amount)
}
