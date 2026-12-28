package com.nexopulse.android.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.nexopulse.android.NexoPulseApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 悬浮微窗 HUD 前台服务：支持拖拽、哑光半透明质感，实时显示 CPU / RAM / 温度 / 网速
 */
class MiniHudService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var hudView: View? = null
    private var textView: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        startForeground(NOTIFICATION_ID, buildNotification())
        attachOverlay()
        startPolling()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOverlay() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val density = resources.displayMetrics.density
        val padH = (10 * density).toInt()
        val padV = (7 * density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padH, padV, padH, padV)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E0090D16"))
                cornerRadius = 12f * density
                setStroke((1 * density).toInt(), Color.parseColor("#3D94A3B8"))
            }
        }

        val tv = TextView(this).apply {
            text = "CPU --%  RAM --G\nTMP --℃  ↓ --"
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setLineSpacing(2f * density, 1f)
        }
        container.addView(tv)
        textView = tv
        hudView = container

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (14 * density).toInt()
            y = (96 * density).toInt()
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX - (event.rawX - touchX).toInt()
                    params.y = startY + (event.rawY - touchY).toInt()
                    runCatching { windowManager?.updateViewLayout(container, params) }
                    true
                }
                else -> false
            }
        }

        runCatching { windowManager?.addView(container, params) }
    }

    private fun startPolling() {
        val repo = (application as NexoPulseApp).telemetryRepository
        scope.launch {
            while (isActive) {
                val snap = repo.sampleOnce()
                val ramGb = snap.memory.usedBytes / (1024.0 * 1024.0 * 1024.0)
                val downKb = snap.network.downBytesPerSec / 1024.0
                val downStr = if (downKb >= 1024) {
                    String.format(Locale.US, "%.1fM", downKb / 1024.0)
                } else {
                    String.format(Locale.US, "%.0fK", downKb)
                }
                textView?.text = String.format(
                    Locale.US,
                    "CPU %2.0f%%  RAM %.1fG\nTMP %.1f℃  ↓ %s",
                    snap.cpu.totalUsagePercent,
                    ramGb,
                    snap.battery.temperatureC,
                    downStr
                )
                delay(1500)
            }
        }
    }

    private fun buildNotification(): Notification {
        val channelId = "nexopulse_hud"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(channelId, "NexoPulse 悬浮微窗", NotificationManager.IMPORTANCE_LOW)
            )
        }
        return Notification.Builder(this, channelId)
            .setContentTitle("NexoPulse 悬浮微窗运行中")
            .setContentText("点击返回应用关闭或调整悬浮微窗")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        hudView?.let { runCatching { windowManager?.removeView(it) } }
        hudView = null
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 2001

        fun start(context: Context) {
            val intent = Intent(context, MiniHudService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MiniHudService::class.java))
        }
    }
}
