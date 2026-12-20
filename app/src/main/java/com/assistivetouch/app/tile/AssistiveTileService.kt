package com.assistivetouch.app.tile

import android.content.Intent
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.assistivetouch.app.MainActivity
import com.assistivetouch.app.SettingsStore
import com.assistivetouch.app.service.AssistiveTouchService
import com.assistivetouch.app.util.KeepAlive

/**
 * Quick Settings tile — toggle the floating button straight from the
 * status bar / notification shade, like a first-class system control.
 */
class AssistiveTileService : TileService() {

    override fun onStartListening() {
        refreshTile()
    }

    override fun onClick() {
        val store = SettingsStore(this)
        val enable = !store.enabled
        store.enabled = enable

        if (enable) {
            if (Settings.canDrawOverlays(this)) {
                AssistiveTouchService.start(this)
                KeepAlive.schedule(this)
            } else {
                // First run: jump into the setup screen for the overlay grant.
                try {
                    startActivity(
                        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                } catch (_: Throwable) {
                    // ignore
                }
            }
        } else {
            KeepAlive.cancel(this)
            AssistiveTouchService.stop(this)
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        tile.state = if (SettingsStore(this).enabled) {
            Tile.STATE_ACTIVE
        } else {
            Tile.STATE_INACTIVE
        }
        tile.updateTile()
    }
}
