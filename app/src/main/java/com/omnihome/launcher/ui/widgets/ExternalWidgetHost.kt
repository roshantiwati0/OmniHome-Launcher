package com.omnihome.launcher.ui.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

/** Shows a widget that belongs to another app (clock, music, calendar and so on). */
@Composable
fun ExternalAndroidWidget(
    appWidgetId: Int,
    appWidgetManager: AppWidgetManager,
    appWidgetHost: AppWidgetHost,
    modifier: Modifier = Modifier
) {
    val info = remember(appWidgetId) { runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull() }
    if (info == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0x66111827))
        ) { Text("Widget not available", color = Color.White, fontSize = 12.sp) }
        return
    }
    val density = LocalDensity.current
    AndroidView(
        factory = { ctx ->
            appWidgetHost.createView(ctx, appWidgetId, info).apply {
                setAppWidget(appWidgetId, info)
                setPadding(0, 0, 0, 0)
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )
                overScrollMode = View.OVER_SCROLL_NEVER
            }
        },
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(22.dp))
            .onSizeChanged { size ->
                // tell the widget how much room it has so it can pick the right layout
                val w = (size.width / density.density).toInt()
                val h = (size.height / density.density).toInt()
                if (w > 0 && h > 0) {
                    runCatching {
                        appWidgetManager.updateAppWidgetOptions(
                            appWidgetId,
                            Bundle().apply {
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
                            }
                        )
                    }
                }
            }
    )
}
