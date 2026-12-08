package com.omnihome.launcher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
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
    val leading = if (options.showTodayView) 1 else 0
    val trailing = if (options.showAppLibrary) 1 else 0
    val ui = remember { DesktopUiState() }
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = leading, pageCount = { layout.pageCount + leading + trailing })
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
            pagerState.animateScrollToPage(leading)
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
    BackHandler(enabled = !ui.editMode && pagerState.currentPage != leading) {
        scope.launch { pagerState.animateScrollToPage(leading) }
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
            topReserve = 46.dp,
            onEmptyLongPress = { ui.editMode = true },
            onSwipeUp = { hit ->
                // a swipe up on a stack turns it to its next widget
                val real = hit?.let { h -> layout.items.firstOrNull { it.id == h.id } }
                if (real != null && real.type == GridItemType.WIDGET && stackMembers(settings, real.ref).size > 1) {
                    nextInStack(real.ref)
                } else {
                    vm.executeGesture(settings.gestures.swipeUp)
                }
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
                    else -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x40FFFFFF))
                            .clickable { vm.setSearchOpen(true) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = Color.White, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Search", color = Color.White, fontSize = 13.sp)
                    }
                }
            },
            extraPage = { page ->
                if (leading == 1 && page == 0) IosTodayView(vm, settings, apps)
                else IosAppLibrary(vm, settings, apps)
            }
        )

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
