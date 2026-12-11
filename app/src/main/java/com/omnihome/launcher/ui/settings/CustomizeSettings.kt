package com.omnihome.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.BadgeStyle
import com.omnihome.launcher.data.model.DrawerStyle
import com.omnihome.launcher.data.model.FolderStyle
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.IconLookStyle
import com.omnihome.launcher.data.model.IconShape
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.NovaDockStyle
import com.omnihome.launcher.data.model.NovaPadding
import com.omnihome.launcher.data.model.NovaScrollEffect
import com.omnihome.launcher.data.model.ThemeAppearance
import com.omnihome.launcher.data.model.WidgetFont
import com.omnihome.launcher.ui.components.AppIconTile
import com.omnihome.launcher.ui.components.AppLaunchAnimStyle
import com.omnihome.launcher.ui.components.ChoiceRow
import com.omnihome.launcher.ui.home.computeGridIconSizeDp
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.HapticsLevel
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.components.SliderRow
import com.omnihome.launcher.ui.components.SwatchRow
import com.omnihome.launcher.ui.components.SwitchRow
import com.omnihome.launcher.ui.components.novaSetDockPages
import com.omnihome.launcher.ui.components.novaUpdate
import com.omnihome.launcher.ui.theme.LocalOmniIsLight
import com.omnihome.launcher.ui.theme.LocalOmniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.iconShapeToCompose
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Unified Customization hub organized into clear sections:
 * Live preview, Icons, Home screen grid, Dock, Home transitions & App animations, and Folders & Glass.
 */
@Composable
fun CustomizeHubSection(
    vm: MainViewModel,
    settings: LauncherSettings,
    onOpenLookTab: () -> Unit,
    onRequestReset: () -> Unit
) {
    val apps by vm.apps.collectAsState()
    val iconPacks by vm.iconPacks.collectAsState()
    val mode = settings.homeMode
    val gridMode = mode == HomeMode.GRID || mode == HomeMode.IOS
    val layout = if (mode == HomeMode.IOS) settings.ios else settings.nova
    val nova = settings.novaConfig
    val look = settings.look
    val motion = settings.motion
    val isIos = mode == HomeMode.IOS

    // Live interactive preview showing icons + dock exactly as configured
    LiveHomeCustomizePreview(settings = settings, sampleApps = remember(apps) { apps.filter { !it.isHidden }.take(4) })

    // 1. Icons section (size, shape, style, label visibility, font, badges)
    SectionCard("Icons") {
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
        val currentPackName = remember(settings.selectedIconPackPackage, iconPacks) {
            settings.selectedIconPackPackage?.let { pkg -> iconPacks.firstOrNull { it.packageName == pkg }?.label ?: pkg }
                ?: "Default"
        }
        ClickRow("Icon pack", "Custom icons & packs", value = currentPackName) {
            onOpenLookTab()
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

    // 2. Home screen layout (columns, rows, padding, subgrid, endless scroll)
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
    }

    // 3. Dock section (capsule vs bar, size, columns, radius, bottom gap, labels)
    if (gridMode) {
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
    }

    // 4. Home screen transitions + App open & close animations
    SectionCard("Transitions & app animations") {
        val currentEffect = if (isIos) settings.iosOptions.pageEffect else nova.scrollEffect
        ChoiceRow("Home screen transition", NovaScrollEffect.entries, currentEffect, { it.title }) { effect ->
            if (isIos) {
                vm.updateSettings { it.copy(iosOptions = it.iosOptions.copy(pageEffect = effect)) }
            } else {
                vm.novaUpdate { it.copy(scrollEffect = effect) }
            }
        }
        ChoiceRow("App open & close animation", AppLaunchAnimStyle.entries, motion.appLaunchAnim, { it.title }) { anim ->
            vm.updateSettings { it.copy(motion = it.motion.copy(appLaunchAnim = anim)) }
        }
        SliderRow(
            title = "Animation speed",
            valueText = String.format(Locale.US, "%.1fx", motion.speedScale),
            value = motion.speedScale,
            range = 0.5f..2.0f,
            steps = 5
        ) { v ->
            val snapped = (v * 10f).roundToInt() / 10f
            vm.updateSettings { it.copy(motion = it.motion.copy(speedScale = snapped)) }
        }
        SwitchRow(
            title = "Reduce motion",
            checked = motion.reduceMotion,
            subtitle = "Use brief fades instead of springs"
        ) { on ->
            vm.updateSettings { it.copy(motion = it.motion.copy(reduceMotion = on)) }
        }
        ChoiceRow("Touch & snap haptics", HapticsLevel.entries, motion.hapticsLevel, { it.title }) { level ->
            vm.updateSettings { it.copy(motion = it.motion.copy(hapticsLevel = level)) }
        }
    }

    // 5. Folders, Liquid Glass & App Drawer
    SectionCard("Folders, drawer & glass") {
        ChoiceRow("Launcher appearance", ThemeAppearance.entries, look.appearance, { it.title }) { ap ->
            vm.updateSettings { it.copy(look = it.look.copy(appearance = ap)) }
        }
        SwitchRow(
            title = "Liquid Glass surfaces",
            checked = look.liquidGlass,
            subtitle = "Translucent glossy rims on dock, folders, widgets & panels"
        ) { on ->
            vm.updateSettings { it.copy(look = it.look.copy(liquidGlass = on)) }
        }
        ChoiceRow("Folder look", FolderStyle.entries, settings.folderStyle, { it.title }) { f ->
            vm.updateSettings { it.copy(folderStyle = f) }
        }
        ChoiceRow("Drawer layout", DrawerStyle.entries, settings.drawerStyle, { it.title }) { d ->
            vm.updateSettings { it.copy(drawerStyle = d) }
        }
        ChoiceRow("Drawer columns", (3..7).toList(), settings.drawerColumns, { "$it" }) { c ->
            vm.updateSettings { it.copy(drawerColumns = c) }
        }
        ClickRow(
            title = "Wallpaper, dim & blur",
            subtitle = "Wallpaper sets, Day/Night switching, background blur"
        ) {
            onOpenLookTab()
        }
        ClickRow(
            title = "Open Workbench",
            subtitle = "Multi-window split & floating workspace",
            value = "${settings.workbenchSets.size} sets"
        ) {
            vm.setSettingsOpen(false)
            vm.setWorkbenchOpen(true)
        }
    }

    // Style-specific extra options remain cleanly accessible right underneath
    if (mode == HomeMode.GRID) NovaSettingsSection(vm, settings)
    if (mode == HomeMode.SMART) SmartSettingsSection(vm, settings)
    if (mode == HomeMode.WAVE) WaveSettingsSection(vm, settings)

    SectionCard {
        ClickRow(
            title = "Reset ${mode.title} layout",
            subtitle = "Builds the starter layout again (other styles are kept)",
            titleColor = Color(0xFFFF6B6B)
        ) {
            onRequestReset()
        }
    }
}

@Composable
fun LiveHomeCustomizePreview(
    settings: LauncherSettings,
    sampleApps: List<com.omnihome.launcher.data.model.AppEntry>
) {
    val tokens = LocalOmniTokens.current
    val isLight = LocalOmniIsLight.current
    val liquid = LocalOmniLiquidGlass.current
    val nova = settings.novaConfig
    val isIos = settings.homeMode == HomeMode.IOS
    val dockStyle = if (isIos) NovaDockStyle.FLOATING_PILL else nova.dockStyle
    val isFullBar = !isIos && dockStyle == NovaDockStyle.FULL_BAR
    val showBackdrop = isIos || dockStyle != NovaDockStyle.TRANSPARENT || settings.dockShowGlassBackground

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = maxWidth
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(tokens.wallpaperBrush)
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(22.dp))
                .padding(top = 14.dp, bottom = if (isFullBar) 0.dp else 12.dp)
        ) {
        Text(
            text = "LIVE PREVIEW  •  ${settings.homeMode.title.uppercase()}",
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(10.dp))

        // Preview home grid row
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            val previewIcon = (computeGridIconSizeDp(
                widthDp = w.value,
                columns = settings.nova.columns.coerceIn(3, 7),
                sideMarginDp = 16f,
                iconSizePercent = settings.iconSizePercent
            ) * 0.78f).coerceIn(28f, 62f).dp
            if (sampleApps.isEmpty()) {
                repeat(4) {
                    Box(
                        modifier = Modifier
                            .size(previewIcon)
                            .clip(iconShapeToCompose(settings.iconShape))
                            .background(Color.White.copy(alpha = 0.28f))
                    )
                }
            } else {
                sampleApps.take(4).forEach { app ->
                    AppIconTile(
                        app = app,
                        settings = settings,
                        iconSize = previewIcon,
                        showLabel = settings.showAppLabels
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Preview Dock capsule / bar
        val dockShape = when {
            isFullBar -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            isIos -> RoundedCornerShape(24.dp)
            else -> RoundedCornerShape(nova.dockBgRadius.coerceIn(10, 34).dp)
        }
        val dockBgModifier = if (!showBackdrop) {
            Modifier
        } else if (!isIos && nova.dockBgColor != 0L) {
            Modifier
                .clip(dockShape)
                .background(Color(nova.dockBgColor).copy(alpha = nova.dockBgAlpha.coerceIn(0.2f, 1f)))
                .border(0.8.dp, Color.White.copy(alpha = 0.28f), dockShape)
        } else {
            val frost = if (isLight) Color(0x9EF4F6FA) else if (!isIos) Color(0x3DFFFFFF) else Color(0x5C121624)
            Modifier
                .clip(dockShape)
                .background(frost)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (liquid) 0.22f else 0.10f),
                            Color.Transparent
                        )
                    )
                )
                .border(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isLight) 0.72f else if (!isIos) 0.44f else 0.36f),
                            Color.White.copy(alpha = 0.14f)
                        )
                    ),
                    dockShape
                )
        }

        val dockPreviewIcon = (w * 0.105f * (settings.iconSizePercent / 100f) * ((nova.dockIconPercent / 100f).coerceIn(0.7f, 1.3f)))
            .coerceIn(26.dp, 56.dp)

        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isFullBar) 0.dp else 14.dp)
                .then(dockBgModifier)
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            val dockSamples = sampleApps.ifEmpty { emptyList() }
            if (dockSamples.isEmpty()) {
                repeat(4) {
                    Box(
                        modifier = Modifier
                            .size(dockPreviewIcon)
                            .clip(iconShapeToCompose(settings.iconShape))
                            .background(Color.White.copy(alpha = 0.32f))
                    )
                }
            } else {
                dockSamples.take(4).forEach { app ->
                    AppIconTile(
                        app = app,
                        settings = settings,
                        iconSize = dockPreviewIcon,
                        showLabel = settings.showDockLabels && !isIos
                    )
                }
            }
            if (!isIos && nova.dockDrawerButton) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(dockPreviewIcon)
                        .clip(iconShapeToCompose(settings.iconShape))
                        .background(tokens.glassSurface.copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.32f), iconShapeToCompose(settings.iconShape))
                ) {
                    Icon(Icons.Rounded.Apps, contentDescription = null, tint = Color.White, modifier = Modifier.size(dockPreviewIcon * 0.48f))
                }
            }
        }
        }
    }
}
