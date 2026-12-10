package dev.anneciov.lumi

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.json.JSONObject
import java.util.Calendar

object Reminders {
    private const val CH = "lembretes"

    fun ensureChannel(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CH) == null) {
            val ch = NotificationChannel(CH, "Lembretes", NotificationManager.IMPORTANCE_HIGH)
            ch.enableVibration(true)
            nm.createNotificationChannel(ch)
        }
    }

    private fun prefs(c: Context) = c.getSharedPreferences("lembretes", Context.MODE_PRIVATE)

    private fun pending(c: Context, id: String): PendingIntent {
        val i = Intent(c, ReminderReceiver::class.java).setAction("dev.anneciov.lumi.REM.$id").putExtra("id", id)
        return PendingIntent.getBroadcast(c, id.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun schedule(c: Context, id: String, at: Long, text: String, rep: String) {
        prefs(c).edit().putString(id, JSONObject().put("at", at).put("text", text).put("rep", rep).toString()).apply()
        setAlarm(c, id, at)
    }

    private fun setAlarm(c: Context, id: String, at: Long) {
        val am = c.getSystemService(AlarmManager::class.java)
        val p = pending(c, id)
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
        }
    }

    fun cancel(c: Context, id: String) {
        prefs(c).edit().remove(id).apply()
        c.getSystemService(AlarmManager::class.java).cancel(pending(c, id))
    }

    fun next(at: Long, rep: String): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = at }
        do {
            when (rep) {
                "day" -> cal.add(Calendar.DAY_OF_YEAR, 1)
                "week" -> cal.add(Calendar.DAY_OF_YEAR, 7)
                "weekdays" -> do { cal.add(Calendar.DAY_OF_YEAR, 1) } while (
                    cal.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY || cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY)
                else -> return at
            }
        } while (cal.timeInMillis <= System.currentTimeMillis())
        return cal.timeInMillis
    }

    fun fired(c: Context, id: String) {
        val raw = prefs(c).getString(id, null) ?: return
        val o = JSONObject(raw)
        val text = o.optString("text", "Lembrete")
        val rep = o.optString("rep", "no")
        if (!MainActivity.visible) notify(c, id, text)
        if (rep == "no") prefs(c).edit().remove(id).apply()
        else schedule(c, id, next(o.getLong("at"), rep), text, rep)
    }

    fun rescheduleAll(c: Context) {
        for ((id, v) in prefs(c).all) {
            val o = try { JSONObject(v as String) } catch (_: Exception) { continue }
            val rep = o.optString("rep", "no")
            var at = o.getLong("at")
            if (at <= System.currentTimeMillis()) {
                if (rep == "no") { notify(c, id, o.optString("text", "Lembrete")); prefs(c).edit().remove(id).apply(); continue }
                at = next(at, rep)
            }
            schedule(c, id, at, o.optString("text", "Lembrete"), rep)
        }
    }

    @SuppressLint("MissingPermission")
    fun notify(c: Context, id: String, text: String) {
        ensureChannel(c)
        val nmc = NotificationManagerCompat.from(c)
        if (!nmc.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(c, CH)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Lumi: lembrete")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try { nmc.notify(id.hashCode(), n) } catch (_: SecurityException) {}
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getStringExtra("id") ?: return
        Reminders.fired(c, id)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED) Reminders.rescheduleAll(c)
    }
}
