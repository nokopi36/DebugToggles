package com.example.debugtoggles.tile

import android.service.quicksettings.TileService
import com.example.debugtoggles.AppSync
import com.example.debugtoggles.navigation.NavigationModeController
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** ON = ジェスチャーナビゲーション、OFF = 3ボタンナビゲーション */
class NavigationModeTileService : TileService() {

    private val scope = MainScope()

    override fun onStartListening() {
        NavigationModeController.refresh(this)
        qsTile?.render(NavigationModeController.isGesture.value)
    }

    override fun onClick() {
        scope.launch {
            NavigationModeController.toggle(this@NavigationModeTileService)
                .onSuccess { gesture ->
                    qsTile?.render(gesture)
                    AppSync.refresh(this@NavigationModeTileService)
                }
                .onFailure { openApp() } // Shizuku 未起動 or 未許可
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
