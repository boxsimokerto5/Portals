package com.example.notifications

import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.data.attendance.PickupNotificationHelper
import com.example.data.model.PickupCall
import com.example.data.model.PickupPresetType
import com.example.data.pocketbase.PocketBaseClient
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class PortalFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM token refreshed")
        FcmTokenCoordinator.saveTokenFromService(applicationContext, token)
        serviceScope.launch {
            val pbClient = PocketBaseClient(applicationContext)
            if (pbClient.session.value != null) {
                pbClient.syncDeviceFcmToken(token)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        PortalNotificationHelper.ensureAllChannels(applicationContext)

        val data = message.data
        val type = data["type"].orEmpty().trim().uppercase()
        val fallbackTitle = message.notification?.title.orEmpty().ifBlank { "Portal Sekolah" }
        val fallbackBody = message.notification?.body.orEmpty()

        when (type) {
            "PICKUP_CALL" -> {
                val studentName = data["studentName"].orEmpty().ifBlank { "Ananda" }
                val call = PickupCall(
                    id = data["callId"].orEmpty().ifBlank { "fcm_${System.currentTimeMillis()}" },
                    schoolId = data["schoolId"].orEmpty(),
                    schoolCode = data["schoolCode"].orEmpty(),
                    className = data["className"].orEmpty().ifBlank { "Kelas" },
                    teacherName = data["teacherName"].orEmpty().ifBlank { "Wali Kelas" },
                    targetStudentId = data["studentId"].orEmpty().ifBlank { "all_class" },
                    targetStudentName = studentName,
                    presetType = data["presetType"].orEmpty().ifBlank { PickupPresetType.TEN_MINUTES.name },
                    minutesUntilPickup = data["minutesUntilPickup"]?.toIntOrNull() ?: 10,
                    targetTimeMillis = data["targetTimeMillis"]?.toLongOrNull() ?: 0L,
                    pickupLocation = data["pickupLocation"].orEmpty().ifBlank { "Gerbang Depan Sekolah" },
                    note = data["note"].orEmpty(),
                    isActive = true
                )
                PickupNotificationHelper.showHighPriorityPickupNotification(
                    context = applicationContext,
                    call = call,
                    studentName = studentName
                )
            }

            "PICKUP_COMPLETED" -> {
                PickupNotificationHelper.showPickupCompletedNotification(
                    context = applicationContext,
                    studentName = data["studentName"].orEmpty().ifBlank { "Ananda" },
                    pickerName = data["pickerName"].orEmpty().ifBlank { "Penjemput Terverifikasi" },
                    timeLabel = data["timeLabel"].orEmpty().ifBlank { "baru saja" }
                )
            }

            "CHAT" -> {
                val threadId = data["threadId"].orEmpty()
                val title = data["title"].orEmpty().ifBlank { fallbackTitle }
                val body = data["body"].orEmpty().ifBlank { fallbackBody }
                PortalNotificationHelper.showHighPriorityAlert(
                    context = applicationContext,
                    notificationKey = "fcm_chat_${threadId.ifBlank { System.currentTimeMillis().toString() }}",
                    title = title,
                    body = body.ifBlank { "Ada pesan chat baru di Portal Sekolah." },
                    channelId = PortalNotificationHelper.CHAT_CHANNEL_ID,
                    targetRoute = if (threadId.isNotBlank()) "chat_room/$threadId" else "chat",
                    threadId = threadId.ifBlank { null },
                    category = NotificationCompat.CATEGORY_MESSAGE
                )
            }

            else -> {
                val title = data["title"].orEmpty().ifBlank { fallbackTitle }
                val body = data["body"].orEmpty().ifBlank { fallbackBody }
                if (title.isNotBlank() || body.isNotBlank()) {
                    val targetRoute = data["targetRoute"]?.takeIf { it.isNotBlank() } ?: when (type) {
                        "LEAVE_REQUEST", "PICKUP_RESPONSE" -> "academics_attendance"
                        "BILLING_VERIFY" -> "billing"
                        "LIAISON" -> "liaison"
                        "CALENDAR" -> "calendar"
                        else -> "dashboard"
                    }
                    PortalNotificationHelper.showHighPriorityAlert(
                        context = applicationContext,
                        notificationKey = data["eventId"].orEmpty().ifBlank { "fcm_${type}_${System.currentTimeMillis()}" },
                        title = title,
                        body = body.ifBlank { "Buka Portal Sekolah untuk melihat detail terbaru." },
                        channelId = PortalNotificationHelper.URGENT_CHANNEL_ID,
                        targetRoute = targetRoute,
                        category = NotificationCompat.CATEGORY_EVENT
                    )
                }
            }
        }

        _incomingPushEvents.tryEmit(type.ifBlank { "GENERAL" })
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PortalFcmService"
        private val _incomingPushEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
        val incomingPushEvents: SharedFlow<String> = _incomingPushEvents.asSharedFlow()
    }
}
