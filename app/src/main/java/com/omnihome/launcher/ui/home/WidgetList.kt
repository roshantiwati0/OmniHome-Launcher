package com.omnihome.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.WidgetMenuRequest
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.LayoutSeeder
import com.omnihome.launcher.ui.components.AnchoredPopup
import com.omnihome.launcher.ui.components.BoundsHolder
import com.omnihome.launcher.ui.components.MenuDivider
import com.omnihome.launcher.ui.components.MenuHeader
import com.omnihome.launcher.ui.components.MenuRow
import com.omnihome.launcher.ui.components.longPressOverChildren
import com.omnihome.launcher.ui.widgets.WidgetView
import com.omnihome.launcher.ui.widgets.listHeight

/**
 * Widgets stacked one under another, as on the Smart Launcher widget page,
 * the iOS Today view and the top of the Niagara list. Long press opens a small menu.
 */
@Composable
fun WidgetColumn(
    widgetIds: List<String>,
    settings: LauncherSettings,
    vm: MainViewModel,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier) {
        widgetIds.forEach { id ->
            val widget = settings.widgets.firstOrNull { it.id == id } ?: return@forEach
            key(id) {
                val bounds = remember { BoundsHolder() }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(widget.listHeight(settings.customWidgyConfigs))
                        .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
                        .longPressOverChildren(id) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            vm.showWidgetMenu(WidgetMenuRequest(id, bounds.rect))
                        }
                ) {
                    WidgetView(widget, vm, Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
fun AddWidgetButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0x33FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

/** Menu for a widget that lives in a list rather than on the grid. */
@Composable
fun WidgetListMenuOverlay(vm: MainViewModel) {
    val request by vm.widgetMenu.collectAsState()
    val settings by vm.settings.collectAsState()
    val req = request ?: return
    val widget = settings.widgets.firstOrNull { it.id == req.widgetId }
    val close = { vm.dismissWidgetMenu() }
    AnchoredPopup(anchor = req.anchor, onDismiss = close) {
        val name = when {
            widget?.readyKind != null -> widget.readyKind.title
            widget?.widgyId != null -> settings.customWidgyConfigs.firstOrNull { it.id == widget.widgyId }?.name ?: "Custom widget"
            else -> "Widget"
        }
        MenuHeader(name)
        if (widget?.readyKind != null) {
            MenuRow(Icons.Rounded.Palette, "Edit widget") {
                vm.setEditingWidget(req.widgetId)
                close()
            }
            MenuRow(Icons.Rounded.Add, "Duplicate") {
                vm.addWidget(
                    widget.copy(id = LayoutSeeder.newId("w")),
                    2, 2,
                    req.widgetId in settings.iosTodayWidgetIds
                )
                close()
            }
        } else if (widget?.widgyId != null) {
            MenuRow(Icons.Rounded.Brush, "Open in designer") {
                vm.setStudioOpen(true)
                close()
            }
        }
        MenuRow(Icons.Rounded.ArrowUpward, "Move up") {
            vm.moveListWidget(req.widgetId, -1)
            close()
        }
        MenuRow(Icons.Rounded.ArrowDownward, "Move down") {
            vm.moveListWidget(req.widgetId, 1)
            close()
        }
        MenuDivider()
        MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove widget", tint = Color(0xFFFF6B6B)) {
            vm.removeWidget(req.widgetId)
            close()
        }
    }
}
