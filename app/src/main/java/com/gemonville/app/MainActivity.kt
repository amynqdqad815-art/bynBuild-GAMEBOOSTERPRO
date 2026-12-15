package com.gemonville.app

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private val history = ArrayList<Float>()
    private val fps = FpsMeter()
    private var boosting = false
    private var pulse: ObjectAnimator? = null

    private lateinit var boostButton: FrameLayout
    private lateinit var boostText: TextView
    private lateinit var statusText: TextView
    private lateinit var ramBar: ProgressBar
    private lateinit var ramText: TextView
    private lateinit var ramDetail: TextView
    private lateinit var gamesCount: TextView
    private lateinit var fpsText: TextView
    private lateinit var graph: GraphView
    private lateinit var deviceText: TextView
    private lateinit var cpuText: TextView
    private lateinit var reportCard: View
    private lateinit var reportText: TextView
    private lateinit var btnOverlay: TextView
    private lateinit var bannerContainer: FrameLayout

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, Prefs.interval(this@MainActivity))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        boostButton = findViewById(R.id.boostButton)
        boostText = findViewById(R.id.boostText)
        statusText = findViewById(R.id.statusText)
        ramBar = findViewById(R.id.ramBar)
        ramText = findViewById(R.id.ramText)
        ramDetail = findViewById(R.id.ramDetail)
        gamesCount = findViewById(R.id.gamesCount)
        fpsText = findViewById(R.id.fpsText)
        graph = findViewById(R.id.graph)
        deviceText = findViewById(R.id.deviceText)
        cpuText = findViewById(R.id.cpuText)
        reportCard = findViewById(R.id.reportCard)
        reportText = findViewById(R.id.reportText)
        btnOverlay = findViewById(R.id.btnOverlay)
        bannerContainer = findViewById(R.id.bannerContainer)

        findViewById<View>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<View>(R.id.btnGames).setOnClickListener {
            startActivity(Intent(this, GamesActivity::class.java))
        }
        findViewById<View>(R.id.btnNetwork).setOnClickListener {
            startActivity(Intent(this, NetworkActivity::class.java))
        }
        btnOverlay.setOnClickListener { toggleOverlay() }
        boostButton.setOnClickListener { doBoost() }

        deviceText.text = SystemMonitor.deviceInfo(this)
        cpuText.text = SystemMonitor.cpuInfo(this)
        statusText.setText(R.string.status_ready)

        pulse = ObjectAnimator.ofPropertyValuesHolder(
            boostButton,
            PropertyValuesHolder.ofFloat("scaleX", 1f, 1.06f),
            PropertyValuesHolder.ofFloat("scaleY", 1f, 1.06f)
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
                    AdsManager.showBanner(this, bannerContainer) { }
                }
            },
            onError = { }
        )
    }

    override fun onResume() {
        super.onResume()
        fps.start()
        handler.post(tick)
        gamesCount.text = getString(R.string.games_installed_fmt, GameRepository(this).detect().size)
        updateOverlayButton()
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

    private fun refresh() {
        val ram = SystemMonitor.ram(this)
        ramBar.progress = ram.usedPercent
        ramText.text = getString(R.string.ram_fmt, ram.usedPercent)
        ramDetail.text = getString(
            R.string.ram_detail_fmt,
            SystemMonitor.fmt(ram.used), SystemMonitor.fmt(ram.avail), SystemMonitor.fmt(ram.total)
        )
        history.add(ram.usedPercent.toFloat())
        while (history.size > 60) history.removeAt(0)
        graph.setData(history)
        fpsText.text = getString(R.string.fps_app_fmt, fps.fps)
        cpuText.text = SystemMonitor.cpuInfo(this)
    }

    private fun doBoost() {
        if (boosting) return
        boosting = true
        statusText.setText(R.string.status_boosting)
        boostText.setText(R.string.boosting)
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
                boostText.setText(R.string.boost)
                statusText.setText(R.string.status_done)
                boosting = false
                reportCard.visibility = View.VISIBLE
                reportText.text = getString(
                    R.string.report_fmt,
                    SystemMonitor.fmt(r.availBefore), SystemMonitor.fmt(r.availAfter),
                    SystemMonitor.fmt(r.freed), r.scanned, r.cleaned
                )
                refresh()
                // إعلان بيني كل 3 عمليات Boost فقط
                val p = Prefs.of(this)
                val n = p.getInt("boostCount", 0) + 1
                p.edit().putInt("boostCount", n).apply()
                if (n % 3 == 0) AdsManager.showInterstitial(this)
            }
        }.start()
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
        handler.postDelayed({ updateOverlayButton() }, 500)
    }

    private fun updateOverlayButton() {
        btnOverlay.setText(if (OverlayService.running) R.string.btn_overlay_off else R.string.btn_overlay_on)
    }
}
