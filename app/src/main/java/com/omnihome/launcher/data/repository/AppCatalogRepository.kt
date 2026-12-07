package com.omnihome.launcher.data.repository

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.provider.ContactsContract
import com.omnihome.launcher.data.model.AppCategory
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.AppOverride
import com.omnihome.launcher.data.model.ContactSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

data class IconPackInfo(
    val packageName: String,
    val label: String
)

class AppCatalogRepository(private val context: Context) {

    private val pm: PackageManager = context.packageManager

    suspend fun loadInstalledApps(
        overrides: Map<String, AppOverride>,
        dockPackages: List<String>,
        iconPackPackage: String?
    ): List<AppEntry> = withContext(Dispatchers.IO) {
        val iconPackMap = if (!iconPackPackage.isNullOrBlank()) {
            loadIconPackMapping(iconPackPackage)
        } else {
            emptyMap()
        }
        val iconPackResources = if (!iconPackPackage.isNullOrBlank()) {
            runCatching { pm.getResourcesForApplication(iconPackPackage) }.getOrNull()
        } else null

        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val activities = launcherApps?.getActivityList(null, Process.myUserHandle()).orEmpty()

        val entries = activities
            .filter { it.applicationInfo.packageName != context.packageName }
            .map { info ->
                val pkg = info.applicationInfo.packageName
                val act = info.componentName.className
                val ov = overrides[pkg]
                val componentKey = "ComponentInfo{$pkg/$act}"
                val packDrawableName = iconPackMap[componentKey] ?: iconPackMap[pkg]
                val packDrawable = if (packDrawableName != null && iconPackResources != null && iconPackPackage != null) {
                    val resId = iconPackResources.getIdentifier(packDrawableName, "drawable", iconPackPackage)
                    if (resId != 0) runCatching { iconPackResources.getDrawable(resId, null) }.getOrNull() else null
                } else null

                val autoCat = ov?.customCategory ?: inferCategory(pkg, info.label.toString(), info.applicationInfo)

                AppEntry(
                    packageName = pkg,
                    activityName = act,
                    label = info.label.toString(),
                    customLabel = ov?.customLabel,
                    category = autoCat,
                    icon = info.getBadgedIcon(0),
                    customIconPackDrawable = packDrawable,
                    customPhotoUri = ov?.customPhotoUri,
                    isHidden = ov?.isHidden ?: false,
                    isLocked = ov?.isLocked ?: false,
                    isFavorite = ov?.isFavorite ?: false,
                    isInDock = dockPackages.contains(pkg),
                    swipeUpPackage = ov?.swipeUpPackage,
                    usageScore = ov?.usageScore ?: 0
                )
            }
            .sortedBy { it.displayName.lowercase() }

        entries
    }

    fun launchApp(entry: AppEntry): Boolean {
        return runCatching {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            val comp = ComponentName(entry.packageName, entry.activityName)
            if (launcherApps != null) {
                launcherApps.startMainActivity(comp, Process.myUserHandle(), null, null)
            } else {
                val intent = pm.getLaunchIntentForPackage(entry.packageName) ?: return false
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
            true
        }.getOrElse {
            runCatching {
                val intent = pm.getLaunchIntentForPackage(entry.packageName) ?: return false
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }

    fun launchPackage(packageName: String): Boolean {
        return runCatching {
            val intent = pm.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    @SuppressLint("QueryPermissionsNeeded")
    suspend fun discoverIconPacks(): List<IconPackInfo> = withContext(Dispatchers.IO) {
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme"
        )
        val packs = linkedMapOf<String, IconPackInfo>()
        for (action in actions) {
            val intent = Intent(action)
            val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            for (ri in resolved) {
                val pkg = ri.activityInfo.packageName
                if (!packs.containsKey(pkg)) {
                    packs[pkg] = IconPackInfo(pkg, ri.loadLabel(pm).toString())
                }
            }
        }
        packs.values.sortedBy { it.label.lowercase() }
    }

    private fun loadIconPackMapping(iconPackPkg: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        return runCatching {
            val res = pm.getResourcesForApplication(iconPackPkg)
            val xmlId = res.getIdentifier("appfilter", "xml", iconPackPkg)
            val parser: XmlPullParser = if (xmlId != 0) {
                res.getXml(xmlId)
            } else {
                val stream = res.assets.open("appfilter.xml")
                XmlPullParserFactory.newInstance().newPullParser().apply {
                    setInput(stream, "UTF-8")
                }
            }
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG && parser.name == "item") {
                    val component = parser.getAttributeValue(null, "component")
                    val drawable = parser.getAttributeValue(null, "drawable")
                    if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                        map[component] = drawable
                        val pkg = component.removePrefix("ComponentInfo{").substringBefore("/")
                        if (pkg.isNotBlank() && !map.containsKey(pkg)) {
                            map[pkg] = drawable
                        }
                    }
                }
                eventType = parser.next()
            }
            map
        }.getOrDefault(emptyMap())
    }

    suspend fun searchContacts(query: String): List<ContactSearchResult> = withContext(Dispatchers.IO) {
        if (query.length < 2) return@withContext emptyList()
        if (context.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return@withContext emptyList()
        }
        val results = mutableListOf<ContactSearchResult>()
        runCatching {
            val cursor = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$query%"),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )
            cursor?.use {
                var count = 0
                while (it.moveToNext() && count < 6) {
                    val id = it.getString(0) ?: continue
                    val name = it.getString(1) ?: continue
                    val num = it.getString(2) ?: continue
                    results.add(ContactSearchResult(id, name, num))
                    count++
                }
            }
        }
        results
    }

    private fun inferCategory(pkg: String, label: String, appInfo: ApplicationInfo): AppCategory {
        val text = "$pkg $label".lowercase()
        when {
            listOf("whatsapp", "telegram", "signal", "dialer", "contacts", "messaging", "sms", "phone", "call", "gmail", "outlook", "mail").any { text.contains(it) } ->
                return AppCategory.COMMUNICATION
            listOf("instagram", "facebook", "snapchat", "twitter", "x.com", "reddit", "discord", "threads", "linkedin").any { text.contains(it) } ->
                return AppCategory.SOCIAL
            listOf("chrome", "browser", "firefox", "edge", "brave", "opera", "search", "googlequicksearchbox").any { text.contains(it) } ->
                return AppCategory.INTERNET
            listOf("spotify", "youtube", "netflix", "music", "vlc", "prime", "hotstar", "gallery", "photos", "camera", "podcast").any { text.contains(it) } ->
                return AppCategory.MEDIA
            listOf("pay", "gpay", "phonepe", "paytm", "bank", "upi", "cred", "wallet", "zerodha", "groww", "finance").any { text.contains(it) } ->
                return AppCategory.FINANCE
            listOf("notes", "keep", "notion", "docs", "sheets", "drive", "calendar", "office", "slack", "teams", "todo").any { text.contains(it) } ->
                return AppCategory.PRODUCTIVITY
            listOf("settings", "playstore", "vending", "security", "updater").any { text.contains(it) } ->
                return AppCategory.SETTINGS
            listOf("clock", "calculator", "files", "weather", "compass", "recorder", "torch", "maps", "uber", "ola").any { text.contains(it) } ->
                return AppCategory.UTILITIES
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return when (appInfo.category) {
                ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMES
                ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE -> AppCategory.MEDIA
                ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
                ApplicationInfo.CATEGORY_MAPS, ApplicationInfo.CATEGORY_NEWS -> AppCategory.UTILITIES
                else -> AppCategory.OTHER
            }
        }
        return AppCategory.OTHER
    }
}

/**
 * Built-in safe inline math & quick unit evaluator for Smart Search (Smart Launcher feature).
 */
object SmartMathEvaluator {
    fun tryEvaluate(input: String): String? {
        val clean = input.trim().lowercase()
        if (clean.isBlank()) return null

        // Quick unit conversions: e.g., "10 km to mi", "5 kg to lb", "100 c to f"
        val unitRegex = Regex("""^(\d+(?:\.\d+)?)\s*(km|mi|kg|lb|c|f|cm|in)\s+(?:to|in)\s+(km|mi|kg|lb|c|f|cm|in)$""")
        unitRegex.matchEntire(clean)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return null
            val from = m.groupValues[2]
            val to = m.groupValues[3]
            val converted = when (from to to) {
                "km" to "mi" -> v * 0.621371
                "mi" to "km" -> v * 1.60934
                "kg" to "lb" -> v * 2.20462
                "lb" to "kg" -> v * 0.453592
                "c" to "f" -> v * 9.0 / 5.0 + 32.0
                "f" to "c" -> (v - 32.0) * 5.0 / 9.0
                "cm" to "in" -> v * 0.393701
                "in" to "cm" -> v * 2.54
                else -> return null
            }
            return String.format("%.2f %s", converted, to)
        }

        // Arithmetic expression evaluator
        if (!clean.any { it in "+-*/%^" }) return null
        return runCatching {
            val res = evalExpression(clean.replace(" ", ""))
            if (res.isNaN() || res.isInfinite()) null
            else if (res % 1.0 == 0.0) res.toLong().toString()
            else String.format("%.4f", res).trimEnd('0').trimEnd('.')
        }.getOrNull()
    }

    private fun evalExpression(expr: String): Double {
        var pos = -1
        var ch = 0

        fun nextChar() {
            ch = if (++pos < expr.length) expr[pos].code else -1
        }

        fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        lateinit var parseExpr: () -> Double

        fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()
            val startPos = pos
            val x: Double
            if (eat('('.code)) {
                x = parseExpr()
                eat(')'.code)
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = expr.substring(startPos, pos).toDouble()
            } else {
                throw IllegalArgumentException("Unexpected char")
            }
            return if (eat('^'.code)) Math.pow(x, parseFactor()) else x
        }

        fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                when {
                    eat('*'.code) -> x *= parseFactor()
                    eat('/'.code) -> x /= parseFactor()
                    eat('%'.code) -> x %= parseFactor()
                    else -> return x
                }
            }
        }

        parseExpr = {
            var x = parseTerm()
            while (true) {
                when {
                    eat('+'.code) -> x += parseTerm()
                    eat('-'.code) -> x -= parseTerm()
                    else -> break
                }
            }
            x
        }

        nextChar()
        val v = parseExpr()
        if (pos < expr.length) throw IllegalArgumentException("Trailing chars")
        return v
    }
}
