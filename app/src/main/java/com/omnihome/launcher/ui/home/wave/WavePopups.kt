package com.omnihome.launcher.ui.home.wave

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.AppMenuRequest
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.GestureAction
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.LayoutSeeder
import com.omnihome.launcher.data.model.NotificationPreview
import com.omnihome.launcher.data.model.ShortcutEntry
import com.omnihome.launcher.data.model.WavePopup
import com.omnihome.launcher.data.model.WaveSwipeAction
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.components.AnchoredPopup
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.BoundsHolder
import com.omnihome.launcher.ui.components.MenuDivider
import com.omnihome.launcher.ui.components.MenuHeader
import com.omnihome.launcher.ui.components.MenuRow
import com.omnihome.launcher.ui.components.NotificationCard
import com.omnihome.launcher.ui.components.ShortcutRow
import com.omnihome.launcher.ui.components.trackIconBounds
import com.omnihome.launcher.ui.theme.iconShapeToCompose
import com.omnihome.launcher.ui.widgets.WidgetView
import kotlin.math.roundToInt

/**
 * The pop-up of one app, opened by a sideways swipe on its name:
 * its notifications with reply and dismiss, its folder, its widget and its shortcuts.
 */
@Composable
fun WaveAppPopup(
    app: AppEntry,
    anchor: Rect,
    notes: List<NotificationPreview>,
    settings: LauncherSettings,
    appMap: Map<String, AppEntry>,
    look: WaveLook,
    vm: MainViewModel,
    onDismiss: () -> Unit,
    onEditPopup: () -> Unit
) {
    val cfg = settings.wave
    val info = cfg.popupOf(app.key)
    val shape = iconShapeToCompose(settings.iconShape)
    val shortcuts by produceState(initialValue = emptyList<ShortcutEntry>(), app.packageName) {
        value = vm.loadShortcuts(app)
    }
    val folderApps = info?.folderKeys.orEmpty().mapNotNull { appMap[it] }
    val widget = info?.widgetId?.let { id -> settings.widgets.firstOrNull { it.id == id } }
    val muted = app.packageName in cfg.mutedNotificationPackages

    AnchoredPopup(anchor = anchor, onDismiss = onDismiss, scrim = if (settings.look.liquidGlass) Color(0x8805070E) else Color(0x40000000)) {
        MenuHeader(
            title = app.displayName,
            subtitle = when {
                notes.size == 1 -> "1 notification"
                notes.size > 1 -> "${notes.size} notifications"
                else -> app.category.title
            },
            leading = { WaveIcon(app, 34.dp, shape, look.iconFilter, iconLook = look.iconLook) }
        )
        notes.take(5).forEach { n ->
            NotificationCard(
                n = n,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                onOpened = onDismiss,
                hidePreview = settings.hideNotificationPreviews
            )
        }
        if (notes.size > 1) {
            MenuRow(Icons.Rounded.ClearAll, "Clear all ${notes.size}") {
                notes.forEach { OmniNotificationListenerService.dismissNotification(it.key) }
            }
        }
        if (folderApps.isNotEmpty()) {
            MenuDivider()
            val folderName = info?.folderName.orEmpty()
            if (folderName.isNotBlank()) {
                Text(
                    folderName, color = Color(0xFF94A3B8), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 2.dp)
                )
            }
            folderApps.chunked(4).forEach { rowApps ->
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                ) {
                    val rowW = maxWidth
                    val popupIcon = (rowW * 0.145f).coerceIn(32.dp, 54.dp) * (settings.iconSizePercent / 100f)
                    Row(Modifier.fillMaxWidth()) {
                        rowApps.forEach { a ->
                            val cellBounds = remember { BoundsHolder() }
                            val iconBounds = remember { BoundsHolder() }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .onGloballyPositioned { cellBounds.rect = it.boundsInRoot() }
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val launchRect = if (iconBounds.rect.width > 4f) iconBounds.rect else cellBounds.rect
                                        vm.launchApp(a, launchRect)
                                        onDismiss()
                                    }
                                    .padding(vertical = 8.dp, horizontal = 2.dp)
                            ) {
                                WaveIcon(
                                    a, popupIcon, shape, look.iconFilter,
                                    modifier = Modifier
                                        .trackIconBounds(a.key)
                                        .onGloballyPositioned { if (it.isAttached) iconBounds.rect = it.boundsInRoot() },
                                    iconLook = look.iconLook
                                )
                                Text(
                                    a.displayName, color = Color.White, fontSize = 11.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                        repeat(4 - rowApps.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        if (widget != null) {
            MenuDivider()
            val h = waveWidgetHeight(widget, settings, stacked = false).coerceAtMost(240.dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .height(h)
            ) {
                WidgetView(widget, vm, Modifier.fillMaxSize())
            }
        }
        val shortcutSwipeEnabled = cfg.swipeRight == WaveSwipeAction.SHORTCUT || cfg.swipeLeft == WaveSwipeAction.SHORTCUT
        var pickingSwipeShortcut by remember(app.key) { mutableStateOf(false) }
        if (shortcutSwipeEnabled) {
            MenuDivider()
            val chosenLabel = info?.shortcutLabel?.takeIf { !info.shortcutId.isNullOrBlank() }
            MenuRow(
                Icons.Rounded.Bolt,
                "Swipe shortcut",
                trailing = chosenLabel ?: if (shortcuts.isEmpty()) "None" else "Pick"
            ) {
                if (shortcuts.isEmpty()) {
                    vm.showToast(
                        if (vm.canReadShortcuts()) "No shortcuts available for ${app.displayName}"
                        else "Set OmniHome as default home to read shortcuts"
                    )
                } else {
                    pickingSwipeShortcut = !pickingSwipeShortcut
                }
            }
            if (pickingSwipeShortcut && shortcuts.isNotEmpty()) {
                shortcuts.forEach { sc ->
                    val selected = info?.shortcutPkg == sc.packageName && info.shortcutId == sc.id
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val key = app.key
                                vm.updateSettings { s ->
                                    val existing = s.wave.popupOf(key)
                                    val nextPopup = (existing ?: WavePopup(appKey = key)).copy(
                                        shortcutPkg = sc.packageName,
                                        shortcutId = sc.id,
                                        shortcutLabel = sc.label
                                    )
                                    val rest = s.wave.popups.filterNot { it.appKey == key }
                                    s.copy(wave = s.wave.copy(popups = rest + nextPopup))
                                }
                                pickingSwipeShortcut = false
                                vm.showToast("Swipe launches \"${sc.label}\"")
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        val icon = sc.icon
                        if (icon != null) {
                            Image(icon, null, modifier = Modifier.size(22.dp).clip(CircleShape))
                        } else {
                            Icon(Icons.Rounded.Bolt, null, tint = look.accent, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            sc.label,
                            color = if (selected) look.accent else Color.White,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Icon(Icons.Rounded.Check, "Selected", tint = look.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                if (!info?.shortcutId.isNullOrBlank()) {
                    MenuRow(Icons.Rounded.Close, "Clear swipe shortcut", tint = Color(0xFFFF8A80)) {
                        val key = app.key
                        vm.updateSettings { s ->
                            val existing = s.wave.popupOf(key) ?: return@updateSettings s
                            val cleared = existing.copy(shortcutPkg = null, shortcutId = null, shortcutLabel = null)
                            val rest = s.wave.popups.filterNot { it.appKey == key }
                            val next = if (cleared.folderKeys.isEmpty() && cleared.widgetId == null) rest else rest + cleared
                            s.copy(wave = s.wave.copy(popups = next))
                        }
                        pickingSwipeShortcut = false
                    }
                }
            }
        }
        if (shortcuts.isNotEmpty()) {
            MenuDivider()
            shortcuts.take(5).forEach { s ->
                ShortcutRow(s) {
                    vm.startShortcut(s)
                    onDismiss()
                }
            }
        }
        MenuDivider()
        MenuRow(Icons.Rounded.Layers, "Add to Workbench") {
            vm.addToWorkbenchStrip(app.key)
            onDismiss()
        }
        MenuRow(Icons.Rounded.Tune, if (info == null) "Add a folder or widget here" else "Change folder and widget") {
            onEditPopup()
        }
        MenuRow(
            if (muted) Icons.Rounded.Notifications else Icons.Rounded.NotificationsOff,
            if (muted) "Show its notifications in the list" else "Hide its notifications in the list"
        ) {
            val pkg = app.packageName
            vm.updateSettings { s ->
                val list = s.wave.mutedNotificationPackages
                s.copy(wave = s.wave.copy(mutedNotificationPackages = if (pkg in list) list - pkg else list + pkg))
            }
        }
        MenuRow(Icons.Rounded.MoreHoriz, "More") {
            onDismiss()
            vm.showAppMenu(AppMenuRequest(app.key, anchor))
        }
    }
}

@Composable
private fun PickRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Text(text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Lets the user fill the pop-up of one app: a folder of other apps and one widget. */
@Composable
fun WavePopupEditor(
    app: AppEntry,
    settings: LauncherSettings,
    apps: List<AppEntry>,
    vm: MainViewModel,
    onDismiss: () -> Unit
) {
    val current = settings.wave.popupOf(app.key)
    var name by remember(app.key) { mutableStateOf(current?.folderName.orEmpty()) }
    var picked by remember(app.key) { mutableStateOf(current?.folderKeys.orEmpty()) }
    var widgetId by remember(app.key) { mutableStateOf(current?.widgetId) }
    var shortcutPkg by remember(app.key) { mutableStateOf(current?.shortcutPkg) }
    var shortcutId by remember(app.key) { mutableStateOf(current?.shortcutId) }
    var shortcutLabel by remember(app.key) { mutableStateOf(current?.shortcutLabel) }
    val shortcutSwipeEnabled = settings.wave.swipeRight == WaveSwipeAction.SHORTCUT || settings.wave.swipeLeft == WaveSwipeAction.SHORTCUT
    val shortcuts by produceState(initialValue = emptyList<ShortcutEntry>(), app.packageName, shortcutSwipeEnabled) {
        value = if (shortcutSwipeEnabled) vm.loadShortcuts(app) else emptyList()
    }
    val shape = iconShapeToCompose(settings.iconShape)
    val candidates = remember(apps, app.key) { apps.filter { !it.isHidden && it.key != app.key } }
    val takenElsewhere = settings.wave.popups.filter { it.appKey != app.key }.mapNotNull { it.widgetId }.toSet()
    val widgets = settings.niagaraWidgetIds
        .mapNotNull { id -> settings.widgets.firstOrNull { it.id == id } }
        .filter { it.id !in takenElsewhere }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pop-up of ${app.displayName}", fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            LazyColumn(Modifier.heightIn(max = 440.dp)) {
                if (shortcutSwipeEnabled && (shortcuts.isNotEmpty() || !shortcutId.isNullOrBlank())) {
                    item(key = "#shortcut_title") {
                        Text("Swipe shortcut", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 2.dp))
                    }
                    item(key = "#shortcut_none") {
                        PickRow("None", shortcutId == null) {
                            shortcutPkg = null
                            shortcutId = null
                            shortcutLabel = null
                        }
                    }
                    items(shortcuts, key = { "#sc_${it.packageName}_${it.id}" }) { sc ->
                        PickRow(sc.label, shortcutId == sc.id && shortcutPkg == sc.packageName) {
                            shortcutPkg = sc.packageName
                            shortcutId = sc.id
                            shortcutLabel = sc.label
                        }
                    }
                    item(key = "#shortcut_spacer") { Spacer(Modifier.height(6.dp)) }
                }
                item(key = "#widget_title") {
                    Text("Widget in the pop-up", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 2.dp))
                }
                item(key = "#widget_none") {
                    PickRow("No widget", widgetId == null) { widgetId = null }
                }
                items(widgets, key = { "#w_" + it.id }) { w ->
                    PickRow(waveWidgetName(w, settings), widgetId == w.id) { widgetId = w.id }
                }
                if (widgets.isEmpty()) {
                    item(key = "#widget_hint") {
                        Text(
                            "Add a widget to this home screen first. Then you can move it into this pop-up here.",
                            fontSize = 12.sp, lineHeight = 16.sp, color = Color(0xFF94A3B8),
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                }
                item(key = "#folder_name") {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(30) },
                        label = { Text("Folder name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                }
                item(key = "#folder_title") {
                    Text(
                        "Apps in the folder: ${picked.size}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                    )
                }
                items(candidates, key = { it.key }) { a ->
                    val on = a.key in picked
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { picked = if (on) picked - a.key else picked + a.key }
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                    ) {
                        AppIconImage(a, 34.dp, shape)
                        Spacer(Modifier.width(12.dp))
                        Text(a.displayName, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Checkbox(checked = on, onCheckedChange = null)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val key = app.key
                val made = WavePopup(
                    appKey = key,
                    folderName = name.trim(),
                    folderKeys = picked,
                    widgetId = widgetId,
                    shortcutPkg = shortcutPkg,
                    shortcutId = shortcutId,
                    shortcutLabel = shortcutLabel
                )
                vm.updateSettings { s ->
                    val rest = s.wave.popups.filterNot { it.appKey == key }
                    val isEmpty = made.folderKeys.isEmpty() && made.widgetId == null && made.shortcutId.isNullOrBlank()
                    val next = if (isEmpty) rest else rest + made
                    s.copy(wave = s.wave.copy(popups = next))
                }
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Actions that can be placed in the Wave quick actions menu. */
enum class WaveQuickActionOption(
    val id: String,
    val title: String,
    val icon: ImageVector
) {
    SEARCH("search", "Search", Icons.Rounded.Search),
    ALL_APPS("all_apps", "All apps", Icons.Rounded.Apps),
    EDIT_FAVOURITES("edit_favourites", "Edit favourites", Icons.Rounded.Star),
    WORKBENCH("workbench", "Workbench", Icons.Rounded.Layers),
    ADD_WIDGET("add_widget", "Add widget", Icons.Rounded.Widgets),
    NOTIFICATIONS("notifications", "Notifications", Icons.Rounded.Notifications),
    QUICK_SETTINGS("quick_settings", "Quick settings", Icons.Rounded.Tune),
    FLASHLIGHT("flashlight", "Flashlight", Icons.Rounded.FlashlightOn),
    LOCK_SCREEN("lock_screen", "Lock screen", Icons.Rounded.Lock),
    SCREENSHOT("screenshot", "Screenshot", Icons.Rounded.Screenshot),
    RECENT_APPS("recent_apps", "Recent apps", Icons.Rounded.ViewCarousel),
    ONE_HAND_MODE("one_hand", "One-hand mode", Icons.Rounded.Smartphone),
    WALLPAPER("wallpaper", "Wallpaper", Icons.Rounded.Wallpaper),
    HIDDEN_APPS("hidden_apps", "Hidden apps", Icons.Rounded.VisibilityOff),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

val DefaultWaveQuickActionIds: List<String> = listOf(
    WaveQuickActionOption.SEARCH.id,
    WaveQuickActionOption.ALL_APPS.id,
    WaveQuickActionOption.EDIT_FAVOURITES.id,
    WaveQuickActionOption.WORKBENCH.id,
    WaveQuickActionOption.ADD_WIDGET.id,
    WaveQuickActionOption.NOTIFICATIONS.id,
    WaveQuickActionOption.FLASHLIGHT.id,
    WaveQuickActionOption.LOCK_SCREEN.id,
    WaveQuickActionOption.WALLPAPER.id,
    WaveQuickActionOption.HIDDEN_APPS.id,
    WaveQuickActionOption.SETTINGS.id
)

/** The menu of the round button: renders the user-chosen quick actions (or defaults when empty). */
@Composable
fun WaveQuickMenu(
    anchor: Rect,
    vm: MainViewModel,
    onDismiss: () -> Unit,
    onSearch: () -> Unit,
    onAllApps: () -> Unit,
    onEditFavourites: () -> Unit
) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val chosenIds = settings.wave.quickActions.ifEmpty { DefaultWaveQuickActionIds }
    val actions = remember(chosenIds) {
        val mapped = chosenIds.mapNotNull { id -> WaveQuickActionOption.entries.firstOrNull { it.id == id } }
        mapped.ifEmpty { DefaultWaveQuickActionIds.mapNotNull { id -> WaveQuickActionOption.entries.firstOrNull { it.id == id } } }
    }
    AnchoredPopup(anchor = anchor, onDismiss = onDismiss) {
        MenuHeader("Quick actions")
        actions.forEach { action ->
            MenuRow(action.icon, action.title) {
                when (action) {
                    WaveQuickActionOption.SEARCH -> {
                        onDismiss()
                        onSearch()
                    }
                    WaveQuickActionOption.ALL_APPS -> {
                        onDismiss()
                        onAllApps()
                    }
                    WaveQuickActionOption.EDIT_FAVOURITES -> {
                        onDismiss()
                        onEditFavourites()
                    }
                    WaveQuickActionOption.WORKBENCH -> {
                        onDismiss()
                        vm.setWorkbenchOpen(true)
                    }
                    WaveQuickActionOption.ADD_WIDGET -> {
                        onDismiss()
                        vm.openWidgetPicker(false)
                    }
                    WaveQuickActionOption.NOTIFICATIONS -> {
                        onDismiss()
                        vm.executeGesture(GestureAction.NOTIFICATION_SHADE)
                    }
                    WaveQuickActionOption.QUICK_SETTINGS -> {
                        onDismiss()
                        vm.executeGesture(GestureAction.QUICK_SETTINGS)
                    }
                    WaveQuickActionOption.FLASHLIGHT -> vm.executeGesture(GestureAction.TOGGLE_TORCH)
                    WaveQuickActionOption.LOCK_SCREEN -> {
                        onDismiss()
                        vm.executeGesture(GestureAction.LOCK_SCREEN)
                    }
                    WaveQuickActionOption.SCREENSHOT -> {
                        onDismiss()
                        vm.executeGesture(GestureAction.SCREENSHOT)
                    }
                    WaveQuickActionOption.RECENT_APPS -> {
                        onDismiss()
                        vm.executeGesture(GestureAction.RECENT_APPS)
                    }
                    WaveQuickActionOption.ONE_HAND_MODE -> {
                        onDismiss()
                        vm.executeGesture(GestureAction.ONE_HAND_MODE)
                    }
                    WaveQuickActionOption.WALLPAPER -> {
                        onDismiss()
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure { vm.showToast("No wallpaper app found") }
                    }
                    WaveQuickActionOption.HIDDEN_APPS -> {
                        onDismiss()
                        vm.requestHiddenVault()
                    }
                    WaveQuickActionOption.SETTINGS -> {
                        onDismiss()
                        vm.setSettingsOpen(true)
                    }
                }
            }
        }
    }
}

/** Long-press menu for a widget on the Wave home screen, including per-widget height resize. */
@Composable
fun WaveWidgetMenu(
    widgetId: String,
    anchor: Rect,
    settings: LauncherSettings,
    vm: MainViewModel,
    onDismiss: () -> Unit
) {
    val widget = settings.widgets.firstOrNull { it.id == widgetId }
    if (widget == null) {
        LaunchedEffect(widgetId) { onDismiss() }
        return
    }
    val hasCustomHeight = settings.wave.widgetHeights.containsKey(widgetId)
    val curHeightDp = waveWidgetHeight(widget, settings, stacked = false).value.roundToInt()
    val idx = settings.niagaraWidgetIds.indexOf(widgetId)

    fun setHeight(dp: Int?) {
        vm.updateSettings { s ->
            val next = s.wave.widgetHeights.toMutableMap()
            if (dp == null) next.remove(widgetId) else next[widgetId] = dp.coerceIn(60, 360)
            s.copy(wave = s.wave.copy(widgetHeights = next))
        }
    }

    AnchoredPopup(anchor = anchor, onDismiss = onDismiss) {
        MenuHeader(
            title = waveWidgetName(widget, settings),
            subtitle = if (hasCustomHeight) "Height: ${curHeightDp} dp" else "Height: Auto (${curHeightDp} dp)"
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Height", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0x26FFFFFF))
                        .clickable { setHeight((curHeightDp - 20).coerceAtLeast(60)) }
                ) {
                    Icon(Icons.Rounded.Remove, "Shorter", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Text(
                    "${curHeightDp} dp",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0x26FFFFFF))
                        .clickable { setHeight((curHeightDp + 20).coerceAtMost(360)) }
                ) {
                    Icon(Icons.Rounded.Add, "Taller", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                if (hasCustomHeight) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Auto",
                        color = Color(0xFF93C5FD),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x1FFFFFFF))
                            .clickable { setHeight(null) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(100, 160, 220, 280).forEach { preset ->
                    val selected = hasCustomHeight && curHeightDp == preset
                    Text(
                        "${preset}dp",
                        color = if (selected) Color.White else Color(0xCCFFFFFF),
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) Color(0x663B82F6) else Color(0x1AFFFFFF))
                            .border(
                                width = 1.dp,
                                color = if (selected) Color(0xFF60A5FA) else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { setHeight(preset) }
                            .padding(vertical = 5.dp)
                    )
                }
            }
        }
        MenuDivider()
        if (widget.readyKind != null) {
            MenuRow(Icons.Rounded.Palette, "Edit widget") {
                vm.setEditingWidget(widgetId)
                onDismiss()
            }
            MenuRow(Icons.Rounded.Add, "Duplicate") {
                vm.addWidget(widget.copy(id = LayoutSeeder.newId("w")), 2, 2, false)
                onDismiss()
            }
        } else if (widget.widgyId != null) {
            MenuRow(Icons.Rounded.Brush, "Open in designer") {
                vm.setStudioOpen(true)
                onDismiss()
            }
        }
        if (idx > 0) {
            MenuRow(Icons.Rounded.ArrowUpward, "Move up") {
                vm.moveListWidget(widgetId, -1)
                onDismiss()
            }
        }
        if (idx in 0 until settings.niagaraWidgetIds.lastIndex) {
            MenuRow(Icons.Rounded.ArrowDownward, "Move down") {
                vm.moveListWidget(widgetId, 1)
                onDismiss()
            }
        }
        MenuDivider()
        MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove widget", tint = Color(0xFFFF6B6B)) {
            vm.removeWidget(widgetId)
            setHeight(null)
            onDismiss()
        }
    }
}

@Composable
private fun EditorButton(icon: ImageVector, description: String, enabled: Boolean, tint: Color = Color.White, onClick: () -> Unit) {
    Icon(
        icon, description, tint = if (enabled) tint else Color(0x55FFFFFF),
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(8.dp)
    )
}

/** Change the order of the favourites, take some out, add new ones. */
@Composable
fun WaveFavouritesEditor(
    favourites: List<AppEntry>,
    settings: LauncherSettings,
    look: WaveLook,
    vm: MainViewModel,
    onDone: () -> Unit,
    onAdd: () -> Unit
) {
    val shape = iconShapeToCompose(settings.iconShape)
    Column(Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onDone)
                    .padding(end = 12.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Icon(Icons.Rounded.ArrowBack, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Text("  Done", color = Color.White, fontSize = 14.sp, style = look.shadow)
            }
            Spacer(Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0x33FFFFFF))
                    .clickable(onClick = onAdd)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Text("  Add app", color = Color.White, fontSize = 14.sp)
            }
        }
        Text(
            if (favourites.isEmpty()) "No favourites yet. Tap Add app." else "Favourites: ${favourites.size}. Use the arrows to change the order.",
            color = Color(0xD9FFFFFF), fontSize = 13.sp, style = look.shadow,
            modifier = Modifier.padding(top = 10.dp)
        )
        LazyColumn(
            contentPadding = PaddingValues(top = 10.dp, bottom = 120.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(favourites, key = { _, a -> a.key }) { index, app ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                ) {
                    WaveIcon(app, 38.dp, shape, look.iconFilter, iconLook = look.iconLook)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        app.displayName, color = Color.White, fontSize = look.sp(17f), fontWeight = FontWeight.Medium,
                        style = look.shadow, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    EditorButton(Icons.Rounded.KeyboardArrowUp, "Move up", enabled = index > 0) {
                        vm.moveFavorite(HomeMode.WAVE, app.key, -1)
                    }
                    EditorButton(Icons.Rounded.KeyboardArrowDown, "Move down", enabled = index < favourites.lastIndex) {
                        vm.moveFavorite(HomeMode.WAVE, app.key, 1)
                    }
                    EditorButton(Icons.Rounded.RemoveCircleOutline, "Remove", enabled = true, tint = Color(0xFFFF8A80)) {
                        vm.removeAppFromHome(HomeMode.WAVE, app.key)
                    }
                }
            }
        }
    }
}
