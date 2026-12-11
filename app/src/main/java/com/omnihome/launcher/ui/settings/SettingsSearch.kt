package com.omnihome.launcher.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.ui.components.SectionCard

data class SettingSearchEntry(
    val title: String,
    val keywords: String,
    val categoryName: String,
    val tabIndex: Int,
    val category: SettingsCategory = resolveSettingsCategory(null, tabIndex) ?: SettingsCategory.LAUNCHER_STYLE
)

/** Search index spanning all 15 Settings categories (while keeping legacy 0..7 tab indices intact). */
object SettingsSearchIndex {
    val allEntries = listOf(
        // Category 1: Launcher style
        SettingSearchEntry("Home mode / launcher style", "nova ios smart wave list grid mode style switch", "Launcher style", 0, SettingsCategory.LAUNCHER_STYLE),
        // Category 2: Home screen
        SettingSearchEntry("Home screen grid columns & rows", "columns rows side padding subgrid infinite scroll", "Home screen", 1, SettingsCategory.HOME_SCREEN),
        SettingSearchEntry("Dock style, size, radius & icons", "dock capsule bar transparent icons drawer button overlay padding", "Home screen", 1, SettingsCategory.HOME_SCREEN),
        SettingSearchEntry("Home screen page transitions", "transition cube stack tablet zoom wheel flip fade carousel scroll effect", "Home screen", 1, SettingsCategory.HOME_SCREEN),
        SettingSearchEntry("Hide status and navigation bars", "immersive fullscreen hide bars screen", "Home screen", 4, SettingsCategory.HOME_SCREEN),
        // Category 3: Icons
        SettingSearchEntry("Icons: size, shape, look & hide names", "icon size shape badge monochrome tinted clear glass hide names labels", "Icons", 1, SettingsCategory.ICONS),
        SettingSearchEntry("Icon shape and icon packs", "themed icons tinted glass original icon pack default", "Icons", 2, SettingsCategory.ICONS),
        // Category 4: App drawer & folders
        SettingSearchEntry("Folders & app drawer", "folder style drawer layout columns tabs", "App drawer & folders", 1, SettingsCategory.APP_DRAWER_FOLDERS),
        // Category 5: Theme & glass
        SettingSearchEntry("Appearance: Light, Dark or Auto", "theme light dark auto day night wallpaper colors", "Theme & glass", 2, SettingsCategory.THEME_GLASS),
        SettingSearchEntry("Liquid Glass look", "glass translucent dock folders widgets blur frosted", "Theme & glass", 2, SettingsCategory.THEME_GLASS),
        SettingSearchEntry("Launcher & label font", "font dot matrix rounded serif monospace casual", "Theme & glass", 2, SettingsCategory.THEME_GLASS),
        SettingSearchEntry("Accent colour & ready themes", "wallpaper colour override highlight theme pack", "Theme & glass", 2, SettingsCategory.THEME_GLASS),
        // Category 6: Wallpapers
        SettingSearchEntry("Wallpaper picker, dim & blur", "wallpaper dim darken blur behind panels", "Wallpapers", 2, SettingsCategory.WALLPAPERS),
        SettingSearchEntry("Wallpaper sets", "wallpaper theme folder style widget preset combo", "Wallpapers", 2, SettingsCategory.WALLPAPERS),
        SettingSearchEntry("Wallpaper slideshow", "wallpaper slideshow rotate photos album interval unlock next parallax", "Wallpapers", 2, SettingsCategory.WALLPAPERS),
        SettingSearchEntry("Day & night wallpaper", "sunrise sunset automatic wallpaper schedule", "Wallpapers", 2, SettingsCategory.WALLPAPERS),
        SettingSearchEntry("Per-page wallpapers", "different wallpaper per home screen page", "Wallpapers", 2, SettingsCategory.WALLPAPERS),
        SettingSearchEntry("Live wallpaper", "animated aurora parallax live wallpaper service", "Wallpapers", 2, SettingsCategory.WALLPAPERS),
        // Category 7: Animations
        SettingSearchEntry("App open & close animations", "opening closing animation spring zoom clip reveal scale speed haptics reduce motion preview", "Animations", 1, SettingsCategory.ANIMATIONS),
        // Category 8: Widgets & Studio
        SettingSearchEntry("Widgets & Widget Studio", "widget picker studio custom card widgy", "Widgets & Studio", 4, SettingsCategory.WIDGETS_STUDIO),
        // Category 9: Workbench
        SettingSearchEntry("Workbench handle & edge strip", "workbench handle strip side height in all apps split screen freeform multi window sets", "Workbench", 1, SettingsCategory.WORKBENCH),
        // Category 10: Gestures & Edge
        SettingSearchEntry("Home gestures", "double tap swipe up down pinch two finger home button workbench", "Gestures & Edge", 3, SettingsCategory.GESTURES_EDGE),
        SettingSearchEntry("Choose app for gesture", "gesture open app launch custom app slot", "Gestures & Edge", 3, SettingsCategory.GESTURES_EDGE),
        SettingSearchEntry("Shake gesture", "shake phone motion accelerometer hotkey gesture", "Gestures & Edge", 3, SettingsCategory.GESTURES_EDGE),
        SettingSearchEntry("Volume button hotkeys", "volume up down hold hardware button key gesture", "Gestures & Edge", 3, SettingsCategory.GESTURES_EDGE),
        SettingSearchEntry("Edge panel handle & tabs", "sidebar swipe edge contacts apps shortcuts todo handle color size", "Gestures & Edge", 3, SettingsCategory.GESTURES_EDGE),
        // Category 11: Routines & layouts
        SettingSearchEntry("Routines (time, days, earphones)", "automation rules headphones bluetooth schedule focus work", "Routines & layouts", 4, SettingsCategory.ROUTINES_LAYOUTS),
        SettingSearchEntry("Saved home layouts", "snapshots backup switch layout save restore", "Routines & layouts", 4, SettingsCategory.ROUTINES_LAYOUTS),
        SettingSearchEntry("Focus / hidden home pages", "hide pages work focus pages", "Routines & layouts", 4, SettingsCategory.ROUTINES_LAYOUTS),
        SettingSearchEntry("Lock-style launcher page", "big clock alarm music notifications photo lock page", "Routines & layouts", 4, SettingsCategory.ROUTINES_LAYOUTS),
        SettingSearchEntry("One-hand mode", "reachability lower screen thumb mode", "Routines & layouts", 4, SettingsCategory.ROUTINES_LAYOUTS),
        SettingSearchEntry("Landscape home screen", "rotation orientation horizontal", "Routines & layouts", 4, SettingsCategory.ROUTINES_LAYOUTS),
        SettingSearchEntry("Web search engine", "google duckduckgo bing brave startpage ecosia", "Routines & layouts", 4, SettingsCategory.ROUTINES_LAYOUTS),
        // Category 12: Style-specific
        SettingSearchEntry("Nova, Smart, Wave & iOS options", "nova smart wave ios categories feeds app library", "Style-specific", 1, SettingsCategory.STYLE_SPECIFIC),
        SettingSearchEntry("Dynamic Island, Control Center & AssistiveTouch", "island quick settings assistive floating overlay", "Style-specific", 4, SettingsCategory.STYLE_SPECIFIC),
        // Category 13: Privacy & lock
        SettingSearchEntry("Hidden & locked apps PIN / biometrics", "vault fingerprint pin hide lock app", "Privacy & lock", 5, SettingsCategory.PRIVACY_LOCK),
        SettingSearchEntry("Hide notification message text", "hide notification previews message body text redact lock privacy", "Privacy & lock", 5, SettingsCategory.PRIVACY_LOCK),
        // Category 14: Permissions
        SettingSearchEntry("Permissions", "notifications calendar recognition location contacts overlay usage stats accessibility", "Permissions", 6, SettingsCategory.PERMISSIONS),
        // Category 15: Backup, updates & about
        SettingSearchEntry("Export & import backup file", "json restore reset all settings", "Backup, updates & about", 7, SettingsCategory.BACKUP_UPDATES_ABOUT),
        SettingSearchEntry("Updates & about OmniHome", "version about reset quick tips", "Backup, updates & about", 7, SettingsCategory.BACKUP_UPDATES_ABOUT)
    )

    fun filter(query: String): List<SettingSearchEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return allEntries.filter {
            it.title.lowercase().contains(q) ||
                it.keywords.lowercase().contains(q) ||
                it.categoryName.lowercase().contains(q)
        }
    }
}

@Composable
fun SettingsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                }
            }
        },
        placeholder = { Text("Search settings (e.g. glass, edge, routine)") },
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun SettingsSearchResults(
    query: String,
    onSelectEntry: (SettingSearchEntry) -> Unit
) {
    val hits = remember(query) { SettingsSearchIndex.filter(query) }
    SectionCard("Results (${hits.size})") {
        if (hits.isEmpty()) {
            Text(
                text = "No matching settings for \"$query\".",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                modifier = Modifier.padding(16.dp)
            )
        } else {
            hits.forEachIndexed { idx, entry ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectEntry(entry) }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(entry.categoryName, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (idx < hits.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}
