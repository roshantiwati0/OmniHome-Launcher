package com.omnihome.launcher.ui.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.omnihome.launcher.ui.theme.omniGlassCard

/**
 * Hosts external 3rd-party Android system widgets (Spotify, Google, WhatsApp, etc.)
 * directly inside OmniHome alongside built-in Studio & Widgy widgets.
 */
@Composable
fun ExternalAndroidWidgetCard(
    appWidgetId: Int,
    appWidgetManager: AppWidgetManager,
    appWidgetHost: AppWidgetHost,
    spanRows: Int,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx ->
            val info = appWidgetManager.getAppWidgetInfo(appWidgetId)
            appWidgetHost.createView(ctx, appWidgetId, info).apply {
                setAppWidget(appWidgetId, info)
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .height((spanRows * 82).dp)
            .omniGlassCard(22.dp, 0.35f)
    )
}
