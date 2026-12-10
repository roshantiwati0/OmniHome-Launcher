package com.omnihome.launcher.ui.components

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.ShortcutEntry
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.DOCK_PAGE
import com.omnihome.launcher.data.model.DrawerTab
import com.omnihome.launcher.data.model.GestureAction
import com.omnihome.launcher.data.model.GridItemType
import com.omnihome.launcher.data.model.HomeFolder
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.LayoutSeeder
import com.omnihome.launcher.data.model.NovaAction
import com.omnihome.launcher.data.model.NovaBinding
import com.omnihome.launcher.data.model.NovaConfig
import com.omnihome.launcher.data.model.NovaNightMode
import com.omnihome.launcher.data.model.defaultDrawerTabs
import com.omnihome.launcher.data.model.trimmed
import com.omnihome.launcher.data.model.withoutRef
import com.omnihome.launcher.ui.theme.iconShapeToCompose
import java.util.Calendar

// ------------------------------------------------------------------ night mode

/** Colours of a Nova panel: dark at night, light by day. */
class NovaPalette(
    val dark: Boolean,
    val background: Color,
    val text: Color,
    val subText: Color,
    val field: Color,
    val chip: Color
)

val NovaDarkPalette = NovaPalette(
    dark = true,
    background = Color(0xFF0B0D14),
    text = Color.White,
    subText = Color(0xB3FFFFFF),
    field = Color(0x29FFFFFF),
    chip = Color(0x1FFFFFFF)
)

val NovaLightPalette = NovaPalette(
    dark = false,
    background = Color(0xFFF4F5F7),
    text = Color(0xFF111827),
    subText = Color(0xFF4B5563),
    field = Color(0x16000000),
    chip = Color(0x12000000)
)

/** True while Nova's night mode is in effect. */
@Composable
fun novaIsNight(mode: NovaNightMode): Boolean {
    val systemDark = isSystemInDarkTheme()
    return when (mode) {
        NovaNightMode.ALWAYS -> true
        NovaNightMode.OFF -> false
        NovaNightMode.SYSTEM -> systemDark
        NovaNightMode.AUTO -> {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            hour >= 19 || hour < 7
        }
    }
}

@Composable
fun novaPalette(config: NovaConfig, wanted: Boolean): NovaPalette =
    if (!wanted || novaIsNight(config.nightMode)) NovaDarkPalette else NovaLightPalette

// ------------------------------------------------------------------ dialogs

/** A list of apps with check boxes, and a name field when [initialName] is given. */
@Composable
fun MultiAppPickerDialog(
    title: String,
    apps: List<AppEntry>,
    initial: List<String>,
    settings: LauncherSettings,
    initialName: String? = null,
    onDismiss: () -> Unit,
    onDone: (name: String, keys: List<String>) -> Unit
) {
    var name by remember { mutableStateOf(initialName ?: "") }
    var picked by remember { mutableStateOf(initial.toSet()) }
    var filter by remember { mutableStateOf("") }
    val shown = remember(apps, filter) {
        val f = filter.trim()
        if (f.isEmpty()) apps else apps.filter { it.displayName.contains(f, ignoreCase = true) }
    }
    val shape = iconShapeToCompose(settings.iconShape)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 18.sp) },
        text = {
            Column {
                if (initialName != null) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(30) },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    label = { Text("Find an app") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                )
                LazyColumn(
                    Modifier
                        .padding(top = 6.dp)
                        .heightIn(max = 320.dp)
                ) {
                    items(shown, key = { it.key }) { a ->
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
                            Text(
                                a.displayName, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Checkbox(checked = on, onCheckedChange = null)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                // apps that were already chosen keep their order, new ones go to the end
                val ordered = initial.filter { it in picked } + picked.filter { it !in initial }
                onDone(name.trim(), ordered)
            }) { Text("Done (${picked.size})") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ------------------------------------------------------------------ changes to settings

fun MainViewModel.novaUpdate(transform: (NovaConfig) -> NovaConfig) {
    updateSettings { it.copy(novaConfig = transform(it.novaConfig)) }
}

/** Runs what a Nova gesture is set to. [goDefaultPage] is how the caller scrolls home. */
fun MainViewModel.novaRun(binding: NovaBinding, context: Context, goDefaultPage: () -> Unit = {}) {
    when {
        binding.nova != NovaAction.NONE -> when (binding.nova) {
            NovaAction.NONE -> Unit
            NovaAction.DEFAULT_PAGE -> goDefaultPage()
            NovaAction.TOGGLE_DOCK -> novaUpdate { it.copy(dockEnabled = !it.dockEnabled) }
            NovaAction.LOCK_DESKTOP -> {
                val locked = !settings.value.novaConfig.lockDesktop
                novaUpdate { it.copy(lockDesktop = locked) }
                showToast(if (locked) "Desktop locked" else "Desktop unlocked")
            }
            NovaAction.HIDDEN_APPS -> requestHiddenVault()
            NovaAction.VOICE_SEARCH -> runCatching {
                context.startActivity(Intent(RecognizerIntent.ACTION_WEB_SEARCH).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { showToast("No voice search app found") }
            NovaAction.ASSISTANT -> runCatching {
                context.startActivity(Intent(Intent.ACTION_VOICE_COMMAND).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { showToast("No assistant app found") }
        }
        !binding.shortcutPkg.isNullOrBlank() && !binding.shortcutId.isNullOrBlank() -> {
            val sc = ShortcutEntry(
                packageName = binding.shortcutPkg,
                id = binding.shortcutId,
                label = binding.shortcutLabel ?: "",
                icon = null
            )
            startShortcut(sc)
        }
        binding.action == GestureAction.OPEN_APP -> binding.appKey?.let { launchKey(it) }
        else -> executeGesture(binding.action)
    }
}

/** More or fewer dock pages. Icons on a page that goes away move to free slots. */
fun MainViewModel.novaSetDockPages(pages: Int) {
    updateSettings { s ->
        val p = pages.coerceIn(1, 3)
        val layout = s.nova
        val max = layout.dockColumns * p
        val keep = layout.dockItems.filter { it.col.toInt() < max }
        val used = keep.map { it.col.toInt() }.toMutableSet()
        val moved = layout.dockItems.filter { it.col.toInt() >= max }.mapNotNull { item ->
            val slot = (0 until max).firstOrNull { it !in used } ?: return@mapNotNull null
            used.add(slot)
            item.copy(col = slot.toFloat())
        }
        s.copy(
            nova = layout.copy(items = layout.items.filter { it.page != DOCK_PAGE } + keep + moved),
            novaConfig = s.novaConfig.copy(dockPages = p)
        )
    }
}

fun MainViewModel.novaSwapPages(a: Int, b: Int) {
    updateSettings { s ->
        val layout = s.nova
        val range = 0 until layout.pageCount
        if (a == b || a !in range || b !in range) return@updateSettings s
        val items = layout.items.map {
            when (it.page) {
                a -> it.copy(page = b)
                b -> it.copy(page = a)
                else -> it
            }
        }
        val cfg = s.novaConfig
        val def = when (cfg.defaultPage) {
            a -> b
            b -> a
            else -> cfg.defaultPage
        }
        s.copy(nova = layout.copy(items = items), novaConfig = cfg.copy(defaultPage = def))
    }
}

/** Removes an empty page and closes the gap. */
fun MainViewModel.novaDeletePage(page: Int) {
    updateSettings { s ->
        val layout = s.nova
        if (layout.pageCount <= 1 || page !in 0 until layout.pageCount || layout.pageItems(page).isNotEmpty()) {
            return@updateSettings s
        }
        val items = layout.items.map { if (it.page > page) it.copy(page = it.page - 1) else it }
        val cfg = s.novaConfig
        val def = if (cfg.defaultPage > page) cfg.defaultPage - 1 else cfg.defaultPage
        s.copy(
            nova = layout.copy(items = items, pageCount = layout.pageCount - 1),
            novaConfig = cfg.copy(defaultPage = def.coerceIn(0, layout.pageCount - 2))
        )
    }
}

/** New drawer folder when [id] is null, otherwise changes one. No apps left deletes it. */
fun MainViewModel.novaSaveDrawerFolder(id: String?, name: String, keys: List<String>) {
    novaUpdate { c ->
        val clean = keys.distinct()
        // an app sits in one drawer folder at most
        val others = c.drawerFolders
            .map { if (it.id == id) it else it.copy(appKeys = it.appKeys - clean.toSet()) }
            .filter { it.id == id || it.appKeys.isNotEmpty() }
        when {
            id == null -> {
                if (clean.isEmpty()) c
                else c.copy(drawerFolders = others + HomeFolder(LayoutSeeder.newId("dfld"), name.ifBlank { "Folder" }, clean))
            }
            clean.isEmpty() -> c.copy(drawerFolders = others.filterNot { it.id == id })
            else -> c.copy(
                drawerFolders = others.map {
                    if (it.id == id) it.copy(name = name.ifBlank { it.name }, appKeys = clean) else it
                }
            )
        }
    }
}

fun MainViewModel.novaDeleteDrawerFolder(id: String) {
    novaUpdate { c -> c.copy(drawerFolders = c.drawerFolders.filterNot { it.id == id }) }
}

/** Renames a folder, whether it is on the desktop or in the drawer. */
fun MainViewModel.novaRenameFolder(id: String, name: String) {
    updateSettings { s ->
        val cfg = s.novaConfig
        if (cfg.drawerFolders.any { it.id == id }) {
            s.copy(
                novaConfig = cfg.copy(
                    drawerFolders = cfg.drawerFolders.map { if (it.id == id) it.copy(name = name.ifBlank { "Folder" }) else it }
                )
            )
        } else {
            s.copy(folders = s.folders.map { if (it.id == id) it.copy(name = name.ifBlank { "Folder" }) else it })
        }
    }
}

/** Sets which apps a folder holds. An empty desktop folder is removed together with its icon. */
fun MainViewModel.novaSetFolderApps(id: String, keys: List<String>) {
    updateSettings { s ->
        val clean = keys.distinct()
        val cfg = s.novaConfig
        when {
            cfg.drawerFolders.any { it.id == id } -> {
                val list = if (clean.isEmpty()) cfg.drawerFolders.filterNot { it.id == id }
                else cfg.drawerFolders.map {
                    if (it.id == id) it.copy(appKeys = clean) else it.copy(appKeys = it.appKeys - clean.toSet())
                }.filter { it.id == id || it.appKeys.isNotEmpty() }
                s.copy(novaConfig = cfg.copy(drawerFolders = list))
            }
            clean.isEmpty() -> s.copy(
                folders = s.folders.filterNot { it.id == id },
                nova = s.nova.withoutRef(GridItemType.FOLDER, id).trimmed(),
                ios = s.ios.withoutRef(GridItemType.FOLDER, id).trimmed()
            )
            else -> s.copy(folders = s.folders.map { if (it.id == id) it.copy(appKeys = clean) else it })
        }
    }
}

fun MainViewModel.novaSaveTab(tab: DrawerTab) {
    updateSettings { s ->
        val tabs = s.drawerTabs.ifEmpty { defaultDrawerTabs() }
        s.copy(drawerTabs = if (tabs.any { it.id == tab.id }) tabs.map { if (it.id == tab.id) tab else it } else tabs + tab)
    }
}

fun MainViewModel.novaDeleteTab(id: String) {
    updateSettings { s ->
        val tabs = s.drawerTabs.ifEmpty { defaultDrawerTabs() }
        if (tabs.size <= 1) s else s.copy(drawerTabs = tabs.filterNot { it.id == id })
    }
}

fun MainViewModel.novaMoveTab(id: String, delta: Int) {
    updateSettings { s ->
        val tabs = s.drawerTabs.ifEmpty { defaultDrawerTabs() }.toMutableList()
        val i = tabs.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j < 0 || j >= tabs.size) return@updateSettings s
        val moved = tabs.removeAt(i)
        tabs.add(j, moved)
        s.copy(drawerTabs = tabs)
    }
}
