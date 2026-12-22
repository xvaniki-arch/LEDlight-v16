package com.personal.ledcontrol

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import com.personal.ledcontrol.ble.BleManager
import com.personal.ledcontrol.ble.LedPrefs

class LedWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { renderWidget(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val mainHandler = Handler(Looper.getMainLooper())
        when (intent.action) {
            ACTION_TOGGLE -> {
                val pending = goAsync()
                var finished = false
                val finishOnce = {
                    if (!finished) {
                        finished = true
                        runCatching { pending.finish() }
                    }
                }
                // Safety net so broadcast receiver stays alive across BLE reconnect + retry
                mainHandler.postDelayed({ finishOnce() }, 7500L)

                val prefs = LedPrefs(context)
                val ble = BleManager(context, keepAlive = false)
                val now = System.currentTimeMillis()
                val prevTap = prefs.lastWidgetTapMs
                val isDoubleTap = (now - prevTap) in 1L..550L

                if (isDoubleTap) {
                    val targetOn = prefs.lastWidgetTapTarget
                    val prevStates = prefs.getKnownAddresses().associateWith { prefs.getOnFor(it) }
                    prefs.lastWidgetTapMs = 0L
                    prefs.setAllOn(targetOn)
                    updateAll(context)
                    ble.sendPowerAll(targetOn) { anyOk ->
                        if (!anyOk) {
                            prevStates.forEach { (addr, wasOn) -> prefs.setOnFor(addr, wasOn) }
                            updateAll(context)
                        }
                        mainHandler.postDelayed({ finishOnce() }, 250L)
                    }
                } else {
                    val prevOn = prefs.isOn
                    val next = !prevOn
                    prefs.lastWidgetTapMs = now
                    prefs.lastWidgetTapTarget = next
                    prefs.isOn = next
                    updateAll(context)
                    ble.sendPower(next) { ok ->
                        if (!ok) {
                            prefs.isOn = prevOn
                            updateAll(context)
                        }
                        mainHandler.postDelayed({ finishOnce() }, 250L)
                    }
                }
            }
            ACTION_NEXT_DEVICE -> {
                val prefs = LedPrefs(context)
                prefs.cycleToNextDevice()
                updateAll(context)
            }
            ACTION_FAV_MODE -> {
                val pending = goAsync()
                var finished = false
                val finishOnce = {
                    if (!finished) {
                        finished = true
                        runCatching { pending.finish() }
                    }
                }
                mainHandler.postDelayed({ finishOnce() }, 7500L)

                val prefs = LedPrefs(context)
                val ble = BleManager(context, keepAlive = true)
                val code = prefs.widgetFavModeCode
                val modeId = prefs.widgetFavModeId
                val prevOn = prefs.isOn
                val prevMode = prefs.activeModeId
                prefs.isOn = true
                prefs.activeModeId = modeId
                updateAll(context)
                if (!prevOn) {
                    ble.sendPower(true) { pOk ->
                        if (!pOk) {
                            prefs.isOn = prevOn
                            prefs.activeModeId = prevMode
                            updateAll(context)
                            ble.disconnect()
                            finishOnce()
                        } else {
                            mainHandler.postDelayed({
                                ble.sendEffect(code) { eOk ->
                                    if (!eOk) {
                                        prefs.activeModeId = prevMode
                                        updateAll(context)
                                    }
                                    mainHandler.postDelayed({
                                        ble.disconnect()
                                        finishOnce()
                                    }, 250L)
                                }
                            }, 200L)
                        }
                    }
                } else {
                    ble.sendEffect(code) { eOk ->
                        if (!eOk) {
                            prefs.activeModeId = prevMode
                            updateAll(context)
                        }
                        mainHandler.postDelayed({
                            ble.disconnect()
                            finishOnce()
                        }, 250L)
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE = "com.personal.ledcontrol.ACTION_TOGGLE"
        const val ACTION_FAV_MODE = "com.personal.ledcontrol.ACTION_FAV_MODE"
        const val ACTION_NEXT_DEVICE = "com.personal.ledcontrol.ACTION_NEXT_DEVICE"

        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, LedWidgetProvider::class.java))
            ids.forEach { renderWidget(context, mgr, it) }
            LedWidget1x1Provider.updateAll(context)
            LedWidget2x1Provider.updateAll(context)
        }

        private fun renderWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = LedPrefs(context)
            val views = RemoteViews(context.packageName, R.layout.widget_led)

            val bgRes = when (prefs.widgetStyle) {
                "glass" -> R.drawable.widget_bg_glass
                "clear" -> R.drawable.widget_bg_clear
                else -> R.drawable.widget_bg
            }
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            val multi = prefs.getKnownAddresses().size > 1
            views.setTextViewText(
                R.id.widget_title,
                if (multi) "${prefs.selectedName} ⇄" else prefs.selectedName
            )
            views.setTextViewText(
                R.id.widget_sub,
                if (prefs.isOn) "Вкл · ${prefs.brightness}%" else "Выкл · ${prefs.brightness}%"
            )
            views.setInt(
                R.id.widget_power_btn,
                "setBackgroundResource",
                if (prefs.isOn) R.drawable.widget_rect_on_bg else R.drawable.widget_rect_off_bg
            )
            views.setInt(
                R.id.widget_power_btn,
                "setColorFilter",
                if (prefs.isOn) Color.parseColor("#2C170B") else Color.parseColor("#F5EDE7")
            )
            views.setViewVisibility(R.id.widget_sub, if (prefs.widgetShowSub) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_color_btn, if (prefs.widgetShowColor) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_fav_btn, if (prefs.widgetShowFavMode) View.VISIBLE else View.GONE)

            val togglePi = PendingIntent.getBroadcast(
                context, 0,
                Intent(context, LedWidgetProvider::class.java).apply { action = ACTION_TOGGLE },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_power_btn, togglePi)

            val favPi = PendingIntent.getBroadcast(
                context, 2,
                Intent(context, LedWidgetProvider::class.java).apply { action = ACTION_FAV_MODE },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_fav_btn, favPi)

            val colorPi = PendingIntent.getActivity(
                context, 1,
                Intent(context, PopoutActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_color_btn, colorPi)

            val gearPi = PendingIntent.getActivity(
                context, 3,
                Intent(context, WidgetConfigActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_gear_btn, gearPi)

            val nextPi = PendingIntent.getBroadcast(
                context, 4,
                Intent(context, LedWidgetProvider::class.java).apply { action = ACTION_NEXT_DEVICE },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_title, nextPi)
            views.setOnClickPendingIntent(R.id.widget_sub, nextPi)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
