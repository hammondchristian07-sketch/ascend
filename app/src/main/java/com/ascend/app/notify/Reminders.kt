package com.ascend.app.notify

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
import com.ascend.app.MainActivity
import com.ascend.app.R
import com.ascend.app.data.GameState
import com.ascend.app.data.Store
import com.ascend.app.game.Engine
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object Reminders {
    const val CHANNEL = "system_reminders"
    private const val EXTRA_ID = "daily_id"
    private const val EVENING_ID = -7L
    private const val PREFS = "reminders"

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Quest reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Reminders for dailies and the evening check-in"
                },
            )
        }
    }

    private fun pending(ctx: Context, id: Long): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).putExtra(EXTRA_ID, id)
        return PendingIntent.getBroadcast(
            ctx, (id % Int.MAX_VALUE).toInt(), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun nextTrigger(minutes: Int): Long {
        val now = LocalDateTime.now()
        var at = LocalDate.now().atTime(LocalTime.of(minutes / 60, minutes % 60))
        if (!at.isAfter(now)) at = at.plusDays(1)
        return at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    /** Cancels old alarms and sets one per daily reminder, plus the evening check. */
    fun scheduleAll(ctx: Context, s: GameState) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getStringSet("ids", emptySet())!!.forEach { am.cancel(pending(ctx, it.toLong())) }
        val ids = mutableSetOf<String>()
        for (d in s.dailies) {
            val m = d.reminder ?: continue
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger(m), pending(ctx, d.id))
            ids += d.id.toString()
        }
        s.eveningReminder?.let {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTrigger(it), pending(ctx, EVENING_ID))
            ids += EVENING_ID.toString()
        }
        prefs.edit().putStringSet("ids", ids).apply()
    }

    fun fire(ctx: Context, id: Long) {
        val s = Store.load(ctx)
        if (s.onboarded) {
            val today = Engine.today()
            val (title, text) = if (id == EVENING_ID) {
                val left = Engine.dueToday(s, today).filter { it.doneDay != today }
                if (left.isEmpty()) null to null
                else "[ SYSTEM ] ${left.size} daily quest${if (left.size > 1) "s" else ""} remain" to
                    "Clear them before midnight or take damage: " + left.joinToString { it.name }
            } else {
                val d = s.dailies.find { it.id == id }
                if (d == null || !Engine.isDue(d, today) || d.doneDay == today) null to null
                else "[ QUEST ] ${d.name}" to "${d.difficulty.label} · ${d.stat.label} · streak ${d.streak}"
            }
            if (title != null) notify(ctx, id, title, text ?: "")
        }
        scheduleAll(ctx, s)
    }

    private fun notify(ctx: Context, id: Long, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF3FD8FF.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify((id % Int.MAX_VALUE).toInt(), n)
        } catch (_: SecurityException) {
        }
    }

    const val KEY = EXTRA_ID
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.fire(context, intent.getLongExtra(Reminders.KEY, -1))
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.scheduleAll(context, Store.load(context))
    }
}
