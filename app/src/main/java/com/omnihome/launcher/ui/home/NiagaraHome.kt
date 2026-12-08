package com.omnihome.launcher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.AppMenuRequest
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.MediaPlaybackState
import com.omnihome.launcher.data.model.NotificationPreview
import com.omnihome.launcher.data.model.SystemTelemetry
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.BoundsHolder
import com.omnihome.launcher.ui.components.LabelShadow
import com.omnihome.launcher.ui.components.detectSwipesOverChildren
import com.omnihome.launcher.ui.components.homeGestures
import com.omnihome.launcher.ui.theme.iconShapeToCompose
import com.omnihome.launcher.ui.widgets.weatherIcon
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

private fun letterOf(app: AppEntry): Char {
    val c = app.displayName.trim().firstOrNull()?.uppercaseChar() ?: '#'
    return if (c in 'A'..'Z') c else '#'
}

/**
 * Niagara style: a short list of favourites you can reach with one thumb,
 * every other app one slide away on the alphabet at the right edge,
 * and notifications shown right next to the app they belong to.
 */
@Composable
fun NiagaraHome(vm: MainViewModel, settings: LauncherSettings, appMap: Map<String, AppEntry>, apps: List<AppEntry>) {
    val telemetry by vm.telemetry.collectAsState()
    val media by vm.mediaState.collectAsState()
    val notifications by vm.notifications.collectAsState()
    val drawerOpen by vm.isDrawerOpen.collectAsState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()

    val visible = remember(apps) { apps.filter { !it.isHidden }.sortedWith(compareBy({ letterOf(it) == '#' }, { it.displayName.lowercase() })) }
    val letters = remember(visible) { visible.map { letterOf(it) }.distinct() }
    val firstIndex = remember(visible) {
        val map = HashMap<Char, Int>()
        visible.forEachIndexed { i, a -> map.getOrPut(letterOf(a)) { i } }
        map
    }
    val favourites = remember(settings.niagaraFavorites, appMap) { settings.niagaraFavorites.mapNotNull { appMap[it] } }
    val latestByPackage = remember(notifications) {
        val map = HashMap<String, NotificationPreview>()
        notifications.forEach { n -> map.getOrPut(n.packageName) { n } }
        map
    }

    var showAll by remember { mutableStateOf(false) }
    var activeLetter by remember { mutableStateOf<Char?>(null) }
    var touchY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) { vm.homeEvents.collect { showAll = false } }
    // "app drawer" in this style is the full alphabetical list
    LaunchedEffect(drawerOpen) {
        if (drawerOpen) {
            vm.setDrawerOpen(false)
            showAll = true
        }
    }
    BackHandler(enabled = showAll) { showAll = false }

    Box(
        Modifier
            .fillMaxSize()
            .homeGestures(vm, settings.gestures, onLongPress = { vm.setHomeMenuOpen(true) })
            .pointerInput(settings.gestures) {
                detectSwipesOverChildren(
                    enabled = { !showAll },
                    onSwipeUp = { vm.executeGesture(settings.gestures.swipeUp) },
                    onSwipeDown = { x, y ->
                        if (x > 0.72f && y < 0.3f) vm.executeGesture(settings.gestures.swipeDownRightCorner)
                        else vm.executeGesture(settings.gestures.swipeDown)
                    }
                )
            }
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 30.dp, end = 58.dp)
        ) {
            if (!showAll) {
                Spacer(Modifier.height(34.dp))
                NiagaraHeader(telemetry, media, vm)
                if (settings.niagaraWidgetIds.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    WidgetColumn(settings.niagaraWidgetIds.take(2), settings, vm, Modifier.fillMaxWidth())
                }
                Spacer(Modifier.weight(1f))
                if (favourites.isEmpty()) {
                    Text(
                        "Slide on the letters at the right edge to see all apps. Hold an app and choose Add to favourites.",
                        color = Color(0xD9FFFFFF), fontSize = 14.sp, lineHeight = 19.sp, style = TextStyle(shadow = LabelShadow)
                    )
                }
                favourites.forEach { app ->
                    key(app.key) {
                        NiagaraRow(app, latestByPackage[app.packageName], settings, vm, large = true)
                    }
                }
                Spacer(Modifier.weight(0.55f))
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .clip(CircleShape)
                        .clickable { showAll = false }
                        .padding(end = 12.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Icon(Icons.Rounded.ArrowBack, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("  Favourites", color = Color.White, fontSize = 14.sp, style = TextStyle(shadow = LabelShadow))
                }
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(visible, key = { it.key }) { app ->
                        NiagaraRow(app, latestByPackage[app.packageName], settings, vm, large = false)
                    }
                }
            }
        }

        NiagaraWave(
            letters = letters,
            active = activeLetter,
            touchY = touchY,
            onLetter = { letter, y ->
                touchY = y
                if (letter != activeLetter) {
                    activeLetter = letter
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showAll = true
                    firstIndex[letter]?.let { index -> scope.launch { listState.scrollToItem(index) } }
                }
            },
            onRelease = { activeLetter = null },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .statusBarsPadding()
                .navigationBarsPadding()
        )
    }
}

@Composable
private fun NiagaraHeader(t: SystemTelemetry, media: MediaPlaybackState, vm: MainViewModel) {
    val shadow = TextStyle(shadow = LabelShadow)
    val plain = remember { MutableInteractionSource() }
    Column {
        Text(
            "${t.dayOfWeek}, ${t.dayOfMonth} ${t.monthName}",
            color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium, style = shadow,
            modifier = Modifier.clickable(interactionSource = plain, indication = null) { vm.openCalendarApp() }
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.clickable(interactionSource = plain, indication = null) { vm.openClockApp() }
        ) {
            Text(t.timeText, color = Color.White, fontSize = 52.sp, lineHeight = 56.sp, fontWeight = FontWeight.Light, style = shadow)
            if (t.amPm.isNotBlank()) {
                Text(t.amPm, color = Color.White, fontSize = 15.sp, style = shadow, modifier = Modifier.padding(start = 5.dp, bottom = 10.dp))
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable(interactionSource = plain, indication = null) {
                if (t.weatherLoaded) vm.telemetryProvider.refreshWeatherAsync(force = true) else vm.requestPermission("location")
            }
        ) {
            if (t.weatherLoaded) {
                Icon(weatherIcon(t.weatherCode), null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text("  ${t.weatherTempC}° ${t.weatherCondition}", color = Color.White, fontSize = 14.sp, style = shadow)
            } else {
                Text("Tap for weather", color = Color(0xD9FFFFFF), fontSize = 14.sp, style = shadow)
            }
            Text("   •   ${t.batteryPercent}%" + if (t.isCharging) " charging" else "", color = Color(0xD9FFFFFF), fontSize = 14.sp, style = shadow)
        }
        if (t.calendarPermission && t.nextCalendarEvent.isNotBlank() && t.nextCalendarEvent != "No upcoming events") {
            Text(
                t.nextCalendarEvent,
                color = Color(0xD9FFFFFF), fontSize = 14.sp, style = shadow, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
        if (media.hasSession) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                Icon(
                    if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", tint = Color.White,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0x33FFFFFF))
                        .clickable { OmniNotificationListenerService.togglePlayPause() }
                        .padding(6.dp)
                )
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                        .clickable(interactionSource = plain, indication = null) { media.packageName?.let { vm.launchPackage(it) } }
                ) {
                    Text(media.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, style = shadow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (media.artist.isNotBlank()) {
                        Text(media.artist, color = Color(0xCCFFFFFF), fontSize = 12.sp, style = shadow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Icon(
                    Icons.Rounded.SkipNext, "Next", tint = Color.White,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable { OmniNotificationListenerService.skipNext() }
                        .padding(5.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NiagaraRow(
    app: AppEntry,
    notification: NotificationPreview?,
    settings: LauncherSettings,
    vm: MainViewModel,
    large: Boolean
) {
    val haptics = LocalHapticFeedback.current
    val bounds = remember { BoundsHolder() }
    val shadow = TextStyle(shadow = LabelShadow)
    val openMenu = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        vm.showAppMenu(AppMenuRequest(app.key, bounds.rect))
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .pointerInput(app.key) {
                // a sideways swipe on the name opens its shortcuts and notifications
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (abs(total) > 60.dp.toPx()) openMenu() },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        total += amount
                    }
                )
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { vm.launchApp(app) },
                onLongClick = openMenu
            )
            .padding(vertical = if (large) 9.dp else 7.dp)
    ) {
        if (settings.waveShowIcons) {
            AppIconImage(app, if (large) 42.dp else 38.dp, iconShapeToCompose(settings.iconShape))
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    app.displayName,
                    color = Color.White,
                    fontSize = if (large) 21.sp else 18.sp,
                    fontWeight = FontWeight.Medium,
                    style = shadow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (app.badgeCount > 0) {
                    Box(
                        Modifier
                            .padding(start = 8.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFD60A))
                    )
                }
            }
            if (notification != null && !settings.minimalDotsInWaveMode) {
                val line = listOf(notification.title, notification.text).filter { it.isNotBlank() }.joinToString(": ")
                if (line.isNotBlank()) {
                    Text(
                        line,
                        color = Color(0xD9FFFFFF),
                        fontSize = 13.sp,
                        style = shadow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            if (!OmniNotificationListenerService.openNotification(notification.key)) vm.launchApp(app)
                        }
                    )
                }
            }
        }
    }
}

/** The alphabet on the right edge. Letters near the finger bulge out towards it. */
@Composable
private fun NiagaraWave(
    letters: List<Char>,
    active: Char?,
    touchY: Float,
    onLetter: (Char, Float) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (letters.isEmpty()) return
    val density = LocalDensity.current
    val bump by animateFloatAsState(if (active != null) 1f else 0f, label = "wave")
    val latestOnLetter by rememberUpdatedState(onLetter)
    val latestOnRelease by rememberUpdatedState(onRelease)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight(0.74f)
            .width(52.dp)
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    fun pick(y: Float) {
                        val index = ((y / size.height.coerceAtLeast(1)) * letters.size).toInt().coerceIn(0, letters.lastIndex)
                        latestOnLetter(letters[index], y)
                    }
                    pick(down.position.y)
                    while (true) {
                        val event = awaitPointerEvent()
                        val p = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!p.pressed) break
                        p.consume()
                        pick(p.position.y)
                    }
                    latestOnRelease()
                }
            }
    ) {
        val h = constraints.maxHeight.toFloat()
        val reach = with(density) { 54.dp.toPx() }
        val rightPad = with(density) { 16.dp.toPx() }
        val half = with(density) { 9.dp.toPx() }
        letters.forEachIndexed { i, c ->
            val cy = (i + 0.5f) / letters.size * h
            val d = abs(cy - touchY) / (h * 0.13f)
            val push = bump * exp(-d * d) * reach
            val isActive = c == active
            Text(
                text = c.toString(),
                color = Color.White.copy(alpha = if (isActive) 1f else 0.78f),
                fontSize = if (isActive) 19.sp else 11.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                style = TextStyle(shadow = LabelShadow),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(-(push + rightPad).roundToInt(), (cy - half).roundToInt()) }
            )
        }
    }
}
