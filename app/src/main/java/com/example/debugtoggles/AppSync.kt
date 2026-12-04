package com.example.debugtoggles

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import androidx.glance.appwidget.updateAll
import com.example.debugtoggles.tile.KeepScreenOnTileService
import com.example.debugtoggles.tile.NavigationModeTileService
import com.example.debugtoggles.tile.TalkBackTileService
import com.example.debugtoggles.widget.DebugToggleWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 状態が変わったときにタイルとウィジェットの表示を更新する */
object AppSync {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun refresh(context: Context) {
        val app = context.applicationContext
        listOf(
            KeepScreenOnTileService::class.java,
            TalkBackTileService::class.java,
            NavigationModeTileService::class.java,
        ).forEach { cls ->
            runCatching { TileService.requestListeningState(app, ComponentName(app, cls)) }
        }
        scope.launch { runCatching { DebugToggleWidget().updateAll(app) } }
    }
}
