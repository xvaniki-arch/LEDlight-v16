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
        // If ANY strip is currently ON -> turn ALL OFF (never turn on the one that was off).
        // If ALL strips are OFF -> turn ALL ON.
        val targetOn = !prefs.isAnyOn()
        prefs.setAllOn(targetOn)
        syncTile()
        LedWidgetProvider.updateAll(this)
        ble.sendPowerAll(targetOn)
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val prefs = LedPrefs(this)
        tile.label = "LEDlight"
        tile.state = if (prefs.isAnyOn()) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
