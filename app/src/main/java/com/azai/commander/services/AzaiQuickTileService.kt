package com.azai.commander.services

import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.azai.commander.data.AzaiStateBus

class AzaiQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, AzaiCoreService::class.java).apply {
            action = if (AzaiStateBus.isLiveConnected.value) {
                AzaiCoreService.ACTION_STOP_LIVE
            } else {
                AzaiCoreService.ACTION_START_LIVE
            }
        }
        ContextCompat.startForegroundService(this, intent)
        updateTileState()
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        tile.state = if (AzaiStateBus.isLiveConnected.value) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (AzaiStateBus.isLiveConnected.value) "AZAI Live ON" else "AZAI Live"
        tile.updateTile()
    }
}
