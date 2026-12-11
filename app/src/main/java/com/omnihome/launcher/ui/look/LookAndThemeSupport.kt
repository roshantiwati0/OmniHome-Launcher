package com.omnihome.launcher.ui.look

import android.graphics.Color as AndroidColor
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.DayNightSwitchMode
import com.omnihome.launcher.data.model.DayNightWallpaperConfig
import com.omnihome.launcher.data.model.FolderStyle
import com.omnihome.launcher.data.model.IconLookStyle
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.ThemeAppearance
import com.omnihome.launcher.data.model.ThemeStyle
import com.omnihome.launcher.data.model.WidgetBackground
import com.omnihome.launcher.data.model.WidgetFont
import com.omnihome.launcher.ui.home.ios.IosWallpapers
import com.omnihome.launcher.ui.home.ios.wallpaperBrush
import com.omnihome.launcher.ui.theme.OmniVisualTokens
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

data class WallpaperSetPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val wallpaperId: String,
    val themeStyle: ThemeStyle,
    val appearance: ThemeAppearance,
    val folderStyle: FolderStyle,
    val widgetBackground: WidgetBackground,
    val iconLook: IconLookStyle,
    val liquidGlass: Boolean,
    val accentHex: Long,
    val font: WidgetFont = WidgetFont.DEFAULT
)

object BuiltInWallpaperSets {
    val sets = listOf(
        WallpaperSetPreset(
            id = "origin_glass",
            name = "Frost Glass",
            subtitle = "Translucent dock, rounded glass folders & airy ocean aura",
            wallpaperId = "ocean",
            themeStyle = ThemeStyle.IOS_GLASS,
            appearance = ThemeAppearance.DARK,
            folderStyle = FolderStyle.IOS_BLUR,
            widgetBackground = WidgetBackground.GLASS,
            iconLook = IconLookStyle.ORIGINAL,
            liquidGlass = true,
            accentHex = 0xFF38BDF8L
        ),
        WallpaperSetPreset(
            id = "midnight_dot",
            name = "Obsidian Matrix",
            subtitle = "AMOLED slate with crisp Dot Matrix clock & themed icons",
            wallpaperId = "midnight",
            themeStyle = ThemeStyle.AMOLED_DARK,
            appearance = ThemeAppearance.DARK,
            folderStyle = FolderStyle.GRID,
            widgetBackground = WidgetBackground.SOLID,
            iconLook = IconLookStyle.MONOCHROME,
            liquidGlass = false,
            accentHex = 0xFF22D3EEL,
            font = WidgetFont.DOT_MATRIX
        ),
        WallpaperSetPreset(
            id = "sunrise_pastel",
            name = "Warm Horizon",
            subtitle = "Soft daylight glass with amber wallpaper-tinted icons",
            wallpaperId = "sunset",
            themeStyle = ThemeStyle.MATERIAL_YOU,
            appearance = ThemeAppearance.LIGHT,
            folderStyle = FolderStyle.FAN,
            widgetBackground = WidgetBackground.GLASS,
            iconLook = IconLookStyle.TINTED,
            liquidGlass = true,
            accentHex = 0xFFF97316L
        ),
        WallpaperSetPreset(
            id = "forest_calm",
            name = "Emerald Mist",
            subtitle = "Deep forest tones, clear-glass icons & stacked folders",
            wallpaperId = "forest",
            themeStyle = ThemeStyle.IOS_GLASS,
            appearance = ThemeAppearance.DARK,
            folderStyle = FolderStyle.STACK,
            widgetBackground = WidgetBackground.GRADIENT,
            iconLook = IconLookStyle.CLEAR_GLASS,
            liquidGlass = true,
            accentHex = 0xFF34D399L
        )
    )

    fun applySet(settings: LauncherSettings, set: WallpaperSetPreset): LauncherSettings {
        val updatedWidgets = settings.widgets.map { w ->
            w.copy(
                style = w.style.copy(
                    background = set.widgetBackground,
                    accentColor = set.accentHex,
                    font = if (set.font != WidgetFont.DEFAULT) set.font else w.style.font
                )
            )
        }
        return settings.copy(
            selectedWallpaperPresetId = set.wallpaperId,
            themeStyle = set.themeStyle,
            folderStyle = set.folderStyle,
            accentOverrideHex = set.accentHex,
            widgets = updatedWidgets,
            look = settings.look.copy(
                wallpaperSetId = set.id,
                appearance = set.appearance,
                iconLook = set.iconLook,
                launcherFont = set.font,
                liquidGlass = set.liquidGlass
            )
        )
    }
}

/** Simplified sunrise/sunset minutes after midnight in local device time. */
fun computeSunMinutes(latDeg: Double = 28.6, cal: Calendar = Calendar.getInstance()): Pair<Int, Int> {
    val doy = cal.get(Calendar.DAY_OF_YEAR).toDouble()
    val decl = -23.44 * cos(2.0 * PI * (doy + 10.0) / 365.0)
    val latRad = Math.toRadians(latDeg.coerceIn(-60.0, 60.0))
    val declRad = Math.toRadians(decl)
    val cosHa = (-tan(latRad) * tan(declRad)).coerceIn(-0.95, 0.95)
    val haDeg = Math.toDegrees(acos(cosHa))
    val halfDayMin = (haDeg / 15.0 * 60.0).toInt()
    val noonMin = 12 * 60 + 15
    return (noonMin - halfDayMin).coerceIn(4 * 60, 9 * 60) to (noonMin + halfDayMin).coerceIn(16 * 60, 21 * 60)
}

fun isNightNow(cfg: DayNightWallpaperConfig, cal: Calendar = Calendar.getInstance()): Boolean {
    val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val (dayStart, nightStart) = when (cfg.mode) {
        DayNightSwitchMode.SUN -> computeSunMinutes(cal = cal)
        DayNightSwitchMode.SCHEDULE -> cfg.dayStartMinute to cfg.nightStartMinute
    }
    return nowMin < dayStart || nowMin >= nightStart
}

data class ResolvedWallpaperLayer(
    val key: String,
    val photoUri: String? = null,
    val presetBrush: Brush? = null
)

fun resolveWallpaperLayer(settings: LauncherSettings, currentPage: Int): ResolvedWallpaperLayer? {
    val look = settings.look
    if (look.perPageWallpapersEnabled) {
        val raw = look.pageWallpapers[currentPage]
        if (!raw.isNullOrBlank()) {
            if (raw.startsWith("preset:")) {
                val id = raw.removePrefix("preset:")
                val preset = IosWallpapers.firstOrNull { it.id == id }
                if (preset != null) {
                    return ResolvedWallpaperLayer("page-$currentPage-$id", presetBrush = wallpaperBrush(preset))
                }
            } else {
                return ResolvedWallpaperLayer("page-$currentPage-$raw", photoUri = raw)
            }
        }
    }
    if (look.slideshow.enabled && look.slideshow.uris.isNotEmpty()) {
        val validUris = look.slideshow.uris.filter { it.isNotBlank() }
        if (validUris.isNotEmpty()) {
            val idx = look.slideshow.currentIndex.mod(validUris.size)
            val raw = validUris[idx]
            if (raw.startsWith("preset:")) {
                val id = raw.removePrefix("preset:")
                val preset = IosWallpapers.firstOrNull { it.id == id }
                if (preset != null) {
                    return ResolvedWallpaperLayer("slide-$idx-$id", presetBrush = wallpaperBrush(preset))
                }
            } else {
                return ResolvedWallpaperLayer("slide-$idx-$raw", photoUri = raw)
            }
        }
    }
    val dn = look.dayNightWallpaper
    if (dn.enabled) {
        val night = isNightNow(dn)
        val uri = if (night) dn.nightPhotoUri else dn.dayPhotoUri
        if (!uri.isNullOrBlank()) {
            return ResolvedWallpaperLayer("dn-$night-$uri", photoUri = uri)
        }
        val pid = if (night) dn.nightPresetId else dn.dayPresetId
        val preset = IosWallpapers.firstOrNull { it.id == pid }
        if (preset != null) {
            return ResolvedWallpaperLayer("dn-$night-$pid", presetBrush = wallpaperBrush(preset))
        }
    }
    return null
}

@Composable
fun LauncherWallpaperLayer(
    settings: LauncherSettings,
    currentPage: Int,
    modifier: Modifier = Modifier,
    pageOffsetFraction: Float = 0f
) {
    val layer = resolveWallpaperLayer(settings, currentPage) ?: return
    Crossfade(
        targetState = layer,
        animationSpec = tween(durationMillis = 360),
        label = "omni_wallpaper_xfade",
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) { active ->
        val parallaxModifier = if (settings.wallpaperScroll) {
            Modifier.graphicsLayer {
                val scale = 1.10f
                scaleX = scale
                scaleY = scale
                val maxShift = size.width * ((scale - 1f) / 2f) * 0.92f
                val normalized = if (pageOffsetFraction.isFinite()) (pageOffsetFraction * 0.55f).coerceIn(-1f, 1f) else 0f
                translationX = (-normalized * maxShift).coerceIn(-maxShift, maxShift)
            }
        } else {
            Modifier
        }
        when {
            active.photoUri != null -> AsyncImage(
                model = active.photoUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(parallaxModifier)
            )
            active.presetBrush != null -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(parallaxModifier)
                    .background(active.presetBrush)
            )
        }
    }
}

fun Modifier.omniLiquidGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    tokens: OmniVisualTokens,
    liquidGlass: Boolean,
    surfaceAlpha: Float? = null,
    borderWidth: Dp = 1.dp
): Modifier {
    val bg = if (surfaceAlpha != null) tokens.glassSurface.copy(alpha = surfaceAlpha) else tokens.glassSurface
    return if (liquidGlass) {
        this
            .clip(shape)
            .background(bg)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.03f),
                        Color.Black.copy(alpha = 0.08f)
                    )
                )
            )
            .border(
                width = borderWidth,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.48f), tokens.glassStroke, Color.White.copy(alpha = 0.12f))
                ),
                shape = shape
            )
    } else {
        this
            .clip(shape)
            .background(bg)
            .border(borderWidth, tokens.glassStroke, shape)
    }
}

enum class IconColorGroup(val title: String, val swatchHex: Long) {
    RED("Red", 0xFFEF4444L),
    ORANGE("Orange", 0xFFF97316L),
    YELLOW("Yellow", 0xFFEAB308L),
    GREEN("Green", 0xFF22C55EL),
    TEAL("Teal", 0xFF14B8A6L),
    BLUE("Blue", 0xFF3B82F6L),
    PURPLE("Purple", 0xFFA855F7L),
    NEUTRAL("Neutral", 0xFF94A3B8L)
}

object AppIconColorClassifier {
    private val cache = ConcurrentHashMap<String, IconColorGroup>()

    fun classify(app: AppEntry): IconColorGroup {
        cache[app.key]?.let { return it }
        val img = app.icon ?: return IconColorGroup.NEUTRAL
        val group = runCatching {
            val bmp = img.asAndroidBitmap()
            val w = bmp.width
            val h = bmp.height
            if (w <= 0 || h <= 0) return@runCatching IconColorGroup.NEUTRAL
            val counts = IntArray(IconColorGroup.entries.size)
            val hsv = FloatArray(3)
            val stepX = (w / 10).coerceAtLeast(1)
            val stepY = (h / 10).coerceAtLeast(1)
            for (y in stepY until h - stepY step stepY) {
                for (x in stepX until w - stepX step stepX) {
                    val px = bmp.getPixel(x, y)
                    if (AndroidColor.alpha(px) < 180) continue
                    AndroidColor.colorToHSV(px, hsv)
                    val sat = hsv[1]
                    val valC = hsv[2]
                    if (sat < 0.20f || valC < 0.16f) continue
                    val hue = hsv[0]
                    val g = when {
                        hue < 18f || hue >= 338f -> IconColorGroup.RED
                        hue < 44f -> IconColorGroup.ORANGE
                        hue < 72f -> IconColorGroup.YELLOW
                        hue < 155f -> IconColorGroup.GREEN
                        hue < 195f -> IconColorGroup.TEAL
                        hue < 258f -> IconColorGroup.BLUE
                        hue < 338f -> IconColorGroup.PURPLE
                        else -> IconColorGroup.NEUTRAL
                    }
                    counts[g.ordinal]++
                }
            }
            var bestIdx = IconColorGroup.NEUTRAL.ordinal
            var bestVal = 0
            for (i in 0 until IconColorGroup.NEUTRAL.ordinal) {
                if (counts[i] > bestVal) {
                    bestVal = counts[i]
                    bestIdx = i
                }
            }
            IconColorGroup.entries[bestIdx]
        }.getOrDefault(IconColorGroup.NEUTRAL)
        cache[app.key] = group
        return group
    }
}