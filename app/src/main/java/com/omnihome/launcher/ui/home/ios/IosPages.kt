package com.omnihome.launcher.ui.home.ios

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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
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
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.ui.components.AppIconButton
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.BoundsHolder
import com.omnihome.launcher.ui.components.LabelShadow
import com.omnihome.launcher.ui.components.NotificationBadge
import com.omnihome.launcher.ui.components.executeLauncherPageHit
import com.omnihome.launcher.ui.components.matchLauncherPages
import com.omnihome.launcher.ui.components.trackIconBounds
import com.omnihome.launcher.ui.home.AddWidgetButton
import com.omnihome.launcher.ui.home.WidgetColumn
import com.omnihome.launcher.ui.home.computeIosLayoutMetrics
import com.omnihome.launcher.ui.home.iosSquircleShapeFor
import com.omnihome.launcher.ui.widgets.LocalWidgetDefaultCornerDp
import kotlinx.coroutines.launch

internal val IosIconShape = RoundedCornerShape(27)

// --------------------------------------------------------------- Today view

/** The page left of the first home page: search, date, suggested apps and a column of widgets. */
@Composable
fun IosTodayView(vm: MainViewModel, settings: LauncherSettings, apps: List<AppEntry>) {
    val telemetry by vm.telemetry.collectAsState()
    val suggestions = remember(apps) {
        apps.filter { !it.isHidden && it.usageScore > 0 }.sortedByDescending { it.usageScore }.take(8)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val metrics = computeIosLayoutMetrics(
            widthDp = w.value,
            heightDp = h.value,
            columns = 4,
            dockColumns = 4,
            iconSizePercent = settings.iconSizePercent
        )
        val sidePad = (w * 0.046f).coerceIn(14.dp, 26.dp)
        val sugInnerPad = (w * 0.02f).coerceIn(6.dp, 14.dp)
        val sugMaxIcon = ((w - sidePad * 2 - sugInnerPad * 2) / 4f - 8.dp).coerceAtLeast(24.dp)
        val sugIcon = minOf((metrics.iconSizeDp * 0.87f).dp, sugMaxIcon)
        val sugShape = iosSquircleShapeFor(sugIcon)
        val cardCorner = metrics.widgetCornerDp.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = sidePad)
        ) {
            Spacer(Modifier.height((w * 0.09f).coerceIn(24.dp, 46.dp)))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape((w * 0.031f).coerceIn(10.dp, 16.dp)))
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

            if (settings.iosOptions.todayShowSuggestions && suggestions.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(cardCorner))
                        .background(Color(0x40FFFFFF))
                        .padding(vertical = 14.dp, horizontal = sugInnerPad)
                ) {
                    Text(
                        "SUGGESTED APPS",
                        color = Color(0xD9FFFFFF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                    suggestions.chunked(4).forEach { rowApps ->
                        Row(Modifier.fillMaxWidth()) {
                            rowApps.forEach { app ->
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
                                    AppIconButton(
                                        app = app,
                                        settings = settings,
                                        iconSize = sugIcon,
                                        showLabel = true,
                                        shape = sugShape,
                                        onClick = { vm.launchApp(app) },
                                        onClickWithBounds = { rect -> vm.launchApp(app, rect) },
                                        onLongClick = { vm.showAppMenu(AppMenuRequest(app.key, it)) }
                                    )
                                }
                            }
                            repeat(4 - rowApps.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            CompositionLocalProvider(LocalWidgetDefaultCornerDp provides cardCorner) {
                WidgetColumn(settings.iosTodayWidgetIds, settings, vm, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(18.dp))
            AddWidgetButton("Edit", Modifier.align(Alignment.CenterHorizontally)) { vm.openWidgetPicker(true) }
            Spacer(Modifier.height(28.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

// -------------------------------------------------------------- App Library

private class LibraryGroup(val id: String, val title: String, val apps: List<AppEntry>)

private fun letterOf(app: AppEntry): Char {
    val c = app.displayName.trim().firstOrNull()?.uppercaseChar() ?: '#'
    return if (c.isLetter()) c else '#'
}

/**
 * The page right of the last home page: every app sorted into category boxes.
 * Tapping the search field shows all apps from A to Z with a letter strip; typing filters them.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IosAppLibrary(vm: MainViewModel, settings: LauncherSettings, apps: List<AppEntry>) {
    val pal = iosPalette(settings.iosOptions)
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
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
    val stopSearch = {
        query = ""
        searching = false
        focusManager.clearFocus()
    }
    BackHandler(enabled = openGroup != null || searching) {
        if (openGroup != null) openGroup = null else stopSearch()
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val metrics = computeIosLayoutMetrics(
            widthDp = w.value,
            heightDp = h.value,
            columns = 4,
            dockColumns = 4,
            iconSizePercent = settings.iconSizePercent
        )
        val sidePad = (w * 0.056f).coerceIn(16.dp, 30.dp)
        val podGap = (w * 0.056f).coerceIn(14.dp, 28.dp)
        val rowGap = (w * 0.051f).coerceIn(14.dp, 26.dp)
        val listIconSize = (w * 0.112f).coerceIn(36.dp, 54.dp)
        val listIconShape = iosSquircleShapeFor(listIconSize)
        val groupIconSize = metrics.iconSizeDp.dp
        val groupIconShape = iosSquircleShapeFor(groupIconSize)

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = (w * 0.08f).coerceIn(22.dp, 40.dp))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(start = (w * 0.046f).coerceIn(14.dp, 24.dp), end = 10.dp, top = 10.dp, bottom = 10.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (it.isFocused) searching = true }
                        )
                    }
                }
                if (searching) {
                    Text(
                        "Cancel", color = Color.White, fontSize = 15.sp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { stopSearch() }
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0x47FFFFFF))
                        .clickable { vm.setSettingsOpen(true) }
                ) {
                    Icon(Icons.Rounded.Settings, "OmniHome Settings", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }

            if (searching) {
                val q = query.trim()
                val pageHits = remember(q) { matchLauncherPages(q) }
                // header letters are Char rows, apps are AppEntry rows
                val rows = remember(visible, q) {
                    val out = ArrayList<Any>()
                    if (q.isEmpty()) {
                        var last: Char? = null
                        visible.sortedWith(compareBy<AppEntry>({ letterOf(it) == '#' }, { it.displayName.lowercase() })).forEach { app ->
                            val letter = letterOf(app)
                            if (letter != last) {
                                out.add(letter)
                                last = letter
                            }
                            out.add(app)
                        }
                    } else {
                        val starts = visible.filter { it.displayName.startsWith(q, ignoreCase = true) }
                        val contains = visible.filter { !it.displayName.startsWith(q, ignoreCase = true) && it.displayName.contains(q, ignoreCase = true) }
                        out.addAll(starts.sortedBy { it.displayName.lowercase() })
                        out.addAll(contains.sortedBy { it.displayName.lowercase() })
                    }
                    out
                }
                val letterIndex = remember(rows) {
                    val map = LinkedHashMap<Char, Int>()
                    rows.forEachIndexed { i, row -> if (row is Char) map[row] = i }
                    map
                }
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 18.dp, end = 30.dp, bottom = 120.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (pageHits.isNotEmpty()) {
                            items(pageHits.size, key = { i -> "page_${pageHits[i].kind}" }) { i ->
                                val hit = pageHits[i]
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            stopSearch()
                                            executeLauncherPageHit(hit.kind, vm)
                                        }
                                        .padding(vertical = 8.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x3DFFFFFF))
                                    ) {
                                        Icon(hit.icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            hit.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                                            style = TextStyle(shadow = LabelShadow), maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            hit.subtitle, color = Color(0xCCFFFFFF), fontSize = 12.sp,
                                            style = TextStyle(shadow = LabelShadow), maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        items(rows.size, key = { i -> (rows[i] as? AppEntry)?.key ?: "letter_${rows[i]}" }) { i ->
                            val row = rows[i]
                            if (row is AppEntry) {
                                LibraryListRow(row, vm, iconSize = listIconSize, iconShape = listIconShape)
                            } else {
                                Text(
                                    row.toString(),
                                    color = Color(0xCCFFFFFF), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                    style = TextStyle(shadow = LabelShadow),
                                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                                )
                            }
                        }
                        if (rows.isEmpty() && pageHits.isEmpty()) {
                            item(key = "none") {
                                Text(
                                    "No apps found", color = Color(0xCCFFFFFF), fontSize = 15.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 40.dp)
                                )
                            }
                        }
                    }
                    val letters = letterIndex.keys.toList()
                    if (letters.size > 1) {
                        val jump = rememberUpdatedState { y: Float, height: Int ->
                            val i = (y / height.coerceAtLeast(1) * letters.size).toInt().coerceIn(0, letters.lastIndex)
                            val target = letterIndex[letters[i]] ?: 0
                            scope.launch { listState.scrollToItem(target) }
                            Unit
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 2.dp, bottom = 100.dp)
                                .width(24.dp)
                                .pointerInput(Unit) { detectTapGestures { jump.value(it.y, size.height) } }
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures { change, _ ->
                                        change.consume()
                                        jump.value(change.position.y, size.height)
                                    }
                                }
                        ) {
                            letters.forEach { letter ->
                                Text(
                                    letter.toString(),
                                    color = Color.White, fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold,
                                    style = TextStyle(shadow = LabelShadow)
                                )
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = sidePad, end = sidePad, top = 8.dp, bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(podGap),
                    verticalArrangement = Arrangement.spacedBy(rowGap),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(groups, key = { it.id }) { group ->
                        LibraryPod(group, settings, vm, screenW = w) { openGroup = group.id }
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
                    .background(if (pal.dark) Color(0xD9101218) else Color(0xE6F2F2F7))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { openGroup = null }
                    .statusBarsPadding()
                    .padding(horizontal = metrics.desktopSidePadDp.dp)
            ) {
                Text(
                    group?.title ?: "",
                    color = pal.text,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = (w * 0.12f).coerceIn(36.dp, 64.dp), bottom = 18.dp, start = (metrics.horizontalGapDp * 0.5f).dp)
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    verticalArrangement = Arrangement.spacedBy(rowGap),
                    contentPadding = PaddingValues(bottom = 80.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(group?.apps ?: emptyList(), key = { it.key }) { app ->
                        AppIconButton(
                            app = app,
                            settings = settings,
                            iconSize = groupIconSize,
                            showLabel = true,
                            labelColor = pal.text,
                            shape = groupIconShape,
                            onClick = { vm.launchApp(app) },
                            onClickWithBounds = { rect -> vm.launchApp(app, rect) },
                            onLongClick = { vm.showAppMenu(AppMenuRequest(app.key, it)) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryListRow(
    app: AppEntry,
    vm: MainViewModel,
    iconSize: Dp = 44.dp,
    iconShape: Shape = iosSquircleShapeFor(iconSize)
) {
    val bounds = remember { BoundsHolder() }
    val iconBounds = remember { BoundsHolder() }
    val haptics = LocalHapticFeedback.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { vm.launchApp(app, if (iconBounds.rect.width > 4f) iconBounds.rect else bounds.rect) },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.showAppMenu(AppMenuRequest(app.key, bounds.rect))
                }
            )
            .padding(vertical = 8.dp)
    ) {
        AppIconImage(
            app, iconSize, iconShape,
            modifier = Modifier
                .trackIconBounds(app.key)
                .onGloballyPositioned { if (it.isAttached) iconBounds.rect = it.boundsInRoot() }
        )
        Spacer(Modifier.width(14.dp))
        Text(
            app.displayName, color = Color.White, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = TextStyle(shadow = LabelShadow)
        )
    }
}

@Composable
private fun LibraryPod(
    group: LibraryGroup,
    settings: LauncherSettings,
    vm: MainViewModel,
    screenW: Dp = 393.dp,
    onOpen: () -> Unit
) {
    val podPad = (screenW * 0.036f).coerceIn(10.dp, 18.dp)
    val podCorner = (screenW * 0.071f).coerceIn(20.dp, 36.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(podCorner))
                .background(Color(0x47FFFFFF))
                .padding(podPad)
        ) {
            val podW = maxWidth
            val gap = (podW * 0.092f).coerceIn(6.dp, 16.dp)
            val big = (podW - gap) / 2
            val bigShape = iosSquircleShapeFor(big)
            val podApps = group.apps
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    PodBigIcon(podApps.getOrNull(0), big, settings, vm, bigShape)
                    PodBigIcon(podApps.getOrNull(1), big, settings, vm, bigShape)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    PodBigIcon(podApps.getOrNull(2), big, settings, vm, bigShape)
                    if (podApps.size <= 4) {
                        PodBigIcon(podApps.getOrNull(3), big, settings, vm, bigShape)
                    } else {
                        // four small icons that open the whole category
                        val miniGap = (big * 0.09f).coerceIn(3.dp, 8.dp)
                        val mini = (big - miniGap) / 2
                        val miniShape = iosSquircleShapeFor(mini)
                        Column(
                            verticalArrangement = Arrangement.spacedBy(miniGap),
                            modifier = Modifier
                                .size(big)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onOpen)
                        ) {
                            podApps.drop(3).take(4).chunked(2).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(miniGap)) {
                                    row.forEach { a -> AppIconImage(a, mini, miniShape) }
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
private fun PodBigIcon(
    app: AppEntry?,
    size: Dp,
    settings: LauncherSettings,
    vm: MainViewModel,
    shape: Shape = iosSquircleShapeFor(size)
) {
    if (app == null) {
        Spacer(Modifier.size(size))
        return
    }
    val bounds = remember { BoundsHolder() }
    val haptics = LocalHapticFeedback.current
    Box(
        Modifier
            .size(size)
            .trackIconBounds(app.key)
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { vm.launchApp(app, bounds.rect) },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.showAppMenu(AppMenuRequest(app.key, bounds.rect))
                }
            )
    ) {
        AppIconImage(app, size, shape)
        NotificationBadge(
            count = app.badgeCount,
            style = settings.badgeStyle,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 4.dp, y = (-4).dp)
        )
    }
}
