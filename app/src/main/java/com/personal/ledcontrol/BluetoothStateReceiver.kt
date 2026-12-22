package com.personal.ledcontrol

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.personal.ledcontrol.ble.BleManager
import com.personal.ledcontrol.ble.LedPrefs

/**
 * Lightweight zero-polling receiver: wakes briefly when Bluetooth turns ON,
 * reconnects only saved/trusted strips (known_addrs), refreshes widgets, and exits.
 */
class BluetoothStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BluetoothAdapter.ACTION_STATE_CHANGED) return
        val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
        if (state != BluetoothAdapter.STATE_ON) return

        val prefs = LedPrefs(context)
        if (prefs.getKnownAddresses().isEmpty()) return

        val pending = goAsync()
        var finished = false
        val mainHandler = Handler(Looper.getMainLooper())
        val finishOnce = {
            if (!finished) {
                finished = true
                runCatching { pending.finish() }
            }
        }

        val ble = BleManager(context, keepAlive = false)
        ble.connectAllKnown()
        LedWidgetProvider.updateAll(context)
        mainHandler.postDelayed({
            LedWidgetProvider.updateAll(context)
            finishOnce()
        }, 2500L)
    }
}
