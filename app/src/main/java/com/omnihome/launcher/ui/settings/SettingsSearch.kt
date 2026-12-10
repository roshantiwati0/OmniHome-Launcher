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
    val tabIndex: Int
)

/** Search index spanning every OmniHome settings tab (tabs 0..7). */
object SettingsSearchIndex {
    val allEntries = listOf(
        // Tab 0: Style
        SettingSearchEntry("Home mode / launcher style", "nova ios smart wave list grid mode style", "Style", 0),
        // Tab 1: Customize
        SettingSearchEntry("Icons: size, shape, look & hide names", "icon size shape badge monochrome tinted clear glass hide names labels", "Customize", 1),
        SettingSearchEntry("Home screen grid columns & rows", "columns rows side padding subgrid infinite scroll", "Customize", 1),
        SettingSearchEntry("Dock style, size, radius & icons", "dock capsule bar transparent icons drawer button overlay padding", "Customize", 1),
        SettingSearchEntry("Home screen page transitions", "transition cube stack tablet zoom wheel flip fade carousel scroll effect", "Customize", 1),
        SettingSearchEntry("App open & close animations", "opening closing animation spring zoom clip reveal scale speed haptics reduce motion", "Customize", 1),
        SettingSearchEntry("Folders, glass & appearance", "folder style liquid glass theme light dark drawer layout", "Customize", 1),
        SettingSearchEntry("Style-specific layout options", "nova smart wave ios categories feeds", "Customize", 1),
        SettingSearchEntry("Workbench multi-window workspace", "split screen freeform multi window sets", "Customize", 1),
        // Tab 2: Wallpapers
        SettingSearchEntry("Appearance: Light, Dark or Auto", "theme light dark auto day night wallpaper colors", "Wallpapers", 2),
        SettingSearchEntry("Liquid Glass look", "glass translucent dock folders widgets blur frosted", "Wallpapers", 2),
        SettingSearchEntry("Icon style & icon packs", "themed icons tinted glass original icon pack default", "Wallpapers", 2),
        SettingSearchEntry("Launcher & Dot Matrix font", "font dot matrix rounded serif monospace casual", "Wallpapers", 2),
        SettingSearchEntry("Wallpaper sets", "wallpaper theme folder style widget preset combo", "Wallpapers", 2),
        SettingSearchEntry("Wallpaper slideshow", "wallpaper slideshow rotate photos album interval unlock next parallax", "Wallpapers", 2),
        SettingSearchEntry("Day & night wallpaper", "sunrise sunset automatic wallpaper schedule", "Wallpapers", 2),
        SettingSearchEntry("Per-page wallpapers", "different wallpaper per home screen page", "Wallpapers", 2),
        SettingSearchEntry("Live wallpaper", "animated aurora parallax live wallpaper service", "Wallpapers", 2),
        SettingSearchEntry("Accent colour, dim & blur", "wallpaper colour override dim blur intensity", "Wallpapers", 2),
        // Tab 3: Gestures
        SettingSearchEntry("Home gestures", "double tap swipe up down pinch two finger home button workbench", "Gestures", 3),
        SettingSearchEntry("Choose app for gesture", "gesture open app launch custom app slot", "Gestures", 3),
        SettingSearchEntry("Shake gesture", "shake phone motion accelerometer hotkey gesture", "Gestures", 3),
        SettingSearchEntry("Volume button hotkeys", "volume up down hold hardware button key gesture", "Gestures", 3),
        SettingSearchEntry("Edge panel handle & tabs", "sidebar swipe edge contacts apps shortcuts todo handle color size", "Gestures", 3),
        // Tab 4: Extras
        SettingSearchEntry("Dynamic Island & Control Center", "island quick settings overlay", "Extras", 4),
        SettingSearchEntry("Routines (time, days, earphones)", "automation rules headphones bluetooth schedule focus work", "Extras", 4),
        SettingSearchEntry("Saved home layouts", "snapshots backup switch layout save restore", "Extras", 4),
        SettingSearchEntry("Focus / hidden home pages", "hide pages work focus pages", "Extras", 4),
        SettingSearchEntry("Lock-style launcher page", "big clock alarm music notifications photo lock page", "Extras", 4),
        SettingSearchEntry("One-hand mode", "reachability lower screen thumb mode", "Extras", 4),
        SettingSearchEntry("Landscape home screen", "rotation orientation horizontal", "Extras", 4),
        SettingSearchEntry("Web search engine", "google duckduckgo bing brave startpage ecosia", "Extras", 4),
        // Tab 5: Privacy
        SettingSearchEntry("Hidden & locked apps PIN / biometrics", "vault fingerprint pin hide lock app", "Privacy", 5),
        SettingSearchEntry("Hide notification message text", "hide notification previews message body text redact lock privacy", "Privacy", 5),
        // Tab 6: Permissions
        SettingSearchEntry("Permissions", "notifications calendar recognition location contacts overlay usage stats", "Permissions", 6),
        // Tab 7: Update & backup
        SettingSearchEntry("Export & import backup file", "json restore reset all settings", "Update & backup", 7),
        SettingSearchEntry("Updates & about OmniHome", "version about reset onboarding", "Update & backup", 7)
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