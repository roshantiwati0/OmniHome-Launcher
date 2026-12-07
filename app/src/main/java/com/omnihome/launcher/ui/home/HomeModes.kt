package com.omnihome.launcher.ui.home

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.components.AppIconView
import com.omnihome.launcher.ui.components.FolderPreviewTile
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.omniGlassCard
import kotlinx.coroutines.launch

/**
 * MODE 1: Nova-style Classic Grid Mode
 * Custom grid rows/columns, folders, widgets, multi-page home + scrollable dock.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GridModeView(
    apps: List<AppEntry>,
    settings: LauncherSettings,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    appWidgetManager: AppWidgetManager,
    appWidgetHost: AppWidgetHost,
    editMode: Boolean,
    onToggleEditMode: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onSwipeUpApp: (AppEntry) -> Unit,
    onOpenFolder: (HomeFolder) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenStudio: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleDock: (String) -> Unit,
    onToggleHidden: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onRenameApp: (String, String) -> Unit,
    onUninstallApp: (AppEntry) -> Unit,
    onRemoveWidget: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onAddTodo: (String) -> Unit,
    onTapAction: (GestureAction, String?) -> Unit,
    onOpenMediaApp: (String?) -> Unit
) {
    val tokens = LocalOmniTokens.current
    val visibleApps = remember(apps) { apps.filter { !it.isHidden && !it.isInDock } }
    val perPage = (settings.gridColumns * (settings.gridRows - 2)).coerceAtLeast(8)
    val pageCount = ((visibleApps.size + perPage - 1) / perPage).coerceIn(1, 5)
    val pagerState = rememberPagerState(pageCount = { pageCount })

    Column(modifier = Modifier.fillMaxSize()) {
        // Quick Search & Edit Pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .omniGlassCard(20.dp, 0.55f)
                    .clickable(onClick = onOpenSearch)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Search, null, tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Search apps, math, contacts...", color = tokens.textSecondary, fontSize = 13.sp)
            }
            IconButton(
                onClick = onToggleEditMode,
                modifier = Modifier
                    .size(40.dp)
                    .omniGlassCard(14.dp, 0.55f)
            ) {
                Icon(if (editMode) Icons.Rounded.Done else Icons.Rounded.Edit, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onOpenStudio,
                modifier = Modifier
                    .size(40.dp)
                    .omniGlassCard(14.dp, 0.55f)
            ) {
                Icon(Icons.Rounded.Widgets, null, tint = tokens.accentSecondary, modifier = Modifier.size(18.dp))
            }
        }

        // Paged Home Content
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f)
        ) { page ->
            val pageApps = visibleApps.drop(page * perPage).take(perPage)
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (page == 0) {
                    items(settings.homeWidgets, key = { it.id }) { placement ->
                        HomeWidgetPlacementItem(
                            placement = placement,
                            settings = settings,
                            telemetry = telemetry,
                            media = media,
                            appWidgetManager = appWidgetManager,
                            appWidgetHost = appWidgetHost,
                            editMode = editMode,
                            onRemove = { onRemoveWidget(placement.id) },
                            onToggleTodo = onToggleTodo,
                            onAddTodo = onAddTodo,
                            onTapAction = onTapAction,
                            onOpenMediaApp = onOpenMediaApp
                        )
                    }
                    if (settings.folders.isNotEmpty()) {
                        item {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                settings.folders.forEach { fld ->
                                    FolderPreviewTile(folder = fld, allApps = apps, onClick = { onOpenFolder(fld) })
                                }
                            }
                        }
                    }
                }

                // App Grid Rows
                val rows = pageApps.chunked(settings.gridColumns)
                items(rows) { rowApps ->
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowApps.forEach { app ->
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                AppIconView(
                                    app = app,
                                    iconShape = settings.iconShape,
                                    badgeStyle = settings.badgeStyle,
                                    showLabel = settings.showAppLabels,
                                    jiggleMode = editMode,
                                    onTap = { onLaunchApp(app) },
                                    onSwipeUp = { onSwipeUpApp(app) },
                                    onToggleFavorite = { onToggleFavorite(app.packageName) },
                                    onToggleDock = { onToggleDock(app.packageName) },
                                    onToggleHidden = { onToggleHidden(app.packageName) },
                                    onToggleLock = { onToggleLock(app.packageName) },
                                    onRename = { onRenameApp(app.packageName, it) },
                                    onUninstall = { onUninstallApp(app) }
                                )
                            }
                        }
                        repeat(settings.gridColumns - rowApps.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Page Dots
        Row(
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            repeat(pageCount) { idx ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .size(if (pagerState.currentPage == idx) 8.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (pagerState.currentPage == idx) Color.White else Color(0x55FFFFFF))
                )
            }
        }

        // Multi-Page Scrollable Dock
        ScrollableGlassDock(
            apps = apps,
            settings = settings,
            jiggleMode = editMode,
            onLaunchApp = onLaunchApp,
            onSwipeUpApp = onSwipeUpApp,
            onToggleFavorite = onToggleFavorite,
            onToggleDock = onToggleDock,
            onToggleHidden = onToggleHidden,
            onToggleLock = onToggleLock,
            onRenameApp = onRenameApp,
            onUninstallApp = onUninstallApp
        )
    }
}

/**
 * MODE 2: Smart Launcher 6 Mode
 * Ambient Clock, Frosted Smart Search, Auto-Categorized App Cards & Tabs.
 */
@Composable
fun SmartModeView(
    apps: List<AppEntry>,
    settings: LauncherSettings,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    onLaunchApp: (AppEntry) -> Unit,
    onSwipeUpApp: (AppEntry) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenStudio: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleDock: (String) -> Unit,
    onToggleHidden: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onRenameApp: (String, String) -> Unit,
    onUninstallApp: (AppEntry) -> Unit
) {
    val tokens = LocalOmniTokens.current
    val visibleApps = remember(apps) { apps.filter { !it.isHidden } }
    val categorized = remember(visibleApps) { visibleApps.groupBy { it.category } }
    var selectedCategory by remember { mutableStateOf(AppCategory.COMMUNICATION) }
    val activeCats = remember(categorized) { categorized.keys.toList() }

    LaunchedEffect(activeCats) {
        if (activeCats.isNotEmpty() && !categorized.containsKey(selectedCategory)) {
            selectedCategory = activeCats.first()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Ambient Clock + Weather
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 10.dp)
        ) {
            Text(telemetry.timeText, color = Color.White, fontSize = 54.sp, fontWeight = FontWeight.ExtraLight)
            Text(
                "${telemetry.dateText}  •  ${telemetry.weatherTempC}°C ${telemetry.weatherCondition}  •  ${telemetry.batteryPercent}%",
                color = tokens.textSecondary,
                fontSize = 12.sp
            )
        }

        // Frosted Smart Search Pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .omniGlassCard(24.dp, 0.62f)
                .clickable(onClick = onOpenSearch)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = tokens.accentSecondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text("Smart Search: apps, contacts, math, web...", color = tokens.textSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.Widgets, null, tint = Color.White, modifier = Modifier.size(18.dp).clickable(onClick = onOpenStudio))
        }

        Spacer(Modifier.height(12.dp))

        // Quick Favorites Strip (Arch / Flower inspired)
        val favs = visibleApps.filter { it.isFavorite }.ifEmpty { visibleApps.take(5) }
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier
                .fillMaxWidth()
                .omniGlassCard(22.dp, 0.52f)
                .padding(vertical = 10.dp, horizontal = 6.dp)
        ) {
            favs.take(5).forEach { app ->
                AppIconView(
                    app = app,
                    iconShape = settings.iconShape,
                    badgeStyle = settings.badgeStyle,
                    showLabel = false,
                    iconSize = 46.dp,
                    onTap = { onLaunchApp(app) },
                    onSwipeUp = { onSwipeUpApp(app) },
                    onToggleFavorite = { onToggleFavorite(app.packageName) },
                    onToggleDock = { onToggleDock(app.packageName) },
                    onToggleHidden = { onToggleHidden(app.packageName) },
                    onToggleLock = { onToggleLock(app.packageName) },
                    onRename = { onRenameApp(app.packageName, it) },
                    onUninstall = { onUninstallApp(app) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Category Chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            activeCats.forEach { cat ->
                val isSel = cat == selectedCategory
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSel) tokens.accent else Color(0x24FFFFFF))
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(cat.title, color = Color.White, fontSize = 12.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Categorized Apps Card
        val catApps = categorized[selectedCategory].orEmpty()
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(12.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .omniGlassCard(26.dp, 0.5f)
        ) {
            items(catApps, key = { it.packageName }) { app ->
                AppIconView(
                    app = app,
                    iconShape = settings.iconShape,
                    badgeStyle = settings.badgeStyle,
                    showLabel = settings.showAppLabels,
                    onTap = { onLaunchApp(app) },
                    onSwipeUp = { onSwipeUpApp(app) },
                    onToggleFavorite = { onToggleFavorite(app.packageName) },
                    onToggleDock = { onToggleDock(app.packageName) },
                    onToggleHidden = { onToggleHidden(app.packageName) },
                    onToggleLock = { onToggleLock(app.packageName) },
                    onRename = { onRenameApp(app.packageName, it) },
                    onUninstall = { onUninstallApp(app) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

/**
 * MODE 3: Niagara Minimal Wave Mode
 * Contextual top media/weather card, vertical favorites, inline notifications + quick reply,
 * and glowing right-edge A-Z Alphabet Wave Scroller.
 */
@Composable
fun WaveModeView(
    apps: List<AppEntry>,
    notifications: List<NotificationPreview>,
    settings: LauncherSettings,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    onLaunchApp: (AppEntry) -> Unit,
    onSwipeRightApp: (AppEntry) -> Unit,
    onOpenSearch: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleDock: (String) -> Unit,
    onToggleHidden: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onRenameApp: (String, String) -> Unit,
    onUninstallApp: (AppEntry) -> Unit
) {
    val tokens = LocalOmniTokens.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val visibleApps = remember(apps) { apps.filter { !it.isHidden } }
    val favorites = remember(visibleApps) {
        visibleApps.filter { it.isFavorite }.ifEmpty { visibleApps.take(7) }
    }
    val alphabet = remember { ('A'..'Z').toList() }
    var activeLetter by remember { mutableStateOf<Char?>(null) }

    val displayedApps = remember(activeLetter, visibleApps, favorites) {
        if (activeLetter == null) favorites
        else visibleApps.filter { it.displayName.uppercase().startsWith(activeLetter!!) }
            .ifEmpty { visibleApps }
    }

    var replyTargetKey by remember { mutableStateOf<String?>(null) }
    var replyDraft by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Left/Main Content Column
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 20.dp, end = 48.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Contextual Header (Clock + Weather + Calendar + Media)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(telemetry.timeText, color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Light)
                        Text(
                            "${telemetry.dateText} • ${telemetry.weatherTempC}°C ${telemetry.weatherCondition} • ${telemetry.nextCalendarEvent}",
                            color = tokens.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (media.isPlaying) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .omniGlassCard(18.dp, 0.58f)
                                    .padding(10.dp)
                            ) {
                                Icon(Icons.Rounded.MusicNote, null, tint = tokens.accentSecondary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(media.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(media.artist, color = tokens.textSecondary, fontSize = 11.sp, maxLines = 1)
                                }
                                IconButton(onClick = { OmniNotificationListenerService.togglePlayPause() }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Pause, null, tint = Color.White)
                                }
                                IconButton(onClick = { OmniNotificationListenerService.skipNext() }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.SkipNext, null, tint = Color.White)
                                }
                            }
                        }
                    }
                }

                if (activeLetter != null) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Filter: $activeLetter", color = tokens.accentSecondary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            TextButton(onClick = { activeLetter = null }) { Text("Back to Favorites") }
                        }
                    }
                }

                // Vertical Niagara App List + Inline Notifications
                items(displayedApps, key = { it.packageName }) { app ->
                    val notif = notifications.firstOrNull { it.packageName == app.packageName }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onLaunchApp(app) }
                            .padding(vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIconView(
                                app = app,
                                iconShape = settings.iconShape,
                                badgeStyle = BadgeStyle.NONE,
                                showLabel = false,
                                iconSize = 38.dp,
                                minimalDot = settings.minimalDotsInWaveMode,
                                onTap = { onLaunchApp(app) },
                                onSwipeUp = { onSwipeRightApp(app) },
                                onToggleFavorite = { onToggleFavorite(app.packageName) },
                                onToggleDock = { onToggleDock(app.packageName) },
                                onToggleHidden = { onToggleHidden(app.packageName) },
                                onToggleLock = { onToggleLock(app.packageName) },
                                onRename = { onRenameApp(app.packageName, it) },
                                onUninstall = { onUninstallApp(app) }
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = app.displayName,
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onSwipeRightApp(app) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.ChevronRight, null, tint = tokens.textSecondary)
                            }
                        }

                        // Inline Notification Preview + Direct Reply
                        if (notif != null) {
                            Column(
                                modifier = Modifier
                                    .padding(start = 50.dp, top = 4.dp)
                                    .fillMaxWidth()
                                    .omniGlassCard(14.dp, 0.55f)
                                    .padding(10.dp)
                            ) {
                                Text(notif.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(notif.text, color = tokens.textSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                                    if (notif.canReply) {
                                        Text(
                                            "Reply",
                                            color = tokens.accentSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable {
                                                replyTargetKey = if (replyTargetKey == notif.key) null else notif.key
                                            }
                                        )
                                    }
                                    Text(
                                        "Dismiss",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 11.sp,
                                        modifier = Modifier.clickable {
                                            OmniNotificationListenerService.dismissNotification(notif.key)
                                        }
                                    )
                                }
                                if (replyTargetKey == notif.key) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                                        OutlinedTextField(
                                            value = replyDraft,
                                            onValueChange = { replyDraft = it },
                                            placeholder = { Text("Quick reply...", fontSize = 11.sp) },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = {
                                            if (replyDraft.isNotBlank()) {
                                                OmniNotificationListenerService.sendInlineReply(notif.key, replyDraft)
                                                replyDraft = ""
                                                replyTargetKey = null
                                            }
                                        }) {
                                            Icon(Icons.Rounded.Send, null, tint = tokens.accentSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    FilledTonalButton(onClick = onOpenSearch, modifier = Modifier.padding(top = 8.dp)) {
                        Icon(Icons.Rounded.Search, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Search All Apps")
                    }
                }
            }
        }

        // Right-Edge A-Z Alphabet Wave Scroller
        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(42.dp)
                .fillMaxHeight(0.76f)
                .padding(end = 6.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = { },
                        onDrag = { change, _ ->
                            change.consume()
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val idx = ((change.position.y / h) * alphabet.size).toInt().coerceIn(0, alphabet.lastIndex)
                            activeLetter = alphabet[idx]
                            scope.launch { listState.scrollToItem(0) }
                        }
                    )
                }
        ) {
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize()
            ) {
                alphabet.forEach { ch ->
                    val selected = activeLetter == ch
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(if (selected) 24.dp else 16.dp)
                            .offset(x = if (selected) (-12).dp else 0.dp)
                            .clip(CircleShape)
                            .background(if (selected) tokens.accentSecondary else Color.Transparent)
                            .clickable {
                                activeLetter = if (activeLetter == ch) null else ch
                            }
                    ) {
                        Text(
                            text = ch.toString(),
                            color = if (selected) Color(0xFF042F2E) else tokens.textSecondary,
                            fontSize = if (selected) 12.sp else 9.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

/**
 * MODE 4: Launcher iOS Mode
 * iPhone Home Pages + Jiggle Edit + Swipe-left App Library + Spotlight + Glass Dock.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IosModeView(
    apps: List<AppEntry>,
    settings: LauncherSettings,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    appWidgetManager: AppWidgetManager,
    appWidgetHost: AppWidgetHost,
    jiggleMode: Boolean,
    onToggleJiggleMode: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onSwipeUpApp: (AppEntry) -> Unit,
    onOpenFolder: (HomeFolder) -> Unit,
    onOpenSearch: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleDock: (String) -> Unit,
    onToggleHidden: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onRenameApp: (String, String) -> Unit,
    onUninstallApp: (AppEntry) -> Unit,
    onRemoveWidget: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onAddTodo: (String) -> Unit,
    onTapAction: (GestureAction, String?) -> Unit,
    onOpenMediaApp: (String?) -> Unit
) {
    val tokens = LocalOmniTokens.current
    val visibleApps = remember(apps) { apps.filter { !it.isHidden && !it.isInDock } }
    val perPage = 16
    val appPages = ((visibleApps.size + perPage - 1) / perPage).coerceIn(1, 4)
    val totalPages = appPages + 1 // Last page = iOS App Library
    val pagerState = rememberPagerState(pageCount = { totalPages })

    Column(modifier = Modifier.fillMaxSize()) {
        // Spotlight Trigger + Jiggle Toggle
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp)
        ) {
            Text(
                text = if (pagerState.currentPage == totalPages - 1) "App Library" else "iOS Home",
                color = tokens.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (jiggleMode) "Done" else "Edit",
                    color = tokens.accentSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x22FFFFFF))
                        .clickable(onClick = onToggleJiggleMode)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            if (page == totalPages - 1) {
                // iOS Categorized App Library Page
                val grouped = remember(apps) { apps.filter { !it.isHidden }.groupBy { it.category } }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(grouped.entries.toList(), key = { it.key.name }) { (cat, catApps) ->
                        Column(
                            modifier = Modifier
                                .omniGlassCard(24.dp, 0.58f)
                                .padding(12.dp)
                        ) {
                            Text(cat.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp))
                            val firstFour = catApps.take(4)
                            firstFour.chunked(2).forEach { row ->
                                Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                                    row.forEach { app ->
                                        AppIconView(
                                            app = app,
                                            iconShape = IconShape.ROUNDED,
                                            badgeStyle = settings.badgeStyle,
                                            showLabel = false,
                                            iconSize = 44.dp,
                                            onTap = { onLaunchApp(app) },
                                            onSwipeUp = { onSwipeUpApp(app) },
                                            onToggleFavorite = { onToggleFavorite(app.packageName) },
                                            onToggleDock = { onToggleDock(app.packageName) },
                                            onToggleHidden = { onToggleHidden(app.packageName) },
                                            onToggleLock = { onToggleLock(app.packageName) },
                                            onRename = { onRenameApp(app.packageName, it) },
                                            onUninstall = { onUninstallApp(app) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val pageApps = visibleApps.drop(page * perPage).take(perPage)
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (page == 0) {
                        items(settings.homeWidgets.take(2), key = { it.id }) { placement ->
                            HomeWidgetPlacementItem(
                                placement = placement,
                                settings = settings,
                                telemetry = telemetry,
                                media = media,
                                appWidgetManager = appWidgetManager,
                                appWidgetHost = appWidgetHost,
                                editMode = jiggleMode,
                                onRemove = { onRemoveWidget(placement.id) },
                                onToggleTodo = onToggleTodo,
                                onAddTodo = onAddTodo,
                                onTapAction = onTapAction,
                                onOpenMediaApp = onOpenMediaApp
                            )
                        }
                    }
                    items(pageApps.chunked(4)) { rowApps ->
                        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                            rowApps.forEach { app ->
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    AppIconView(
                                        app = app,
                                        iconShape = IconShape.ROUNDED,
                                        badgeStyle = settings.badgeStyle,
                                        showLabel = settings.showAppLabels,
                                        jiggleMode = jiggleMode,
                                        onTap = { onLaunchApp(app) },
                                        onSwipeUp = { onSwipeUpApp(app) },
                                        onToggleFavorite = { onToggleFavorite(app.packageName) },
                                        onToggleDock = { onToggleDock(app.packageName) },
                                        onToggleHidden = { onToggleHidden(app.packageName) },
                                        onToggleLock = { onToggleLock(app.packageName) },
                                        onRename = { onRenameApp(app.packageName, it) },
                                        onUninstall = { onUninstallApp(app) }
                                    )
                                }
                            }
                            repeat(4 - rowApps.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        // Spotlight Pill
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(vertical = 4.dp)
                .clip(CircleShape)
                .background(Color(0x28FFFFFF))
                .clickable(onClick = onOpenSearch)
                .padding(horizontal = 14.dp, vertical = 5.dp)
        ) {
            Text("🔍 Search", color = Color.White, fontSize = 11.sp)
        }

        ScrollableGlassDock(
            apps = apps,
            settings = settings.copy(iconShape = IconShape.ROUNDED),
            jiggleMode = jiggleMode,
            onLaunchApp = onLaunchApp,
            onSwipeUpApp = onSwipeUpApp,
            onToggleFavorite = onToggleFavorite,
            onToggleDock = onToggleDock,
            onToggleHidden = onToggleHidden,
            onToggleLock = onToggleLock,
            onRenameApp = onRenameApp,
            onUninstallApp = onUninstallApp
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ScrollableGlassDock(
    apps: List<AppEntry>,
    settings: LauncherSettings,
    jiggleMode: Boolean,
    onLaunchApp: (AppEntry) -> Unit,
    onSwipeUpApp: (AppEntry) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleDock: (String) -> Unit,
    onToggleHidden: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onRenameApp: (String, String) -> Unit,
    onUninstallApp: (AppEntry) -> Unit
) {
    val dockApps = remember(apps, settings.dockPackages) {
        val explicit = settings.dockPackages.mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
        explicit.ifEmpty { apps.take(4) }
    }
    val pages = dockApps.chunked(5).ifEmpty { listOf(emptyList()) }
    val dockPager = rememberPagerState(pageCount = { pages.size.coerceAtMost(settings.dockPageCount.coerceAtLeast(1)) })

    HorizontalPager(
        state = dockPager,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) { page ->
        val pageDockApps = pages.getOrElse(page) { emptyList() }
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (settings.dockShowGlassBackground) Modifier.omniGlassCard(28.dp, 0.65f)
                    else Modifier
                )
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            pageDockApps.forEach { app ->
                AppIconView(
                    app = app,
                    iconShape = settings.iconShape,
                    badgeStyle = settings.badgeStyle,
                    showLabel = false,
                    iconSize = 52.dp,
                    jiggleMode = jiggleMode,
                    onTap = { onLaunchApp(app) },
                    onSwipeUp = { onSwipeUpApp(app) },
                    onToggleFavorite = { onToggleFavorite(app.packageName) },
                    onToggleDock = { onToggleDock(app.packageName) },
                    onToggleHidden = { onToggleHidden(app.packageName) },
                    onToggleLock = { onToggleLock(app.packageName) },
                    onRename = { onRenameApp(app.packageName, it) },
                    onUninstall = { onUninstallApp(app) }
                )
            }
        }
    }
}
