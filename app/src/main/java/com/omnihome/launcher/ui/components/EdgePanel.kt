package com.omnihome.launcher.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.ContactSearchResult
import com.omnihome.launcher.data.model.EdgeContact
import com.omnihome.launcher.data.model.EdgePanelConfig
import com.omnihome.launcher.data.model.EdgePanelSide
import com.omnihome.launcher.data.model.ShortcutEntry
import com.omnihome.launcher.data.model.TodoItem
import com.omnihome.launcher.ui.look.omniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.OmniVisualTokens
import androidx.compose.ui.text.style.TextDecoration
import kotlinx.coroutines.launch

@Composable
fun EdgePanelOverlay(
    config: EdgePanelConfig,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    apps: List<AppEntry>,
    appMap: Map<String, AppEntry>,
    todoItems: List<TodoItem>,
    onUpdateConfig: (EdgePanelConfig) -> Unit,
    onLaunchApp: (AppEntry, Rect?) -> Unit,
    onLoadShortcuts: suspend (AppEntry) -> List<ShortcutEntry>,
    onStartShortcut: (ShortcutEntry) -> Unit,
    onAddTodo: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onSearchContacts: suspend (String) -> List<ContactSearchResult>,
    onRequestPermission: (String) -> Unit,
    onOpenEdgeSettings: () -> Unit
) {
    if (!config.enabled) return
    val motion = LocalOmniMotion.current
    val haptic = rememberOmniHaptic()
    val tokens = LocalOmniTokens.current
    val liquid = LocalOmniLiquidGlass.current

    var showAppsPicker by remember { mutableStateOf(false) }
    var showShortcutAppsPicker by remember { mutableStateOf(false) }
    var showContactPicker by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenH = maxHeight
        if (!open) {
            val handleY = (screenH - config.handleHeightDp.dp) * config.handleYFraction.coerceIn(0.08f, 0.88f)
            val isRight = config.side == EdgePanelSide.RIGHT
            var dragAccum by remember { mutableFloatStateOf(0f) }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(if (isRight) Alignment.TopEnd else Alignment.TopStart)
                    .offset(y = handleY)
                    .width(config.handleWidthDp.dp.coerceIn(10.dp, 36.dp))
                    .height(config.handleHeightDp.dp.coerceIn(48.dp, 180.dp))
                    .clip(
                        if (isRight) RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)
                        else RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp)
                    )
                    .background(Color(config.colorHex).copy(alpha = config.alpha.coerceIn(0.12f, 0.9f)))
                    .clickable {
                        haptic(OmniHapticKind.SNAP)
                        onOpenChange(true)
                    }
                    .pointerInput(config.side) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragAccum = 0f },
                            onHorizontalDrag = { change, drag ->
                                change.consume()
                                dragAccum += drag
                                val trigger = if (isRight) dragAccum < -28f else dragAccum > 28f
                                if (trigger) {
                                    haptic(OmniHapticKind.SNAP)
                                    onOpenChange(true)
                                }
                            }
                        )
                    }
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height((config.handleHeightDp * 0.5f).dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.72f))
                )
            }
        }

        AnimatedVisibility(
            visible = open,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x55000000))
                    .pointerInput(Unit) { detectTapGestures { onOpenChange(false) } }
            )
        }

        val fromRight = config.side == EdgePanelSide.RIGHT
        AnimatedVisibility(
            visible = open,
            enter = slideInHorizontally(
                animationSpec = OmniMotion.spec(motion, OmniMotion.SHEET_STIFFNESS, OmniMotion.SHEET_DAMPING, IntOffset(1, 0)),
                initialOffsetX = { if (fromRight) it else -it }
            ),
            exit = slideOutHorizontally(
                animationSpec = OmniMotion.spec(motion, OmniMotion.SHEET_STIFFNESS, OmniMotion.SHEET_DAMPING, IntOffset(1, 0)),
                targetOffsetX = { if (fromRight) it else -it }
            ),
            modifier = Modifier
                .align(if (fromRight) Alignment.CenterEnd else Alignment.CenterStart)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 36.dp, horizontal = 10.dp)
        ) {
            EdgePanelSheetContent(
                config = config,
                apps = apps,
                appMap = appMap,
                todoItems = todoItems,
                liquid = liquid,
                tokens = tokens,
                onClose = { onOpenChange(false) },
                onLaunchApp = { app, rect ->
                    onOpenChange(false)
                    onLaunchApp(app, rect)
                },
                onLoadShortcuts = onLoadShortcuts,
                onStartShortcut = {
                    onOpenChange(false)
                    onStartShortcut(it)
                },
                onAddTodo = onAddTodo,
                onToggleTodo = onToggleTodo,
                onDeleteTodo = onDeleteTodo,
                onRemoveContact = { id ->
                    onUpdateConfig(config.copy(contacts = config.contacts.filterNot { it.id == id }))
                },
                onOpenAppsPicker = { showAppsPicker = true },
                onOpenContactPicker = { showContactPicker = true },
                onOpenShortcutAppsPicker = { showShortcutAppsPicker = true },
                onOpenEdgeSettings = {
                    onOpenChange(false)
                    onOpenEdgeSettings()
                }
            )
        }
    }

    if (showAppsPicker) {
        EdgeAppMultiPickerDialog(
            title = "Edge Panel Apps",
            apps = apps,
            selectedKeys = config.appKeys.toSet(),
            onSave = { keys ->
                onUpdateConfig(config.copy(appKeys = keys))
                showAppsPicker = false
            },
            onDismiss = { showAppsPicker = false }
        )
    }
    if (showShortcutAppsPicker) {
        EdgeAppMultiPickerDialog(
            title = "Shortcut Source Apps (max 4)",
            apps = apps,
            selectedKeys = config.shortcutApps.toSet(),
            maxCount = 4,
            onSave = { keys ->
                onUpdateConfig(config.copy(shortcutApps = keys))
                showShortcutAppsPicker = false
            },
            onDismiss = { showShortcutAppsPicker = false }
        )
    }
    if (showContactPicker) {
        EdgeContactPickerDialog(
            existing = config.contacts,
            onSearchContacts = onSearchContacts,
            onRequestContactsPermission = { onRequestPermission("contacts") },
            onAddContact = { c ->
                if (config.contacts.none { it.phoneNumber == c.phoneNumber }) {
                    onUpdateConfig(config.copy(contacts = config.contacts + c))
                }
                showContactPicker = false
            },
            onDismiss = { showContactPicker = false }
        )
    }
}
@Composable
private fun EdgePanelSheetContent(
    config: EdgePanelConfig,
    apps: List<AppEntry>,
    appMap: Map<String, AppEntry>,
    todoItems: List<TodoItem>,
    liquid: Boolean,
    tokens: OmniVisualTokens,
    onClose: () -> Unit,
    onLaunchApp: (AppEntry, Rect?) -> Unit,
    onLoadShortcuts: suspend (AppEntry) -> List<ShortcutEntry>,
    onStartShortcut: (ShortcutEntry) -> Unit,
    onAddTodo: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onRemoveContact: (String) -> Unit,
    onOpenAppsPicker: () -> Unit,
    onOpenContactPicker: () -> Unit,
    onOpenShortcutAppsPicker: () -> Unit,
    onOpenEdgeSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
    val titles = listOf("Apps", "People", "Shortcuts", "To-do")
    val icons = listOf(Icons.Rounded.Apps, Icons.Rounded.Person, Icons.Rounded.Bolt, Icons.Rounded.Checklist)

    val chosenApps = remember(config.appKeys, apps, appMap) {
        val picked = config.appKeys.mapNotNull { appMap[it] }
        picked.ifEmpty {
            apps.sortedByDescending { it.usageScore }.take(8)
        }
    }

    val shortcutSourceApps = remember(config.shortcutApps, apps, appMap) {
        val picked = config.shortcutApps.mapNotNull { appMap[it] }
        picked.ifEmpty { apps.take(3) }
    }

    var loadedShortcuts by remember { mutableStateOf<List<ShortcutEntry>>(emptyList()) }
    LaunchedEffect(shortcutSourceApps, pagerState.currentPage) {
        if (pagerState.currentPage == 2) {
            val all = ArrayList<ShortcutEntry>()
            for (app in shortcutSourceApps.take(4)) {
                all.addAll(onLoadShortcuts(app).take(3))
            }
            loadedShortcuts = all
        }
    }

    Column(
        modifier = Modifier
            .width(304.dp)
            .fillMaxHeight(0.84f)
            .omniLiquidGlass(
                shape = RoundedCornerShape(28.dp),
                tokens = tokens,
                liquidGlass = liquid,
                surfaceAlpha = config.panelAlpha.coerceIn(0.45f, 0.98f)
            )
            .padding(14.dp)
    ) {
        // Header + tabs
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Edge Panel • ${titles[pagerState.currentPage]}",
                color = tokens.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onOpenEdgeSettings, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Settings, contentDescription = "Edge panel settings", tint = tokens.textPrimary, modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = tokens.textPrimary, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            for (i in 0..3) {
                val selected = pagerState.currentPage == i
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) tokens.accent else tokens.textPrimary.copy(alpha = 0.08f))
                        .clickable { scope.launch { pagerState.animateScrollToPage(i) } }
                        .padding(vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = icons[i],
                        contentDescription = titles[i],
                        tint = if (selected) Color.White else tokens.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { page ->
            when (page) {
                0 -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(chosenApps, key = { it.key }) { app ->
                                val itemBounds = remember { BoundsHolder() }
                                val iconBounds = remember { BoundsHolder() }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .onGloballyPositioned { itemBounds.rect = it.boundsInRoot() }
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            val target = if (iconBounds.rect.width > 4f) iconBounds.rect else itemBounds.rect
                                            onLaunchApp(app, target)
                                        }
                                        .padding(6.dp)
                                ) {
                                    AppIconImage(
                                        app = app,
                                        size = 46.dp,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .trackIconBounds(app.key)
                                            .onGloballyPositioned { if (it.isAttached) iconBounds.rect = it.boundsInRoot() }
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = app.displayName,
                                        color = tokens.textPrimary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        TextButton(onClick = onOpenAppsPicker, modifier = Modifier.align(Alignment.End)) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Choose apps")
                        }
                    }
                }
                1 -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (config.contacts.isEmpty()) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                                Text("Add favourite contacts to call or message fast.", color = tokens.textSecondary, fontSize = 12.sp, textAlign = TextAlign.Center)
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                items(config.contacts, key = { it.id }) { contact ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(tokens.textPrimary.copy(alpha = 0.08f))
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(tokens.accent.copy(alpha = 0.25f))
                                        ) {
                                            Text(
                                                text = contact.name.take(1).uppercase(),
                                                color = tokens.textPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(contact.name, color = tokens.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(contact.phoneNumber, color = tokens.textSecondary, fontSize = 11.sp, maxLines = 1)
                                        }
                                        IconButton(
                                            onClick = {
                                                val hasCall = context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
                                                val action = if (hasCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(action, Uri.parse("tel:${Uri.encode(contact.phoneNumber)}"))
                                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }
                                                onClose()
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.Call, contentDescription = "Call", tint = Color(0xFF4ADE80), modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(contact.phoneNumber)}"))
                                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }
                                                onClose()
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.Forum, contentDescription = "Message", tint = tokens.accent, modifier = Modifier.size(17.dp))
                                        }
                                        IconButton(onClick = { onRemoveContact(contact.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = tokens.textSecondary, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                        }
                        TextButton(onClick = onOpenContactPicker, modifier = Modifier.align(Alignment.End)) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add person")
                        }
                    }
                }
                2 -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (loadedShortcuts.isEmpty()) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                                Text(
                                    text = "No shortcuts available right now. Choose source apps or set OmniHome as default launcher.",
                                    color = tokens.textSecondary,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                items(loadedShortcuts, key = { "${it.packageName}/${it.id}" }) { sc ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(tokens.textPrimary.copy(alpha = 0.08f))
                                            .clickable { onStartShortcut(sc) }
                                            .padding(horizontal = 10.dp, vertical = 9.dp)
                                    ) {
                                        if (sc.icon != null) {
                                            Image(sc.icon, contentDescription = null, modifier = Modifier.size(24.dp).clip(CircleShape))
                                        } else {
                                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(22.dp))
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sc.label, color = tokens.textPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(sc.packageName, color = tokens.textSecondary, fontSize = 10.sp, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                        TextButton(onClick = onOpenShortcutAppsPicker, modifier = Modifier.align(Alignment.End)) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Choose shortcut apps")
                        }
                    }
                }
                else -> {
                    var draft by remember { mutableStateOf("") }
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                singleLine = true,
                                placeholder = { Text("Quick task") },
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val t = draft.trim()
                                    if (t.isNotEmpty()) {
                                        onAddTodo(t)
                                        draft = ""
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add task", tint = tokens.accent)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            items(todoItems, key = { it.id }) { item ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(tokens.textPrimary.copy(alpha = 0.08f))
                                        .clickable { onToggleTodo(item.id) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (item.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (item.done) tokens.accent else tokens.textSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = item.text,
                                        color = if (item.done) tokens.textSecondary else tokens.textPrimary,
                                        fontSize = 13.sp,
                                        textDecoration = if (item.done) TextDecoration.LineThrough else null,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconButton(onClick = { onDeleteTodo(item.id) }, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = tokens.textSecondary, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EdgeAppMultiPickerDialog(
    title: String,
    apps: List<AppEntry>,
    selectedKeys: Set<String>,
    maxCount: Int = 18,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var chosen by remember(selectedKeys) { mutableStateOf(selectedKeys.toList()) }
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.displayName.lowercase().contains(q) }
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF5141824))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
                .padding(18.dp)
        ) {
            Text("$title (${chosen.size}/$maxCount)", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search apps") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                items(filtered, key = { it.key }) { app ->
                    val on = app.key in chosen
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                chosen = if (on) chosen - app.key
                                else if (chosen.size < maxCount) chosen + app.key else chosen
                            }
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                    ) {
                        AppIconImage(app = app, size = 34.dp, shape = RoundedCornerShape(10.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(app.displayName, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        if (on) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0xFF4ADE80))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = { onSave(chosen) }) { Text("Save") }
            }
        }
    }
}

@Composable
private fun EdgeContactPickerDialog(
    existing: List<EdgeContact>,
    onSearchContacts: suspend (String) -> List<ContactSearchResult>,
    onRequestContactsPermission: () -> Unit,
    onAddContact: (EdgeContact) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val hasPerm = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<ContactSearchResult>>(emptyList()) }
    LaunchedEffect(query, hasPerm) {
        if (hasPerm) results = onSearchContacts(query)
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF5141824))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
                .padding(18.dp)
        ) {
            Text("Add Person to Edge Panel", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            if (!hasPerm) {
                Text("Contacts access is needed to pick from your phone book.", color = Color(0xCCFFFFFF), fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onRequestContactsPermission) { Text("Grant Contacts access") }
            } else {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = { Text("Search name or number") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                    items(results, key = { it.id }) { c ->
                        val added = existing.any { it.phoneNumber == c.phoneNumber }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !added) {
                                    onAddContact(EdgeContact(c.id, c.name, c.phoneNumber))
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.name, color = Color.White, fontSize = 14.sp)
                                Text(c.phoneNumber, color = Color(0x99FFFFFF), fontSize = 11.sp)
                            }
                            if (added) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0xFF4ADE80))
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    }
}