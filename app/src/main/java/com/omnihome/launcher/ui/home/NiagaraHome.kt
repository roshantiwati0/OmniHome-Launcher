package com.omnihome.launcher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Widgets
import com.omnihome.launcher.data.repository.SmartMathEvaluator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.AppMenuRequest
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.ContactSearchResult
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.NotificationPreview
import com.omnihome.launcher.data.model.ShortcutEntry
import com.omnihome.launcher.data.model.WaveButtonTap
import com.omnihome.launcher.data.model.WavePopup
import com.omnihome.launcher.data.model.WaveSwipeAction
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.components.AppPickerDialog
import com.omnihome.launcher.ui.components.BoundsHolder
import com.omnihome.launcher.ui.components.detectSwipesOverChildren
import com.omnihome.launcher.ui.components.executeLauncherPageHit
import com.omnihome.launcher.ui.components.homeGestures
import com.omnihome.launcher.ui.components.matchLauncherPages
import com.omnihome.launcher.ui.components.trackIconBounds
import com.omnihome.launcher.ui.home.wave.WaveAlphabet
import com.omnihome.launcher.ui.home.wave.WaveAppPopup
import com.omnihome.launcher.ui.home.wave.WaveFavouritesEditor
import com.omnihome.launcher.ui.home.wave.WaveHeader
import com.omnihome.launcher.ui.home.wave.WaveIcon
import com.omnihome.launcher.ui.home.wave.WaveLook
import com.omnihome.launcher.ui.home.wave.WaveMediaStrip
import com.omnihome.launcher.ui.home.wave.WavePopupEditor
import com.omnihome.launcher.ui.home.wave.WaveQuickMenu
import com.omnihome.launcher.ui.home.wave.WaveWidgetMenu
import com.omnihome.launcher.ui.home.wave.WaveWidgetStack
import com.omnihome.launcher.ui.home.wave.rememberWaveLook
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.iconShapeToCompose
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private fun letterOf(app: AppEntry): Char {
    val c = app.displayName.trim().firstOrNull()?.uppercaseChar() ?: '#'
    return if (c in 'A'..'Z') c else '#'
}

private enum class WavePage { HOME, ALL, EDIT }

private class WavePopupRequest(val appKey: String, val anchor: Rect)

/** One short line for a name in the list: the newest notification, a summary, or a privacy placeholder. */
private fun notificationLine(
    notes: List<NotificationPreview>,
    summaries: Boolean,
    hidePreviews: Boolean
): String {
    val first = notes.firstOrNull() ?: return ""
    if (hidePreviews) {
        return if (notes.size == 1) "Notification hidden" else "${notes.size} notifications hidden"
    }
    if (notes.size > 1 && summaries) {
        val names = notes.map { it.title.trim() }.filter { it.isNotBlank() }.distinct().take(3)
        return "${notes.size} new" + if (names.isEmpty()) "" else ": " + names.joinToString(", ")
    }
    return listOf(first.title, first.text).filter { it.isNotBlank() }.joinToString(": ")
}

/**
 * Wave style: a short list of favourites you can reach with one thumb,
 * every other app one slide away on the alphabet at the edge,
 * and notifications shown right next to the app they belong to.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NiagaraHome(vm: MainViewModel, settings: LauncherSettings, appMap: Map<String, AppEntry>, apps: List<AppEntry>) {
    val telemetry by vm.telemetry.collectAsState()
    val media by vm.mediaState.collectAsState()
    val notifications by vm.notifications.collectAsState()
    val drawerOpen by vm.isDrawerOpen.collectAsState()
    val contacts by vm.contactResults.collectAsState()
    val resumeTick by vm.resumeTick.collectAsState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    val favScroll = rememberScrollState()
    val searchFocus = remember { FocusRequester() }
    val cfg = settings.wave
    val look = rememberWaveLook(settings)

    val visible = remember(apps) {
        apps.filter { !it.isHidden }.sortedWith(compareBy({ letterOf(it) == '#' }, { it.displayName.lowercase() }))
    }
    val letters = remember(visible) { visible.map { letterOf(it) }.distinct() }
    val firstIndex = remember(visible) {
        val map = HashMap<Char, Int>()
        visible.forEachIndexed { i, a -> map.getOrPut(letterOf(a)) { i } }
        map
    }
    val favourites = remember(settings.niagaraFavorites, appMap) { settings.niagaraFavorites.mapNotNull { appMap[it] } }
    val byPackage = remember(notifications, cfg.mutedNotificationPackages) {
        notifications.filter { it.packageName !in cfg.mutedNotificationPackages }.groupBy { it.packageName }
    }
    // a widget that was moved into a pop-up no longer shows above the favourites
    val topWidgetIds = remember(settings.niagaraWidgetIds, cfg.popups) {
        val attached = cfg.popups.mapNotNull { it.widgetId }.toSet()
        settings.niagaraWidgetIds.filter { it !in attached }
    }

    var page by remember { mutableStateOf(WavePage.HOME) }
    var query by remember { mutableStateOf("") }
    var wantKeyboard by remember { mutableStateOf(false) }
    var activeLetter by remember { mutableStateOf<Char?>(null) }
    var heldLetter by remember { mutableStateOf<Char?>(null) }
    var touchY by remember { mutableFloatStateOf(0f) }
    var popup by remember { mutableStateOf<WavePopupRequest?>(null) }
    var editingPopupKey by remember { mutableStateOf<String?>(null) }
    var buttonMenu by remember { mutableStateOf<Rect?>(null) }
    var widgetMenu by remember { mutableStateOf<Pair<String, Rect>?>(null) }
    var addingFavourite by remember { mutableStateOf(false) }

    val q = query.trim()
    val shown = remember(visible, q) {
        if (q.isEmpty()) visible
        else visible.filter { it.displayName.contains(q, ignoreCase = true) }
            .sortedBy { !it.displayName.startsWith(q, ignoreCase = true) }
    }
    val contactsAllowed = remember(resumeTick, page) { vm.hasContactsPermission() }
    val newSinceMs = remember(resumeTick) { System.currentTimeMillis() - 3L * 24L * 60L * 60L * 1000L }
    val byPkgName = remember(apps) { apps.associateBy { it.packageName } }
    val shortcutHits by produceState(initialValue = emptyList<ShortcutEntry>(), q, shown, page) {
        if (page != WavePage.ALL || q.length < 2 || !vm.canReadShortcuts()) {
            value = emptyList()
        } else {
            delay(80)
            val found = ArrayList<ShortcutEntry>()
            val seen = HashSet<String>()
            val candidates = (shown.take(8) + favourites + visible.sortedByDescending { it.usageScore }.take(16))
                .distinctBy { it.packageName }
                .take(24)
            for (app in candidates) {
                val list = vm.loadShortcuts(app)
                for (sc in list) {
                    val matches = sc.label.contains(q, ignoreCase = true) ||
                        app.displayName.contains(q, ignoreCase = true)
                    if (matches && seen.add("${sc.packageName}:${sc.id}")) {
                        found.add(sc)
                        if (found.size >= 5) break
                    }
                }
                if (found.size >= 5) break
            }
            value = found
        }
    }

    fun goHome() {
        page = WavePage.HOME
        query = ""
        wantKeyboard = false
        focusManager.clearFocus()
    }

    fun openAll(keyboard: Boolean) {
        wantKeyboard = keyboard
        page = WavePage.ALL
    }

    fun openPopup(app: AppEntry, rect: Rect) {
        focusManager.clearFocus()
        popup = WavePopupRequest(app.key, rect)
    }

    fun runSwipe(action: WaveSwipeAction, app: AppEntry, rect: Rect) {
        when (action) {
            WaveSwipeAction.POPUP -> openPopup(app, rect)
            WaveSwipeAction.LINKED_APP -> {
                // the second app is the one set under Edit; without one the pop-up opens
                if (!app.swipeUpKey.isNullOrBlank()) vm.handleIconSwipeUp(app) else openPopup(app, rect)
            }
            WaveSwipeAction.SHORTCUT -> {
                val p = cfg.popupOf(app.key)
                if (!p?.shortcutPkg.isNullOrBlank() && !p?.shortcutId.isNullOrBlank()) {
                    vm.startShortcut(
                        ShortcutEntry(
                            packageName = p!!.shortcutPkg!!,
                            id = p.shortcutId!!,
                            label = p.shortcutLabel.orEmpty(),
                            icon = null
                        )
                    )
                    if (page == WavePage.ALL) {
                        scope.launch {
                            delay(450)
                            goHome()
                        }
                    }
                } else {
                    openPopup(app, rect)
                }
            }
            WaveSwipeAction.NOTIFICATIONS -> {
                val mine = byPackage[app.packageName].orEmpty()
                if (mine.isEmpty()) vm.showToast("No notifications from ${app.displayName}")
                else mine.forEach { OmniNotificationListenerService.dismissNotification(it.key) }
            }
            WaveSwipeAction.NONE -> Unit
        }
    }

    fun launchFromList(app: AppEntry, rect: Rect? = null) {
        vm.launchApp(app, rect)
        if (page == WavePage.ALL) {
            scope.launch {
                delay(450)
                goHome()
            }
        }
    }

    fun tapButton(rect: Rect) {
        when (cfg.buttonTap) {
            WaveButtonTap.MENU -> buttonMenu = rect
            WaveButtonTap.SEARCH -> openAll(true)
            WaveButtonTap.ALL_APPS -> openAll(false)
        }
    }

    LaunchedEffect(Unit) {
        vm.homeEvents.collect {
            popup = null
            buttonMenu = null
            widgetMenu = null
            editingPopupKey = null
            addingFavourite = false
            goHome()
        }
    }
    LaunchedEffect(Unit) {
        vm.editHomeEvents.collect {
            page = WavePage.EDIT
        }
    }
    // "app drawer" in this style is the full alphabetical list
    LaunchedEffect(drawerOpen) {
        if (drawerOpen) {
            vm.setDrawerOpen(false)
            openAll(false)
        }
    }
    // people are looked up while typing in the list
    LaunchedEffect(q, page, cfg.searchContacts) {
        if (page == WavePage.ALL && cfg.searchContacts) vm.updateSearchQuery(q)
    }
    LaunchedEffect(page, wantKeyboard) {
        if (page == WavePage.ALL && wantKeyboard) runCatching { searchFocus.requestFocus() }
    }

    // Back closes one thing at a time; the handler declared last wins
    BackHandler(enabled = page != WavePage.HOME) { goHome() }
    BackHandler(enabled = buttonMenu != null) { buttonMenu = null }
    BackHandler(enabled = widgetMenu != null) { widgetMenu = null }
    BackHandler(enabled = popup != null) { popup = null }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val waveMetrics = computeWaveLayoutMetrics(w.value, settings.iconSizePercent)
        val alphaPad = waveMetrics.alphabetSidePadDp.dp
        val oppPad = waveMetrics.oppositeSidePadDp.dp
        val startPad = if (cfg.alphabetOnLeft) alphaPad else oppPad
        val endPad = if (cfg.alphabetOnLeft) oppPad else alphaPad

        Box(
            Modifier
                .fillMaxSize()
                .homeGestures(vm, settings.gestures, onLongPress = { vm.setHomeMenuOpen(true) })
                .pointerInput(settings.gestures) {
                    detectSwipesOverChildren(
                        // a favourites list or unstacked widgets longer than the screen scroll instead
                        enabled = { page == WavePage.HOME && popup == null && buttonMenu == null && widgetMenu == null && favScroll.maxValue == 0 },
                        onSwipeUp = { vm.executeGesture(settings.gestures.swipeUp, "swipeUp") },
                        onSwipeDown = { x, y ->
                            if (x > 0.72f && y < 0.3f) vm.executeGesture(settings.gestures.swipeDownRightCorner, "swipeDownRightCorner")
                            else vm.executeGesture(settings.gestures.swipeDown, "swipeDown")
                        }
                    )
                }
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(start = startPad, end = endPad)
            ) {
                when (page) {
                    WavePage.HOME -> {
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val pageH = maxHeight
                            val pageHeightPx = with(LocalDensity.current) { pageH.roundToPx() }
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(favScroll)
                            ) {
                                Layout(
                                    content = {
                                        Column(Modifier.fillMaxWidth()) {
                                            Spacer(Modifier.height(waveMetrics.headerTopGapDp.dp))
                                            WaveHeader(telemetry, settings, look, vm)
                                        if (cfg.showMedia && media.hasSession) {
                                            WaveMediaStrip(
                                                media = media,
                                                look = look,
                                                vm = vm,
                                                modifier = Modifier.padding(top = 10.dp),
                                                telemetry = telemetry,
                                                showEarbudsBattery = !cfg.showBattery
                                            )
                                        }
                                        if (topWidgetIds.isNotEmpty()) {
                                            Spacer(Modifier.height(14.dp))
                                            WaveWidgetStack(
                                                widgetIds = topWidgetIds,
                                                settings = settings,
                                                vm = vm,
                                                modifier = Modifier.fillMaxWidth(),
                                                onWidgetMenu = { widget, rect ->
                                                    focusManager.clearFocus()
                                                    widgetMenu = widget.id to rect
                                                }
                                            )
                                        }
                                    }
                                    Column(
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 22.dp, bottom = 26.dp)
                                    ) {
                                        if (favourites.isEmpty()) {
                                            Text(
                                                "Slide on the letters at the edge to see all apps. Hold an app and choose Add to favourites.",
                                                color = Color(0xD9FFFFFF), fontSize = look.sp(14f), lineHeight = look.sp(19f), style = look.shadow,
                                                textAlign = if (look.right) TextAlign.End else TextAlign.Start,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        favourites.forEach { app ->
                                            key(app.key) {
                                                WaveRow(
                                                    app = app,
                                                    notes = byPackage[app.packageName].orEmpty(),
                                                    popupInfo = cfg.popupOf(app.key),
                                                    settings = settings,
                                                    look = look,
                                                    large = true,
                                                    iconSizeDp = waveMetrics.favIconDp,
                                                    onClick = { rect -> launchFromList(app, rect) },
                                                    onLongPress = { rect -> vm.showAppMenu(AppMenuRequest(app.key, rect)) },
                                                    onSwipe = { right, rect -> runSwipe(if (right) cfg.swipeRight else cfg.swipeLeft, app, rect) },
                                                    onOpenPopup = { rect -> openPopup(app, rect) },
                                                    screenTimeMs = telemetry.appScreenTimeMs[app.packageName] ?: 0L,
                                                    isNew = app.firstInstallTime > newSinceMs
                                                )
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { measurables, constraints ->
                                val w = constraints.maxWidth
                                val childConstraints = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
                                val topPlaceable = measurables[0].measure(childConstraints)
                                val favPlaceable = measurables[1].measure(childConstraints)
                                val contentTotal = topPlaceable.height + favPlaceable.height
                                val totalH = maxOf(pageHeightPx, contentTotal)
                                layout(w, totalH) {
                                    topPlaceable.placeRelative(0, 0)
                                    val favY = if (contentTotal < pageHeightPx) {
                                        topPlaceable.height + (pageHeightPx - topPlaceable.height - favPlaceable.height) / 2
                                    } else {
                                        topPlaceable.height
                                    }
                                    favPlaceable.placeRelative(0, favY)
                                }
                            }
                        }
                    }
                }

                WavePage.ALL -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ArrowBack, "Back to favourites", tint = Color.White,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { goHome() }
                                .padding(9.dp)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp)
                                .clip(CircleShape)
                                .background(Color(0x40000000))
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Icon(Icons.Rounded.Search, null, tint = Color(0xD9FFFFFF), modifier = Modifier.size(17.dp))
                            Box(
                                Modifier
                                    .weight(1f)
                                    .padding(start = 8.dp)
                            ) {
                                if (query.isEmpty()) {
                                    Text(
                                        if (cfg.searchContacts) "Search apps and people" else "Search apps",
                                        color = Color(0xB3FFFFFF), fontSize = 15.sp, fontFamily = look.font, maxLines = 1
                                    )
                                }
                                BasicTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp, fontFamily = look.font),
                                    cursorBrush = SolidColor(Color.White),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = {
                                        val first = shown.firstOrNull()
                                        val firstShortcut = shortcutHits.firstOrNull()
                                        if (q.isNotEmpty()) {
                                            when {
                                                first != null -> launchFromList(first)
                                                firstShortcut != null -> {
                                                    vm.startShortcut(firstShortcut)
                                                    goHome()
                                                }
                                                else -> vm.webSearch(q)
                                            }
                                        }
                                    }),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(searchFocus)
                                )
                            }
                            if (query.isNotEmpty()) {
                                Icon(
                                    Icons.Rounded.Close, "Clear", tint = Color.White,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .clickable { query = "" }
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "OmniHome Settings",
                            tint = Color.White,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0x40000000))
                                .clickable { vm.setSettingsOpen(true) }
                                .padding(9.dp)
                        )
                    }
                    val pageHits = remember(q) { matchLauncherPages(q) }
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .imePadding()
                    ) {
                        if (pageHits.isNotEmpty()) {
                            items(pageHits, key = { "#page_${it.kind}" }) { hit ->
                                WaveActionRow(hit.icon, hit.title, hit.subtitle, look) {
                                    executeLauncherPageHit(hit.kind, vm)
                                }
                            }
                        }
                        items(shown, key = { it.key }) { app ->
                            WaveRow(
                                app = app,
                                notes = byPackage[app.packageName].orEmpty(),
                                popupInfo = cfg.popupOf(app.key),
                                settings = settings,
                                look = look,
                                large = false,
                                iconSizeDp = waveMetrics.listIconDp,
                                onClick = { rect -> launchFromList(app, rect) },
                                onLongPress = { rect -> vm.showAppMenu(AppMenuRequest(app.key, rect)) },
                                onSwipe = { right, rect -> runSwipe(if (right) cfg.swipeRight else cfg.swipeLeft, app, rect) },
                                onOpenPopup = { rect -> openPopup(app, rect) },
                                screenTimeMs = telemetry.appScreenTimeMs[app.packageName] ?: 0L,
                                isNew = app.firstInstallTime > newSinceMs
                            )
                        }
                        if (q.isNotEmpty()) {
                            val mathRes = SmartMathEvaluator.evaluate(q)
                            if (mathRes != null) {
                                item(key = "#calc") {
                                    WaveActionRow(Icons.Rounded.Calculate, "${mathRes.expression} = ${mathRes.result}", "Calculator", look) {}
                                }
                            }
                            if (shortcutHits.isNotEmpty()) {
                                items(shortcutHits, key = { "#sc_${it.packageName}_${it.id}" }) { sc ->
                                    val appName = byPkgName[sc.packageName]?.displayName ?: sc.packageName
                                    WaveShortcutRow(sc, appName, look) {
                                        vm.startShortcut(sc)
                                        goHome()
                                    }
                                }
                            }
                            if (cfg.showSearchHiddenPrompt && q.length >= 2 && apps.any { it.isHidden && it.displayName.contains(q, ignoreCase = true) }) {
                                item(key = "#hidden_unlock") {
                                    WaveActionRow(Icons.Rounded.Lock, "Hidden app matches \"$q\"", "Tap to unlock vault", look) {
                                        vm.requestHiddenVault()
                                    }
                                }
                            }
                            if (cfg.searchContacts) {
                                if (!contactsAllowed) {
                                    item(key = "#contacts_permission") {
                                        WaveActionRow(Icons.Rounded.Person, "Allow contacts to find people", null, look) {
                                            vm.requestPermission("contacts")
                                        }
                                    }
                                } else {
                                    items(contacts, key = { c: ContactSearchResult -> "#contact_" + c.id }) { c ->
                                        WaveActionRow(Icons.Rounded.Person, c.name, c.phoneNumber, look) {
                                            vm.callContact(c.phoneNumber)
                                        }
                                    }
                                }
                            }
                            item(key = "#web") {
                                WaveActionRow(Icons.Rounded.Public, "Search the web for \"$q\"", null, look) { vm.webSearch(q) }
                            }
                            item(key = "#store") {
                                WaveActionRow(Icons.Rounded.Shop, "Look for \"$q\" in the app store", null, look) { vm.playStoreSearch(q) }
                            }
                        }
                    }
                }

                WavePage.EDIT -> {
                    WaveFavouritesEditor(
                        favourites = favourites,
                        settings = settings,
                        look = look,
                        vm = vm,
                        onDone = { goHome() },
                        onAdd = { addingFavourite = true }
                    )
                }
            }
        }

        if (page != WavePage.EDIT) {
            WaveAlphabet(
                letters = letters,
                active = activeLetter,
                touchY = touchY,
                onLeft = cfg.alphabetOnLeft,
                showBubble = cfg.letterBubble,
                accent = look.accent,
                font = look.font,
                onLetter = { letter, y ->
                    touchY = y
                    heldLetter = letter
                    if (letter != activeLetter) {
                        activeLetter = letter
                        if (cfg.letterHaptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (query.isNotEmpty()) query = ""
                        focusManager.clearFocus()
                        wantKeyboard = false
                        page = WavePage.ALL
                        firstIndex[letter]?.let { index -> scope.launch { listState.scrollToItem(index) } }
                    }
                },
                onRelease = {
                    val released = heldLetter
                    heldLetter = null
                    activeLetter = null
                    if (cfg.directAlphabetLaunch && released != null) {
                        visible.firstOrNull { letterOf(it) == released }?.let { launchFromList(it) }
                    }
                },
                modifier = Modifier
                    .align(if (cfg.alphabetOnLeft) Alignment.CenterStart else Alignment.CenterEnd)
                    .statusBarsPadding()
                    .navigationBarsPadding()
            )
        }

        if (cfg.showButton && page == WavePage.HOME) {
            val buttonBounds = remember { BoundsHolder() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(if (cfg.alphabetOnLeft) Alignment.BottomStart else Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 12.dp)
                    .size(42.dp)
                    .onGloballyPositioned { buttonBounds.rect = it.boundsInRoot() }
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = { tapButton(buttonBounds.rect) },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            buttonMenu = buttonBounds.rect
                        }
                    )
            ) {
                Box(
                    Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, look.accent, CircleShape)
                )
            }
        }

        val menuAnchor = buttonMenu
        if (menuAnchor != null) {
            WaveQuickMenu(
                anchor = menuAnchor,
                vm = vm,
                onDismiss = { buttonMenu = null },
                onSearch = { openAll(true) },
                onAllApps = { openAll(false) },
                onEditFavourites = { page = WavePage.EDIT }
            )
        }

        val wm = widgetMenu
        if (wm != null) {
            WaveWidgetMenu(
                widgetId = wm.first,
                anchor = wm.second,
                settings = settings,
                vm = vm,
                onDismiss = { widgetMenu = null }
            )
        }

        val request = popup
        val popupApp = request?.let { appMap[it.appKey] }
        if (request != null && popupApp != null) {
            WaveAppPopup(
                app = popupApp,
                anchor = request.anchor,
                notes = byPackage[popupApp.packageName].orEmpty(),
                settings = settings,
                appMap = appMap,
                look = look,
                vm = vm,
                onDismiss = { popup = null },
                onEditPopup = {
                    popup = null
                    editingPopupKey = popupApp.key
                }
            )
        }

        val editingApp = editingPopupKey?.let { appMap[it] }
        if (editingApp != null) {
            WavePopupEditor(
                app = editingApp,
                settings = settings,
                apps = visible,
                vm = vm,
                onDismiss = { editingPopupKey = null }
            )
        }

        if (addingFavourite) {
            AppPickerDialog(
                title = "Add to favourites",
                apps = visible.filter { it.key !in settings.niagaraFavorites },
                vm = vm,
                onDismiss = { addingFavourite = false },
                onPick = {
                    vm.addAppToHome(HomeMode.WAVE, it.key)
                    addingFavourite = false
                }
            )
        }
        }
    }
}

/** A shortcut match inside Wave search results. */
@Composable
private fun WaveShortcutRow(shortcut: ShortcutEntry, appName: String, look: WaveLook, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = when {
            look.center -> Arrangement.Center
            look.right -> Arrangement.End
            else -> Arrangement.Start
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(vertical = 9.dp)
    ) {
        val scIcon = shortcut.icon
        if (!look.right) {
            if (scIcon != null) {
                Image(scIcon, null, modifier = Modifier.size(28.dp).clip(CircleShape))
            } else {
                Icon(Icons.Rounded.Bolt, null, tint = look.accent, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(16.dp))
        }
        Column(
            horizontalAlignment = if (look.right) Alignment.End else Alignment.Start,
            modifier = Modifier.weight(1f)
        ) {
            Text(
                shortcut.label, color = Color.White, fontSize = look.sp(16f), fontWeight = FontWeight.Medium,
                style = look.shadow, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                "Shortcut • $appName", color = Color(0xD9FFFFFF), fontSize = look.sp(13f),
                style = look.shadow, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (look.right) {
            Spacer(Modifier.width(16.dp))
            if (scIcon != null) {
                Image(scIcon, null, modifier = Modifier.size(28.dp).clip(CircleShape))
            } else {
                Icon(Icons.Rounded.Bolt, null, tint = look.accent, modifier = Modifier.size(26.dp))
            }
        }
    }
}

/** A row in the search results that is not an app: a person, the web, the app store. */
@Composable
private fun WaveActionRow(icon: ImageVector, title: String, subtitle: String?, look: WaveLook, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = when {
            look.center -> Arrangement.Center
            look.right -> Arrangement.End
            else -> Arrangement.Start
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(vertical = 9.dp)
    ) {
        if (!look.right) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(16.dp))
        }
        Column(
            horizontalAlignment = if (look.right) Alignment.End else Alignment.Start,
            modifier = Modifier.weight(1f)
        ) {
            Text(
                title, color = Color.White, fontSize = look.sp(16f), fontWeight = FontWeight.Medium,
                style = look.shadow, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle, color = Color(0xD9FFFFFF), fontSize = look.sp(13f),
                    style = look.shadow, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (look.right) {
            Spacer(Modifier.width(16.dp))
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
    }
}

/**
 * One app in the list. Tap opens it, hold opens the menu, a sideways swipe runs
 * the action chosen in the settings (by default the pop-up with notifications, folder, widget and shortcuts).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WaveRow(
    app: AppEntry,
    notes: List<NotificationPreview>,
    popupInfo: WavePopup?,
    settings: LauncherSettings,
    look: WaveLook,
    large: Boolean,
    iconSizeDp: Float = (if (large) 42f else 38f) * settings.iconSizePercent.coerceIn(70, 140) / 100f,
    onClick: (Rect) -> Unit,
    onLongPress: (Rect) -> Unit,
    onSwipe: (right: Boolean, rect: Rect) -> Unit,
    onOpenPopup: (Rect) -> Unit,
    screenTimeMs: Long = 0L,
    isNew: Boolean = false
) {
    val haptics = LocalHapticFeedback.current
    val tokens = LocalOmniTokens.current
    val bounds = remember { BoundsHolder() }
    val iconBounds = remember { BoundsHolder() }
    val cfg = settings.wave
    val latestSwipe by rememberUpdatedState(onSwipe)
    var dragX by remember { mutableFloatStateOf(0f) }
    val shownX by animateFloatAsState(dragX, label = "rowSlide")
    val iconSize = iconSizeDp
    val align = when {
        look.center -> Alignment.CenterHorizontally
        look.right -> Alignment.End
        else -> Alignment.Start
    }
    val showShortcutMark = popupInfo != null && !popupInfo.shortcutId.isNullOrBlank() &&
        (cfg.swipeRight == WaveSwipeAction.SHORTCUT || cfg.swipeLeft == WaveSwipeAction.SHORTCUT)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .pointerInput(app.key) {
                val limit = 56.dp.toPx()
                val trigger = 44.dp.toPx()
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        val moved = total
                        total = 0f
                        dragX = 0f
                        if (moved > trigger) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestSwipe(true, bounds.rect)
                        } else if (moved < -trigger) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestSwipe(false, bounds.rect)
                        }
                    },
                    onDragCancel = {
                        total = 0f
                        dragX = 0f
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        total += amount
                        dragX = total.coerceIn(-limit, limit)
                    }
                )
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    val launchRect = if (iconBounds.rect.width > 4f) iconBounds.rect else bounds.rect
                    onClick(launchRect)
                },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress(bounds.rect)
                }
            )
            .offset { IntOffset(shownX.roundToInt(), 0) }
            .padding(vertical = if (large) look.rowGap else (look.rowGap.value * 0.78f).dp)
    ) {
        if (settings.waveShowIcons && !look.right) {
            Box(
                modifier = Modifier
                    .trackIconBounds(app.key)
                    .onGloballyPositioned { if (it.isAttached) iconBounds.rect = it.boundsInRoot() }
            ) {
                WaveIcon(app, iconSize.dp, iconShapeToCompose(settings.iconShape), look.iconFilter, iconLook = look.iconLook)
                if (isNew) {
                    Box(
                        Modifier
                            .align(Alignment.TopStart)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(tokens.accentSecondary)
                            .border(1.dp, Color(0xCC0B0D14), CircleShape)
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
        }
        Column(horizontalAlignment = align, modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (look.right) RowMarks(app, notes, popupInfo, look, before = true, isNew = !settings.waveShowIcons && isNew, showShortcutMark = showShortcutMark)
                Text(
                    app.displayName,
                    color = Color.White,
                    fontSize = look.sp(if (large) 21f else 18f),
                    fontWeight = FontWeight.Medium,
                    style = look.shadow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (cfg.showScreenTime && screenTimeMs >= 60_000L) {
                    val mins = (screenTimeMs / 60_000L).toInt()
                    val label = if (mins >= 60) "${mins / 60}h ${mins % 60}m" else "${mins}m"
                    Spacer(Modifier.width(6.dp))
                    Text(label, color = Color(0x99FFFFFF), fontSize = look.sp(11f), style = look.shadow)
                }
                if (!look.right) RowMarks(app, notes, popupInfo, look, before = false, isNew = !settings.waveShowIcons && isNew, showShortcutMark = showShortcutMark)
            }
            if (notes.isNotEmpty() && !settings.minimalDotsInWaveMode) {
                val line = notificationLine(notes, cfg.notificationSummaries, settings.hideNotificationPreviews)
                if (line.isNotBlank()) {
                    Text(
                        line,
                        color = Color(0xD9FFFFFF),
                        fontSize = look.sp(13f),
                        style = look.shadow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            // several notifications open the pop-up, a single one opens itself
                            if (notes.size > 1) onOpenPopup(bounds.rect)
                            else if (!OmniNotificationListenerService.openNotification(notes.first().key)) onClick(bounds.rect)
                        }
                    )
                }
            }
        }
        if (settings.waveShowIcons && look.right) {
            Spacer(Modifier.width(16.dp))
            Box(
                modifier = Modifier
                    .trackIconBounds(app.key)
                    .onGloballyPositioned { if (it.isAttached) iconBounds.rect = it.boundsInRoot() }
            ) {
                WaveIcon(app, iconSize.dp, iconShapeToCompose(settings.iconShape), look.iconFilter, iconLook = look.iconLook)
                if (isNew) {
                    Box(
                        Modifier
                            .align(Alignment.TopStart)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(tokens.accentSecondary)
                            .border(1.dp, Color(0xCC0B0D14), CircleShape)
                    )
                }
            }
        }
    }
}

/** Small marks beside a name: new-app dot, unread dot with a count, and what its pop-up holds. */
@Composable
private fun RowMarks(
    app: AppEntry,
    notes: List<NotificationPreview>,
    popupInfo: WavePopup?,
    look: WaveLook,
    before: Boolean,
    isNew: Boolean = false,
    showShortcutMark: Boolean = false
) {
    val pad = if (before) Modifier.padding(end = 8.dp) else Modifier.padding(start = 8.dp)
    if (isNew) {
        Box(
            pad
                .size(7.dp)
                .clip(CircleShape)
                .background(LocalOmniTokens.current.accentSecondary)
        )
    }
    val count = maxOf(notes.size, if (notes.isEmpty()) 0 else app.badgeCount)
    if (count > 0) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = pad) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(look.accent)
            )
            if (count > 1) {
                Text(
                    " $count", color = look.accent, fontSize = look.sp(12f),
                    fontWeight = FontWeight.Bold, style = look.shadow, maxLines = 1
                )
            }
        }
    }
    if (popupInfo != null && popupInfo.folderKeys.isNotEmpty()) {
        Icon(Icons.Rounded.Folder, "Has a folder", tint = Color(0xB3FFFFFF), modifier = pad.size(15.dp))
    }
    if (popupInfo != null && popupInfo.widgetId != null) {
        Icon(Icons.Rounded.Widgets, "Has a widget", tint = Color(0xB3FFFFFF), modifier = pad.size(15.dp))
    }
    if (showShortcutMark) {
        Icon(Icons.Rounded.Bolt, "Has a swipe shortcut", tint = Color(0xB3FFFFFF), modifier = pad.size(14.dp))
    }
}
