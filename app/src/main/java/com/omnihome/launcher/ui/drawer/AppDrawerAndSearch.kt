package com.omnihome.launcher.ui.drawer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.components.AppIconView
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.omniGlassCard

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerSheet(
    apps: List<AppEntry>,
    settings: LauncherSettings,
    hiddenVaultUnlocked: Boolean,
    onRequestVaultUnlock: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onSwipeUpApp: (AppEntry) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleDock: (String) -> Unit,
    onToggleHidden: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onRenameApp: (String, String) -> Unit,
    onUninstallApp: (AppEntry) -> Unit,
    onChangeDrawerStyle: (DrawerStyle) -> Unit,
    onClose: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    var query by remember { mutableStateOf("") }
    var showHiddenTab by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf("All") }

    val visibleApps = remember(apps, query, showHiddenTab, selectedTab, hiddenVaultUnlocked) {
        val base = if (showHiddenTab && hiddenVaultUnlocked) {
            apps.filter { it.isHidden }
        } else {
            apps.filter { !it.isHidden }
        }
        val tabFiltered = when (selectedTab) {
            "All" -> base
            "Social" -> base.filter { it.category == AppCategory.SOCIAL || it.category == AppCategory.COMMUNICATION }
            "Games" -> base.filter { it.category == AppCategory.GAMES }
            "Tools" -> base.filter { it.category == AppCategory.UTILITIES || it.category == AppCategory.PRODUCTIVITY || it.category == AppCategory.FINANCE }
            else -> base
        }
        if (query.isBlank()) tabFiltered
        else tabFiltered.filter { it.displayName.contains(query, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEB070A12))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        // Top Search + Style Switcher + Vault Button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search Drawer...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    if (!hiddenVaultUnlocked) onRequestVaultUnlock()
                    showHiddenTab = !showHiddenTab
                },
                modifier = Modifier
                    .size(46.dp)
                    .omniGlassCard(16.dp, 0.7f)
            ) {
                Icon(
                    if (showHiddenTab) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    "Hidden Vault",
                    tint = if (showHiddenTab) tokens.accentSecondary else Color.White
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Close Drawer", tint = Color.White)
            }
        }

        // Custom Drawer Tabs + Drawer Style Selector
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .padding(vertical = 10.dp)
                .horizontalScroll(rememberScrollState())
        ) {
            settings.drawerTabs.forEach { tab ->
                FilterChip(
                    selected = !showHiddenTab && selectedTab == tab,
                    onClick = { showHiddenTab = false; selectedTab = tab },
                    label = { Text(tab, fontSize = 11.sp) }
                )
            }
            Spacer(Modifier.width(8.dp))
            DrawerStyle.entries.forEach { st ->
                AssistChip(
                    onClick = { onChangeDrawerStyle(st) },
                    label = {
                        Text(
                            st.title.substringBefore(" "),
                            fontSize = 10.sp,
                            color = if (settings.drawerStyle == st) tokens.accentSecondary else tokens.textSecondary
                        )
                    }
                )
            }
        }

        if (showHiddenTab && !hiddenVaultUnlocked) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Button(onClick = onRequestVaultUnlock) {
                    Icon(Icons.Rounded.Fingerprint, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Unlock Hidden Vault")
                }
            }
        } else {
            when (settings.drawerStyle) {
                DrawerStyle.VERTICAL, DrawerStyle.CATEGORIES -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(settings.gridColumns),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(visibleApps, key = { it.packageName }) { app ->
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
                }
                DrawerStyle.HORIZONTAL -> {
                    val perPage = settings.gridColumns * 5
                    val pages = visibleApps.chunked(perPage).ifEmpty { listOf(emptyList()) }
                    val pager = rememberPagerState(pageCount = { pages.size })
                    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { p ->
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(settings.gridColumns),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(pages[p], key = { it.packageName }) { app ->
                                AppIconView(
                                    app = app,
                                    iconShape = settings.iconShape,
                                    badgeStyle = settings.badgeStyle,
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
                DrawerStyle.LIST -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(visibleApps, key = { it.packageName }) { app ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .omniGlassCard(16.dp, 0.5f)
                                    .clickable { onLaunchApp(app) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                AppIconView(
                                    app = app,
                                    iconShape = settings.iconShape,
                                    badgeStyle = settings.badgeStyle,
                                    showLabel = false,
                                    iconSize = 40.dp,
                                    onTap = { onLaunchApp(app) },
                                    onSwipeUp = { onSwipeUpApp(app) },
                                    onToggleFavorite = { onToggleFavorite(app.packageName) },
                                    onToggleDock = { onToggleDock(app.packageName) },
                                    onToggleHidden = { onToggleHidden(app.packageName) },
                                    onToggleLock = { onToggleLock(app.packageName) },
                                    onRename = { onRenameApp(app.packageName, it) },
                                    onUninstall = { onUninstallApp(app) }
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.displayName, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                    Text(app.category.title, color = tokens.textSecondary, fontSize = 11.sp)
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
fun SmartSearchOverlay(
    query: String,
    apps: List<AppEntry>,
    contacts: List<ContactSearchResult>,
    mathResult: String?,
    settings: LauncherSettings,
    onQueryChange: (String) -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onCallContact: (String) -> Unit,
    onWebSearch: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    val matchingApps = remember(query, apps) {
        val visible = apps.filter { !it.isHidden }
        if (query.isBlank()) visible.sortedByDescending { it.usageScore }.take(8)
        else visible.filter { it.displayName.contains(query, ignoreCase = true) }.take(12)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE005070E))
            .clickable { onDismiss() }
            .statusBarsPadding()
            .padding(16.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) {}
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Apps, contacts, math (250*18), 10 km to mi...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = tokens.accentSecondary) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Rounded.Close, null)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, "Close", tint = Color.White)
                }
            }

            // Inline Math & Unit Conversion Card (Smart Launcher feature)
            if (!mathResult.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .omniGlassCard(18.dp, 0.78f)
                        .padding(14.dp)
                ) {
                    Text("Calculator / Converter", color = tokens.accentSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("= $mathResult", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (matchingApps.isNotEmpty()) {
                    item {
                        Text(if (query.isBlank()) "Frequent Apps" else "Apps", color = tokens.textSecondary, fontSize = 12.sp)
                    }
                    item {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.heightIn(max = 260.dp)
                        ) {
                            items(matchingApps, key = { it.packageName }) { app ->
                                AppIconView(
                                    app = app,
                                    iconShape = settings.iconShape,
                                    badgeStyle = settings.badgeStyle,
                                    onTap = {
                                        onDismiss()
                                        onLaunchApp(app)
                                    },
                                    onSwipeUp = {},
                                    onToggleFavorite = {},
                                    onToggleDock = {},
                                    onToggleHidden = {},
                                    onToggleLock = {},
                                    onRename = {},
                                    onUninstall = {}
                                )
                            }
                        }
                    }
                }

                if (contacts.isNotEmpty()) {
                    item {
                        Text("Contacts", color = tokens.textSecondary, fontSize = 12.sp)
                    }
                    items(contacts, key = { it.id + it.phoneNumber }) { contact ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .omniGlassCard(16.dp, 0.65f)
                                .clickable { onCallContact(contact.phoneNumber) }
                                .padding(12.dp)
                        ) {
                            Column {
                                Text(contact.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(contact.phoneNumber, color = tokens.textSecondary, fontSize = 12.sp)
                            }
                            Icon(Icons.Rounded.Call, "Call", tint = Color(0xFF4ADE80))
                        }
                    }
                }

                if (query.isNotBlank()) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .omniGlassCard(16.dp, 0.65f)
                                .clickable {
                                    onDismiss()
                                    onWebSearch(query)
                                }
                                .padding(14.dp)
                        ) {
                            Icon(Icons.Rounded.Public, null, tint = tokens.accentSecondary)
                            Spacer(Modifier.width(10.dp))
                            Text("Search web for \"$query\"", color = Color.White, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}
