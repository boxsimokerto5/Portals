package com.example

import com.example.data.model.AttendanceLeaveRequest
import com.example.data.model.AttendanceStatus
import com.example.data.model.BillingPayment
import com.example.data.model.BillingPaymentStatus
import com.example.data.model.CalendarNote
import com.example.data.model.ChatThread
import com.example.data.model.LeaveRequestStatus
import com.example.data.model.LiaisonNote
import com.example.data.model.PickupResponse
import com.example.data.model.PickupResponseStatus
import com.example.data.model.SchoolInfoBanner
import com.example.notifications.TeacherNotificationAction
import com.example.notifications.TeacherNotificationCategory
import com.example.notifications.buildTeacherNotificationItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeacherNotificationTest {

    @Test
    fun `buildTeacherNotificationItems prioritizes unread urgent items first and tracks read state`() {
        val threads = listOf(
            ChatThread(
                id = "t1",
                studentName = "Budi Santoso",
                parentName = "Ibu Budi",
                lastMessage = "Mohon izin terlambat 10 menit",
                unreadCount = 2,
                updatedAt = 2_000L
            ),
            ChatThread(
                id = "t2",
                studentName = "Siti Aminah",
                parentName = "Bapak Siti",
                lastMessage = "Sudah terbaca",
                unreadCount = 0,
                updatedAt = 3_000L
            )
        )
        val leaves = listOf(
            AttendanceLeaveRequest(
                id = "l1",
                studentName = "Ani Lestari",
                parentName = "Ibu Ani",
                dateKey = "2026-12-10",
                requestedStatus = AttendanceStatus.SAKIT,
                reason = "Demam",
                status = LeaveRequestStatus.PENDING,
                createdAt = 5_000L
            ),
            AttendanceLeaveRequest(
                id = "l2",
                studentName = "Rudi",
                status = LeaveRequestStatus.APPROVED,
                createdAt = 6_000L
            )
        )
        val payments = listOf(
            BillingPayment(
                id = "p1",
                studentName = "Budi Santoso",
                amount = 150_000L,
                status = BillingPaymentStatus.PENDING.name,
                payerName = "Ibu Budi",
                createdAt = 4_000L
            )
        )
        val pickupResponses = listOf(
            PickupResponse(
                id = "pr1",
                studentName = "Citra",
                pickerName = "Ayah Citra",
                status = PickupResponseStatus.ARRIVED_GATE.name,
                createdAt = 7_000L
            ),
            PickupResponse(
                id = "pr2",
                studentName = "Doni",
                status = PickupResponseStatus.PICKED_UP.name,
                createdAt = 8_000L
            )
        )
        val calendar = listOf(
            CalendarNote(
                id = "c1",
                dateKey = "2026-12-10",
                title = "Ulangan Matematika",
                done = false,
                createdAt = 1_000L
            )
        )
        val banners = listOf(
            SchoolInfoBanner(
                id = "b1",
                badge = "INFO",
                title = "Libur Semester",
                isActive = true
            )
        )
        val liaison = listOf(
            LiaisonNote(
                id = "ln1",
                studentName = "Budi Santoso",
                title = "Bawa Penggaris",
                parentAck = false,
                replyCount = 1,
                lastReplyAuthor = "Ibu Budi",
                lastReplyPreview = "Baik bu guru",
                updatedAt = 1_500L
            )
        )

        val readIds = setOf("leave_l1_PENDING")
        val items = buildTeacherNotificationItems(
            chatThreads = threads,
            leaveRequests = leaves,
            billingPayments = payments,
            pickupResponses = pickupResponses,
            liaisonNotes = liaison,
            calendarNotes = calendar,
            infoBanners = banners,
            todayDateKey = "2026-12-10",
            readIds = readIds
        )

        // Picked up & approved leave & zero-unread chat must not appear
        assertFalse(items.any { it.title.contains("Doni") })
        assertFalse(items.any { it.title.contains("Rudi") })
        assertFalse(items.any { it.title.contains("Siti Aminah") })

        // First unread item should be the newest unread high-priority pickup arrival
        val first = items.first()
        assertEquals(TeacherNotificationAction.OPEN_ATTENDANCE_PICKUP, first.action)
        assertEquals(TeacherNotificationCategory.URGENT, first.category)
        assertTrue(first.isHighPriority)
        assertFalse(first.isRead)

        // Chat item should preserve threadId deep link
        val chatItem = items.first { it.action == TeacherNotificationAction.OPEN_CHAT_THREAD }
        assertEquals("t1", chatItem.threadId)

        // Read leave item should be sorted after unread items
        val readLeaveItem = items.first { it.id == "leave_l1_PENDING" }
        assertTrue(readLeaveItem.isRead)
        assertEquals(items.last().id, readLeaveItem.id)
    }
}
