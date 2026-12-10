package com.omnihome.launcher.services

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Live aurora wave wallpaper service with time-of-day tone shifts and horizontal launcher parallax.
 */
class OmniLiveWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = OmniEngine()

    private inner class OmniEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val wavePath = Path()

        private var widthPx = 0
        private var heightPx = 0
        private var xOffset = 0.5f
        private var yOffset = 0.5f
        private var visible = false
        private var surfaceReady = false
        private val startNs = System.nanoTime()

        private val frameRunnable = object : Runnable {
            override fun run() {
                drawFrame()
                if (visible && surfaceReady) {
                    handler.postDelayed(this, 33L)
                }
            }
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            surfaceReady = true
            scheduleNext()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            widthPx = width
            heightPx = height
            scheduleNext()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            surfaceReady = false
            handler.removeCallbacks(frameRunnable)
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                scheduleNext()
            } else {
                handler.removeCallbacks(frameRunnable)
            }
        }

        override fun onOffsetsChanged(
            xOffset: Float,
            yOffset: Float,
            xOffsetStep: Float,
            yOffsetStep: Float,
            xPixelOffset: Int,
            yPixelOffset: Int
        ) {
            this.xOffset = xOffset
            this.yOffset = yOffset
            if (visible && surfaceReady) drawFrame()
        }

        override fun onDestroy() {
            handler.removeCallbacks(frameRunnable)
            super.onDestroy()
        }

        private fun scheduleNext() {
            handler.removeCallbacks(frameRunnable)
            if (visible && surfaceReady) {
                handler.post(frameRunnable)
            }
        }

        private fun drawFrame() {
            if (!surfaceReady || widthPx <= 0 || heightPx <= 0) return
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    render(canvas)
                }
            } finally {
                if (canvas != null) {
                    runCatching { holder.unlockCanvasAndPost(canvas) }
                }
            }
        }

        private fun render(canvas: Canvas) {
            val w = widthPx.toFloat()
            val h = heightPx.toFloat()
            val t = (System.nanoTime() - startNs) / 1_000_000_000f
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val daytime = hour in 7..17
            val sunset = hour in 18..20

            val topColor = when {
                daytime -> 0xFF0E2954.toInt()
                sunset -> 0xFF28163A.toInt()
                else -> 0xFF060916.toInt()
            }
            val midColor = when {
                daytime -> 0xFF1D4E89.toInt()
                sunset -> 0xFF5A2553.toInt()
                else -> 0xFF12183B.toInt()
            }
            val bottomColor = when {
                daytime -> 0xFF111D3B.toInt()
                sunset -> 0xFF141126.toInt()
                else -> 0xFF090D22.toInt()
            }

            bgPaint.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(topColor, midColor, bottomColor), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, bgPaint)

            val shiftX = (xOffset - 0.5f) * w * 0.22f
            val shiftY = (yOffset - 0.5f) * h * 0.08f

            // Subtle ambient glow shifted by home page parallax
            val glowColor = when {
                daytime -> Color.argb(90, 96, 185, 255)
                sunset -> Color.argb(105, 255, 130, 120)
                else -> Color.argb(85, 92, 118, 255)
            }
            val cx = w * 0.5f - shiftX + cos(t * 0.17f) * w * 0.14f
            val cy = h * 0.34f - shiftY + sin(t * 0.13f) * h * 0.06f
            glowPaint.shader = RadialGradient(cx, cy, w * 0.72f, glowColor, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, w * 0.72f, glowPaint)

            // Three drifting aurora wave layers
            drawWave(canvas, w, h, t, shiftX, 0.38f, h * 0.08f, 0.42f, if (daytime) 0x5538BDF8 else 0x664F46E5, if (sunset) 0x33F97316 else 0x3322D3EE)
            drawWave(canvas, w, h, t * 1.18f + 1.4f, shiftX * 1.35f, 0.52f, h * 0.07f, 0.62f, if (sunset) 0x55FB7185 else 0x5522D3EE, if (daytime) 0x3334D399 else 0x33A855F7)
            drawWave(canvas, w, h, t * 0.85f + 2.7f, shiftX * 1.7f, 0.68f, h * 0.06f, 0.88f, if (daytime) 0x4460A5FA else 0x4410B981, 0x22000000)

            // Crisp background star specks at night/dusk
            if (!daytime) {
                for (i in 0 until 26) {
                    val fx = ((i * 73 + 19) % 100) / 100f
                    val fy = ((i * 41 + 11) % 58) / 100f
                    val twinkle = (0.35f + 0.65f * (0.5f + 0.5f * sin(t * 0.9f + i * 1.3f))).coerceIn(0f, 1f)
                    starPaint.color = Color.argb((twinkle * 165).toInt(), 235, 244, 255)
                    val sx = (fx * w - shiftX * 0.35f + w) % w
                    val sy = fy * h
                    canvas.drawCircle(sx, sy, if (i % 4 == 0) 2.2f else 1.4f, starPaint)
                }
            }
        }

        private fun drawWave(
            canvas: Canvas,
            w: Float,
            h: Float,
            phase: Float,
            shiftX: Float,
            baseYFraction: Float,
            amplitude: Float,
            cycles: Float,
            colorTop: Int,
            colorBottom: Int
        ) {
            wavePath.reset()
            val baseY = h * baseYFraction
            wavePath.moveTo(0f, h)
            val steps = 20
            for (i in 0..steps) {
                val frac = i / steps.toFloat()
                val x = frac * w
                val angle = (frac * cycles * 2f * PI.toFloat()) + phase * 0.65f + (shiftX / w) * 2.2f
                val y = baseY + sin(angle) * amplitude + cos(angle * 0.55f - phase * 0.35f) * (amplitude * 0.45f)
                wavePath.lineTo(x, y)
            }
            wavePath.lineTo(w, h)
            wavePath.close()
            ribbonPaint.shader = LinearGradient(0f, baseY - amplitude, 0f, h, colorTop, colorBottom, Shader.TileMode.CLAMP)
            canvas.drawPath(wavePath, ribbonPaint)
        }
    }
}
