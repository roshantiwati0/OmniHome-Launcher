package com.omnihome.launcher.ui.drawer

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.AppMenuRequest
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.AppCategory
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.DrawerStyle
import com.omnihome.launcher.data.model.HomeFolder
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.NovaDrawerAnim
import com.omnihome.launcher.data.model.NovaDrawerSearch
import com.omnihome.launcher.data.model.NovaSort
import com.omnihome.launcher.data.model.defaultDrawerTabs
import com.omnihome.launcher.ui.components.AppIconButton
import com.omnihome.launcher.ui.components.LocalOmniMotion
import com.omnihome.launcher.ui.components.OmniMotion
import com.omnihome.launcher.ui.look.AppIconColorClassifier
import com.omnihome.launcher.ui.look.IconColorGroup
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.BoundsHolder
import com.omnihome.launcher.ui.components.trackIconBounds
import com.omnihome.launcher.ui.components.executeLauncherPageHit
import com.omnihome.launcher.ui.components.matchLauncherPages
import com.omnihome.launcher.ui.components.FolderIconImage
import com.omnihome.launcher.ui.components.IconLabel
import com.omnihome.launcher.ui.components.MultiAppPickerDialog
import com.omnihome.launcher.ui.components.NovaDarkPalette
import com.omnihome.launcher.ui.components.NovaLightPalette
import com.omnihome.launcher.ui.components.novaDeleteDrawerFolder
import com.omnihome.launcher.ui.components.novaPalette
import com.omnihome.launcher.ui.components.novaSaveDrawerFolder
import com.omnihome.launcher.ui.components.novaUpdate
import com.omnihome.launcher.ui.home.computeGridIconSizeDp
import com.omnihome.launcher.ui.home.novaPageEffect
import com.omnihome.launcher.ui.settings.NovaSettingsNav
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.iconShapeToCompose
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun letterOf(app: AppEntry): Char {
    val c = app.displayName.trim().firstOrNull()?.uppercaseChar() ?: '#'
    return if (c in 'A'..'Z') c else '#'
}

/** Best matches first: name starts with the text, then a word starts with it, then anywhere. */
fun rankApps(apps: List<AppEntry>, query: String): List<AppEntry> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return emptyList()
    return apps.mapNotNull { app ->
        val name = app.displayName.lowercase()
        val score = when {
            name == q -> 0
            name.startsWith(q) -> 1
            name.split(' ', '-', '_').any { it.startsWith(q) } -> 2
            name.contains(q) -> 3
            app.label.lowercase().contains(q) -> 4
            app.packageName.lowercase().contains(q) && q.length >= 3 -> 5
            else -> return@mapNotNull null
        }
        Triple(score, -app.usageScore, app)
    }.sortedWith(compareBy({ it.first }, { it.second }, { it.third.displayName.lowercase() })).map { it.third }
}

@Composable
private fun SearchField(
    value: String,
    hint: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onSubmit: () -> Unit = {},
    ink: Color = Color.White,
    fill: Color = Color(0x29FFFFFF)
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(fill)
            .padding(horizontal = 16.dp)
    ) {
        Icon(Icons.Rounded.Search, null, tint = ink.copy(alpha = 0.9f), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, color = ink.copy(alpha = 0.7f), fontSize = 16.sp, maxLines = 1)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = ink, fontSize = 16.sp),
                cursorBrush = SolidColor(ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                Icons.Rounded.Close, "Clear", tint = ink,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onChange("") }
                    .padding(5.dp)
            )
        }
    }
}

/** Alphabet strip for jumping through a long list. */
@Composable
private fun FastScroller(letters: List<Char>, onLetter: (Char) -> Unit, modifier: Modifier = Modifier, ink: Color = Color.White) {
    if (letters.size < 2) return
    val haptics = LocalHapticFeedback.current
    var active by remember { mutableStateOf<Char?>(null) }
    val latest by rememberUpdatedState(onLetter)
    Box(modifier = modifier.fillMaxHeight()) {
        Column(
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight(0.86f)
                .width(26.dp)
                .pointerInput(letters) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        fun pick(y: Float) {
                            val index = ((y / size.height.coerceAtLeast(1)) * letters.size).toInt().coerceIn(0, letters.lastIndex)
                            val letter = letters[index]
                            if (letter != active) {
                                active = letter
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latest(letter)
                            }
                        }
                        pick(down.position.y)
                        while (true) {
                            val event = awaitPointerEvent()
                            val p = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!p.pressed) break
                            p.consume()
                            pick(p.position.y)
                        }
                        active = null
                    }
                }
        ) {
            letters.forEach { c ->
                Text(
                    c.toString(),
                    color = if (c == active) ink else ink.copy(alpha = 0.7f),
                    fontSize = 10.sp,
                    lineHeight = 11.sp,
                    fontWeight = if (c == active) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
        val shown = active
        if (shown != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 44.dp)
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color(0xE6FFFFFF))
            ) { Text(shown.toString(), color = Color.Black, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppListRow(app: AppEntry, settings: LauncherSettings, vm: MainViewModel, ink: Color = Color.White, iconSize: Dp = 44.dp) {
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
            .padding(horizontal = 20.dp, vertical = 9.dp)
    ) {
        AppIconImage(
            app, iconSize, iconShapeToCompose(settings.iconShape),
            modifier = Modifier
                .trackIconBounds(app.key)
                .onGloballyPositioned { if (it.isAttached) iconBounds.rect = it.boundsInRoot() }
        )
        Spacer(Modifier.width(16.dp))
        Text(app.displayName, color = ink, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DrawerAppCell(
    app: AppEntry,
    settings: LauncherSettings,
    iconSize: Dp,
    showLabel: Boolean,
    ink: Color,
    vm: MainViewModel,
    /** Apps installed after this time and never opened get a dot. 0 turns the dot off. */
    newSince: Long = 0L
) {
    val isNew = newSince > 0L && app.firstInstallTime > newSince && app.usageScore == 0
    Box {
        AppIconButton(
            app = app,
            settings = settings,
            iconSize = iconSize,
            showLabel = showLabel,
            onClick = { vm.launchApp(app) },
            onClickWithBounds = { rect -> vm.launchApp(app, rect) },
            onLongClick = { vm.showAppMenu(AppMenuRequest(app.key, it)) },
            labelColor = ink
        )
        if (isNew) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(LocalOmniTokens.current.accentSecondary)
            )
        }
    }
}

/** A folder that lives in the drawer, drawn like an icon. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerFolderCell(
    folder: HomeFolder,
    appMap: Map<String, AppEntry>,
    settings: LauncherSettings,
    iconSize: Dp,
    showLabel: Boolean,
    ink: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val apps = remember(folder.appKeys, appMap) { folder.appKeys.mapNotNull { appMap[it] } }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onLongClick()
            }
        )
    ) {
        FolderIconImage(apps = apps, style = settings.folderStyle, size = iconSize, shape = iconShapeToCompose(settings.iconShape))
        if (showLabel) {
            Spacer(Modifier.height(5.dp))
            IconLabel(text = folder.name, settings = settings, color = ink, modifier = Modifier.padding(horizontal = 2.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerFolderRow(
    folder: HomeFolder,
    appMap: Map<String, AppEntry>,
    settings: LauncherSettings,
    ink: Color,
    iconSize: Dp = 44.dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val apps = remember(folder.appKeys, appMap) { folder.appKeys.mapNotNull { appMap[it] } }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(horizontal = 20.dp, vertical = 9.dp)
    ) {
        FolderIconImage(apps = apps, style = settings.folderStyle, size = iconSize, shape = iconShapeToCompose(settings.iconShape))
        Spacer(Modifier.width(16.dp))
        Text(folder.name, color = ink, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text("${apps.size}", color = ink.copy(alpha = 0.6f), fontSize = 13.sp)
    }
}

/** The apps you open most, in one row on top of the drawer. */
@Composable
private fun FrequentRow(
    apps: List<AppEntry>,
    columns: Int,
    settings: LauncherSettings,
    iconSize: Dp,
    showLabel: Boolean,
    ink: Color,
    vm: MainViewModel
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            apps.forEach { app ->
                key(app.key) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        DrawerAppCell(app, settings, iconSize, showLabel, ink, vm)
                    }
                }
            }
            repeat((columns - apps.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
        }
        Box(
            Modifier
                .padding(start = 14.dp, end = 14.dp, top = 12.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(ink.copy(alpha = 0.16f))
        )
    }
}

/**
 * Nova-style app drawer: search bar on top or at the bottom, tabs you can swipe between,
 * folders, a row of most used apps, the grid in the chosen style, an alphabet strip
 * on the right and pull down to close. Light or dark with Nova's night mode.
 */
@Composable
fun AppDrawerOverlay(vm: MainViewModel, settings: LauncherSettings, apps: List<AppEntry>) {
    val tokens = LocalOmniTokens.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val nova = settings.novaConfig
    val nightPalette = novaPalette(nova, nova.nightDrawer)
    // a chosen drawer colour wins; its text turns dark or light so names stay readable
    val palette = if (nova.drawerBgColor == 0L) nightPalette
    else if (Color(nova.drawerBgColor).luminance() > 0.55f) NovaLightPalette else NovaDarkPalette
    val ink = palette.text
    val newSince = remember { System.currentTimeMillis() - 3L * 24 * 60 * 60 * 1000 }
    val dotSince = if (nova.drawerNewAppDot) newSince else 0L
    var query by remember { mutableStateOf("") }
    var tabId by rememberSaveable { mutableStateOf("all") }
    var menuOpen by remember { mutableStateOf(false) }
    // "" asks for a new folder, anything else is the id of the folder being changed
    var folderEdit by remember { mutableStateOf<String?>(null) }
    var folderMenu by remember { mutableStateOf<String?>(null) }
    val close = { vm.setDrawerOpen(false) }
    BackHandler(enabled = menuOpen || query.isNotEmpty()) { if (menuOpen) menuOpen = false else query = "" }

    val visible = remember(apps) { apps.filter { !it.isHidden } }
    val appMap = remember(apps) { apps.associateBy { it.key } }
    val tabs = settings.drawerTabs.ifEmpty { defaultDrawerTabs() }
    val tab = tabs.firstOrNull { it.id == tabId } ?: tabs.first()
    val isAllTab = tab.categories.isEmpty() && tab.appKeys.isEmpty()
    val inFolders = remember(nova.drawerFolders) { nova.drawerFolders.flatMap { it.appKeys }.toSet() }
    var selectedColorGroup by remember { mutableStateOf<IconColorGroup?>(null) }
    val motion = LocalOmniMotion.current
    val shown = remember(visible, tab, query, nova.drawerSort, inFolders, selectedColorGroup) {
        if (query.isNotBlank()) {
            rankApps(visible, query)
        } else {
            val base0 = if (tab.categories.isEmpty() && tab.appKeys.isEmpty()) visible.filter { it.key !in inFolders }
            else visible.filter { it.category in tab.categories || it.key in tab.appKeys }
            val base = if (nova.drawerSort == NovaSort.COLOR && selectedColorGroup != null) {
                base0.filter { AppIconColorClassifier.classify(it) == selectedColorGroup }
            } else base0
            when (nova.drawerSort) {
                NovaSort.NAME -> base.sortedBy { it.displayName.lowercase() }
                NovaSort.MOST_USED -> base.sortedByDescending { it.usageScore }
                NovaSort.NEWEST -> base.sortedByDescending { it.firstInstallTime }
                NovaSort.COLOR -> base.sortedWith(
                    compareBy<AppEntry> { AppIconColorClassifier.classify(it).ordinal }
                        .thenBy { it.displayName.lowercase() }
                )
            }
        }
    }
    val columns = settings.drawerColumns.coerceIn(3, 7)
    val showLabels = nova.drawerShowLabels
    val folderList = if (query.isBlank() && isAllTab) nova.drawerFolders else emptyList()
    val frequent = remember(visible, columns, nova.drawerFrequentRow, query, isAllTab) {
        if (!nova.drawerFrequentRow || query.isNotBlank() || !isAllTab) emptyList()
        else visible.filter { it.usageScore > 0 }.sortedByDescending { it.usageScore }.take(columns)
    }
    val showFrequent = frequent.size >= 2
    val letters = remember(shown, query, nova.drawerSort) {
        if (query.isBlank() && nova.drawerSort == NovaSort.NAME) shown.map { letterOf(it) }.distinct() else emptyList()
    }
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val searchFocus = remember { FocusRequester() }

    val closeThreshold = with(density) { 110.dp.toPx() }
    val pullToClose = remember {
        object : NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    pulled += available.y
                    if (pulled > closeThreshold) {
                        pulled = 0f
                        vm.setDrawerOpen(false)
                    }
                } else if (consumed.y != 0f) {
                    pulled = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                pulled = 0f
                return Velocity.Zero
            }
        }
    }

    // the way the drawer comes in
    val anim = nova.drawerAnim
    val enter = remember { Animatable(if (anim == NovaDrawerAnim.NONE) 1f else 0f) }
    LaunchedEffect(Unit) {
        enter.animateTo(1f, OmniMotion.sheet(motion))
        if (nova.drawerAutoKeyboard && nova.drawerSearch != NovaDrawerSearch.OFF) {
            delay(60)
            runCatching { searchFocus.requestFocus() }
        }
    }

    val bgBase = if (nova.drawerBgColor == 0L) palette.background else Color(nova.drawerBgColor)
    val bg = bgBase.copy(alpha = nova.drawerBgAlpha.coerceIn(0.3f, 1f))
    val sideGap = nova.drawerSideMarginDp.coerceIn(0, 48).dp
    val topGap = nova.drawerTopGapDp.coerceIn(0, 320).dp
    val panel = if (nova.drawerCard || sideGap > 0.dp || topGap > 0.dp) {
        val corner = if (nova.drawerCard || topGap > 0.dp) 28.dp else 0.dp
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(start = sideGap, end = sideGap, top = if (nova.drawerCard && topGap == 0.dp) 26.dp else topGap)
            .clip(RoundedCornerShape(topStart = corner, topEnd = corner))
            .background(bg)
    } else {
        Modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
    }

    val menuButton: @Composable () -> Unit = {
        Box {
            Icon(
                Icons.Rounded.MoreVert, "More", tint = ink,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { menuOpen = true }
                    .padding(10.dp)
            )
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("New folder") }, onClick = {
                    menuOpen = false
                    folderEdit = ""
                })
                DropdownMenuItem(text = { Text("Edit tabs") }, onClick = {
                    menuOpen = false
                    NovaSettingsNav.page = "tabs"
                    vm.setDrawerOpen(false)
                    vm.setSettingsOpen(true)
                })
                DropdownMenuItem(text = { Text("Sort: ${nova.drawerSort.title}") }, onClick = {
                    val all = NovaSort.entries
                    val next = all[(all.indexOf(nova.drawerSort) + 1) % all.size]
                    vm.novaUpdate { it.copy(drawerSort = next) }
                })
                DrawerStyle.entries.forEach { style ->
                    DropdownMenuItem(
                        text = { Text("${style.title} layout" + if (style == settings.drawerStyle) "  ✓" else "") },
                        onClick = {
                            menuOpen = false
                            vm.updateSettings { it.copy(drawerStyle = style) }
                        }
                    )
                }
                DropdownMenuItem(text = { Text("Hidden apps") }, onClick = {
                    menuOpen = false
                    vm.requestHiddenVault()
                })
                DropdownMenuItem(text = { Text("Drawer settings") }, onClick = {
                    menuOpen = false
                    NovaSettingsNav.page = "drawer"
                    vm.setDrawerOpen(false)
                    vm.setSettingsOpen(true)
                })
            }
        }
    }
    val searchRow: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 4.dp)) {
            SearchField(
                value = query,
                hint = "Search apps",
                onChange = { query = it },
                modifier = Modifier.weight(1f),
                focusRequester = searchFocus,
                onSubmit = { shown.firstOrNull()?.let { vm.launchApp(it) } },
                ink = ink,
                fill = palette.field
            )
            menuButton()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val t = enter.value
                when (anim) {
                    NovaDrawerAnim.SLIDE_UP -> {
                        translationY = size.height * 0.3f * (1f - t)
                        alpha = t
                    }
                    NovaDrawerAnim.FADE -> alpha = t
                    NovaDrawerAnim.ZOOM -> {
                        scaleX = 0.88f + 0.12f * t
                        scaleY = 0.88f + 0.12f * t
                        alpha = t
                    }
                    NovaDrawerAnim.NONE -> Unit
                }
            }
            .then(if (nova.drawerCard) Modifier.background(Color(0x59000000)) else Modifier)
            .pointerInput(Unit) { detectTapGestures { vm.setDrawerOpen(false) } }
    ) {
        Column(
            panel
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
                .then(if (nova.drawerSearch == NovaDrawerSearch.BOTTOM) Modifier.imePadding() else Modifier)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = close)
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(width = 38.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(ink.copy(alpha = 0.4f))
                    )
                }
                Icon(
                    Icons.Rounded.Settings,
                    contentDescription = "OmniHome Settings",
                    tint = ink.copy(alpha = 0.85f),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable {
                            vm.setDrawerOpen(false)
                            vm.setSettingsOpen(true)
                        }
                        .padding(7.dp)
                )
            }
            if (nova.drawerSearch == NovaDrawerSearch.TOP) searchRow()

            val tabsShown = query.isBlank() && tabs.size > 1 && nova.drawerShowTabs
            if (tabsShown || nova.drawerSearch == NovaDrawerSearch.OFF) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = if (nova.drawerSearch == NovaDrawerSearch.TOP) 10.dp else 0.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp)
                    ) {
                        if (tabsShown) {
                            tabs.forEach { t ->
                                val active = t.id == tab.id
                                Text(
                                    t.name,
                                    color = if (active) Color.White else ink,
                                    fontSize = 14.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (active) tokens.accent.copy(alpha = 0.9f) else palette.chip)
                                        .clickable { tabId = t.id }
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                            if (nova.drawerSearch == NovaDrawerSearch.OFF) menuButton()
                }
            }
            if (nova.drawerSort == NovaSort.COLOR && query.isBlank()) {
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp)
                ) {
                    val allSelected = selectedColorGroup == null
                    Text(
                        text = "All",
                        color = if (allSelected) Color.Black else ink,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (allSelected) ink else Color(0x22FFFFFF))
                            .clickable { selectedColorGroup = null }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                    IconColorGroup.entries.forEach { cg ->
                        val picked = selectedColorGroup == cg
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (picked) Color(cg.swatchHex) else Color(0x22FFFFFF))
                                .clickable { selectedColorGroup = if (picked) null else cg }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(cg.swatchHex))
                            )
                            Text(cg.title, color = if (picked) Color.Black else ink, fontSize = 11.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            val style = if (query.isNotBlank()) DrawerStyle.VERTICAL else settings.drawerStyle
            val swipeTabs = tabsShown && nova.drawerTabSwipe && style != DrawerStyle.HORIZONTAL
            if (shown.isEmpty() && folderList.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 60.dp)
                ) {
                    Text(
                        if (query.isBlank()) "No apps in this tab" else "No app called “${query.trim()}”",
                        color = palette.subText, fontSize = 15.sp
                    )
                    if (query.isNotBlank()) {
                        Text(
                            "Search Play Store",
                            color = if (palette.dark) tokens.accentSecondary else tokens.accent,
                            fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .padding(top = 14.dp)
                                .clip(CircleShape)
                                .clickable { vm.playStoreSearch(query.trim()) }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            } else {
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val drawerW = maxWidth
                    val iconSize = (computeGridIconSizeDp(
                        widthDp = drawerW.value,
                        columns = columns,
                        sideMarginDp = 14f,
                        iconSizePercent = settings.iconSizePercent
                    ) * (nova.drawerIconPercent.coerceIn(70, 130) / 100f)).coerceAtLeast(24f).dp
                    val rowIconSize = (drawerW * 0.112f).coerceIn(36.dp, 54.dp) * (settings.iconSizePercent / 100f)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .nestedScroll(pullToClose)
                            .pointerInput(tabs, tab.id, swipeTabs) {
                                if (!swipeTabs) return@pointerInput
                                var total = 0f
                                val threshold = 56.dp.toPx()
                                detectHorizontalDragGestures(
                                    onDragStart = { total = 0f },
                                    onDragEnd = {
                                        val i = tabs.indexOfFirst { it.id == tab.id }
                                        if (total < -threshold && i < tabs.lastIndex) {
                                            tabId = tabs[i + 1].id
                                        } else if (total > threshold && i > 0) {
                                            tabId = tabs[i - 1].id
                                        }
                                    }
                                ) { _, dragAmount -> total += dragAmount }
                            }
                    ) {
                    val headerCount = (if (showFrequent) 1 else 0) + folderList.size
                    when (style) {
                        DrawerStyle.VERTICAL -> LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            state = gridState,
                            // same gap on both sides; it is wider only when the A-Z rail sits on the right
                            contentPadding = PaddingValues(
                                start = if (letters.isNotEmpty()) 26.dp else 12.dp,
                                end = if (letters.isNotEmpty()) 26.dp else 12.dp,
                                top = 8.dp, bottom = 90.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (showFrequent) {
                                item(key = "nova_frequent", span = { GridItemSpan(maxLineSpan) }) {
                                    FrequentRow(frequent, columns, settings, iconSize, showLabels, ink, vm)
                                }
                            }
                            items(folderList, key = { "nova_folder_${it.id}" }) { f ->
                                DrawerFolderCell(
                                    f, appMap, settings, iconSize, showLabels, ink,
                                    onClick = { vm.setOpenFolder(f.id) },
                                    onLongClick = { folderMenu = f.id }
                                )
                            }
                            items(shown, key = { it.key }) { app ->
                                DrawerAppCell(app, settings, iconSize, showLabels, ink, vm, dotSince)
                            }
                        }

                        DrawerStyle.LIST -> LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(top = 4.dp, bottom = 90.dp, end = 22.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (showFrequent) {
                                item(key = "nova_frequent") {
                                    FrequentRow(frequent, columns, settings, iconSize, showLabels, ink, vm)
                                }
                            }
                            items(folderList, key = { "nova_folder_${it.id}" }) { f ->
                                DrawerFolderRow(
                                    f, appMap, settings, ink, iconSize = rowIconSize,
                                    onClick = { vm.setOpenFolder(f.id) },
                                    onLongClick = { folderMenu = f.id }
                                )
                            }
                            items(shown, key = { it.key }) { app -> AppListRow(app, settings, vm, ink, iconSize = rowIconSize) }
                        }

                        DrawerStyle.CATEGORIES -> {
                            val grouped = remember(shown) {
                                AppCategory.entries.mapNotNull { c -> shown.filter { it.category == c }.takeIf { it.isNotEmpty() }?.let { c to it } }
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 90.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (folderList.isNotEmpty()) {
                                    item(key = "header_nova_folders", span = { GridItemSpan(maxLineSpan) }) {
                                        Text(
                                            "Folders",
                                            color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(start = 12.dp, top = 10.dp)
                                        )
                                    }
                                    items(folderList, key = { "nova_folder_${it.id}" }) { f ->
                                        DrawerFolderCell(
                                            f, appMap, settings, iconSize, showLabels, ink,
                                            onClick = { vm.setOpenFolder(f.id) },
                                            onLongClick = { folderMenu = f.id }
                                        )
                                    }
                                }
                                grouped.forEach { (category, list) ->
                                    item(key = "header_${category.name}", span = { GridItemSpan(maxLineSpan) }) {
                                        Text(
                                            category.title,
                                            color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(start = 12.dp, top = 10.dp)
                                        )
                                    }
                                    items(list, key = { "${category.name}_${it.key}" }) { app ->
                                        DrawerAppCell(app, settings, iconSize, showLabels, ink, vm, dotSince)
                                    }
                                }
                            }
                        }

                        DrawerStyle.HORIZONTAL -> {
                            val perPage = columns * 5
                            val pages = remember(shown, folderList, perPage) {
                                buildList<Any> {
                                    addAll(folderList)
                                    addAll(shown)
                                }.chunked(perPage)
                            }
                            val pager = rememberPagerState(pageCount = { pages.size })
                            val effect = nova.scrollEffect
                            Column(Modifier.fillMaxSize()) {
                                HorizontalPager(
                                    state = pager,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                ) { page ->
                                    Column(
                                        verticalArrangement = Arrangement.SpaceEvenly,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                val off = (pager.currentPage - page) + pager.currentPageOffsetFraction
                                                novaPageEffect(effect, off.coerceIn(-1f, 1f))
                                            }
                                            .padding(horizontal = 8.dp)
                                    ) {
                                        pages.getOrNull(page).orEmpty().chunked(columns).forEach { row ->
                                            Row(Modifier.fillMaxWidth()) {
                                                row.forEach { cell ->
                                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                                        if (cell is AppEntry) {
                                                            DrawerAppCell(cell, settings, iconSize, showLabels, ink, vm, dotSince)
                                                        } else if (cell is HomeFolder) {
                                                            DrawerFolderCell(
                                                                cell, appMap, settings, iconSize, showLabels, ink,
                                                                onClick = { vm.setOpenFolder(cell.id) },
                                                                onLongClick = { folderMenu = cell.id }
                                                            )
                                                        }
                                                    }
                                                }
                                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                                            }
                                        }
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(if (nova.drawerSearch == NovaDrawerSearch.BOTTOM) Modifier else Modifier.navigationBarsPadding())
                                        .padding(bottom = 16.dp)
                                ) {
                                    repeat(pages.size) { i ->
                                        Box(
                                            Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(ink.copy(alpha = if (i == pager.currentPage) 0.95f else 0.35f))
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (style == DrawerStyle.VERTICAL || style == DrawerStyle.LIST) {
                        FastScroller(
                            letters = letters,
                            onLetter = { letter ->
                                val index = shown.indexOfFirst { letterOf(it) == letter }
                                if (index >= 0) {
                                    scope.launch {
                                        if (style == DrawerStyle.LIST) listState.scrollToItem(index + headerCount)
                                        else gridState.scrollToItem(index + headerCount)
                                    }
                                }
                            },
                            modifier = Modifier.align(Alignment.CenterEnd),
                            ink = ink
                        )
                    }
                    }
                }
            }

            if (nova.drawerSearch == NovaDrawerSearch.BOTTOM) {
                Box(
                    Modifier
                        .navigationBarsPadding()
                        .padding(top = 6.dp, bottom = 10.dp)
                ) { searchRow() }
            }
        }
    }

    // ------------------------------------------------ drawer folders
    val editId = folderEdit
    if (editId != null) {
        val existing = nova.drawerFolders.firstOrNull { it.id == editId }
        MultiAppPickerDialog(
            title = if (existing == null) "New drawer folder" else "Edit folder",
            apps = visible,
            initial = existing?.appKeys ?: emptyList(),
            settings = settings,
            initialName = existing?.name ?: "Folder",
            onDismiss = { folderEdit = null },
            onDone = { name, keys ->
                vm.novaSaveDrawerFolder(existing?.id, name, keys)
                folderEdit = null
            }
        )
    }
    val menuFolder = nova.drawerFolders.firstOrNull { it.id == folderMenu }
    if (menuFolder != null) {
        AlertDialog(
            onDismissRequest = { folderMenu = null },
            title = { Text(menuFolder.name, fontSize = 18.sp) },
            text = {
                Column {
                    TextButton(onClick = {
                        folderMenu = null
                        vm.setOpenFolder(menuFolder.id)
                    }) { Text("Open") }
                    TextButton(onClick = {
                        folderMenu = null
                        folderEdit = menuFolder.id
                    }) { Text("Change name and apps") }
                    TextButton(onClick = {
                        folderMenu = null
                        vm.novaDeleteDrawerFolder(menuFolder.id)
                    }) { Text("Delete folder, keep the apps", color = Color(0xFFFF6B6B)) }
                }
            },
            confirmButton = { TextButton(onClick = { folderMenu = null }) { Text("Close") } }
        )
    }
}

// ------------------------------------------------------------------ search

private class SettingsShortcut(val title: String, val words: String, val action: String, val icon: ImageVector)

private val settingsShortcuts = listOf(
    SettingsShortcut("Wi-Fi", "wifi wi-fi internet network", Settings.ACTION_WIFI_SETTINGS, Icons.Rounded.Wifi),
    SettingsShortcut("Bluetooth", "bluetooth bt", Settings.ACTION_BLUETOOTH_SETTINGS, Icons.Rounded.Bluetooth),
    SettingsShortcut("Display", "display brightness screen dark", Settings.ACTION_DISPLAY_SETTINGS, Icons.Rounded.BrightnessMedium),
    SettingsShortcut("Sound", "sound volume ringtone", Settings.ACTION_SOUND_SETTINGS, Icons.Rounded.VolumeUp),
    SettingsShortcut("Battery", "battery power saver", Intent.ACTION_POWER_USAGE_SUMMARY, Icons.Rounded.BatteryFull),
    SettingsShortcut("Storage", "storage space memory", Settings.ACTION_INTERNAL_STORAGE_SETTINGS, Icons.Rounded.Storage),
    SettingsShortcut("Apps", "apps applications manage", Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS, Icons.Rounded.Apps),
    SettingsShortcut("Location", "location gps", Settings.ACTION_LOCATION_SOURCE_SETTINGS, Icons.Rounded.LocationOn),
    SettingsShortcut("Date & time", "date time clock", Settings.ACTION_DATE_SETTINGS, Icons.Rounded.Schedule),
    SettingsShortcut("Phone settings", "settings", Settings.ACTION_SETTINGS, Icons.Rounded.Settings)
)

@Composable
private fun SectionTitle(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 6.dp)
    ) {
        Text(text.uppercase(), color = Color(0xB3FFFFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (action != null) {
            Text(
                action, color = Color(0xE6FFFFFF), fontSize = 12.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun ResultRow(icon: ImageVector, title: String, subtitle: String? = null, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 11.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color(0x24FFFFFF))
        ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = Color(0xB3FFFFFF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AppRowGrid(apps: List<AppEntry>, settings: LauncherSettings, vm: MainViewModel) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = maxWidth
        val iconSize = computeGridIconSizeDp(
            widthDp = w.value,
            columns = 4,
            sideMarginDp = 10f,
            iconSizePercent = settings.iconSizePercent
        ).dp
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
            apps.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { app ->
                        key(app.key) {
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                AppIconButton(
                                    app = app,
                                    settings = settings,
                                    iconSize = iconSize,
                                    showLabel = true,
                                    onClick = { vm.launchApp(app) },
                                    onClickWithBounds = { rect -> vm.launchApp(app, rect) },
                                    onLongClick = { vm.showAppMenu(AppMenuRequest(app.key, it)) }
                                )
                            }
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * One search for everything: apps, contacts, sums and unit conversions, phone settings and the web.
 * Used as Spotlight in the iOS style and as smart search in the others.
 */
@Composable
fun SearchOverlay(vm: MainViewModel, settings: LauncherSettings, apps: List<AppEntry>, iosStyle: Boolean) {
    val context = LocalContext.current
    val query by vm.searchQuery.collectAsState()
    val contacts by vm.contactResults.collectAsState()
    val math by vm.mathResult.collectAsState()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    val q = query.trim()

    val visible = remember(apps) { apps.filter { !it.isHidden } }
    val matches = remember(visible, q) { rankApps(visible, q).take(12) }
    val hiddenMatchCount = remember(apps, q) {
        if (q.length < 2) 0 else apps.count { it.isHidden && it.displayName.contains(q, ignoreCase = true) }
    }
    val shortcutHits by produceState(initialValue = emptyList<com.omnihome.launcher.data.model.ShortcutEntry>(), q, matches) {
        val trim = q.trim()
        if (trim.length < 2) {
            value = emptyList()
        } else {
            val found = ArrayList<com.omnihome.launcher.data.model.ShortcutEntry>()
            val candidates = matches.take(3).ifEmpty { visible.take(3) }
            for (app in candidates) {
                val list = vm.loadShortcuts(app)
                found.addAll(list.filter { it.label.contains(trim, ignoreCase = true) || app.displayName.contains(trim, ignoreCase = true) })
                if (found.size >= 5) break
            }
            value = found.take(5)
        }
    }
    val suggestions = remember(visible) {
        val used = visible.filter { it.usageScore > 0 }.sortedByDescending { it.usageScore }.take(8)
        used.ifEmpty { visible.take(8) }
    }
    val settingHits = remember(q) {
        if (q.length < 2) emptyList() else settingsShortcuts.filter { s -> s.words.split(' ').any { it.startsWith(q.lowercase()) } || s.title.contains(q, true) }
    }
    val launcherHits = remember(q) { matchLauncherPages(q) }

    LaunchedEffect(Unit) {
        delay(120)
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }
    val close = {
        keyboard?.hide()
        vm.setSearchOpen(false)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xEB0A0C12))
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
            .statusBarsPadding()
            .imePadding()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp)) {
            SearchField(
                value = query,
                hint = if (iosStyle) "Search" else "Search apps, contacts, web",
                onChange = { vm.updateSearchQuery(it) },
                modifier = Modifier.weight(1f),
                focusRequester = focus,
                onSubmit = {
                    val first = matches.firstOrNull()
                    val firstPage = launcherHits.firstOrNull()
                    when {
                        first != null -> vm.launchApp(first)
                        firstPage != null -> {
                            close()
                            executeLauncherPageHit(firstPage.kind, vm)
                        }
                        q.isNotEmpty() -> vm.webSearch(q)
                    }
                }
            )
            Text(
                "Cancel", color = Color.White, fontSize = 15.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = close)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }

        LazyColumn(contentPadding = PaddingValues(bottom = 40.dp), modifier = Modifier.fillMaxSize()) {
            if (q.isEmpty()) {
                item(key = "suggest_title") { SectionTitle(if (iosStyle) "Suggestions" else "Suggested") }
                item(key = "suggest") { AppRowGrid(suggestions, settings, vm) }
                if (settings.recentSearches.isNotEmpty()) {
                    item(key = "recent_title") { SectionTitle("Recent searches", "Clear") { vm.clearRecentSearches() } }
                    items(settings.recentSearches, key = { "recent_$it" }) { text ->
                        ResultRow(Icons.Rounded.History, text) { vm.updateSearchQuery(text) }
                    }
                }
            } else {
                val result = math
                if (result != null) {
                    item(key = "math") {
                        Column(
                            Modifier
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0x24FFFFFF))
                                .padding(16.dp)
                        ) {
                            Text(q, color = Color(0xB3FFFFFF), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("= $result", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (launcherHits.isNotEmpty()) {
                    item(key = "launcher_pages_title") { SectionTitle("OmniHome") }
                    items(launcherHits, key = { "omni_${it.kind}" }) { hit ->
                        ResultRow(hit.icon, hit.title, hit.subtitle) {
                            close()
                            executeLauncherPageHit(hit.kind, vm)
                        }
                    }
                }
                if (matches.isNotEmpty()) {
                    item(key = "apps_title") { SectionTitle("Apps") }
                    item(key = "apps") { AppRowGrid(matches, settings, vm) }
                }
                if (contacts.isNotEmpty()) {
                    item(key = "contacts_title") { SectionTitle("Contacts") }
                    items(contacts.distinctBy { it.id to it.phoneNumber }.take(5), key = { "contact_${it.id}_${it.phoneNumber}" }) { c ->
                        ResultRow(Icons.Rounded.Person, c.name, c.phoneNumber) { vm.callContact(c.phoneNumber) }
                    }
                } else if (!vm.hasContactsPermission() && q.length >= 2) {
                    item(key = "contacts_allow") {
                        ResultRow(Icons.Rounded.Person, "Search your contacts too", "Tap to allow") { vm.requestPermission("contacts") }
                    }
                }
                if (settingHits.isNotEmpty()) {
                    item(key = "settings_title") { SectionTitle("Phone settings") }
                    items(settingHits, key = { "setting_${it.title}" }) { s ->
                        ResultRow(s.icon, s.title) {
                            runCatching { context.startActivity(Intent(s.action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            close()
                        }
                    }
                }
                if (shortcutHits.isNotEmpty()) {
                    item(key = "shortcuts_title") { SectionTitle("Shortcuts") }
                    items(shortcutHits, key = { "sc_${it.packageName}_${it.id}" }) { sc ->
                        ResultRow(Icons.Rounded.Bolt, sc.label, sc.packageName) { vm.startShortcut(sc) }
                    }
                }
                if (hiddenMatchCount > 0) {
                    item(key = "hidden_match") {
                        ResultRow(Icons.Rounded.Lock, "Hidden apps ($hiddenMatchCount match)", "Tap to unlock vault") {
                            vm.setSearchOpen(false)
                            vm.requestHiddenVault()
                        }
                    }
                }
                item(key = "web_title") { SectionTitle("More") }
                item(key = "web") { ResultRow(Icons.Rounded.Language, "Search ${settings.searchEngine.title}", "“$q”") { vm.webSearch(q) } }
                item(key = "store") { ResultRow(Icons.Rounded.Shop, "Search Play Store", "“$q”") { vm.playStoreSearch(q) } }
            }
        }
    }
}

/** Apps the user has hidden, shown only after the PIN was entered. */
@Composable
fun HiddenAppsOverlay(vm: MainViewModel, settings: LauncherSettings, apps: List<AppEntry>) {
    val hidden = remember(apps) { apps.filter { it.isHidden } }
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xF00A0C12))
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
            .statusBarsPadding()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp, top = 8.dp, end = 16.dp)) {
            Icon(
                Icons.Rounded.ArrowBack, "Back", tint = Color.White,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { vm.closeHiddenVault() }
                    .padding(10.dp)
            )
            Text("Hidden apps", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        if (hidden.isEmpty()) {
            Text(
                "Nothing is hidden. Hold any app and choose Hide app.",
                color = Color(0xCCFFFFFF), fontSize = 14.sp,
                modifier = Modifier.padding(24.dp)
            )
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 60.dp), modifier = Modifier.fillMaxSize()) {
            items(hidden, key = { it.key }) { app ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { AppListRow(app, settings, vm) }
                    Text(
                        "Unhide", color = Color.White, fontSize = 13.sp,
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .clip(CircleShape)
                            .background(Color(0x24FFFFFF))
                            .clickable { vm.toggleAppHidden(app.key) }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}
