package com.omnihome.launcher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.GridItemType
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.LauncherSettings

/**
 * Nova style: free desktop grid with widgets and folders, a dock,
 * swipe up for the app drawer and long press on empty space for the home menu.
 */
@Composable
fun NovaHome(vm: MainViewModel, settings: LauncherSettings, appMap: Map<String, AppEntry>) {
    val layout = settings.nova
    val ui = remember { DesktopUiState() }
    val pagerState = rememberPagerState(pageCount = { layout.pageCount })

    LaunchedEffect(Unit) {
        vm.homeEvents.collect {
            ui.itemMenu = null
            ui.resizeId = null
            pagerState.animateScrollToPage(0)
        }
    }

    val scope = rememberCoroutineScope()
    BackHandler(enabled = ui.itemMenu != null || ui.resizeId != null || pagerState.currentPage != 0) {
        if (ui.itemMenu != null || ui.resizeId != null) {
            ui.itemMenu = null
            ui.resizeId = null
        } else {
            scope.launch { pagerState.animateScrollToPage(0) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        DesktopHost(
            mode = HomeMode.GRID,
            layout = layout,
            settings = settings,
            appMap = appMap,
            vm = vm,
            ui = ui,
            pagerState = pagerState,
            leadingPages = 0,
            trailingPages = 0,
            iosStyle = false,
            topReserve = 6.dp,
            onEmptyLongPress = { vm.setHomeMenuOpen(true) },
            onSwipeUp = { item ->
                val app = item?.takeIf { it.type == GridItemType.APP }?.let { appMap[it.ref] }
                if (app?.swipeUpKey != null) vm.handleIconSwipeUp(app)
                else vm.executeGesture(settings.gestures.swipeUp)
            },
            onSwipeDown = { x, y ->
                if (x > 0.72f && y < 0.3f) vm.executeGesture(settings.gestures.swipeDownRightCorner)
                else vm.executeGesture(settings.gestures.swipeDown)
            },
            indicator = { current, count -> PageDots(current, count) },
            extraPage = {}
        )
        DesktopItemMenu(HomeMode.GRID, ui, layout, settings, vm)
        WidgetResizeBar(
            HomeMode.GRID, ui, layout, vm,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
    }
}
