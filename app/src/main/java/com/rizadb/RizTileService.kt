package com.rizadb

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.rizadb.ui.dashboard.FpsOverlayService

/** Quick Settings tile: toggle the floating FPS overlay without opening the app. */
class RizTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        render(ServiceLocator.fpsOverlayRunning.value)
    }

    override fun onClick() {
        super.onClick()
        if (ServiceLocator.fpsOverlayRunning.value) {
            FpsOverlayService.stop(this)
            render(false)
        } else if (!Settings.canDrawOverlays(this)) {
            // Overlay permission missing: send the user to the app to grant it from the Dashboard card.
            val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(
                    PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE),
                )
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(open)
            }
        } else {
            FpsOverlayService.start(this)
            render(true)
        }
    }

    private fun render(running: Boolean) {
        val tile: Tile = qsTile ?: return
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Overlay FPS"
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_fps)
        tile.subtitle = if (running) "Aktif" else "Mati"
        tile.updateTile()
    }
}
