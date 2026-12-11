package com.omnihome.launcher.ui.home

import android.app.AlarmManager
import android.content.Context
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.omnihome.launcher.data.repository.SmartMathEvaluator
import kotlin.math.roundToInt
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.AppMenuRequest
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.AppCategory
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.HomeFolder
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.components.AppIconButton
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.AppIconTile
import com.omnihome.launcher.ui.components.BoundsHolder
import com.omnihome.launcher.ui.components.trackIconBounds
import com.omnihome.launcher.ui.components.FolderIconImage
import com.omnihome.launcher.ui.components.IconLabel
import com.omnihome.launcher.ui.components.LabelShadow
import com.omnihome.launcher.ui.components.MultiAppPickerDialog
import com.omnihome.launcher.ui.components.executeLauncherPageHit
import com.omnihome.launcher.ui.components.homeGestures
import com.omnihome.launcher.ui.components.matchLauncherPages
import com.omnihome.launcher.ui.home.smart.SmartCategory
import com.omnihome.launcher.ui.home.smart.SmartCategoryDialog
import com.omnihome.launcher.ui.home.smart.SmartChoiceDialog
import com.omnihome.launcher.ui.home.smart.SmartClockStyle
import com.omnihome.launcher.ui.home.smart.SmartFavouritesItems
import com.omnihome.launcher.ui.home.smart.SmartFeedPage
import com.omnihome.launcher.ui.home.smart.SmartFolderIcon
import com.omnihome.launcher.ui.home.smart.SmartFolderMenu
import com.omnihome.launcher.ui.home.smart.SmartFolderPopup
import com.omnihome.launcher.ui.home.smart.SmartHomeIconMenu
import com.omnihome.launcher.ui.home.smart.SmartIcon
import com.omnihome.launcher.ui.home.smart.SmartOps
import com.omnihome.launcher.ui.home.smart.SmartPage
import com.omnihome.launcher.ui.home.smart.SmartPopupWidgetOverlay
import com.omnihome.launcher.ui.home.smart.SmartSort
import com.omnihome.launcher.ui.home.smart.SmartWeatherPanel
import com.omnihome.launcher.ui.home.smart.smartAddAppToFolder
import com.omnihome.launcher.ui.home.smart.smartCategoryIcon
import com.omnihome.launcher.ui.home.smart.smartMoveFolder
import com.omnihome.launcher.ui.home.smart.smartSaveFolder
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.iconShapeToCompose
import com.omnihome.launcher.ui.widgets.weatherIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun categoryIcon(category: AppCategory?): ImageVector = when (category) {
    null -> Icons.Rounded.Apps
    AppCategory.COMMUNICATION -> Icons.Rounded.Call
    AppCategory.SOCIAL -> Icons.Rounded.Group
    AppCategory.INTERNET -> Icons.Rounded.Language
    AppCategory.MEDIA -> Icons.Rounded.PlayCircle
    AppCategory.GAMES -> Icons.Rounded.SportsEsports
    AppCategory.FINANCE -> Icons.Rounded.AccountBalanceWallet
    AppCategory.SHOPPING -> Icons.Rounded.ShoppingCart
    AppCategory.PRODUCTIVITY -> Icons.Rounded.Work
    AppCategory.UTILITIES -> Icons.Rounded.Build
    AppCategory.SETTINGS -> Icons.Rounded.Settings
    AppCategory.OTHER -> Icons.Rounded.MoreHoriz
}

/**
 * Smart style: a calm home page with clock and favourite apps, an app page sorted into
 * categories, a widget page and an optional news page. Which pages exist and their order
 * come from the page manager.
 */
@Composable
fun SmartHome(vm: MainViewModel, settings: LauncherSettings, appMap: Map<String, AppEntry>, apps: List<AppEntry>) {
    val pages = remember(settings.smart.pages) { SmartOps.pages(settings.smart) }
    // a changed page list starts the pager again on Home
    key(pages) { SmartPager(vm, settings, appMap, apps, pages) }
}

@Composable
private fun SmartPager(
    vm: MainViewModel,
    settings: LauncherSettings,
    appMap: Map<String, AppEntry>,
    apps: List<AppEntry>,
    pages: List<SmartPage>
) {
    val scope = rememberCoroutineScope()
    val homeIndex = pages.indexOf(SmartPage.HOME).coerceAtLeast(0)
    val appsIndex = pages.indexOf(SmartPage.APPS).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = homeIndex, pageCount = { pages.size })
    val drawerOpen by vm.isDrawerOpen.collectAsState()

    var weatherOpen by remember { mutableStateOf(false) }
    var iconMenu by remember { mutableStateOf<AppMenuRequest?>(null) }
    // widget id and the title shown above it
    var popup by remember { mutableStateOf<Pair<String, String>?>(null) }
    var reorderMode by remember { mutableStateOf(false) }
    var isDraggingFav by remember { mutableStateOf(false) }
    var openHomeFolderId by remember { mutableStateOf<String?>(null) }
    var homeFolderMenu by remember { mutableStateOf<Pair<String, Rect>?>(null) }
    // null closed, "" create from scratch, otherwise pre-select this app key
    var creatingHomeFolderForKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(settings.smart.lockHome) {
        if (settings.smart.lockHome) reorderMode = false
    }
    LaunchedEffect(Unit) {
        vm.homeEvents.collect {
            weatherOpen = false
            iconMenu = null
            popup = null
            reorderMode = false
            isDraggingFav = false
            openHomeFolderId = null
            homeFolderMenu = null
            creatingHomeFolderForKey = null
            pagerState.animateScrollToPage(homeIndex)
        }
    }
    LaunchedEffect(Unit) {
        vm.editHomeEvents.collect {
            pagerState.animateScrollToPage(homeIndex)
            reorderMode = true
        }
    }
    // "app drawer" in this style is the app page
    LaunchedEffect(drawerOpen) {
        if (drawerOpen) {
            vm.setDrawerOpen(false)
            pagerState.animateScrollToPage(appsIndex)
        }
    }
    BackHandler(enabled = pagerState.currentPage != homeIndex) { scope.launch { pagerState.animateScrollToPage(homeIndex) } }
    BackHandler(enabled = reorderMode) { reorderMode = false }

    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !reorderMode && !isDraggingFav,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            when (pages[page]) {
                SmartPage.WIDGETS -> SmartWidgetPage(vm, settings)
                SmartPage.HOME -> SmartHomePage(
                    vm = vm,
                    settings = settings,
                    appMap = appMap,
                    reorderMode = reorderMode,
                    onExitReorder = { reorderMode = false },
                    onDraggingChange = { isDraggingFav = it },
                    onDismissIconMenu = { iconMenu = null },
                    onOpenApps = { scope.launch { pagerState.animateScrollToPage(appsIndex) } },
                    onOpenWeather = { weatherOpen = true },
                    onIconMenu = { iconMenu = it },
                    onPopup = { id, title -> popup = id to title },
                    onOpenFolder = { openHomeFolderId = it },
                    onFolderMenu = { id, rect -> homeFolderMenu = id to rect },
                    onCreateFolder = { creatingHomeFolderForKey = "" }
                )
                SmartPage.APPS -> SmartAppPage(vm, settings, apps, appMap)
                SmartPage.FEED -> SmartFeedPage(vm, settings)
                SmartPage.SEARCH -> SmartSearchPage(vm, settings, apps)
            }
        }

        // each of these closes with Back by itself, one at a time
        if (weatherOpen) SmartWeatherPanel(vm) { weatherOpen = false }
        val shownPopup = popup
        if (shownPopup != null) {
            SmartPopupWidgetOverlay(vm, settings, shownPopup.first, shownPopup.second) { popup = null }
        }
        val menu = iconMenu
        if (menu != null) {
            SmartHomeIconMenu(
                vm = vm,
                settings = settings,
                appMap = appMap,
                appKey = menu.appKey,
                anchor = menu.anchor,
                onCreateFolder = { creatingHomeFolderForKey = menu.appKey },
                onAddToFolder = { folderId ->
                    vm.updateSettings { s ->
                        val nextFolders = smartAddAppToFolder(s.smart.homeFolders, folderId, menu.appKey)
                        SmartOps.update(s) { it.copy(homeFolders = nextFolders) }
                            .copy(smartHomeKeys = s.smartHomeKeys - menu.appKey)
                    }
                    vm.showToast("Added to folder")
                },
                onStartReorder = { reorderMode = true }
            ) { iconMenu = null }
        }

        val folderMenuPair = homeFolderMenu
        val menuFolder = folderMenuPair?.let { pair -> settings.smart.homeFolders.firstOrNull { it.id == pair.first } }
        if (folderMenuPair != null && menuFolder != null) {
            val idx = settings.smart.homeFolders.indexOfFirst { it.id == menuFolder.id }
            SmartFolderMenu(
                settings = settings,
                appMap = appMap,
                folder = menuFolder,
                anchor = folderMenuPair.second,
                isHomeFolder = true,
                canMoveEarlier = idx > 0,
                canMoveLater = idx >= 0 && idx < settings.smart.homeFolders.lastIndex,
                onOpen = { openHomeFolderId = menuFolder.id },
                onRename = { nextName ->
                    vm.updateSettings { s ->
                        SmartOps.update(s) { c ->
                            c.copy(homeFolders = c.homeFolders.map { if (it.id == menuFolder.id) it.copy(name = nextName) else it })
                        }
                    }
                },
                onUpdateApps = { nextName, keys ->
                    vm.updateSettings { s ->
                        val nextFolders = smartSaveFolder(s.smart.homeFolders, menuFolder.id, nextName, keys)
                        SmartOps.update(s) { it.copy(homeFolders = nextFolders) }
                            .copy(smartHomeKeys = s.smartHomeKeys - keys.toSet())
                    }
                },
                onChangeStyle = { style ->
                    vm.updateSettings { s ->
                        SmartOps.update(s) { c ->
                            c.copy(homeFolders = c.homeFolders.map { if (it.id == menuFolder.id) it.copy(style = style) else it })
                        }
                    }
                },
                onMove = { delta ->
                    vm.updateSettings { s ->
                        SmartOps.update(s) { c -> c.copy(homeFolders = smartMoveFolder(c.homeFolders, menuFolder.id, delta)) }
                    }
                },
                onUngroupToHome = {
                    vm.updateSettings { s ->
                        val merged = (s.smartHomeKeys + menuFolder.appKeys).distinct().take(12)
                        SmartOps.update(s) { c ->
                            c.copy(homeFolders = c.homeFolders.filterNot { it.id == menuFolder.id })
                        }.copy(smartHomeKeys = merged)
                    }
                    vm.showToast("Apps moved back to Home")
                },
                onDelete = {
                    vm.updateSettings { s ->
                        SmartOps.update(s) { c -> c.copy(homeFolders = c.homeFolders.filterNot { it.id == menuFolder.id }) }
                    }
                },
                onDismiss = { homeFolderMenu = null }
            )
        }

        val openFolder = openHomeFolderId?.let { id -> settings.smart.homeFolders.firstOrNull { it.id == id } }
        if (openFolder != null) {
            SmartFolderPopup(
                vm = vm,
                settings = settings,
                appMap = appMap,
                folder = openFolder,
                isHomeFolder = true,
                onUpdateFolder = { updated ->
                    vm.updateSettings { s ->
                        SmartOps.update(s) { c ->
                            c.copy(homeFolders = c.homeFolders.map { if (it.id == updated.id) updated else it })
                        }
                    }
                },
                onDeleteFolder = {
                    vm.updateSettings { s ->
                        SmartOps.update(s) { c -> c.copy(homeFolders = c.homeFolders.filterNot { it.id == openFolder.id }) }
                    }
                },
                onDismiss = { openHomeFolderId = null }
            )
        }

        val startKey = creatingHomeFolderForKey
        if (startKey != null) {
            val visible = remember(apps) { apps.filter { !it.isHidden }.sortedBy { it.displayName.lowercase() } }
            val initialKeys = remember(startKey) { if (startKey.isBlank()) emptyList() else listOf(startKey) }
            MultiAppPickerDialog(
                title = "Create home folder",
                apps = visible,
                initial = initialKeys,
                settings = settings,
                initialName = "Folder",
                onDismiss = { creatingHomeFolderForKey = null },
                onDone = { name, keys ->
                    creatingHomeFolderForKey = null
                    if (keys.isNotEmpty()) {
                        vm.updateSettings { s ->
                            val nextFolders = smartSaveFolder(s.smart.homeFolders, null, name, keys)
                            SmartOps.update(s) { it.copy(homeFolders = nextFolders) }
                                .copy(smartHomeKeys = s.smartHomeKeys - keys.toSet())
                        }
                        vm.showToast("Folder created")
                    }
                }
            )
        }
    }
}

private sealed interface SmartHomeTile {
    val tileKey: String
    data class App(val app: AppEntry) : SmartHomeTile {
        override val tileKey: String get() = "app:${app.key}"
    }
    data class Folder(val folder: HomeFolder) : SmartHomeTile {
        override val tileKey: String get() = "fld:${folder.id}"
    }
}

@Composable
private fun SmartHomePage(
    vm: MainViewModel,
    settings: LauncherSettings,
    appMap: Map<String, AppEntry>,
    reorderMode: Boolean,
    onExitReorder: () -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    onDismissIconMenu: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenWeather: () -> Unit,
    onIconMenu: (AppMenuRequest) -> Unit,
    onPopup: (String, String) -> Unit,
    onOpenFolder: (String) -> Unit,
    onFolderMenu: (String, Rect) -> Unit,
    onCreateFolder: () -> Unit
) {
    val t by vm.telemetry.collectAsState()
    val media by vm.mediaState.collectAsState()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val tokens = LocalOmniTokens.current
    val cfg = settings.smart
    val shadow = TextStyle(shadow = LabelShadow)
    val plain = remember { MutableInteractionSource() }
    val homeApps = remember(settings.smartHomeKeys, appMap) { settings.smartHomeKeys.mapNotNull { appMap[it] } }
    val homeTiles = remember(homeApps, cfg.homeFolders) {
        homeApps.map { SmartHomeTile.App(it) } + cfg.homeFolders.map { SmartHomeTile.Folder(it) }
    }

    var dragKey by remember { mutableStateOf<String?>(null) }
    var dragFingerRoot by remember { mutableStateOf(Offset.Zero) }
    var dragGrabOffset by remember { mutableStateOf(Offset.Zero) }
    var dragStartRect by remember { mutableStateOf(Rect.Zero) }
    var dragIconSize by remember { mutableStateOf(58.dp) }
    var hoverKey by remember { mutableStateOf<String?>(null) }
    var favOrigin by remember { mutableStateOf(Offset.Zero) }
    val appBounds = remember { mutableStateMapOf<String, Rect>() }

    LaunchedEffect(dragKey) { onDraggingChange(dragKey != null) }
    LaunchedEffect(cfg.lockHome) {
        if (cfg.lockHome) {
            dragKey = null
            hoverKey = null
        }
    }
    val nextAlarm = remember(t.minutes, cfg.showAlarm) {
        if (!cfg.showAlarm) null
        else runCatching {
            val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            manager.nextAlarmClock?.triggerTime?.let { time ->
                DateFormat.format(if (DateFormat.is24HourFormat(context)) "EEE HH:mm" else "EEE h:mm a", time).toString()
            }
        }.getOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .homeGestures(vm, settings.gestures, onLongPress = { vm.setHomeMenuOpen(true) })
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(40.dp))
        if (cfg.showClock) {
            Column(Modifier.clickable(interactionSource = plain, indication = null) { vm.openClockApp() }) {
                when (cfg.clockStyle) {
                    SmartClockStyle.STACKED -> {
                        Text(t.timeText.substringBefore(":"), color = Color.White, fontSize = 84.sp, lineHeight = 84.sp, fontWeight = FontWeight.Bold, style = shadow)
                        Text(
                            t.timeText.substringAfter(":", "") + if (t.amPm.isNotBlank()) " ${t.amPm}" else "",
                            color = Color.White, fontSize = 84.sp, lineHeight = 84.sp, fontWeight = FontWeight.Thin, style = shadow
                        )
                    }
                    else -> {
                        val size = if (cfg.clockStyle == SmartClockStyle.SMALL) 44 else 72
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                t.timeText, color = Color.White, fontSize = size.sp, lineHeight = (size + 4).sp,
                                fontWeight = if (cfg.clockStyle == SmartClockStyle.BOLD) FontWeight.Bold else FontWeight.Light, style = shadow
                            )
                            if (t.amPm.isNotBlank()) {
                                Text(t.amPm, color = Color.White, fontSize = 18.sp, style = shadow, modifier = Modifier.padding(start = 6.dp, bottom = (size / 5).dp))
                            }
                        }
                    }
                }
            }
        }
        if (cfg.showDate) {
            Text(
                "${t.dayOfWeek}, ${t.dayOfMonth} ${t.monthName}",
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium, style = shadow,
                modifier = Modifier.clickable(interactionSource = plain, indication = null) { vm.openCalendarApp() }
            )
        }
        if (nextAlarm != null || cfg.showBattery) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                if (nextAlarm != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable(interactionSource = plain, indication = null) { vm.openClockApp() }
                    ) {
                        Icon(Icons.Rounded.Alarm, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("  $nextAlarm", color = Color.White, fontSize = 14.sp, style = shadow)
                    }
                    if (cfg.showBattery) Spacer(Modifier.width(16.dp))
                }
                if (cfg.showBattery) {
                    Icon(
                        if (t.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryFull,
                        null, tint = Color.White, modifier = Modifier.size(16.dp)
                    )
                    Text(" ${t.batteryPercent}%", color = Color.White, fontSize = 14.sp, style = shadow)
                }
            }
        }
        if (cfg.showWeather) {
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(interactionSource = plain, indication = null) {
                    if (t.weatherLoaded) onOpenWeather() else vm.requestPermission("location")
                }
            ) {
                if (t.weatherLoaded) {
                    Icon(weatherIcon(t.weatherCode), null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(
                        "  ${t.weatherTempC}°  ${t.weatherCondition}" + if (t.weatherPlace.isNotBlank()) "  •  ${t.weatherPlace}" else "",
                        color = Color.White, fontSize = 14.sp, style = shadow, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Icon(Icons.Rounded.LocationOn, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("  Tap to show the weather", color = Color(0xE6FFFFFF), fontSize = 14.sp, style = shadow)
                }
            }
        }
        if (cfg.showEvent && t.calendarPermission && t.nextCalendarEvent.isNotBlank() && t.nextCalendarEvent != "No upcoming events") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .clickable(interactionSource = plain, indication = null) { vm.openCalendarApp() }
            ) {
                Icon(Icons.Rounded.Event, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text("  ${t.nextCalendarEvent}", color = Color.White, fontSize = 14.sp, style = shadow, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (cfg.showMedia && media.hasSession) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(top = 14.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(tokens.glassSurface.copy(alpha = 0.55f))
                    .clickable { media.packageName?.let { vm.launchPackage(it) } }
                    .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            ) {
                Icon(Icons.Rounded.MusicNote, null, tint = tokens.textPrimary, modifier = Modifier.size(18.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                ) {
                    Text(media.title, color = tokens.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (media.artist.isNotBlank()) Text(media.artist, color = tokens.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                RoundIconButton(if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, tint = tokens.textPrimary) { OmniNotificationListenerService.togglePlayPause() }
                RoundIconButton(Icons.Rounded.SkipNext, tint = tokens.textPrimary) { OmniNotificationListenerService.skipNext() }
            }
        }

        Spacer(Modifier.weight(1f))

        if (homeTiles.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 16.dp)
            ) {
                Text(
                    "Open the app page, hold an app and choose Add to Home",
                    color = Color(0xCCFFFFFF), fontSize = 13.sp, style = shadow
                )
                if (!cfg.lockHome) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Create folder",
                        color = tokens.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tokens.glassSurface.copy(alpha = 0.65f))
                            .clickable { onCreateFolder() }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        } else if (reorderMode && !cfg.lockHome) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 10.dp)
                    .clip(CircleShape)
                    .background(tokens.glassSurface.copy(alpha = 0.78f))
                    .border(1.dp, tokens.glassStroke, CircleShape)
                    .padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 5.dp)
            ) {
                Text("Drag apps to reorder", color = tokens.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text(
                    "+ Folder",
                    color = tokens.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.textPrimary.copy(alpha = 0.14f))
                        .clickable { onCreateFolder() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
                Text(
                    "Done",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.accent)
                        .clickable { onExitReorder() }
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned { favOrigin = it.boundsInRoot().topLeft }
        ) {
            val available = maxWidth
            SmartFavouritesItems(
                items = homeTiles,
                itemKey = { it.tileKey },
                cfg = cfg,
                settings = settings,
                maxWidth = available,
                rowScrollEnabled = !reorderMode && dragKey == null
            ) { tile, size, label ->
                when (tile) {
                    is SmartHomeTile.App -> {
                        val app = tile.app
                        val doubleKey = cfg.doubleTap[app.key]?.takeIf { it in appMap }
                        val popupId = cfg.popupWidgets[app.key]?.takeIf { id -> settings.widgets.any { it.id == id } }
                        val onDouble: (() -> Unit)? = if (doubleKey != null) {
                            { vm.launchKey(doubleKey, vm.boundsTracker.visibleBoundsFor(app.key) ?: appBounds[app.key]) }
                        } else null
                        val isDragged = dragKey == app.key
                        val isHoverTarget = dragKey != null && hoverKey == app.key && dragKey != app.key
                        val slotScale by animateFloatAsState(if (isHoverTarget) 1.1f else 1f, label = "smartSlotScale")
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .onGloballyPositioned { appBounds[app.key] = it.boundsInRoot() }
                                .graphicsLayer {
                                    alpha = if (isDragged) 0.18f else 1f
                                    scaleX = slotScale
                                    scaleY = slotScale
                                }
                                .then(
                                    if (isHoverTarget) Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(tokens.accent.copy(alpha = 0.22f))
                                        .border(1.5.dp, tokens.accent, RoundedCornerShape(16.dp))
                                    else if (reorderMode && !isDragged) Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(16.dp))
                                    else Modifier
                                )
                        ) {
                            SmartIcon(
                                app = app,
                                settings = settings,
                                iconSize = size,
                                showLabel = label,
                                onTap = {
                                    if (!reorderMode) vm.launchApp(app, vm.boundsTracker.visibleBoundsFor(app.key) ?: appBounds[app.key])
                                },
                                onDoubleTap = if (reorderMode) null else onDouble,
                                onSwipeUp = if (reorderMode) null else {
                                    {
                                        when {
                                            popupId != null -> onPopup(popupId, app.displayName)
                                            app.swipeUpKey != null -> vm.handleIconSwipeUp(app)
                                            else -> vm.executeGesture(settings.gestures.swipeUp, "swipeUp")
                                        }
                                    }
                                },
                                onLongPress = { rect ->
                                    if (cfg.lockHome) vm.showToast("The home page is locked. Unlock it in Settings, Home.")
                                    else onIconMenu(AppMenuRequest(app.key, rect))
                                },
                                canReorderDrag = !cfg.lockHome && homeApps.size > 1,
                                reorderImmediate = reorderMode && !cfg.lockHome,
                                onReorderDragStart = { localDown ->
                                    onDismissIconMenu()
                                    val rect = appBounds[app.key] ?: Rect.Zero
                                    dragKey = app.key
                                    dragIconSize = size
                                    dragStartRect = rect
                                    dragGrabOffset = localDown
                                    dragFingerRoot = rect.topLeft + localDown
                                    hoverKey = app.key
                                },
                                onReorderDragMove = { localPos ->
                                    val pt = dragStartRect.topLeft + localPos
                                    dragFingerRoot = pt
                                    val directHit = homeApps.firstOrNull { a -> appBounds[a.key]?.contains(pt) == true }?.key
                                    val nearest = directHit ?: homeApps.minByOrNull { a ->
                                        val c = appBounds[a.key]?.center ?: Offset.Infinite
                                        (c - pt).getDistance()
                                    }?.takeIf { a ->
                                        val r = appBounds[a.key]
                                        r != null && (r.center - pt).getDistance() < maxOf(r.width, r.height) * 0.9f
                                    }?.key
                                    if (nearest != null && nearest != hoverKey) {
                                        hoverKey = nearest
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onReorderDragEnd = {
                                    val src = dragKey
                                    val dst = hoverKey
                                    dragKey = null
                                    hoverKey = null
                                    if (src != null && dst != null && src != dst) {
                                        vm.updateSettings { s ->
                                            val list = s.smartHomeKeys.toMutableList()
                                            val from = list.indexOf(src)
                                            val to = list.indexOf(dst)
                                            if (from >= 0 && to >= 0) {
                                                list.removeAt(from)
                                                list.add(to, src)
                                            }
                                            s.copy(smartHomeKeys = list)
                                        }
                                    }
                                },
                                onReorderDragCancel = {
                                    dragKey = null
                                    hoverKey = null
                                }
                            )
                        }
                    }
                    is SmartHomeTile.Folder -> {
                        SmartFolderIcon(
                            folder = tile.folder,
                            appMap = appMap,
                            settings = settings,
                            iconSize = size,
                            showLabel = label,
                            onTap = {
                                if (!reorderMode) onOpenFolder(tile.folder.id)
                            },
                            onLongPress = { rect ->
                                if (cfg.lockHome) vm.showToast("The home page is locked. Unlock it in Settings, Home.")
                                else onFolderMenu(tile.folder.id, rect)
                            }
                        )
                    }
                }
            }

            val draggedApp = dragKey?.let { appMap[it] }
            if (draggedApp != null) {
                val wDp = with(density) { dragStartRect.width.toDp() }.coerceAtLeast(dragIconSize)
                val hDp = with(density) { dragStartRect.height.toDp() }.coerceAtLeast(dragIconSize)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (dragFingerRoot.x - favOrigin.x - dragGrabOffset.x).roundToInt(),
                                (dragFingerRoot.y - favOrigin.y - dragGrabOffset.y).roundToInt()
                            )
                        }
                        .size(wDp, hDp)
                        .graphicsLayer {
                            scaleX = 1.14f
                            scaleY = 1.14f
                            alpha = 0.94f
                        }
                ) {
                    AppIconTile(
                        app = draggedApp,
                        settings = settings,
                        iconSize = dragIconSize,
                        showLabel = false
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (cfg.showSearchBar) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(tokens.glassSurface.copy(alpha = 0.6f))
                    .clickable { vm.setSearchOpen(true) }
                    .padding(start = 18.dp, end = 6.dp)
            ) {
                Icon(Icons.Rounded.Search, null, tint = tokens.textPrimary, modifier = Modifier.size(20.dp))
                Text(
                    "Search", color = tokens.textSecondary, fontSize = 15.sp,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp)
                )
                RoundIconButton(Icons.Rounded.Apps, tint = tokens.textPrimary, onClick = onOpenApps)
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun RoundIconButton(icon: ImageVector, size: Dp = 40.dp, tint: Color = Color.White, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(if (size <= 36.dp) 20.dp else 22.dp)) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SmartDrawerFolderTile(
    folder: HomeFolder,
    appMap: Map<String, AppEntry>,
    settings: LauncherSettings,
    iconSize: Dp,
    showLabel: Boolean,
    onClick: () -> Unit,
    onLongClick: (Rect) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val bounds = remember { BoundsHolder() }
    val folderApps = remember(folder.appKeys, appMap) { folder.appKeys.mapNotNull { appMap[it] } }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick(bounds.rect)
                }
            )
    ) {
        FolderIconImage(
            apps = folderApps,
            style = folder.style ?: settings.folderStyle,
            size = iconSize,
            shape = iconShapeToCompose(settings.iconShape)
        )
        if (showLabel) {
            Spacer(Modifier.height(5.dp))
            IconLabel(text = folder.name, settings = settings, modifier = Modifier.padding(horizontal = 2.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SmartDrawerFolderRow(
    folder: HomeFolder,
    appMap: Map<String, AppEntry>,
    settings: LauncherSettings,
    onClick: () -> Unit,
    onLongClick: (Rect) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val bounds = remember { BoundsHolder() }
    val folderApps = remember(folder.appKeys, appMap) { folder.appKeys.mapNotNull { appMap[it] } }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick(bounds.rect)
                }
            )
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        FolderIconImage(
            apps = folderApps,
            style = folder.style ?: settings.folderStyle,
            size = 44.dp * (settings.iconSizePercent / 100f),
            shape = iconShapeToCompose(settings.iconShape)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = folder.name,
            color = Color.White,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(shadow = LabelShadow),
            modifier = Modifier.weight(1f)
        )
        Text("${folderApps.size}", color = Color(0xCCFFFFFF), fontSize = 13.sp)
    }
}

/** One tab of the category bar. Hold it to edit the category. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryTab(
    icon: ImageVector,
    name: String,
    active: Boolean,
    vertical: Boolean,
    showName: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val haptics = LocalHapticFeedback.current
    val mod = modifier
        .clip(RoundedCornerShape(16.dp))
        .background(if (active) tokens.accent.copy(alpha = 0.9f) else Color.Transparent)
        .combinedClickable(
            onClick = onClick,
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onLongClick()
            }
        )
    val tabInk = if (active) Color.White else tokens.textPrimary
    if (vertical) {
        Box(contentAlignment = Alignment.Center, modifier = mod.size(46.dp)) {
            Icon(icon, name, tint = tabInk, modifier = Modifier.size(22.dp))
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = mod.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Icon(icon, null, tint = tabInk, modifier = Modifier.size(20.dp))
            if (active || showName) {
                Text(
                    name, color = tabInk, fontSize = 13.sp, maxLines = 1,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SmartAppRow(
    app: AppEntry,
    settings: LauncherSettings,
    vm: MainViewModel,
    iconSize: Dp = 44.dp * (settings.iconSizePercent / 100f)
) {
    val haptics = LocalHapticFeedback.current
    val bounds = remember { BoundsHolder() }
    val iconBounds = remember { BoundsHolder() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .combinedClickable(
                onClick = { vm.launchApp(app, if (iconBounds.rect.width > 4f) iconBounds.rect else bounds.rect) },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.showAppMenu(AppMenuRequest(app.key, bounds.rect))
                }
            )
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        AppIconImage(
            app,
            iconSize,
            iconShapeToCompose(settings.iconShape),
            modifier = Modifier
                .trackIconBounds(app.key)
                .onGloballyPositioned { if (it.isAttached) iconBounds.rect = it.boundsInRoot() }
        )
        Spacer(Modifier.width(16.dp))
        Text(
            app.displayName, color = Color.White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = TextStyle(shadow = LabelShadow), modifier = Modifier.weight(1f)
        )
        if (app.badgeCount > 0) {
            Text("${app.badgeCount}", color = Color(0xCCFFFFFF), fontSize = 13.sp)
        }
    }
}

@Composable
private fun SmartAppPage(vm: MainViewModel, settings: LauncherSettings, apps: List<AppEntry>, appMap: Map<String, AppEntry>) {
    val tokens = LocalOmniTokens.current
    val cfg = settings.smart
    val visible = remember(apps) { apps.filter { !it.isHidden } }
    val allCategories = remember(cfg.categories) { SmartOps.categories(cfg) }
    val validIds = remember(allCategories) { allCategories.map { it.id }.toSet() }
    val byCategory = remember(visible, cfg.appCategories, validIds) { visible.groupBy { SmartOps.categoryIdOf(it, cfg, validIds) } }
    // automatic categories show only when they hold apps, the user's own always
    val categories = remember(allCategories, byCategory) {
        allCategories.filter { byCategory[it.id]?.isNotEmpty() == true || !SmartOps.isBuiltIn(it.id) }
    }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = categories.firstOrNull { it.id == selectedId }
    val sort = selected?.sort ?: cfg.defaultSort
    val byColour = sort == SmartSort.COLOR
    val visibleKeys = remember(visible) { visible.map { it.key } }
    val hues by produceState(emptyMap<String, Float>(), visibleKeys, byColour) {
        if (byColour) value = withContext(Dispatchers.Default) { visible.associate { it.key to SmartOps.iconHue(it) } }
    }
    val inDrawerFolders = remember(cfg.drawerFolders) { cfg.drawerFolders.flatMap { it.appKeys }.toSet() }
    val folderList = if (selected == null) cfg.drawerFolders else emptyList()
    val shown = remember(visible, byCategory, selected, sort, hues, inDrawerFolders) {
        val base = if (selected == null) visible.filter { it.key !in inDrawerFolders } else byCategory[selected.id].orEmpty()
        SmartOps.sortApps(base, sort, hues, cfg.manualOrder)
    }
    val columns = settings.drawerColumns.coerceIn(3, 6)

    var editingId by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var pickingSort by remember { mutableStateOf(false) }
    var organizeMode by remember { mutableStateOf(false) }
    var creatingDrawerFolder by remember { mutableStateOf(false) }
    var openDrawerFolderId by remember { mutableStateOf<String?>(null) }
    var drawerFolderMenu by remember { mutableStateOf<Pair<String, Rect>?>(null) }
    var dragApp by remember { mutableStateOf<AppEntry?>(null) }
    var dragPos by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val tabBounds = remember { mutableStateMapOf<String, Rect>() }
    val newSinceMs = remember { System.currentTimeMillis() - 3L * 24 * 60 * 60 * 1000 }

    BackHandler(enabled = organizeMode) { organizeMode = false }

    @Composable
    fun Tabs(vertical: Boolean) {
        CategoryTab(
            icon = Icons.Rounded.Apps, name = "All", active = selected == null, vertical = vertical, showName = cfg.categoryNames,
            onClick = { selectedId = null },
            onLongClick = {
                selectedId = null
                pickingSort = true
            }
        )
        categories.forEach { category ->
            key(category.id) {
                val hovered = dragApp != null && tabBounds[category.id]?.contains(dragPos) == true
                CategoryTab(
                    icon = smartCategoryIcon(category), name = category.name,
                    active = category.id == selected?.id || hovered,
                    vertical = vertical, showName = cfg.categoryNames,
                    onClick = { selectedId = category.id },
                    onLongClick = { editingId = category.id },
                    modifier = Modifier.onGloballyPositioned { tabBounds[category.id] = it.boundsInRoot() }
                )
            }
        }
        CategoryTab(
            icon = Icons.Rounded.Add, name = "New", active = false, vertical = vertical, showName = false,
            onClick = { adding = true },
            onLongClick = { adding = true }
        )
    }

    @Composable
    fun SideBar() {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .padding(start = 8.dp, end = 8.dp, bottom = 12.dp)
                .navigationBarsPadding()
                .clip(RoundedCornerShape(22.dp))
                .background(tokens.glassSurface.copy(alpha = 0.72f))
                .verticalScroll(rememberScrollState())
                .padding(5.dp)
        ) { Tabs(vertical = true) }
    }

    @Composable
    fun AppGrid(modifier: Modifier) {
        BoxWithConstraints(modifier) {
            val gridW = maxWidth
            val drawerIconSize = computeGridIconSizeDp(
                widthDp = gridW.value,
                columns = columns,
                sideMarginDp = 10f,
                iconSizePercent = settings.iconSizePercent
            ).dp
            val rowIconSize = (gridW * 0.112f).coerceIn(36.dp, 54.dp) * (settings.iconSizePercent / 100f)
            if (cfg.appPageList) {
                LazyColumn(contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
                    items(folderList, key = { "smart_dfld_row_${it.id}" }) { folder ->
                        SmartDrawerFolderRow(
                            folder = folder,
                            appMap = appMap,
                            settings = settings,
                            onClick = { openDrawerFolderId = folder.id },
                            onLongClick = { rect -> drawerFolderMenu = folder.id to rect }
                        )
                    }
                    items(shown, key = { it.key }) { app -> SmartAppRow(app, settings, vm, iconSize = rowIconSize) }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(folderList, key = { "smart_dfld_tile_${it.id}" }) { folder ->
                        SmartDrawerFolderTile(
                            folder = folder,
                            appMap = appMap,
                            settings = settings,
                            iconSize = drawerIconSize,
                            showLabel = cfg.appPageLabels,
                            onClick = { openDrawerFolderId = folder.id },
                            onLongClick = { rect -> drawerFolderMenu = folder.id to rect }
                        )
                    }
                    items(shown, key = { it.key }) { app ->
                        var cellBounds by remember { mutableStateOf(Rect.Zero) }
                        val isNewApp = app.firstInstallTime > newSinceMs
                        Box(
                            modifier = Modifier
                                .onGloballyPositioned { cellBounds = it.boundsInRoot() }
                                .then(
                                    if (!organizeMode) Modifier
                                    else Modifier.pointerInput(app.key, shown) {
                                        detectDragGestures(
                                            onDragStart = { off ->
                                                dragApp = app
                                                dragPos = cellBounds.topLeft + off
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragPos += dragAmount
                                            },
                                            onDragEnd = {
                                                val dropped = dragApp
                                                val dropPt = dragPos
                                                dragApp = null
                                                if (dropped != null) {
                                                    val hitCat = tabBounds.entries.firstOrNull { (_, r) -> r.contains(dropPt) }?.key
                                                    if (hitCat != null) {
                                                        vm.updateSettings { s ->
                                                            SmartOps.update(s) { c ->
                                                                c.copy(appCategories = c.appCategories + (dropped.key to hitCat))
                                                            }
                                                        }
                                                    } else if (sort == SmartSort.MANUAL) {
                                                        val cur = shown.map { it.key }.toMutableList()
                                                        val idx = cur.indexOf(dropped.key)
                                                        if (idx > 0) {
                                                            cur.removeAt(idx)
                                                            cur.add(0, dropped.key)
                                                            vm.updateSettings { s ->
                                                                SmartOps.update(s) { c -> c.copy(manualOrder = cur) }
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                            onDragCancel = { dragApp = null }
                                        )
                                    }
                                )
                        ) {
                            AppIconButton(
                                app = app,
                                settings = settings,
                                iconSize = drawerIconSize,
                                showLabel = cfg.appPageLabels,
                                onClick = { vm.launchApp(app) },
                                onClickWithBounds = { rect ->
                                    if (organizeMode && sort == SmartSort.MANUAL) {
                                        val cur = shown.map { it.key }.toMutableList()
                                        val idx = cur.indexOf(app.key)
                                        if (idx > 0) {
                                            val tmp = cur[idx - 1]
                                            cur[idx - 1] = cur[idx]
                                            cur[idx] = tmp
                                            vm.updateSettings { s -> SmartOps.update(s) { c -> c.copy(manualOrder = cur) } }
                                        }
                                    } else {
                                        vm.launchApp(app, rect)
                                    }
                                },
                                onLongClick = { vm.showAppMenu(AppMenuRequest(app.key, it)) }
                            )
                            if (isNewApp) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 6.dp, top = 2.dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(tokens.accent)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 10.dp, top = 14.dp, bottom = 6.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        selected?.name ?: "All apps", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(shadow = LabelShadow)
                    )
                    val subtitle = if (selected == null && folderList.isNotEmpty()) {
                        "${folderList.size} folders  •  ${shown.size} apps  •  by ${sort.title.lowercase()}"
                    } else {
                        "${shown.size} apps  •  by ${sort.title.lowercase()}"
                    }
                    Text(subtitle, color = Color(0xCCFFFFFF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                RoundIconButton(Icons.Rounded.CreateNewFolder, size = 36.dp) { creatingDrawerFolder = true }
                RoundIconButton(Icons.Rounded.SwapVert, size = 36.dp) { pickingSort = true }
                if (selected != null) RoundIconButton(Icons.Rounded.Edit, size = 36.dp) { editingId = selected.id }
                Text(
                    text = if (organizeMode) "Done" else "Organize",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (organizeMode) tokens.accent else Color(0x28FFFFFF))
                        .clickable { organizeMode = !organizeMode }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
                Spacer(Modifier.width(4.dp))
                RoundIconButton(Icons.Rounded.Search, size = 36.dp) { vm.setSearchOpen(true) }
                Spacer(Modifier.width(4.dp))
                RoundIconButton(Icons.Rounded.Settings, size = 36.dp) { vm.setSettingsOpen(true) }
            }
            if (shown.isEmpty() && folderList.isEmpty() && selected != null) {
                Text(
                    "No apps here yet. Tap the pencil and choose the apps.",
                    color = Color(0xCCFFFFFF), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp)
                )
            }
            if (settings.smartCategoryBarBottom) {
                AppGrid(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(tokens.glassSurface.copy(alpha = 0.72f))
                        .horizontalScroll(rememberScrollState())
                        .padding(6.dp)
                ) { Tabs(vertical = false) }
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    if (!cfg.categoryBarRight) SideBar()
                    AppGrid(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    if (cfg.categoryBarRight) SideBar()
                }
            }
        }

        val menuPair = drawerFolderMenu
        val menuFolder = menuPair?.let { pair -> cfg.drawerFolders.firstOrNull { it.id == pair.first } }
        if (menuPair != null && menuFolder != null) {
            val idx = cfg.drawerFolders.indexOfFirst { it.id == menuFolder.id }
            SmartFolderMenu(
                settings = settings,
                appMap = appMap,
                folder = menuFolder,
                anchor = menuPair.second,
                isHomeFolder = false,
                canMoveEarlier = idx > 0,
                canMoveLater = idx >= 0 && idx < cfg.drawerFolders.lastIndex,
                onOpen = { openDrawerFolderId = menuFolder.id },
                onRename = { nextName ->
                    vm.updateSettings { s ->
                        SmartOps.update(s) { c ->
                            c.copy(drawerFolders = c.drawerFolders.map { if (it.id == menuFolder.id) it.copy(name = nextName) else it })
                        }
                    }
                },
                onUpdateApps = { nextName, keys ->
                    vm.updateSettings { s ->
                        SmartOps.update(s) { c ->
                            c.copy(drawerFolders = smartSaveFolder(c.drawerFolders, menuFolder.id, nextName, keys, exclusive = true))
                        }
                    }
                },
                onChangeStyle = { style ->
                    vm.updateSettings { s ->
                        SmartOps.update(s) { c ->
                            c.copy(drawerFolders = c.drawerFolders.map { if (it.id == menuFolder.id) it.copy(style = style) else it })
                        }
                    }
                },
                onMove = { delta ->
                    vm.updateSettings { s ->
                        SmartOps.update(s) { c -> c.copy(drawerFolders = smartMoveFolder(c.drawerFolders, menuFolder.id, delta)) }
                    }
                },
                onDelete = {
                    vm.updateSettings { s ->
                        SmartOps.update(s) { c -> c.copy(drawerFolders = c.drawerFolders.filterNot { it.id == menuFolder.id }) }
                    }
                },
                onDismiss = { drawerFolderMenu = null }
            )
        }

        val openFolder = openDrawerFolderId?.let { id -> cfg.drawerFolders.firstOrNull { it.id == id } }
        if (openFolder != null) {
            SmartFolderPopup(
                vm = vm,
                settings = settings,
                appMap = appMap,
                folder = openFolder,
                isHomeFolder = false,
                onUpdateFolder = { updated ->
                    vm.updateSettings { s ->
                        SmartOps.update(s) { c ->
                            c.copy(
                                drawerFolders = smartSaveFolder(
                                    c.drawerFolders.map { if (it.id == updated.id) updated else it },
                                    updated.id,
                                    updated.name,
                                    updated.appKeys,
                                    exclusive = true
                                )
                            )
                        }
                    }
                },
                onDeleteFolder = {
                    vm.updateSettings { s ->
                        SmartOps.update(s) { c -> c.copy(drawerFolders = c.drawerFolders.filterNot { it.id == openFolder.id }) }
                    }
                },
                onDismiss = { openDrawerFolderId = null }
            )
        }
    }

    val editId = editingId
    if (editId != null) SmartCategoryDialog(vm, settings, apps, editId) { editingId = null }
    if (adding) SmartCategoryDialog(vm, settings, apps, null) { adding = false }
    if (creatingDrawerFolder) {
        val sortedVisible = remember(visible) { visible.sortedBy { it.displayName.lowercase() } }
        MultiAppPickerDialog(
            title = "New app folder",
            apps = sortedVisible,
            initial = emptyList(),
            settings = settings,
            initialName = "Folder",
            onDismiss = { creatingDrawerFolder = false },
            onDone = { name, keys ->
                creatingDrawerFolder = false
                if (keys.isNotEmpty()) {
                    vm.updateSettings { s ->
                        SmartOps.update(s) { c ->
                            c.copy(drawerFolders = smartSaveFolder(c.drawerFolders, null, name, keys, exclusive = true))
                        }
                    }
                    selectedId = null
                    vm.showToast("Folder created")
                }
            }
        )
    }
    if (pickingSort) {
        SmartChoiceDialog(
            title = if (selected == null) "Sort all apps by" else "Sort ${selected.name} by",
            options = SmartSort.entries.toList(),
            selected = sort,
            label = { it.title },
            onDismiss = { pickingSort = false },
            onPick = { picked ->
                vm.updateSettings { s ->
                    SmartOps.update(s) { c ->
                        if (selected == null) c.copy(defaultSort = picked)
                        else SmartOps.saveCategory(c, selected.copy(sort = picked))
                    }
                }
                pickingSort = false
            }
        )
    }
}

@Composable
private fun SmartWidgetPage(vm: MainViewModel, settings: LauncherSettings) {
    val tokens = LocalOmniTokens.current
    val pageCount = settings.smart.widgetPageCount.coerceIn(1, 4)
    val validIds = remember(settings.smartWidgetIds, settings.widgets) {
        val known = settings.widgets.map { it.id }.toSet()
        settings.smartWidgetIds.filter { it in known }
    }
    if (pageCount <= 1) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Text(
                "Widgets",
                color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                style = TextStyle(shadow = LabelShadow),
                modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 12.dp)
            )
            WidgetColumn(validIds, settings, vm, Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            AddWidgetButton("Add widget", Modifier.align(Alignment.CenterHorizontally)) { vm.openWidgetPicker(false) }
            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
        return
    }

    val slices = remember(validIds, pageCount) {
        val perPage = maxOf(1, (validIds.size + pageCount - 1) / pageCount)
        List(pageCount) { p ->
            val from = p * perPage
            if (from >= validIds.size) emptyList()
            else validIds.subList(from, minOf(validIds.size, from + perPage))
        }
    }
    key(pageCount) {
        val widgetPagerState = rememberPagerState(initialPage = 0, pageCount = { pageCount })
        val scope = rememberCoroutineScope()
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 16.dp, top = 14.dp, bottom = 10.dp)
            ) {
                Text(
                    "Widgets",
                    color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                    style = TextStyle(shadow = LabelShadow),
                    modifier = Modifier.weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(pageCount) { idx ->
                        val active = widgetPagerState.currentPage == idx
                        Text(
                            text = "${idx + 1}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) tokens.accent.copy(alpha = 0.9f) else Color(0x28FFFFFF))
                                .clickable { scope.launch { widgetPagerState.animateScrollToPage(idx) } }
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            HorizontalPager(
                state = widgetPagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                val pageIds = slices.getOrElse(page) { emptyList() }
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                ) {
                    if (pageIds.isEmpty()) {
                        Text(
                            text = "Widget page ${page + 1} is empty",
                            color = Color(0xB3FFFFFF),
                            fontSize = 14.sp,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(vertical = 28.dp)
                        )
                    } else {
                        WidgetColumn(pageIds, settings, vm, Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(16.dp))
                    AddWidgetButton("Add widget", Modifier.align(Alignment.CenterHorizontally)) { vm.openWidgetPicker(false) }
                    Spacer(Modifier.height(24.dp))
                    Spacer(Modifier.navigationBarsPadding())
                }
            }
        }
    }
}


@Composable
private fun SmartSearchPage(
    vm: MainViewModel,
    settings: LauncherSettings,
    apps: List<AppEntry>
) {
    val tokens = LocalOmniTokens.current
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val visible = remember(apps) { apps.filter { !it.isHidden } }
    val math = remember(q) { if (q.isEmpty()) null else SmartMathEvaluator.evaluate(q) }
    val pageHits = remember(q) { matchLauncherPages(q) }
    val matches = remember(visible, q) {
        if (q.isEmpty()) visible.sortedByDescending { it.usageScore }.take(12)
        else visible.filter { it.displayName.contains(q, ignoreCase = true) }
            .sortedWith(compareBy<AppEntry> { !it.displayName.startsWith(q, true) }.thenBy { it.displayName.lowercase() })
            .take(16)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val searchIconSize = computeGridIconSizeDp(
            widthDp = w.value - 32f,
            columns = 4,
            sideMarginDp = 4f,
            iconSizePercent = settings.iconSizePercent
        ).dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(CircleShape)
                .background(tokens.glassSurface.copy(alpha = 0.65f))
                .padding(horizontal = 16.dp)
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = tokens.textPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Search apps, calc or web", color = tokens.textSecondary, fontSize = 15.sp)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = tokens.textPrimary, fontSize = 15.sp),
                    cursorBrush = SolidColor(tokens.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = tokens.textPrimary,
                    modifier = Modifier.size(18.dp).clickable { query = "" }
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        if (math != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.accent.copy(alpha = 0.22f))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Calculate, contentDescription = null, tint = tokens.accent)
                Spacer(Modifier.width(10.dp))
                Text("${math.expression} = ${math.result}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
        }
        if (pageHits.isNotEmpty()) {
            pageHits.forEach { hit ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(tokens.glassSurface.copy(alpha = 0.72f))
                        .clickable { executeLauncherPageHit(hit.kind, vm) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(hit.icon, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(hit.title, color = tokens.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(hit.subtitle, color = tokens.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(matches, key = { it.key }) { app ->
                AppIconButton(
                    app = app,
                    settings = settings,
                    iconSize = searchIconSize,
                    showLabel = true,
                    onClick = { vm.launchApp(app) },
                    onClickWithBounds = { rect -> vm.launchApp(app, rect) },
                    onLongClick = { vm.showAppMenu(AppMenuRequest(app.key, it)) }
                )
            }
        }
        if (q.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x22FFFFFF))
                    .clickable { vm.webSearch(q) }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = tokens.accent)
                Spacer(Modifier.width(8.dp))
                Text("Search ${settings.searchEngine.title} for \"$q\"", color = Color.White, fontSize = 13.sp)
            }
        }
        }
    }
}