package com.gemonville.app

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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlin.math.abs

class OverlayService : Service() {

    companion object {
        @Volatile var running = false
        private const val CHANNEL = "gbp_overlay"

        fun start(c: Context) {
            ContextCompat.startForegroundService(c, Intent(c, OverlayService::class.java))
        }

        fun stop(c: Context) {
            c.stopService(Intent(c, OverlayService::class.java))
        }
    }

    private lateinit var wm: WindowManager
    private lateinit var params: WindowManager.LayoutParams
    private var root: LinearLayout? = null
    private lateinit var full: LinearLayout
    private lateinit var bubble: TextView
    private lateinit var ramText: TextView
    private lateinit var infoText: TextView
    private var collapsed = false
    private var boosting = false
    private val handler = Handler(Looper.getMainLooper())

    private val tick = object : Runnable {
        override fun run() {
            update()
            handler.postDelayed(this, Prefs.interval(this@OverlayService))
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        startAsForeground()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        addOverlay()
        handler.post(tick)
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        root?.let { try { wm.removeView(it) } catch (e: Exception) { } }
        root = null
        super.onDestroy()
    }

    private fun startAsForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.notif_title), NotificationManager.IMPORTANCE_LOW)
        )
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_bolt)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun addOverlay() {
        val neon = 0xFF39FF14.toInt()
        val bg = GradientDrawable().apply {
            setColor(0xE6050805.toInt())
            cornerRadius = dp(14).toFloat()
            setStroke(dp(2), neon)
        }
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }

        full = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ramText = label("RAM", 13f, neon, true)
        infoText = label("", 11f, 0xFFCCCCCC.toInt())
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, 0)
        }
        val btnBoost = label("⚡ BOOST", 12f, 0xFF000000.toInt(), true).apply {
            setBackgroundColor(neon)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            isClickable = true
            setOnClickListener { doBoost(this) }
        }
        val btnHide = label("–", 16f, neon, true).apply {
            setPadding(dp(14), dp(2), dp(8), dp(2))
            isClickable = true
            setOnClickListener { setCollapsed(true) }
        }
        val btnClose = label("✕", 14f, 0xFFFF5555.toInt(), true).apply {
            setPadding(dp(8), dp(4), dp(4), dp(4))
            isClickable = true
            setOnClickListener { stopSelf() }
        }
        row.addView(btnBoost)
        row.addView(btnHide)
        row.addView(btnClose)
        full.addView(ramText)
        full.addView(infoText)
        full.addView(row)

        bubble = label("⚡", 20f, neon, true).apply { visibility = View.GONE }

        r.addView(full)
        r.addView(bubble)

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = dp(16)
            y = dp(120)
        }

        r.setOnTouchListener(object : View.OnTouchListener {
            var ix = 0
            var iy = 0
            var tx = 0f
            var ty = 0f
            var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        ix = params.x; iy = params.y
                        tx = e.rawX; ty = e.rawY
                        moved = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (e.rawX - tx).toInt()
                        val dy = (e.rawY - ty).toInt()
                        if (abs(dx) > 10 || abs(dy) > 10) moved = true
                        params.x = ix + dx
                        params.y = iy + dy
                        try { wm.updateViewLayout(r, params) } catch (ex: Exception) { }
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved && collapsed) setCollapsed(false)
                    }
                }
                return true
            }
        })

        root = r
        wm.addView(r, params)
    }

    private fun setCollapsed(c: Boolean) {
        collapsed = c
        full.visibility = if (c) View.GONE else View.VISIBLE
        bubble.visibility = if (c) View.VISIBLE else View.GONE
        root?.let { try { wm.updateViewLayout(it, params) } catch (e: Exception) { } }
    }

    private fun update() {
        val ram = SystemMonitor.ram(this)
        ramText.text = getString(
            R.string.overlay_ram_fmt, ram.usedPercent, SystemMonitor.fmt(ram.avail)
        )
        infoText.text = getString(R.string.overlay_hz_fmt, SystemMonitor.refreshRate(this))
    }

    private fun doBoost(btn: TextView) {
        if (boosting) return
        if (System.currentTimeMillis() >= Prefs.of(this).getLong("unlockUntil", 0L)) {
            Toast.makeText(this, R.string.overlay_need_ad, Toast.LENGTH_LONG).show()
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("boost", true)
            )
            return
        }
        boosting = true
        btn.alpha = 0.5f
        val app = applicationContext
        val protect = GameRepository(app).detect().map { it.pkg }.toSet()
        Thread {
            val rep = BoostEngine.run(app, protect)
            handler.post {
                boosting = false
                btn.alpha = 1f
                Toast.makeText(
                    app,
                    app.getString(R.string.overlay_boost_done_fmt, SystemMonitor.fmt(rep.freed)),
                    Toast.LENGTH_SHORT
                ).show()
                update()
            }
        }.start()
    }
}
