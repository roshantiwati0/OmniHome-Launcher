package com.omnihome.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.ui.look.omniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniTokens

enum class LauncherPageKind { SETTINGS, STYLE, THEME, WORKBENCH, STUDIO }

data class LauncherPageSearchHit(
    val kind: LauncherPageKind,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val keywords: List<String>
)

private val launcherPages = listOf(
    LauncherPageSearchHit(
        kind = LauncherPageKind.SETTINGS,
        title = "OmniHome Settings",
        subtitle = "Open launcher settings & preferences",
        icon = Icons.Rounded.Settings,
        keywords = listOf("settings", "omnihome", "preferences", "config", "configure", "options", "setup", "permissions")
    ),
    LauncherPageSearchHit(
        kind = LauncherPageKind.STYLE,
        title = "Change Launcher Style",
        subtitle = "Switch between Nova, Smart, Wave and iOS",
        icon = Icons.Rounded.Style,
        keywords = listOf("style", "launcher", "mode", "layout", "nova", "smart", "wave", "ios", "switch")
    ),
    LauncherPageSearchHit(
        kind = LauncherPageKind.THEME,
        title = "Theme & Glass",
        subtitle = "Colors, dark/light look, blur & glass intensity",
        icon = Icons.Rounded.Palette,
        keywords = listOf("theme", "appearance", "colors", "colour", "dark", "light", "glass", "wallpaper", "accent")
    ),
    LauncherPageSearchHit(
        kind = LauncherPageKind.WORKBENCH,
        title = "Workbench",
        subtitle = "Launch side-by-side split apps & saved workspaces",
        icon = Icons.Rounded.Layers,
        keywords = listOf("workbench", "split", "multi", "window", "workspace", "multitask")
    ),
    LauncherPageSearchHit(
        kind = LauncherPageKind.STUDIO,
        title = "Widget Studio",
        subtitle = "Build custom clock, weather, notes & card widgets",
        icon = Icons.Rounded.Widgets,
        keywords = listOf("studio", "widgets", "widgy")
    )
)

fun matchLauncherPages(query: String): List<LauncherPageSearchHit> {
    val q = query.trim().lowercase()
    if (q.length < 2) return emptyList()
    return launcherPages.filter { hit ->
        hit.title.contains(q, ignoreCase = true) ||
            hit.keywords.any { it.startsWith(q) || it.contains(q) }
    }
}

fun executeLauncherPageHit(kind: LauncherPageKind, vm: MainViewModel) {
    vm.closeTransientOverlays()
    when (kind) {
        LauncherPageKind.SETTINGS -> vm.setSettingsOpen(true)
        LauncherPageKind.STYLE -> vm.setStylePickerOpen(true)
        LauncherPageKind.THEME -> vm.openSettingsCategory("theme_glass")
        LauncherPageKind.WORKBENCH -> vm.setWorkbenchOpen(true)
        LauncherPageKind.STUDIO -> vm.setStudioOpen(true)
    }
}

/** Visual 4-card chooser showing mini layout wireframes and one-line descriptions for every style. */
@Composable
fun StylePickerOverlay(
    currentMode: HomeMode,
    onPick: (HomeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    val liquid = LocalOmniLiquidGlass.current
    BackHandler { onDismiss() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .omniLiquidGlass(
                    shape = RoundedCornerShape(28.dp),
                    tokens = tokens,
                    liquidGlass = liquid,
                    surfaceAlpha = 0.92f
                )
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(18.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Choose launcher style",
                        color = tokens.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Your apps and settings stay intact when switching",
                        color = tokens.textSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(tokens.textPrimary.copy(alpha = 0.1f))
                        .clickable { onDismiss() }
                ) {
                    Icon(Icons.Rounded.Close, "Close", tint = tokens.textPrimary, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(14.dp))

            val rows = HomeMode.entries.chunked(2)
            rows.forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { mode ->
                        val selected = mode == currentMode
                        StylePreviewCard(
                            mode = mode,
                            selected = selected,
                            onClick = { onPick(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun StylePreviewCard(
    mode: HomeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val shape = RoundedCornerShape(22.dp)
    val borderCol = if (selected) tokens.accent else tokens.textPrimary.copy(alpha = 0.14f)
    val cardBg = if (selected) tokens.accent.copy(alpha = 0.16f) else tokens.textPrimary.copy(alpha = 0.06f)

    Column(
        modifier = modifier
            .clip(shape)
            .background(cardBg)
            .border(if (selected) 2.dp else 1.dp, borderCol, shape)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        StyleMiniPreview(mode = mode, accent = tokens.accent)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (mode == HomeMode.SMART) "Smart" else mode.title,
                color = tokens.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(tokens.accent)
                ) {
                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = styleShortDescription(mode),
            color = tokens.textSecondary,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun styleShortDescription(mode: HomeMode): String = when (mode) {
    HomeMode.GRID -> "Custom grid, dock, folders, gestures and app drawer"
    HomeMode.SMART -> "Clean clock home with auto-sorted category app page"
    HomeMode.WAVE -> "One-handed favourites list and fast A-Z wave rail"
    HomeMode.IOS -> "Icon pages, jiggle edit bar, App Library & Spotlight"
}

@Composable
private fun StyleMiniPreview(mode: HomeMode, accent: Color) {
    val frameBg = when (mode) {
        HomeMode.GRID -> Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A)))
        HomeMode.SMART -> Brush.verticalGradient(listOf(Color(0xFF172554), Color(0xFF0F172A)))
        HomeMode.WAVE -> Brush.verticalGradient(listOf(Color(0xFF111827), Color(0xFF090D16)))
        HomeMode.IOS -> Brush.verticalGradient(listOf(Color(0xFF312E81), Color(0xFF1E1B4B)))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(94.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(frameBg)
            .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(16.dp))
            .padding(8.dp)
    ) {
        when (mode) {
            HomeMode.GRID -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(CircleShape)
                            .background(Color(0x33FFFFFF))
                    )
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        repeat(4) { Box(Modifier.size(13.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x66FFFFFF))) }
                    }
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x29FFFFFF))
                            .padding(vertical = 4.dp)
                    ) {
                        repeat(4) { Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(accent.copy(alpha = 0.85f))) }
                    }
                }
            }
            HomeMode.SMART -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Box(Modifier.width(42.dp).height(10.dp).clip(CircleShape).background(Color(0xCCFFFFFF)))
                        Spacer(Modifier.height(3.dp))
                        Box(Modifier.width(64.dp).height(6.dp).clip(CircleShape).background(Color(0x55FFFFFF)))
                    }
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        repeat(4) { Box(Modifier.size(14.dp).clip(CircleShape).background(Color(0x77FFFFFF))) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        repeat(3) { idx ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(9.dp)
                                    .clip(CircleShape)
                                    .background(if (idx == 0) accent else Color(0x26FFFFFF))
                            )
                        }
                    }
                }
            }
            HomeMode.WAVE -> {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    ) {
                        repeat(4) { idx ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(11.dp).clip(CircleShape).background(if (idx == 0) accent else Color(0x80FFFFFF)))
                                Spacer(Modifier.width(6.dp))
                                Box(Modifier.width((40 + idx * 8).dp).height(6.dp).clip(CircleShape).background(Color(0x55FFFFFF)))
                            }
                        }
                    }
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxHeight().width(8.dp).padding(vertical = 4.dp)
                    ) {
                        repeat(6) {
                            Box(Modifier.size(3.dp).clip(CircleShape).background(accent.copy(alpha = 0.8f)))
                        }
                    }
                }
            }
            HomeMode.IOS -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    repeat(2) {
                        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                            repeat(4) { Box(Modifier.size(13.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x77FFFFFF))) }
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(18.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0x38FFFFFF))
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            repeat(4) { Box(Modifier.size(11.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.9f))) }
                        }
                    }
                }
            }
        }
    }
}

/** One-time 3-step guide shown the first time a user switches to a style. */
@Composable
fun StyleHintCardOverlay(
    mode: HomeMode,
    onGotIt: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    val liquid = LocalOmniLiquidGlass.current
    BackHandler { onGotIt() }

    val (headline, steps) = when (mode) {
        HomeMode.GRID -> "Welcome to Nova style" to listOf(
            "Swipe up anywhere to open your full app drawer and search bar.",
            "Drag any icon onto another to create folders, or pinch empty space for menus.",
            "Long-press empty space anytime for wallpapers, widgets, style and settings."
        )
        HomeMode.SMART -> "Welcome to Smart style" to listOf(
            "Swipe right for your auto-categorized App Page sorted by category or colour.",
            "Swipe up to open Search, or swipe left for your widgets & feed.",
            "Long-press empty space for Wallpaper, Workbench, Edit mode or Settings."
        )
        HomeMode.WAVE -> "Welcome to Wave style" to listOf(
            "Keep up to 8 favourites on screen for fast one-handed reach.",
            "Drag the A-Z alphabet rail on the edge or tap the wave button for all apps.",
            "Long-press empty space to edit favourites, add widgets or switch style."
        )
        HomeMode.IOS -> "Welcome to iOS style" to listOf(
            "Swipe left across pages or all the way right to browse App Library.",
            "Swipe down mid-screen for Spotlight search, or swipe top-right for Control Center.",
            "Long-press empty space for Wallpaper, Workbench, Jiggle Edit mode or Settings."
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .pointerInput(Unit) { detectTapGestures { onGotIt() } }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .omniLiquidGlass(
                    shape = RoundedCornerShape(28.dp),
                    tokens = tokens,
                    liquidGlass = liquid,
                    surfaceAlpha = 0.94f
                )
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(tokens.accent.copy(alpha = 0.2f))
                ) {
                    Icon(Icons.Rounded.Style, null, tint = tokens.accent, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(headline, color = tokens.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("3 quick tips to get started", color = tokens.textSecondary, fontSize = 12.5.sp)
                }
            }

            Spacer(Modifier.height(16.dp))

            steps.forEachIndexed { idx, step ->
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(tokens.accent)
                    ) {
                        Text("${idx + 1}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        step,
                        color = tokens.textPrimary,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(tokens.textPrimary.copy(alpha = 0.09f))
                        .clickable { onOpenSettings() }
                        .padding(vertical = 12.dp)
                ) {
                    Text("Style settings", color = tokens.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(tokens.accent)
                        .clickable { onGotIt() }
                        .padding(vertical = 12.dp)
                ) {
                    Text("Got it", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
