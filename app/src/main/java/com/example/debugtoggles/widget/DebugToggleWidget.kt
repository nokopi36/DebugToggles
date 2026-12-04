package com.example.debugtoggles.widget

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.debugtoggles.AppSync
import com.example.debugtoggles.navigation.NavigationModeController
import com.example.debugtoggles.screen.KeepScreenOnController
import com.example.debugtoggles.talkback.TalkBackController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DebugToggleWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        TalkBackController.refresh(context)
        NavigationModeController.refresh(context)
        provideContent {
            val keepOn by KeepScreenOnController.isOn.collectAsState()
            val talkBack by TalkBackController.isOn.collectAsState()
            val gesture by NavigationModeController.isGesture.collectAsState()
            GlanceTheme { WidgetContent(keepOn, talkBack, gesture) }
        }
    }
}

class DebugToggleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DebugToggleWidget()
}

@Composable
private fun WidgetContent(keepOn: Boolean, talkBack: Boolean, gesture: Boolean) {
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp)
            .padding(6.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        ToggleCell("画面ON", keepOn, actionRunCallback<ToggleKeepScreenOnAction>(), GlanceModifier.defaultWeight())
        Spacer(GlanceModifier.width(6.dp))
        ToggleCell("TalkBack", talkBack, actionRunCallback<ToggleTalkBackAction>(), GlanceModifier.defaultWeight())
        Spacer(GlanceModifier.width(6.dp))
        ToggleCell("ジェスチャー", gesture, actionRunCallback<ToggleNavigationModeAction>(), GlanceModifier.defaultWeight())
    }
}

@Composable
private fun ToggleCell(label: String, on: Boolean, onClick: Action, modifier: GlanceModifier) {
    val bg = if (on) GlanceTheme.colors.primary else GlanceTheme.colors.surfaceVariant
    val fg = if (on) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onSurfaceVariant
    Column(
        modifier = modifier
            .fillMaxHeight()
            .cornerRadius(12.dp)
            .background(bg)
            .clickable(onClick),
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Text(label, style = TextStyle(color = fg, fontWeight = FontWeight.Medium, fontSize = 13.sp))
        Text(if (on) "ON" else "OFF", style = TextStyle(color = fg, fontSize = 11.sp))
    }
}

class ToggleKeepScreenOnAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val ok = withContext(Dispatchers.Main) {
            if (KeepScreenOnController.isOn.value) {
                KeepScreenOnController.disable(context)
                true
            } else {
                KeepScreenOnController.enable(context)
            }
        }
        if (!ok) toast(context, "アプリを開いて「他のアプリの上に重ねて表示」を許可してください")
        AppSync.refresh(context)
    }
}

class ToggleTalkBackAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        TalkBackController.toggle(context).onFailure {
            toast(context, it.message ?: "TalkBack の切り替えに失敗しました")
        }
        AppSync.refresh(context)
    }
}

class ToggleNavigationModeAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        NavigationModeController.toggle(context).onFailure {
            toast(context, it.message ?: "ナビゲーションモードの切り替えに失敗しました")
        }
        AppSync.refresh(context)
    }
}

private suspend fun toast(context: Context, message: String) = withContext(Dispatchers.Main) {
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
}
