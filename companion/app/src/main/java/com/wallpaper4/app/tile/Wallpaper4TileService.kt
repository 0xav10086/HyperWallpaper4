package com.wallpaper4.app.tile

import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.wallpaper4.app.Wallpaper4App
import com.wallpaper4.app.data.RootManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class Wallpaper4TileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = "四壁纸"
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        unlockAndRun {
            val app = applicationContext as Wallpaper4App
            val states = app.repository.state.value
            scope.launch {
                val result = RootManager.applyAll(this@Wallpaper4TileService, states)
                val message = result.fold(
                    onSuccess = { "四壁纸已应用" },
                    onFailure = { "应用失败：${it.message}" }
                )
                mainHandler.post {
                    Toast.makeText(this@Wallpaper4TileService, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
