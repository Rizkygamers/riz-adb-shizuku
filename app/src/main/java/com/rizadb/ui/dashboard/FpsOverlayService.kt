package com.rizadb.ui.dashboard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.rizadb.ServiceLocator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** F12 — floating FPS overlay above games/apps (requires SYSTEM_ALERT_WINDOW). */
class FpsOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var view: TextView? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        scope.launch {
            val x = ServiceLocator.settings.overlayX.first()
            val y = ServiceLocator.settings.overlayY.first()
            showOverlay(x, y)
            startPolling()
            ServiceLocator.fpsOverlayRunning.value = true
        }
    }

    private fun startAsForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "FPS Overlay", NotificationManager.IMPORTANCE_LOW),
            )
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Riz ADB")
            .setContentText("Overlay FPS aktif")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun showOverlay(initialX: Int, initialY: Int) {
        windowManager = getSystemService(WindowManager::class.java)
        val textView = TextView(this).apply {
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 14f
            setPadding(36, 16, 36, 16)
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(0xD91E232D.toInt())
            }
            text = "FPS --"
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialX
            y = initialY
        }

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        textView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - downX).toInt()
                    params.y = startY + (event.rawY - downY).toInt()
                    runCatching { windowManager.updateViewLayout(textView, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    scope.launch { ServiceLocator.settings.setOverlayPosition(params.x, params.y) }
                    false
                }
                else -> false
            }
        }

        windowManager.addView(textView, params)
        view = textView
    }

    private fun startPolling() {
        val reader = ServiceLocator.fpsReader
        // Live settings: sliders on the Dashboard apply without restarting the overlay.
        scope.launch {
            ServiceLocator.settings.overlayAlpha.collect { alpha ->
                view?.alpha = alpha.coerceIn(0.2f, 1f)
            }
        }
        scope.launch {
            ServiceLocator.settings.overlayScale.collect { scale ->
                view?.textSize = 14f * scale.coerceIn(0.7f, 1.6f)
            }
        }
        job = scope.launch {
            while (isActive) {
                val sample = runCatching { reader.sample() }.getOrNull()
                view?.text = if (sample != null) {
                    "FPS %.0f · %.1f ms".format(sample.fps, sample.frameMs)
                } else {
                    "FPS --"
                }
                delay(1_000)
            }
        }
    }

    override fun onDestroy() {
        job?.cancel()
        scope.cancel()
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
        ServiceLocator.fpsOverlayRunning.value = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIF_ID = 42
        private const val CHANNEL_ID = "fps_overlay"

        fun start(context: Context) {
            val intent = Intent(context, FpsOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FpsOverlayService::class.java))
        }
    }
}
