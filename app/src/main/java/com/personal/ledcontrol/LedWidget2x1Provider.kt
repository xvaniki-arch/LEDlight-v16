package com.personal.ledcontrol

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.personal.ledcontrol.ble.LedPrefs

class LedWidget2x1Provider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { render(context, manager, it) }
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, LedWidget2x1Provider::class.java))
            ids.forEach { render(context, mgr, it) }
        }

        private fun render(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = LedPrefs(context)
            val views = RemoteViews(context.packageName, R.layout.widget_led_2x1)
            val bgRes = when (prefs.widgetStyle) {
                "glass" -> R.drawable.widget_bg_glass
                "clear" -> R.drawable.widget_bg_clear
                else -> R.drawable.widget_bg
            }
            views.setInt(R.id.widget2_root, "setBackgroundResource", bgRes)
            views.setInt(
                R.id.widget2_power_btn,
                "setBackgroundResource",
                if (prefs.isOn) R.drawable.widget_rect_on_bg else R.drawable.widget_rect_off_bg
            )
            views.setInt(
                R.id.widget2_power_btn,
                "setColorFilter",
                if (prefs.isOn) Color.parseColor("#2C170B") else Color.parseColor("#F5EDE7")
            )
            val togglePi = PendingIntent.getBroadcast(
                context, 20,
                Intent(context, LedWidgetProvider::class.java).apply { action = LedWidgetProvider.ACTION_TOGGLE },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget2_power_btn, togglePi)

            val popoutPi = PendingIntent.getActivity(
                context, 21,
                Intent(context, PopoutActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget2_popout_btn, popoutPi)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
