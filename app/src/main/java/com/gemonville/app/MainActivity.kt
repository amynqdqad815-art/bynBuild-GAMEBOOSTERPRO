package com.gemonville.app

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private val fpsHistory = ArrayList<Float>()
    private val fps = FpsMeter()
    private var boosting = false
    private var pinging = false
    private var lastPing = 0L
    private var pulse: ObjectAnimator? = null

    private val boostButton by lazy { findViewById<FrameLayout>(R.id.boostButton) }
    private val boostText by lazy { findViewById<TextView>(R.id.boostText) }
    private val statusText by lazy { findViewById<TextView>(R.id.statusText) }
    private val pingValue by lazy { findViewById<TextView>(R.id.pingValue) }
    private val pingBar by lazy { findViewById<ProgressBar>(R.id.pingBar) }
    private val pingStatus by lazy { findViewById<TextView>(R.id.pingStatus) }
    private val fpsValue by lazy { findViewById<TextView>(R.id.fpsValue) }
    private val fpsStatus by lazy { findViewById<TextView>(R.id.fpsStatus) }
    private val graph by lazy { findViewById<GraphView>(R.id.graph) }
    private val gaugeRam by lazy { findViewById<ArcGaugeView>(R.id.gaugeRam) }
    private val ramGb by lazy { findViewById<TextView>(R.id.ramGb) }
    private val cpuValue by lazy { findViewById<TextView>(R.id.cpuValue) }
    private val cpuSub by lazy { findViewById<TextView>(R.id.cpuSub) }
    private val batValue by lazy { findViewById<TextView>(R.id.batValue) }
    private val batSub by lazy { findViewById<TextView>(R.id.batSub) }
    private val tempValue by lazy { findViewById<TextView>(R.id.tempValue) }
    private val tempSub by lazy { findViewById<TextView>(R.id.tempSub) }
    private val gamesTitle by lazy { findViewById<TextView>(R.id.gamesTitle) }
    private val gamesRow by lazy { findViewById<LinearLayout>(R.id.gamesRow) }
    private val dndState by lazy { findViewById<TextView>(R.id.dndState) }
    private val vpnState by lazy { findViewById<TextView>(R.id.vpnState) }
    private val overlayState by lazy { findViewById<TextView>(R.id.overlayState) }
    private val reportCard by lazy { findViewById<View>(R.id.reportCard) }
    private val reportText by lazy { findViewById<TextView>(R.id.reportText) }
    private val bannerContainer by lazy { findViewById<FrameLayout>(R.id.bannerContainer) }
    private val modeViews by lazy {
        listOf(
            findViewById<TextView>(R.id.modeSaver),
            findViewById<TextView>(R.id.modeBalanced),
            findViewById<TextView>(R.id.modePerf)
        )
    }

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, Prefs.interval(this@MainActivity))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        click(R.id.btnMenu) { startActivity(Intent(this, GamesActivity::class.java)) }
        click(R.id.btnSettings) { startActivity(Intent(this, SettingsActivity::class.java)) }
        click(R.id.btnViewAll) { startActivity(Intent(this, GamesActivity::class.java)) }
        click(R.id.boostButton) { requestBoost() }
        click(R.id.readyBoost) { requestBoost() }

        click(R.id.tileBoost) { requestBoost() }
        click(R.id.tileLag) {
            Toast.makeText(this, R.string.testing, Toast.LENGTH_SHORT).show()
            lastPing = 0L
            refresh()
        }
        click(R.id.tileTemp) {
            val b = SystemMonitor.battery(this)
            Toast.makeText(this, getString(R.string.temp_toast_fmt, b.tempC), Toast.LENGTH_LONG).show()
        }
        click(R.id.tileNet) { startActivity(Intent(this, NetworkActivity::class.java)) }

        click(R.id.toolDnd) { toggleDnd() }
        click(R.id.toolClean) { requestBoost() }
        click(R.id.toolVpn) { startActivity(Intent(this, VpnActivity::class.java)) }
        click(R.id.toolOverlay) { toggleOverlay() }
        click(R.id.toolSettings) { startActivity(Intent(this, SettingsActivity::class.java)) }

        val intervals = longArrayOf(5000L, 2000L, 1000L)
        modeViews.forEachIndexed { i, v ->
            v.setOnClickListener {
                Prefs.setInterval(this, intervals[i])
                updateModes()
            }
        }

        statusText.setText(R.string.status_ready)

        pulse = ObjectAnimator.ofPropertyValuesHolder(
            boostButton,
            PropertyValuesHolder.ofFloat("scaleX", 1f, 1.05f),
            PropertyValuesHolder.ofFloat("scaleY", 1f, 1.05f)
        ).apply {
            duration = 900
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }

        AdsManager.initialize(
            this,
            onSuccess = {
                runOnUiThread {
                    AdsManager.loadInterstitial()
                    AdsManager.showBanner(this, bannerContainer) { msg ->
                        runOnUiThread { Toast.makeText(this, "Ads: $msg", Toast.LENGTH_LONG).show() }
                    }
                }
            },
            onError = { msg ->
                runOnUiThread { Toast.makeText(this, "Ads init: $msg", Toast.LENGTH_LONG).show() }
            }
        )

        if (intent.getBooleanExtra("boost", false)) {
            intent.removeExtra("boost")
            handler.postDelayed({ requestBoost() }, 400)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("boost", false)) {
            intent.removeExtra("boost")
            handler.postDelayed({ requestBoost() }, 400)
        }
    }

    // ===== بوابة الإعلان قبل Boost =====
    private fun isUnlocked() =
        System.currentTimeMillis() < Prefs.of(this).getLong("unlockUntil", 0L)

    private fun updateStatus() {
        if (boosting) return
        val left = Prefs.of(this).getLong("unlockUntil", 0L) - System.currentTimeMillis()
        if (left > 0) {
            statusText.text = getString(R.string.unlocked_fmt, (left / 60000L).toInt() + 1)
        } else {
            statusText.setText(R.string.status_ready)
        }
    }

    private fun requestBoost() {
        if (boosting) return
        if (isUnlocked()) {
            doBoost()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.ad_gate_title)
            .setMessage(getString(R.string.ad_gate_msg, AdsManager.UNLOCK_MINUTES))
            .setPositiveButton(R.string.ad_gate_watch) { _, _ -> watchAd() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun watchAd() {
        if (!AdsManager.isInitialized) {
            Toast.makeText(this, R.string.ad_failed_free, Toast.LENGTH_LONG).show()
            doBoost()
            return
        }
        Toast.makeText(this, R.string.ad_loading, Toast.LENGTH_SHORT).show()
        var rewarded = false
        AdsManager.loadRewarded(
            onLoaded = {
                runOnUiThread {
                    AdsManager.showRewarded(
                        this,
                        onReward = {
                            rewarded = true
                            Prefs.of(this).edit().putLong(
                                "unlockUntil",
                                System.currentTimeMillis() + AdsManager.UNLOCK_MINUTES * 60_000L
                            ).apply()
                            runOnUiThread { handler.postDelayed({ doBoost() }, 400) }
                        },
                        onClose = {
                            if (!rewarded) runOnUiThread {
                                Toast.makeText(this, R.string.ad_incomplete, Toast.LENGTH_LONG).show()
                            }
                        },
                        onError = {
                            runOnUiThread {
                                Toast.makeText(this, R.string.ad_failed_free, Toast.LENGTH_LONG).show()
                                doBoost()
                            }
                        }
                    )
                }
            },
            onError = {
                runOnUiThread {
                    Toast.makeText(this, R.string.ad_failed_free, Toast.LENGTH_LONG).show()
                    doBoost()
                }
            }
        )
    }

    private fun click(id: Int, action: () -> Unit) {
        findViewById<View>(id).setOnClickListener { action() }
    }

    override fun onResume() {
        super.onResume()
        fps.start()
        handler.post(tick)
        buildGames()
        updateStatus()
        updateModes()
        updateToolStates()
    }

    override fun onPause() {
        handler.removeCallbacks(tick)
        fps.stop()
        super.onPause()
    }

    override fun onDestroy() {
        pulse?.cancel()
        AdsManager.destroyBanner()
        super.onDestroy()
    }

    // ===== تحديث مباشر =====
    private fun refresh() {
        val ram = SystemMonitor.ram(this)
        gaugeRam.set(ram.usedPercent, "${ram.usedPercent}%")
        ramGb.text = "${SystemMonitor.fmt(ram.used)} / ${SystemMonitor.fmt(ram.total)}"

        cpuValue.text = getString(R.string.cpu_cores_fmt, Runtime.getRuntime().availableProcessors())
        cpuSub.text = SystemMonitor.cpuFreq()

        val bat = SystemMonitor.battery(this)
        batValue.text = "${bat.percent}%"
        batSub.setText(
            when {
                bat.charging -> R.string.bat_charging
                bat.percent < 20 -> R.string.bat_low
                else -> R.string.bat_good
            }
        )
        tempValue.text = String.format(java.util.Locale.US, "%.0f°C", bat.tempC)
        tempSub.setText(
            when {
                bat.tempC < 38f -> R.string.temp_normal
                bat.tempC < 43f -> R.string.temp_warm
                else -> R.string.temp_hot
            }
        )

        val f = fps.fps
        fpsValue.text = f.toString()
        fpsStatus.setText(if (f >= 50) R.string.fps_stable else R.string.fps_low)
        fpsHistory.add(minOf(f, 120) / 120f * 100f)
        while (fpsHistory.size > 60) fpsHistory.removeAt(0)
        graph.setData(fpsHistory)

        val now = SystemClock.elapsedRealtime()
        if (!pinging && now - lastPing > 5000) {
            pinging = true
            lastPing = now
            Thread {
                val ms = NetworkTester.pingOnce()
                runOnUiThread {
                    pinging = false
                    showPing(ms)
                }
            }.start()
        }
    }

    private fun showPing(ms: Long?) {
        if (ms == null) {
            pingValue.text = "— ms"
            pingBar.progress = 0
            pingStatus.setText(R.string.net_none)
        } else {
            pingValue.text = "$ms ms"
            pingBar.progress = (100 - minOf(ms, 200L) / 2).toInt()
            pingStatus.setText(if (ms < 80) R.string.net_stable else R.string.net_high)
        }
    }

    // ===== الألعاب =====
    private fun buildGames() {
        val games = GameRepository(this).detect()
        gamesTitle.text = getString(R.string.games_row_title_fmt, games.size)
        gamesRow.removeAllViews()
        for (g in games.take(4)) {
            val v = layoutInflater.inflate(R.layout.item_game_mini, gamesRow, false)
            try {
                v.findViewById<ImageView>(R.id.miniIcon).setImageDrawable(packageManager.getApplicationIcon(g.pkg))
            } catch (e: Exception) { }
            v.findViewById<TextView>(R.id.miniName).text = g.name
            v.setOnClickListener { launch(g) }
            v.findViewById<View>(R.id.miniPlay).setOnClickListener { launch(g) }
            gamesRow.addView(v)
        }
        val add = layoutInflater.inflate(R.layout.item_add_mini, gamesRow, false)
        add.setOnClickListener { startActivity(Intent(this, GamesActivity::class.java)) }
        gamesRow.addView(add)
    }

    private fun launch(g: Game) {
        val i = packageManager.getLaunchIntentForPackage(g.pkg)
        if (i != null) startActivity(i)
        else Toast.makeText(this, R.string.cannot_launch, Toast.LENGTH_SHORT).show()
    }

    // ===== Boost =====
    private fun doBoost() {
        if (boosting) return
        boosting = true
        statusText.setText(R.string.status_boosting)
        boostText.text = "…"
        val blink = ObjectAnimator.ofFloat(boostText, "alpha", 1f, 0.3f).apply {
            duration = 500
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }
        val app = applicationContext
        val protect = GameRepository(this).detect().map { it.pkg }.toSet()
        Thread {
            val r = BoostEngine.run(app, protect)
            runOnUiThread {
                blink.cancel()
                boostText.alpha = 1f
                boostText.setText(R.string.boost_title)
                statusText.setText(R.string.status_done)
                boosting = false
                reportCard.visibility = View.VISIBLE
                reportText.text = getString(
                    R.string.report_fmt,
                    SystemMonitor.fmt(r.availBefore), SystemMonitor.fmt(r.availAfter),
                    SystemMonitor.fmt(r.freed), r.scanned, r.cleaned
                )
                refresh()
            }
        }.start()
    }

    // ===== الأدوات =====
    private fun toggleDnd() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            Toast.makeText(this, R.string.dnd_need, Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return
        }
        val on = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        nm.setInterruptionFilter(
            if (on) NotificationManager.INTERRUPTION_FILTER_ALL
            else NotificationManager.INTERRUPTION_FILTER_PRIORITY
        )
        handler.postDelayed({ updateToolStates() }, 300)
    }

    private fun toggleOverlay() {
        if (OverlayService.running) {
            OverlayService.stop(this)
        } else if (Settings.canDrawOverlays(this)) {
            OverlayService.start(this)
        } else {
            Toast.makeText(this, R.string.permission_needed, Toast.LENGTH_LONG).show()
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        }
        handler.postDelayed({ updateToolStates() }, 500)
    }

    private fun updateToolStates() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val dndOn = nm.isNotificationPolicyAccessGranted &&
            nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        dndState.setText(if (dndOn) R.string.state_on else R.string.state_off)
        overlayState.setText(if (OverlayService.running) R.string.state_on else R.string.state_off)
        vpnState.setText(if (VpnActivity.isVpnActive(this)) R.string.state_on else R.string.state_off)
    }

    private fun updateModes() {
        val sel = when (Prefs.interval(this)) {
            5000L -> 0
            1000L -> 2
            else -> 1
        }
        modeViews.forEachIndexed { i, v ->
            v.setBackgroundResource(if (i == sel) R.drawable.bg_tab_sel else R.drawable.bg_tab)
        }
    }
}
