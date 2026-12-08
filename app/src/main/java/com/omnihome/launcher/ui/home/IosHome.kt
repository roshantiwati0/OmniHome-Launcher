package com.omnihome.launcher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.AppMenuRequest
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.components.AppIconButton
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.BoundsHolder
import com.omnihome.launcher.ui.components.LabelShadow
import com.omnihome.launcher.ui.components.NotificationBadge
import kotlinx.coroutines.launch

private val IosIconShape = RoundedCornerShape(27)

/**
 * iPhone style: pages of apps and widgets, a frosted dock, Today view on the far left,
 * App Library on the far right, Spotlight on swipe down and jiggle mode on long press.
 */
@Composable
fun IosHome(vm: MainViewModel, baseSettings: LauncherSettings, appMap: Map<String, AppEntry>, apps: List<AppEntry>) {
    // this style always uses the iPhone icon shape and folder look
    val settings = remember(baseSettings) {
        baseSettings.copy(iconShape = IconShape.SQUIRCLE, folderStyle = FolderStyle.IOS_BLUR, showAppLabels = true)
    }
    val layout = settings.ios
    val ui = remember { DesktopUiState() }
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { layout.pageCount + 2 })
    val drawerOpen by vm.isDrawerOpen.collectAsState()

    LaunchedEffect(Unit) {
        vm.homeEvents.collect {
            ui.editMode = false
            ui.itemMenu = null
            ui.resizeId = null
            pagerState.animateScrollToPage(1)
        }
    }
    // "app drawer" in this style is the App Library page
    LaunchedEffect(drawerOpen) {
        if (drawerOpen) {
            vm.setDrawerOpen(false)
            pagerState.animateScrollToPage(layout.pageCount + 1)
        }
    }
    BackHandler(enabled = ui.editMode) { ui.editMode = false }
    BackHandler(enabled = !ui.editMode && pagerState.currentPage != 1) {
        scope.launch { pagerState.animateScrollToPage(1) }
    }

    Box(Modifier.fillMaxSize()) {
        DesktopHost(
            mode = HomeMode.IOS,
            layout = layout,
            settings = settings,
            appMap = appMap,
            vm = vm,
            ui = ui,
            pagerState = pagerState,
            leadingPages = 1,
            trailingPages = 1,
            iosStyle = true,
            topReserve = 46.dp,
            onEmptyLongPress = { ui.editMode = true },
            onSwipeUp = { vm.executeGesture(settings.gestures.swipeUp) },
            onSwipeDown = { x, y ->
                when {
                    y < 0.14f && x > 0.6f -> vm.setControlCenterOpen(true)
                    y < 0.14f -> vm.executeGesture(GestureAction.NOTIFICATION_SHADE)
                    else -> vm.setSearchOpen(true)
                }
            },
            indicator = { current, count ->
                if (ui.editMode || pagerState.isScrollInProgress) {
                    PageDots(current, count)
                } else {
                    Row(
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
                if (page == 0) IosTodayView(vm, settings)
                else IosAppLibrary(vm, settings, apps)
            }
        )

        // jiggle mode: plus on the left, Done on the right
        AnimatedVisibility(
            visible = ui.editMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 52.dp, height = 32.dp)
                        .clip(CircleShape)
                        .background(Color(0x59FFFFFF))
                        .clickable { vm.openWidgetPicker(false) }
                ) { Icon(Icons.Rounded.Add, "Add widget", tint = Color.White, modifier = Modifier.size(20.dp)) }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(32.dp)
                        .clip(CircleShape)
                        .background(Color(0x59FFFFFF))
                        .clickable { ui.editMode = false }
                        .padding(horizontal = 14.dp)
                ) { Text("Done", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
            }
        }

        DesktopItemMenu(HomeMode.IOS, ui, layout, settings, vm)
        WidgetResizeBar(
            HomeMode.IOS, ui, layout, vm,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
        RemoveItemDialog(HomeMode.IOS, ui, settings, appMap, vm)
    }
}

// --------------------------------------------------------------- Today view

@Composable
private fun IosTodayView(vm: MainViewModel, settings: LauncherSettings) {
    val telemetry by vm.telemetry.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x40FFFFFF))
                .clickable { vm.setSearchOpen(true) }
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Icon(Icons.Rounded.Search, null, tint = Color(0xE6FFFFFF), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Search", color = Color(0xE6FFFFFF), fontSize = 16.sp)
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "${telemetry.dayOfWeek}, ${telemetry.dayOfMonth} ${telemetry.monthName}".uppercase(),
            color = Color(0xCCFFFFFF),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(shadow = LabelShadow)
        )
        Spacer(Modifier.height(12.dp))
        WidgetColumn(settings.iosTodayWidgetIds, settings, vm, Modifier.fillMaxWidth())
        Spacer(Modifier.height(18.dp))
        AddWidgetButton("Edit", Modifier.align(Alignment.CenterHorizontally)) { vm.openWidgetPicker(true) }
        Spacer(Modifier.height(28.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

// -------------------------------------------------------------- App Library

private class LibraryGroup(val id: String, val title: String, val apps: List<AppEntry>)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IosAppLibrary(vm: MainViewModel, settings: LauncherSettings, apps: List<AppEntry>) {
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var openGroup by remember { mutableStateOf<String?>(null) }
    val visible = remember(apps) { apps.filter { !it.isHidden } }
    val groups = remember(visible) {
        val out = ArrayList<LibraryGroup>()
        val suggested = visible.filter { it.usageScore > 0 }.sortedByDescending { it.usageScore }.take(4)
        out.add(LibraryGroup("suggestions", "Suggestions", suggested.ifEmpty { visible.take(4) }))
        out.add(LibraryGroup("recent", "Recently Added", visible.sortedByDescending { it.firstInstallTime }.take(4)))
        visible.groupBy { it.category.iosTitle }
            .toList()
            .sortedBy { it.first }
            .forEach { (title, list) -> out.add(LibraryGroup("cat_$title", title, list.sortedByDescending { it.usageScore })) }
        out
    }
    BackHandler(enabled = openGroup != null || searching) {
        if (openGroup != null) openGroup = null
        else {
            searching = false
            query = ""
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
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x47FFFFFF))
                    .padding(horizontal = 12.dp)
            ) {
                Icon(Icons.Rounded.Search, null, tint = Color(0xE6FFFFFF), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .padding(vertical = 11.dp)
                ) {
                    if (query.isEmpty()) Text("App Library", color = Color(0xD9FFFFFF), fontSize = 16.sp)
                    BasicTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            searching = true
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searching) {
                    Icon(
                        Icons.Rounded.Close, "Clear", tint = Color.White,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable {
                                query = ""
                                searching = false
                            }
                            .padding(5.dp)
                    )
                }
            }

            if (searching) {
                val filtered = remember(visible, query) {
                    visible.filter { it.displayName.contains(query.trim(), ignoreCase = true) }
                }
                LazyColumn(
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 120.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.key }) { app ->
                        val bounds = remember { BoundsHolder() }
                        val haptics = LocalHapticFeedback.current
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
                                .combinedClickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { vm.launchApp(app) },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        vm.showAppMenu(AppMenuRequest(app.key, bounds.rect))
                                    }
                                )
                                .padding(vertical = 8.dp)
                        ) {
                            AppIconImage(app, 44.dp, IosIconShape)
                            Spacer(Modifier.width(14.dp))
                            Text(app.displayName, color = Color.White, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(groups, key = { it.id }) { group ->
                        LibraryPod(group, settings, vm) { openGroup = group.id }
                    }
                }
            }
        }

        // one category opened full screen
        val group = groups.firstOrNull { it.id == openGroup }
        AnimatedVisibility(
            visible = group != null,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f)
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xD9101218))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { openGroup = null }
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp)
            ) {
                Text(
                    group?.title ?: "",
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 26.dp, bottom = 18.dp)
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    contentPadding = PaddingValues(bottom = 80.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(group?.apps ?: emptyList(), key = { it.key }) { app ->
                        AppIconButton(
                            app = app,
                            settings = settings,
                            iconSize = 60.dp,
                            showLabel = true,
                            shape = IosIconShape,
                            onClick = { vm.launchApp(app) },
                            onLongClick = { vm.showAppMenu(AppMenuRequest(app.key, it)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryPod(group: LibraryGroup, settings: LauncherSettings, vm: MainViewModel, onOpen: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0x47FFFFFF))
                .padding(14.dp)
        ) {
            val gap = 12.dp
            val big = (maxWidth - gap) / 2
            val apps = group.apps
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    PodBigIcon(apps.getOrNull(0), big, settings, vm)
                    PodBigIcon(apps.getOrNull(1), big, settings, vm)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    PodBigIcon(apps.getOrNull(2), big, settings, vm)
                    if (apps.size <= 4) {
                        PodBigIcon(apps.getOrNull(3), big, settings, vm)
                    } else {
                        // four small icons that open the whole category
                        val miniGap = 5.dp
                        val mini = (big - miniGap) / 2
                        Column(
                            verticalArrangement = Arrangement.spacedBy(miniGap),
                            modifier = Modifier
                                .size(big)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onOpen)
                        ) {
                            apps.drop(3).take(4).chunked(2).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(miniGap)) {
                                    row.forEach { a -> AppIconImage(a, mini, IosIconShape) }
                                }
                            }
                        }
                    }
                }
            }
        }
        Text(
            group.title,
            color = Color.White,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = TextStyle(shadow = LabelShadow),
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PodBigIcon(app: AppEntry?, size: Dp, settings: LauncherSettings, vm: MainViewModel) {
    if (app == null) {
        Spacer(Modifier.size(size))
        return
    }
    val bounds = remember { BoundsHolder() }
    val haptics = LocalHapticFeedback.current
    Box(
        Modifier
            .size(size)
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { vm.launchApp(app) },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.showAppMenu(AppMenuRequest(app.key, bounds.rect))
                }
            )
    ) {
        AppIconImage(app, size, IosIconShape)
        NotificationBadge(
            count = app.badgeCount,
            style = settings.badgeStyle,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 4.dp, y = (-4).dp)
        )
    }
}
