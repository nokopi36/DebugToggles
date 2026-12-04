package com.example.debugtoggles.tile

import android.service.quicksettings.TileService
import com.example.debugtoggles.AppSync
import com.example.debugtoggles.talkback.TalkBackController
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class TalkBackTileService : TileService() {

    private val scope = MainScope()

    override fun onStartListening() {
        TalkBackController.refresh(this)
        qsTile?.render(TalkBackController.isOn.value)
    }

    override fun onClick() {
        scope.launch {
            TalkBackController.toggle(this@TalkBackTileService)
                .onSuccess { on ->
                    qsTile?.render(on)
                    AppSync.refresh(this@TalkBackTileService)
                }
                .onFailure { openApp() } // Shizuku 未起動 or 未許可
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
