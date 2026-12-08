package com.omnihome.launcher.ui.home.wave

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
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
import com.omnihome.launcher.data.model.NotificationPreview
import com.omnihome.launcher.data.model.ShortcutEntry
import com.omnihome.launcher.data.model.WavePopup
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.components.AnchoredPopup
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.MenuDivider
import com.omnihome.launcher.ui.components.MenuHeader
import com.omnihome.launcher.ui.components.MenuRow
import com.omnihome.launcher.ui.components.NotificationCard
import com.omnihome.launcher.ui.components.ShortcutRow
import com.omnihome.launcher.ui.theme.iconShapeToCompose
import com.omnihome.launcher.ui.widgets.WidgetView
import com.omnihome.launcher.ui.widgets.listHeight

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

    AnchoredPopup(anchor = anchor, onDismiss = onDismiss) {
        MenuHeader(
            title = app.displayName,
            subtitle = when {
                notes.size == 1 -> "1 notification"
                notes.size > 1 -> "${notes.size} notifications"
                else -> app.category.title
            },
            leading = { WaveIcon(app, 34.dp, shape, look.iconFilter) }
        )
        notes.take(5).forEach { n ->
            NotificationCard(n, Modifier.padding(horizontal = 10.dp, vertical = 3.dp), onOpened = onDismiss)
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
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                ) {
                    rowApps.forEach { a ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    vm.launchApp(a)
                                    onDismiss()
                                }
                                .padding(vertical = 8.dp, horizontal = 2.dp)
                        ) {
                            WaveIcon(a, 42.dp, shape, look.iconFilter)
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
        if (widget != null) {
            MenuDivider()
            val h = widget.listHeight(settings.customWidgyConfigs).value.coerceIn(60f, 210f)
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .height(h.dp)
            ) {
                WidgetView(widget, vm, Modifier.fillMaxSize())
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
                val made = WavePopup(appKey = key, folderName = name.trim(), folderKeys = picked, widgetId = widgetId)
                vm.updateSettings { s ->
                    val rest = s.wave.popups.filterNot { it.appKey == key }
                    val next = if (made.folderKeys.isEmpty() && made.widgetId == null) rest else rest + made
                    s.copy(wave = s.wave.copy(popups = next))
                }
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** The menu of the round button: the things people reach for most. */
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
    AnchoredPopup(anchor = anchor, onDismiss = onDismiss) {
        MenuHeader("Quick actions")
        MenuRow(Icons.Rounded.Search, "Search") {
            onDismiss()
            onSearch()
        }
        MenuRow(Icons.Rounded.Apps, "All apps") {
            onDismiss()
            onAllApps()
        }
        MenuRow(Icons.Rounded.Star, "Edit favourites") {
            onDismiss()
            onEditFavourites()
        }
        MenuRow(Icons.Rounded.Widgets, "Add widget") {
            onDismiss()
            vm.openWidgetPicker(false)
        }
        MenuDivider()
        MenuRow(Icons.Rounded.Notifications, "Notifications") {
            onDismiss()
            vm.executeGesture(GestureAction.NOTIFICATION_SHADE)
        }
        MenuRow(Icons.Rounded.FlashlightOn, "Flashlight") {
            vm.executeGesture(GestureAction.TOGGLE_TORCH)
        }
        MenuRow(Icons.Rounded.Lock, "Lock screen") {
            onDismiss()
            vm.executeGesture(GestureAction.LOCK_SCREEN)
        }
        MenuDivider()
        MenuRow(Icons.Rounded.Wallpaper, "Wallpaper") {
            onDismiss()
            runCatching {
                context.startActivity(
                    Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.onFailure { vm.showToast("No wallpaper app found") }
        }
        MenuRow(Icons.Rounded.VisibilityOff, "Hidden apps") {
            onDismiss()
            vm.requestHiddenVault()
        }
        MenuRow(Icons.Rounded.Settings, "Settings") {
            onDismiss()
            vm.setSettingsOpen(true)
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
                    WaveIcon(app, 38.dp, shape, look.iconFilter)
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
