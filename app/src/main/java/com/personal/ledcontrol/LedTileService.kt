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
        val ble = BleManager(this, keepAlive = false)
        val prevStates = prefs.getKnownAddresses().associateWith { prefs.getOnFor(it) }
        val targetOn = !prefs.isAnyOn()
        prefs.setAllOn(targetOn)
        syncTile()
        LedWidgetProvider.updateAll(this)
        ble.sendPowerAll(targetOn) { anyOk ->
            if (!anyOk) {
                prevStates.forEach { (addr, wasOn) -> prefs.setOnFor(addr, wasOn) }
                syncTile()
                LedWidgetProvider.updateAll(this)
            }
        }
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val prefs = LedPrefs(this)
        tile.label = "LEDlight"
        tile.state = if (prefs.isAnyOn()) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
