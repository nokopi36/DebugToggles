package com.example.debugtoggles.screen

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.annotation.MainThread
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 1x1px の透明オーバーレイに FLAG_KEEP_SCREEN_ON を付けて画面消灯を防ぐ。
 * 「充電中はスリープしない」設定がMDMでロックされていても、ウィンドウ由来のウェイクロックなので効く。
 */
object KeepScreenOnController {

    private val _isOn = MutableStateFlow(false)
    val isOn: StateFlow<Boolean> = _isOn.asStateFlow()

    private var overlay: View? = null

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** @return オーバーレイ権限がなく有効化できなかった場合 false */
    @MainThread
    fun enable(context: Context): Boolean {
        if (overlay != null) return true
        if (!canDrawOverlays(context)) return false

        val app = context.applicationContext
        val view = View(app).apply { setBackgroundColor(Color.TRANSPARENT) }
        app.getSystemService(WindowManager::class.java).addView(view, layoutParams())
        overlay = view
        _isOn.value = true

        // Android 15+ では「可視のオーバーレイを持っている」ことがバックグラウンドからの
        // FGS開始の条件なので、addView の後に開始する。失敗してもオーバーレイ自体は機能する。
        runCatching {
            ContextCompat.startForegroundService(app, Intent(app, KeepAliveService::class.java))
        }
        return true
    }

    @MainThread
    fun disable(context: Context) {
        val app = context.applicationContext
        removeOverlay(app)
        app.stopService(Intent(app, KeepAliveService::class.java))
    }

    @MainThread
    internal fun removeOverlay(context: Context) {
        overlay?.let { view ->
            runCatching {
                context.applicationContext.getSystemService(WindowManager::class.java).removeView(view)
            }
        }
        overlay = null
        _isOn.value = false
    }

    private fun layoutParams() = WindowManager.LayoutParams(
        1,
        1,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        // dumpsys window で見分けやすいように
        title = "DebugToggles:KeepScreenOn"
    }
}
