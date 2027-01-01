package com.callfreeze.app.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.callfreeze.app.core.CallFreezeController
import com.callfreeze.app.core.FreezePrefs
import com.callfreeze.app.core.FreezeReason
import com.callfreeze.app.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class FreezeTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val tile = qsTile ?: return
        tile.state = Tile.STATE_UNAVAILABLE
        tile.subtitle = "Working…"
        tile.updateTile()

        scope.launch {
            val res = CallFreezeController.toggle(applicationContext, reason = FreezeReason.TILE)
            if (res.isSuccess) {
                val active = res.getOrDefault(false)
                if (active) FreezeMonitorService.start(applicationContext)
                else FreezeMonitorService.stopIfNotNeeded(applicationContext)
            } else {
                AppLogger.w("Tile", "Toggle failed: ${res.exceptionOrNull()?.message}")
            }
            updateTile()
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val snap = FreezePrefs.getSnapshot(applicationContext)
        tile.label = "CallFreeze"
        if (snap != null) {
            val slotsLabel = when {
                snap.activeSlots.size >= 2 -> "SIM 1&2"
                snap.activeSlots.size == 1 -> "SIM ${snap.activeSlots[0] + 1}"
                else -> "Frozen"
            }
            val radio = if (snap.keep5gNr) "5G" else "LTE"
            tile.state = Tile.STATE_ACTIVE
            tile.subtitle = "$slotsLabel · $radio"
        } else {
            tile.state = Tile.STATE_INACTIVE
            tile.subtitle = "Tap to freeze"
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
