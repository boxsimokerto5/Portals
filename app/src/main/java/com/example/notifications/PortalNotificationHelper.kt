package com.example.notifications

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.attendance.PickupNotificationHelper

object PortalNotificationHelper {
    const val URGENT_CHANNEL_ID = "portal_urgent_alerts_channel"
    private const val URGENT_CHANNEL_NAME = "Notifikasi Penting Sekolah (Prioritas Tinggi)"
    private const val URGENT_CHANNEL_DESC =
        "Peringatan instan untuk izin siswa, respon jemputan, verifikasi pembayaran, dan pengumuman darurat"

    const val CHAT_CHANNEL_ID = "portal_chat_high_channel"
    private const val CHAT_CHANNEL_NAME = "Pesan Chat Wali & Guru"
    private const val CHAT_CHANNEL_DESC = "Notifikasi pesan masuk antara wali murid dan wali kelas"

    const val EXTRA_NOTIF_ROUTE = "extra_notif_route"
    const val EXTRA_NOTIF_THREAD_ID = "extra_notif_thread_id"
    const val EXTRA_NOTIF_PICKUP_CALL_ID = "extra_notif_pickup_call_id"

    private const val DEDUP_PREFS = "portal_notif_dedup_prefs"
    private const val KEY_SEEN_KEYS = "seen_keys"

    fun ensureAllChannels(context: Context) {
        PickupNotificationHelper.ensurePickupChannel(context)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val urgentExisting = manager.getNotificationChannel(URGENT_CHANNEL_ID)
        if (urgentExisting == null || urgentExisting.importance < NotificationManager.IMPORTANCE_HIGH) {
            val channel = NotificationChannel(
                URGENT_CHANNEL_ID,
                URGENT_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = URGENT_CHANNEL_DESC
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 300L, 140L, 300L)
                enableLights(true)
                setSound(soundUri, audioAttr)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }

        val chatExisting = manager.getNotificationChannel(CHAT_CHANNEL_ID)
        if (chatExisting == null || chatExisting.importance < NotificationManager.IMPORTANCE_HIGH) {
            val channel = NotificationChannel(
                CHAT_CHANNEL_ID,
                CHAT_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHAT_CHANNEL_DESC
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 220L, 120L, 220L)
                enableLights(true)
                setSound(soundUri, audioAttr)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }

    @SuppressLint("MissingPermission")
    fun showHighPriorityAlert(
        context: Context,
        notificationKey: String,
        title: String,
        body: String,
        channelId: String = URGENT_CHANNEL_ID,
        targetRoute: String? = null,
        threadId: String? = null,
        pickupCallId: String? = null,
        category: String = NotificationCompat.CATEGORY_MESSAGE,
        smallIconRes: Int = R.drawable.img_menu_jemput_1796874343721
    ) {
        if (!PickupNotificationHelper.hasNotificationPermission(context)) return
        ensureAllChannels(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!targetRoute.isNullOrBlank()) putExtra(EXTRA_NOTIF_ROUTE, targetRoute)
            if (!threadId.isNullOrBlank()) putExtra(EXTRA_NOTIF_THREAD_ID, threadId)
            if (!pickupCallId.isNullOrBlank()) putExtra(EXTRA_NOTIF_PICKUP_CALL_ID, pickupCallId)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationKey.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(smallIconRes)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(category)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVibrate(longArrayOf(0L, 300L, 140L, 300L))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationKey.hashCode(), notification)
        }
    }

    fun showHighPriorityAlertOnce(
        context: Context,
        dedupKey: String,
        title: String,
        body: String,
        channelId: String = URGENT_CHANNEL_ID,
        targetRoute: String? = null,
        threadId: String? = null,
        pickupCallId: String? = null,
        category: String = NotificationCompat.CATEGORY_EVENT
    ): Boolean {
        val prefs = context.getSharedPreferences(DEDUP_PREFS, Context.MODE_PRIVATE)
        val seen = prefs.getStringSet(KEY_SEEN_KEYS, emptySet()).orEmpty()
        if (dedupKey in seen) return false

        showHighPriorityAlert(
            context = context,
            notificationKey = dedupKey,
            title = title,
            body = body,
            channelId = channelId,
            targetRoute = targetRoute,
            threadId = threadId,
            pickupCallId = pickupCallId,
            category = category
        )

        val trimmed = (seen.toList().takeLast(149) + dedupKey).toSet()
        prefs.edit().putStringSet(KEY_SEEN_KEYS, trimmed).apply()
        return true
    }

    fun seedSeenKeys(context: Context, keys: Collection<String>) {
        if (keys.isEmpty()) return
        val prefs = context.getSharedPreferences(DEDUP_PREFS, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_SEEN_KEYS, emptySet()).orEmpty()
        val merged = (current.toList() + keys).distinct().takeLast(200).toSet()
        prefs.edit().putStringSet(KEY_SEEN_KEYS, merged).apply()
    }
}
