package com.omnihome.launcher.ui.settings

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.DayNightSwitchMode
import com.omnihome.launcher.data.model.EdgePanelSide
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.IconLookStyle
import com.omnihome.launcher.data.model.LauncherRoutine
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.RoutineTriggerType
import com.omnihome.launcher.data.model.SavedHomeLayout
import com.omnihome.launcher.data.model.ThemeAppearance
import com.omnihome.launcher.data.model.ThemeStyle
import com.omnihome.launcher.data.model.WebSearchEngine
import com.omnihome.launcher.data.model.WidgetFont
import com.omnihome.launcher.services.OmniLiveWallpaperService
import com.omnihome.launcher.ui.components.AppLaunchAnimStyle
import com.omnihome.launcher.ui.components.ChoiceRow
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.HapticsLevel
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.components.SliderRow
import com.omnihome.launcher.ui.components.SwatchRow
import com.omnihome.launcher.ui.components.SwitchRow
import com.omnihome.launcher.ui.extras.LayoutSnapshotHelper
import com.omnihome.launcher.ui.home.ios.IosWallpapers
import com.omnihome.launcher.ui.home.ios.wallpaperBrush
import com.omnihome.launcher.ui.look.BuiltInWallpaperSets
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun MotionAndWorkbenchSettingsSection(vm: MainViewModel, settings: LauncherSettings) {
    SectionCard("Motion & 120 Hz Physics") {
        val m = settings.motion
        ChoiceRow(
            title = "App open & close animation",
            options = AppLaunchAnimStyle.entries,
            selected = m.appLaunchAnim,
            label = { it.title }
        ) { anim ->
            vm.updateSettings { it.copy(motion = it.motion.copy(appLaunchAnim = anim)) }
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

    SectionCard("Workbench") {
        ClickRow(
            title = "Open Workbench",
            subtitle = "Drag 2–5 apps, resize splits & save sets",
            value = "${settings.workbenchSets.size} sets"
        ) {
            vm.setSettingsOpen(false)
            vm.setWorkbenchOpen(true)
        }
        SwitchRow(
            title = "Show freeform setup hint when needed",
            checked = !settings.workbenchGuideShown
        ) { show ->
            vm.updateSettings { it.copy(workbenchGuideShown = !show) }
        }
    }
}

@Composable
fun LookAndThemeSettingsSection(vm: MainViewModel, settings: LauncherSettings) {
    AppearanceAndGlassSettingsCard(vm, settings)
    WallpaperExtrasSettingsSection(vm, settings)
}

@Composable
fun AppearanceAndGlassSettingsCard(vm: MainViewModel, settings: LauncherSettings) {
    val look = settings.look
    SectionCard("Appearance & Glass") {
        ChoiceRow(
            title = "Launcher appearance",
            options = ThemeAppearance.entries,
            selected = look.appearance,
            label = { it.title }
        ) { ap ->
            vm.updateSettings { it.copy(look = it.look.copy(appearance = ap)) }
        }
        SwitchRow(
            title = "Liquid Glass",
            checked = look.liquidGlass,
            subtitle = "Translucent glossy surface on dock, folders, widgets & panels"
        ) { on ->
            vm.updateSettings { it.copy(look = it.look.copy(liquidGlass = on)) }
        }
        ChoiceRow(
            title = "Icon look",
            options = IconLookStyle.entries,
            selected = look.iconLook,
            label = { it.title }
        ) { style ->
            vm.updateSettings { it.copy(look = it.look.copy(iconLook = style)) }
        }
        ChoiceRow(
            title = "Launcher & label font",
            options = WidgetFont.entries,
            selected = look.launcherFont,
            label = { it.title }
        ) { font ->
            vm.updateSettings { it.copy(look = it.look.copy(launcherFont = font)) }
        }
    }
}

@Composable
fun WallpaperExtrasSettingsSection(vm: MainViewModel, settings: LauncherSettings) {
    val context = LocalContext.current
    val tokens = LocalOmniTokens.current
    val look = settings.look

    var pickingDayNightPhoto by remember { mutableStateOf<Boolean?>(null) } // true=day, false=night
    var pickingPageWallpaper by remember { mutableStateOf<Int?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val uriStr = uri.toString()
            val dnTarget = pickingDayNightPhoto
            val pageTarget = pickingPageWallpaper
            if (dnTarget != null) {
                vm.updateSettings {
                    val dn = it.look.dayNightWallpaper
                    it.copy(
                        look = it.look.copy(
                            dayNightWallpaper = if (dnTarget) dn.copy(dayPhotoUri = uriStr) else dn.copy(nightPhotoUri = uriStr)
                        )
                    )
                }
            } else if (pageTarget != null) {
                vm.updateSettings {
                    val map = it.look.pageWallpapers.toMutableMap()
                    map[pageTarget] = uriStr
                    it.copy(look = it.look.copy(pageWallpapers = map))
                }
            }
        }
        pickingDayNightPhoto = null
        pickingPageWallpaper = null
    }

    val slideshowPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            val added = uris.mapNotNull { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                uri.toString().takeIf { it.isNotBlank() }
            }
            if (added.isNotEmpty()) {
                vm.updateSettings { s ->
                    val cur = s.look.slideshow
                    val merged = (cur.uris + added).distinct()
                    s.copy(
                        look = s.look.copy(
                            slideshow = cur.copy(
                                uris = merged,
                                currentIndex = cur.currentIndex.coerceIn(0, (merged.size - 1).coerceAtLeast(0)),
                                lastChangedAt = if (cur.lastChangedAt == 0L) System.currentTimeMillis() else cur.lastChangedAt
                            )
                        )
                    )
                }
            }
        }
    }

    SectionCard("Wallpaper Sets") {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            BuiltInWallpaperSets.sets.forEach { set ->
                val selected = look.wallpaperSetId == set.id
                val wp = remember(set.wallpaperId) { IosWallpapers.firstOrNull { it.id == set.wallpaperId } }
                Column(
                    modifier = Modifier
                        .width(142.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (wp != null) Color(0xFF151926) else Color(0xFF151926))
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) tokens.accent else Color(0x33FFFFFF),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            vm.updateSettings { BuiltInWallpaperSets.applySet(it, set) }
                        }
                        .padding(10.dp)
                ) {
                    if (wp != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(wallpaperBrush(wp))
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(set.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(set.subtitle, fontSize = 10.sp, lineHeight = 13.sp, color = Color(0xAAFFFFFF), maxLines = 2)
                }
            }
        }
    }

    SectionCard("Wallpaper Slideshow") {
        val ss = look.slideshow
        SwitchRow(
            title = "Wallpaper slideshow",
            checked = ss.enabled,
            subtitle = if (ss.uris.isEmpty()) "Rotate between chosen photos automatically"
            else "${ss.uris.size} photo(s) • showing #${ss.currentIndex.mod(ss.uris.size) + 1}"
        ) { on ->
            vm.updateSettings { s ->
                val cur = s.look.slideshow
                s.copy(
                    look = s.look.copy(
                        slideshow = cur.copy(
                            enabled = on,
                            lastChangedAt = if (on && cur.lastChangedAt == 0L) System.currentTimeMillis() else cur.lastChangedAt
                        )
                    )
                )
            }
        }
        ClickRow(
            title = "Add photos to slideshow",
            subtitle = "Pick multiple photos; read access stays saved across reboots",
            value = if (ss.uris.isEmpty()) "None" else "${ss.uris.size} selected"
        ) {
            runCatching { slideshowPicker.launch(arrayOf("image/*")) }.onFailure {
                vm.showToast("Could not open photo picker")
            }
        }
        if (ss.uris.isNotEmpty()) {
            val activeIdx = ss.currentIndex.mod(ss.uris.size)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                ss.uris.forEachIndexed { idx, uriStr ->
                    val isActive = idx == activeIdx
                    Box(
                        modifier = Modifier
                            .size(width = 58.dp, height = 86.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (isActive) 2.dp else 1.dp,
                                color = if (isActive) tokens.accent else Color(0x33FFFFFF),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                vm.updateSettings { s ->
                                    val cur = s.look.slideshow
                                    if (idx !in cur.uris.indices) s
                                    else s.copy(
                                        look = s.look.copy(
                                            slideshow = cur.copy(
                                                currentIndex = idx,
                                                lastChangedAt = System.currentTimeMillis()
                                            )
                                        )
                                    )
                                }
                            }
                    ) {
                        AsyncImage(
                            model = uriStr,
                            contentDescription = "Slideshow photo ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color(0xB3000000))
                                .clickable {
                                    vm.updateSettings { s ->
                                        val cur = s.look.slideshow
                                        val nextUris = cur.uris.filterIndexed { i, _ -> i != idx }
                                        val nextIdx = when {
                                            nextUris.isEmpty() -> 0
                                            idx < cur.currentIndex -> (cur.currentIndex - 1).coerceAtLeast(0)
                                            cur.currentIndex >= nextUris.size -> 0
                                            else -> cur.currentIndex
                                        }
                                        s.copy(
                                            look = s.look.copy(
                                                slideshow = cur.copy(uris = nextUris, currentIndex = nextIdx)
                                            )
                                        )
                                    }
                                }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove photo",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
        if (ss.enabled || ss.uris.isNotEmpty()) {
            val intervals = listOf(15 to "15m", 60 to "1h", 360 to "6h", 1440 to "24h")
            ChoiceRow(
                title = "Switch interval",
                options = intervals.map { it.first },
                selected = ss.intervalMinutes,
                label = { mins -> intervals.firstOrNull { it.first == mins }?.second ?: "${mins}m" }
            ) { mins ->
                vm.updateSettings { s ->
                    s.copy(look = s.look.copy(slideshow = s.look.slideshow.copy(intervalMinutes = mins)))
                }
            }
            SwitchRow(
                title = "Switch on unlock",
                checked = ss.onUnlock,
                subtitle = "Change wallpaper each time you unlock or return home"
            ) { on ->
                vm.updateSettings { s ->
                    s.copy(look = s.look.copy(slideshow = s.look.slideshow.copy(onUnlock = on)))
                }
            }
        }
        if (ss.uris.isNotEmpty()) {
            val activeIdx = ss.currentIndex.mod(ss.uris.size)
            ClickRow(
                title = "Next wallpaper",
                subtitle = if (ss.enabled) "Switch to the next photo now" else "Turn on slideshow above to show it on Home",
                value = "${activeIdx + 1} / ${ss.uris.size}"
            ) {
                vm.advanceSlideshowIfDue(onUnlock = false, force = true)
            }
            ClickRow(
                title = "Clear slideshow photos",
                titleColor = Color(0xFFFF6B6B)
            ) {
                vm.updateSettings { s ->
                    s.copy(
                        look = s.look.copy(
                            slideshow = s.look.slideshow.copy(uris = emptyList(), currentIndex = 0)
                        )
                    )
                }
            }
        }
    }

    SectionCard("Day / Night & Per-Page Wallpapers") {
        val dn = look.dayNightWallpaper
        SwitchRow(
            title = "Automatic Day / Night wallpaper",
            checked = dn.enabled,
            subtitle = "Switches wallpaper based on sun position or chosen hours"
        ) { on ->
            vm.updateSettings { it.copy(look = it.look.copy(dayNightWallpaper = dn.copy(enabled = on))) }
        }
        if (dn.enabled) {
            ChoiceRow(
                title = "Switch timing",
                options = DayNightSwitchMode.entries,
                selected = dn.mode,
                label = { it.title }
            ) { mode ->
                vm.updateSettings { it.copy(look = it.look.copy(dayNightWallpaper = dn.copy(mode = mode))) }
            }
            if (dn.mode == DayNightSwitchMode.SCHEDULE) {
                val hours = (5..10).toList()
                ChoiceRow(
                    title = "Day starts",
                    options = hours,
                    selected = (dn.dayStartMinute / 60).coerceIn(5, 10),
                    label = { "${it}:00" }
                ) { h ->
                    vm.updateSettings { it.copy(look = it.look.copy(dayNightWallpaper = dn.copy(dayStartMinute = h * 60))) }
                }
                val evening = (17..22).toList()
                ChoiceRow(
                    title = "Night starts",
                    options = evening,
                    selected = (dn.nightStartMinute / 60).coerceIn(17, 22),
                    label = { "${it}:00" }
                ) { h ->
                    vm.updateSettings { it.copy(look = it.look.copy(dayNightWallpaper = dn.copy(nightStartMinute = h * 60))) }
                }
            }
            ChoiceRow(
                title = "Day wallpaper preset",
                options = IosWallpapers.map { it.id },
                selected = dn.dayPresetId,
                label = { id -> IosWallpapers.firstOrNull { it.id == id }?.name ?: id }
            ) { pid ->
                vm.updateSettings { it.copy(look = it.look.copy(dayNightWallpaper = dn.copy(dayPresetId = pid, dayPhotoUri = null))) }
            }
            ClickRow("Choose Day photo", value = if (dn.dayPhotoUri != null) "Custom photo" else "Preset") {
                pickingDayNightPhoto = true
                imagePicker.launch(arrayOf("image/*"))
            }
            ChoiceRow(
                title = "Night wallpaper preset",
                options = IosWallpapers.map { it.id },
                selected = dn.nightPresetId,
                label = { id -> IosWallpapers.firstOrNull { it.id == id }?.name ?: id }
            ) { pid ->
                vm.updateSettings { it.copy(look = it.look.copy(dayNightWallpaper = dn.copy(nightPresetId = pid, nightPhotoUri = null))) }
            }
            ClickRow("Choose Night photo", value = if (dn.nightPhotoUri != null) "Custom photo" else "Preset") {
                pickingDayNightPhoto = false
                imagePicker.launch(arrayOf("image/*"))
            }
        }

        SwitchRow(
            title = "Different wallpaper per home page",
            checked = look.perPageWallpapersEnabled,
            subtitle = "Each home page fades to its own backdrop"
        ) { on ->
            vm.updateSettings { it.copy(look = it.look.copy(perPageWallpapersEnabled = on)) }
        }
        if (look.perPageWallpapersEnabled) {
            val pageCount = when (settings.homeMode) {
                HomeMode.IOS -> settings.ios.pageCount
                else -> settings.nova.pageCount
            }.coerceIn(1, 6)
            for (p in 0 until pageCount) {
                val cur = look.pageWallpapers[p]
                val label = when {
                    cur.isNullOrBlank() -> "Default"
                    cur.startsWith("preset:") -> IosWallpapers.firstOrNull { it.id == cur.removePrefix("preset:") }?.name ?: "Preset"
                    else -> "Custom photo"
                }
                ClickRow("Page ${p + 1} wallpaper", subtitle = "Tap to pick photo or hold to clear", value = label) {
                    pickingPageWallpaper = p
                    imagePicker.launch(arrayOf("image/*"))
                }
            }
            if (look.pageWallpapers.isNotEmpty()) {
                ClickRow("Clear per-page wallpapers") {
                    vm.updateSettings { it.copy(look = it.look.copy(pageWallpapers = emptyMap())) }
                }
            }
        }

        ClickRow(
            title = "Live wallpaper",
            subtitle = "Set OmniHome Aurora Waves as system animated wallpaper"
        ) {
            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(
                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    ComponentName(context, OmniLiveWallpaperService::class.java)
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val ok = runCatching { context.startActivity(intent); true }.getOrDefault(false)
            if (!ok) {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_SET_WALLPAPER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }
}

@Composable
fun EdgePanelSettingsSection(vm: MainViewModel, settings: LauncherSettings) {
    val ep = settings.edgePanel
    SectionCard("Edge Panel") {
        SwitchRow(
            title = "Enable Edge Panel",
            checked = ep.enabled,
            subtitle = "Swipe handle on screen edge for apps, people, shortcuts & tasks"
        ) { on ->
            vm.updateSettings { it.copy(edgePanel = ep.copy(enabled = on)) }
        }
        if (ep.enabled) {
            ClickRow("Open Edge Panel now") {
                vm.setSettingsOpen(false)
                vm.setEdgePanelOpen(true)
            }
            ChoiceRow(
                title = "Side",
                options = EdgePanelSide.entries,
                selected = ep.side,
                label = { it.title }
            ) { side ->
                vm.updateSettings { it.copy(edgePanel = ep.copy(side = side)) }
            }
            SliderRow(
                title = "Handle vertical position",
                valueText = "${(ep.handleYFraction * 100).toInt()}%",
                value = ep.handleYFraction,
                range = 0.1f..0.85f
            ) { v ->
                vm.updateSettings { it.copy(edgePanel = ep.copy(handleYFraction = v)) }
            }
            SliderRow(
                title = "Handle length",
                valueText = "${ep.handleHeightDp} dp",
                value = ep.handleHeightDp.toFloat(),
                range = 52f..170f
            ) { v ->
                vm.updateSettings { it.copy(edgePanel = ep.copy(handleHeightDp = v.roundToInt())) }
            }
            SliderRow(
                title = "Handle thickness",
                valueText = "${ep.handleWidthDp} dp",
                value = ep.handleWidthDp.toFloat(),
                range = 10f..32f
            ) { v ->
                vm.updateSettings { it.copy(edgePanel = ep.copy(handleWidthDp = v.roundToInt())) }
            }
            SliderRow(
                title = "Handle opacity",
                valueText = "${(ep.alpha * 100).toInt()}%",
                value = ep.alpha,
                range = 0.15f..0.90f
            ) { v ->
                vm.updateSettings { it.copy(edgePanel = ep.copy(alpha = v)) }
            }
            SliderRow(
                title = "Panel opacity",
                valueText = "${(ep.panelAlpha * 100).toInt()}%",
                value = ep.panelAlpha,
                range = 0.45f..0.98f
            ) { v ->
                vm.updateSettings { it.copy(edgePanel = ep.copy(panelAlpha = v)) }
            }
            SwatchRow(
                title = "Handle colour",
                selected = ep.colorHex,
                colors = listOf(0xFFFFFFFFL, 0xFF38BDF8L, 0xFF6366F1L, 0xFFFB7185L, 0xFF22C55EL, 0xFFF59E0BL, 0xFF0F172AL)
            ) { c ->
                vm.updateSettings { it.copy(edgePanel = ep.copy(colorHex = c)) }
            }
        }
    }
}

@Composable
fun RoutinesLayoutsAndMoreSettingsSection(vm: MainViewModel, settings: LauncherSettings) {
    val tokens = LocalOmniTokens.current
    var showNewRoutineDialog by remember { mutableStateOf(false) }
    var showSaveLayoutDialog by remember { mutableStateOf(false) }
    var renamingLayout by remember { mutableStateOf<SavedHomeLayout?>(null) }

    SectionCard("Routines") {
        ClickRow(
            title = "Add routine",
            subtitle = "Auto-switch layout, theme, wallpaper or focus pages by time, day or earphones",
            value = "${settings.routines.size} active"
        ) {
            showNewRoutineDialog = true
        }
        settings.routines.forEach { routine ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(routine.name, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    val summary = when (routine.trigger) {
                        RoutineTriggerType.EARPHONES -> "When earphones connected"
                        RoutineTriggerType.DAYS -> "Days: ${routine.days.joinToString(",")}"
                        RoutineTriggerType.TIME_RANGE -> {
                            val sh = routine.startMinute / 60
                            val eh = routine.endMinute / 60
                            "${sh}:00 - ${eh}:00"
                        }
                    }
                    Text(summary, fontSize = 11.sp, color = Color(0x99FFFFFF))
                }
                androidx.compose.material3.Switch(
                    checked = routine.enabled,
                    onCheckedChange = { on ->
                        vm.updateSettings { s ->
                            s.copy(routines = s.routines.map { if (it.id == routine.id) it.copy(enabled = on) else it })
                        }
                    }
                )
                IconButton(onClick = {
                    vm.updateSettings { s ->
                        s.copy(routines = s.routines.filterNot { it.id == routine.id })
                    }
                }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete routine")
                }
            }
        }
    }

    SectionCard("Saved Home Layouts") {
        ClickRow(
            title = "Save current home layout",
            subtitle = "Store icons, widgets, folders & wallpaper as a switchable setup",
            value = "${settings.savedLayouts.size} saved"
        ) {
            showSaveLayoutDialog = true
        }
        settings.savedLayouts.forEach { saved ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        vm.loadSavedHomeLayout(saved.id)
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(saved.name, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${saved.homeMode.title} • ${saved.widgets.size} widgets", fontSize = 11.sp, color = Color(0x99FFFFFF))
                }
                TextButton(onClick = { vm.loadSavedHomeLayout(saved.id) }) {
                    Text("Switch", color = tokens.accent, fontSize = 12.sp)
                }
                IconButton(onClick = { renamingLayout = saved }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Rename", modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = {
                        vm.updateSettings { s -> s.copy(savedLayouts = s.savedLayouts.filterNot { it.id == saved.id }) }
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                }
            }
        }
    }

    SectionCard("Focus Pages, Lock-Style Page & Reachability") {
        val pageCount = if (settings.homeMode == HomeMode.IOS) settings.ios.pageCount else settings.nova.pageCount
        if (pageCount > 1 && (settings.homeMode == HomeMode.GRID || settings.homeMode == HomeMode.IOS)) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Hide home pages (Focus mode)", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    for (p in 0 until pageCount) {
                        val hidden = p in settings.look.hiddenHomePages
                        FilterChip(
                            selected = hidden,
                            onClick = {
                                vm.updateSettings { s ->
                                    val cur = s.look.hiddenHomePages.toMutableList()
                                    if (p in cur) cur.remove(p) else if (cur.size < pageCount - 1) cur.add(p)
                                    s.copy(look = s.look.copy(hiddenHomePages = cur))
                                }
                            },
                            label = { Text("Hide Page ${p + 1}", fontSize = 11.sp) }
                        )
                    }
                }
            }
        }
        SwitchRow(
            title = "Lock-style launcher page",
            checked = settings.lockPageEnabled,
            subtitle = "In-launcher big clock page with alarm, music & notifications (not OS lock screen)"
        ) { on ->
            vm.updateSettings { it.copy(lockPageEnabled = on) }
        }
        if (settings.lockPageEnabled) {
            ClickRow("Open Lock-style page preview") {
                vm.setSettingsOpen(false)
                vm.setLockPageOpen(true)
            }
        }
        SwitchRow(
            title = "One-hand mode",
            checked = settings.oneHandMode,
            subtitle = "Pulls home screen lower for easier thumb reach"
        ) { on ->
            vm.updateSettings { it.copy(oneHandMode = on) }
        }
        SwitchRow(
            title = "Landscape home screen",
            checked = settings.allowLandscape,
            subtitle = "Allow OmniHome to rotate sideways when auto-rotate is on"
        ) { on ->
            vm.updateSettings { it.copy(allowLandscape = on) }
        }
        ChoiceRow(
            title = "Web search engine",
            options = WebSearchEngine.entries,
            selected = settings.searchEngine,
            label = { it.title }
        ) { engine ->
            vm.updateSettings { it.copy(searchEngine = engine) }
        }
    }

    if (showSaveLayoutDialog) {
        LayoutNameDialog(
            title = "Save Home Layout",
            initial = "Setup ${settings.savedLayouts.size + 1}",
            onSave = { name ->
                val snap = LayoutSnapshotHelper.captureCurrentLayout(name, settings)
                vm.updateSettings { it.copy(savedLayouts = it.savedLayouts + snap) }
                showSaveLayoutDialog = false
            },
            onDismiss = { showSaveLayoutDialog = false }
        )
    }

    val renameTarget = renamingLayout
    if (renameTarget != null) {
        LayoutNameDialog(
            title = "Rename Layout",
            initial = renameTarget.name,
            onSave = { name ->
                vm.updateSettings { s ->
                    s.copy(savedLayouts = s.savedLayouts.map { if (it.id == renameTarget.id) it.copy(name = name) else it })
                }
                renamingLayout = null
            },
            onDismiss = { renamingLayout = null }
        )
    }

    if (showNewRoutineDialog) {
        RoutineEditorDialog(
            settings = settings,
            onSave = { r ->
                vm.updateSettings { it.copy(routines = it.routines + r) }
                showNewRoutineDialog = false
            },
            onDismiss = { showNewRoutineDialog = false }
        )
    }
}

@Composable
private fun LayoutNameDialog(
    title: String,
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Name") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim().ifEmpty { initial }) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RoutineEditorDialog(
    settings: LauncherSettings,
    onSave: (LauncherRoutine) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("Work Focus") }
    var trigger by remember { mutableStateOf(RoutineTriggerType.TIME_RANGE) }
    var startHour by remember { mutableIntStateOf(9) }
    var endHour by remember { mutableIntStateOf(18) }
    var days by remember { mutableStateOf(listOf(1, 2, 3, 4, 5)) }
    var targetHome by remember { mutableStateOf<HomeMode?>(null) }
    var targetWpSet by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Routine") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Routine name") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Trigger", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    RoutineTriggerType.entries.forEach { t ->
                        FilterChip(
                            selected = trigger == t,
                            onClick = { trigger = t },
                            label = { Text(t.title, fontSize = 11.sp) }
                        )
                    }
                }
                if (trigger == RoutineTriggerType.TIME_RANGE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startHour.toString(),
                            onValueChange = { startHour = it.toIntOrNull()?.coerceIn(0, 23) ?: startHour },
                            label = { Text("Start hr") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = endHour.toString(),
                            onValueChange = { endHour = it.toIntOrNull()?.coerceIn(0, 23) ?: endHour },
                            label = { Text("End hr") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (trigger == RoutineTriggerType.DAYS || trigger == RoutineTriggerType.TIME_RANGE) {
                    val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        dayLabels.forEachIndexed { idx, lbl ->
                            val d = idx + 1
                            FilterChip(
                                selected = d in days,
                                onClick = { days = if (d in days) days - d else days + d },
                                label = { Text(lbl, fontSize = 10.sp) }
                            )
                        }
                    }
                }
                Text("Switch home mode (optional)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(selected = targetHome == null, onClick = { targetHome = null }, label = { Text("Keep", fontSize = 11.sp) })
                    HomeMode.entries.forEach { m ->
                        FilterChip(selected = targetHome == m, onClick = { targetHome = m }, label = { Text(m.title, fontSize = 11.sp) })
                    }
                }
                Text("Switch wallpaper set (optional)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(selected = targetWpSet == null, onClick = { targetWpSet = null }, label = { Text("Keep", fontSize = 11.sp) })
                    BuiltInWallpaperSets.sets.forEach { ws ->
                        FilterChip(selected = targetWpSet == ws.id, onClick = { targetWpSet = ws.id }, label = { Text(ws.name, fontSize = 11.sp) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    LauncherRoutine(
                        id = "rt-${UUID.randomUUID().toString().take(8)}",
                        name = name.trim().ifEmpty { "Routine" },
                        enabled = true,
                        trigger = trigger,
                        startMinute = startHour * 60,
                        endMinute = endHour * 60,
                        days = days,
                        targetHomeMode = targetHome,
                        targetWallpaperSetId = targetWpSet
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}