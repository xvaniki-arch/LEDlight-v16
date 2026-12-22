package com.personal.ledcontrol

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.personal.ledcontrol.ble.BleManager
import com.personal.ledcontrol.ble.LedPrefs
import java.util.Calendar

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = LedPrefs(context)
        if (!prefs.schedEnabled) return

        val isTurnOn = intent.getBooleanExtra(EXTRA_TURN_ON, true)
        val pending = goAsync()
        var finished = false
        val mainHandler = Handler(Looper.getMainLooper())
        val finishOnce = {
            if (!finished) {
                finished = true
                runCatching { pending.finish() }
            }
        }
        mainHandler.postDelayed({ finishOnce() }, 7500L)

        // Check if today matches selected weekdays (Calendar: Mon=2..Sun=1 -> our 1=Mon..7=Sun)
        val calDay = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        val ourDay = if (calDay == Calendar.SUNDAY) 7 else calDay - 1
        val activeDays = prefs.schedDays

        if (ourDay in activeDays) {
            val ble = BleManager(context, keepAlive = false)
            if (prefs.schedAll) {
                ble.sendPowerAll(isTurnOn) {
                    LedWidgetProvider.updateAll(context)
                    mainHandler.postDelayed({ finishOnce() }, 250L)
                }
            } else {
                ble.sendPower(isTurnOn) {
                    LedWidgetProvider.updateAll(context)
                    mainHandler.postDelayed({ finishOnce() }, 250L)
                }
            }
        } else {
            finishOnce()
        }

        // Reschedule the next alarm automatically
        scheduleAlarm(context, isTurnOn)
    }

    companion object {
        const val ACTION_SCHED = "com.personal.ledcontrol.ACTION_SCHEDULE"
        const val EXTRA_TURN_ON = "turn_on"

        fun applyAll(context: Context) {
            val prefs = LedPrefs(context)
            cancelAlarm(context, true)
            cancelAlarm(context, false)
            if (prefs.schedEnabled) {
                scheduleAlarm(context, true)
                scheduleAlarm(context, false)
            }
        }

        private fun cancelAlarm(context: Context, turnOn: Boolean) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                context,
                if (turnOn) 901 else 902,
                Intent(context, ScheduleReceiver::class.java).apply {
                    action = ACTION_SCHED
                    putExtra(EXTRA_TURN_ON, turnOn)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.cancel(pi)
        }

        private fun scheduleAlarm(context: Context, turnOn: Boolean) {
            val prefs = LedPrefs(context)
            if (!prefs.schedEnabled || prefs.schedDays.isEmpty()) return
            val hour = if (turnOn) prefs.schedOnHour else prefs.schedOffHour
            val min = if (turnOn) prefs.schedOnMin else prefs.schedOffMin

            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
                set(Calendar.MINUTE, min.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= now.timeInMillis + 1000L) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }

            // Advance to next allowed weekday
            for (i in 0..7) {
                val calDay = target.get(Calendar.DAY_OF_WEEK)
                val ourDay = if (calDay == Calendar.SUNDAY) 7 else calDay - 1
                if (ourDay in prefs.schedDays) break
                target.add(Calendar.DAY_OF_YEAR, 1)
            }

            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                context,
                if (turnOn) 901 else 902,
                Intent(context, ScheduleReceiver::class.java).apply {
                    action = ACTION_SCHED
                    putExtra(EXTRA_TURN_ON, turnOn)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pi)
        }
    }
}
