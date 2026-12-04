package com.example.debugtoggles

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.quicksettings.TileService
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.debugtoggles.navigation.NavigationModeController
import com.example.debugtoggles.screen.KeepScreenOnController
import com.example.debugtoggles.shizuku.ShizukuShell
import com.example.debugtoggles.talkback.TalkBackController
import com.example.debugtoggles.tile.KeepScreenOnTileService
import com.example.debugtoggles.tile.NavigationModeTileService
import com.example.debugtoggles.tile.TalkBackTileService
import com.example.debugtoggles.ui.AppTheme
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {

    /** 権限状態の再チェック用。値を進めると画面が状態を読み直す */
    private val tick = mutableIntStateOf(0)
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, _ -> tick.intValue++ }
    private val binderListener = Shizuku.OnBinderReceivedListener { tick.intValue++ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Shizuku.addRequestPermissionResultListener(permissionListener)
        Shizuku.addBinderReceivedListenerSticky(binderListener)
        setContent {
            AppTheme { MainScreen(tick = tick.intValue, onRefresh = { tick.intValue++ }) }
        }
    }

    override fun onResume() {
        super.onResume()
        TalkBackController.refresh(this)
        NavigationModeController.refresh(this)
        tick.intValue++
        AppSync.refresh(this)
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        Shizuku.removeBinderReceivedListener(binderListener)
        super.onDestroy()
    }
}

private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

@Composable
private fun MainScreen(tick: Int, onRefresh: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keepOn by KeepScreenOnController.isOn.collectAsState()
    val talkBack by TalkBackController.isOn.collectAsState()
    val gesture by NavigationModeController.isGesture.collectAsState()
    val overlayGranted = remember(tick) { KeepScreenOnController.canDrawOverlays(context) }
    val shizuku = remember(tick) { ShizukuShell.status() }
    val notificationGranted = remember(tick) {
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }
    var message by remember { mutableStateOf<String?>(null) }
    val notificationLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onRefresh() }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Debug Toggles", style = MaterialTheme.typography.headlineSmall)

            Section("トグル") {
                ToggleRow(
                    title = "画面常時ON",
                    description = "透明オーバーレイで消灯を防ぎます",
                    checked = keepOn,
                    enabled = overlayGranted,
                ) { checked ->
                    if (checked) KeepScreenOnController.enable(context) else KeepScreenOnController.disable(context)
                    AppSync.refresh(context)
                }
                ToggleRow(
                    title = "TalkBack",
                    description = "Shizuku 経由でユーザー補助サービスの設定を書き換えます",
                    checked = talkBack,
                    enabled = shizuku == ShizukuShell.Status.READY,
                ) {
                    scope.launch {
                        TalkBackController.toggle(context).onFailure { message = it.message }
                        AppSync.refresh(context)
                    }
                }
                ToggleRow(
                    title = "ジェスチャーナビゲーション",
                    description = "ON でジェスチャー、OFF で3ボタン。Shizuku 経由で cmd overlay を実行します",
                    checked = gesture,
                    enabled = shizuku == ShizukuShell.Status.READY,
                ) {
                    scope.launch {
                        NavigationModeController.toggle(context).onFailure { message = it.message }
                        AppSync.refresh(context)
                    }
                }
            }

            Section("セットアップ") {
                SetupRow("他のアプリの上に重ねて表示", overlayGranted, "許可する") {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                    )
                }
                SetupRow(
                    title = "Shizuku",
                    done = shizuku == ShizukuShell.Status.READY,
                    actionLabel = if (shizuku == ShizukuShell.Status.NO_PERMISSION) "権限を許可" else "Shizukuを開く",
                ) {
                    if (shizuku == ShizukuShell.Status.NO_PERMISSION) ShizukuShell.requestPermission() else openShizuku(context)
                }
                if (Build.VERSION.SDK_INT >= 33) {
                    SetupRow("通知（常時ON中の表示用）", notificationGranted, "許可する") {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= 33) {
                Section("クイック設定タイル") {
                    OutlinedButton(
                        onClick = {
                            requestAddTile(context, KeepScreenOnTileService::class.java,
                                R.string.tile_keep_screen_on, R.drawable.ic_screen_on) { message = it }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("「画面常時ON」タイルを追加") }
                    OutlinedButton(
                        onClick = {
                            requestAddTile(context, TalkBackTileService::class.java,
                                R.string.tile_talkback, R.drawable.ic_talkback) { message = it }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("「TalkBack」タイルを追加") }
                    OutlinedButton(
                        onClick = {
                            requestAddTile(context, NavigationModeTileService::class.java,
                                R.string.tile_gesture_nav, R.drawable.ic_gesture_nav) { message = it }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("「ジェスチャーナビ」タイルを追加") }
                }
            }

            message?.let {
                Text(it, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun SetupRow(title: String, done: Boolean, actionLabel: String, onAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (done) {
            Text("✓ 許可済み", color = MaterialTheme.colorScheme.primary)
        } else {
            FilledTonalButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

private fun openShizuku(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/"))
    context.startActivity(intent)
}

@RequiresApi(33)
private fun requestAddTile(
    context: Context,
    cls: Class<out TileService>,
    @StringRes label: Int,
    @DrawableRes icon: Int,
    onResult: (String) -> Unit,
) {
    context.getSystemService(StatusBarManager::class.java).requestAddTileService(
        ComponentName(context, cls),
        context.getString(label),
        Icon.createWithResource(context, icon),
        context.mainExecutor,
    ) { result ->
        onResult(
            when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "タイルを追加しました"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "すでに追加されています"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> "追加されませんでした"
                else -> "タイルを追加できませんでした（$result）"
            }
        )
    }
}
