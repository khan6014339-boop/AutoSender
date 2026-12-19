package com.kashif.autosender

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

object Scheduler {
    private const val DAY = 86400000L

    private fun pi(c: Context, id: String): PendingIntent {
        val i = Intent(c, AlarmReceiver::class.java).putExtra("id", id)
        return PendingIntent.getBroadcast(c, id.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** For repeating schedules, move the time forward until it is in the future. */
    fun normalize(s: Sched) {
        if (s.repeat > 0) {
            val step = if (s.repeat == 1) DAY else 7 * DAY
            while (s.time <= System.currentTimeMillis()) s.time += step
        }
    }

    fun step(s: Sched): Long = if (s.repeat == 1) DAY else 7 * DAY

    fun set(c: Context, s: Sched) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pi(c, s.id))
        if (!s.enabled || s.time <= System.currentTimeMillis()) return
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.time, pi(c, s.id))
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.time, pi(c, s.id))
        }
    }

    fun cancel(c: Context, id: String) {
        (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi(c, id))
    }
}

object Notif {
    fun show(c: Context, title: String, text: String) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("as", "Auto Sender", NotificationManager.IMPORTANCE_DEFAULT))
        val n = Notification.Builder(c, "as")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        nm.notify((System.currentTimeMillis() % 100000).toInt(), n)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getStringExtra("id") ?: return
        val list = Store.scheds(c)
        val s = list.find { it.id == id } ?: return
        if (!s.enabled) return
        val run = s.copy()
        if (s.repeat > 0) {
            s.time += Scheduler.step(s)
            Scheduler.normalize(s)
        } else {
            s.enabled = false
        }
        Store.saveScheds(c, list)
        Scheduler.set(c, s)
        val svc = SendAccessibility.instance
        if (svc == null) {
            Notif.show(c, "Auto Sender: message NOT sent", "'${run.title}' missed because the Accessibility service is off. Enable it in the app.")
        } else {
            svc.enqueue(run)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val list = Store.scheds(c)
        for (s in list) {
            if (s.enabled) {
                Scheduler.normalize(s)
                Scheduler.set(c, s)
            }
        }
        Store.saveScheds(c, list)
    }
}
