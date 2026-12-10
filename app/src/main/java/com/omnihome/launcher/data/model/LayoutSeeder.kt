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
            val picks = commonPicks(Picker(apps, roles))
            var layout = s.nova.copy(items = emptyList(), pageCount = 1)
            val cols = layout.columns
            val rows = layout.rows
            val search = widget(ReadyWidgetKind.SEARCH_BAR)
            layout = layout.withItem(GridItem(newId("i"), GridItemType.WIDGET, search.id, 0, 0f, 0f, cols, 1))
            val clock = widget(ReadyWidgetKind.WEATHER_HOURLY)
            layout = layout.withItem(GridItem(newId("i"), GridItemType.WIDGET, clock.id, 0, 0f, 1f, cols, 2))
            val dock = picks.take(layout.dockColumns)
            dock.forEachIndexed { i, key ->
                layout = layout.withItem(GridItem(newId("i"), GridItemType.APP, key, DOCK_PAGE, i.toFloat(), 0f))
            }
            picks.drop(layout.dockColumns).take(cols).forEachIndexed { i, key ->
                layout = layout.withItem(GridItem(newId("i"), GridItemType.APP, key, 0, i.toFloat(), (rows - 1).toFloat()))
            }
            s = s.copy(nova = layout.copy(seeded = true))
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
