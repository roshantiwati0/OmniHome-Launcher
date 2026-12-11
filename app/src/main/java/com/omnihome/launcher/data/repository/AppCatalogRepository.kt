package com.omnihome.launcher.data.repository

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.content.ComponentName
import android.os.Build
import android.os.UserManager
import android.view.View
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.omnihome.launcher.R
import com.omnihome.launcher.ui.components.AppLaunchAnimStyle
import com.omnihome.launcher.data.model.AppCategory
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.AppOverride
import com.omnihome.launcher.data.model.ContactSearchResult
import com.omnihome.launcher.data.model.OMNI_SETTINGS_ACTIVITY
import com.omnihome.launcher.data.model.ShortcutEntry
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
    private val userManager: UserManager? = context.getSystemService(Context.USER_SERVICE) as? UserManager
    private val launcherApps: LauncherApps? =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
    private val iconPx: Int =
        (context.resources.displayMetrics.density * 64f).toInt().coerceIn(96, 192)

    private var packageCallback: LauncherApps.Callback? = null

    /** Calls [onChange] whenever an app is installed, removed or updated. */
    fun registerPackageListener(onChange: () -> Unit) {
        val la = launcherApps ?: return
        packageCallback?.let { runCatching { la.unregisterCallback(it) } }
        val cb = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String?, user: UserHandle?) = onChange()
            override fun onPackageAdded(packageName: String?, user: UserHandle?) = onChange()
            override fun onPackageChanged(packageName: String?, user: UserHandle?) = onChange()
            override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = onChange()
            override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = onChange()
        }
        packageCallback = cb
        runCatching { la.registerCallback(cb) }
    }

    fun unregisterPackageListener() {
        val la = launcherApps ?: return
        packageCallback?.let { runCatching { la.unregisterCallback(it) } }
        packageCallback = null
    }

    suspend fun loadInstalledApps(
        overrides: Map<String, AppOverride>,
        iconPackPackage: String?
    ): List<AppEntry> = withContext(Dispatchers.IO) {
        val iconPackMap = if (!iconPackPackage.isNullOrBlank()) loadIconPackMapping(iconPackPackage) else emptyMap()
        val iconPackResources = if (!iconPackPackage.isNullOrBlank()) {
            runCatching { pm.getResourcesForApplication(iconPackPackage) }.getOrNull()
        } else null

        val profiles = runCatching {
            userManager?.userProfiles?.takeIf { it.isNotEmpty() }
        }.getOrNull() ?: listOf(Process.myUserHandle())

        val seen = HashSet<String>()
        val entries = ArrayList<AppEntry>()
        for (userHandle in profiles) {
            val isWork = userHandle != Process.myUserHandle()
            val userSerial = runCatching { userManager?.getSerialNumberForUser(userHandle) ?: 0L }.getOrDefault(0L)
            val activities = runCatching {
                launcherApps?.getActivityList(null, userHandle).orEmpty()
            }.getOrDefault(emptyList())

            for (info in activities) {
                val pkg = info.applicationInfo.packageName
                if (pkg == context.packageName) continue
                val act = info.componentName.className
                val dedupeKey = if (isWork) "$pkg/$act#w$userSerial" else "$pkg/$act"
                if (!seen.add(dedupeKey)) continue
                val ov = overrides[dedupeKey]
                val label = runCatching { info.label.toString() }.getOrDefault(pkg)

                var preShaped = false
                var bitmap: ImageBitmap? = null
                var monoBitmap: ImageBitmap? = null

                ov?.customIconUri?.let { uri ->
                    bitmap = loadUriIcon(uri)
                }
                if (bitmap == null && iconPackResources != null && iconPackPackage != null) {
                    val name = iconPackMap["ComponentInfo{$pkg/$act}"] ?: iconPackMap[pkg]
                    if (name != null) {
                        val resId = iconPackResources.getIdentifier(name, "drawable", iconPackPackage)
                        if (resId != 0) {
                            val d = runCatching { iconPackResources.getDrawable(resId, null) }.getOrNull()
                            if (d != null) {
                                bitmap = renderPlain(d)
                                preShaped = bitmap != null
                            }
                        }
                    }
                }
                val ownDrawable = runCatching { info.getIcon(0) }.getOrNull()
                    ?: runCatching { pm.getApplicationIcon(pkg) }.getOrNull()
                if (bitmap == null && ownDrawable != null) {
                    bitmap = renderShapeable(ownDrawable)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ownDrawable is AdaptiveIconDrawable) {
                    ownDrawable.monochrome?.let { monoDrawable ->
                        monoBitmap = renderMonochrome(monoDrawable)
                    }
                }

                val appInfo = info.applicationInfo
                val installTime = runCatching { pm.getPackageInfo(pkg, 0).firstInstallTime }.getOrDefault(0L)
                entries.add(
                    AppEntry(
                        packageName = pkg,
                        activityName = act,
                        label = label,
                        customLabel = ov?.customLabel,
                        category = ov?.customCategory ?: inferCategory(pkg, label, appInfo),
                        icon = bitmap,
                        iconPreShaped = preShaped,
                        isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                        firstInstallTime = installTime,
                        isHidden = ov?.isHidden ?: false,
                        isLocked = ov?.isLocked ?: false,
                        swipeUpKey = ov?.swipeUpKey,
                        usageScore = ov?.usageScore ?: 0,
                        lastUsed = ov?.lastUsed ?: 0L,
                        monochromeIcon = monoBitmap,
                        userSerialNumber = userSerial,
                        isWorkProfile = isWork
                    )
                )
            }
        }
        val settingsKey = "${context.packageName}/$OMNI_SETTINGS_ACTIVITY"
        if (seen.add(settingsKey)) {
            val ov = overrides[settingsKey]
            val ownIcon = runCatching { pm.getApplicationIcon(context.packageName) }.getOrNull()
                ?.let { renderShapeable(it) }
            entries.add(
                AppEntry(
                    packageName = context.packageName,
                    activityName = OMNI_SETTINGS_ACTIVITY,
                    label = "OmniHome Settings",
                    customLabel = ov?.customLabel,
                    category = ov?.customCategory ?: AppCategory.SETTINGS,
                    icon = ownIcon,
                    iconPreShaped = false,
                    isSystemApp = true,
                    firstInstallTime = 0L,
                    isHidden = ov?.isHidden ?: false,
                    isLocked = ov?.isLocked ?: false,
                    swipeUpKey = ov?.swipeUpKey,
                    usageScore = ov?.usageScore ?: 0,
                    lastUsed = ov?.lastUsed ?: 0L
                )
            )
        }
        entries.sortedBy { it.displayName.lowercase() }
    }

    /** Adaptive icons are drawn edge to edge so any mask shape can be applied later. */
    private fun renderShapeable(drawable: Drawable): ImageBitmap? = runCatching {
        val size = iconPx
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        if (drawable is AdaptiveIconDrawable) {
            val inset = (size * 0.25f).toInt()
            val bounds = Rect(-inset, -inset, size + inset, size + inset)
            drawable.background?.let { it.bounds = bounds; it.draw(canvas) }
            drawable.foreground?.let { it.bounds = bounds; it.draw(canvas) }
        } else {
            // Legacy icon: keep it whole on a light plate unless it is already a full square.
            val probe = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, 48, 48)
            drawable.draw(Canvas(probe))
            val corners = listOf(3 to 3, 44 to 3, 3 to 44, 44 to 44)
            val fullSquare = corners.all { (x, y) -> Color.alpha(probe.getPixel(x, y)) > 240 }
            if (fullSquare) {
                drawable.setBounds(0, 0, size, size)
                drawable.draw(canvas)
            } else {
                canvas.drawColor(0xFFF3F4F6.toInt())
                val pad = (size * 0.15f).toInt()
                drawable.setBounds(pad, pad, size - pad, size - pad)
                drawable.draw(canvas)
            }
            probe.recycle()
        }
        bmp.asImageBitmap()
    }.getOrNull()

    private fun renderPlain(drawable: Drawable): ImageBitmap? = runCatching {
        val size = iconPx
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(Canvas(bmp))
        bmp.asImageBitmap()
    }.getOrNull()

    private fun loadUriIcon(uri: String): ImageBitmap? = runCatching {
        context.contentResolver.openInputStream(Uri.parse(uri))?.use { stream ->
            val raw = BitmapFactory.decodeStream(stream) ?: return@use null
            val side = minOf(raw.width, raw.height)
            val cropped = Bitmap.createBitmap(raw, (raw.width - side) / 2, (raw.height - side) / 2, side, side)
            Bitmap.createScaledBitmap(cropped, iconPx, iconPx, true).asImageBitmap()
        }
    }.getOrNull()

    private fun renderMonochrome(drawable: Drawable): ImageBitmap? = runCatching {
        val size = iconPx
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val inset = (size * 0.25f).toInt()
        drawable.setBounds(-inset, -inset, size + inset, size + inset)
        drawable.draw(canvas)
        bmp.asImageBitmap()
    }.getOrNull()

    fun launchApp(
        entry: AppEntry,
        sourceBounds: Rect? = null,
        sourceView: View? = null,
        animStyle: AppLaunchAnimStyle = AppLaunchAnimStyle.SPRING_ZOOM,
        reduceMotion: Boolean = false
    ): Boolean {
        return runCatching {
            val la = launcherApps
            val comp = ComponentName(entry.packageName, entry.activityName)
            val userHandle = if (entry.isWorkProfile && userManager != null) {
                userManager.getUserForSerialNumber(entry.userSerialNumber) ?: Process.myUserHandle()
            } else {
                Process.myUserHandle()
            }
            val boundArg = if (animStyle.usesSourceBounds() && !reduceMotion) sourceBounds else null
            val optionsBundle = buildLaunchOptions(sourceView, boundArg, animStyle, reduceMotion)

            if (la != null) {
                la.startMainActivity(comp, userHandle, boundArg, optionsBundle)
            } else {
                val intent = pm.getLaunchIntentForPackage(entry.packageName) ?: return false
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent, optionsBundle)
            }
            true
        }.getOrElse { launchPackage(entry.packageName, sourceBounds, sourceView, animStyle, reduceMotion) }
    }

    private fun buildLaunchOptions(
        sourceView: View?,
        sourceBounds: Rect?,
        animStyle: AppLaunchAnimStyle,
        reduceMotion: Boolean = false
    ): android.os.Bundle? {
        if (animStyle == AppLaunchAnimStyle.NONE) return null
        if (reduceMotion) {
            return runCatching {
                ActivityOptions.makeCustomAnimation(context, R.anim.omni_fade_enter, R.anim.omni_fade_exit).toBundle()
            }.getOrNull()
        }
        val validBounds = sourceView != null && sourceBounds != null &&
            sourceBounds.width() > 4 && sourceBounds.height() > 4
        return runCatching {
            when (animStyle) {
                AppLaunchAnimStyle.ICON_ZOOM -> {
                    ActivityOptions.makeCustomAnimation(context, R.anim.omni_fade_enter_fast, R.anim.omni_hold).toBundle()
                }
                AppLaunchAnimStyle.SPRING_ZOOM,
                AppLaunchAnimStyle.SCALE_UP -> {
                    if (validBounds) {
                        ActivityOptions.makeScaleUpAnimation(
                            sourceView,
                            sourceBounds!!.left,
                            sourceBounds.top,
                            sourceBounds.width(),
                            sourceBounds.height()
                        ).toBundle()
                    } else {
                        ActivityOptions.makeCustomAnimation(context, R.anim.omni_zoom_enter, R.anim.omni_zoom_exit).toBundle()
                    }
                }
                AppLaunchAnimStyle.CLIP_REVEAL -> {
                    if (validBounds) {
                        ActivityOptions.makeClipRevealAnimation(
                            sourceView,
                            sourceBounds!!.left,
                            sourceBounds.top,
                            sourceBounds.width(),
                            sourceBounds.height()
                        ).toBundle()
                    } else {
                        ActivityOptions.makeCustomAnimation(context, R.anim.omni_zoom_enter, R.anim.omni_zoom_exit).toBundle()
                    }
                }
                AppLaunchAnimStyle.IOS_ZOOM -> {
                    ActivityOptions.makeCustomAnimation(context, R.anim.omni_ios_zoom_enter, R.anim.omni_ios_zoom_exit).toBundle()
                }
                AppLaunchAnimStyle.ZOOM -> {
                    ActivityOptions.makeCustomAnimation(context, R.anim.omni_zoom_enter, R.anim.omni_zoom_exit).toBundle()
                }
                AppLaunchAnimStyle.SLIDE_UP -> {
                    ActivityOptions.makeCustomAnimation(context, R.anim.omni_slide_up_enter, R.anim.omni_slide_up_exit).toBundle()
                }
                AppLaunchAnimStyle.FADE -> {
                    ActivityOptions.makeCustomAnimation(context, R.anim.omni_fade_enter, R.anim.omni_fade_exit).toBundle()
                }
                AppLaunchAnimStyle.NONE -> null
            }
        }.getOrNull()
    }

    fun launchPackage(
        packageName: String,
        sourceBounds: Rect? = null,
        sourceView: View? = null,
        animStyle: AppLaunchAnimStyle = AppLaunchAnimStyle.SPRING_ZOOM,
        reduceMotion: Boolean = false
    ): Boolean {
        return runCatching {
            val intent = pm.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val boundArg = if (animStyle.usesSourceBounds() && !reduceMotion) sourceBounds else null
            val bundle = buildLaunchOptions(sourceView, boundArg, animStyle, reduceMotion)
            context.startActivity(intent, bundle)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(packageName: String) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun isInstalled(packageName: String): Boolean =
        runCatching { pm.getApplicationInfo(packageName, 0); true }.getOrDefault(false)

    /** Which packages the phone uses for phone, sms, browser, camera and so on. */
    fun resolveRolePackages(): Map<String, String> {
        val out = HashMap<String, String>()
        fun put(role: String, pkg: String?) {
            if (!pkg.isNullOrBlank() && pkg != "android" && !pkg.contains("resolver", true)) out[role] = pkg
        }
        fun resolve(intent: Intent): String? = runCatching {
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        }.getOrNull()
        fun category(cat: String): String? =
            resolve(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, cat))

        runCatching {
            put("phone", (context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager)?.defaultDialerPackage)
        }
        runCatching { put("sms", Telephony.Sms.getDefaultSmsPackage(context)) }
        put("browser", resolve(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.example.com"))))
        put("camera", resolve(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)))
        put("gallery", category(Intent.CATEGORY_APP_GALLERY))
        put("music", category(Intent.CATEGORY_APP_MUSIC))
        put("calendar", category(Intent.CATEGORY_APP_CALENDAR))
        put("mail", category(Intent.CATEGORY_APP_EMAIL))
        put("maps", category(Intent.CATEGORY_APP_MAPS))
        put("contacts", category(Intent.CATEGORY_APP_CONTACTS))
        put("calculator", category(Intent.CATEGORY_APP_CALCULATOR))
        return out
    }

    /** App shortcuts are only handed out to the default launcher. */
    fun canReadShortcuts(): Boolean = runCatching { launcherApps?.hasShortcutHostPermission() == true }.getOrDefault(false)

    suspend fun loadShortcuts(packageName: String): List<ShortcutEntry> = withContext(Dispatchers.IO) {
        val la = launcherApps ?: return@withContext emptyList()
        if (!canReadShortcuts()) return@withContext emptyList()
        runCatching {
            val query = LauncherApps.ShortcutQuery()
                .setPackage(packageName)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                )
            val list: List<ShortcutInfo> = la.getShortcuts(query, Process.myUserHandle()).orEmpty()
            list.filter { it.isEnabled }
                .sortedWith(compareBy<ShortcutInfo> { !it.isDeclaredInManifest }.thenBy { it.rank })
                .take(5)
                .map { info ->
                    val d = runCatching { la.getShortcutIconDrawable(info, context.resources.displayMetrics.densityDpi) }.getOrNull()
                    ShortcutEntry(
                        packageName = packageName,
                        id = info.id,
                        label = (info.shortLabel ?: info.longLabel ?: "").toString(),
                        icon = d?.let { renderPlain(it) }
                    )
                }
        }.getOrDefault(emptyList())
    }

    fun startShortcut(shortcut: ShortcutEntry): Boolean = runCatching {
        launcherApps?.startShortcut(shortcut.packageName, shortcut.id, null, null, Process.myUserHandle())
        true
    }.getOrDefault(false)

    @SuppressLint("QueryPermissionsNeeded")
    suspend fun discoverIconPacks(): List<IconPackInfo> = withContext(Dispatchers.IO) {
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme",
            "com.anddoes.launcher.THEME"
        )
        val packs = linkedMapOf<String, IconPackInfo>()
        for (action in actions) {
            val resolved = runCatching {
                pm.queryIntentActivities(Intent(action), PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrDefault(emptyList())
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
                XmlPullParserFactory.newInstance().newPullParser().apply { setInput(stream, "UTF-8") }
            }
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG && parser.name == "item") {
                    val component = parser.getAttributeValue(null, "component")
                    val drawable = parser.getAttributeValue(null, "drawable")
                    if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                        map[component] = drawable
                        val pkg = component.removePrefix("ComponentInfo{").substringBefore("/")
                        if (pkg.isNotBlank() && !map.containsKey(pkg)) map[pkg] = drawable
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
        val seen = HashSet<String>()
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
                while (it.moveToNext() && results.size < 6) {
                    val id = it.getString(0) ?: continue
                    val name = it.getString(1) ?: continue
                    val num = it.getString(2) ?: continue
                    if (seen.add(id)) results.add(ContactSearchResult(id, name, num))
                }
            }
        }
        results
    }

    private fun inferCategory(pkg: String, label: String, appInfo: ApplicationInfo): AppCategory {
        val p = pkg.lowercase()
        val text = "$p ${label.lowercase()}"
        fun has(vararg words: String) = words.any { text.contains(it) }

        if ((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0 || appInfo.category == ApplicationInfo.CATEGORY_GAME) {
            return AppCategory.GAMES
        }
        return when {
            has("phonepe", "paytm", "paisa", "bhim", "gpay", "google pay", "bank", "sbi", "hdfc", "icici", "axis",
                "kotak", "cred.club", "zerodha", "groww", "upstox", "wallet", "finance", "trading", "binance",
                "paypal", "mobikwik", "freecharge", "razorpay", "upi") -> AppCategory.FINANCE

            has("whatsapp", "telegram", "signal", "messenger", "dialer", "contacts", "messaging", ".mms", "sms",
                "truecaller", "gmail", "outlook", "skype", "zoom", "duo", "viber", "imo.android", "discord",
                "incallui", "com.android.phone", "com.google.android.gm", "mail") ||
                label.equals("Phone", true) || label.equals("Messages", true) || label.equals("Meet", true) ->
                AppCategory.COMMUNICATION

            has("instagram", "facebook", "snapchat", "twitter", "reddit", "threads", "linkedin", "pinterest",
                "tiktok", "musically", "sharechat", "quora", "tumblr", "mastodon", "bereal") -> AppCategory.SOCIAL

            has("amazon.mshop", "flipkart", "myntra", "meesho", "ajio", "nykaa", "swiggy", "zomato", "blinkit",
                "zepto", "bigbasket", "olx", "ebay", "aliexpress", "jiomart", "dmart", "shopping", "shopsy",
                "dominos", "mcdonald", "dunzo") -> AppCategory.SHOPPING

            has("chrome", "browser", "firefox", "emmx", "brave", "opera", "duckduckgo", "googlequicksearchbox",
                "vivaldi", "news", "wikipedia") -> AppCategory.INTERNET

            has("youtube", "spotify", "netflix", "music", "video", "vlc", "mxtech", "primevideo", "hotstar",
                "jiocinema", "gallery", "photos", "camera", "podcast", "gaana", "saavn", "wynk", "player",
                "snapseed", "picsart", "capcut", "inshot", "canva", "soundrecorder", "radio", "tv") -> AppCategory.MEDIA

            has("game", "supercell", "pubg", "freefire", "ludo", "candycrush", "rovio", "roblox", "minecraft") ->
                AppCategory.GAMES

            has("docs", "sheets", "slides", "drive", "keep", "notes", "notion", "calendar", "office", "word",
                "excel", "powerpoint", "onenote", "evernote", "trello", "slack", "teams", "todo", "tasks", "pdf",
                "scanner", "translate", "classroom", "dropbox") -> AppCategory.PRODUCTIVITY

            has("settings", "vending", "security", "updater", "packageinstaller", "safetycenter", "themes",
                "systemupdate", "phonemanager", "devicecare") -> AppCategory.SETTINGS

            has("clock", "calculator", "files", "filemanager", "weather", "compass", "maps", "uber", "olacabs",
                "rapido", "irctc", "recorder", "torch", "flashlight", "cleaner", "authenticator", "wallpaper",
                "tools", "fitness", "health") -> AppCategory.UTILITIES

            else -> when (appInfo.category) {
                ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_IMAGE -> AppCategory.MEDIA
                ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
                ApplicationInfo.CATEGORY_NEWS -> AppCategory.INTERNET
                ApplicationInfo.CATEGORY_MAPS -> AppCategory.UTILITIES
                else -> if ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0) AppCategory.UTILITIES else AppCategory.OTHER
            }
        }
    }
}

/** Inline calculator and unit converter used by search. */
object SmartMathEvaluator {
    data class MathResult(val expression: String, val result: String)

    fun evaluate(input: String): MathResult? {
        val clean = input.trim()
        val res = tryEvaluate(clean) ?: return null
        return MathResult(expression = clean, result = res)
    }

    private val units: Map<Pair<String, String>, (Double) -> Double> = mapOf(
        ("km" to "mi") to { v -> v * 0.621371 },
        ("mi" to "km") to { v -> v * 1.60934 },
        ("m" to "ft") to { v -> v * 3.28084 },
        ("ft" to "m") to { v -> v * 0.3048 },
        ("kg" to "lb") to { v -> v * 2.20462 },
        ("lb" to "kg") to { v -> v * 0.453592 },
        ("g" to "oz") to { v -> v * 0.035274 },
        ("oz" to "g") to { v -> v * 28.3495 },
        ("c" to "f") to { v -> v * 9.0 / 5.0 + 32.0 },
        ("f" to "c") to { v -> (v - 32.0) * 5.0 / 9.0 },
        ("cm" to "in") to { v -> v * 0.393701 },
        ("in" to "cm") to { v -> v * 2.54 },
        ("l" to "gal") to { v -> v * 0.264172 },
        ("gal" to "l") to { v -> v * 3.78541 }
    )

    fun tryEvaluate(input: String): String? {
        val clean = input.trim().lowercase()
        if (clean.isBlank()) return null

        val unitRegex = Regex("""^(-?\d+(?:\.\d+)?)\s*([a-z]+)\s+(?:to|in)\s+([a-z]+)$""")
        unitRegex.matchEntire(clean)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return null
            val fn = units[m.groupValues[2] to m.groupValues[3]] ?: return null
            return String.format(java.util.Locale.US, "%.2f %s", fn(v), m.groupValues[3])
        }

        if (!clean.any { it in "+-*/%^x×÷" } || !clean.any { it.isDigit() }) return null
        if (clean.any { it.isLetter() && it != 'x' }) return null
        return runCatching {
            val expr = clean.replace(" ", "").replace('x', '*').replace('×', '*').replace('÷', '/')
            val res = evalExpression(expr)
            if (res.isNaN() || res.isInfinite()) null
            else if (res % 1.0 == 0.0 && kotlin.math.abs(res) < 1e15) res.toLong().toString()
            else String.format(java.util.Locale.US, "%.4f", res).trimEnd('0').trimEnd('.')
        }.getOrNull()
    }

    private fun evalExpression(expr: String): Double {
        var pos = -1
        var ch = 0

        fun nextChar() {
            ch = if (++pos < expr.length) expr[pos].code else -1
        }

        fun eat(charToEat: Int): Boolean {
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
