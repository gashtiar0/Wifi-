package com.professor.wifiplus

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Quick Settings tile: pause / resume internet for all hotspot devices. */
class PauseTile : TileService() {
    override fun onStartListening() { refresh() }

    override fun onClick() {
        Prefs.pauseAll = !Prefs.pauseAll
        if (!Repo.serviceRunning.value) try { Repo.startService(this) } catch (_: Exception) {}
        refresh()
    }

    private fun refresh() {
        val t = qsTile ?: return
        t.state = if (Prefs.pauseAll) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = if (Prefs.pauseAll) "ئینتەرنێت ڕاگیراوە" else "Wifi+ ڕاگرتن"
        t.updateTile()
    }
}
