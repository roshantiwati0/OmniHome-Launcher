package com.omnihome.launcher.ui.home

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.GestureAction
import com.omnihome.launcher.data.model.GridItemType
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.NovaAction
import com.omnihome.launcher.data.model.NovaBarFill
import com.omnihome.launcher.data.model.NovaBarShape
import com.omnihome.launcher.data.model.NovaBinding
import com.omnihome.launcher.data.model.NovaConfig
import com.omnihome.launcher.data.model.NovaPageIndicator
import com.omnihome.launcher.data.model.novaBinding
import com.omnihome.launcher.ui.components.novaIsNight
import com.omnihome.launcher.ui.components.novaRun
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import kotlinx.coroutines.launch

/**
 * Nova style: free desktop grid with widgets and folders, a dock that can have pages,
 * scroll effects, a search bar, gestures on the home screen and on icons,
 * swipe up for the app drawer and long press on empty space for the home menu.
 */
@Composable
fun NovaHome(vm: MainViewModel, settings: LauncherSettings, appMap: Map<String, AppEntry>) {
    val layout = settings.nova
    val nova = settings.novaConfig
    val context = LocalContext.current
    val ui = remember { DesktopUiState() }
    val scope = rememberCoroutineScope()
    val defaultPage = nova.defaultPage.coerceIn(0, (layout.pageCount - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = defaultPage, pageCount = { layout.pageCount })
    val settingsState = rememberUpdatedState(settings)
    val defaultState = rememberUpdatedState(defaultPage)
    val goDefault: () -> Unit = { scope.launch { pagerState.animateScrollToPage(defaultState.value) } }

    // settings arrive a moment after the first frame: show the default page once they are there
    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(layout.seeded, layout.pageCount) {
        if (!placed && layout.seeded) {
            placed = true
            if (pagerState.currentPage != defaultPage) pagerState.scrollToPage(defaultPage)
        }
    }

    LaunchedEffect(Unit) {
        vm.homeEvents.collect {
            ui.editMode = false
            ui.itemMenu = null
            ui.resizeId = null
            val s = settingsState.value
            if (pagerState.currentPage != defaultState.value) {
                pagerState.animateScrollToPage(defaultState.value)
            } else if (s.gestures.homeButton == GestureAction.NONE) {
                // a plain home-button action is run by the view model; app and Nova-only ones here
                val binding = s.novaBinding("homeButton")
                if (!binding.isNothing) vm.novaRun(binding, context, goDefault)
            }
        }
    }
    LaunchedEffect(Unit) {
        vm.editHomeEvents.collect {
            ui.editMode = true
        }
    }

    BackHandler(enabled = ui.editMode || ui.itemMenu != null || ui.resizeId != null || pagerState.currentPage != defaultPage) {
        if (ui.itemMenu != null || ui.resizeId != null) {
            ui.itemMenu = null
            ui.resizeId = null
        } else if (ui.editMode) {
            ui.editMode = false
        } else {
            goDefault()
        }
    }

    val runGesture: (String) -> Boolean = { id ->
        val binding = settings.novaBinding(id)
        if (binding.isNothing) {
            false
        } else {
            vm.novaRun(binding, context, goDefault)
            true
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
            topReserve = if (nova.searchBar && !nova.searchBarBottom) 66.dp else 6.dp,
            bottomReserve = if (nova.searchBar && nova.searchBarBottom) 58.dp else 0.dp,
            onEmptyLongPress = { vm.setHomeMenuOpen(true) },
            onSwipeUp = { item ->
                val app = if (item != null && item.type == GridItemType.APP) appMap[item.ref] else null
                if (item != null && item.type == GridItemType.FOLDER && item.ref in nova.folderTapFirst) {
                    vm.setOpenFolder(item.ref)
                } else if (app?.swipeUpKey != null) {
                    vm.handleIconSwipeUp(app)
                } else {
                    runGesture("swipeUp")
                }
            },
            onSwipeDown = { x, y ->
                if (x > 0.72f && y < 0.3f) vm.executeGesture(settings.gestures.swipeDownRightCorner, "swipeDownRightCorner")
                else runGesture("swipeDown")
            },
            indicator = { current, count -> NovaIndicator(nova.pageIndicator, current, count) },
            extraPage = {},
            nova = nova,
            onGesture = runGesture,
            onItemTap = { item, rect ->
                val first = if (item.type == GridItemType.FOLDER && item.ref in nova.folderTapFirst) {
                    settings.folders.firstOrNull { it.id == item.ref }?.appKeys?.firstOrNull()
                } else null
                if (first != null) {
                    vm.launchKey(first, rect)
                    true
                } else {
                    false
                }
            },
            onItemSwipeDown = { item, rect ->
                val target = if (item.type == GridItemType.APP) nova.iconSwipeDown[item.ref] else null
                if (target != null) {
                    vm.launchKey(target, rect)
                    true
                } else {
                    false
                }
            }
        )
        if (ui.editMode) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xA6121520))
                        .clickable { vm.openWidgetPicker(false) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Widget", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(LocalOmniTokens.current.accent)
                        .clickable { ui.editMode = false }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Done", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else if (nova.searchBar && ui.dragItem == null) {
            val sbMod = if (nova.searchBarBottom) {
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 14.dp, end = 14.dp, bottom = 6.dp)
            } else {
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(start = 14.dp, end = 14.dp, top = 8.dp)
            }
            NovaSearchBar(nova, vm, context, sbMod)
        }
        DesktopItemMenu(HomeMode.GRID, ui, layout, settings, vm)
        WidgetResizeBar(
            HomeMode.GRID, ui, layout, vm,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
    }
}

@Composable
private fun NovaIndicator(style: NovaPageIndicator, current: Int, count: Int) {
    if (count <= 1) return
    when (style) {
        NovaPageIndicator.DOTS -> PageDots(current, count)
        NovaPageIndicator.NONE -> Unit
        NovaPageIndicator.PILL -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0x36FFFFFF))
                    .border(0.6.dp, Color(0x4DFFFFFF), CircleShape)
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                repeat(count) { i ->
                    val pillW by animateDpAsState(targetValue = if (i == current) 16.dp else 5.dp, label = "novaPillW")
                    Box(
                        Modifier
                            .size(width = pillW, height = 5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (i == current) 0.96f else 0.48f))
                    )
                }
            }
        }
        NovaPageIndicator.NUMBERS -> Text(
            "${current + 1} / $count",
            color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(CircleShape)
                .background(Color(0x33000000))
                .padding(horizontal = 10.dp, vertical = 2.dp)
        )
        NovaPageIndicator.LINE -> {
            val track = 110.dp
            Box(
                Modifier
                    .size(width = track, height = 3.dp)
                    .clip(CircleShape)
                    .background(Color(0x40FFFFFF))
            ) {
                Box(
                    Modifier
                        .offset(x = track * current / count)
                        .width(track / count)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
    }
}

/** The search bar that stays on top of every desktop page. */
@Composable
private fun NovaSearchBar(nova: NovaConfig, vm: MainViewModel, context: Context, modifier: Modifier = Modifier) {
    val tokens = LocalOmniTokens.current
    val night = novaIsNight(nova.nightMode)
    val fillKind = if (nova.searchBarFill == NovaBarFill.LIGHT && nova.nightSearchBar && night) NovaBarFill.DARK else nova.searchBarFill
    val fill = when (fillKind) {
        NovaBarFill.GLASS -> Color(0x38FFFFFF)
        NovaBarFill.LIGHT -> Color(0xF2FFFFFF)
        NovaBarFill.DARK -> Color(0xE6151824)
        NovaBarFill.ACCENT -> tokens.accent.copy(alpha = 0.92f)
    }
    val ink = if (fillKind == NovaBarFill.LIGHT) Color(0xFF1F2937) else Color.White
    val shape = when (nova.searchBarShape) {
        NovaBarShape.PILL -> CircleShape
        NovaBarShape.ROUNDED -> RoundedCornerShape(14.dp)
        NovaBarShape.SQUARE -> RoundedCornerShape(3.dp)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(shape)
            .background(fill)
            .clickable { vm.setSearchOpen(true) }
            .padding(start = 16.dp, end = 6.dp)
    ) {
        Icon(Icons.Rounded.Search, null, tint = ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text("Search", color = ink.copy(alpha = 0.8f), fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (nova.searchBarMic) {
            Icon(
                Icons.Rounded.Mic, "Voice search", tint = ink,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable { vm.novaRun(NovaBinding(nova = NovaAction.VOICE_SEARCH), context) }
                    .padding(8.dp)
            )
        }
    }
}
