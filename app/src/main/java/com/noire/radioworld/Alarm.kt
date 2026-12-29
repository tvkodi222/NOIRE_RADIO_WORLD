package com.noire.radioworld

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.noire.radioworld.player.RadioPlaybackService
import java.util.Calendar

object AlarmStore {
    private const val P = "noire_alarm"

    private fun am(c: Context) = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun op(c: Context, url: String, name: String): PendingIntent {
        val i = Intent(c, AlarmReceiver::class.java)
            .putExtra(RadioPlaybackService.EXTRA_ALARM_URL, url)
            .putExtra(RadioPlaybackService.EXTRA_ALARM_NAME, name)
        return PendingIntent.getBroadcast(
            c, 7001, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun at(c: Context): Long {
        val t = c.getSharedPreferences(P, 0).getLong("at", 0L)
        return if (t > System.currentTimeMillis()) t else 0L
    }

    fun canSchedule(c: Context): Boolean =
        android.os.Build.VERSION.SDK_INT < 31 || am(c).canScheduleExactAlarms()

    fun schedule(c: Context, s: SavedStation, h: Int, m: Int): Long {
        if (!canSchedule(c)) return 0L
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
        }
        val show = PendingIntent.getActivity(
            c, 7002, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        am(c).setAlarmClock(AlarmManager.AlarmClockInfo(cal.timeInMillis, show), op(c, s.url, s.title()))
        c.getSharedPreferences(P, 0).edit().putLong("at", cal.timeInMillis).apply()
        return cal.timeInMillis
    }

    fun cancel(c: Context) {
        am(c).cancel(op(c, "", ""))
        c.getSharedPreferences(P, 0).edit().clear().apply()
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val s = Intent(c, RadioPlaybackService::class.java)
            .setAction(RadioPlaybackService.ACTION_ALARM)
            .putExtras(i)
        ContextCompat.startForegroundService(c, s)
        c.getSharedPreferences("noire_alarm", 0).edit().clear().apply()
    }
}
