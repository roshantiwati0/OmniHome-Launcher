package com.omnihome.launcher.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.AppCategory
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.GridItemType
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.NotificationPreview
import com.omnihome.launcher.data.model.ReadyWidgetKind
import com.omnihome.launcher.data.model.ShortcutEntry
import com.omnihome.launcher.data.model.DOCK_PAGE
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.iconShapeToCompose
import kotlin.math.roundToInt

/**
 * A small card that pops up next to something on screen: above it when there is room,
 * otherwise below. Tapping anywhere else closes it.
 */
@Composable
fun AnchoredPopup(
    anchor: Rect,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    scrim: Color = Color(0x40000000),
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val tokens = LocalOmniTokens.current
    val motion = LocalOmniMotion.current
    val margin = with(density) { 10.dp.roundToPx() }
    val gap = with(density) { 6.dp.roundToPx() }
    val topSafe = WindowInsets.statusBars.getTop(density) + margin
    val bottomSafe = maxOf(WindowInsets.navigationBars.getBottom(density), WindowInsets.ime.getBottom(density)) + margin
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(if (shown) 1f else 0.86f, OmniMotion.menu(motion), label = "popScale")
    val alpha by animateFloatAsState(if (shown) 1f else 0f, label = "popAlpha")
    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scrim)
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
    ) {
        Layout(
            content = {
                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                        }
                        .widthIn(max = 292.dp)
                        .clip(shape)
                        .background(Color(0xF51B1E2A))
                        .border(1.dp, tokens.glassStroke, shape)
                        .pointerInput(Unit) { detectTapGestures { } }
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 6.dp),
                    content = content
                )
            },
            modifier = Modifier.fillMaxSize()
        ) { measurables, constraints ->
            val maxW = (constraints.maxWidth - margin * 2).coerceAtLeast(0)
            val maxH = (constraints.maxHeight - topSafe - bottomSafe).coerceAtLeast(0)
            val p = measurables.first().measure(Constraints(maxWidth = maxW, maxHeight = maxH))
            layout(constraints.maxWidth, constraints.maxHeight) {
                val maxX = (constraints.maxWidth - p.width - margin).coerceAtLeast(margin)
                val x = (anchor.center.x - p.width / 2f).roundToInt().coerceIn(margin, maxX)
                val above = (anchor.top - p.height - gap).roundToInt()
                val below = (anchor.bottom + gap).roundToInt()
                val lowest = constraints.maxHeight - bottomSafe - p.height
                val y = when {
                    above >= topSafe -> minOf(above, lowest.coerceAtLeast(topSafe))
                    below <= lowest -> below
                    else -> lowest.coerceAtLeast(topSafe)
                }
                p.place(x, y)
            }
        }
    }
}

@Composable
fun MenuRow(
    icon: ImageVector,
    text: String,
    tint: Color = Color.White,
    trailing: String? = null,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(text, color = tint, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, color = Color(0xFF94A3B8), fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
fun MenuDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .height(1.dp)
            .background(Color(0x1FFFFFFF))
    )
}

@Composable
fun MenuHeader(title: String, subtitle: String? = null, leading: @Composable (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = Color(0xFF94A3B8), fontSize = 12.sp, maxLines = 1)
        }
    }
}

/** One notification with tap-to-open, dismiss and, where the app allows it, reply. */
@Composable
fun NotificationCard(
    n: NotificationPreview,
    modifier: Modifier = Modifier,
    onOpened: () -> Unit = {},
    hidePreview: Boolean = false
) {
    var replying by remember(n.key, hidePreview) { mutableStateOf(false) }
    var reply by remember(n.key) { mutableStateOf("") }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x1AFFFFFF))
            .clickable {
                OmniNotificationListenerService.openNotification(n.key)
                onOpened()
            }
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val avatar = if (hidePreview) null else n.avatar
            if (avatar != null) {
                Image(
                    bitmap = avatar,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 9.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                )
            }
            Column(Modifier.weight(1f)) {
                val titleText = if (hidePreview) n.appName.ifBlank { "Notification" } else n.title.ifBlank { n.appName }
                Text(titleText, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (hidePreview) {
                    Text("Notification hidden", color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else if (n.text.isNotBlank()) {
                    Text(n.text, color = Color(0xFFCBD5E1), fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (!hidePreview && n.canReply) {
                Icon(
                    Icons.Rounded.Reply, "Reply", tint = Color.White,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable { replying = !replying }
                        .padding(5.dp)
                )
            }
            Icon(
                Icons.Rounded.Close, "Dismiss", tint = Color(0xFF94A3B8),
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable { OmniNotificationListenerService.dismissNotification(n.key) }
                    .padding(6.dp)
            )
        }
        if (!hidePreview && n.actions.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .padding(top = 6.dp)
                    .horizontalScroll(rememberScrollState())
            ) {
                n.actions.forEach { act ->
                    Text(
                        text = act.title,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x28FFFFFF))
                            .clickable {
                                OmniNotificationListenerService.triggerNotificationAction(act.actionId)
                                onOpened()
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
        if (!hidePreview && replying) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(Color(0x26FFFFFF))
                    .padding(start = 14.dp, end = 4.dp)
            ) {
                Box(Modifier.weight(1f).padding(vertical = 9.dp)) {
                    if (reply.isEmpty()) Text("Reply", color = Color(0xFF94A3B8), fontSize = 14.sp)
                    BasicTextField(
                        value = reply,
                        onValueChange = { reply = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if (reply.isNotBlank() && OmniNotificationListenerService.sendInlineReply(n.key, reply.trim())) {
                                reply = ""
                                replying = false
                            }
                        }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Icon(
                    Icons.Rounded.Send, "Send", tint = Color.White,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (reply.isNotBlank() && OmniNotificationListenerService.sendInlineReply(n.key, reply.trim())) {
                                reply = ""
                                replying = false
                            }
                        }
                        .padding(7.dp)
                )
            }
        }
    }
}

@Composable
fun ShortcutRow(shortcut: ShortcutEntry, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        val icon = shortcut.icon
        if (icon != null) {
            Image(icon, null, modifier = Modifier.size(24.dp).clip(CircleShape))
        } else {
            Icon(Icons.Rounded.Bolt, null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(shortcut.label, color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The long-press menu of an app, wherever the app was pressed. */
@Composable
fun AppMenuOverlay(vm: MainViewModel, mode: HomeMode) {
    val req by vm.appMenu.collectAsState()
    val appMap by vm.appMap.collectAsState()
    val settings by vm.settings.collectAsState()
    val request = req ?: return
    val app = appMap[request.appKey]
    if (app == null) {
        LaunchedEffect(request) { vm.dismissAppMenu() }
        return
    }
    val notifications by vm.notifications.collectAsState()
    val shortcuts by produceState(initialValue = emptyList<ShortcutEntry>(), app.packageName) {
        value = vm.loadShortcuts(app)
    }
    val close = { vm.dismissAppMenu() }
    val key = app.key
    val layout = if (mode == HomeMode.IOS) settings.ios else settings.nova
    val onHome = when (mode) {
        HomeMode.GRID, HomeMode.IOS -> layout.items.any { it.type == GridItemType.APP && it.ref == key && it.page != DOCK_PAGE }
        HomeMode.SMART -> key in settings.smartHomeKeys
        HomeMode.WAVE -> key in settings.niagaraFavorites
    }
    val inDock = layout.items.any { it.type == GridItemType.APP && it.ref == key && it.page == DOCK_PAGE }
    val homeWord = if (mode == HomeMode.WAVE) "favourites" else "Home"

    AnchoredPopup(anchor = request.anchor, onDismiss = close) {
        MenuHeader(
            title = app.displayName,
            subtitle = app.category.title,
            leading = { AppIconImage(app, 34.dp, iconShapeToCompose(settings.iconShape)) }
        )
        val mine = notifications.filter { it.packageName == app.packageName }.take(2)
        mine.forEach { n ->
            NotificationCard(
                n = n,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                onOpened = close,
                hidePreview = settings.hideNotificationPreviews
            )
        }
        if (shortcuts.isNotEmpty()) {
            MenuDivider()
            shortcuts.take(5).forEach { s ->
                ShortcutRow(s) {
                    vm.startShortcut(s)
                    close()
                }
            }
        }
        MenuDivider()
        val gridItemId = request.gridItemId
        val folderId = request.folderId
        when {
            gridItemId != null -> MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove from Home") {
                vm.removeItem(mode, gridItemId)
                close()
            }
            folderId != null -> MenuRow(Icons.Rounded.DriveFileMove, "Move out of folder") {
                vm.removeFromFolder(mode, folderId, key)
                close()
            }
            onHome -> MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove from $homeWord") {
                vm.removeAppFromHome(mode, key)
                close()
            }
            else -> MenuRow(Icons.Rounded.AddCircleOutline, "Add to $homeWord") {
                vm.addAppToHome(mode, key)
                close()
            }
        }
        if ((mode == HomeMode.GRID || mode == HomeMode.IOS) && !inDock && gridItemId == null) {
            MenuRow(Icons.Rounded.VerticalAlignBottom, "Add to dock") {
                vm.addAppToDock(mode, key)
                close()
            }
        }
        MenuRow(Icons.Rounded.Layers, "Add to Workbench") {
            vm.addToWorkbenchStrip(key)
            close()
        }
        var showCardSizes by remember(gridItemId, key) { mutableStateOf(false) }
        var showAtomicWidgets by remember(gridItemId, key) { mutableStateOf(false) }
        val cardCfg = settings.atomicCards[gridItemId]
        val isBigCard = gridItemId != null && (cardCfg != null || settings.atomicCards.containsKey(key))
        if (gridItemId != null && (mode == HomeMode.GRID || mode == HomeMode.IOS)) {
            MenuRow(Icons.Rounded.Widgets, "Make big card") {
                showCardSizes = !showCardSizes
            }
            if (showCardSizes) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    listOf("1x1" to (1 to 1), "2x1" to (2 to 1), "2x2" to (2 to 2), "4x2" to (4 to 2)).forEach { (label, sz) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                vm.setAtomicCardSize(mode, gridItemId, key, sz.first, sz.second)
                                close()
                            },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
            }
            if (isBigCard) {
                MenuRow(Icons.Rounded.Palette, "Pair built-in widget") {
                    showAtomicWidgets = !showAtomicWidgets
                }
                if (showAtomicWidgets) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        FilterChip(
                            selected = cardCfg?.widgetKind == null,
                            onClick = { vm.setAtomicCardWidget(gridItemId, key, null); close() },
                            label = { Text("None", fontSize = 11.sp) }
                        )
                        ReadyWidgetKind.entries.take(10).forEach { kind ->
                            FilterChip(
                                selected = cardCfg?.widgetKind == kind,
                                onClick = { vm.setAtomicCardWidget(gridItemId, key, kind); close() },
                                label = { Text(kind.title, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }
        }
        MenuRow(Icons.Rounded.Edit, "Edit") {
            vm.setEditingApp(key)
            close()
        }
        MenuRow(if (app.isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, if (app.isHidden) "Unhide" else "Hide app") {
            vm.toggleAppHidden(key)
            close()
        }
        MenuRow(if (app.isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock, if (app.isLocked) "Remove lock" else "Lock app") {
            vm.toggleAppLocked(key)
            close()
        }
        MenuRow(Icons.Rounded.Info, "App info") {
            vm.openAppInfo(app)
            close()
        }
        if (!app.isSystemApp) {
            MenuRow(Icons.Rounded.Delete, "Uninstall", tint = Color(0xFFFF6B6B)) {
                vm.uninstallApp(app.packageName)
                close()
            }
        }
    }
}

/** Rename, change picture, category and swipe action of one app. */
@Composable
fun AppEditDialog(vm: MainViewModel) {
    val editingKey by vm.editingAppKey.collectAsState()
    val appMap by vm.appMap.collectAsState()
    val settings by vm.settings.collectAsState()
    val key = editingKey ?: return
    val app = appMap[key]
    if (app == null) {
        LaunchedEffect(key) { vm.setEditingApp(null) }
        return
    }
    val context = LocalContext.current
    var name by remember(key) { mutableStateOf(app.displayName) }
    var pickingSwipe by remember(key) { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            vm.setAppCustomIcon(key, uri.toString())
        }
    }
    val hasCustomIcon = settings.appOverrides[key]?.customIconUri != null
    val swipeTarget = app.swipeUpKey?.let { appMap[it] }

    AlertDialog(
        onDismissRequest = { vm.setEditingApp(null) },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconImage(app, 40.dp, iconShapeToCompose(settings.iconShape))
                Spacer(Modifier.width(12.dp))
                Text("Edit app", fontSize = 18.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Icon", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { picker.launch(arrayOf("image/*")) }) { Text("Choose picture") }
                    if (hasCustomIcon) TextButton(onClick = { vm.setAppCustomIcon(key, null) }) { Text("Reset") }
                }
                Text("Category", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    AppCategory.entries.forEach { c ->
                        FilterChip(
                            selected = app.category == c,
                            onClick = { vm.setAppCategory(key, c) },
                            label = { Text(c.title, fontSize = 12.sp) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { pickingSwipe = true }
                        .padding(vertical = 8.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Swipe up on icon", fontSize = 14.sp)
                        Text(swipeTarget?.displayName?.let { "Opens $it" } ?: "Nothing", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    }
                    if (swipeTarget != null) {
                        TextButton(onClick = { vm.setAppSwipeUp(key, null) }) { Text("Clear") }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Hide from app lists", fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(checked = app.isHidden, onCheckedChange = { vm.toggleAppHidden(key) })
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Ask for PIN to open", fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(checked = app.isLocked, onCheckedChange = { vm.toggleAppLocked(key) })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.renameApp(key, name.takeIf { it.trim() != app.label })
                vm.setEditingApp(null)
            }) { Text("Done") }
        }
    )

    if (pickingSwipe) {
        AppPickerDialog(
            title = "Swipe up opens",
            apps = appMap.values.filter { !it.isHidden && it.key != key }.sortedBy { it.displayName.lowercase() },
            vm = vm,
            onDismiss = { pickingSwipe = false },
            onPick = {
                vm.setAppSwipeUp(key, it.key)
                pickingSwipe = false
            }
        )
    }
}

/** A plain list of apps to choose one from. */
@Composable
fun AppPickerDialog(
    title: String,
    apps: List<AppEntry>,
    vm: MainViewModel,
    onDismiss: () -> Unit,
    onPick: (AppEntry) -> Unit
) {
    val settings by vm.settings.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 18.sp) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(apps, key = { it.key }) { a ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(a) }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                    ) {
                        AppIconImage(a, 36.dp, iconShapeToCompose(settings.iconShape))
                        Spacer(Modifier.width(14.dp))
                        Text(a.displayName, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
