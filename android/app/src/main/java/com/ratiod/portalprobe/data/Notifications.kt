package com.ratiod.portalprobe.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ratiod.portalprobe.MainActivity
import com.ratiod.portalprobe.R
import com.ratiod.portalprobe.logic.AcademicCalendar
import com.ratiod.portalprobe.logic.CustomClasses
import com.ratiod.portalprobe.logic.parseTimeValues
import com.ratiod.portalprobe.logic.today
import kotlinx.serialization.json.JsonElement
import java.time.ZoneId

/** Port of utils/shared/notifs.ts on top of AlarmManager + NotificationManager. */
object Notifications {
    private const val PREF_KEY = "ratio_notifs_enabled"
    private const val CHANNEL_ID = "class-reminders"
    private const val BASE = 710000
    private const val LIMIT = 740000
    private const val HORIZON_DAYS = 7L
    private const val SCHEDULED_KEY = "ratio_scheduled_reminders"
    const val EXTRA_ID = "id"
    const val EXTRA_TITLE = "title"
    const val EXTRA_BODY = "body"

    private lateinit var app: Context

    fun init(context: Context) {
        app = context.applicationContext
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL_ID, "Class reminders", NotificationManager.IMPORTANCE_HIGH)
            ch.description = "Reminders before scheduled classes"
            app.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    fun hasPermission(): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun getPreference(): Boolean = Storage.get(PREF_KEY) == "true"

    fun setPreference(enabled: Boolean) {
        Storage.set(PREF_KEY, if (enabled) "true" else "false")
        Storage.emit("ratio_notifications_changed")
    }

    fun canScheduleExact(): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        return app.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    fun exactAlarmSettingsIntent(): Intent? =
        if (Build.VERSION.SDK_INT >= 31) Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:${app.packageName}")) else null

    private fun pending(id: Int, title: String? = null, body: String? = null, create: Boolean = true): PendingIntent? {
        val intent = Intent(app, ReminderReceiver::class.java).setAction("com.ratiod.REMINDER_$id")
        if (title != null) intent.putExtra(EXTRA_ID, id).putExtra(EXTRA_TITLE, title).putExtra(EXTRA_BODY, body)
        val flags = PendingIntent.FLAG_IMMUTABLE or (if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE)
        return PendingIntent.getBroadcast(app, id, intent, flags)
    }

    private fun cancelClassReminders() {
        val am = app.getSystemService(AlarmManager::class.java)
        Storage.get(SCHEDULED_KEY)?.split(",")?.mapNotNull { it.toIntOrNull() }?.forEach { id ->
            if (id in BASE until LIMIT) pending(id, create = false)?.let { am.cancel(it); it.cancel() }
        }
        Storage.set(SCHEDULED_KEY, "")
    }

    fun scheduleClassReminders(schedule: JsonElement?) {
        try {
            cancelClassReminders()
            if (!getPreference() || schedule == null || !hasPermission()) return
            val am = app.getSystemService(AlarmManager::class.java)
            val todayD = today()
            val last = todayD.plusDays(HORIZON_DAYS)
            val full = CustomClasses.merge(schedule)
            val ids = ArrayList<Int>()
            for (item in AcademicCalendar.events) {
                val day = item.date
                if (day.isBefore(todayD) || !day.isBefore(last) || !Regex("^[1-5]$").matches(item.order)) continue
                val slots = (full["Day ${item.order}"].obj ?: continue).entries
                    .map { (range, d) -> Triple(range, d, parseTimeValues(range.split(" - ")[0])) }
                    .filter { it.third > 0 }.sortedBy { it.third }
                slots.forEachIndexed { slotIndex, (range, details, start) ->
                    val course = details["course"].strOrNull ?: details["courseTitle"].strOrNull ?: details["name"].strOrNull ?: "Class"
                    val room = details["room"].strOrNull ?: "No Room"
                    listOf(15, 5).forEachIndexed { leadIndex, lead ->
                        val at = day.atStartOfDay(ZoneId.systemDefault()).plusMinutes((start - lead).toLong()).toInstant().toEpochMilli()
                        if (at <= System.currentTimeMillis()) return@forEachIndexed
                        val offset = java.time.temporal.ChronoUnit.DAYS.between(todayD, day).toInt()
                        val id = BASE + offset * 1000 + slotIndex * 2 + leadIndex
                        val body = if (lead == 15) "⏳ Starts in 15 min" else "📍 $room • ⏳ Starts in 5 min"
                        val pi = pending(id, "Next: $course", body)!!
                        if (canScheduleExact()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                        ids += id
                    }
                }
            }
            Storage.set(SCHEDULED_KEY, ids.joinToString(","))
        } catch (_: Exception) {
            // permission / OEM limits are user- and device-controlled
        }
    }

    fun send(title: String, body: String, tag: String? = null) {
        if (!getPreference() || !hasPermission()) return
        show(800000 + (Math.random() * 100000).toInt(), title, body)
    }

    fun show(id: Int, title: String, body: String) {
        if (!hasPermission()) return
        val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ratiod)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try { NotificationManagerCompat.from(app).notify(id, n) } catch (_: SecurityException) { }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            Storage.init(context)
            AcademicCalendar.load(context)
            Notifications.init(context)
            Notifications.scheduleClassReminders(Storage.getJson("ratio_data")["schedule"])
            return
        }
        Notifications.init(context)
        Notifications.show(intent.getIntExtra(Notifications.EXTRA_ID, 0), intent.getStringExtra(Notifications.EXTRA_TITLE) ?: return,
            intent.getStringExtra(Notifications.EXTRA_BODY) ?: "")
    }
}
