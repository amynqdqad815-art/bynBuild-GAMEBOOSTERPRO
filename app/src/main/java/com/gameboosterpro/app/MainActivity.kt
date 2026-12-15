package com.gameboosterpro.app

import android.app.ActivityManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.format.Formatter
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class MainActivity : AppCompatActivity() {
    private lateinit var deviceInfo: TextView
    private lateinit var ramUsed: TextView
    private lateinit var ramFree: TextView
    private lateinit var gamesCount: TextView
    private lateinit var boostReport: TextView
    private lateinit var statusText: TextView
    private lateinit var adStatus: TextView
    private lateinit var gamesContainer: LinearLayout
    private lateinit var bannerContainer: FrameLayout
    private lateinit var adsManager: UnityAdsManager
    private val games = mutableListOf<ApplicationInfo>()

    private var mainUiOpened = false
    private val startupHandler = Handler(Looper.getMainLooper())
    private val startupTimeout = Runnable {
        if (::adsManager.isInitialized) adsManager.cancelStartupInterstitial()
        openMainUi()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showStartupScreen()
        adsManager = UnityAdsManager(this) { message ->
            runOnUiThread {
                if (::adStatus.isInitialized) adStatus.text = "الإعلانات: $message"
            }
        }
        if (savedInstanceState == null) {
            // Open normally if the ad network does not respond within ten seconds.
            startupHandler.postDelayed(startupTimeout, 10_000L)
            adsManager.showStartupInterstitial(this) { openMainUi() }
            adsManager.initialize()
        } else {
            openMainUi()
        }
    }

    private fun showStartupScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
            setBackgroundColor(android.graphics.Color.rgb(5, 8, 6))
        }
        root.addView(TextView(this).apply {
            text = "GAMEBOOSTERPRO"
            textSize = 28f
            setTextColor(android.graphics.Color.rgb(75, 235, 45))
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(this).apply {
            text = "جاري تجهيز التطبيق..."
            textSize = 16f
            setTextColor(android.graphics.Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 0)
        })
        setContentView(root)
    }

    private fun openMainUi() {
        if (mainUiOpened || isFinishing || isDestroyed) return
        mainUiOpened = true
        startupHandler.removeCallbacks(startupTimeout)
        setContentView(R.layout.activity_main)

        deviceInfo = findViewById(R.id.deviceInfo)
        ramUsed = findViewById(R.id.ramUsed)
        ramFree = findViewById(R.id.ramFree)
        gamesCount = findViewById(R.id.gamesCount)
        boostReport = findViewById(R.id.boostReport)
        statusText = findViewById(R.id.statusText)
        adStatus = findViewById(R.id.adStatus)
        gamesContainer = findViewById(R.id.gamesContainer)
        bannerContainer = findViewById(R.id.bannerContainer)

        deviceInfo.text = "${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE}"
        refreshMemory()
        loadLaunchableApps()

        findViewById<MaterialButton>(R.id.boostButton).setOnClickListener { runSafeBoost() }
        findViewById<MaterialButton>(R.id.rewardedButton).setOnClickListener {
            adsManager.showRewarded(this) {
                Toast.makeText(this, "اكتملت مشاهدة الإعلان", Toast.LENGTH_SHORT).show()
            }
        }
        findViewById<MaterialButton>(R.id.interstitialButton).setOnClickListener {
            adsManager.showInterstitial(this)
        }
    }

    private fun refreshMemory() {
        val manager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        val used = info.totalMem - info.availMem
        ramUsed.text = Formatter.formatShortFileSize(this, used)
        ramFree.text = Formatter.formatShortFileSize(this, info.availMem)
    }

    @Suppress("DEPRECATION")
    private fun loadLaunchableApps() {
        val pm = packageManager
        val installed = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        games.clear()
        installed.forEach { app ->
            if (pm.getLaunchIntentForPackage(app.packageName) != null && app.packageName != packageName) {
                games.add(app)
            }
        }
        games.sortBy { pm.getApplicationLabel(it).toString().lowercase() }
        gamesCount.text = "التطبيقات القابلة للتشغيل: ${games.size}"
        gamesContainer.removeAllViews()

        games.forEach { app ->
            val label = pm.getApplicationLabel(app).toString()
            val row = MaterialButton(this).apply {
                text = "▶  $label"
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setOnClickListener {
                    val launchIntent = pm.getLaunchIntentForPackage(app.packageName)
                if (launchIntent != null) startActivity(launchIntent)
                }
            }
            gamesContainer.addView(row)
        }
    }

    private fun runSafeBoost() {
        val manager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val beforeInfo = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(beforeInfo)
        val before = beforeInfo.availMem

        // Android does not let ordinary apps kill other apps or promise system-wide RAM recovery.
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
        try {
            Runtime.getRuntime().gc()
        } finally {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT)
        }

        val afterInfo = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(afterInfo)
        val after = afterInfo.availMem
        val delta = after - before

        refreshMemory()
        statusText.text = "الحالة: اكتملت عملية التحسين الآمن"
        val change = (if (delta >= 0) "+" else "") + Formatter.formatShortFileSize(this, kotlin.math.abs(delta))
        boostReport.text = "قبل: ${Formatter.formatShortFileSize(this, before)} متاحة\n" +
            "بعد: ${Formatter.formatShortFileSize(this, after)} متاحة\n" +
            "التغير المرصود: $change\n" +
            "ملاحظة: هذا تغير في ذاكرة النظام المرصود، وليس ضماناً أن التطبيق حرر هذه الكمية."
    }

    override fun onDestroy() {
        startupHandler.removeCallbacks(startupTimeout)
        if (::adsManager.isInitialized) adsManager.destroy()
        super.onDestroy()
    }
}
