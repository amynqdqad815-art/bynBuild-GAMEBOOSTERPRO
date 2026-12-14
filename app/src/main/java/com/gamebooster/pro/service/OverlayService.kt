package com.gamebooster.pro.service

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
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
import android.os.SystemClock
import android.provider.Settings
import android.text.format.Formatter
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.gamebooster.pro.MainActivity
import com.gamebooster.pro.R
import com.gamebooster.pro.core.AppRepository
import com.gamebooster.pro.core.Booster
import com.gamebooster.pro.core.FpsMonitor
import com.gamebooster.pro.core.ForegroundDetector
import com.gamebooster.pro.core.Prefs
import com.gamebooster.pro.core.SystemMonitor
import com.gamebooster.pro.core.UsageAccess
import com.gamebooster.pro.core.ltr
import com.gamebooster.pro.ui.BoostSplashView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.min

/**
 * Game assistant. Runs as a foreground service and watches which app is in front (needs Usage access).
 * When a game opens, a small monitor appears, shows its stats for a few seconds, then tucks itself
 * into a thin tab on the screen edge. Tap the tab to expand it again; drag it to move or switch sides.
 * It disappears when you leave the game. Without Usage access it stays as an edge tab.
 */
class OverlayService : Service() {

    companion object {
        const val ACTION_STOP = "com.gamebooster.pro.action.STOP_OVERLAY"
        private const val CHANNEL_ID = "gbp_overlay"
        private const val NOTIF_ID = 1001
        private const val COLLAPSE_MS = 5000L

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

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var wm: WindowManager
    private lateinit var monitor: SystemMonitor
    private lateinit var booster: Booster
    private lateinit var params: WindowManager.LayoutParams
    private var detector: ForegroundDetector? = null
    private var root: LinearLayout? = null
    private var handle: View? = null
    private var panel: View? = null
    private var fps: FpsMonitor? = null
    private var fpsValue = 0
    private var gamePkgs: Set<String> = emptySet()
    private var gamesLoadedAt = 0L
    private var currentGame: String? = null
    private var misses = 0
    private var lastStats = 0L
    private var expanded = false
    private var right = false
    private var splash: BoostSplashView? = null
    private var splashAnim: ValueAnimator? = null

    private val tick = object : Runnable {
        override fun run() {
            try {
                watch()
            } catch (e: Exception) {
                // keep the assistant alive whatever happens in one cycle
            }
            handler.postDelayed(this, 1500)
        }
    }
    private val autoCollapse = Runnable { collapse() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        monitor = SystemMonitor(this)
        booster = Booster(this)
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Prefs.setAssistant(this, false)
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
        running = true
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_NOT_STICKY
    }

    // ---- watching the foreground app -------------------------------------------------------

    private fun watch() {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (!UsageAccess.granted(this)) {
            if (root == null) showOverlay() // fallback: no auto-detection, keep the edge tab
        } else {
            if (now - gamesLoadedAt > 60_000L) reloadGames(now)
            val d = detector ?: ForegroundDetector(this).also { detector = it }
            val fg = d.current()
            if (fg != null && fg in gamePkgs) {
                misses = 0
                currentGame = fg
                if (root == null) {
                    showOverlay()
                    showSplash(fg)
                }
            } else if (root != null) {
                misses++
                if (misses >= 2) hideOverlay() // debounce short system dialogs
            }
        }
        if (root != null && now - lastStats >= Prefs.getMode(this).overlayIntervalMs) {
            lastStats = now
            updateStats()
        }
    }

    private fun reloadGames(now: Long) {
        gamesLoadedAt = now
        scope.launch {
            gamePkgs = withContext(Dispatchers.Default) {
                AppRepository(this@OverlayService).gamePackages(Prefs.manualGames(this@OverlayService))
            }
        }
    }

    // ---- overlay window ------------------------------------------------------------------

    @SuppressLint("ClickableViewAccessibility")
    @Suppress("DEPRECATION")
    private fun showOverlay() {
        val v = LayoutInflater.from(this).inflate(R.layout.overlay_monitor, null) as LinearLayout
        root = v
        handle = v.findViewById(R.id.ovHandle)
        panel = v.findViewById(R.id.ovPanel)
        right = Prefs.overlayRight(this)
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE
        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or (if (right) Gravity.END else Gravity.START)
        params.x = 0
        params.y = Prefs.overlayY(this)
        arrange()
        handle?.setOnTouchListener(DragListener())
        v.findViewById<View>(R.id.ovBoost).setOnClickListener { runBoost() }
        wm.addView(v, params)
        fps = FpsMonitor(wm.defaultDisplay.refreshRate) { f, _ -> fpsValue = f }.also { it.start() }
        expand() // brief reveal, then it tucks itself away
        scheduleCollapse()
    }

    private fun hideOverlay() {
        handler.removeCallbacks(autoCollapse)
        fps?.stop()
        fps = null
        root?.let {
            try {
                wm.removeView(it)
            } catch (e: Exception) {
                // already gone
            }
        }
        root = null
        handle = null
        panel = null
        expanded = false
        currentGame = null
        misses = 0
    }

    /** Puts the handle on the screen edge and the panel on the inner side. */
    private fun arrange() {
        val r = root ?: return
        val h = handle ?: return
        val p = panel ?: return
        r.removeAllViews()
        if (right) {
            h.setBackgroundResource(R.drawable.bg_handle_right)
            r.addView(p)
            r.addView(h)
        } else {
            h.setBackgroundResource(R.drawable.bg_handle_left)
            r.addView(h)
            r.addView(p)
        }
    }

    private fun expand() {
        expanded = true
        panel?.visibility = View.VISIBLE
        handle?.alpha = 1f
        updateStats()
    }

    private fun collapse() {
        expanded = false
        panel?.visibility = View.GONE
        handle?.alpha = 0.55f
        root?.findViewById<View>(R.id.ovStatus)?.visibility = View.GONE
        handler.removeCallbacks(autoCollapse)
    }

    private fun toggle() {
        if (expanded) {
            collapse()
        } else {
            expand()
            scheduleCollapse()
        }
    }

    private fun scheduleCollapse() {
        handler.removeCallbacks(autoCollapse)
        if (expanded) handler.postDelayed(autoCollapse, COLLAPSE_MS)
    }

    private fun snapToEdge(r: View) {
        val w = resources.displayMetrics.widthPixels
        right = params.x + r.width / 2 > w / 2
        params.gravity = Gravity.TOP or (if (right) Gravity.END else Gravity.START)
        params.x = 0
        Prefs.setOverlayRight(this, right)
        Prefs.setOverlayY(this, params.y)
        arrange()
        wm.updateViewLayout(r, params)
        scheduleCollapse()
    }

    private inner class DragListener : View.OnTouchListener {
        private var sx = 0
        private var sy = 0
        private var tx = 0f
        private var ty = 0f
        private var dragging = false

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            val r = root ?: return false
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val loc = IntArray(2)
                    r.getLocationOnScreen(loc)
                    sx = loc[0]
                    sy = loc[1]
                    tx = e.rawX
                    ty = e.rawY
                    dragging = false
                    handler.removeCallbacks(autoCollapse)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - tx
                    val dy = e.rawY - ty
                    if (!dragging && hypot(dx, dy) > 12 * resources.displayMetrics.density) {
                        dragging = true
                        params.gravity = Gravity.TOP or Gravity.START
                    }
                    if (dragging) {
                        val maxY = (resources.displayMetrics.heightPixels - r.height).coerceAtLeast(0)
                        params.x = (sx + dx).toInt()
                        params.y = (sy + dy).toInt().coerceIn(0, maxY)
                        wm.updateViewLayout(r, params)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) snapToEdge(r) else toggle()
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (dragging) snapToEdge(r) else scheduleCollapse()
                }
            }
            return true
        }
    }

    // ---- boost circle shown over the game when it opens ------------------------------------

    /**
     * Big glowing circle in the middle of the game screen (touches pass through to the game).
     * A real boost runs while the counter climbs; once both finish, the circle shrinks and fades away.
     */
    @Suppress("DEPRECATION")
    private fun showSplash(pkg: String?) {
        if (!Prefs.splash(this) || splash != null) return
        val size = (320 * resources.displayMetrics.density).toInt()
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE
        val lp = WindowManager.LayoutParams(
            size, size, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.CENTER
        val v = BoostSplashView(this)
        v.title = getString(R.string.splash_title)
        v.alpha = 0f
        v.scaleX = 0.6f
        v.scaleY = 0.6f
        try {
            wm.addView(v, lp)
        } catch (e: Exception) {
            return
        }
        splash = v
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(350).start()

        var animEnded = false
        var boostDone = false
        fun maybeFinish() {
            if (animEnded && boostDone && splash === v) {
                v.progress = 1f
                handler.postDelayed({ if (splash === v) exitSplash(v) }, 500)
            }
        }
        val anim = ValueAnimator.ofFloat(0f, 1f)
        anim.duration = 3200
        anim.addUpdateListener {
            val f = it.animatedValue as Float
            v.progress = if (boostDone) f else min(f, 0.95f)
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                animEnded = true
                maybeFinish()
            }
        })
        splashAnim = anim
        anim.start()
        scope.launch {
            booster.boost(Prefs.getMode(this@OverlayService), pkg)
            boostDone = true
            maybeFinish()
        }
    }

    private fun exitSplash(v: View) {
        v.animate()
            .alpha(0f).scaleX(0.15f).scaleY(0.15f)
            .setDuration(700)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction { removeSplash() }
            .start()
    }

    private fun removeSplash() {
        splashAnim?.cancel()
        splashAnim = null
        splash?.let {
            it.animate().cancel()
            try {
                wm.removeView(it)
            } catch (e: Exception) {
                // already removed
            }
        }
        splash = null
    }

    // ---- content -------------------------------------------------------------------------

    private fun sev(p: Int?): Int = ContextCompat.getColor(
        this,
        when {
            p == null -> R.color.text_secondary
            p < 60 -> R.color.neon
            p < 85 -> R.color.warn
            else -> R.color.danger
        }
    )

    private fun updateStats() {
        val r = root ?: return
        val ram = monitor.ram()
        r.findViewById<TextView>(R.id.ovHandleText).apply {
            text = "${ram.usedPercent}"
            setTextColor(sev(ram.usedPercent))
        }
        if (!expanded) return
        val cpu = monitor.cpuPercent()
        val t = monitor.batteryTempC()
        val na = getString(R.string.na)
        r.findViewById<TextView>(R.id.ovRam).apply {
            text = getString(R.string.ov_ram, ram.usedPercent)
            setTextColor(sev(ram.usedPercent))
        }
        r.findViewById<TextView>(R.id.ovCpu).apply {
            text = getString(R.string.ov_cpu, ltr(cpu?.let { "$it%" } ?: na))
            setTextColor(sev(cpu))
        }
        r.findViewById<TextView>(R.id.ovTemp).apply {
            text = getString(R.string.ov_temp, ltr(t?.let { getString(R.string.temp_value, it) } ?: na))
            setTextColor(
                ContextCompat.getColor(
                    this@OverlayService,
                    when {
                        t == null -> R.color.text_secondary
                        t < 42f -> R.color.neon
                        t < 46f -> R.color.warn
                        else -> R.color.danger
                    }
                )
            )
        }
        r.findViewById<TextView>(R.id.ovFps).text = getString(R.string.ov_fps, fpsValue)
    }

    private fun runBoost() {
        scheduleCollapse()
        val status = root?.findViewById<TextView>(R.id.ovStatus) ?: return
        status.visibility = View.VISIBLE
        status.text = getString(R.string.boosting)
        scope.launch {
            val res = booster.boost(Prefs.getMode(this@OverlayService), currentGame)
            status.text = getString(
                R.string.ov_boost_done,
                Formatter.formatShortFileSize(this@OverlayService, res.freedBytes)
            )
            updateStats()
            scheduleCollapse()
        }
    }

    // ---- notification / lifecycle --------------------------------------------------------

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
        handler.removeCallbacks(tick)
        removeSplash()
        hideOverlay()
        scope.cancel()
        running = false
        super.onDestroy()
    }
}
