package com.omnihome.launcher.ui.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.telephony.TelephonyManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.components.LabelShadow
import com.omnihome.launcher.ui.home.ios.IosAppLibrary
import com.omnihome.launcher.ui.home.ios.IosCustomizeSheet
import com.omnihome.launcher.ui.home.ios.IosEditBar
import com.omnihome.launcher.ui.home.ios.IosItemMenu
import com.omnihome.launcher.ui.home.ios.IosNotificationCenter
import com.omnihome.launcher.ui.home.ios.IosPageManager
import com.omnihome.launcher.ui.home.ios.IosRuntime
import com.omnihome.launcher.ui.home.ios.IosStackPicker
import com.omnihome.launcher.ui.home.ios.IosTodayView
import com.omnihome.launcher.ui.home.ios.IosWallpaperSheet
import com.omnihome.launcher.ui.home.ios.addWidgetToStack
import com.omnihome.launcher.ui.home.ios.orphanStackKeys
import com.omnihome.launcher.ui.home.ios.pruneStacks
import com.omnihome.launcher.ui.home.ios.stackMembers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * iPhone style: pages of apps and widgets, a frosted dock, Today view on the far left,
 * App Library on the far right, Spotlight on swipe down and jiggle mode on long press.
 */
@Composable
fun IosHome(vm: MainViewModel, baseSettings: LauncherSettings, appMap: Map<String, AppEntry>, apps: List<AppEntry>) {
    val options = baseSettings.iosOptions
    // the pager counts its pages from the Today view, so it starts again when that page comes or goes
    key(options.showTodayView, options.showAppLibrary) {
        IosHomeContent(vm, baseSettings, appMap, apps)
    }
}

@Composable
private fun IosHomeContent(vm: MainViewModel, baseSettings: LauncherSettings, appMap: Map<String, AppEntry>, apps: List<AppEntry>) {
    val options = baseSettings.iosOptions
    val largeIcons = options.iconSize == IosIconSize.LARGE
    // this style always uses the iPhone icon shape and folder look
    val settings = remember(baseSettings) {
        val factor = when (options.iconSize) {
            IosIconSize.SMALL -> 0.86f
            IosIconSize.STANDARD -> 1f
            IosIconSize.LARGE -> 1.2f
        }
        baseSettings.copy(
            iconShape = IconShape.SQUIRCLE,
            folderStyle = FolderStyle.IOS_BLUR,
            showAppLabels = !(options.hideLabels || largeIcons),
            iconSizePercent = (baseSettings.iconSizePercent * factor).toInt()
        )
    }
    val layout = settings.ios
    val hiddenPages = remember(baseSettings.look.hiddenHomePages, layout.pageCount) {
        baseSettings.look.hiddenHomePages.filter { it in 0 until layout.pageCount }.toSet()
    }
    val firstVisiblePage = remember(hiddenPages, layout.pageCount) {
        (0 until layout.pageCount).firstOrNull { it !in hiddenPages } ?: 0
    }
    val leading = if (options.showTodayView) 1 else 0
    val trailing = if (options.showAppLibrary) 1 else 0
    val ui = remember { DesktopUiState() }
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = leading + firstVisiblePage, pageCount = { layout.pageCount + leading + trailing })
    val drawerOpen by vm.isDrawerOpen.collectAsState()
    var customizing by remember { mutableStateOf(false) }
    var editingPages by remember { mutableStateOf(false) }
    var stackTarget by remember { mutableStateOf<String?>(null) }
    val stackIndex = remember { mutableStateMapOf<String, Int>() }

    // a stacked widget shows one of its members: the grid item keeps its place, only what it points at changes
    val shownLayout = if (options.widgetStacks.isEmpty()) layout else layout.copy(
        items = layout.items.map { item ->
            if (item.type != GridItemType.WIDGET || !options.widgetStacks.containsKey(item.ref)) item
            else {
                val members = stackMembers(settings, item.ref)
                if (members.isEmpty()) item
                else item.copy(ref = members[(stackIndex[item.ref] ?: 0).mod(members.size)])
            }
        }
    )
    val nextInStack: (String) -> Unit = { frontId -> stackIndex[frontId] = (stackIndex[frontId] ?: 0) + 1 }
    val prevInStack: (String) -> Unit = { frontId -> stackIndex[frontId] = (stackIndex[frontId] ?: 0) - 1 }

    // Smart Rotate: every stack moves on by itself
    LaunchedEffect(options.stackSmartRotate, options.widgetStacks.keys, ui.editMode) {
        if (!options.stackSmartRotate || options.widgetStacks.isEmpty() || ui.editMode) return@LaunchedEffect
        while (true) {
            delay(25_000L)
            options.widgetStacks.keys.forEach { nextInStack(it) }
        }
    }
    // a stack whose front widget was removed takes its hidden widgets with it
    LaunchedEffect(options.widgetStacks, layout.items) {
        if (orphanStackKeys(baseSettings).isNotEmpty()) vm.updateSettings { pruneStacks(it) }
    }

    LaunchedEffect(Unit) {
        vm.homeEvents.collect {
            ui.editMode = false
            ui.itemMenu = null
            ui.resizeId = null
            customizing = false
            editingPages = false
            IosRuntime.notificationCenterOpen = false
            IosRuntime.wallpaperPickerOpen = false
            pagerState.animateScrollToPage(leading + firstVisiblePage)
        }
    }
    LaunchedEffect(Unit) {
        vm.editHomeEvents.collect {
            val desk = pagerState.currentPage - leading
            if (desk !in 0 until layout.pageCount) {
                pagerState.animateScrollToPage(leading + firstVisiblePage)
            }
            ui.editMode = true
        }
    }
    LaunchedEffect(hiddenPages, ui.editMode) {
        if (!ui.editMode) {
            val desk = pagerState.currentPage - leading
            if (desk in 0 until layout.pageCount && desk in hiddenPages && firstVisiblePage != desk) {
                pagerState.animateScrollToPage(leading + firstVisiblePage)
            }
        }
    }
    // "app drawer" in this style is the App Library page; without it, search opens
    LaunchedEffect(drawerOpen) {
        if (drawerOpen) {
            vm.setDrawerOpen(false)
            if (trailing == 1) pagerState.animateScrollToPage(layout.pageCount + leading) else vm.setSearchOpen(true)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            IosRuntime.notificationCenterOpen = false
            IosRuntime.wallpaperPickerOpen = false
        }
    }
    BackHandler(enabled = !ui.editMode && pagerState.currentPage != leading + firstVisiblePage) {
        scope.launch { pagerState.animateScrollToPage(leading + firstVisiblePage) }
    }
    BackHandler(enabled = ui.editMode) { ui.editMode = false }
    BackHandler(enabled = ui.resizeId != null) { ui.resizeId = null }
    BackHandler(enabled = ui.itemMenu != null) { ui.itemMenu = null }

    Box(Modifier.fillMaxSize()) {
        DesktopHost(
            mode = HomeMode.IOS,
            layout = shownLayout,
            settings = settings,
            appMap = appMap,
            vm = vm,
            ui = ui,
            pagerState = pagerState,
            leadingPages = leading,
            trailingPages = trailing,
            iosStyle = true,
            topReserve = if (options.iosStatusBar) 32.dp else 0.dp,
            onEmptyLongPress = { vm.setHomeMenuOpen(true) },
            onSwipeUp = { hit ->
                // a swipe up on a stack turns it to its next widget
                val real = hit?.let { h -> layout.items.firstOrNull { it.id == h.id } }
                if (real != null && real.type == GridItemType.WIDGET && stackMembers(settings, real.ref).size > 1) {
                    nextInStack(real.ref)
                } else {
                    vm.executeGesture(settings.gestures.swipeUp, "swipeUp")
                }
            },
            onItemSwipeDown = { item, _ ->
                val real = layout.items.firstOrNull { it.id == item.id }
                if (real != null && real.type == GridItemType.WIDGET && stackMembers(settings, real.ref).size > 1) {
                    prevInStack(real.ref)
                    true
                } else false
            },
            onSwipeDown = { x, y ->
                when {
                    y < 0.14f && x > 0.6f -> vm.setControlCenterOpen(true)
                    y < 0.14f -> {
                        if (options.notificationCenterEnabled) {
                            IosRuntime.notificationCenterOpen = true
                        } else {
                            vm.executeGesture(GestureAction.NOTIFICATION_SHADE)
                        }
                    }
                    else -> vm.setSearchOpen(true)
                }
            },
            indicator = { current, count ->
                when {
                    ui.editMode -> Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x40FFFFFF))
                            .clickable { editingPages = true }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        if (count > 1) PageDots(current, count)
                        else Text("Edit pages", color = Color.White, fontSize = 12.sp)
                    }
                    pagerState.isScrollInProgress || !options.showSearchPill -> {
                        if (!options.hidePageDots) PageDots(current, count)
                    }
                    else -> BoxWithConstraints(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val w = maxWidth
                        val pillH = (w * 0.076f).coerceIn(26.dp, 38.dp)
                        val pillMinW = (w * 0.22f).coerceIn(76.dp, 120.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .height(pillH)
                                .widthIn(min = pillMinW)
                                .clip(CircleShape)
                                .background(Color(0x40FFFFFF))
                                .clickable { vm.setSearchOpen(true) }
                                .padding(horizontal = (w * 0.028f).coerceIn(10.dp, 16.dp))
                        ) {
                            Icon(Icons.Rounded.Search, null, tint = Color.White, modifier = Modifier.size((pillH * 0.42f).coerceIn(11.dp, 16.dp)))
                            Spacer(Modifier.width(4.dp))
                            Text("Search", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            },
            extraPage = { page ->
                if (leading == 1 && page == 0) IosTodayView(vm, settings, apps)
                else IosAppLibrary(vm, settings, apps)
            }
        )

        // custom top status bar when enabled and not in jiggle edit mode
        if (options.iosStatusBar && !ui.editMode) {
            IosStatusBar(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            )
        }

        // jiggle mode: Edit menu and plus on the left, Done on the right
        AnimatedVisibility(
            visible = ui.editMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        ) {
            IosEditBar(
                onAddWidget = { vm.openWidgetPicker(false) },
                onCustomize = { customizing = true },
                onEditPages = { editingPages = true },
                onWallpaper = { IosRuntime.wallpaperPickerOpen = true },
                onSettings = {
                    ui.editMode = false
                    vm.setSettingsOpen(true)
                },
                onChangeStyle = {
                    ui.editMode = false
                    vm.setStylePickerOpen(true)
                },
                onDone = { ui.editMode = false },
                modifier = Modifier.fillMaxWidth()
            )
        }

        IosItemMenu(
            ui = ui,
            layout = layout,
            settings = settings,
            vm = vm,
            onNextInStack = nextInStack,
            onAddToStack = { stackTarget = it }
        )
        WidgetResizeBar(
            HomeMode.IOS, ui, layout, vm,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
        RemoveItemDialog(HomeMode.IOS, ui, settings, appMap, vm)

        if (customizing) {
            // a tap outside the sheet closes it
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { customizing = false }
            )
            IosCustomizeSheet(
                vm, baseSettings, onClose = { customizing = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            )
        }
        if (editingPages) {
            IosPageManager(
                vm = vm,
                settings = baseSettings,
                appMap = appMap,
                currentPage = pagerState.currentPage - leading,
                onGoTo = { page ->
                    editingPages = false
                    scope.launch { pagerState.animateScrollToPage(page + leading) }
                },
                onClose = { editingPages = false }
            )
        }
        if (IosRuntime.wallpaperPickerOpen) {
            IosWallpaperSheet(vm) { IosRuntime.wallpaperPickerOpen = false }
        }
        if (IosRuntime.notificationCenterOpen) {
            IosNotificationCenter(vm, baseSettings, appMap)
        }
    }

    val target = stackTarget
    if (target != null) {
        IosStackPicker(
            settings = baseSettings,
            onDismiss = { stackTarget = null },
            onPick = { widget ->
                vm.updateSettings { s -> addWidgetToStack(s, target, widget) }
                stackTarget = null
                vm.showToast("Added to the stack. Swipe up on it to turn.")
            }
        )
    }
}

private data class IosStatusBarSnapshot(
    val timeText: String = "",
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val isPowerSave: Boolean = false,
    val airplaneOn: Boolean = false,
    val wifiConnected: Boolean = false,
    val hasCellular: Boolean = false,
    val hasSignal: Boolean = false,
    val networkType: String = ""
)

private fun readIosStatusBarSnapshot(context: Context): IosStatusBarSnapshot {
    val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val stickyBattery = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    val level = stickyBattery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = stickyBattery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val stickyPct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
    val propPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: -1
    val batteryPercent = (if (stickyPct >= 0) stickyPct else propPct).coerceIn(0, 100)
    val status = stickyBattery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = bm?.isCharging
        ?: (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL)
    val isPowerSave = (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true

    val airplaneOn = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
    }.getOrDefault(false)

    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val caps = runCatching { cm?.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
    val wifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    val hasCellularTransport = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
    val hasEthernet = caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
    val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true ||
        caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    val mobileSettingOn = runCatching {
        Settings.Global.getInt(context.contentResolver, "mobile_data", 0) == 1
    }.getOrDefault(false) && !airplaneOn
    val hasCellular = hasCellularTransport || mobileSettingOn

    val cellType = if (airplaneOn && !hasCellularTransport) {
        null
    } else {
        runCatching {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            @Suppress("DEPRECATION")
            when (tm?.dataNetworkType) {
                TelephonyManager.NETWORK_TYPE_NR -> "5G"
                TelephonyManager.NETWORK_TYPE_LTE -> "LTE"
                TelephonyManager.NETWORK_TYPE_HSPAP,
                TelephonyManager.NETWORK_TYPE_HSPA,
                TelephonyManager.NETWORK_TYPE_HSDPA,
                TelephonyManager.NETWORK_TYPE_HSUPA,
                TelephonyManager.NETWORK_TYPE_UMTS,
                TelephonyManager.NETWORK_TYPE_EVDO_0,
                TelephonyManager.NETWORK_TYPE_EVDO_A,
                TelephonyManager.NETWORK_TYPE_EVDO_B -> "3G"
                TelephonyManager.NETWORK_TYPE_EDGE,
                TelephonyManager.NETWORK_TYPE_GPRS,
                TelephonyManager.NETWORK_TYPE_CDMA,
                TelephonyManager.NETWORK_TYPE_1xRTT -> "2G"
                else -> null
            }
        }.getOrNull()
    }

    val networkType = when {
        airplaneOn && !wifiConnected -> "Airplane"
        hasCellularTransport -> cellType ?: "Cell"
        wifiConnected -> cellType ?: "Wi-Fi"
        hasEthernet -> "ETH"
        caps != null && validated -> "Net"
        else -> "Offline"
    }

    return IosStatusBarSnapshot(
        timeText = timeText,
        batteryPercent = batteryPercent,
        isCharging = isCharging,
        isPowerSave = isPowerSave,
        airplaneOn = airplaneOn,
        wifiConnected = wifiConnected,
        hasCellular = hasCellular,
        hasSignal = wifiConnected || hasCellularTransport || hasEthernet || validated,
        networkType = networkType
    )
}

@Composable
private fun IosStatusBar(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var snapshot by remember(context) { mutableStateOf(readIosStatusBarSnapshot(context)) }

    DisposableEffect(context) {
        val refresh = { mainHandler.post { snapshot = readIosStatusBarSnapshot(context) } }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refresh()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val netCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { refresh() }
            override fun onLost(network: Network) { refresh() }
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) { refresh() }
        }
        runCatching { cm?.registerDefaultNetworkCallback(netCallback) }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { cm?.unregisterNetworkCallback(netCallback) }
        }
    }

    LaunchedEffect(context) {
        while (true) {
            snapshot = readIosStatusBarSnapshot(context)
            delay(15_000L)
        }
    }

    val shadowStyle = TextStyle(shadow = LabelShadow)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        Text(
            text = snapshot.timeText,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            style = shadowStyle
        )
        Spacer(Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (snapshot.airplaneOn && !snapshot.wifiConnected) {
                Icon(
                    imageVector = Icons.Rounded.AirplanemodeActive,
                    contentDescription = "Airplane mode",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.SignalCellularAlt,
                    contentDescription = "Signal",
                    tint = if (snapshot.hasSignal || snapshot.hasCellular) Color.White else Color.White.copy(alpha = 0.42f),
                    modifier = Modifier.size(14.dp)
                )
                if (snapshot.networkType.isNotBlank()) {
                    Text(
                        text = snapshot.networkType,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = shadowStyle
                    )
                }
                if (snapshot.wifiConnected) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = "Wi-Fi",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(Modifier.width(1.dp))
            Text(
                text = "${snapshot.batteryPercent}%",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                style = shadowStyle
            )
            StatusBatteryGlyph(
                percent = snapshot.batteryPercent,
                isCharging = snapshot.isCharging,
                isPowerSave = snapshot.isPowerSave
            )
        }
    }
}

@Composable
private fun StatusBatteryGlyph(percent: Int, isCharging: Boolean, isPowerSave: Boolean) {
    val fillFraction = (percent / 100f).coerceIn(0.06f, 1f)
    val fillColor = when {
        isCharging -> Color(0xFF4ADE80)
        isPowerSave -> Color(0xFFFACC15)
        percent <= 15 -> Color(0xFFFF6B6B)
        else -> Color.White
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .size(width = 22.dp, height = 11.dp)
                .clip(RoundedCornerShape(3.5.dp))
                .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(3.5.dp))
                .padding(1.5.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fillFraction)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(fillColor)
            )
            if (isCharging) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "Charging",
                    tint = Color(0xFF0B1120),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(9.dp)
                )
            }
        }
        Spacer(Modifier.width(1.dp))
        Box(
            modifier = Modifier
                .size(width = 1.5.dp, height = 4.dp)
                .clip(RoundedCornerShape(topEnd = 1.dp, bottomEnd = 1.dp))
                .background(Color.White.copy(alpha = 0.7f))
        )
    }
}
