package com.example.data.attendance

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.AttendanceRulesConfig
import com.example.data.model.PickupCall
import com.example.data.model.PickupPresetType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object PickupNotificationHelper {
    const val CHANNEL_ID = "pickup_high_priority_channel"
    private const val CHANNEL_NAME = "Panggilan Jemput Sekolah (Prioritas Tinggi)"
    private const val CHANNEL_DESC = "Notifikasi darurat dan pengingat 10 menit sebelum jam pulang anak"
    private const val DAILY_REMINDER_REQ_CODE = 8801

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun ensurePickupChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null && existing.importance >= NotificationManager.IMPORTANCE_HIGH) return

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
            description = CHANNEL_DESC
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 350L, 180L, 350L, 180L, 450L)
            enableLights(true)
            setSound(soundUri, audioAttr)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    fun showHighPriorityPickupNotification(
        context: Context,
        call: PickupCall,
        studentName: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensurePickupChannel(context)

        val preset = PickupPresetType.fromRaw(call.presetType)
        val targetClock = if (call.targetTimeMillis > 0L) {
            SimpleDateFormat("HH:mm", Locale.US).format(Date(call.targetTimeMillis))
        } else {
            ""
        }
        val title = when (preset) {
            PickupPresetType.NOW -> "Waktunya Jemput Sekarang • $studentName"
            PickupPresetType.EARLY_DISMISSAL -> "Pulang Cepat • Jemput $studentName"
            else -> "Jemput ${call.minutesUntilPickup.coerceAtLeast(1)} Menit Lagi • $studentName"
        }
        val locationText = call.pickupLocation.ifBlank { "Gerbang Depan Sekolah" }
        val timeSegment = if (targetClock.isNotBlank()) "pukul $targetClock " else ""
        val noteSegment = call.note.trim().takeIf { it.isNotBlank() }?.let { " • Catatan: $it" }.orEmpty()
        val body = "${call.teacherName.ifBlank { "Wali Kelas" }} (${call.className.ifBlank { "Kelas" }}) " +
            "memanggil penjemputan ${timeSegment}di $locationText$noteSegment"

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("pickup_call_id", call.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            call.id.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.img_menu_jemput_1796874343721)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVibrate(longArrayOf(0L, 350L, 180L, 350L, 180L, 450L))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        runCatching {
            NotificationManagerCompat.from(context)
                .notify(("pickup_${call.id}").hashCode(), builder.build())
        }
    }

    @SuppressLint("MissingPermission")
    fun showPickupCompletedNotification(
        context: Context,
        studentName: String,
        pickerName: String,
        timeLabel: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensurePickupChannel(context)

        val pickerDisplay = pickerName.ifBlank { "Penjemput Terverifikasi" }
        val body = "$studentName telah diserahkan kepada $pickerDisplay ($timeLabel). Terima kasih atas konfirmasi Anda."

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            ("done_$studentName").hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.img_menu_jemput_1796874343721)
            .setContentTitle("Anak Sudah Dijemput • $studentName")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        runCatching {
            NotificationManagerCompat.from(context)
                .notify(("pickup_done_$studentName").hashCode(), builder.build())
        }
    }

    /**
     * Schedules an inexact allow-while-idle reminder 10 minutes before school dismissal.
     * Uses standard setAndAllowWhileIdle (never SCHEDULE_EXACT_ALARM) for Play Policy compliance.
     */
    fun scheduleDailyDismissalReminder(
        context: Context,
        rules: AttendanceRulesConfig,
        schoolName: String,
        childName: String
    ) {
        PickupLocalStore.saveScheduledReminderMeta(context, schoolName, childName, rules)
        if (!rules.autoPickupReminderEnabled) {
            cancelDailyDismissalReminder(context)
            return
        }

        val triggerMillis = computeNextReminderMillis(
            dismissalHour = rules.dismissalHour,
            dismissalMinute = rules.dismissalMinute,
            activeWeekdays = rules.activeWeekdays
        ) ?: return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, PickupAlarmReceiver::class.java).apply {
            putExtra(PickupAlarmReceiver.EXTRA_SCHOOL_NAME, schoolName)
            putExtra(PickupAlarmReceiver.EXTRA_CHILD_NAME, childName)
            putExtra(PickupAlarmReceiver.EXTRA_DISMISSAL_TIME, rules.formattedDismissalTime())
        }
        val pi = PendingIntent.getBroadcast(
            context,
            DAILY_REMINDER_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            }
        }
    }

    fun cancelDailyDismissalReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, PickupAlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            DAILY_REMINDER_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching { alarmManager.cancel(pi) }
    }

    private fun computeNextReminderMillis(
        dismissalHour: Int,
        dismissalMinute: Int,
        activeWeekdays: Set<Int>
    ): Long? {
        val safeDays = activeWeekdays.ifEmpty { setOf(1, 2, 3, 4, 5) }
        val reminderTotalMins = (dismissalHour.coerceIn(9, 17) * 60 + dismissalMinute.coerceIn(0, 59) - 10).coerceAtLeast(0)
        val remHour = reminderTotalMins / 60
        val remMin = reminderTotalMins % 60
        val now = Calendar.getInstance()

        for (dayOffset in 0..7) {
            val candidate = (now.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.HOUR_OF_DAY, remHour)
                set(Calendar.MINUTE, remMin)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val iso = calendarDayToIso(candidate.get(Calendar.DAY_OF_WEEK))
            if (iso in safeDays && candidate.timeInMillis > now.timeInMillis + 15_000L) {
                return candidate.timeInMillis
            }
        }
        return null
    }

    private fun calendarDayToIso(calDay: Int): Int = when (calDay) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        Calendar.SUNDAY -> 7
        else -> 1
    }
}

class PickupAlarmReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent?) {
        val schoolName = intent?.getStringExtra(EXTRA_SCHOOL_NAME).orEmpty().ifBlank { "Sekolah" }
        val childName = intent?.getStringExtra(EXTRA_CHILD_NAME).orEmpty().ifBlank { "Ananda" }
        val dismissalClock = intent?.getStringExtra(EXTRA_DISMISSAL_TIME).orEmpty().ifBlank { "11:30" }

        if (PickupNotificationHelper.hasNotificationPermission(context)) {
            PickupNotificationHelper.ensurePickupChannel(context)
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                8802,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val body = "10 menit lagi jam pulang $schoolName (pukul $dismissalClock). Bersiaplah menjemput $childName."
            val notification = NotificationCompat.Builder(context, PickupNotificationHelper.CHANNEL_ID)
                .setSmallIcon(R.drawable.img_menu_jemput_1796874343721)
                .setContentTitle("Pengingat Jemput 10 Menit Lagi • $childName")
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            runCatching {
                NotificationManagerCompat.from(context).notify(8802, notification)
            }
        }

        // Reschedule for the next active school day if still enabled
        val meta = PickupLocalStore.loadScheduledReminderMeta(context)
        if (meta != null && meta.optBoolean("enabled", false)) {
            val arr = meta.optJSONArray("activeWeekdays")
            val days = if (arr != null && arr.length() > 0) {
                buildSet {
                    for (i in 0 until arr.length()) {
                        val d = arr.optInt(i, -1)
                        if (d in 1..7) add(d)
                    }
                }.ifEmpty { setOf(1, 2, 3, 4, 5) }
            } else {
                setOf(1, 2, 3, 4, 5)
            }
            val rules = AttendanceRulesConfig(
                dismissalHour = meta.optInt("dismissalHour", 11),
                dismissalMinute = meta.optInt("dismissalMinute", 30),
                activeWeekdays = days,
                autoPickupReminderEnabled = true
            )
            PickupNotificationHelper.scheduleDailyDismissalReminder(
                context = context,
                rules = rules,
                schoolName = meta.optString("schoolName", schoolName),
                childName = meta.optString("childName", childName)
            )
        }
    }

    companion object {
        const val EXTRA_SCHOOL_NAME = "extra_school_name"
        const val EXTRA_CHILD_NAME = "extra_child_name"
        const val EXTRA_DISMISSAL_TIME = "extra_dismissal_time"
    }
}
