package com.omnihome.launcher.ui.workbench

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.theme.LocalOmniTokens

@Composable
fun AccessibilitySplitPromptDialog(
    appNames: List<String>,
    onAllow: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    val pairLabel = if (appNames.size >= 2) "${appNames[0]} and ${appNames[1]}" else "these two apps"
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xF5141824))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(26.dp))
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(tokens.accent.copy(alpha = 0.22f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallSplit,
                        contentDescription = null,
                        tint = tokens.accent
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Allow split-screen helper",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Needed to open $pairLabel side by side without Developer options.",
                        color = Color(0xAAFFFFFF),
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x14FFFFFF))
                    .padding(12.dp)
            ) {
                Text(
                    text = "Why OmniHome asks for Accessibility:",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "• After opening the first app, OmniHome triggers Android's split-screen toggle and places the second app beside it.\n" +
                        "• OmniHome never reads text, passwords or what appears inside your apps.\n" +
                        "• Turn on OmniHome in Accessibility, press Back to return here, and your split pair will open automatically.",
                    color = Color(0xCCFFFFFF),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Not now", color = Color.White)
                }
                Button(
                    onClick = onAllow,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Allow")
                }
            }
        }
    }
}

@Composable
fun FreeformGuideDialog(
    capability: FreeformCapability,
    canSplitFirstTwo: Boolean = false,
    onSplitFirstTwo: (() -> Unit)? = null,
    onRefresh: () -> Unit,
    onDismiss: (dontAskAgain: Boolean) -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalOmniTokens.current
    Dialog(onDismissRequest = { onDismiss(false) }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xF5141824))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(26.dp))
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(tokens.accent.copy(alpha = 0.22f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = tokens.accent
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Turn on Freeform Multi-Window",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Required by Android to open 2–5 apps in exact boxes.",
                        color = Color(0xAAFFFFFF),
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            StatusChipRow(
                label = "Enable freeform windows",
                enabled = capability.developerFreeformEnabled || capability.hasSystemFeature
            )
            Spacer(Modifier.height(6.dp))
            StatusChipRow(
                label = "Force activities to be resizable",
                enabled = capability.developerForceResizable
            )

            Spacer(Modifier.height(14.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x14FFFFFF))
                    .padding(12.dp)
            ) {
                Text(
                    text = "How to enable on this phone:",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "1. Open Developer options below (if hidden, tap Build number 7 times in Settings -> About phone).\n" +
                        "2. Switch on \"Enable freeform windows\".\n" +
                        "3. Switch on \"Force activities to be resizable\".\n" +
                        "4. Reboot once if your phone asks, then return here.",
                    color = Color(0xCCFFFFFF),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }

            Spacer(Modifier.height(16.dp))

            if (canSplitFirstTwo && onSplitFirstTwo != null) {
                OutlinedButton(
                    onClick = onSplitFirstTwo,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallSplit,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Open the first two in split screen", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { WorkbenchLauncher.openDeveloperOptions(context) },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Developer options", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh status",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { onDismiss(true) }) {
                    Text("Don't show again", color = Color(0x99FFFFFF), fontSize = 12.sp)
                }
                TextButton(onClick = { onDismiss(false) }) {
                    Text("Close", color = Color.White, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun StatusChipRow(label: String, enabled: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x10FFFFFF))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (enabled) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                contentDescription = null,
                tint = if (enabled) Color(0xFF4ADE80) else Color(0xFFFCA5A5),
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (enabled) "On" else "Off",
                color = if (enabled) Color(0xFF4ADE80) else Color(0xFFFCA5A5),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun SaveWorkbenchSetDialog(
    initialName: String,
    title: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Workspace name") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = name.trim().ifEmpty { "Workspace" }
                    onSave(trimmed)
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SavedWorkbenchSetsDialog(
    sets: List<WorkbenchSet>,
    appMap: Map<String, AppEntry>,
    onLoadSet: (WorkbenchSet) -> Unit,
    onLaunchSet: (WorkbenchSet) -> Unit,
    onRenameSet: (WorkbenchSet) -> Unit,
    onPinSet: (WorkbenchSet) -> Unit,
    onDeleteSet: (WorkbenchSet) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xF5141824))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(26.dp))
                .padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Saved Workspaces (${sets.size})",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (sets.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp)
                ) {
                    Text(
                        text = "No saved sets yet. Add 2 or more apps in Workbench and tap Save.",
                        color = Color(0x99FFFFFF),
                        fontSize = 13.sp
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                ) {
                    items(sets, key = { it.id }) { set ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0x16FFFFFF))
                                .clickable { onLoadSet(set) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = set.name,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    set.appKeys.take(5).forEach { key ->
                                        AppIconImage(
                                            app = appMap[key],
                                            size = 20.dp,
                                            shape = RoundedCornerShape(5.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = set.layout.title,
                                        color = Color(0x99FFFFFF),
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onLaunchSet(set) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Launch", tint = tokens.accent)
                            }
                            IconButton(
                                onClick = { onPinSet(set) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.Home, contentDescription = "Pin to Home", tint = Color.White)
                            }
                            IconButton(
                                onClick = { onRenameSet(set) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = Color.White)
                            }
                            IconButton(
                                onClick = { onDeleteSet(set) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color(0xFFFCA5A5))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WorkbenchAppPickerDialog(
    apps: List<AppEntry>,
    title: String = "Choose an app",
    onPick: (AppEntry) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val base = apps.filterNot { it.isVirtualSettings }
        val q = query.trim().lowercase()
        if (q.isEmpty()) base
        else base.filter { it.displayName.lowercase().contains(q) }
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xF5141824))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(26.dp))
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Apps, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search apps") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
            ) {
                items(filtered, key = { it.key }) { app ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPick(app) }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        AppIconImage(
                            app = app,
                            size = 36.dp,
                            shape = RoundedCornerShape(10.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = app.displayName,
                            color = Color.White,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}