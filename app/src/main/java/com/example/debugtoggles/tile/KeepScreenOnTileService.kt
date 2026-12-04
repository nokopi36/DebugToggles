package com.example.debugtoggles.tile

import android.service.quicksettings.TileService
import android.widget.Toast
import com.example.debugtoggles.AppSync
import com.example.debugtoggles.screen.KeepScreenOnController

class KeepScreenOnTileService : TileService() {

    override fun onStartListening() {
        qsTile?.render(KeepScreenOnController.isOn.value)
    }

    override fun onClick() {
        if (KeepScreenOnController.isOn.value) {
            KeepScreenOnController.disable(this)
        } else if (!KeepScreenOnController.enable(this)) {
            // オーバーレイ権限が未許可。アプリを開くだけだと理由が分からないので案内も出す
            Toast.makeText(this, "「他のアプリの上に重ねて表示」を許可してください", Toast.LENGTH_LONG).show()
            openApp()
            return
        }
        qsTile?.render(KeepScreenOnController.isOn.value)
        AppSync.refresh(this)
    }
}
