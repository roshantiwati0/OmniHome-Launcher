package com.omnihome.launcher.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.DefaultAssistiveMenu
import com.omnihome.launcher.data.model.DefaultControlCenterTiles
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.IosAppearance
import com.omnihome.launcher.data.model.IosIconSize
import com.omnihome.launcher.data.model.IosOptions
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.NovaScrollEffect
import com.omnihome.launcher.ui.components.AssistiveAction
import com.omnihome.launcher.ui.components.CcControl
import com.omnihome.launcher.ui.components.ChoiceRow
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.components.SliderRow
import com.omnihome.launcher.ui.components.SwitchRow
import com.omnihome.launcher.ui.components.assistiveActionOf
import com.omnihome.launcher.ui.home.ios.IosRuntime

/** One thing that can be ticked in a list: the stored name and what the user reads. */
private class PickOption(val name: String, val title: String)

/** Tick what you want and move the ticked ones up or down. The order here is the order on screen. */
@Composable
private fun OrderedPickDialog(
    title: String,
    all: List<PickOption>,
    chosen: List<String>,
    max: Int,
    onChange: (List<String>) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val picked = chosen.filter { name -> all.any { it.name == name } }.distinct()
    val rows = picked.mapNotNull { name -> all.firstOrNull { it.name == name } } + all.filter { it.name !in picked }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 18.sp) },
        text = {
            LazyColumn(Modifier.heightIn(max = 440.dp)) {
                items(rows, key = { it.name }) { option ->
                    val index = picked.indexOf(option.name)
                    val on = index >= 0
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = on,
                            onCheckedChange = { want ->
                                if (!want) onChange(picked - option.name)
                                else if (picked.size < max) onChange(picked + option.name)
                            }
                        )
                        Text(option.title, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        if (on) {
                            Icon(
                                Icons.Rounded.KeyboardArrowUp, "Move up",
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = index > 0) {
                                        val list = picked.toMutableList()
                                        list.removeAt(index)
                                        list.add(index - 1, option.name)
                                        onChange(list)
                                    }
                                    .padding(5.dp)
                            )
                            Icon(
                                Icons.Rounded.KeyboardArrowDown, "Move down",
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = index < picked.size - 1) {
                                        val list = picked.toMutableList()
                                        list.removeAt(index)
                                        list.add(index + 1, option.name)
                                        onChange(list)
                                    }
                                    .padding(5.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        dismissButton = { TextButton(onClick = onReset) { Text("Reset") } }
    )
}

/** Choose the one action a tap, double tap or long press of the floating button runs. */
@Composable
private fun ActionPickDialog(title: String, current: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 18.sp) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(AssistiveAction.entries, key = { it.name }) { action ->
                    Text(
                        action.title,
                        fontSize = 15.sp,
                        fontWeight = if (action.name == current) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onPick(action.name) }
                            .padding(horizontal = 8.dp, vertical = 12.dp)
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Settings of the iOS style and of the iPhone extras: island, Control Center, Notification Center, floating button. */
@Composable
fun IosSettingsSection(vm: MainViewModel, settings: LauncherSettings) {
    val o = settings.iosOptions
    fun set(transform: (IosOptions) -> IosOptions) = vm.updateSettings { it.copy(iosOptions = transform(it.iosOptions)) }
    var controlsDialog by remember { mutableStateOf(false) }
    var menuDialog by remember { mutableStateOf(false) }
    // which of the three button gestures is being chosen: "tap", "double", "long"
    var gestureDialog by remember { mutableStateOf<String?>(null) }

    if (settings.homeMode == HomeMode.IOS) {
        SectionCard("iOS home screen") {
            ChoiceRow("Icon size", IosIconSize.entries, o.iconSize, { it.title }) { v -> set { it.copy(iconSize = v) } }
            ChoiceRow("Page turn effect", NovaScrollEffect.entries, o.pageEffect, { it.title }) { v -> set { it.copy(pageEffect = v) } }
            ChoiceRow("Appearance of panels", IosAppearance.entries, o.appearance, { it.title }) { v -> set { it.copy(appearance = v) } }
            ChoiceRow("Page transition", NovaScrollEffect.entries, o.pageEffect, { it.title }) { v -> set { it.copy(pageEffect = v) } }
            SwitchRow("Hide app names", o.hideLabels, "Large icons never show names") { on -> set { it.copy(hideLabels = on) } }
            SwitchRow("Hide page dots", o.hidePageDots) { on -> set { it.copy(hidePageDots = on) } }
            SwitchRow("Custom status bar", o.iosStatusBar, "Clock, network and battery bar at the top") { on ->
                set { it.copy(iosStatusBar = on) }
            }
            SwitchRow("Search button above the dock", o.showSearchPill) { on -> set { it.copy(showSearchPill = on) } }
            SwitchRow("Today view", o.showTodayView, "The page left of the first home page") { on -> set { it.copy(showTodayView = on) } }
            SwitchRow("Suggested apps in Today view", o.todayShowSuggestions) { on -> set { it.copy(todayShowSuggestions = on) } }
            SwitchRow("App Library", o.showAppLibrary, "The page right of the last home page") { on -> set { it.copy(showAppLibrary = on) } }
            SwitchRow("Widget stacks turn by themselves", o.stackSmartRotate, "Hold a widget and choose Make a stack") { on ->
                set { it.copy(stackSmartRotate = on) }
            }
            ClickRow("Wallpapers", "Colour wallpapers, your photo or the phone's picker") {
                vm.setSettingsOpen(false)
                IosRuntime.wallpaperPickerOpen = true
            }
        }
        SectionCard("Notification Center") {
            SwitchRow(
                "OmniHome Notification Center", o.notificationCenterEnabled,
                "Swipe down from the top left. Off opens the phone's own panel."
            ) { on -> set { it.copy(notificationCenterEnabled = on) } }
            SwitchRow("Group by app", o.notificationGroupByApp) { on -> set { it.copy(notificationGroupByApp = on) } }
            SwitchRow("Show message text", o.notificationShowPreviews, "Off shows only which app it is from") { on ->
                set { it.copy(notificationShowPreviews = on) }
            }
        }
    }

    SectionCard("Control Center controls") {
        ClickRow("Choose and order controls", "The first four sit beside the sliders", value = "${o.controlCenterTiles.size}") {
            controlsDialog = true
        }
        SwitchRow("Launcher style switcher", o.controlCenterStyleSwitcher) { on -> set { it.copy(controlCenterStyleSwitcher = on) } }
    }

    SectionCard("Dynamic Island details") {
        SwitchRow("Date and weather when nothing is going on", o.islandIdleInfo) { on -> set { it.copy(islandIdleInfo = on) } }
        SwitchRow("Show new notifications", o.islandShowNotifications) { on -> set { it.copy(islandShowNotifications = on) } }
        SwitchRow("Show charging", o.islandShowCharging) { on -> set { it.copy(islandShowCharging = on) } }
        var offset by remember(o.islandOffsetDp) { mutableFloatStateOf(o.islandOffsetDp.toFloat()) }
        SliderRow(
            "Distance from the top", "${offset.toInt()}", offset, 0f..40f,
            onFinished = { set { it.copy(islandOffsetDp = offset.toInt()) } }
        ) { offset = it }
    }

    SectionCard("AssistiveTouch button") {
        ClickRow("Menu buttons", "Up to nine, in your order", value = "${o.assistiveMenu.size}") { menuDialog = true }
        ClickRow("Single tap", value = assistiveActionOf(o.assistiveSingleTap).title) { gestureDialog = "tap" }
        ClickRow("Double tap", value = assistiveActionOf(o.assistiveDoubleTap).title) { gestureDialog = "double" }
        ClickRow("Long press", value = assistiveActionOf(o.assistiveLongPress).title) { gestureDialog = "long" }
        var opacity by remember(o.assistiveIdleOpacity) { mutableFloatStateOf(o.assistiveIdleOpacity) }
        SliderRow(
            "See-through when not used", "${(opacity * 100).toInt()}%", opacity, 0.15f..1f,
            onFinished = { set { it.copy(assistiveIdleOpacity = opacity) } }
        ) { opacity = it }
        ChoiceRow("Button size", listOf(40, 50, 60, 70), o.assistiveSizeDp, { "$it" }) { v -> set { it.copy(assistiveSizeDp = v) } }
    }

    if (controlsDialog) {
        OrderedPickDialog(
            title = "Control Center controls",
            all = CcControl.entries.map { PickOption(it.name, it.title) },
            chosen = o.controlCenterTiles,
            max = 16,
            onChange = { list -> set { it.copy(controlCenterTiles = list) } },
            onReset = { set { it.copy(controlCenterTiles = DefaultControlCenterTiles) } },
            onDismiss = { controlsDialog = false }
        )
    }
    if (menuDialog) {
        OrderedPickDialog(
            title = "AssistiveTouch menu",
            all = AssistiveAction.entries
                .filter { it != AssistiveAction.NONE && it != AssistiveAction.MENU }
                .map { PickOption(it.name, it.title) },
            chosen = o.assistiveMenu,
            max = 9,
            onChange = { list -> set { it.copy(assistiveMenu = list) } },
            onReset = { set { it.copy(assistiveMenu = DefaultAssistiveMenu) } },
            onDismiss = { menuDialog = false }
        )
    }
    val which = gestureDialog
    if (which != null) {
        ActionPickDialog(
            title = when (which) {
                "tap" -> "Single tap"
                "double" -> "Double tap"
                else -> "Long press"
            },
            current = when (which) {
                "tap" -> o.assistiveSingleTap
                "double" -> o.assistiveDoubleTap
                else -> o.assistiveLongPress
            },
            onPick = { name ->
                when (which) {
                    "tap" -> set { it.copy(assistiveSingleTap = name) }
                    "double" -> set { it.copy(assistiveDoubleTap = name) }
                    else -> set { it.copy(assistiveLongPress = name) }
                }
                gestureDialog = null
            },
            onDismiss = { gestureDialog = null }
        )
    }
}
