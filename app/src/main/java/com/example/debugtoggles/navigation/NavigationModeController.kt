package com.example.debugtoggles.navigation

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.example.debugtoggles.shizuku.ShizukuShell
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shizuku 経由で `cmd overlay enable-exclusive` を実行して、
 * システムナビゲーションをジェスチャー / 3ボタンで切り替える。
 */
object NavigationModeController {

    private val _isGesture = MutableStateFlow(false)
    val isGesture: StateFlow<Boolean> = _isGesture.asStateFlow()

    /** 切り替え直後、システム側の値が追いつくまで読み取りを信用しない期限（elapsedRealtime） */
    @Volatile
    private var holdUntil = 0L

    fun refresh(context: Context) {
        current(context)?.let { _isGesture.value = it }
    }

    /** @return 切り替え後の状態（true = ジェスチャー） */
    suspend fun toggle(context: Context): Result<Boolean> = runCatching {
        val next = !(current(context) ?: _isGesture.value)
        val overlay = if (next) OVERLAY_GESTURAL else OVERLAY_THREE_BUTTON
        val output = ShizukuShell.exec("cmd overlay enable-exclusive --category $overlay").getOrThrow()
        // exec は終了コードが非0でも成功扱いで、その場合は出力が "exit=" で始まる。
        if (output.startsWith("exit=")) {
            error("ナビゲーションモードの切り替えに失敗しました\n${output.trim()}")
        }
        // navigation_mode は SystemUI が1〜2秒遅れて書き換えるので、その間は読み直さず自前の値を使う
        holdUntil = SystemClock.elapsedRealtime() + SETTLE_MS
        _isGesture.value = next
        next
    }

    private fun current(context: Context): Boolean? =
        if (SystemClock.elapsedRealtime() < holdUntil) _isGesture.value else readSystem(context)

    /** @return true = ジェスチャー。読めなかった場合は null */
    private fun readSystem(context: Context): Boolean? {
        // 非公開キーだが読み取りは可能（0 = 3ボタン, 1 = 2ボタン, 2 = ジェスチャー）
        val fromSettings = runCatching {
            Settings.Secure.getInt(context.contentResolver, "navigation_mode")
        }.getOrNull()
        val mode = fromSettings ?: runCatching {
            val res = context.resources
            res.getInteger(res.getIdentifier("config_navBarInteractionMode", "integer", "android"))
        }.getOrNull()
        return mode?.let { it == MODE_GESTURAL }
    }

    private const val MODE_GESTURAL = 2
    private const val SETTLE_MS = 5_000L
    private const val OVERLAY_GESTURAL = "com.android.internal.systemui.navbar.gestural"
    private const val OVERLAY_THREE_BUTTON = "com.android.internal.systemui.navbar.threebutton"
}
