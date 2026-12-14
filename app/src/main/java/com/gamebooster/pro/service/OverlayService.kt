package com.gamebooster.pro.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.gamebooster.pro.MainActivity
import com.gamebooster.pro.R
import com.gamebooster.pro.core.FpsMonitor
import com.gamebooster.pro.core.Prefs
import com.gamebooster.pro.core.SystemMonitor

/** Draggable floating monitor (RAM / CPU / temperature / screen FPS) shown over other apps. */
class OverlayService : Service() {

    companion object {
        const val ACTION_STOP = "com.gamebooster.pro.action.STOP_OVERLAY"
        private const val CHANNEL_ID = "gbp_overlay"
        private const val NOTIF_ID = 1001

        @Volatile
        var running = false
            private set

        fun start(ctx: Context) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, OverlayService::class.java))
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, OverlayService::class.java))
        }
    }

    private lateinit var wm: WindowManager
    private lateinit var monitor: SystemMonitor
    private lateinit var params: WindowManager.LayoutParams
    private var overlayView: View? = null
    private var fps: FpsMonitor? = null
    private var fpsValue = 0
    private var interval = 1500L
    private val handler = Handler(Looper.getMainLooper())
    private val updater = object : Runnable {
        override fun run() {
            update()
            handler.postDelayed(this, interval)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        monitor = SystemMonitor(this)
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this, NOTIF_ID, buildNotification(),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        )
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (overlayView == null) addOverlay()
        running = true
        return START_NOT_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    @Suppress("DEPRECATION")
    private fun addOverlay() {
        val view = LayoutInflater.from(this).inflate(R.layout.overlay_monitor, null)
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE
        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 160
        }
        view.setOnTouchListener(object : View.OnTouchListener {
            var startX = 0
            var startY = 0
            var touchX = 0f
            var touchY = 0f
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x; startY = params.y
                        touchX = e.rawX; touchY = e.rawY
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = startX + (e.rawX - touchX).toInt()
                        params.y = startY + (e.rawY - touchY).toInt()
                        wm.updateViewLayout(v, params)
                    }
                }
                return true
            }
        })
        wm.addView(view, params)
        overlayView = view
        interval = Prefs.getMode(this).overlayIntervalMs
        fps = FpsMonitor(wm.defaultDisplay.refreshRate) { f, _ -> fpsValue = f }.also { it.start() }
        handler.post(updater)
    }

    private fun update() {
        val v = overlayView ?: return
        val ram = monitor.ram()
        val cpu = monitor.cpuPercent()?.let { "$it%" } ?: getString(R.string.na)
        val t = monitor.batteryTempC()?.let { getString(R.string.temp_value, it) } ?: getString(R.string.na)
        v.findViewById<TextView>(R.id.ovRam).text = getString(R.string.ov_ram, ram.usedPercent)
        v.findViewById<TextView>(R.id.ovCpu).text = getString(R.string.ov_cpu, cpu)
        v.findViewById<TextView>(R.id.ovTemp).text = getString(R.string.ov_temp, t)
        v.findViewById<TextView>(R.id.ovFps).text = getString(R.string.ov_fps, fpsValue)
    }

    private fun buildNotification(): Notification {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL_ID, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bolt)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(open)
            .addAction(0, getString(R.string.notif_stop), stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    override fun onDestroy() {
        handler.removeCallbacks(updater)
        fps?.stop()
        overlayView?.let {
            try {
                wm.removeView(it)
            } catch (e: Exception) {
                // already removed
            }
        }
        overlayView = null
        running = false
        super.onDestroy()
    }
}
