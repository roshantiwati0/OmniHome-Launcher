package com.omnihome.launcher.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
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
        ?: BuiltInThemePacks.packs.first()

    val tokens = when (settings.themeStyle) {
        ThemeStyle.IOS_GLASS -> OmniVisualTokens(
            themeStyle = ThemeStyle.IOS_GLASS,
            glassSurface = Color(0x9E121624),
            glassStroke = Color(0x33FFFFFF),
            textPrimary = Color.White,
            textSecondary = Color(0xFFCBD5E1),
            accent = dynamicPrimary,
            accentSecondary = dynamicSecondary,
            wallpaperBrush = Brush.linearGradient(pack.wallpaperColors.map { Color(it) }),
            blurIntensity = settings.blurIntensity
        )
        ThemeStyle.AMOLED_DARK -> OmniVisualTokens(
            themeStyle = ThemeStyle.AMOLED_DARK,
            glassSurface = Color(0xCC07090F),
            glassStroke = Color(0x2E22D3EE),
            textPrimary = Color.White,
            textSecondary = Color(0xFF94A3B8),
            accent = Color(settings.accentOverrideHex ?: 0xFF22D3EEL),
            accentSecondary = Color(0xFF6366F1),
            wallpaperBrush = Brush.verticalGradient(listOf(Color.Black, Color(0xFF030508), Color.Black)),
            blurIntensity = settings.blurIntensity
        )
        ThemeStyle.MINIMAL_MATTE -> OmniVisualTokens(
            themeStyle = ThemeStyle.MINIMAL_MATTE,
            glassSurface = Color(0xE01E293B),
            glassStroke = Color(0x1FFFFFFF),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFF94A3B8),
            accent = Color(0xFFE2E8F0),
            accentSecondary = Color(0xFF94A3B8),
            wallpaperBrush = Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF182235))),
            blurIntensity = 0f
        )
        ThemeStyle.MATERIAL_YOU -> OmniVisualTokens(
            themeStyle = ThemeStyle.MATERIAL_YOU,
            glassSurface = dynamicPrimary.copy(alpha = 0.24f),
            glassStroke = dynamicSecondary.copy(alpha = 0.35f),
            textPrimary = Color.White,
            textSecondary = Color(0xFFE2E8F0),
            accent = dynamicPrimary,
            accentSecondary = dynamicSecondary,
            wallpaperBrush = Brush.linearGradient(
                listOf(
                    dynamicPrimary.copy(alpha = 0.45f),
                    Color(0xFF0B0E17),
                    dynamicSecondary.copy(alpha = 0.35f)
                )
            ),
            blurIntensity = settings.blurIntensity
        )
    }

    val colorScheme = darkColorScheme(
        primary = tokens.accent,
        secondary = tokens.accentSecondary,
        background = Color(0xFF090C15),
        surface = tokens.glassSurface,
        onPrimary = Color.White,
        onBackground = tokens.textPrimary,
        onSurface = tokens.textPrimary
    )

    CompositionLocalProvider(LocalOmniTokens provides tokens) {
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

@Composable
fun Modifier.omniGlassCard(
    cornerRadius: Dp = 24.dp,
    surfaceAlpha: Float? = null
): Modifier {
    val tokens = LocalOmniTokens.current
    val shape = RoundedCornerShape(cornerRadius)
    val bg = if (surfaceAlpha != null) tokens.glassSurface.copy(alpha = surfaceAlpha) else tokens.glassSurface
    return this
        .clip(shape)
        .background(bg)
        .border(1.dp, tokens.glassStroke, shape)
}
