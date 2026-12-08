package com.omnihome.launcher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import com.omnihome.launcher.ui.components.LabelShadow
import com.omnihome.launcher.ui.components.homeGestures
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.widgets.weatherIcon
import kotlinx.coroutines.launch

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
 * Smart Launcher style: a calm home page with clock and a few icons at the bottom,
 * the app page sorted into categories on the right, widgets on the left.
 */
@Composable
fun SmartHome(vm: MainViewModel, settings: LauncherSettings, appMap: Map<String, AppEntry>, apps: List<AppEntry>) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    val drawerOpen by vm.isDrawerOpen.collectAsState()

    LaunchedEffect(Unit) { vm.homeEvents.collect { pagerState.animateScrollToPage(1) } }
    // "app drawer" in this style is the app page
    LaunchedEffect(drawerOpen) {
        if (drawerOpen) {
            vm.setDrawerOpen(false)
            pagerState.animateScrollToPage(2)
        }
    }
    BackHandler(enabled = pagerState.currentPage != 1) { scope.launch { pagerState.animateScrollToPage(1) } }

    HorizontalPager(state = pagerState, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { page ->
        when (page) {
            0 -> SmartWidgetPage(vm, settings)
            1 -> SmartHomePage(vm, settings, appMap) { scope.launch { pagerState.animateScrollToPage(2) } }
            else -> SmartAppPage(vm, settings, apps)
        }
    }
}

@Composable
private fun SmartHomePage(vm: MainViewModel, settings: LauncherSettings, appMap: Map<String, AppEntry>, onOpenApps: () -> Unit) {
    val t by vm.telemetry.collectAsState()
    val media by vm.mediaState.collectAsState()
    val tokens = LocalOmniTokens.current
    val shadow = TextStyle(shadow = LabelShadow)
    val plain = remember { MutableInteractionSource() }
    val homeApps = remember(settings.smartHomeKeys, appMap) { settings.smartHomeKeys.mapNotNull { appMap[it] } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .homeGestures(vm, settings.gestures, onLongPress = { vm.setHomeMenuOpen(true) })
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(40.dp))
        Column(Modifier.clickable(interactionSource = plain, indication = null) { vm.openClockApp() }) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(t.timeText, color = Color.White, fontSize = 72.sp, lineHeight = 76.sp, fontWeight = FontWeight.Light, style = shadow)
                if (t.amPm.isNotBlank()) {
                    Text(t.amPm, color = Color.White, fontSize = 18.sp, style = shadow, modifier = Modifier.padding(start = 6.dp, bottom = 14.dp))
                }
            }
            Text(
                "${t.dayOfWeek}, ${t.dayOfMonth} ${t.monthName}",
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium, style = shadow
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable(interactionSource = plain, indication = null) {
                if (t.weatherLoaded) vm.telemetryProvider.refreshWeatherAsync(force = true) else vm.requestPermission("location")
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
        if (t.calendarPermission && t.nextCalendarEvent.isNotBlank() && t.nextCalendarEvent != "No upcoming events") {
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
        if (media.hasSession) {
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
        homeApps.chunked(4).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 9.dp)
            ) {
                row.forEach { app ->
                    key(app.key) {
                        AppIconButton(
                            app = app,
                            settings = settings,
                            iconSize = 58.dp * (settings.iconSizePercent / 100f),
                            showLabel = false,
                            onClick = { vm.launchApp(app) },
                            onLongClick = { vm.showAppMenu(AppMenuRequest(app.key, it)) }
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.size(58.dp * (settings.iconSizePercent / 100f))) }
            }
        }
        Spacer(Modifier.height(14.dp))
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
            Text("Search", color = Color(0xD9FFFFFF), fontSize = 15.sp, modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp))
            RoundIconButton(Icons.Rounded.Apps, onClick = onOpenApps)
        }
        Spacer(Modifier.height(14.dp))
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

@Composable
private fun SmartAppPage(vm: MainViewModel, settings: LauncherSettings, apps: List<AppEntry>) {
    val tokens = LocalOmniTokens.current
    val visible = remember(apps) { apps.filter { !it.isHidden } }
    val categories = remember(visible) { AppCategory.entries.filter { c -> visible.any { it.category == c } } }
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = categories.firstOrNull { it.name == selectedName }
    val shown = remember(visible, selected) {
        if (selected == null) visible else visible.filter { it.category == selected }
    }
    val columns = settings.drawerColumns.coerceIn(3, 6)

    @Composable
    fun CategoryButton(category: AppCategory?, vertical: Boolean) {
        val active = category == selected
        val mod = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) tokens.accent.copy(alpha = 0.9f) else Color.Transparent)
            .clickable { selectedName = category?.name }
        if (vertical) {
            Box(contentAlignment = Alignment.Center, modifier = mod.size(46.dp)) {
                Icon(categoryIcon(category), category?.title ?: "All", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = mod.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Icon(categoryIcon(category), null, tint = Color.White, modifier = Modifier.size(20.dp))
                if (active) {
                    Text(category?.title ?: "All", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }

    @Composable
    fun AppGrid(modifier: Modifier) {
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
                    showLabel = true,
                    onClick = { vm.launchApp(app) },
                    onLongClick = { vm.showAppMenu(AppMenuRequest(app.key, it)) }
                )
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
                Text(selected?.title ?: "All apps", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, style = TextStyle(shadow = LabelShadow))
                Text("${shown.size} apps", color = Color(0xCCFFFFFF), fontSize = 12.sp)
            }
            RoundIconButton(Icons.Rounded.Search) { vm.setSearchOpen(true) }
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
            ) {
                CategoryButton(null, vertical = false)
                categories.forEach { CategoryButton(it, vertical = false) }
            }
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .padding(start = 8.dp, bottom = 12.dp)
                        .navigationBarsPadding()
                        .clip(RoundedCornerShape(22.dp))
                        .background(tokens.glassSurface.copy(alpha = 0.72f))
                        .verticalScroll(rememberScrollState())
                        .padding(5.dp)
                ) {
                    CategoryButton(null, vertical = true)
                    categories.forEach { CategoryButton(it, vertical = true) }
                }
                AppGrid(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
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
