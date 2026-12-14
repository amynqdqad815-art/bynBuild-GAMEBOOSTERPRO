package com.gamebooster.pro.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.text.format.Formatter
import android.widget.Toast
import com.gamebooster.pro.R
import com.gamebooster.pro.core.Booster
import com.gamebooster.pro.core.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Quick Settings tile: one tap boost from the notification shade, before launching a game. */
class BoostTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() {
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = getString(R.string.tile_label)
            updateTile()
        }
    }

    override fun onClick() {
        val tile = qsTile ?: return
        tile.state = Tile.STATE_ACTIVE
        tile.label = getString(R.string.boosting)
        tile.updateTile()
        scope.launch {
            val r = Booster(applicationContext).boost(Prefs.getMode(applicationContext))
            Toast.makeText(
                applicationContext,
                getString(R.string.tile_done, Formatter.formatShortFileSize(applicationContext, r.freedBytes)),
                Toast.LENGTH_SHORT
            ).show()
            qsTile?.apply {
                state = Tile.STATE_INACTIVE
                label = getString(R.string.tile_label)
                updateTile()
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
