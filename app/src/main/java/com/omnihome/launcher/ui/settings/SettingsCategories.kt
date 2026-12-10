package com.omnihome.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.LauncherSettings

enum class SettingsCategory(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val badgeColorHex: Long
) {
    LAUNCHER_STYLE(
        id = "style",
        title = "Launcher style",
        description = "Switch between Nova, Smart, Wave, or iOS",
        icon = Icons.Rounded.Style,
        badgeColorHex = 0xFF0A84FF
    ),
    HOME_SCREEN(
        id = "home_screen",
        title = "Home screen",
        description = "Grid size, dock, pages, transitions & bar visibility",
        icon = Icons.Rounded.Home,
        badgeColorHex = 0xFF34C759
    ),
    ICONS(
        id = "icons",
        title = "Icons",
        description = "Size, shape, icon look, packs, names & badges",
        icon = Icons.Rounded.Apps,
        badgeColorHex = 0xFF5E5CE6
    ),
    APP_DRAWER_FOLDERS(
        id = "drawer_folders",
        title = "App drawer & folders",
        description = "Drawer layout, columns, folder style & Nova tabs",
        icon = Icons.Rounded.Folder,
        badgeColorHex = 0xFFFF9500
    ),
    THEME_GLASS(
        id = "theme_glass",
        title = "Theme & glass",
        description = "Light/dark look, Liquid Glass, panels, fonts & accent",
        icon = Icons.Rounded.Palette,
        badgeColorHex = 0xFFBF5AF2
    ),
    WALLPAPERS(
        id = "wallpapers",
        title = "Wallpapers",
        description = "Sets, slideshow, day/night, dim & panel blur",
        icon = Icons.Rounded.Wallpaper,
        badgeColorHex = 0xFF00C7BE
    ),
    ANIMATIONS(
        id = "animations",
        title = "Animations",
        description = "App open & close effects, speed & interactive preview",
        icon = Icons.Rounded.PlayCircle,
        badgeColorHex = 0xFFFF375F
    ),
    WIDGETS_STUDIO(
        id = "widgets",
        title = "Widgets & Studio",
        description = "Built-in widgets, picker & custom card studio",
        icon = Icons.Rounded.Widgets,
        badgeColorHex = 0xFFFF9F0A
    ),
    WORKBENCH(
        id = "workbench",
        title = "Workbench",
        description = "Multi-window split sets & freeform workspace",
        icon = Icons.Rounded.Layers,
        badgeColorHex = 0xFF32ADE6
    ),
    GESTURES_EDGE(
        id = "gestures_edge",
        title = "Gestures & Edge",
        description = "Screen swipes, shake, volume keys & edge panel",
        icon = Icons.Rounded.TouchApp,
        badgeColorHex = 0xFF30D158
    ),
    ROUTINES_LAYOUTS(
        id = "routines_layouts",
        title = "Routines & layouts",
        description = "Schedules, saved snapshots, one-hand & search engine",
        icon = Icons.Rounded.Schedule,
        badgeColorHex = 0xFF64D2FF
    ),
    STYLE_SPECIFIC(
        id = "style_specific",
        title = "Style-specific",
        description = "Nova, Smart, Wave and iOS options",
        icon = Icons.Rounded.Tune,
        badgeColorHex = 0xFFA2845E
    ),
    PRIVACY_LOCK(
        id = "privacy",
        title = "Privacy & lock",
        description = "Hidden vault, locked apps, PIN & notification text",
        icon = Icons.Rounded.Lock,
        badgeColorHex = 0xFFFF453A
    ),
    PERMISSIONS(
        id = "permissions",
        title = "Permissions",
        description = "Default home, notifications, location & Accessibility",
        icon = Icons.Rounded.CheckCircle,
        badgeColorHex = 0xFF34C759
    ),
    BACKUP_UPDATES_ABOUT(
        id = "backup_about",
        title = "Backup, updates & about",
        description = "App updates, JSON backup/restore, reset & version",
        icon = Icons.Rounded.Refresh,
        badgeColorHex = 0xFF8E8E93
    )
}

fun resolveSettingsCategory(categoryId: String?, legacyTabIndex: Int): SettingsCategory? {
    if (!categoryId.isNullOrBlank()) {
        if (categoryId.startsWith("style_")) return SettingsCategory.STYLE_SPECIFIC
        SettingsCategory.entries.firstOrNull { it.id == categoryId }?.let { return it }
    }
    if (legacyTabIndex > 0) {
        return when (legacyTabIndex) {
            1 -> SettingsCategory.HOME_SCREEN
            2 -> SettingsCategory.WALLPAPERS
            3 -> SettingsCategory.GESTURES_EDGE
            4 -> SettingsCategory.ROUTINES_LAYOUTS
            5 -> SettingsCategory.PRIVACY_LOCK
            6 -> SettingsCategory.PERMISSIONS
            else -> SettingsCategory.BACKUP_UPDATES_ABOUT
        }
    }
    return null
}

fun resolveInitialStyleMode(categoryId: String?): HomeMode? = when (categoryId) {
    "style_nova" -> HomeMode.GRID
    "style_smart" -> HomeMode.SMART
    "style_wave" -> HomeMode.WAVE
    "style_ios" -> HomeMode.IOS
    else -> null
}

@Composable
fun SettingsCategoryList(
    settings: LauncherSettings,
    onSelectCategory: (SettingsCategory) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsCategory.entries.forEach { category ->
            val badge = when (category) {
                SettingsCategory.LAUNCHER_STYLE -> settings.homeMode.title
                SettingsCategory.WORKBENCH -> "${settings.workbenchSets.size} sets"
                SettingsCategory.PRIVACY_LOCK -> {
                    val locked = settings.appOverrides.values.count { it.isLocked || it.isHidden }
                    if (locked > 0) "$locked protected" else null
                }
                else -> null
            }
            SettingsCategoryRow(category = category, trailingBadge = badge) {
                onSelectCategory(category)
            }
        }
    }
}

@Composable
private fun SettingsCategoryRow(
    category: SettingsCategory,
    trailingBadge: String?,
    onClick: () -> Unit
) {
    val accent = Color(category.badgeColorHex)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF151824))
            .border(1.dp, Color(0x16FFFFFF), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.22f))
        ) {
            Icon(category.icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                category.title,
                color = Color.White,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                category.description,
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp)
            )
        }
        if (trailingBadge != null) {
            Text(
                trailingBadge,
                color = Color(0xFFCBD5E1),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clip(CircleShape)
                    .background(Color(0x1AFFFFFF))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Rounded.ChevronRight, null, tint = Color(0xFF64748B), modifier = Modifier.size(20.dp))
    }
}
