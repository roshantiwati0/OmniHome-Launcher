package com.omnihome.launcher.ui.widgets

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.studio.widgyIconFor
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The look to draw: the dark one while the phone is dark and the design has one. */
fun WidgyWidgetConfig.lookFor(dark: Boolean): WidgyWidgetConfig = if (dark) (darkVariant ?: this) else this

/**
 * Draws a layer-by-layer custom widget (the output of the widget studio).
 * The size comes from [modifier]; every layer is placed as a fraction of that size.
 *
 * [selectedLayerId] is the layer being edited: it is always shown, even when its "show when" rule is false.
 * [forceDark] lets the studio preview the light or dark look; null follows the phone.
 * [interactive] false turns off every tap inside the widget (used for previews).
 */
@Composable
fun WidgyWidgetCanvas(
    config: WidgyWidgetConfig,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    onTapAction: (GestureAction, String?) -> Unit,
    modifier: Modifier = Modifier,
    selectedLayerId: String? = null,
    forceDark: Boolean? = null,
    interactive: Boolean = true
) {
    val dark = forceDark ?: isSystemInDarkTheme()
    val look = config.lookFor(dark)
    val context = LocalContext.current

    // the shared clock only changes once a minute, so layers that show seconds get their own tick
    val needsSeconds = remember(look.layers) {
        look.layers.any {
            it.visible && ((it.type == WidgyLayerType.ANALOG_CLOCK && it.clockSeconds) ||
                (it.type == WidgyLayerType.TEXT && it.text.contains("{sec}")))
        }
    }
    val secondTick by produceState(0L, needsSeconds) {
        if (needsSeconds) {
            while (true) {
                value = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    val shape = RoundedCornerShape(look.cornerRadiusDp.dp)
    val bgModifier = when (look.backgroundStyle) {
        WidgyBackgroundStyle.GLASS -> Modifier
            .background(Color(look.bgColorHex).copy(alpha = look.backgroundOpacity.coerceIn(0.05f, 0.95f)))
            .border(1.dp, Color(0x36FFFFFF), shape)
        WidgyBackgroundStyle.TRANSPARENT_CROP -> Modifier
        WidgyBackgroundStyle.SOLID -> Modifier.background(Color(look.bgColorHex))
        WidgyBackgroundStyle.GRADIENT -> Modifier.background(
            widgyGradient(look.bgColorHex, look.bgGradientEndHex, look.bgGradientAngle)
        )
        WidgyBackgroundStyle.PHOTO -> Modifier.background(Color(look.bgColorHex))
    }
    val strokeModifier =
        if (look.bgStrokeWidthDp > 0f) Modifier.border(look.bgStrokeWidthDp.dp, Color(look.bgStrokeHex), shape) else Modifier

    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .then(bgModifier)
            .then(strokeModifier)
            .then(
                if (interactive && config.tapAction != GestureAction.NONE) {
                    Modifier.clickable { onTapAction(config.tapAction, config.tapPackage) }
                } else Modifier
            )
    ) {
        val w = maxWidth
        val h = maxHeight
        // reading the tick here redraws the layers every second, only when a layer asked for seconds
        val tick = if (needsSeconds) secondTick else 0L

        if (look.backgroundStyle == WidgyBackgroundStyle.PHOTO && look.bgPhotoUri != null) {
            AsyncImage(
                model = look.bgPhotoUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (look.bgPhotoDim > 0f) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = look.bgPhotoDim.coerceIn(0f, 0.9f))))
            }
        }

        look.layers.forEach { layer ->
            val show = layer.visible &&
                (layer.id == selectedLayerId || widgyConditionMet(layer.visibleWhen, telemetry, media))
            if (show) {
                val onTap: (() -> Unit)? = when {
                    !interactive -> null
                    layer.tapExtra == WidgyTapExtra.LINK ->
                        if (layer.tapUrl.isBlank()) null else ({ openWidgyLink(context, layer.tapUrl) })
                    layer.tapExtra == WidgyTapExtra.MEDIA_PLAY_PAUSE -> ({ sendWidgyMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) })
                    layer.tapExtra == WidgyTapExtra.MEDIA_NEXT -> ({ sendWidgyMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT) })
                    layer.tapExtra == WidgyTapExtra.MEDIA_PREVIOUS -> ({ sendWidgyMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS) })
                    layer.tapAction != GestureAction.NONE -> ({ onTapAction(layer.tapAction, layer.tapPackage) })
                    else -> null
                }
                WidgyLayerView(layer, w, h, telemetry, media, tick, onTap)
            }
        }
    }
}

@Composable
private fun WidgyLayerView(
    layer: WidgyLayer,
    w: Dp,
    h: Dp,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    tick: Long,
    onTap: (() -> Unit)?
) {
    val density = LocalDensity.current.density
    val isText = layer.type == WidgyLayerType.TEXT
    val boxW: Dp = (w * layer.widthFraction).coerceAtLeast(2.dp)
    val boxH: Dp = (h * layer.heightFraction).coerceAtLeast(1.dp)
    val lines = layer.maxLines.coerceIn(1, 8)
    // text hangs on its point (left, centre or right of it) and may be as wide as the widget
    val layerW = if (isText) w else boxW
    val layerH = if (isText) (layer.fontSizeSp * (0.3f + layer.lineSpacing.coerceIn(0.8f, 3f) * lines)).dp else boxH
    val anchorX = w * layer.xFraction
    val offsetX = when {
        !isText -> anchorX - layerW / 2
        layer.textAlign == WidgyTextAlign.LEFT -> anchorX
        layer.textAlign == WidgyTextAlign.RIGHT -> anchorX - layerW
        else -> anchorX - layerW / 2
    }
    val pivotX = when {
        !isText -> 0.5f
        layer.textAlign == WidgyTextAlign.LEFT -> 0f
        layer.textAlign == WidgyTextAlign.RIGHT -> 1f
        else -> 0.5f
    }
    val plainAlpha = if (layer.blend == WidgyBlend.NORMAL) layer.opacity.coerceIn(0f, 1f) else 1f

    val base = Modifier
        .offset(x = offsetX, y = h * layer.yFraction - layerH / 2)
        .size(layerW, layerH)
        .graphicsLayer {
            rotationZ = layer.rotation
            alpha = plainAlpha
            transformOrigin = TransformOrigin(pivotX, 0.5f)
        }
        .then(if (layer.blend != WidgyBlend.NORMAL) Modifier.widgyBlend(layer.opacity, layer.blend) else Modifier)
        .then(if (onTap != null) Modifier.clickable(onClick = onTap) else Modifier)

    when (layer.type) {
        WidgyLayerType.TEXT -> Box(
            base,
            contentAlignment = when (layer.textAlign) {
                WidgyTextAlign.LEFT -> Alignment.CenterStart
                WidgyTextAlign.RIGHT -> Alignment.CenterEnd
                WidgyTextAlign.CENTER -> Alignment.Center
            }
        ) {
            BasicText(
                text = widgyDisplayText(layer, telemetry, media, tick),
                style = widgyTextStyle(layer, density),
                maxLines = lines,
                softWrap = lines > 1
            )
        }

        WidgyLayerType.SHAPE -> Canvas(base) { drawWidgyShape(layer) }

        WidgyLayerType.RING_PROGRESS, WidgyLayerType.ARC_PROGRESS -> {
            val pct = resolveProgressFraction(layer.progressDataTag, telemetry, media).coerceIn(0f, 1f)
            val ring = layer.type == WidgyLayerType.RING_PROGRESS
            Box(base, contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = (size.minDimension * layer.thickness.coerceIn(0.02f, 0.5f)).coerceAtLeast(2.dp.toPx())
                    val d = (size.minDimension - stroke).coerceAtLeast(1f)
                    val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
                    val start = if (ring) -90f else layer.arcStart
                    val sweep = if (ring) 360f else layer.arcSweep.coerceIn(10f, 360f)
                    val cap = if (layer.roundCaps) StrokeCap.Round else StrokeCap.Butt
                    drawArc(
                        Color(layer.trackHex), start, sweep, false, tl, Size(d, d),
                        style = Stroke(stroke, cap = if (ring) StrokeCap.Butt else cap)
                    )
                    if (pct > 0f) {
                        drawArc(
                            brush = widgyBrush(layer.accentHex, layer.gradientEndHex, layer.gradientAngle),
                            startAngle = start, sweepAngle = sweep * pct, useCenter = false,
                            topLeft = tl, size = Size(d, d), style = Stroke(stroke, cap = cap)
                        )
                    }
                }
                if (layer.showValue) {
                    Text(
                        text = "${(pct * 100).toInt()}%",
                        color = Color(layer.colorHex),
                        fontSize = (minOf(boxW, boxH).value * 0.24f).coerceIn(8f, 22f).sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = widgetFontFamily(layer.font)
                    )
                }
            }
        }

        WidgyLayerType.BAR_PROGRESS -> {
            val pct = resolveProgressFraction(layer.progressDataTag, telemetry, media).coerceIn(0f, 1f)
            Canvas(base) {
                val vertical = size.height > size.width
                val r = if (layer.roundCaps) size.minDimension / 2f
                else layer.cornerRadiusDp.dp.toPx().coerceAtMost(size.minDimension / 2f)
                drawRoundRect(Color(layer.trackHex), Offset.Zero, size, CornerRadius(r, r))
                if (pct > 0f) {
                    val brush = widgyBrush(layer.accentHex, layer.gradientEndHex, layer.gradientAngle)
                    if (vertical) {
                        val ph = (size.height * pct).coerceAtLeast(size.width.coerceAtMost(size.height))
                        drawRoundRect(brush, Offset(0f, size.height - ph), Size(size.width, ph), CornerRadius(r, r))
                    } else {
                        val pw = (size.width * pct).coerceAtLeast(size.height.coerceAtMost(size.width))
                        drawRoundRect(brush, Offset.Zero, Size(pw, size.height), CornerRadius(r, r))
                    }
                }
            }
        }

        WidgyLayerType.ANALOG_CLOCK -> Canvas(base) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            val handColor = Color(layer.colorHex)
            val accent = Color(layer.accentHex)
            if (layer.clockFace) drawCircle(Color(layer.trackHex), radius = r, center = c)
            if (layer.strokeWidthDp > 0f) {
                val sw = layer.strokeWidthDp.dp.toPx()
                drawCircle(Color(layer.strokeHex), radius = r - sw / 2f, center = c, style = Stroke(sw))
            }
            if (layer.clockTicks) {
                for (i in 0 until 12) {
                    val a = i * 30.0 * PI / 180.0
                    val big = i % 3 == 0
                    val inner = r * (if (big) 0.80f else 0.86f)
                    val outer = r * 0.94f
                    drawLine(
                        handColor.copy(alpha = handColor.alpha * (if (big) 0.9f else 0.5f)),
                        Offset(c.x + (inner * cos(a)).toFloat(), c.y + (inner * sin(a)).toFloat()),
                        Offset(c.x + (outer * cos(a)).toFloat(), c.y + (outer * sin(a)).toFloat()),
                        (r * (if (big) 0.035f else 0.02f)).coerceAtLeast(1f), StrokeCap.Round
                    )
                }
            }
            val hAng = Math.toRadians(((telemetry.hours % 12) + telemetry.minutes / 60f) * 30.0 - 90.0)
            val mAng = Math.toRadians(telemetry.minutes * 6.0 - 90.0)
            drawLine(handColor, c, Offset(c.x + (r * 0.5f * cos(hAng)).toFloat(), c.y + (r * 0.5f * sin(hAng)).toFloat()), 3.dp.toPx(), StrokeCap.Round)
            drawLine(
                if (layer.clockSeconds) handColor else accent,
                c, Offset(c.x + (r * 0.78f * cos(mAng)).toFloat(), c.y + (r * 0.78f * sin(mAng)).toFloat()), 2.dp.toPx(), StrokeCap.Round
            )
            if (layer.clockSeconds) {
                // the tick is in milliseconds since 1970; the second of the minute is the same in every time zone
                val sec = if (tick > 0L) ((tick / 1000L) % 60L).toInt() else Calendar.getInstance().get(Calendar.SECOND)
                val sAng = Math.toRadians(sec * 6.0 - 90.0)
                drawLine(accent, c, Offset(c.x + (r * 0.86f * cos(sAng)).toFloat(), c.y + (r * 0.86f * sin(sAng)).toFloat()), 1.dp.toPx(), StrokeCap.Round)
                drawCircle(accent, radius = 2.5.dp.toPx(), center = c)
            }
        }

        WidgyLayerType.BAR_CHART -> {
            val values: List<Int> = when (layer.chartSource) {
                WidgyChartSource.HOURLY_TEMP -> telemetry.weatherHourly.map { it.second }
                WidgyChartSource.DAILY_MAX -> telemetry.weatherDaily.map { it.maxC }
                WidgyChartSource.DAILY_MIN -> telemetry.weatherDaily.map { it.minC }
            }
            if (values.isEmpty()) {
                // nothing is invented: the chart stays empty until the weather has loaded
                Box(base, contentAlignment = Alignment.Center) {
                    Text("No weather yet", color = Color(layer.colorHex).copy(alpha = 0.6f), fontSize = 10.sp, maxLines = 1)
                }
            } else {
                val lo = values.minOrNull() ?: 0
                val hi = (values.maxOrNull() ?: 1).coerceAtLeast(lo + 1)
                val samples = values.map { 0.25f + 0.75f * (it - lo) / (hi - lo).toFloat() }
                Canvas(base) {
                    val brush = widgyBrush(layer.accentHex, layer.gradientEndHex, layer.gradientAngle)
                    val count = samples.size
                    if (layer.chartStyle == WidgyChartStyle.BARS || count < 2) {
                        val barWidth = size.width / (count * 1.6f)
                        samples.forEachIndexed { idx, frac ->
                            val bh = size.height * frac
                            drawRoundRect(
                                brush = brush,
                                topLeft = Offset(idx * (barWidth * 1.6f), size.height - bh),
                                size = Size(barWidth, bh),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                        }
                    } else {
                        val lineW = (size.height * 0.05f).coerceIn(1.5.dp.toPx(), 4.dp.toPx())
                        val stepX = size.width / (count - 1)
                        val line = Path()
                        samples.forEachIndexed { idx, frac ->
                            val x = idx * stepX
                            val y = size.height - (size.height - lineW) * frac
                            if (idx == 0) line.moveTo(x, y) else line.lineTo(x, y)
                        }
                        if (layer.chartStyle == WidgyChartStyle.AREA) {
                            val area = Path()
                            area.addPath(line)
                            area.lineTo(size.width, size.height)
                            area.lineTo(0f, size.height)
                            area.close()
                            drawPath(area, brush, alpha = 0.28f)
                        }
                        drawPath(line, brush, style = Stroke(lineW, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }

        WidgyLayerType.PHOTO -> {
            val photoShape = widgyClipShape(layer)
            val framed = base
                .clip(photoShape)
                .then(
                    if (layer.strokeWidthDp > 0f) Modifier.border(layer.strokeWidthDp.dp, Color(layer.strokeHex), photoShape)
                    else Modifier
                )
            val scale = if (layer.photoFit) ContentScale.Fit else ContentScale.Crop
            val art = media.artwork
            when {
                layer.photoSource == WidgyPhotoSource.ALBUM_ART && art != null ->
                    Image(bitmap = art, contentDescription = null, contentScale = scale, modifier = framed)

                layer.photoSource == WidgyPhotoSource.FILE && layer.photoUri != null ->
                    AsyncImage(model = layer.photoUri, contentDescription = null, contentScale = scale, modifier = framed)

                else -> Box(
                    framed.background(Brush.linearGradient(listOf(Color(layer.accentHex), Color(0xFFEC4899)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (layer.photoSource == WidgyPhotoSource.ALBUM_ART) Icons.Rounded.MusicNote else Icons.Rounded.Photo,
                        null, tint = Color(0xCCFFFFFF),
                        modifier = Modifier.size(minOf(boxW, boxH) * 0.4f)
                    )
                }
            }
        }

        WidgyLayerType.ICON -> Icon(
            imageVector = widgyIconFor(layer.iconName, telemetry, media),
            contentDescription = null,
            tint = Color(layer.accentHex),
            modifier = base
        )

        WidgyLayerType.TAP_AREA -> Box(base)
    }
}

// ------------------------------------------------------------------ drawing helpers

/** A two-colour gradient at an angle: 0 = left to right, 90 = top to bottom. */
fun widgyGradient(startHex: Long, endHex: Long, angleDeg: Float): Brush {
    val colors = listOf(Color(startHex), Color(endHex))
    return object : ShaderBrush() {
        override fun createShader(size: Size): Shader {
            val a = angleDeg * PI.toFloat() / 180f
            val cx = size.width / 2f
            val cy = size.height / 2f
            val dx = cos(a) * size.width / 2f
            val dy = sin(a) * size.height / 2f
            return LinearGradientShader(Offset(cx - dx, cy - dy), Offset(cx + dx, cy + dy), colors)
        }
    }
}

/** One colour, or a gradient when the layer has a second colour. */
fun widgyBrush(startHex: Long, endHex: Long?, angleDeg: Float): Brush =
    if (endHex == null) SolidColor(Color(startHex)) else widgyGradient(startHex, endHex, angleDeg)

/** The outline of a shape layer inside a box of [size]. [radiusPx] is only used by rectangles. */
fun widgyShapePath(layer: WidgyLayer, size: Size, radiusPx: Float): Path {
    val path = Path()
    val cx = size.width / 2f
    val cy = size.height / 2f
    fun ring(points: Int, innerEvery: Boolean) {
        val total = if (innerEvery) points * 2 else points
        for (i in 0 until total) {
            val a = -PI / 2.0 + i * 2.0 * PI / total
            val k = if (innerEvery && i % 2 == 1) layer.starInset.coerceIn(0.1f, 0.95f) else 1f
            val x = cx + (cx * k * cos(a)).toFloat()
            val y = cy + (cy * k * sin(a)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }
    when (layer.shape) {
        WidgyShape.RECTANGLE, WidgyShape.LINE -> {
            val r = radiusPx.coerceIn(0f, size.minDimension / 2f)
            path.addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r, r)))
        }
        WidgyShape.ELLIPSE -> path.addOval(Rect(0f, 0f, size.width, size.height))
        WidgyShape.TRIANGLE -> {
            path.moveTo(cx, 0f)
            path.lineTo(size.width, size.height)
            path.lineTo(0f, size.height)
            path.close()
        }
        WidgyShape.POLYGON -> ring(layer.shapeSides.coerceIn(3, 12), false)
        WidgyShape.STAR -> ring(layer.shapeSides.coerceIn(3, 12), true)
    }
    return path
}

private fun widgyClipShape(layer: WidgyLayer): Shape =
    if (layer.shape == WidgyShape.RECTANGLE || layer.shape == WidgyShape.LINE) RoundedCornerShape(layer.cornerRadiusDp.dp)
    else GenericShape { size, _ -> addPath(widgyShapePath(layer, size, 0f)) }

private fun DrawScope.drawWidgyShape(layer: WidgyLayer) {
    val fill = widgyBrush(layer.accentHex, layer.gradientEndHex, layer.gradientAngle)
    if (layer.shape == WidgyShape.LINE) {
        val y = size.height / 2f
        val inset = if (layer.roundCaps) size.height / 2f else 0f
        drawLine(
            brush = fill,
            start = Offset(inset.coerceAtMost(size.width / 2f), y),
            end = Offset((size.width - inset).coerceAtLeast(size.width / 2f), y),
            strokeWidth = size.height,
            cap = if (layer.roundCaps) StrokeCap.Round else StrokeCap.Butt
        )
        return
    }
    val path = widgyShapePath(layer, size, layer.cornerRadiusDp.dp.toPx())
    if (layer.shadowRadiusDp > 0f) {
        val shadowPaint = Paint().asFrameworkPaint()
        shadowPaint.isAntiAlias = true
        shadowPaint.color = Color(layer.accentHex).toArgb()
        shadowPaint.setShadowLayer(
            layer.shadowRadiusDp.dp.toPx(), layer.shadowDxDp.dp.toPx(), layer.shadowDyDp.dp.toPx(), Color(layer.shadowHex).toArgb()
        )
        drawIntoCanvas { it.nativeCanvas.drawPath(path.asAndroidPath(), shadowPaint) }
    }
    drawPath(path, fill)
    if (layer.strokeWidthDp > 0f) {
        drawPath(path, Color(layer.strokeHex), style = Stroke(layer.strokeWidthDp.dp.toPx(), join = StrokeJoin.Round))
    }
}

/** Draws the layer through an off-screen layer so it can mix with what is under it. */
private fun Modifier.widgyBlend(opacity: Float, blend: WidgyBlend): Modifier {
    val mode = when (blend) {
        WidgyBlend.NORMAL -> BlendMode.SrcOver
        WidgyBlend.MULTIPLY -> BlendMode.Multiply
        WidgyBlend.SCREEN -> BlendMode.Screen
        WidgyBlend.OVERLAY -> BlendMode.Overlay
        WidgyBlend.ADD -> BlendMode.Plus
        WidgyBlend.DARKEN -> BlendMode.Darken
        WidgyBlend.LIGHTEN -> BlendMode.Lighten
        WidgyBlend.DIFFERENCE -> BlendMode.Difference
    }
    val a = opacity.coerceIn(0f, 1f)
    return this.drawWithContent {
        val paint = Paint()
        paint.alpha = a
        paint.blendMode = mode
        val pad = 48.dp.toPx()
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(-pad, -pad, size.width + pad, size.height + pad), paint)
            drawContent()
            canvas.restore()
        }
    }
}

/** The text style of a text layer. [density] turns the shadow's dp into pixels. */
fun widgyTextStyle(layer: WidgyLayer, density: Float): TextStyle {
    val weight = when {
        layer.fontWeight in 100..900 -> FontWeight(layer.fontWeight)
        layer.bold -> FontWeight.SemiBold
        else -> FontWeight.Normal
    }
    val shadow = if (layer.shadowRadiusDp > 0f) {
        Shadow(
            color = Color(layer.shadowHex),
            offset = Offset(layer.shadowDxDp * density, layer.shadowDyDp * density),
            blurRadius = layer.shadowRadiusDp * density
        )
    } else null
    val base = TextStyle(
        fontSize = layer.fontSizeSp.sp,
        lineHeight = (layer.fontSizeSp * layer.lineSpacing.coerceIn(0.8f, 3f)).sp,
        fontWeight = weight,
        fontStyle = if (layer.italic) FontStyle.Italic else FontStyle.Normal,
        fontFamily = widgetFontFamily(layer.font),
        letterSpacing = layer.letterSpacingSp.sp,
        textDecoration = if (layer.underline) TextDecoration.Underline else TextDecoration.None,
        textAlign = when (layer.textAlign) {
            WidgyTextAlign.LEFT -> TextAlign.Left
            WidgyTextAlign.RIGHT -> TextAlign.Right
            WidgyTextAlign.CENTER -> TextAlign.Center
        },
        shadow = shadow
    )
    val end = layer.gradientEndHex
    return if (end != null) base.copy(brush = widgyGradient(layer.colorHex, end, layer.gradientAngle))
    else base.copy(color = Color(layer.colorHex))
}

/** The words a text layer shows right now: live values filled in, then the chosen letter case. */
fun widgyDisplayText(layer: WidgyLayer, telemetry: SystemTelemetry, media: MediaPlaybackState, tick: Long = 0L): String {
    val raw = resolveWidgyTags(layer.text, telemetry, media, tick)
    return when (layer.textCase) {
        WidgyTextCase.AS_TYPED -> raw
        WidgyTextCase.UPPER -> raw.uppercase()
        WidgyTextCase.LOWER -> raw.lowercase()
    }
}

// ------------------------------------------------------------------ taps

private fun openWidgyLink(context: Context, raw: String) {
    val trimmed = raw.trim()
    val url = if (trimmed.contains(":")) trimmed else "https://$trimmed"
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun sendWidgyMediaKey(context: Context, keyCode: Int) {
    runCatching {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
}

// ------------------------------------------------------------------ live data

/** Every live value a text layer can show, grouped for the studio: tag to a short description. */
val widgyTokenGroups: List<Pair<String, List<Pair<String, String>>>> = listOf(
    "Time" to listOf(
        "{time}" to "Time", "{hour}" to "Hour", "{min}" to "Minute", "{sec}" to "Second", "{ampm}" to "AM / PM",
        "{hour24}" to "Hour, 24h", "{greeting}" to "Good morning…"
    ),
    "Date" to listOf(
        "{date}" to "Date", "{day}" to "Weekday", "{day_short}" to "Weekday, short", "{day_num}" to "Day number",
        "{month}" to "Month", "{month_short}" to "Month, short", "{month_num}" to "Month number", "{year}" to "Year",
        "{week}" to "Week number", "{day_of_year}" to "Day of year", "{days_left}" to "Days left this year",
        "{df:EEE d MMM}" to "Your own date format"
    ),
    "Battery" to listOf(
        "{battery}" to "Battery %", "{battery_num}" to "Battery number", "{charging}" to "Charging or not",
        "{bt_name}" to "Bluetooth device", "{bt_battery}" to "Bluetooth battery"
    ),
    "Weather" to listOf(
        "{temp}" to "Temperature", "{condition}" to "Condition", "{weather}" to "Temp + condition",
        "{high}" to "Today's high", "{low}" to "Today's low", "{place}" to "Place"
    ),
    "Calendar" to listOf("{next_event}" to "Next event"),
    "Health" to listOf("{steps}" to "Steps today", "{step_goal}" to "Step goal", "{steps_pct}" to "Steps % of goal"),
    "Music" to listOf(
        "{song}" to "Song", "{artist}" to "Artist", "{music_state}" to "Playing or paused",
        "{song_pos}" to "Song position", "{song_len}" to "Song length"
    ),
    "Device" to listOf(
        "{device}" to "Phone model", "{maker}" to "Phone maker", "{android}" to "Android version",
        "{ram}" to "RAM used %", "{ram_detail}" to "RAM detail", "{storage}" to "Storage used %",
        "{storage_detail}" to "Storage detail", "{network}" to "Network", "{wifi}" to "Wi-Fi on/off",
        "{bluetooth}" to "Bluetooth on/off", "{brightness}" to "Brightness", "{volume}" to "Volume", "{dnd}" to "Do not disturb"
    )
)

/** What a ring, arc or bar can follow: tag to a title. */
val widgyProgressSources: List<Pair<String, String>> = listOf(
    "{battery}" to "Battery",
    "{steps}" to "Steps",
    "{ram}" to "RAM",
    "{storage}" to "Storage",
    "{day}" to "Day gone",
    "{hour}" to "Hour gone",
    "{week}" to "Week gone",
    "{month}" to "Month gone",
    "{year}" to "Year gone",
    "{song}" to "Song position",
    "{brightness}" to "Brightness",
    "{volume}" to "Volume",
    "{bt_battery}" to "Bluetooth battery"
)

private val widgyTagRegex = Regex("\\{([a-z_0-9]+)(?::([^\\}]*))?\\}")

private fun clockText(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val m = total / 60L
    val s = total % 60L
    return "$m:" + (if (s < 10L) "0$s" else "$s")
}

private fun widgyTagValue(name: String, arg: String?, t: SystemTelemetry, m: MediaPlaybackState, tick: Long): String? {
    val cal = Calendar.getInstance()
    if (tick > 0L) cal.timeInMillis = tick
    val locale = Locale.getDefault()
    fun fmt(pattern: String): String = runCatching { SimpleDateFormat(pattern, locale).format(cal.time) }.getOrDefault("")
    val is24 = t.amPm.isBlank()
    return when (name) {
        "time" -> if (is24) t.timeText else "${t.timeText} ${t.amPm}"
        "hour" -> fmt(if (is24) "HH" else "h")
        "hour24" -> fmt("HH")
        "hour12" -> fmt("h")
        "min" -> fmt("mm")
        "sec" -> fmt("ss")
        "ampm" -> t.amPm
        "greeting" -> when (cal.get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Good night"
        }
        "date" -> t.dateText
        "day" -> t.dayOfWeek
        "day_short" -> fmt("EEE")
        "day_num" -> fmt("d")
        "month" -> fmt("MMMM")
        "month_short" -> fmt("MMM")
        "month_num" -> fmt("M")
        "year" -> fmt("yyyy")
        "week" -> cal.get(Calendar.WEEK_OF_YEAR).toString()
        "day_of_year" -> cal.get(Calendar.DAY_OF_YEAR).toString()
        "days_left" -> (cal.getActualMaximum(Calendar.DAY_OF_YEAR) - cal.get(Calendar.DAY_OF_YEAR)).toString()
        "df" -> if (arg.isNullOrBlank()) "" else fmt(arg)
        "battery" -> "${t.batteryPercent}%"
        "battery_num" -> "${t.batteryPercent}"
        "charging" -> if (t.isCharging) "Charging" else "On battery"
        "bt_name" -> t.bluetoothDeviceName
        "bt_battery" -> t.bluetoothBatteryPercent?.let { "$it%" } ?: "--"
        "steps" -> "${t.stepsToday}"
        "step_goal" -> "${t.stepGoal}"
        "steps_pct" -> "${(t.stepsToday * 100L / t.stepGoal.coerceAtLeast(1)).coerceIn(0L, 999L)}%"
        "ram" -> "${t.ramUsedPercent}%"
        "ram_detail" -> t.ramSummary
        "storage" -> "${t.storageUsedPercent}%"
        "storage_detail" -> t.storageSummary
        "weather" -> if (t.weatherLoaded) "${t.weatherTempC}° ${t.weatherCondition}" else "--°"
        "temp" -> if (t.weatherLoaded) "${t.weatherTempC}°" else "--°"
        "condition" -> if (t.weatherLoaded) t.weatherCondition else ""
        "high" -> t.weatherDaily.firstOrNull()?.let { "${it.maxC}°" } ?: "--°"
        "low" -> t.weatherDaily.firstOrNull()?.let { "${it.minC}°" } ?: "--°"
        "place" -> t.weatherPlace
        "song" -> m.title
        "artist" -> m.artist
        "music_state" -> if (m.isPlaying) "Playing" else "Paused"
        "song_pos" -> if (m.durationMs > 0L) clockText(m.positionMs) else "--:--"
        "song_len" -> if (m.durationMs > 0L) clockText(m.durationMs) else "--:--"
        "next_event" -> t.nextCalendarEvent
        "network" -> t.networkLabel
        "wifi" -> if (t.wifiOn) "On" else "Off"
        "bluetooth" -> if (t.bluetoothOn) "On" else "Off"
        "brightness" -> "${t.brightnessPercent}%"
        "volume" -> "${t.volumePercent}%"
        "dnd" -> if (t.isDndEnabled) "On" else "Off"
        "device" -> Build.MODEL ?: ""
        "maker" -> Build.MANUFACTURER ?: ""
        "android" -> Build.VERSION.RELEASE ?: ""
        else -> null
    }
}

/** Swaps every {tag} in [template] for its live value. Unknown tags are left as typed. */
fun resolveWidgyTags(template: String, telemetry: SystemTelemetry, media: MediaPlaybackState, tick: Long = 0L): String {
    if (!template.contains('{')) return template
    return widgyTagRegex.replace(template) { match ->
        val arg = match.groups[2]?.value
        widgyTagValue(match.groupValues[1], arg, telemetry, media, tick) ?: match.value
    }
}

fun resolveProgressFraction(tag: String, telemetry: SystemTelemetry, media: MediaPlaybackState? = null): Float {
    val cal = Calendar.getInstance()
    val value = when (tag.trim().lowercase()) {
        "{battery}" -> telemetry.batteryPercent / 100f
        "{steps}" -> telemetry.stepsToday.toFloat() / telemetry.stepGoal.coerceAtLeast(1)
        "{ram}" -> telemetry.ramUsedPercent / 100f
        "{storage}" -> telemetry.storageUsedPercent / 100f
        "{day}" -> (telemetry.hours * 60 + telemetry.minutes) / 1440f
        "{hour}" -> telemetry.minutes / 60f
        "{week}" -> {
            val dayIndex = (cal.get(Calendar.DAY_OF_WEEK) - cal.firstDayOfWeek + 7) % 7
            (dayIndex + (telemetry.hours * 60 + telemetry.minutes) / 1440f) / 7f
        }
        "{month}" -> (cal.get(Calendar.DAY_OF_MONTH) - 1 + telemetry.hours / 24f) / cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        "{year}" -> (cal.get(Calendar.DAY_OF_YEAR) - 1 + telemetry.hours / 24f) / cal.getActualMaximum(Calendar.DAY_OF_YEAR)
        "{song}" -> if (media != null && media.durationMs > 0L) media.positionMs.toFloat() / media.durationMs else 0f
        "{brightness}" -> telemetry.brightnessPercent / 100f
        "{volume}" -> telemetry.volumePercent / 100f
        "{bt_battery}" -> (telemetry.bluetoothBatteryPercent ?: 0) / 100f
        else -> 0f
    }
    return value.coerceIn(0f, 1f)
}

/** Whether a layer's "show when" rule is true right now. */
fun widgyConditionMet(condition: WidgyCondition, telemetry: SystemTelemetry, media: MediaPlaybackState): Boolean = when (condition) {
    WidgyCondition.ALWAYS -> true
    WidgyCondition.CHARGING -> telemetry.isCharging
    WidgyCondition.NOT_CHARGING -> !telemetry.isCharging
    WidgyCondition.BATTERY_LOW -> telemetry.batteryPercent <= 20
    WidgyCondition.MUSIC_PLAYING -> media.isPlaying
    WidgyCondition.MUSIC_STOPPED -> !media.isPlaying
    WidgyCondition.DAYTIME -> telemetry.hours in 6..17
    WidgyCondition.NIGHT -> telemetry.hours !in 6..17
    WidgyCondition.WIFI_ON -> telemetry.wifiOn
    WidgyCondition.WIFI_OFF -> !telemetry.wifiOn
    WidgyCondition.HAS_EVENT -> telemetry.nextCalendarEvent.isNotBlank()
    WidgyCondition.WEATHER_READY -> telemetry.weatherLoaded
}
