package com.omnihome.launcher.ui.home

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.widgets.ExternalAndroidWidgetCard
import com.omnihome.launcher.ui.widgets.ReadyMadeWidgetCard
import com.omnihome.launcher.ui.widgets.WidgyWidgetCanvas

@Composable
fun HomeWidgetPlacementItem(
    placement: HomeWidgetPlacement,
    settings: LauncherSettings,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    appWidgetManager: AppWidgetManager,
    appWidgetHost: AppWidgetHost,
    editMode: Boolean,
    onRemove: () -> Unit,
    onToggleTodo: (String) -> Unit,
    onAddTodo: (String) -> Unit,
    onTapAction: (GestureAction, String?) -> Unit,
    onOpenMediaApp: (String?) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .offset(
                x = if (settings.enableSubgridPositioning) (placement.subgridOffsetX * 12).dp else 0.dp,
                y = if (settings.enableSubgridPositioning) (placement.subgridOffsetY * 12).dp else 0.dp
            )
    ) {
        when {
            placement.readyKind != null -> {
                ReadyMadeWidgetCard(
                    kind = placement.readyKind,
                    telemetry = telemetry,
                    media = media,
                    settings = settings,
                    onToggleTodo = onToggleTodo,
                    onAddTodo = onAddTodo,
                    onOpenMediaApp = onOpenMediaApp,
                    onEditNote = {}
                )
            }
            placement.customWidgyId != null -> {
                val cfg = settings.customWidgyConfigs.firstOrNull { it.id == placement.customWidgyId }
                if (cfg != null) {
                    WidgyWidgetCanvas(
                        config = cfg,
                        telemetry = telemetry,
                        media = media,
                        onTapAction = onTapAction
                    )
                }
            }
            placement.appWidgetId != null -> {
                ExternalAndroidWidgetCard(
                    appWidgetId = placement.appWidgetId,
                    appWidgetManager = appWidgetManager,
                    appWidgetHost = appWidgetHost,
                    spanRows = placement.spanRows
                )
            }
        }

        if (editMode) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color(0xD9EF4444))
                    .clickable(onClick = onRemove)
            ) {
                Icon(Icons.Rounded.Close, "Remove Widget", tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
    }
}
