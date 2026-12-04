package com.example.debugtoggles.talkback

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.example.debugtoggles.shizuku.ShizukuShell
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shizuku 経由で `settings put secure enabled_accessibility_services` を書き換えて TalkBack を切り替える。
 * 他に有効なユーザー補助サービスがあれば、それらは残したまま TalkBack だけを足し引きする。
 */
object TalkBackController {

    private val _isOn = MutableStateFlow(false)
    val isOn: StateFlow<Boolean> = _isOn.asStateFlow()

    fun refresh(context: Context) {
        _isOn.value = enabledServices(context).any { it.isTalkBack() }
    }

    /** @return 切り替え後の状態（true = TalkBack 有効） */
    suspend fun toggle(context: Context): Result<Boolean> = runCatching {
        val enabled = enabledServices(context)
        val current = enabled.filter { it.isTalkBack() }
        val next = current.isEmpty()

        val newList = if (next) {
            val target = findInstalled(context) ?: error("TalkBack がインストールされていません")
            enabled + target
        } else {
            enabled - current.toSet()
        }

        val command = if (newList.isEmpty()) {
            "settings delete secure $KEY"
        } else {
            val value = newList.joinToString(":") { it.flattenToString() }
            buildString {
                append("settings put secure $KEY '$value'")
                if (next) append(" && settings put secure accessibility_enabled 1")
            }
        }
        val output = ShizukuShell.exec(command).getOrThrow()

        // exec は終了コードが非0でも成功扱いなので、設定値を読み直して確認する
        refresh(context)
        if (_isOn.value != next) {
            error("TalkBack の切り替えに失敗しました${if (output.isBlank()) "" else "\n${output.trim()}"}")
        }
        next
    }

    private fun enabledServices(context: Context): List<ComponentName> =
        Settings.Secure.getString(context.contentResolver, KEY)
            .orEmpty()
            .split(':')
            .mapNotNull { ComponentName.unflattenFromString(it) }

    /** 端末に入っている TalkBack（Google 版 / Galaxy 版など）のサービスを探す */
    private fun findInstalled(context: Context): ComponentName? =
        context.getSystemService(AccessibilityManager::class.java)
            .installedAccessibilityServiceList
            .mapNotNull { info: AccessibilityServiceInfo ->
                info.resolveInfo?.serviceInfo?.let { ComponentName(it.packageName, it.name) }
            }
            .firstOrNull { it.isTalkBack() }

    private fun ComponentName.isTalkBack(): Boolean = className.endsWith(".TalkBackService")

    private const val KEY = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
}
