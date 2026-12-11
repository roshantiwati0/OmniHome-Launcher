package com.omnihome.launcher.ui.settings

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.components.*
import com.omnihome.launcher.ui.theme.BuiltInThemePacks
import com.omnihome.launcher.ui.theme.LocalOmniIsLight
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.iconShapeToCompose
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun LauncherStyleSettingsPage(
    vm: MainViewModel,
    settings: LauncherSettings,
    onRequestReset: () -> Unit,
    onOpenStyleSpecific: () -> Unit
) {
    val mode = settings.homeMode
    Text(
        "Each style keeps its own home screen layout and settings. Switch any time without losing anything.",
        color = Color(0xFF94A3B8), fontSize = 13.sp, lineHeight = 18.sp,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
    StyleCards(mode) { chosen ->
        vm.setHomeMode(chosen)
    }
    SectionCard("Visual picker & current layout") {
        ClickRow("Open visual Style Picker", "Compare mini layout previews for all 4 styles") {
            vm.setSettingsOpen(false)
            vm.setStylePickerOpen(true)
        }
        ClickRow("${mode.title} style options", "Edit settings specific to ${mode.title}") {
            onOpenStyleSpecific()
        }
        ClickRow(
            title = "Reset ${mode.title} layout",
            subtitle = "Builds the starter layout again (other styles stay safe)",
            titleColor = Color(0xFFFF6B6B)
        ) {
            onRequestReset()
        }
    }
}

@Composable
fun HomeScreenSettingsPage(
    vm: MainViewModel,
    settings: LauncherSettings,
    onOpenStyleSpecific: () -> Unit
) {
    val apps by vm.apps.collectAsState()
    val mode = settings.homeMode
    val gridMode = mode == HomeMode.GRID || mode == HomeMode.IOS
    val layout = if (mode == HomeMode.IOS) settings.ios else settings.nova
    val nova = settings.novaConfig
    val isIos = mode == HomeMode.IOS

    LiveHomeCustomizePreview(settings = settings, sampleApps = remember(apps) { apps.filter { !it.isHidden }.take(4) })

    if (gridMode) {
        SectionCard("Home screen grid (${mode.title})") {
            ChoiceRow("Columns", (3..8).toList(), layout.columns, { "$it" }) { c ->
                vm.setGridSize(mode, c, layout.rows)
            }
            ChoiceRow("Rows", (4..10).toList(), layout.rows, { "$it" }) { r ->
                vm.setGridSize(mode, layout.columns, r)
            }
            if (!isIos) {
                ChoiceRow("Side padding", NovaPadding.entries, nova.pagePadding, { it.title }) { pad ->
                    vm.novaUpdate { it.copy(pagePadding = pad) }
                }
            }
            SwitchRow(
                title = "Half-step placing",
                checked = settings.enableSubgridPositioning,
                subtitle = "Allow icons & widgets to sit between grid cells"
            ) { on ->
                vm.updateSettings { it.copy(enableSubgridPositioning = on) }
            }
            SwitchRow("Endless page scroll", settings.infiniteHomeScroll) { on ->
                vm.updateSettings { it.copy(infiniteHomeScroll = on) }
            }
            SwitchRow("Wallpaper moves with pages", settings.wallpaperScroll) { on ->
                vm.updateSettings { it.copy(wallpaperScroll = on) }
            }
        }

        SectionCard("Dock") {
            if (!isIos) {
                SwitchRow("Show the dock", nova.dockEnabled) { on ->
                    vm.novaUpdate { it.copy(dockEnabled = on) }
                }
            }
            if (isIos || nova.dockEnabled) {
                if (!isIos) {
                    ChoiceRow("Dock style", NovaDockStyle.entries, nova.dockStyle, { it.title }) { st ->
                        vm.novaUpdate { it.copy(dockStyle = st) }
                    }
                }
                ChoiceRow("Icons in dock", (3..7).toList(), layout.dockColumns, { "$it" }) { c ->
                    vm.setDockColumns(mode, c)
                }
                if (!isIos) {
                    var dockPercent by remember(nova.dockIconPercent) { mutableFloatStateOf(nova.dockIconPercent.toFloat()) }
                    SliderRow(
                        title = "Dock icon size",
                        valueText = "${dockPercent.toInt()}%",
                        value = dockPercent,
                        range = 70f..130f,
                        onFinished = { vm.novaUpdate { it.copy(dockIconPercent = dockPercent.toInt()) } }
                    ) { dockPercent = it }

                    SwitchRow("Show icon names in dock", settings.showDockLabels) { on ->
                        vm.updateSettings { it.copy(showDockLabels = on) }
                    }
                    ChoiceRow("Dock pages", listOf(1, 2, 3), nova.dockPages.coerceIn(1, 3), { "$it" }) { p ->
                        vm.novaSetDockPages(p)
                    }
                    ChoiceRow("Bottom spacing", listOf(6, 12, 18, 24), nova.dockBottomGapDp, { "${it}dp" }) { g ->
                        vm.novaUpdate { it.copy(dockBottomGapDp = g) }
                    }
                    ChoiceRow("Corner radius", listOf(12, 20, 28, 34, 38), nova.dockBgRadius, { "$it" }) { r ->
                        vm.novaUpdate { it.copy(dockBgRadius = r) }
                    }
                    SwitchRow(
                        title = "Drawer button in dock",
                        checked = nova.dockDrawerButton,
                        subtitle = "Dedicated app drawer icon at the end of the dock"
                    ) { on ->
                        vm.novaUpdate { it.copy(dockDrawerButton = on) }
                    }
                    SwitchRow(
                        title = "Dock overlays desktop",
                        checked = nova.dockOverlay,
                        subtitle = "Lets bottom desktop widgets tuck neatly behind the dock"
                    ) { on ->
                        vm.novaUpdate { it.copy(dockOverlay = on) }
                    }
                    SwatchRow("Dock colour (0 = frosted glass)", nova.dockBgColor) { c ->
                        vm.novaUpdate { it.copy(dockBgColor = c) }
                    }
                    if (nova.dockBgColor != 0L) {
                        var alpha by remember(nova.dockBgAlpha) { mutableFloatStateOf(nova.dockBgAlpha) }
                        SliderRow(
                            title = "Dock opacity",
                            valueText = "${(alpha * 100).toInt()}%",
                            value = alpha,
                            range = 0.15f..1f,
                            onFinished = { vm.novaUpdate { it.copy(dockBgAlpha = alpha) } }
                        ) { alpha = it }
                    }
                }
            }
        }
    } else {
        SectionCard("${mode.title} home screen") {
            ClickRow("${mode.title} home layout options", "Configure clock, home apps & style layout") {
                onOpenStyleSpecific()
            }
            SwitchRow("Wallpaper moves with pages", settings.wallpaperScroll) { on ->
                vm.updateSettings { it.copy(wallpaperScroll = on) }
            }
        }
    }

    SectionCard("Page transitions & screen bars") {
        val currentEffect = if (isIos) settings.iosOptions.pageEffect else nova.scrollEffect
        ChoiceRow("Home page transition", NovaScrollEffect.entries, currentEffect, { it.title }) { effect ->
            if (isIos) {
                vm.updateSettings { it.copy(iosOptions = it.iosOptions.copy(pageEffect = effect)) }
            } else {
                vm.novaUpdate { it.copy(scrollEffect = effect) }
            }
        }
        SwitchRow("Hide status and navigation bars", settings.ultraImmersiveMode, "Swipe from the edge to reveal system bars") { on ->
            vm.updateSettings { it.copy(ultraImmersiveMode = on) }
        }
    }
}

@Composable
fun IconsSettingsPage(
    vm: MainViewModel,
    settings: LauncherSettings
) {
    val apps by vm.apps.collectAsState()
    val iconPacks by vm.iconPacks.collectAsState()
    val look = settings.look

    LiveHomeCustomizePreview(settings = settings, sampleApps = remember(apps) { apps.filter { !it.isHidden }.take(4) })

    SectionCard("Icons & Labels") {
        var iconSize by remember(settings.iconSizePercent) { mutableFloatStateOf(settings.iconSizePercent.toFloat()) }
        SliderRow(
            title = "Icon size",
            valueText = "${iconSize.toInt()}%",
            value = iconSize,
            range = 70f..140f,
            onFinished = { vm.updateSettings { it.copy(iconSizePercent = iconSize.toInt()) } }
        ) { iconSize = it }

        ChoiceRow("Icon shape", IconShape.entries, settings.iconShape, { it.title }) { shape ->
            vm.updateSettings { it.copy(iconShape = shape) }
        }
        ChoiceRow("Icon look", IconLookStyle.entries, look.iconLook, { it.title }) { style ->
            vm.updateSettings { it.copy(look = it.look.copy(iconLook = style)) }
        }
        SwitchRow(
            title = "Show icon names on home",
            checked = settings.showAppLabels,
            subtitle = "Turn off for a clean icon-only home screen"
        ) { on ->
            vm.updateSettings { it.copy(showAppLabels = on) }
        }
        if (settings.showAppLabels) {
            ChoiceRow("Label font", WidgetFont.entries, look.launcherFont, { it.title }) { font ->
                vm.updateSettings { it.copy(look = it.look.copy(launcherFont = font)) }
            }
            ChoiceRow("Label size", listOf(10, 11, 12, 13, 14), settings.labelSizeSp, { "$it sp" }) { sp ->
                vm.updateSettings { it.copy(labelSizeSp = sp) }
            }
        }
        ChoiceRow("Notification badge", BadgeStyle.entries, settings.badgeStyle, { it.title }) { badge ->
            vm.updateSettings { it.copy(badgeStyle = badge) }
        }
    }

    SectionCard("Icon packs") {
        Text(
            if (iconPacks.isEmpty()) "No icon pack is installed. Install any icon pack from the Play Store and it shows up here."
            else "Installed icon packs",
            color = if (iconPacks.isEmpty()) Color(0xFF94A3B8) else Color.White,
            fontSize = if (iconPacks.isEmpty()) 12.sp else 15.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        if (iconPacks.isNotEmpty()) {
            ClickRow("Phone's own icons", value = if (settings.selectedIconPackPackage == null) "In use" else null) {
                vm.selectIconPack(null)
            }
            iconPacks.forEach { pack ->
                ClickRow(pack.label, value = if (settings.selectedIconPackPackage == pack.packageName) "In use" else null) {
                    vm.selectIconPack(pack.packageName)
                }
            }
        }
        ClickRow("Look for new icon packs") {
            vm.refreshIconPacks()
            vm.showToast("Checked for icon packs")
        }
    }
}

@Composable
fun AppDrawerFoldersSettingsPage(
    vm: MainViewModel,
    settings: LauncherSettings
) {
    SectionCard("App drawer") {
        ChoiceRow("Drawer layout", DrawerStyle.entries, settings.drawerStyle, { it.title }) { d ->
            vm.updateSettings { it.copy(drawerStyle = d) }
        }
        ChoiceRow("Drawer columns", (3..7).toList(), settings.drawerColumns, { "$it" }) { c ->
            vm.updateSettings { it.copy(drawerColumns = c) }
        }
        ClickRow("Nova drawer customization", "Search bar placement, animations, colours & tabs") {
            NovaSettingsNav.page = "drawer"
        }
        ClickRow("Nova drawer tabs", "Create and organize custom tabs inside Nova drawer") {
            NovaSettingsNav.page = "tabs"
        }
        ClickRow("Nova drawer folders", "Group apps into folders inside Nova drawer") {
            NovaSettingsNav.page = "folders"
        }
    }

    SectionCard("Folders") {
        ChoiceRow("Folder look", FolderStyle.entries, settings.folderStyle, { it.title }) { f ->
            vm.updateSettings { it.copy(folderStyle = f) }
        }
    }
}

@Composable
fun ThemeGlassSettingsPage(
    vm: MainViewModel,
    settings: LauncherSettings
) {
    AppearanceAndGlassSettingsCard(vm, settings)

    SectionCard("Theme & highlight") {
        ChoiceRow("Panels", ThemeStyle.entries, settings.themeStyle, { it.title }) { v ->
            vm.updateSettings { it.copy(themeStyle = v) }
        }
        SwatchRow("Highlight colour", settings.accentOverrideHex ?: 0L) { c ->
            vm.updateSettings { it.copy(accentOverrideHex = c) }
        }
        ClickRow("Take highlight colour from wallpaper", value = if (settings.accentOverrideHex == null) "On" else "Off") {
            vm.updateSettings { it.copy(accentOverrideHex = null) }
        }
    }

    SectionCard("Ready themes") {
        BuiltInThemePacks.packs.forEach { pack ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.applyThemePack(pack) }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(Color(pack.accentHex), Color(pack.wallpaperColors.last()))))
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(pack.name, color = Color.White, fontSize = 15.sp)
                    Text("${pack.themeStyle.title}, ${pack.iconShape.title.lowercase()} icons", color = Color(0xFF94A3B8), fontSize = 12.sp)
                }
                if (settings.selectedWallpaperPresetId == pack.id) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF34C759), modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
fun WallpapersSettingsPage(
    vm: MainViewModel,
    settings: LauncherSettings
) {
    val context = LocalContext.current
    SectionCard("Wallpaper & blur") {
        ClickRow("Change wallpaper", "Opens your phone's wallpaper picker") {
            runCatching {
                context.startActivity(
                    Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.onFailure { vm.showToast("No wallpaper app found") }
        }
        var dim by remember(settings.wallpaperDim) { mutableFloatStateOf(settings.wallpaperDim) }
        SliderRow(
            "Darken wallpaper", "${(dim * 100).toInt()}%", dim, 0f..0.7f,
            onFinished = { vm.updateSettings { it.copy(wallpaperDim = dim) } }
        ) { dim = it }
        var blur by remember(settings.blurIntensity) { mutableFloatStateOf(settings.blurIntensity) }
        SliderRow(
            "Blur behind panels", "${blur.toInt()}", blur, 0f..60f,
            onFinished = { vm.updateSettings { it.copy(blurIntensity = blur) } }
        ) { blur = it }
    }
    WallpaperExtrasSettingsSection(vm, settings)
}

@Composable
fun AnimationsSettingsPage(
    vm: MainViewModel,
    settings: LauncherSettings
) {
    val m = settings.motion
    val apps by vm.apps.collectAsState()
    val previewApps = remember(apps) { apps.filter { !it.isHidden }.take(4) }

    AnimationPreviewBox(
        motion = m,
        settings = settings,
        previewApps = previewApps
    )

    SectionCard("App open & close animations") {
        ChoiceRow(
            title = "App open animation",
            options = AppLaunchAnimStyle.entries,
            selected = m.appLaunchAnim,
            label = { it.title }
        ) { anim ->
            vm.updateSettings { it.copy(motion = it.motion.copy(appLaunchAnim = anim)) }
        }
        ChoiceRow(
            title = "App close (return home) animation",
            options = AppCloseAnimStyle.entries,
            selected = m.appCloseAnim,
            label = { it.title }
        ) { closeAnim ->
            vm.updateSettings { it.copy(motion = it.motion.copy(appCloseAnim = closeAnim)) }
        }
        SliderRow(
            title = "Animation speed",
            valueText = String.format(Locale.US, "%.1fx", m.speedScale),
            value = m.speedScale,
            range = 0.5f..2.0f,
            steps = 5
        ) { v ->
            val snapped = (v * 10f).roundToInt() / 10f
            vm.updateSettings { it.copy(motion = it.motion.copy(speedScale = snapped)) }
        }
        SwitchRow(
            title = "Reduce motion",
            checked = m.reduceMotion,
            subtitle = "Use brief fades instead of springs"
        ) { on ->
            vm.updateSettings { it.copy(motion = it.motion.copy(reduceMotion = on)) }
        }
        ChoiceRow(
            title = "Touch & snap haptics",
            options = HapticsLevel.entries,
            selected = m.hapticsLevel,
            label = { it.title }
        ) { level ->
            vm.updateSettings { it.copy(motion = it.motion.copy(hapticsLevel = level)) }
        }
    }
}

@Composable
private fun AnimationPreviewBox(
    motion: MotionConfig,
    settings: LauncherSettings,
    previewApps: List<AppEntry>
) {
    val tokens = LocalOmniTokens.current
    val isLight = LocalOmniIsLight.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val appProgress = remember { Animatable(0f) }
    val homeScale = remember { Animatable(1f) }
    val homeAlpha = remember { Animatable(1f) }
    val homeOffsetY = remember { Animatable(0f) }
    val iconPulse = remember { Animatable(1f) }
    var stageLabel by remember { mutableStateOf("Tap box to preview open & close") }
    var running by remember { mutableStateOf(false) }
    var hideFirstIcon by remember { mutableStateOf(false) }
    var previewBounds by remember { mutableStateOf(Rect.Zero) }
    var firstIconBounds by remember { mutableStateOf(Rect.Zero) }

    val targetApp = previewApps.firstOrNull()
    val iconShape = iconShapeToCompose(settings.iconShape)
    val cardColor = remember(targetApp?.key, isLight) {
        AppIconColorCache.colorFor(targetApp, isLight)
    }
    val useIconZoomOpen = motion.appLaunchAnim == AppLaunchAnimStyle.ICON_ZOOM
    val useIconZoomClose = motion.appCloseAnim == AppCloseAnimStyle.ICON_ZOOM

    fun playPreview() {
        if (running) return
        running = true
        scope.launch {
            try {
                val dur = OmniMotion.durationMs(motion, 300)
                val speed = motion.speedScale.coerceIn(0.5f, 2f)
                // 1. Open phase
                stageLabel = "Opening (${motion.appLaunchAnim.title})"
                if (motion.reduceMotion || motion.appLaunchAnim == AppLaunchAnimStyle.NONE) {
                    appProgress.snapTo(1f)
                    delay(320L)
                } else if (useIconZoomOpen) {
                    hideFirstIcon = true
                    appProgress.snapTo(0f)
                    val openSpec = spring<Float>(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = (640f / (speed * speed)).coerceIn(120f, 3200f),
                        visibilityThreshold = 0.002f
                    )
                    appProgress.animateTo(1f, openSpec)
                } else {
                    val targetHomeScale = when (motion.appLaunchAnim) {
                        AppLaunchAnimStyle.SPRING_ZOOM, AppLaunchAnimStyle.SCALE_UP, AppLaunchAnimStyle.IOS_ZOOM, AppLaunchAnimStyle.ZOOM -> 1.07f
                        else -> 0.94f
                    }
                    val openJob1 = launch { homeScale.animateTo(targetHomeScale, tween(dur, easing = FastOutSlowInEasing)) }
                    val openJob2 = launch { homeAlpha.animateTo(0.80f, tween(dur)) }
                    val openJob3 = launch {
                        appProgress.snapTo(0f)
                        appProgress.animateTo(1f, tween(dur, easing = FastOutSlowInEasing))
                    }
                    openJob1.join()
                    openJob2.join()
                    openJob3.join()
                }
                // 2. Hold inside opened app briefly
                delay(420L)
                // 3. Close phase (return home + icon pulse)
                stageLabel = "Closing (${motion.appCloseAnim.title})"
                if (!motion.reduceMotion && useIconZoomClose) {
                    hideFirstIcon = true
                    appProgress.snapTo(1f)
                    val closeSpec = spring<Float>(
                        dampingRatio = 0.96f,
                        stiffness = (430f / (speed * speed)).coerceIn(90f, 2400f),
                        visibilityThreshold = 0.002f
                    )
                    appProgress.animateTo(0f, closeSpec)
                    hideFirstIcon = false
                    iconPulse.animateTo(1.06f, tween(110))
                    iconPulse.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = 560f))
                } else {
                    hideFirstIcon = false
                    appProgress.animateTo(0f, tween(OmniMotion.durationMs(motion, 220), easing = FastOutSlowInEasing))
                    if (!motion.reduceMotion) {
                        when (motion.appCloseAnim) {
                            AppCloseAnimStyle.ZOOM_IN -> {
                                homeScale.snapTo(1.08f)
                                homeAlpha.snapTo(0.78f)
                                homeOffsetY.snapTo(0f)
                                val j1 = launch { homeScale.animateTo(1f, motion.spatialSpring()) }
                                val j2 = launch { homeAlpha.animateTo(1f, tween(OmniMotion.durationMs(motion, 260))) }
                                val j3 = launch {
                                    iconPulse.animateTo(1.06f, tween(110))
                                    iconPulse.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = 560f))
                                }
                                j1.join(); j2.join(); j3.join()
                            }
                            AppCloseAnimStyle.FADE -> {
                                homeScale.snapTo(1f)
                                homeAlpha.snapTo(0.25f)
                                homeOffsetY.snapTo(0f)
                                val j1 = launch { homeAlpha.animateTo(1f, tween(OmniMotion.durationMs(motion, 260))) }
                                val j2 = launch {
                                    iconPulse.animateTo(1.06f, tween(110))
                                    iconPulse.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = 560f))
                                }
                                j1.join(); j2.join()
                            }
                            AppCloseAnimStyle.SLIDE_DOWN -> {
                                homeScale.snapTo(1f)
                                homeAlpha.snapTo(0.45f)
                                homeOffsetY.snapTo(-32f)
                                val j1 = launch { homeOffsetY.animateTo(0f, motion.spatialSpring()) }
                                val j2 = launch { homeAlpha.animateTo(1f, tween(OmniMotion.durationMs(motion, 260))) }
                                val j3 = launch {
                                    iconPulse.animateTo(1.06f, tween(110))
                                    iconPulse.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = 560f))
                                }
                                j1.join(); j2.join(); j3.join()
                            }
                            AppCloseAnimStyle.ICON_ZOOM,
                            AppCloseAnimStyle.NONE -> {
                                homeScale.snapTo(1f)
                                homeAlpha.snapTo(1f)
                                homeOffsetY.snapTo(0f)
                            }
                        }
                    } else {
                        homeScale.snapTo(1f)
                        homeAlpha.snapTo(1f)
                        homeOffsetY.snapTo(0f)
                    }
                }
            } finally {
                hideFirstIcon = false
                homeScale.snapTo(1f)
                homeAlpha.snapTo(1f)
                homeOffsetY.snapTo(0f)
                stageLabel = "Tap box to preview open & close"
                running = false
            }
        }
    }

    val t = appProgress.value

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .onGloballyPositioned { if (it.isAttached) previewBounds = it.boundsInRoot() }
            .clip(RoundedCornerShape(24.dp))
            .background(tokens.wallpaperBrush)
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
            .clickable { playPreview() }
    ) {
        // Miniature Home screen layer
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val iconZoomActive = (useIconZoomOpen && stageLabel.startsWith("Opening")) ||
                        (useIconZoomClose && hideFirstIcon)
                    transformOrigin = if (useIconZoomOpen || useIconZoomClose) TransformOrigin.Center else TransformOrigin(0.24f, 0.45f)
                    val p = appProgress.value
                    scaleX = if (iconZoomActive) 1f - 0.06f * p else homeScale.value
                    scaleY = if (iconZoomActive) 1f - 0.06f * p else homeScale.value
                    alpha = if (iconZoomActive) 1f - 0.35f * p else homeAlpha.value
                    translationY = homeOffsetY.value
                }
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stageLabel,
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x55000000))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(tokens.accent)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Preview", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                for (i in 0 until 4) {
                    val sample = previewApps.getOrNull(i)
                    val s = if (i == 0) iconPulse.value else 1f
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .then(
                                if (i == 0) {
                                    Modifier.onGloballyPositioned { if (it.isAttached) firstIconBounds = it.boundsInRoot() }
                                } else Modifier
                            )
                            .graphicsLayer {
                                scaleX = s
                                scaleY = s
                                alpha = if (i == 0 && hideFirstIcon) 0f else 1f
                            }
                            .size(46.dp)
                            .clip(iconShape)
                            .background(if (i == 0) tokens.accent.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.22f))
                    ) {
                        if (sample != null) {
                            AppIconImage(app = sample, size = 46.dp, shape = iconShape)
                        } else {
                            Icon(Icons.Rounded.Apps, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x3DFFFFFF))
            )
        }

        // Launched miniature App overlay driven by chosen open/close animation style
        if (t > 0.005f) {
            if (useIconZoomOpen || (useIconZoomClose && hideFirstIcon)) {
                val relLeft = if (previewBounds.width > 0f && firstIconBounds.width > 0f) {
                    firstIconBounds.left - previewBounds.left
                } else with(density) { 36.dp.toPx() }
                val relTop = if (previewBounds.height > 0f && firstIconBounds.height > 0f) {
                    firstIconBounds.top - previewBounds.top
                } else with(density) { 82.dp.toPx() }
                val iconSidePx = with(density) { 46.dp.toPx() }
                val startCornerPx = iconSidePx * iconShapeCornerFraction(settings.iconShape)
                val fullCornerPx = with(density) { 24.dp.toPx() }
                val bmp = targetApp?.icon
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            val l = relLeft + (0f - relLeft) * t
                            val tp = relTop + (0f - relTop) * t
                            val r = (relLeft + iconSidePx) + (size.width - (relLeft + iconSidePx)) * t
                            val b = (relTop + iconSidePx) + (size.height - (relTop + iconSidePx)) * t
                            val cr = startCornerPx + (fullCornerPx - startCornerPx) * t
                            drawRoundRect(
                                color = cardColor,
                                topLeft = Offset(l, tp),
                                size = Size((r - l).coerceAtLeast(1f), (b - tp).coerceAtLeast(1f)),
                                cornerRadius = CornerRadius(cr, cr),
                                alpha = if (t < 0.08f) (t / 0.08f).coerceIn(0f, 1f) else 1f
                            )
                        }
                ) {
                    val iconAlpha = if (stageLabel.startsWith("Closing")) {
                        ((1f - t) * 2.1f).coerceIn(0f, 1f)
                    } else {
                        (1f - t * 1.55f).coerceIn(0f, 1f)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .size(46.dp)
                            .graphicsLayer {
                                val l = relLeft + (0f - relLeft) * t
                                val tp = relTop + (0f - relTop) * t
                                val r = (relLeft + iconSidePx) + (previewBounds.width.coerceAtLeast(iconSidePx) - (relLeft + iconSidePx)) * t
                                val b = (relTop + iconSidePx) + (previewBounds.height.coerceAtLeast(iconSidePx) - (relTop + iconSidePx)) * t
                                translationX = (l + r) * 0.5f - iconSidePx * 0.5f
                                translationY = (tp + b) * 0.5f - iconSidePx * 0.5f
                                val sc = 1f + 0.15f * t
                                scaleX = sc
                                scaleY = sc
                                alpha = iconAlpha
                            }
                            .clip(iconShape)
                    ) {
                        if (bmp != null) {
                            Image(bmp, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Rounded.Apps, null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                }
            } else {
                val cardAlpha = when (motion.appLaunchAnim) {
                    AppLaunchAnimStyle.NONE -> 1f
                    else -> t.coerceIn(0f, 1f)
                }
                val (sx, sy, offY, corner) = when (motion.appLaunchAnim) {
                    AppLaunchAnimStyle.IOS_ZOOM -> listOf(0.85f + 0.15f * t, 0.85f + 0.15f * t, 0f, (18f * (1f - t)))
                    AppLaunchAnimStyle.ZOOM -> listOf(0.80f + 0.20f * t, 0.80f + 0.20f * t, 0f, 20f)
                    AppLaunchAnimStyle.ICON_ZOOM,
                    AppLaunchAnimStyle.SPRING_ZOOM, AppLaunchAnimStyle.SCALE_UP -> listOf(0.24f + 0.76f * t, 0.24f + 0.76f * t, 0f, 24f * (1f - t))
                    AppLaunchAnimStyle.CLIP_REVEAL -> listOf(0.30f + 0.70f * t, 0.30f + 0.70f * t, 0f, (42f * (1f - t)))
                    AppLaunchAnimStyle.SLIDE_UP -> listOf(1f, 1f, 120f * (1f - t), 22f)
                    AppLaunchAnimStyle.FADE, AppLaunchAnimStyle.NONE -> listOf(1f, 1f, 0f, 22f)
                }
                val origin = if (motion.appLaunchAnim.usesSourceBounds()) {
                    TransformOrigin(0.20f, 0.56f)
                } else {
                    TransformOrigin.Center
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                        .graphicsLayer {
                            transformOrigin = origin
                            scaleX = sx
                            scaleY = sy
                            translationY = offY
                            alpha = cardAlpha
                        }
                        .clip(RoundedCornerShape(corner.dp))
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFF1A2238), Color(0xFF0F1626)))
                        )
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(corner.dp))
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (targetApp != null) {
                            AppIconImage(app = targetApp, size = 48.dp, shape = iconShape)
                        } else {
                            Icon(Icons.Rounded.Apps, contentDescription = null, tint = Color.White, modifier = Modifier.size(42.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            targetApp?.displayName ?: "App Window",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
