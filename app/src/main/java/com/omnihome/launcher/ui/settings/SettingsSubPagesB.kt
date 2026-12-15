package com.omnihome.launcher.ui.settings

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.services.OmniAccessibilityService
import com.omnihome.launcher.ui.components.*
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import kotlin.math.roundToInt

@Composable
fun WidgetsStudioSettingsPage(vm: MainViewModel, settings: LauncherSettings) {
    SectionCard("Widgets & Studio") {
        ClickRow("Add a widget", "Built-in widgets & Android app widgets") {
            vm.setSettingsOpen(false)
            vm.openWidgetPicker(false)
        }
        ClickRow("Widget studio", "Design custom clocks, photos, counters & dashboards", value = "${settings.customWidgyConfigs.size} cards") {
            vm.setSettingsOpen(false)
            vm.setStudioOpen(true)
        }
    }
}

@Composable
fun WorkbenchSettingsPage(vm: MainViewModel, settings: LauncherSettings) {
    val strip = settings.workbenchStrip
    val resumeTick by vm.resumeTick.collectAsState()
    val accessibilityOn = remember(resumeTick) { OmniAccessibilityService.isConnected() }

    SectionCard("In-app Workbench strip") {
        SwitchRow(
            title = "Show Workbench handle in all apps",
            checked = strip.showHandleInAllApps,
            subtitle = if (accessibilityOn) {
                "Swipe or tap the edge handle inside any app to switch Workbench apps"
            } else {
                "Turn on Accessibility below so the handle works inside other apps"
            }
        ) { on ->
            vm.updateSettings { it.copy(workbenchStrip = it.workbenchStrip.copy(showHandleInAllApps = on)) }
            if (on && !accessibilityOn) {
                vm.requestPermission("accessibility")
            }
        }
        ChoiceRow(
            title = "Handle side",
            options = WorkbenchHandleSide.entries,
            selected = strip.side,
            label = { it.title }
        ) { side ->
            vm.updateSettings { it.copy(workbenchStrip = it.workbenchStrip.copy(side = side)) }
        }
        ChoiceRow(
            title = "Handle height",
            options = listOf(48, 64, 88),
            selected = strip.handleHeightDp,
            label = { "${it} dp" }
        ) { h ->
            vm.updateSettings { it.copy(workbenchStrip = it.workbenchStrip.copy(handleHeightDp = h)) }
        }
        var pos by remember(strip.handlePositionFraction) { mutableFloatStateOf(strip.handlePositionFraction) }
        SliderRow(
            title = "Handle vertical position",
            valueText = "${(pos * 100).roundToInt()}%",
            value = pos,
            range = 0.2f..0.8f,
            onFinished = {
                vm.updateSettings { it.copy(workbenchStrip = it.workbenchStrip.copy(handlePositionFraction = pos)) }
            }
        ) { pos = it }
        if (!accessibilityOn) {
            ClickRow(
                title = "Enable Accessibility for in-app strip",
                subtitle = "Needed to draw the Workbench strip & handle inside every app",
                value = "Off"
            ) {
                vm.requestPermission("accessibility")
            }
        }
    }

    SectionCard("Edit & save sets") {
        ClickRow(
            title = "Edit Workbench sets",
            subtitle = "Arrange 2–5 apps, test layouts & save reusable sets (${strip.activeKeys.size}/5 in strip)",
            value = "${settings.workbenchSets.size} sets"
        ) {
            vm.setSettingsOpen(false)
            vm.setWorkbenchOpen(true)
        }
        SwitchRow(
            title = "Show setup guide when multi-window needs permissions",
            checked = !settings.workbenchGuideShown
        ) { show ->
            vm.updateSettings { it.copy(workbenchGuideShown = !show) }
        }
    }

    if (settings.workbenchSets.isNotEmpty()) {
        SectionCard("Saved Workbench sets") {
            settings.workbenchSets.forEach { set ->
                ClickRow(
                    title = set.name,
                    subtitle = "${set.appKeys.size} apps • ${set.layout.title}",
                    value = "Open"
                ) {
                    vm.setSettingsOpen(false)
                    vm.launchWorkbenchSetById(set.id)
                }
            }
        }
    }
}

@Composable
fun GesturesEdgeSettingsPage(vm: MainViewModel, settings: LauncherSettings) {
    val apps by vm.apps.collectAsState()
    val appMap by vm.appMap.collectAsState()
    val g = settings.gestures
    fun set(transform: (GestureConfig) -> GestureConfig) = vm.updateSettings { it.copy(gestures = transform(it.gestures)) }
    fun pickApp(slot: String, appKey: String, updateAction: (GestureConfig) -> GestureConfig) {
        set { cfg -> updateAction(cfg).copy(appKeys = cfg.appKeys + (slot to appKey)) }
    }

    SectionCard("On empty space of the home screen") {
        GestureRow("doubleTap", "Double tap", g.doubleTap, g, apps, appMap, vm, { a -> set { it.copy(doubleTap = a) } }) { k -> pickApp("doubleTap", k) { it.copy(doubleTap = GestureAction.OPEN_APP) } }
        GestureRow("swipeUp", "Swipe up", g.swipeUp, g, apps, appMap, vm, { a -> set { it.copy(swipeUp = a) } }) { k -> pickApp("swipeUp", k) { it.copy(swipeUp = GestureAction.OPEN_APP) } }
        GestureRow("swipeDown", "Swipe down", g.swipeDown, g, apps, appMap, vm, { a -> set { it.copy(swipeDown = a) } }) { k -> pickApp("swipeDown", k) { it.copy(swipeDown = GestureAction.OPEN_APP) } }
        GestureRow("swipeDownRightCorner", "Swipe down from the top right", g.swipeDownRightCorner, g, apps, appMap, vm, { a -> set { it.copy(swipeDownRightCorner = a) } }) { k -> pickApp("swipeDownRightCorner", k) { it.copy(swipeDownRightCorner = GestureAction.OPEN_APP) } }
        GestureRow("pinchIn", "Pinch in", g.pinchIn, g, apps, appMap, vm, { a -> set { it.copy(pinchIn = a) } }) { k -> pickApp("pinchIn", k) { it.copy(pinchIn = GestureAction.OPEN_APP) } }
        GestureRow("pinchOut", "Pinch out", g.pinchOut, g, apps, appMap, vm, { a -> set { it.copy(pinchOut = a) } }) { k -> pickApp("pinchOut", k) { it.copy(pinchOut = GestureAction.OPEN_APP) } }
        GestureRow("twoFingerSwipeUp", "Two fingers up", g.twoFingerSwipeUp, g, apps, appMap, vm, { a -> set { it.copy(twoFingerSwipeUp = a) } }) { k -> pickApp("twoFingerSwipeUp", k) { it.copy(twoFingerSwipeUp = GestureAction.OPEN_APP) } }
        GestureRow("twoFingerSwipeDown", "Two fingers down", g.twoFingerSwipeDown, g, apps, appMap, vm, { a -> set { it.copy(twoFingerSwipeDown = a) } }) { k -> pickApp("twoFingerSwipeDown", k) { it.copy(twoFingerSwipeDown = GestureAction.OPEN_APP) } }
        GestureRow("homeButton", "Home button on the home screen", g.homeButton, g, apps, appMap, vm, { a -> set { it.copy(homeButton = a) } }) { k -> pickApp("homeButton", k) { it.copy(homeButton = GestureAction.OPEN_APP) } }
    }

    SectionCard("Shake & volume buttons") {
        GestureRow("shake", "Shake phone", g.shakeAction, g, apps, appMap, vm, { a -> set { it.copy(shakeAction = a) } }) { k -> pickApp("shake", k) { it.copy(shakeAction = GestureAction.OPEN_APP) } }
        GestureRow("volUpHold", "Volume Up hold", g.volumeUpHoldAction, g, apps, appMap, vm, { a -> set { it.copy(volumeUpHoldAction = a) } }) { k -> pickApp("volUpHold", k) { it.copy(volumeUpHoldAction = GestureAction.OPEN_APP) } }
        GestureRow("volDownHold", "Volume Down hold", g.volumeDownHoldAction, g, apps, appMap, vm, { a -> set { it.copy(volumeDownHoldAction = a) } }) { k -> pickApp("volDownHold", k) { it.copy(volumeDownHoldAction = GestureAction.OPEN_APP) } }
    }
    Text(
        "Shake runs only while OmniHome is open. Short volume presses still adjust volume normally; holding triggers the hotkey.",
        color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 6.dp)
    )

    EdgePanelSettingsSection(vm, settings)

    Text(
        "The iOS style keeps its own swipes: down for search, top right for Control Center. " +
            "Swipe up on an icon opens the second app you set for it under Edit.",
        color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 6.dp)
    )
    SectionCard("Needed for lock, screenshot, split screen & recent apps") {
        PermissionRows(vm, AllPermissionItems.filter { it.kind == "accessibility" })
    }
}

@Composable
fun RoutinesLayoutsSettingsPage(vm: MainViewModel, settings: LauncherSettings) {
    RoutinesLayoutsAndMoreSettingsSection(vm, settings)
}

@Composable
fun StyleSpecificSettingsPage(
    vm: MainViewModel,
    settings: LauncherSettings,
    initialStyle: HomeMode? = null
) {
    val context = LocalContext.current
    var selectedStyle by remember(initialStyle, settings.homeMode) {
        mutableStateOf(initialStyle ?: settings.homeMode)
    }

    PillTabs(
        tabs = listOf("Nova", "Smart", "Wave", "iOS"),
        selected = selectedStyle.ordinal
    ) { idx ->
        selectedStyle = HomeMode.entries[idx]
    }

    when (selectedStyle) {
        HomeMode.GRID -> {
            NovaSettingsSection(vm, settings)
            SectionCard("Nova pages") {
                ClickRow("Desktop", "Grid size, labels, wallpaper scroll, add or remove pages") { NovaSettingsNav.page = "desktop" }
                ClickRow("Dock", "Icons per row, style, pages, glass background & drawer button") { NovaSettingsNav.page = "dock" }
                ClickRow("App drawer", "Grid/list style, search bar, frequent row, new-app dot & sort") { NovaSettingsNav.page = "drawer" }
                ClickRow("Drawer tabs", "Create, rename, reorder & assign apps to custom tabs") { NovaSettingsNav.page = "tabs" }
                ClickRow("Drawer folders", "Create & edit folders inside the Nova drawer") { NovaSettingsNav.page = "folders" }
                ClickRow("Look & feel", "Theme, icon pack, folder shape, badge style & font") { NovaSettingsNav.page = "look" }
                ClickRow("Night mode", "Dark drawer & folder cards, schedule or follow system") { NovaSettingsNav.page = "night" }
                ClickRow("Nova gestures", "Home swipes, folder tap-first & icon swipe-down") { NovaSettingsNav.page = "gestures" }
                ClickRow("Hidden & locked", "Hide vault & lock apps with PIN or fingerprint") { NovaSettingsNav.page = "hide" }
            }
        }
        HomeMode.SMART -> {
            SmartSettingsSection(vm, settings)
        }
        HomeMode.WAVE -> {
            WaveSettingsSection(vm, settings)
        }
        HomeMode.IOS -> {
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
            IosSettingsSection(vm, settings)
        }
    }
}

@Composable
fun PrivacyLockSettingsPage(
    vm: MainViewModel,
    settings: LauncherSettings,
    onRequestChangePin: () -> Unit
) {
    SectionCard("Hidden and locked apps") {
        ClickRow("Hidden apps", "${settings.appOverrides.values.count { it.isHidden }} hidden. Opens after the PIN.") {
            vm.setSettingsOpen(false)
            vm.requestHiddenVault()
        }
        ClickRow("Locked apps", value = "${settings.appOverrides.values.count { it.isLocked }}") {
            vm.showToast("Hold any app and choose Lock to lock it")
        }
        ClickRow("Change PIN", if (settings.appLockPin == "1234") "Still the starter PIN 1234. Change it." else null) {
            onRequestChangePin()
        }
        SwitchRow("Fingerprint or face unlock", settings.useBiometricLock) { on ->
            vm.updateSettings { it.copy(useBiometricLock = on) }
        }
    }
    SectionCard("Notifications") {
        SwitchRow(
            title = "Hide notification message text",
            checked = settings.hideNotificationPreviews,
            subtitle = "Show app or sender without message body across launcher previews"
        ) { on ->
            vm.updateSettings { it.copy(hideNotificationPreviews = on) }
        }
    }
    SectionCard("Search") {
        ClickRow("Clear recent searches", value = "${settings.recentSearches.size}") { vm.clearRecentSearches() }
    }
    Text(
        "OmniHome has no account, no ads and no tracking. It goes online only for the weather, its own updates, and news feeds you add yourself.",
        color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 6.dp)
    )
}

@Composable
fun PermissionsSettingsPage(vm: MainViewModel) {
    Text(
        "Everything works without these, only the named feature stays empty. Allow what you want.",
        color = Color(0xFF94A3B8), fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 4.dp)
    )
    SectionCard { PermissionRows(vm) }
}

@Composable
fun BackupUpdatesAboutSettingsPage(
    vm: MainViewModel,
    settings: LauncherSettings,
    context: Context,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onRequestReset: () -> Unit
) {
    UpdateSection(vm, settings)
    SectionCard("Backup & restore") {
        ClickRow("Save a backup", "Home screens, widgets, folders and settings in one file") {
            onExportBackup()
        }
        ClickRow("Restore a backup", "Replaces everything with the file you choose") {
            onImportBackup()
        }
        ClickRow(
            title = "Reset ${settings.homeMode.title} layout",
            subtitle = "Builds the starter layout again (other styles are kept)",
            titleColor = Color(0xFFFF6B6B)
        ) {
            onRequestReset()
        }
    }
    SectionCard("About OmniHome") {
        val version = remember {
            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
        }
        ClickRow("OmniHome", "Nova, Smart, Wave and iOS styles with Workbench & Widget Studio", value = version) {}
        ClickRow("Reset style quick-tip cards", "Show the 3-step welcome card again when switching styles") {
            vm.updateSettings { it.copy(shownStyleHints = emptyList()) }
            vm.showToast("Quick-tip cards will appear again on style change")
        }
        var crashText by remember { mutableStateOf(com.omnihome.launcher.data.CrashLog.read(context)) }
        val lastCrash = crashText
        if (lastCrash == null) {
            ClickRow("Last crash", "No crash recorded. If OmniHome ever closes by itself, the reason shows here.") {}
        } else {
            ClickRow("Last crash", lastCrash.lineSequence().drop(4).firstOrNull()?.take(120) ?: "Tap to copy", value = "Copy") {
                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("OmniHome crash", lastCrash))
                vm.showToast("Crash details copied. Paste them to the developer.")
            }
            ClickRow("Clear crash record", "Remove the saved crash details") {
                com.omnihome.launcher.data.CrashLog.clear(context)
                crashText = null
            }
        }
    }
}

@Composable
internal fun GestureRow(
    slot: String,
    title: String,
    current: GestureAction,
    gestures: GestureConfig,
    apps: List<AppEntry>,
    appMap: Map<String, AppEntry>,
    vm: MainViewModel,
    onSelectAction: (GestureAction) -> Unit,
    onPickApp: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    var pickingApp by remember { mutableStateOf(false) }
    val tokens = LocalOmniTokens.current
    val chosenApp = gestures.appKeys[slot]?.let { appMap[it] }
    val rowValue = if (current == GestureAction.OPEN_APP) {
        chosenApp?.displayName?.let { "Open $it" } ?: "Choose app"
    } else {
        current.title
    }

    Column {
        ClickRow(title, value = rowValue) { open = true }
        if (current == GestureAction.OPEN_APP) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            ) {
                Text(
                    text = if (chosenApp != null) "Change app" else "Choose app",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tokens.accent.copy(alpha = 0.88f))
                        .clickable { pickingApp = true }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
                if (chosenApp != null) {
                    Text(
                        text = "Test",
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x26FFFFFF))
                            .clickable { vm.executeGesture(current, slot) }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }

    if (open) {
        BackHandler(enabled = true) { open = false }
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title, fontSize = 18.sp) },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(GestureAction.entries, key = { it.name }) { action ->
                        Text(
                            action.title,
                            fontSize = 15.sp,
                            fontWeight = if (action == current) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    open = false
                                    if (action == GestureAction.OPEN_APP) {
                                        pickingApp = true
                                    } else {
                                        onSelectAction(action)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
            dismissButton = if (current != GestureAction.NONE && (current != GestureAction.OPEN_APP || chosenApp != null)) {
                {
                    TextButton(onClick = {
                        open = false
                        vm.executeGesture(current, slot)
                    }) { Text("Test") }
                }
            } else null
        )
    }

    if (pickingApp) {
        BackHandler(enabled = true) { pickingApp = false }
        val visibleApps = remember(apps) { apps.filter { !it.isHidden } }
        AppPickerDialog(
            title = "Choose app for $title",
            apps = visibleApps,
            vm = vm,
            onDismiss = { pickingApp = false },
            onPick = { app ->
                onPickApp(app.key)
                pickingApp = false
            }
        )
    }
}

@Composable
internal fun ChangePinDialog(currentPin: String, onDismiss: () -> Unit, onChange: (String) -> Unit) {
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
