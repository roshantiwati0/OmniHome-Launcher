package com.omnihome.launcher.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.services.OmniAccessibilityService
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.omniGlassCard
import kotlinx.coroutines.launch

@Composable
fun SuperSettingsScreen(
    settings: LauncherSettings,
    apps: List<AppEntry>,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onCreateFolder: (String, List<String>) -> Unit,
    onToggleSystemOverlay: (Boolean) -> Unit,
    onExportBackup: suspend () -> String,
    onImportBackup: (String) -> Unit,
    onShowToast: (String) -> Unit,
    onOpenStudio: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalOmniTokens.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var showRestoreDialog by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var pinDraft by remember { mutableStateOf(settings.appLockPin) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF5070A12))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column {
                Text("OmniHome Settings", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("All Pro Features Unlocked • Personal Edition", color = tokens.accentSecondary, fontSize = 11.sp)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, "Close", tint = Color.White)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. 1-Tap Home Mode Switcher
            item {
                SettingsSectionCard("Launcher Home Mode (Switch Anytime)") {
                    HomeMode.entries.forEach { mode ->
                        val active = settings.homeMode == mode
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) tokens.accent.copy(alpha = 0.35f) else Color(0x16FFFFFF))
                                .clickable { onUpdateSettings { it.copy(homeMode = mode) } }
                                .padding(12.dp)
                        ) {
                            RadioButton(selected = active, onClick = { onUpdateSettings { it.copy(homeMode = mode) } })
                            Column {
                                Text(mode.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(mode.subtitle, color = tokens.textSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            // 2. Permissions & Default Launcher Setup Wizard
            item {
                SettingsSectionCard("System Permissions & Default Launcher") {
                    PermissionRow(
                        title = "Set OmniHome as Default Launcher",
                        status = "System Home",
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    )
                    PermissionRow(
                        title = "Notification Access (Badges, Inline, Island)",
                        status = if (OmniNotificationListenerService.isConnected()) "Connected" else "Enable",
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    )
                    PermissionRow(
                        title = "Accessibility (Double-Tap Lock, Shot, Recents)",
                        status = if (OmniAccessibilityService.isConnected()) "Connected" else "Enable",
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    )
                    PermissionRow(
                        title = "Display Over Other Apps (System-Wide Island/Orb)",
                        status = if (Settings.canDrawOverlays(context)) "Granted" else "Grant",
                        onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    )
                    PermissionRow(
                        title = "Modify System Settings (Brightness Slider)",
                        status = if (Settings.System.canWrite(context)) "Granted" else "Grant",
                        onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    )
                }
            }

            // 3. iOS Overlays & Smart Features
            item {
                SettingsSectionCard("iOS Overlays, Niagara & Smart Features") {
                    ToggleRow("Dynamic Island Pill", settings.dynamicIslandEnabled) { v ->
                        onUpdateSettings { it.copy(dynamicIslandEnabled = v) }
                    }
                    ToggleRow("iOS Control Center", settings.controlCenterEnabled) { v ->
                        onUpdateSettings { it.copy(controlCenterEnabled = v) }
                    }
                    ToggleRow("Floating AssistiveTouch Orb", settings.assistiveTouchEnabled) { v ->
                        onUpdateSettings { it.copy(assistiveTouchEnabled = v) }
                    }
                    ToggleRow("System-Wide Overlay Service", settings.systemWideOverlayEnabled) { v ->
                        onToggleSystemOverlay(v)
                    }
                    ToggleRow("Minimal Dots in Wave Mode (Niagara)", settings.minimalDotsInWaveMode) { v ->
                        onUpdateSettings { it.copy(minimalDotsInWaveMode = v) }
                    }
                    ToggleRow("Ultra-Immersive Mode (Hide System Bars)", settings.ultraImmersiveMode) { v ->
                        onUpdateSettings { it.copy(ultraImmersiveMode = v) }
                    }
                }
            }

            // 4. Grid, Dock, Folders & Badges (Nova Features)
            item {
                SettingsSectionCard("Grid, Dock, Folders & Badges") {
                    Text("Grid Columns: ${settings.gridColumns}", color = Color.White, fontSize = 13.sp)
                    Slider(
                        value = settings.gridColumns.toFloat(),
                        onValueChange = { c -> onUpdateSettings { it.copy(gridColumns = c.toInt()) } },
                        valueRange = 3f..7f,
                        steps = 3
                    )
                    ToggleRow("Subgrid Positioning (Half-cell)", settings.enableSubgridPositioning) { v ->
                        onUpdateSettings { it.copy(enableSubgridPositioning = v) }
                    }
                    ToggleRow("Show App Labels", settings.showAppLabels) { v ->
                        onUpdateSettings { it.copy(showAppLabels = v) }
                    }
                    ToggleRow("Frosted Glass Dock Background", settings.dockShowGlassBackground) { v ->
                        onUpdateSettings { it.copy(dockShowGlassBackground = v) }
                    }
                    Text("Folder Style", color = tokens.textSecondary, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        FolderStyle.entries.forEach { st ->
                            FilterChip(
                                selected = settings.folderStyle == st,
                                onClick = { onUpdateSettings { it.copy(folderStyle = st) } },
                                label = { Text(st.title, fontSize = 11.sp) }
                            )
                        }
                    }
                    Text("Notification Badge Style", color = tokens.textSecondary, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BadgeStyle.entries.forEach { bs ->
                            FilterChip(
                                selected = settings.badgeStyle == bs,
                                onClick = { onUpdateSettings { it.copy(badgeStyle = bs) } },
                                label = { Text(bs.title, fontSize = 11.sp) }
                            )
                        }
                    }
                    FilledTonalButton(onClick = { showFolderDialog = true }) {
                        Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Home Folder")
                    }
                }
            }

            // 5. Gestures Mapper
            item {
                SettingsSectionCard("Home Gestures") {
                    GesturePicker("Double Tap", settings.gestures.doubleTap) { act ->
                        onUpdateSettings { it.copy(gestures = it.gestures.copy(doubleTap = act)) }
                    }
                    GesturePicker("Swipe Up", settings.gestures.swipeUp) { act ->
                        onUpdateSettings { it.copy(gestures = it.gestures.copy(swipeUp = act)) }
                    }
                    GesturePicker("Swipe Down", settings.gestures.swipeDown) { act ->
                        onUpdateSettings { it.copy(gestures = it.gestures.copy(swipeDown = act)) }
                    }
                    GesturePicker("Two-Finger Swipe Up", settings.gestures.twoFingerSwipeUp) { act ->
                        onUpdateSettings { it.copy(gestures = it.gestures.copy(twoFingerSwipeUp = act)) }
                    }
                    GesturePicker("Pinch In", settings.gestures.pinchIn) { act ->
                        onUpdateSettings { it.copy(gestures = it.gestures.copy(pinchIn = act)) }
                    }
                }
            }

            // 6. Security & App Lock
            item {
                SettingsSectionCard("App Lock & Hidden Vault Security") {
                    ToggleRow("Use Biometric (Fingerprint / Face)", settings.useBiometricLock) { v ->
                        onUpdateSettings { it.copy(useBiometricLock = v) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = pinDraft,
                            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinDraft = it },
                            label = { Text("4-Digit Lock PIN") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            if (pinDraft.length == 4) {
                                onUpdateSettings { it.copy(appLockPin = pinDraft) }
                                onShowToast("PIN Updated")
                            }
                        }) { Text("Save PIN") }
                    }
                }
            }

            // 7. Backup & Restore + Studio Shortcut
            item {
                SettingsSectionCard("Backup, Restore & Studio") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val json = onExportBackup()
                                    clipboard.setText(AnnotatedString(json))
                                    onShowToast("Full OmniHome backup JSON copied!")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Export Backup")
                        }
                        OutlinedButton(
                            onClick = { showRestoreDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Restore JSON")
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            onClose()
                            onOpenStudio()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Palette, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Open Widget & Theme Studio")
                    }
                }
            }
        }
    }

    if (showRestoreDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Restore OmniHome Backup") },
            text = {
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    label = { Text("Paste Backup JSON") },
                    maxLines = 6
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onImportBackup(jsonInput)
                    showRestoreDialog = false
                }) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showFolderDialog) {
        var folderName by remember { mutableStateOf("Favorites") }
        val selected = remember { mutableStateListOf<String>() }
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            title = { Text("Create Home Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        label = { Text("Folder Name") },
                        singleLine = true
                    )
                    Text("Select Apps (${selected.size}):", fontSize = 12.sp)
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                        items(apps.size) { idx ->
                            val app = apps[idx]
                            val checked = selected.contains(app.packageName)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (checked) selected.remove(app.packageName) else selected.add(app.packageName)
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(checked = checked, onCheckedChange = null)
                                Spacer(Modifier.width(8.dp))
                                Text(app.displayName, fontSize = 13.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreateFolder(folderName, selected.toList())
                    showFolderDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showFolderDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .omniGlassCard(22.dp, 0.72f)
            .padding(16.dp)
    ) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        content()
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(title, color = Color(0xFFE2E8F0), fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionRow(title: String, status: String, onClick: () -> Unit) {
    val tokens = LocalOmniTokens.current
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x16FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(title, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(status, color = tokens.accentSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GesturePicker(label: String, current: GestureAction, onSelect: (GestureAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val tokens = LocalOmniTokens.current
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x16FFFFFF))
            .clickable { expanded = true }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label, color = Color.White, fontSize = 13.sp)
        Box {
            Text(current.title, color = tokens.accentSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                GestureAction.entries.forEach { act ->
                    DropdownMenuItem(
                        text = { Text(act.title) },
                        onClick = {
                            expanded = false
                            onSelect(act)
                        }
                    )
                }
            }
        }
    }
}
