package com.omnihome.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.WaveAlign
import com.omnihome.launcher.data.model.WaveButtonTap
import com.omnihome.launcher.data.model.WaveConfig
import com.omnihome.launcher.data.model.WaveIconLook
import com.omnihome.launcher.data.model.WaveSwipeAction
import com.omnihome.launcher.data.model.WidgetFont
import com.omnihome.launcher.ui.components.ChoiceRow
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.components.SwitchRow
import com.omnihome.launcher.ui.home.wave.DefaultWaveQuickActionIds
import com.omnihome.launcher.ui.home.wave.WaveQuickActionOption
import com.omnihome.launcher.ui.home.wave.waveWidgetHeight
import com.omnihome.launcher.ui.home.wave.waveWidgetName
import kotlin.math.roundToInt

/**
 * Settings of the Wave style (favourites list with the alphabet on the edge).
 * It adds its cards straight into the Home tab of the settings screen.
 */
@Composable
fun WaveSettingsSection(vm: MainViewModel, settings: LauncherSettings) {
    val cfg = settings.wave
    val appMap by vm.appMap.collectAsState()
    var editingQuickActions by remember { mutableStateOf(false) }
    fun set(transform: (WaveConfig) -> WaveConfig) = vm.updateSettings { it.copy(wave = transform(it.wave)) }

    SectionCard("Wave list") {
        ChoiceRow("Names on the", WaveAlign.entries, cfg.align, { it.title }) { v -> set { it.copy(align = v) } }
        SwitchRow("Alphabet on the left edge", cfg.alphabetOnLeft, "For the left thumb. Off keeps it on the right.") { on ->
            set { it.copy(alphabetOnLeft = on) }
        }
        ChoiceRow("Font", WidgetFont.entries, cfg.font, { it.title }) { v -> set { it.copy(font = v) } }
        ChoiceRow("Text size", listOf(80, 90, 100, 110, 120, 130), cfg.textSizePercent, { "$it%" }) { v ->
            set { it.copy(textSizePercent = v) }
        }
        ChoiceRow("Space between names", listOf(5, 7, 9, 12, 15), cfg.rowSpacingDp, { "$it" }) { v ->
            set { it.copy(rowSpacingDp = v) }
        }
        SwitchRow("App icons in the list", settings.waveShowIcons, "Off shows names only") { on ->
            vm.updateSettings { it.copy(waveShowIcons = on) }
        }
        ChoiceRow("Icon colours", WaveIconLook.entries, cfg.iconLook, { it.title }) { v -> set { it.copy(iconLook = v) } }
        SwitchRow(
            "Use the highlight colour", cfg.accentHighlights,
            "Dots, the letter under your finger and the round button take the wallpaper or theme colour"
        ) { on -> set { it.copy(accentHighlights = on) } }
        SwitchRow("Big letter bubble while sliding", cfg.letterBubble) { on -> set { it.copy(letterBubble = on) } }
        SwitchRow("Vibrate on each letter", cfg.letterHaptics) { on -> set { it.copy(letterHaptics = on) } }
        SwitchRow("Tap edge letter to open first app", cfg.directAlphabetLaunch, "Launches straight away on release") { on ->
            set { it.copy(directAlphabetLaunch = on) }
        }
    }

    SectionCard("Top of the Wave home") {
        SwitchRow("Date", cfg.showDate) { on -> set { it.copy(showDate = on) } }
        SwitchRow("Clock", cfg.showClock) { on -> set { it.copy(showClock = on) } }
        SwitchRow("Weather", cfg.showWeather) { on -> set { it.copy(showWeather = on) } }
        SwitchRow("Battery", cfg.showBattery) { on -> set { it.copy(showBattery = on) } }
        if (cfg.showBattery) {
            PermissionRows(vm, AllPermissionItems.filter { it.kind == "bluetooth" })
        }
        SwitchRow("Next alarm", cfg.showAlarm) { on -> set { it.copy(showAlarm = on) } }
        SwitchRow("Next calendar event", cfg.showCalendar) { on -> set { it.copy(showCalendar = on) } }
        SwitchRow("Music controls", cfg.showMedia, "Shows while something is playing") { on -> set { it.copy(showMedia = on) } }
        SwitchRow(
            "Stack the widgets", cfg.widgetStack,
            "All widgets share one place, swipe sideways to change. Off shows all widgets under each other."
        ) { on -> set { it.copy(widgetStack = on) } }
        ClickRow("Add a widget", "It goes above your favourites") {
            vm.setSettingsOpen(false)
            vm.openWidgetPicker(false)
        }
        val waveWidgets = settings.niagaraWidgetIds.mapNotNull { id -> settings.widgets.firstOrNull { it.id == id } }
        if (waveWidgets.isNotEmpty()) {
            Text(
                "Wave widget heights",
                color = Color(0xFF94A3B8), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp)
            )
            waveWidgets.forEach { w ->
                val customDp = cfg.widgetHeights[w.id]
                val curDp = waveWidgetHeight(w, settings, stacked = false).value.roundToInt()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(waveWidgetName(w, settings), color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (customDp != null) "${curDp} dp (custom)" else "Auto (${curDp} dp)",
                            color = Color(0xFF94A3B8), fontSize = 12.sp
                        )
                    }
                    Icon(
                        Icons.Rounded.Remove, "Shorter", tint = Color.White,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0x1FFFFFFF))
                            .clickable {
                                set { c -> c.copy(widgetHeights = c.widgetHeights + (w.id to (curDp - 20).coerceAtLeast(60))) }
                            }
                            .padding(6.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.Rounded.Add, "Taller", tint = Color.White,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0x1FFFFFFF))
                            .clickable {
                                set { c -> c.copy(widgetHeights = c.widgetHeights + (w.id to (curDp + 20).coerceAtMost(360))) }
                            }
                            .padding(6.dp)
                    )
                    if (customDp != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Auto",
                            color = Color(0xFF93C5FD),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x1FFFFFFF))
                                .clickable { set { c -> c.copy(widgetHeights = c.widgetHeights - w.id) } }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }

    SectionCard("Notifications in the list") {
        SwitchRow(
            "Only a dot", settings.minimalDotsInWaveMode,
            "Hides the notification text under the app name"
        ) { on -> vm.updateSettings { it.copy(minimalDotsInWaveMode = on) } }
        SwitchRow(
            "Sum up several notifications", cfg.notificationSummaries,
            "One line such as \"3 new: Asha, Ravi\" instead of only the newest"
        ) { on -> set { it.copy(notificationSummaries = on) } }
        if (cfg.mutedNotificationPackages.isNotEmpty()) {
            ClickRow(
                "Show hidden notifications again",
                "You hid the notifications of ${cfg.mutedNotificationPackages.size} app(s) from the list",
            ) { set { it.copy(mutedNotificationPackages = emptyList()) } }
        }
        PermissionRows(vm, AllPermissionItems.filter { it.kind == "notification_access" })
    }

    SectionCard("Swipes, button and search") {
        ChoiceRow("Swipe right on a name", WaveSwipeAction.entries, cfg.swipeRight, { it.title }) { v ->
            set { it.copy(swipeRight = v) }
        }
        ChoiceRow("Swipe left on a name", WaveSwipeAction.entries, cfg.swipeLeft, { it.title }) { v ->
            set { it.copy(swipeLeft = v) }
        }
        Text(
            "The pop-up shows the app's notifications with reply, its shortcuts, and the folder and widget you put in it. " +
                "\"Second app\" opens the app you set under Hold > Edit > Swipe up on icon. " +
                "\"App shortcut\" runs the shortcut you pick inside that app's pop-up.",
            color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )
        SwitchRow("Round button in the corner", cfg.showButton, "Hold it for quick actions") { on -> set { it.copy(showButton = on) } }
        ChoiceRow("Tap on the round button", WaveButtonTap.entries, cfg.buttonTap, { it.title }) { v ->
            set { it.copy(buttonTap = v) }
        }
        val activeQuickIds = cfg.quickActions.ifEmpty { DefaultWaveQuickActionIds }
        ClickRow(
            "Quick actions menu",
            subtitle = "Choose and order actions in the round button menu",
            value = "${activeQuickIds.size} actions"
        ) { editingQuickActions = true }
        SwitchRow("Search also finds people", cfg.searchContacts, "Needs the Contacts permission") { on ->
            set { it.copy(searchContacts = on) }
        }
        SwitchRow("Prompt for hidden apps in search", cfg.showSearchHiddenPrompt) { on ->
            set { it.copy(showSearchHiddenPrompt = on) }
        }
        SwitchRow("Screen time under favourites", cfg.showScreenTime, "Needs App usage access") { on ->
            set { it.copy(showScreenTime = on) }
        }
        if (cfg.showScreenTime) {
            PermissionRows(vm, AllPermissionItems.filter { it.kind == "usage_stats" })
        }
    }

    if (cfg.popups.isNotEmpty()) {
        SectionCard("App pop-ups & swipe shortcuts") {
            cfg.popups.forEach { p ->
                val name = appMap[p.appKey]?.displayName ?: p.appKey.substringBefore("/")
                val parts = buildList {
                    if (p.folderKeys.isNotEmpty()) add("${p.folderKeys.size} apps")
                    if (p.widgetId != null) add("1 widget")
                    if (!p.shortcutId.isNullOrBlank()) add("shortcut: ${p.shortcutLabel ?: p.shortcutId}")
                }.joinToString(", ")
                ClickRow(name, "$parts. Tap to clear this pop-up.", titleColor = Color.White) {
                    set { c -> c.copy(popups = c.popups.filterNot { it.appKey == p.appKey }) }
                }
            }
        }
    }

    if (editingQuickActions) {
        WaveQuickActionsDialog(
            initialIds = cfg.quickActions.ifEmpty { DefaultWaveQuickActionIds },
            onDismiss = { editingQuickActions = false },
            onSave = { next ->
                val stored = if (next == DefaultWaveQuickActionIds) emptyList() else next
                set { it.copy(quickActions = stored) }
                editingQuickActions = false
            }
        )
    }
}

@Composable
private fun WaveQuickActionsDialog(
    initialIds: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var selected by remember(initialIds) {
        mutableStateOf(initialIds.filter { id -> WaveQuickActionOption.entries.any { it.id == id } }.ifEmpty { DefaultWaveQuickActionIds })
    }
    val orderedOptions = remember(selected) {
        val picked = selected.mapNotNull { id -> WaveQuickActionOption.entries.firstOrNull { it.id == id } }
        val rest = WaveQuickActionOption.entries.filter { it.id !in selected }
        picked + rest
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick actions menu", fontSize = 18.sp) },
        text = {
            Column {
                Text(
                    "Selected: ${selected.size}. Use arrows to reorder.",
                    fontSize = 12.sp, color = Color(0xFF94A3B8),
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(orderedOptions, key = { it.id }) { opt ->
                        val isOn = opt.id in selected
                        val idx = selected.indexOf(opt.id)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selected = if (isOn) {
                                        if (selected.size > 1) selected - opt.id else selected
                                    } else {
                                        selected + opt.id
                                    }
                                }
                                .padding(vertical = 4.dp, horizontal = 4.dp)
                        ) {
                            Checkbox(checked = isOn, onCheckedChange = null)
                            Spacer(Modifier.width(8.dp))
                            Icon(opt.icon, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(opt.title, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (isOn) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowUp, "Move up",
                                    tint = if (idx > 0) Color.White else Color(0x44FFFFFF),
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = idx > 0) {
                                            val m = selected.toMutableList()
                                            val item = m.removeAt(idx)
                                            m.add(idx - 1, item)
                                            selected = m
                                        }
                                        .padding(5.dp)
                                )
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown, "Move down",
                                    tint = if (idx < selected.lastIndex) Color.White else Color(0x44FFFFFF),
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = idx < selected.lastIndex) {
                                            val m = selected.toMutableList()
                                            val item = m.removeAt(idx)
                                            m.add(idx + 1, item)
                                            selected = m
                                        }
                                        .padding(5.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selected) }) { Text("Save") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { selected = DefaultWaveQuickActionIds }) { Text("Reset") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
