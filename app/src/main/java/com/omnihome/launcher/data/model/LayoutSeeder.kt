package com.omnihome.launcher.data.model

import java.util.UUID

/**
 * Builds the first-run layout of every launcher style from the apps that are
 * really on the phone, and keeps layouts in step when apps come and go.
 */
object LayoutSeeder {

    fun newId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().take(8)}"

    private class Picker(private val apps: List<AppEntry>, private val roles: Map<String, String>) {
        private val used = LinkedHashSet<String>()

        fun byRole(role: String, vararg words: String): String? {
            val pkg = roles[role]
            val hit = apps.firstOrNull { !it.isHidden && it.packageName == pkg && it.key !in used }
                ?: byWords(*words)?.let { k -> apps.firstOrNull { it.key == k } }
            return hit?.key?.also { used.add(it) }
        }

        fun byWords(vararg words: String): String? {
            for (w in words) {
                // Capitalised words match the visible name exactly, others match the package id.
                val byLabel = w.first().isUpperCase()
                val hit = apps.firstOrNull { a ->
                    !a.isHidden && a.key !in used &&
                        if (byLabel) a.label.equals(w, true) else a.packageName.contains(w, true)
                }
                if (hit != null) return hit.key
            }
            return null
        }

        fun take(vararg words: String): String? = byWords(*words)?.also { used.add(it) }

        fun fill(target: Int, current: List<String>): List<String> {
            val out = current.toMutableList()
            for (a in apps) {
                if (out.size >= target) break
                if (!a.isHidden && a.key !in used) {
                    out.add(a.key)
                    used.add(a.key)
                }
            }
            return out
        }
    }

    private fun commonPicks(p: Picker): List<String> = listOfNotNull(
        p.byRole("phone", "dialer", "Phone"),
        p.byRole("sms", "messaging", ".mms", "Messages"),
        p.byRole("browser", "com.android.chrome", "browser"),
        p.byRole("camera", "camera", "Camera"),
        p.byRole("gallery", "apps.photos", "gallery", "Photos", "Gallery"),
        p.take("com.android.vending"),
        p.take("com.whatsapp"),
        p.take("com.google.android.youtube"),
        p.byRole("maps", "apps.maps", "Maps"),
        p.take("com.android.settings", "Settings"),
        p.byRole("music", "spotify", "music", "Music"),
        p.byRole("mail", "com.google.android.gm", "Gmail"),
        p.byRole("calendar", "calendar", "Calendar"),
        p.byRole("contacts", "contacts", "Contacts")
    )

    fun seed(settings: LauncherSettings, apps: List<AppEntry>, roles: Map<String, String>): LauncherSettings {
        if (apps.isEmpty()) return settings
        var s = settings
        var widgets = s.widgets

        fun widget(kind: ReadyWidgetKind, style: WidgetStyle = WidgetStyle()): WidgetInstance {
            val w = WidgetInstance(id = newId("w"), readyKind = kind, style = style)
            widgets = widgets + w
            return w
        }

        // ---------------------------------------------------------------- Nova
        if (!s.nova.seeded) {
            val picker = Picker(apps, roles)
            val picks = commonPicks(picker)
            val allKeys = picker.fill(26, picks)
            val cols = s.nova.columns.coerceIn(3, 7)
            val rows = s.nova.rows.coerceIn(4, 8)
            val dockCount = s.nova.dockColumns.coerceIn(1, 5)
            val dock = allKeys.take(dockCount)
            val rest = allKeys.drop(dockCount)
            var layout = s.nova.copy(items = emptyList(), pageCount = 2)
            var folders = s.folders
            var bigFolders = s.bigFolders
            val glassStyle = WidgetStyle(background = WidgetBackground.GLASS, cornerRadiusDp = 24f)

            dock.forEachIndexed { i, key ->
                layout = layout.withItem(GridItem(newId("i"), GridItemType.APP, key, DOCK_PAGE, i.toFloat(), 0f))
            }

            // Page 0: 4x2 glassy weather/clock widget + 2x2 atomic card + 2x2 big folder + 3x3 blurred folder + apps
            val heroWeather = widget(ReadyWidgetKind.WEATHER_HOURLY, glassStyle)
            layout = layout.withItem(GridItem(newId("i"), GridItemType.WIDGET, heroWeather.id, 0, 0f, 0f, cols, 2))

            var cursor = 0
            if (rows >= 5 && rest.size > cursor) {
                val atomicKey = rest[cursor++]
                layout = layout.withItem(GridItem(newId("i"), GridItemType.APP, atomicKey, 0, 0f, 2f, 2, 2))
            }
            if (rows >= 5 && cols >= 4) {
                val leftForBig = rest.size - cursor
                if (leftForBig >= 4) {
                    val bigApps = rest.subList(cursor, cursor + 4).toList()
                    cursor += 4
                    val bigId = newId("fld")
                    folders = folders + HomeFolder(id = bigId, name = "Everyday", appKeys = bigApps, style = FolderStyle.IOS_BLUR)
                    bigFolders = bigFolders + bigId
                    layout = layout.withItem(GridItem(newId("i"), GridItemType.FOLDER, bigId, 0, 2f, 2f, 2, 2))
                } else {
                    val calWidget = widget(ReadyWidgetKind.MONTH_CALENDAR, glassStyle)
                    layout = layout.withItem(GridItem(newId("i"), GridItemType.WIDGET, calWidget.id, 0, 2f, 2f, 2, 2))
                }
            }

            val iconStartRow = if (rows >= 5) 4 else (rows - 1).coerceAtLeast(2)
            for (r in iconStartRow until rows) {
                for (c in 0 until cols) {
                    if (r == iconStartRow && c == 0 && (rest.size - cursor) >= (cols + 3)) {
                        val compactCount = minOf(4, rest.size - cursor - cols)
                        if (compactCount >= 2) {
                            val compactApps = rest.subList(cursor, cursor + compactCount).toList()
                            cursor += compactCount
                            val fldId = newId("fld")
                            folders = folders + HomeFolder(id = fldId, name = "Tools", appKeys = compactApps, style = FolderStyle.IOS_BLUR)
                            layout = layout.withItem(GridItem(newId("i"), GridItemType.FOLDER, fldId, 0, c.toFloat(), r.toFloat()))
                            continue
                        }
                    }
                    if (cursor < rest.size) {
                        layout = layout.withItem(GridItem(newId("i"), GridItemType.APP, rest[cursor++], 0, c.toFloat(), r.toFloat()))
                    }
                }
            }

            // Page 1: weekly weather + battery + calendar glassy cards + more apps
            val weekWeather = widget(ReadyWidgetKind.WEATHER_WEEK, glassStyle)
            layout = layout.withItem(GridItem(newId("i"), GridItemType.WIDGET, weekWeather.id, 1, 0f, 0f, cols, 2))
            if (rows >= 5) {
                val battery = widget(ReadyWidgetKind.DUAL_BATTERY, glassStyle)
                layout = layout.withItem(GridItem(newId("i"), GridItemType.WIDGET, battery.id, 1, 0f, 2f, minOf(2, cols), 2))
                if (cols >= 4) {
                    val agenda = widget(ReadyWidgetKind.NEXT_EVENT, glassStyle)
                    layout = layout.withItem(GridItem(newId("i"), GridItemType.WIDGET, agenda.id, 1, 2f, 2f, 2, 2))
                }
            }
            for (r in iconStartRow until rows) {
                for (c in 0 until cols) {
                    if (cursor < rest.size) {
                        layout = layout.withItem(GridItem(newId("i"), GridItemType.APP, rest[cursor++], 1, c.toFloat(), r.toFloat()))
                    }
                }
            }

            s = s.copy(nova = layout.copy(seeded = true), folders = folders, bigFolders = bigFolders)
        }

        // ----------------------------------------------------------------- iOS
        if (!s.ios.seeded) {
            val picker = Picker(apps, roles)
            val picks = commonPicks(picker)
            var layout = s.ios.copy(items = emptyList(), pageCount = 1)
            val dock = picks.take(layout.dockColumns)
            dock.forEachIndexed { i, key ->
                layout = layout.withItem(GridItem(newId("i"), GridItemType.APP, key, DOCK_PAGE, i.toFloat(), 0f))
            }
            val weather = widget(ReadyWidgetKind.WEATHER_HOURLY, WidgetStyle(background = WidgetBackground.GRADIENT, colorA = 0xFF2563EB, colorB = 0xFF38BDF8))
            val calendar = widget(ReadyWidgetKind.MONTH_CALENDAR, WidgetStyle(background = WidgetBackground.SOLID, colorA = 0xFF1C1C1E))
            layout = layout.withItem(GridItem(newId("i"), GridItemType.WIDGET, weather.id, 0, 0f, 0f, 2, 2))
            layout = layout.withItem(GridItem(newId("i"), GridItemType.WIDGET, calendar.id, 0, 2f, 0f, 2, 2))
            val rest = picks.drop(layout.dockColumns) + apps.filter { !it.isHidden && it.key !in picks }.map { it.key }
            for (key in rest) {
                layout = layout.placeNew(newId("i"), GridItemType.APP, key)
            }
            val today = listOf(
                widget(ReadyWidgetKind.DUAL_BATTERY),
                widget(ReadyWidgetKind.NEXT_EVENT),
                widget(ReadyWidgetKind.MUSIC_VISUALIZER)
            ).map { it.id }
            s = s.copy(ios = layout.copy(seeded = true), iosTodayWidgetIds = today)
        }

        // ------------------------------------------------------ Smart Launcher
        if (!s.smartSeeded) {
            val picker = Picker(apps, roles)
            val home = picker.fill(8, commonPicks(picker).take(8))
            val widgetIds = listOf(
                widget(ReadyWidgetKind.WEATHER_WEEK),
                widget(ReadyWidgetKind.MONTH_CALENDAR),
                widget(ReadyWidgetKind.DUAL_BATTERY),
                widget(ReadyWidgetKind.NOTES_TODO)
            ).map { it.id }
            s = s.copy(smartHomeKeys = home, smartWidgetIds = widgetIds, smartSeeded = true)
        }

        // -------------------------------------------------------------- Niagara
        if (!s.niagaraSeeded) {
            val picker = Picker(apps, roles)
            val favs = picker.fill(8, commonPicks(picker).take(8))
            s = s.copy(niagaraFavorites = favs, niagaraSeeded = true)
        }

        return s.copy(widgets = widgets)
    }

    /**
     * Removes icons of apps that are gone, repairs keys whose activity was renamed by an
     * update, and gives newly installed apps a place on the iOS pages.
     * [goneKeys] must only hold keys that are definitely not installed any more.
     */
    fun reconcile(settings: LauncherSettings, apps: List<AppEntry>, goneKeys: Set<String>): LauncherSettings {
        if (apps.isEmpty()) return settings
        val valid = apps.map { it.key }.toSet()
        val byPackage = apps.groupBy { it.packageName }

        fun remap(key: String): String? = when {
            key in valid -> key
            key in goneKeys -> null
            else -> byPackage[key.substringBefore("/")]?.firstOrNull()?.key ?: key
        }

        fun fixKeys(keys: List<String>): List<String> = keys.mapNotNull { remap(it) }.distinct()

        val folders = settings.folders
            .map { it.copy(appKeys = fixKeys(it.appKeys)) }
        val emptyFolderIds = folders.filter { it.appKeys.isEmpty() }.map { it.id }.toSet()
        val liveFolders = folders.filterNot { it.id in emptyFolderIds }

        fun fixLayout(layout: DesktopLayout): DesktopLayout {
            val seen = HashSet<String>()
            val items = layout.items.mapNotNull { item ->
                when (item.type) {
                    GridItemType.APP -> {
                        val k = remap(item.ref) ?: return@mapNotNull null
                        if (!seen.add(k)) null else item.copy(ref = k)
                    }
                    GridItemType.FOLDER -> if (item.ref in emptyFolderIds) null else item
                    GridItemType.WIDGET -> item
                    GridItemType.WORKBENCH_SET -> if (settings.workbenchSets.none { it.id == item.ref }) null else item
                }
            }
            return layout.copy(items = items)
        }

        var nova = fixLayout(settings.nova)
        var ios = fixLayout(settings.ios)

        if (ios.seeded) {
            val removed = settings.iosRemovedFromHome.toSet()
            for (a in apps) {
                if (a.isHidden || a.key in removed) continue
                if (!ios.containsApp(a.key, liveFolders)) {
                    ios = ios.placeNew(newId("i"), GridItemType.APP, a.key)
                }
            }
        }
        nova = nova.trimmed()
        ios = ios.trimmed()

        val out = settings.copy(
            folders = liveFolders,
            nova = nova,
            ios = ios,
            smartHomeKeys = fixKeys(settings.smartHomeKeys),
            niagaraFavorites = fixKeys(settings.niagaraFavorites),
            iosRemovedFromHome = settings.iosRemovedFromHome.filter { it in valid }
        )
        return if (out == settings) settings else out
    }
}
