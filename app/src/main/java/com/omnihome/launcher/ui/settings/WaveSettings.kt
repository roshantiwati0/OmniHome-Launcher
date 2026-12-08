package com.omnihome.launcher.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

/**
 * Settings of the Wave style (favourites list with the alphabet on the edge).
 * It adds its cards straight into the Home tab of the settings screen.
 */
@Composable
fun WaveSettingsSection(vm: MainViewModel, settings: LauncherSettings) {
    val cfg = settings.wave
    val appMap by vm.appMap.collectAsState()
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
    }

    SectionCard("Top of the Wave home") {
        SwitchRow("Date", cfg.showDate) { on -> set { it.copy(showDate = on) } }
        SwitchRow("Clock", cfg.showClock) { on -> set { it.copy(showClock = on) } }
        SwitchRow("Weather", cfg.showWeather) { on -> set { it.copy(showWeather = on) } }
        SwitchRow("Battery", cfg.showBattery) { on -> set { it.copy(showBattery = on) } }
        SwitchRow("Next alarm", cfg.showAlarm) { on -> set { it.copy(showAlarm = on) } }
        SwitchRow("Next calendar event", cfg.showCalendar) { on -> set { it.copy(showCalendar = on) } }
        SwitchRow("Music controls", cfg.showMedia, "Shows while something is playing") { on -> set { it.copy(showMedia = on) } }
        SwitchRow(
            "Stack the widgets", cfg.widgetStack,
            "All widgets share one place, swipe sideways to change. Off shows the first two under each other."
        ) { on -> set { it.copy(widgetStack = on) } }
        ClickRow("Add a widget", "It goes above your favourites") {
            vm.setSettingsOpen(false)
            vm.openWidgetPicker(false)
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
                "\"Second app\" opens the app you set under Hold > Edit > Swipe up on icon.",
            color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )
        SwitchRow("Round button in the corner", cfg.showButton, "Hold it for quick actions") { on -> set { it.copy(showButton = on) } }
        ChoiceRow("Tap on the round button", WaveButtonTap.entries, cfg.buttonTap, { it.title }) { v ->
            set { it.copy(buttonTap = v) }
        }
        SwitchRow("Search also finds people", cfg.searchContacts, "Needs the Contacts permission") { on ->
            set { it.copy(searchContacts = on) }
        }
    }

    if (cfg.popups.isNotEmpty()) {
        SectionCard("Pop-ups with a folder or widget") {
            cfg.popups.forEach { p ->
                val name = appMap[p.appKey]?.displayName ?: p.appKey.substringBefore("/")
                val parts = buildList {
                    if (p.folderKeys.isNotEmpty()) add("${p.folderKeys.size} apps")
                    if (p.widgetId != null) add("1 widget")
                }.joinToString(", ")
                ClickRow(name, "$parts. Tap to empty this pop-up.", titleColor = Color.White) {
                    set { c -> c.copy(popups = c.popups.filterNot { it.appKey == p.appKey }) }
                }
            }
        }
    }
}
