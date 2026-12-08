package com.omnihome.launcher.ui.drawer

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.AppMenuRequest
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.AppCategory
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.DrawerStyle
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.defaultDrawerTabs
import com.omnihome.launcher.ui.components.AppIconButton
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.BoundsHolder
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
    onSubmit: () -> Unit = {}
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(Color(0x29FFFFFF))
            .padding(horizontal = 16.dp)
    ) {
        Icon(Icons.Rounded.Search, null, tint = Color(0xE6FFFFFF), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, color = Color(0xB3FFFFFF), fontSize = 16.sp, maxLines = 1)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                Icons.Rounded.Close, "Clear", tint = Color.White,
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
private fun FastScroller(letters: List<Char>, onLetter: (Char) -> Unit, modifier: Modifier = Modifier) {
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
                    color = if (c == active) Color.White else Color(0xB3FFFFFF),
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
private fun AppListRow(app: AppEntry, settings: LauncherSettings, vm: MainViewModel) {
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
            .padding(horizontal = 20.dp, vertical = 9.dp)
    ) {
        AppIconImage(app, 44.dp, iconShapeToCompose(settings.iconShape))
        Spacer(Modifier.width(16.dp))
        Text(app.displayName, color = Color.White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Nova-style app drawer: search on top, tabs, the grid in the chosen style,
 * an alphabet strip on the right and pull down to close.
 */
@Composable
fun AppDrawerOverlay(vm: MainViewModel, settings: LauncherSettings, apps: List<AppEntry>) {
    val tokens = LocalOmniTokens.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var tabId by rememberSaveable { mutableStateOf("all") }
    var menuOpen by remember { mutableStateOf(false) }
    val close = { vm.setDrawerOpen(false) }
    BackHandler(enabled = menuOpen || query.isNotEmpty()) { if (menuOpen) menuOpen = false else query = "" }

    val visible = remember(apps) { apps.filter { !it.isHidden } }
    val tabs = settings.drawerTabs.ifEmpty { defaultDrawerTabs() }
    val tab = tabs.firstOrNull { it.id == tabId } ?: tabs.first()
    val shown = remember(visible, tab, query) {
        if (query.isNotBlank()) rankApps(visible, query)
        else if (tab.categories.isEmpty() && tab.appKeys.isEmpty()) visible
        else visible.filter { it.category in tab.categories || it.key in tab.appKeys }
    }
    val letters = remember(shown, query) { if (query.isBlank()) shown.map { letterOf(it) }.distinct() else emptyList() }
    val columns = settings.drawerColumns.coerceIn(3, 7)
    val iconSize = (if (columns >= 6) 46.dp else 54.dp) * (settings.iconSizePercent / 100f)
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()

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

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xE00B0D14))
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
            .statusBarsPadding()
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = close)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(width = 38.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color(0x66FFFFFF))
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 4.dp)) {
            SearchField(
                value = query,
                hint = "Search apps",
                onChange = { query = it },
                modifier = Modifier.weight(1f),
                onSubmit = { shown.firstOrNull()?.let { vm.launchApp(it) } }
            )
            Box {
                Icon(
                    Icons.Rounded.MoreVert, "More", tint = Color.White,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { menuOpen = true }
                        .padding(10.dp)
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Hidden apps") }, onClick = {
                        menuOpen = false
                        vm.requestHiddenVault()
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
                    DropdownMenuItem(text = { Text("Launcher settings") }, onClick = {
                        menuOpen = false
                        vm.setDrawerOpen(false)
                        vm.setSettingsOpen(true)
                    })
                }
            }
        }

        if (query.isBlank() && tabs.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .padding(top = 10.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp)
            ) {
                tabs.forEach { t ->
                    val active = t.id == tab.id
                    Text(
                        t.name,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) tokens.accent.copy(alpha = 0.85f) else Color(0x1FFFFFFF))
                            .clickable { tabId = t.id }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        if (shown.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 60.dp)
            ) {
                Text(if (query.isBlank()) "No apps in this tab" else "No app called “${query.trim()}”", color = Color(0xCCFFFFFF), fontSize = 15.sp)
                if (query.isNotBlank()) {
                    Text(
                        "Search Play Store",
                        color = tokens.accentSecondary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .padding(top = 14.dp)
                            .clip(CircleShape)
                            .clickable { vm.playStoreSearch(query.trim()) }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
            return@Column
        }

        val style = if (query.isNotBlank()) DrawerStyle.VERTICAL else settings.drawerStyle
        Box(
            Modifier
                .fillMaxSize()
                .nestedScroll(pullToClose)
        ) {
            when (style) {
                DrawerStyle.VERTICAL -> LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = gridState,
                    contentPadding = PaddingValues(start = 8.dp, end = 26.dp, top = 8.dp, bottom = 90.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(shown, key = { it.key }) { app ->
                        AppIconButton(
                            app = app,
                            settings = settings,
                            iconSize = iconSize,
                            showLabel = true,
                            onClick = { vm.launchApp(app) },
                            onLongClick = { vm.showAppMenu(AppMenuRequest(app.key, it)) }
                        )
                    }
                }

                DrawerStyle.LIST -> LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = 4.dp, bottom = 90.dp, end = 22.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(shown, key = { it.key }) { app -> AppListRow(app, settings, vm) }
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
                        grouped.forEach { (category, list) ->
                            item(key = "header_${category.name}", span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    category.title,
                                    color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 12.dp, top = 10.dp)
                                )
                            }
                            items(list, key = { "${category.name}_${it.key}" }) { app ->
                                AppIconButton(
                                    app = app,
                                    settings = settings,
                                    iconSize = iconSize,
                                    showLabel = true,
                                    onClick = { vm.launchApp(app) },
                                    onLongClick = { vm.showAppMenu(AppMenuRequest(app.key, it)) }
                                )
                            }
                        }
                    }
                }

                DrawerStyle.HORIZONTAL -> {
                    val perPage = columns * 5
                    val pages = remember(shown, perPage) { shown.chunked(perPage) }
                    val pager = rememberPagerState(pageCount = { pages.size })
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
                                    .padding(horizontal = 8.dp)
                            ) {
                                pages.getOrNull(page).orEmpty().chunked(columns).forEach { row ->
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
                                                        onLongClick = { vm.showAppMenu(AppMenuRequest(app.key, it)) }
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
                                .navigationBarsPadding()
                                .padding(bottom = 16.dp)
                        ) {
                            repeat(pages.size) { i ->
                                Box(
                                    Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = if (i == pager.currentPage) 0.95f else 0.35f))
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
                                if (style == DrawerStyle.LIST) listState.scrollToItem(index) else gridState.scrollToItem(index)
                            }
                        }
                    },
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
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
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
        apps.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { app ->
                    key(app.key) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            AppIconButton(
                                app = app,
                                settings = settings,
                                iconSize = 54.dp,
                                showLabel = true,
                                onClick = { vm.launchApp(app) },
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
    val suggestions = remember(visible) {
        val used = visible.filter { it.usageScore > 0 }.sortedByDescending { it.usageScore }.take(8)
        used.ifEmpty { visible.take(8) }
    }
    val settingHits = remember(q) {
        if (q.length < 2) emptyList() else settingsShortcuts.filter { s -> s.words.split(' ').any { it.startsWith(q.lowercase()) } || s.title.contains(q, true) }
    }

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
                    if (first != null) vm.launchApp(first) else if (q.isNotEmpty()) vm.webSearch(q)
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
                item(key = "suggest_title") { SectionTitle(if (iosStyle) "Siri Suggestions" else "Suggested") }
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
                item(key = "web_title") { SectionTitle("More") }
                item(key = "web") { ResultRow(Icons.Rounded.Language, "Search the web", "“$q”") { vm.webSearch(q) } }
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
