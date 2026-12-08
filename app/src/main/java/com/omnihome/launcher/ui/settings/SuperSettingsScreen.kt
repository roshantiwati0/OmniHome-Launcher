package com.omnihome.launcher.ui.settings

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.components.ChoiceRow
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.FullSheet
import com.omnihome.launcher.ui.components.PillTabs
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.components.SliderRow
import com.omnihome.launcher.ui.components.SwatchRow
import com.omnihome.launcher.ui.components.SwitchRow
import com.omnihome.launcher.ui.theme.BuiltInThemePacks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Big cards to choose one of the four launcher styles. Also used on the first-run screen. */
@Composable
fun StyleCards(selected: HomeMode, onSelect: (HomeMode) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HomeMode.entries.forEach { mode ->
            val active = mode == selected
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (active) Color(0xFF1D2A4A) else Color(0xFF151824))
                    .border(if (active) 2.dp else 1.dp, if (active) Color(0xFF0A84FF) else Color(0x14FFFFFF), RoundedCornerShape(20.dp))
                    .clickable { onSelect(mode) }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(mode.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(mode.subtitle, color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp)
                }
                if (active) Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF0A84FF), modifier = Modifier.size(24.dp))
            }
        }
    }
}

private val pickableGestureActions = GestureAction.entries.filterNot { it == GestureAction.OPEN_APP }

@Composable
private fun GestureRow(title: String, current: GestureAction, onPick: (GestureAction) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ClickRow(title, value = current.title) { open = true }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title, fontSize = 18.sp) },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(pickableGestureActions, key = { it.name }) { action ->
                        Text(
                            action.title,
                            fontSize = 15.sp,
                            fontWeight = if (action == current) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onPick(action)
                                    open = false
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ChangePinDialog(currentPin: String, onDismiss: () -> Unit, onChange: (String) -> Unit) {
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = old, onValueChange = { old = it.filter(Char::isDigit).take(8) },
                    label = { Text("Current PIN") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation()
                )
                OutlinedTextField(
                    value = new, onValueChange = { new = it.filter(Char::isDigit).take(8) },
                    label = { Text("New PIN, 4 to 8 digits") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation()
                )
                error?.let { Text(it, color = Color(0xFFFF6B6B), fontSize = 13.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    old != currentPin.ifBlank { "1234" } -> error = "Current PIN is wrong"
                    new.length < 4 -> error = "New PIN needs at least 4 digits"
                    else -> onChange(new)
                }
            }) { Text("Change") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SuperSettingsScreen(vm: MainViewModel, settings: LauncherSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val iconPacks by vm.iconPacks.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var changingPin by remember { mutableStateOf(false) }
    var askReset by remember { mutableStateOf(false) }
    // Back steps to the first tab before it closes Settings
    BackHandler(enabled = tab != 0) { tab = 0 }
    val mode = settings.homeMode
    val gridMode = mode == HomeMode.GRID || mode == HomeMode.IOS
    val layout = if (mode == HomeMode.IOS) settings.ios else settings.nova

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = runCatching {
                    val json = vm.exportBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                    }
                }.isSuccess
                vm.showToast(if (ok) "Backup saved" else "Could not save the backup")
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
                }
                if (raw == null) vm.showToast("Could not read that file") else vm.importBackupJson(raw)
            }
        }
    }

    FullSheet(title = "Settings", subtitle = "OmniHome", onClose = { vm.setSettingsOpen(false) }) {
        PillTabs(listOf("Style", "Home", "Look", "Gestures", "Extras", "Privacy", "Permissions", "Update & backup"), tab) { tab = it }
        Column(
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            when (tab) {
                // ---------------------------------------------------- style
                0 -> {
                    Text(
                        "Each style keeps its own home screen. Switch any time, nothing is lost.",
                        color = Color(0xFF94A3B8), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    StyleCards(mode) { vm.updateSettings { s -> s.copy(homeMode = it) } }
                }

                // ----------------------------------------------------- home
                1 -> {
                    if (gridMode) {
                        SectionCard("${mode.title} grid") {
                            ChoiceRow("Columns", (3..7).toList(), layout.columns, { "$it" }) { vm.setGridSize(mode, it, layout.rows) }
                            ChoiceRow("Rows", (4..9).toList(), layout.rows, { "$it" }) { vm.setGridSize(mode, layout.columns, it) }
                            ChoiceRow("Dock icons", (3..7).toList(), layout.dockColumns, { "$it" }) { vm.setDockColumns(mode, it) }
                            if (mode == HomeMode.GRID) {
                                SwitchRow(
                                    "Half-step placing", settings.enableSubgridPositioning,
                                    "Icons can sit between two cells"
                                ) { on -> vm.updateSettings { it.copy(enableSubgridPositioning = on) } }
                                SwitchRow("Dock background", settings.dockShowGlassBackground) { on ->
                                    vm.updateSettings { it.copy(dockShowGlassBackground = on) }
                                }
                            }
                            SwitchRow("Wallpaper moves with pages", settings.wallpaperScroll) { on ->
                                vm.updateSettings { it.copy(wallpaperScroll = on) }
                            }
                        }
                    }
                    if (mode == HomeMode.SMART) {
                        SectionCard("Smart Launcher") {
                            SwitchRow(
                                "Category bar at the bottom", settings.smartCategoryBarBottom,
                                "Off puts it on the left side"
                            ) { on -> vm.updateSettings { it.copy(smartCategoryBarBottom = on) } }
                        }
                    }
                    if (mode == HomeMode.WAVE) {
                        SectionCard("Niagara") {
                            SwitchRow("App icons in the list", settings.waveShowIcons) { on ->
                                vm.updateSettings { it.copy(waveShowIcons = on) }
                            }
                            SwitchRow(
                                "Dots instead of icons", settings.minimalDotsInWaveMode,
                                "Shows a small dot when icons are off"
                            ) { on -> vm.updateSettings { it.copy(minimalDotsInWaveMode = on) } }
                        }
                    }
                    SectionCard("Icons") {
                        var size by remember(settings.iconSizePercent) { mutableFloatStateOf(settings.iconSizePercent.toFloat()) }
                        SliderRow(
                            "Icon size", "${size.toInt()}%", size, 70f..140f,
                            onFinished = { vm.updateSettings { it.copy(iconSizePercent = size.toInt()) } }
                        ) { size = it }
                        ChoiceRow("Label size", listOf(10, 11, 12, 13, 14), settings.labelSizeSp, { "$it" }) { v ->
                            vm.updateSettings { it.copy(labelSizeSp = v) }
                        }
                        SwitchRow("Names under icons", settings.showAppLabels) { on -> vm.updateSettings { it.copy(showAppLabels = on) } }
                        SwitchRow("Names in the dock", settings.showDockLabels) { on -> vm.updateSettings { it.copy(showDockLabels = on) } }
                        ChoiceRow("Notification badge", BadgeStyle.entries, settings.badgeStyle, { it.title }) { v ->
                            vm.updateSettings { it.copy(badgeStyle = v) }
                        }
                    }
                    SectionCard("App drawer and folders") {
                        ChoiceRow("Drawer layout", DrawerStyle.entries, settings.drawerStyle, { it.title }) { v ->
                            vm.updateSettings { it.copy(drawerStyle = v) }
                        }
                        ChoiceRow("Drawer columns", (3..7).toList(), settings.drawerColumns, { "$it" }) { v ->
                            vm.updateSettings { it.copy(drawerColumns = v) }
                        }
                        ChoiceRow("Folder look", FolderStyle.entries, settings.folderStyle, { it.title }) { v ->
                            vm.updateSettings { it.copy(folderStyle = v) }
                        }
                    }
                    SectionCard {
                        ClickRow("Reset this home screen", "Builds the ${mode.title} starter layout again", titleColor = Color(0xFFFF6B6B)) {
                            askReset = true
                        }
                    }
                }

                // ----------------------------------------------------- look
                2 -> {
                    SectionCard("Wallpaper") {
                        ClickRow("Change wallpaper", "Opens your phone's wallpaper picker") {
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }.onFailure { vm.showToast("No wallpaper app found") }
                        }
                        var dim by remember(settings.wallpaperDim) { mutableFloatStateOf(settings.wallpaperDim) }
                        SliderRow(
                            "Darken wallpaper", "${(dim * 100).toInt()}%", dim, 0f..0.7f,
                            onFinished = { vm.updateSettings { it.copy(wallpaperDim = dim) } }
                        ) { dim = it }
                        var blur by remember(settings.blurIntensity) { mutableFloatStateOf(settings.blurIntensity) }
                        SliderRow(
                            "Blur behind panels", "${blur.toInt()}", blur, 0f..60f,
                            onFinished = { vm.updateSettings { it.copy(blurIntensity = blur) } }
                        ) { blur = it }
                    }
                    SectionCard("Theme") {
                        ChoiceRow("Panels", ThemeStyle.entries, settings.themeStyle, { it.title }) { v ->
                            vm.updateSettings { it.copy(themeStyle = v) }
                        }
                        SwatchRow("Highlight colour", settings.accentOverrideHex ?: 0L) { c ->
                            vm.updateSettings { it.copy(accentOverrideHex = c) }
                        }
                        ClickRow("Take highlight colour from wallpaper", value = if (settings.accentOverrideHex == null) "On" else "Off") {
                            vm.updateSettings { it.copy(accentOverrideHex = null) }
                        }
                    }
                    SectionCard("Ready themes") {
                        BuiltInThemePacks.packs.forEach { pack ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.applyThemePack(pack) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Brush.linearGradient(listOf(Color(pack.accentHex), Color(pack.wallpaperColors.last()))))
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(pack.name, color = Color.White, fontSize = 15.sp)
                                    Text("${pack.themeStyle.title}, ${pack.iconShape.title.lowercase()} icons", color = Color(0xFF94A3B8), fontSize = 12.sp)
                                }
                                if (settings.selectedWallpaperPresetId == pack.id) {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF34C759), modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                    SectionCard("Icon shape and icon packs") {
                        ChoiceRow("Shape", IconShape.entries, settings.iconShape, { it.title }) { v ->
                            vm.updateSettings { it.copy(iconShape = v) }
                        }
                        Text(
                            if (iconPacks.isEmpty()) "No icon pack is installed. Install any icon pack from the Play Store and it shows up here."
                            else "Icon pack",
                            color = if (iconPacks.isEmpty()) Color(0xFF94A3B8) else Color.White,
                            fontSize = if (iconPacks.isEmpty()) 12.sp else 15.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                        if (iconPacks.isNotEmpty()) {
                            ClickRow("Phone's own icons", value = if (settings.selectedIconPackPackage == null) "In use" else null) {
                                vm.selectIconPack(null)
                            }
                            iconPacks.forEach { pack ->
                                ClickRow(pack.label, value = if (settings.selectedIconPackPackage == pack.packageName) "In use" else null) {
                                    vm.selectIconPack(pack.packageName)
                                }
                            }
                        }
                        ClickRow("Look for new icon packs") {
                            vm.refreshIconPacks()
                            vm.showToast("Checked for icon packs")
                        }
                    }
                }

                // ------------------------------------------------- gestures
                3 -> {
                    val g = settings.gestures
                    fun set(transform: (GestureConfig) -> GestureConfig) = vm.updateSettings { it.copy(gestures = transform(it.gestures)) }
                    SectionCard("On empty space of the home screen") {
                        GestureRow("Double tap", g.doubleTap) { a -> set { it.copy(doubleTap = a) } }
                        GestureRow("Swipe up", g.swipeUp) { a -> set { it.copy(swipeUp = a) } }
                        GestureRow("Swipe down", g.swipeDown) { a -> set { it.copy(swipeDown = a) } }
                        GestureRow("Swipe down from the top right", g.swipeDownRightCorner) { a -> set { it.copy(swipeDownRightCorner = a) } }
                        GestureRow("Pinch in", g.pinchIn) { a -> set { it.copy(pinchIn = a) } }
                        GestureRow("Pinch out", g.pinchOut) { a -> set { it.copy(pinchOut = a) } }
                        GestureRow("Two fingers up", g.twoFingerSwipeUp) { a -> set { it.copy(twoFingerSwipeUp = a) } }
                        GestureRow("Two fingers down", g.twoFingerSwipeDown) { a -> set { it.copy(twoFingerSwipeDown = a) } }
                        GestureRow("Home button on the home screen", g.homeButton) { a -> set { it.copy(homeButton = a) } }
                    }
                    Text(
                        "The iOS style keeps its own swipes: down for search, top right for Control Center. " +
                            "Swipe up on an icon opens the second app you set for it under Edit.",
                        color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    SectionCard("Needed for lock, screenshot and recent apps") {
                        PermissionRows(vm, AllPermissionItems.filter { it.kind == "accessibility" })
                    }
                }

                // --------------------------------------------------- extras
                4 -> {
                    SectionCard("iPhone extras") {
                        SwitchRow("Dynamic Island", settings.dynamicIslandEnabled, "Pill at the top with music, charging and notifications") { on ->
                            vm.updateSettings { it.copy(dynamicIslandEnabled = on) }
                        }
                        SwitchRow("Show it in every style", settings.dynamicIslandAllModes, "Off shows it only in the iOS style") { on ->
                            vm.updateSettings { it.copy(dynamicIslandAllModes = on) }
                        }
                        SwitchRow("Control Center", settings.controlCenterEnabled, "Off sends that gesture to the phone's quick settings") { on ->
                            vm.updateSettings { it.copy(controlCenterEnabled = on) }
                        }
                        SwitchRow("AssistiveTouch button", settings.assistiveTouchEnabled, "Floating button on the home screen") { on ->
                            vm.updateSettings { it.copy(assistiveTouchEnabled = on) }
                        }
                        SwitchRow(
                            "Floating button over other apps", settings.systemWideOverlayEnabled,
                            "Needs the \"Show over other apps\" permission"
                        ) { on ->
                            if (on && !isPermissionGranted(context, "overlay")) vm.requestPermission("overlay_enable")
                            else vm.setSystemWideOverlay(on)
                        }
                    }
                    SectionCard("Screen") {
                        SwitchRow("Hide status and navigation bars", settings.ultraImmersiveMode, "Swipe from the edge to see them") { on ->
                            vm.updateSettings { it.copy(ultraImmersiveMode = on) }
                        }
                    }
                    SectionCard("Widgets") {
                        ClickRow("Add a widget") {
                            vm.setSettingsOpen(false)
                            vm.openWidgetPicker(false)
                        }
                        ClickRow("Widget studio", "Design your own") {
                            vm.setSettingsOpen(false)
                            vm.setStudioOpen(true)
                        }
                    }
                }

                // -------------------------------------------------- privacy
                5 -> {
                    SectionCard("Hidden and locked apps") {
                        ClickRow("Hidden apps", "${settings.appOverrides.values.count { it.isHidden }} hidden. Opens after the PIN.") {
                            vm.setSettingsOpen(false)
                            vm.requestHiddenVault()
                        }
                        ClickRow("Locked apps", value = "${settings.appOverrides.values.count { it.isLocked }}") {
                            vm.showToast("Hold any app and choose Lock to lock it")
                        }
                        ClickRow("Change PIN", if (settings.appLockPin == "1234") "Still the starter PIN 1234. Change it." else null) { changingPin = true }
                        SwitchRow("Fingerprint or face unlock", settings.useBiometricLock) { on ->
                            vm.updateSettings { it.copy(useBiometricLock = on) }
                        }
                    }
                    SectionCard("Search") {
                        ClickRow("Clear recent searches", value = "${settings.recentSearches.size}") { vm.clearRecentSearches() }
                    }
                    Text(
                        "OmniHome has no account, no ads and no tracking. The only thing it loads from the internet is the weather.",
                        color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }

                // ---------------------------------------------- permissions
                6 -> {
                    Text(
                        "Everything works without these, only the named feature stays empty. Allow what you want.",
                        color = Color(0xFF94A3B8), fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    SectionCard { PermissionRows(vm) }
                }

                // --------------------------------------------------- backup
                else -> {
                    UpdateSection(vm, settings)
                    SectionCard("Backup") {
                        ClickRow("Save a backup", "Home screens, widgets, folders and settings in one file") {
                            exportLauncher.launch("omnihome-backup.json")
                        }
                        ClickRow("Restore a backup", "Replaces everything with the file you choose") {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                        }
                    }
                    SectionCard("About") {
                        val version = remember {
                            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
                        }
                        ClickRow("OmniHome", "Nova, Smart Launcher, Niagara and iOS styles with a widget studio", value = version) {}
                    }
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }

    if (changingPin) {
        ChangePinDialog(
            currentPin = settings.appLockPin,
            onDismiss = { changingPin = false },
            onChange = {
                vm.changePin(it)
                changingPin = false
            }
        )
    }
    if (askReset) {
        AlertDialog(
            onDismissRequest = { askReset = false },
            title = { Text("Reset the ${mode.title} home screen?") },
            text = { Text("Its icons, folders and widgets go back to the starter layout. Other styles and your apps are not touched.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.resetHome(mode)
                    askReset = false
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { askReset = false }) { Text("Cancel") } }
        )
    }
}
