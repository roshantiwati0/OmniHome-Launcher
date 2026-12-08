package com.omnihome.launcher.ui.home

import android.app.AlarmManager
import android.content.Context
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.AppMenuRequest
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.AppCategory
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.components.AppIconButton
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.BoundsHolder
import com.omnihome.launcher.ui.components.LabelShadow
import com.omnihome.launcher.ui.components.homeGestures
import com.omnihome.launcher.ui.home.smart.SmartCategory
import com.omnihome.launcher.ui.home.smart.SmartCategoryDialog
import com.omnihome.launcher.ui.home.smart.SmartChoiceDialog
import com.omnihome.launcher.ui.home.smart.SmartClockStyle
import com.omnihome.launcher.ui.home.smart.SmartFavourites
import com.omnihome.launcher.ui.home.smart.SmartFeedPage
import com.omnihome.launcher.ui.home.smart.SmartHomeIconMenu
import com.omnihome.launcher.ui.home.smart.SmartIcon
import com.omnihome.launcher.ui.home.smart.SmartOps
import com.omnihome.launcher.ui.home.smart.SmartPage
import com.omnihome.launcher.ui.home.smart.SmartPopupWidgetOverlay
import com.omnihome.launcher.ui.home.smart.SmartSort
import com.omnihome.launcher.ui.home.smart.SmartWeatherPanel
import com.omnihome.launcher.ui.home.smart.smartCategoryIcon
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

    LaunchedEffect(Unit) {
        vm.homeEvents.collect {
            weatherOpen = false
            iconMenu = null
            popup = null
            pagerState.animateScrollToPage(homeIndex)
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

    Box(Modifier.fillMaxSize()) {
        HorizontalPager(state = pagerState, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { page ->
            when (pages[page]) {
                SmartPage.WIDGETS -> SmartWidgetPage(vm, settings)
                SmartPage.HOME -> SmartHomePage(
                    vm = vm,
                    settings = settings,
                    appMap = appMap,
                    onOpenApps = { scope.launch { pagerState.animateScrollToPage(appsIndex) } },
                    onOpenWeather = { weatherOpen = true },
                    onIconMenu = { iconMenu = it },
                    onPopup = { id, title -> popup = id to title }
                )
                SmartPage.APPS -> SmartAppPage(vm, settings, apps)
                SmartPage.FEED -> SmartFeedPage(vm, settings)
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
            SmartHomeIconMenu(vm, settings, appMap, menu.appKey, menu.anchor) { iconMenu = null }
        }
    }
}

@Composable
private fun SmartHomePage(
    vm: MainViewModel,
    settings: LauncherSettings,
    appMap: Map<String, AppEntry>,
    onOpenApps: () -> Unit,
    onOpenWeather: () -> Unit,
    onIconMenu: (AppMenuRequest) -> Unit,
    onPopup: (String, String) -> Unit
) {
    val t by vm.telemetry.collectAsState()
    val media by vm.mediaState.collectAsState()
    val context = LocalContext.current
    val tokens = LocalOmniTokens.current
    val cfg = settings.smart
    val shadow = TextStyle(shadow = LabelShadow)
    val plain = remember { MutableInteractionSource() }
    val homeApps = remember(settings.smartHomeKeys, appMap) { settings.smartHomeKeys.mapNotNull { appMap[it] } }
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
                Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                ) {
                    Text(media.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (media.artist.isNotBlank()) Text(media.artist, color = Color(0xCCFFFFFF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                RoundIconButton(if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow) { OmniNotificationListenerService.togglePlayPause() }
                RoundIconButton(Icons.Rounded.SkipNext) { OmniNotificationListenerService.skipNext() }
            }
        }

        Spacer(Modifier.weight(1f))

        if (homeApps.isEmpty()) {
            Text(
                "Open the app page, hold an app and choose Add to Home",
                color = Color(0xCCFFFFFF), fontSize = 13.sp, style = shadow,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 16.dp)
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val available = maxWidth
            SmartFavourites(homeApps, cfg, settings, available) { app, size, label ->
                val doubleKey = cfg.doubleTap[app.key]?.takeIf { it in appMap }
                val popupId = cfg.popupWidgets[app.key]?.takeIf { id -> settings.widgets.any { it.id == id } }
                val onDouble: (() -> Unit)? = if (doubleKey != null) {
                    { vm.launchKey(doubleKey) }
                } else null
                SmartIcon(
                    app = app,
                    settings = settings,
                    iconSize = size,
                    showLabel = label,
                    onTap = { vm.launchApp(app) },
                    onDoubleTap = onDouble,
                    onSwipeUp = {
                        when {
                            popupId != null -> onPopup(popupId, app.displayName)
                            app.swipeUpKey != null -> vm.handleIconSwipeUp(app)
                            else -> vm.executeGesture(settings.gestures.swipeUp)
                        }
                    },
                    onLongPress = { rect ->
                        if (cfg.lockHome) vm.showToast("The home page is locked. Unlock it in Settings, Home.")
                        else onIconMenu(AppMenuRequest(app.key, rect))
                    }
                )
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
                Icon(Icons.Rounded.Search, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Text(
                    "Search", color = Color(0xD9FFFFFF), fontSize = 15.sp,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp)
                )
                RoundIconButton(Icons.Rounded.Apps, onClick = onOpenApps)
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun RoundIconButton(icon: ImageVector, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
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
    onLongClick: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    val haptics = LocalHapticFeedback.current
    val mod = Modifier
        .clip(RoundedCornerShape(16.dp))
        .background(if (active) tokens.accent.copy(alpha = 0.9f) else Color.Transparent)
        .combinedClickable(
            onClick = onClick,
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onLongClick()
            }
        )
    if (vertical) {
        Box(contentAlignment = Alignment.Center, modifier = mod.size(46.dp)) {
            Icon(icon, name, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = mod.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
            if (active || showName) {
                Text(
                    name, color = Color.White, fontSize = 13.sp, maxLines = 1,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SmartAppRow(app: AppEntry, settings: LauncherSettings, vm: MainViewModel) {
    val haptics = LocalHapticFeedback.current
    val bounds = remember { BoundsHolder() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .combinedClickable(
                onClick = { vm.launchApp(app) },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.showAppMenu(AppMenuRequest(app.key, bounds.rect))
                }
            )
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        AppIconImage(app, 44.dp * (settings.iconSizePercent / 100f), iconShapeToCompose(settings.iconShape))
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
private fun SmartAppPage(vm: MainViewModel, settings: LauncherSettings, apps: List<AppEntry>) {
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
    val shown = remember(visible, byCategory, selected, sort, hues) {
        SmartOps.sortApps(if (selected == null) visible else byCategory[selected.id].orEmpty(), sort, hues)
    }
    val columns = settings.drawerColumns.coerceIn(3, 6)

    var editingId by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var pickingSort by remember { mutableStateOf(false) }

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
                CategoryTab(
                    icon = smartCategoryIcon(category), name = category.name, active = category.id == selected?.id,
                    vertical = vertical, showName = cfg.categoryNames,
                    onClick = { selectedId = category.id },
                    onLongClick = { editingId = category.id }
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
        if (cfg.appPageList) {
            LazyColumn(contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp), modifier = modifier) {
                items(shown, key = { it.key }) { app -> SmartAppRow(app, settings, vm) }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = modifier
            ) {
                items(shown, key = { it.key }) { app ->
                    AppIconButton(
                        app = app,
                        settings = settings,
                        iconSize = 54.dp * (settings.iconSizePercent / 100f),
                        showLabel = cfg.appPageLabels,
                        onClick = { vm.launchApp(app) },
                        onLongClick = { vm.showAppMenu(AppMenuRequest(app.key, it)) }
                    )
                }
            }
        }
    }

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
                Text("${shown.size} apps  •  by ${sort.title.lowercase()}", color = Color(0xCCFFFFFF), fontSize = 12.sp)
            }
            RoundIconButton(Icons.Rounded.SwapVert) { pickingSort = true }
            if (selected != null) RoundIconButton(Icons.Rounded.Edit) { editingId = selected.id }
            RoundIconButton(Icons.Rounded.Search) { vm.setSearchOpen(true) }
        }
        if (shown.isEmpty() && selected != null) {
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

    val editId = editingId
    if (editId != null) SmartCategoryDialog(vm, settings, apps, editId) { editingId = null }
    if (adding) SmartCategoryDialog(vm, settings, apps, null) { adding = false }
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
        WidgetColumn(settings.smartWidgetIds, settings, vm, Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
        AddWidgetButton("Add widget", Modifier.align(Alignment.CenterHorizontally)) { vm.openWidgetPicker(false) }
        Spacer(Modifier.height(24.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}
