package com.omnihome.launcher.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.text.font.FontFamily
import com.omnihome.launcher.data.model.IconLookStyle
import com.omnihome.launcher.data.model.ThemeAppearance
import com.omnihome.launcher.data.model.WidgetFont
import com.omnihome.launcher.ui.components.LocalOmniMotion
import com.omnihome.launcher.ui.look.omniLiquidGlass
import com.omnihome.launcher.ui.widgets.widgetFontFamily
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.omnihome.launcher.data.model.IconShape
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.ThemePack
import com.omnihome.launcher.data.model.ThemeStyle

data class OmniVisualTokens(
    val themeStyle: ThemeStyle,
    val glassSurface: Color,
    val glassStroke: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentSecondary: Color,
    val wallpaperBrush: Brush,
    val blurIntensity: Float
)

val LocalOmniIconLook = staticCompositionLocalOf { IconLookStyle.ORIGINAL }
val LocalOmniLiquidGlass = staticCompositionLocalOf { true }
val LocalOmniIsLight = staticCompositionLocalOf { false }
val LocalOmniLauncherFont = staticCompositionLocalOf<FontFamily> { FontFamily.Default }

val LocalOmniTokens = staticCompositionLocalOf {
    OmniVisualTokens(
        themeStyle = ThemeStyle.IOS_GLASS,
        glassSurface = Color(0xA6141824),
        glassStroke = Color(0x28FFFFFF),
        textPrimary = Color.White,
        textSecondary = Color(0xFFCBD5E1),
        accent = Color(0xFF6366F1),
        accentSecondary = Color(0xFF22D3EE),
        wallpaperBrush = Brush.linearGradient(listOf(Color(0xFF0A0D18), Color(0xFF1E1B4B), Color(0xFF0B1F2A))),
        blurIntensity = 24f
    )
}

object BuiltInThemePacks {
    val packs = listOf(
        ThemePack(
            id = "aurora_obsidian",
            name = "Aurora Obsidian",
            subtitle = "Default OmniHome Glass + Indigo & Cyan glow",
            themeStyle = ThemeStyle.IOS_GLASS,
            iconShape = IconShape.SQUIRCLE,
            accentHex = 0xFF6366F1,
            wallpaperColors = listOf(0xFF070913, 0xFF1E1B4B, 0xFF0C3642)
        ),
        ThemePack(
            id = "amoled_neon",
            name = "AMOLED Pure Neon",
            subtitle = "Battery-saving pure black with cyan neon edges",
            themeStyle = ThemeStyle.AMOLED_DARK,
            iconShape = IconShape.CIRCLE,
            accentHex = 0xFF22D3EE,
            wallpaperColors = listOf(0xFF000000, 0xFF05080F, 0xFF000000)
        ),
        ThemePack(
            id = "sunset_coral",
            name = "Sunset Prism",
            subtitle = "Warm coral & violet iOS glass aesthetic",
            themeStyle = ThemeStyle.IOS_GLASS,
            iconShape = IconShape.ROUNDED,
            accentHex = 0xFFFB7185,
            wallpaperColors = listOf(0xFF1F122B, 0xFF4C1D95, 0xFF831843)
        ),
        ThemePack(
            id = "minimal_matte",
            name = "Minimal Matte Slate",
            subtitle = "Distraction-free clean typography & matte cards",
            themeStyle = ThemeStyle.MINIMAL_MATTE,
            iconShape = IconShape.CIRCLE,
            accentHex = 0xFFE2E8F0,
            wallpaperColors = listOf(0xFF0F172A, 0xFF1E293B, 0xFF0F172A)
        )
    )
}

@Composable
fun OmniHomeTheme(
    settings: LauncherSettings,
    wallpaperColors: List<Long>,
    content: @Composable () -> Unit
) {
    val dynamicPrimary = Color(settings.accentOverrideHex ?: wallpaperColors.firstOrNull() ?: 0xFF6366F1L)
    val dynamicSecondary = Color(wallpaperColors.getOrNull(1) ?: 0xFF22D3EEL)
    val pack = BuiltInThemePacks.packs.firstOrNull { it.id == settings.selectedWallpaperPresetId }
    val bgColors = pack?.wallpaperColors?.map { Color(it) } ?: listOf(Color(0xFF0A0F1E), Color(0xFF1E1B4B), Color(0xFF0F172A))

    val isLight = when (settings.look.appearance) {
        ThemeAppearance.LIGHT -> true
        ThemeAppearance.DARK -> false
        ThemeAppearance.AUTO -> !isSystemInDarkTheme()
    }
    val liquid = settings.look.liquidGlass
    val glassAlphaBoost = if (liquid) 0.56f else 0.78f

    val baseTokens = when (settings.themeStyle) {
        ThemeStyle.IOS_GLASS -> OmniVisualTokens(
            themeStyle = ThemeStyle.IOS_GLASS,
            glassSurface = if (isLight) Color(0xCCF8FAFC) else dynamicPrimary.copy(alpha = 0.14f).compositeOverSafe(Color(0xAA101726)),
            glassStroke = if (isLight) Color(0x88FFFFFF) else Color(0x45FFFFFF),
            textPrimary = if (isLight) Color(0xFF0F172A) else Color.White,
            textSecondary = if (isLight) Color(0xFF475569) else Color(0xFFB7C4D6),
            accent = dynamicPrimary,
            accentSecondary = dynamicSecondary,
            wallpaperBrush = Brush.verticalGradient(bgColors),
            blurIntensity = settings.blurIntensity
        )
        ThemeStyle.AMOLED_DARK -> OmniVisualTokens(
            themeStyle = ThemeStyle.AMOLED_DARK,
            glassSurface = if (isLight) Color(0xEEF8FAFC) else Color(0xEB07090F),
            glassStroke = if (isLight) Color(0x440F172A) else Color(0x28FFFFFF),
            textPrimary = if (isLight) Color(0xFF0F172A) else Color.White,
            textSecondary = if (isLight) Color(0xFF475569) else Color(0xFF9CA3AF),
            accent = dynamicPrimary,
            accentSecondary = dynamicSecondary,
            wallpaperBrush = Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF05060B))),
            blurIntensity = settings.blurIntensity * 0.7f
        )
        ThemeStyle.MINIMAL_MATTE -> OmniVisualTokens(
            themeStyle = ThemeStyle.MINIMAL_MATTE,
            glassSurface = if (isLight) Color(0xDDF1F5F9) else Color(0xD4171923),
            glassStroke = if (isLight) Color(0x330F172A) else Color(0x24FFFFFF),
            textPrimary = if (isLight) Color(0xFF111827) else Color(0xFFF3F4F6),
            textSecondary = if (isLight) Color(0xFF4B5563) else Color(0xFFA1A1AA),
            accent = dynamicPrimary,
            accentSecondary = dynamicSecondary,
            wallpaperBrush = Brush.verticalGradient(bgColors),
            blurIntensity = settings.blurIntensity * 0.5f
        )
        ThemeStyle.MATERIAL_YOU -> OmniVisualTokens(
            themeStyle = ThemeStyle.MATERIAL_YOU,
            glassSurface = if (isLight) dynamicPrimary.copy(alpha = 0.14f).compositeOverSafe(Color(0xE8FFFFFF))
            else dynamicPrimary.copy(alpha = 0.22f).compositeOverSafe(Color(0xCC0D111C)),
            glassStroke = dynamicPrimary.copy(alpha = if (isLight) 0.35f else 0.48f),
            textPrimary = if (isLight) Color(0xFF0F172A) else Color.White,
            textSecondary = if (isLight) Color(0xFF334155) else Color(0xFFD5DCF0),
            accent = dynamicPrimary,
            accentSecondary = dynamicSecondary,
            wallpaperBrush = Brush.verticalGradient(listOf(dynamicPrimary.copy(alpha = 0.65f), Color(0xFF0A0C16))),
            blurIntensity = settings.blurIntensity * glassAlphaBoost
        )
    }

    val colorScheme = if (isLight) {
        lightColorScheme(
            primary = baseTokens.accent,
            secondary = baseTokens.accentSecondary,
            background = Color(0xFFF1F5F9),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = dynamicPrimary.copy(alpha = 0.10f).compositeOverSafe(Color(0xFFE2E8F0)),
            onPrimary = Color.White,
            onSecondary = Color(0xFF0F172A),
            onBackground = Color(0xFF0F172A),
            onSurface = Color(0xFF0F172A)
        )
    } else {
        darkColorScheme(
            primary = baseTokens.accent,
            secondary = baseTokens.accentSecondary,
            background = Color(0xFF090C15),
            surface = Color(0xFF121826),
            surfaceVariant = dynamicPrimary.copy(alpha = 0.14f).compositeOverSafe(Color(0xFF192234)),
            onPrimary = Color.White,
            onSecondary = Color.White,
            onBackground = Color.White,
            onSurface = Color.White
        )
    }

    val launcherFontFamily = if (settings.look.launcherFont == WidgetFont.DEFAULT) FontFamily.Default
    else widgetFontFamily(settings.look.launcherFont)

    CompositionLocalProvider(
        LocalOmniTokens provides baseTokens,
        LocalOmniMotion provides settings.motion,
        LocalOmniIconLook provides settings.look.iconLook,
        LocalOmniLiquidGlass provides liquid,
        LocalOmniIsLight provides isLight,
        LocalOmniLauncherFont provides launcherFontFamily
    ) {

        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}

fun iconShapeToCompose(shape: IconShape): Shape = when (shape) {
    IconShape.SQUIRCLE -> RoundedCornerShape(28)
    IconShape.CIRCLE -> CircleShape
    IconShape.ROUNDED -> RoundedCornerShape(16.dp)
    IconShape.SQUARE -> RectangleShape
    IconShape.TEARDROP -> GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        moveTo(w * 0.5f, 0f)
        cubicTo(w * 0.9f, 0f, w, h * 0.1f, w, h * 0.5f)
        cubicTo(w, h * 0.9f, w * 0.9f, h, w * 0.5f, h)
        cubicTo(w * 0.1f, h, 0f, h * 0.9f, 0f, h * 0.5f)
        lineTo(0f, h * 0.12f)
        quadraticTo(0f, 0f, w * 0.12f, 0f)
        close()
    }
}

private fun Color.compositeOverSafe(background: Color): Color {
    val fgA = alpha.coerceIn(0f, 1f)
    val bgA = background.alpha.coerceIn(0f, 1f)
    val outA = fgA + bgA * (1f - fgA)
    if (outA <= 0.001f) return Color.Transparent
    return Color(
        red = (red * fgA + background.red * bgA * (1f - fgA)) / outA,
        green = (green * fgA + background.green * bgA * (1f - fgA)) / outA,
        blue = (blue * fgA + background.blue * bgA * (1f - fgA)) / outA,
        alpha = outA
    )
}

@Composable
fun Modifier.omniGlassCard(
    cornerRadius: Dp = 24.dp,
    surfaceAlpha: Float? = null
): Modifier {
    val tokens = LocalOmniTokens.current
    val liquid = LocalOmniLiquidGlass.current
    val shape = RoundedCornerShape(cornerRadius)
    return omniLiquidGlass(
        shape = shape,
        tokens = tokens,
        liquidGlass = liquid,
        surfaceAlpha = surfaceAlpha
    )
}