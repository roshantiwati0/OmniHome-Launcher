package com.omnihome.launcher.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.omnihome.launcher.data.model.GestureAction
import com.omnihome.launcher.data.model.MediaPlaybackState
import com.omnihome.launcher.data.model.SystemTelemetry
import com.omnihome.launcher.data.model.WidgyLayer
import com.omnihome.launcher.data.model.WidgyLayerType
import com.omnihome.launcher.data.model.WidgyTextAlign
import com.omnihome.launcher.ui.widgets.WidgyWidgetCanvas
import com.omnihome.launcher.ui.widgets.widgyDisplayText
import com.omnihome.launcher.ui.widgets.widgyTextStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Where a layer sits on the canvas, in pixels of the widget. [pivot] is the point it turns around. */
private data class LayerBox(val cx: Float, val cy: Float, val w: Float, val h: Float, val rotation: Float, val pivot: Offset) {
    val centre: Offset get() = Offset(cx, cy)
    fun resizeHandle(): Offset = centre + turn(Offset(w / 2f, h / 2f), rotation)
    fun rotateHandle(gap: Float): Offset = centre + turn(Offset(0f, -h / 2f - gap), rotation)
}

private fun turn(v: Offset, degrees: Float): Offset {
    val a = degrees * PI.toFloat() / 180f
    val c = cos(a)
    val s = sin(a)
    return Offset(v.x * c - v.y * s, v.x * s + v.y * c)
}

private const val MODE_NONE = 0
private const val MODE_MOVE = 1
private const val MODE_RESIZE = 2
private const val MODE_ROTATE = 3

/**
 * The live preview you edit on: tap a layer to select it, drag it to move it,
 * drag the round corner handle to resize, drag the top handle to turn.
 * While moving, edges and centres snap to the widget and to other layers and a guide line shows.
 */
@Composable
fun StudioCanvas(
    state: WidgyEditorState,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    widthFraction: Float,
    height: Dp,
    onLayerTapped: () -> Unit
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    var widgetRect by remember { mutableStateOf(Rect.Zero) }
    var guides by remember { mutableStateOf<List<Pair<Boolean, Float>>>(emptyList()) }
    val layers = state.layers

    val boxes: Map<String, LayerBox> = remember(layers, telemetry, media, widgetRect, density) {
        val fullW = widgetRect.width
        val fullH = widgetRect.height
        if (fullW <= 0f || fullH <= 0f) emptyMap()
        else layers.associate { layer ->
            val anchor = Offset(layer.xFraction * fullW, layer.yFraction * fullH)
            if (layer.type == WidgyLayerType.TEXT) {
                val lines = layer.maxLines.coerceIn(1, 8)
                val measured = runCatching {
                    measurer.measure(
                        text = widgyDisplayText(layer, telemetry, media),
                        style = widgyTextStyle(layer, density.density),
                        softWrap = lines > 1,
                        maxLines = lines,
                        constraints = if (lines > 1) Constraints(maxWidth = fullW.toInt().coerceAtLeast(1)) else Constraints()
                    ).size
                }.getOrNull()
                val tw = (measured?.width ?: 0).toFloat().coerceAtLeast(20f * density.density)
                val th = (measured?.height ?: 0).toFloat().coerceAtLeast(14f * density.density)
                val shift = when (layer.textAlign) {
                    WidgyTextAlign.LEFT -> Offset(tw / 2f, 0f)
                    WidgyTextAlign.RIGHT -> Offset(-tw / 2f, 0f)
                    WidgyTextAlign.CENTER -> Offset.Zero
                }
                val c = anchor + turn(shift, layer.rotation)
                layer.id to LayerBox(c.x, c.y, tw, th, layer.rotation, anchor)
            } else {
                val bw = (layer.widthFraction * fullW).coerceAtLeast(2f * density.density)
                val bh = (layer.heightFraction * fullH).coerceAtLeast(1f * density.density)
                layer.id to LayerBox(anchor.x, anchor.y, bw, bh, layer.rotation, anchor)
            }
        }
    }
    val latestBoxes by rememberUpdatedState(boxes)
    val latestRect by rememberUpdatedState(widgetRect)
    val latestTapped by rememberUpdatedState(onLayerTapped)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                if (state.editDark) Brush.linearGradient(listOf(Color(0xFF0B1020), Color(0xFF1E1B4B), Color(0xFF111827)))
                else Brush.linearGradient(listOf(Color(0xFF312E81), Color(0xFF0E7490), Color(0xFF9D174D)))
            )
    ) {
        Box(
            Modifier
                .padding(horizontal = 26.dp, vertical = 34.dp)
                .fillMaxWidth(widthFraction)
                .height(height)
                .onGloballyPositioned { widgetRect = it.boundsInParent() }
        ) {
            WidgyWidgetCanvas(
                config = state.draft.copy(tapAction = GestureAction.NONE),
                telemetry = telemetry,
                media = media,
                onTapAction = { _, _ -> },
                modifier = Modifier.fillMaxSize(),
                selectedLayerId = state.selectedId,
                forceDark = state.editDark,
                interactive = false
            )
        }

        // one layer over everything: it takes the touches and draws the handles and guides
        Canvas(
            Modifier
                .matchParentSize()
                .pointerInput(state) {
                    fun hit(pos: Offset): WidgyLayer? {
                        val slop = 8.dp.toPx()
                        val minHalf = 14.dp.toPx()
                        return state.layers.asReversed().firstOrNull { layer ->
                            val b = latestBoxes[layer.id]
                            if (b == null || !layer.visible || layer.locked) false
                            else {
                                val p = turn(pos - b.centre, -b.rotation)
                                abs(p.x) <= maxOf(b.w / 2f, minHalf) + slop && abs(p.y) <= maxOf(b.h / 2f, minHalf) + slop
                            }
                        }
                    }
                    detectTapGestures { raw ->
                        val found = hit(raw - latestRect.topLeft)
                        if (state.multiMode) {
                            if (found != null) {
                                state.multi = if (found.id in state.multi) state.multi - found.id else state.multi + found.id
                            }
                        } else {
                            state.selectedId = found?.id
                            if (found != null) latestTapped()
                        }
                    }
                }
                .pointerInput(state) {
                    var mode = MODE_NONE
                    var key = ""
                    var startLayers: Map<String, WidgyLayer> = emptyMap()
                    var primary: WidgyLayer? = null
                    var startBox: LayerBox? = null
                    var startPos = Offset.Zero
                    var total = Offset.Zero

                    fun hit(pos: Offset): WidgyLayer? {
                        val slop = 8.dp.toPx()
                        val minHalf = 14.dp.toPx()
                        return state.layers.asReversed().firstOrNull { layer ->
                            val b = latestBoxes[layer.id]
                            if (b == null || !layer.visible || layer.locked) false
                            else {
                                val p = turn(pos - b.centre, -b.rotation)
                                abs(p.x) <= maxOf(b.w / 2f, minHalf) + slop && abs(p.y) <= maxOf(b.h / 2f, minHalf) + slop
                            }
                        }
                    }

                    detectDragGestures(
                        onDragStart = { raw ->
                            val pos = raw - latestRect.topLeft
                            total = Offset.Zero
                            startPos = pos
                            val sel = state.selected
                            val selBox = if (sel != null) latestBoxes[sel.id] else null
                            val reach = 24.dp.toPx()
                            val handleMode = when {
                                sel == null || selBox == null || sel.locked || state.multiMode -> MODE_NONE
                                (pos - selBox.resizeHandle()).getDistance() <= reach -> MODE_RESIZE
                                (pos - selBox.rotateHandle(22.dp.toPx())).getDistance() <= reach -> MODE_ROTATE
                                else -> MODE_NONE
                            }
                            val target: WidgyLayer? = if (handleMode != MODE_NONE) sel else hit(pos)
                            if (target == null) {
                                mode = MODE_NONE
                                primary = null
                                startBox = null
                            } else {
                                val newMode = if (handleMode != MODE_NONE) handleMode else MODE_MOVE
                                mode = newMode
                                primary = target
                                startBox = latestBoxes[target.id]
                                key = state.newGestureKey()
                                if (!state.multiMode) state.selectedId = target.id
                                val group = target.groupId
                                val picked = state.multi
                                val pickedMove = state.multiMode && target.id in picked
                                startLayers = state.layers.filter { other ->
                                    other.id == target.id || (newMode == MODE_MOVE && !other.locked &&
                                        ((group != null && other.groupId == group) || (pickedMove && other.id in picked)))
                                }.associateBy { it.id }
                            }
                        },
                        onDragEnd = {
                            mode = MODE_NONE
                            guides = emptyList()
                        },
                        onDragCancel = {
                            mode = MODE_NONE
                            guides = emptyList()
                        },
                        onDrag = { change, delta ->
                            change.consume()
                            total += delta
                            val pos = change.position - latestRect.topLeft
                            val p = primary
                            val b = startBox
                            val fullW = latestRect.width
                            val fullH = latestRect.height
                            if (p != null && b != null && fullW > 0f && fullH > 0f) {
                                when (mode) {
                                    MODE_MOVE -> {
                                        var dx = total.x
                                        var dy = total.y
                                        val lines = ArrayList<Pair<Boolean, Float>>()
                                        if (state.snap) {
                                            val limit = 6.dp.toPx()
                                            val xs = arrayListOf(0f, fullW / 2f, fullW)
                                            val ys = arrayListOf(0f, fullH / 2f, fullH)
                                            state.layers.forEach { other ->
                                                val ob = latestBoxes[other.id]
                                                if (ob != null && other.visible && !startLayers.containsKey(other.id)) {
                                                    xs.add(ob.cx); xs.add(ob.cx - ob.w / 2f); xs.add(ob.cx + ob.w / 2f)
                                                    ys.add(ob.cy); ys.add(ob.cy - ob.h / 2f); ys.add(ob.cy + ob.h / 2f)
                                                }
                                            }
                                            val cx = b.cx + dx
                                            var bestX = limit
                                            var shiftX = 0f
                                            var lineX = Float.NaN
                                            for (feature in floatArrayOf(cx, cx - b.w / 2f, cx + b.w / 2f)) {
                                                for (t in xs) {
                                                    val d = t - feature
                                                    if (abs(d) < bestX) {
                                                        bestX = abs(d); shiftX = d; lineX = t
                                                    }
                                                }
                                            }
                                            if (!lineX.isNaN()) {
                                                dx += shiftX
                                                lines.add(true to lineX)
                                            }
                                            val cy = b.cy + dy
                                            var bestY = limit
                                            var shiftY = 0f
                                            var lineY = Float.NaN
                                            for (feature in floatArrayOf(cy, cy - b.h / 2f, cy + b.h / 2f)) {
                                                for (t in ys) {
                                                    val d = t - feature
                                                    if (abs(d) < bestY) {
                                                        bestY = abs(d); shiftY = d; lineY = t
                                                    }
                                                }
                                            }
                                            if (!lineY.isNaN()) {
                                                dy += shiftY
                                                lines.add(false to lineY)
                                            }
                                        }
                                        guides = lines
                                        val starts = startLayers
                                        state.editLayers(starts.keys, key) { l ->
                                            val s = starts[l.id] ?: l
                                            l.copy(
                                                xFraction = (s.xFraction + dx / fullW).coerceIn(0f, 1f),
                                                yFraction = (s.yFraction + dy / fullH).coerceIn(0f, 1f)
                                            )
                                        }
                                    }

                                    MODE_RESIZE -> {
                                        if (p.type == WidgyLayerType.TEXT) {
                                            val d0 = (startPos - b.centre).getDistance().coerceAtLeast(8f)
                                            val d1 = (pos - b.centre).getDistance()
                                            state.editLayer(p.id, key) { it.copy(fontSizeSp = (p.fontSizeSp * d1 / d0).coerceIn(6f, 160f)) }
                                        } else {
                                            val from = turn(startPos - b.centre, -b.rotation)
                                            val now = turn(pos - b.centre, -b.rotation)
                                            val least = 4.dp.toPx()
                                            val newW = (b.w + 2f * (now.x - from.x)).coerceAtLeast(least)
                                            val newH = (b.h + 2f * (now.y - from.y)).coerceAtLeast(1.dp.toPx())
                                            state.editLayer(p.id, key) {
                                                it.copy(
                                                    widthFraction = (newW / fullW).coerceIn(0.005f, 1f),
                                                    heightFraction = (newH / fullH).coerceIn(0.005f, 1f)
                                                )
                                            }
                                        }
                                    }

                                    MODE_ROTATE -> {
                                        val a0 = atan2(startPos.y - b.pivot.y, startPos.x - b.pivot.x)
                                        val a1 = atan2(pos.y - b.pivot.y, pos.x - b.pivot.x)
                                        var angle = p.rotation + (a1 - a0) * 180f / PI.toFloat()
                                        while (angle > 180f) angle -= 360f
                                        while (angle < -180f) angle += 360f
                                        if (state.snap) {
                                            val near = (angle / 45f).roundToInt() * 45f
                                            if (abs(near - angle) < 4f) angle = near
                                        }
                                        state.editLayer(p.id, key) { it.copy(rotation = angle) }
                                    }
                                }
                            }
                        }
                    )
                }
        ) {
            translate(widgetRect.left, widgetRect.top) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                layers.forEach { layer ->
                    val b = boxes[layer.id]
                    if (b != null && layer.visible && layer.type == WidgyLayerType.TAP_AREA) {
                        outline(b, Color(0xB3FFFFFF), Stroke(1.dp.toPx(), pathEffect = dash))
                    }
                }
                if (state.multiMode) {
                    layers.forEach { layer ->
                        val b = boxes[layer.id]
                        if (b != null && layer.id in state.multi) outline(b, Color(0xFF0A84FF), Stroke(1.5.dp.toPx()))
                    }
                }
                guides.forEach { (vertical, at) ->
                    if (vertical) drawLine(Color(0xFFFF2D55), Offset(at, -12.dp.toPx()), Offset(at, widgetRect.height + 12.dp.toPx()), 1.dp.toPx())
                    else drawLine(Color(0xFFFF2D55), Offset(-12.dp.toPx(), at), Offset(widgetRect.width + 12.dp.toPx(), at), 1.dp.toPx())
                }
                val sel = state.selected
                val sb = if (sel != null) boxes[sel.id] else null
                if (sel != null && sb != null && !state.multiMode) {
                    val group = sel.groupId
                    if (group != null) {
                        layers.forEach { other ->
                            val ob = boxes[other.id]
                            if (ob != null && other.id != sel.id && other.groupId == group) {
                                outline(ob, Color(0x99FFD60A), Stroke(1.dp.toPx(), pathEffect = dash))
                            }
                        }
                    }
                    outline(sb, if (sel.locked) Color(0xFF94A3B8) else Color(0xFFFFD60A), Stroke(1.5.dp.toPx()))
                    if (!sel.locked) {
                        val top = sb.centre + turn(Offset(0f, -sb.h / 2f), sb.rotation)
                        val knob = sb.rotateHandle(22.dp.toPx())
                        drawLine(Color(0xFFFFD60A), top, knob, 1.dp.toPx())
                        drawCircle(Color.White, 7.dp.toPx(), knob)
                        drawCircle(Color(0xFF0A84FF), 7.dp.toPx(), knob, style = Stroke(2.dp.toPx()))
                        val corner = sb.resizeHandle()
                        drawCircle(Color(0xFF0A84FF), 8.dp.toPx(), corner)
                        drawCircle(Color.White, 8.dp.toPx(), corner, style = Stroke(2.dp.toPx()))
                    }
                }
            }
        }
    }
}

private fun DrawScope.outline(b: LayerBox, color: Color, stroke: Stroke) {
    rotate(b.rotation, b.centre) {
        drawRect(color, Offset(b.cx - b.w / 2f, b.cy - b.h / 2f), Size(b.w, b.h), style = stroke)
    }
}
