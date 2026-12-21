package com.personal.ledcontrol

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.personal.ledcontrol.ble.BleManager
import com.personal.ledcontrol.ble.LedPrefs

class LedTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        val prefs = LedPrefs(this)
        val ble = BleManager(this)
        val next = !prefs.isOn
        prefs.isOn = next
        syncTile()
        ble.sendPower(next)
        LedWidgetProvider.updateAll(this)
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val prefs = LedPrefs(this)
        tile.label = "LEDlight"
        tile.state = if (prefs.isOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
