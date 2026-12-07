package com.omnihome.launcher.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import com.omnihome.launcher.MainActivity
import com.omnihome.launcher.R
import kotlin.math.abs

/**
 * Optional system-wide overlay service so Dynamic Island & AssistiveTouch orb
 * remain accessible even when inside other apps.
 */
class OmniOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var orbView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        if (Settings.canDrawOverlays(this)) {
            attachAssistiveOrb()
        }
    }

    private fun startForegroundNotification() {
        val channelId = "omnihome_overlay"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(channelId, "OmniHome Overlays", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val notif: Notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("OmniHome Overlay Active")
            .setContentText("Dynamic Island & AssistiveTouch ready")
            .setOngoing(true)
            .build()
        startForeground(101, notif)
    }

    private fun attachAssistiveOrb() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val sizePx = (52 * resources.displayMetrics.density).toInt()
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (resources.displayMetrics.widthPixels - sizePx - 24)
            y = (resources.displayMetrics.heightPixels / 2)
        }

        val orb = FrameLayout(this).apply {
            setBackgroundResource(R.drawable.assistive_orb_bg)
            var initialX = 0
            var initialY = 0
            var touchX = 0f
            var touchY = 0f
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX + (event.rawX - touchX).toInt()
                        params.y = initialY + (event.rawY - touchY).toInt()
                        windowManager?.updateViewLayout(this, params)
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (abs(event.rawX - touchX) < 12 && abs(event.rawY - touchY) < 12) {
                            // Open OmniHome quick overlay / Control Center
                            val launch = Intent(this@OmniOverlayService, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                putExtra("open_control_center", true)
                            }
                            startActivity(launch)
                        }
                        true
                    }
                    else -> false
                }
            }
        }
        orbView = orb
        runCatching { windowManager?.addView(orb, params) }
    }

    override fun onDestroy() {
        super.onDestroy()
        orbView?.let { runCatching { windowManager?.removeView(it) } }
        orbView = null
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, OmniOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OmniOverlayService::class.java))
        }
    }
}
