package com.gamebooster.pro

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.format.Formatter
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.lifecycleScope
import com.gamebooster.pro.core.AppRepository
import com.gamebooster.pro.core.BoostMode
import com.gamebooster.pro.core.Booster
import com.gamebooster.pro.core.FpsMonitor
import com.gamebooster.pro.core.Prefs
import com.gamebooster.pro.core.SystemMonitor
import com.gamebooster.pro.core.UsageAccess
import com.gamebooster.pro.databinding.ActivityMainBinding
import com.gamebooster.pro.service.OverlayService
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {
    private lateinit var b: ActivityMainBinding
    private lateinit var monitor: SystemMonitor
    private lateinit var booster: Booster
    private lateinit var fps: FpsMonitor
    private val handler = Handler(Looper.getMainLooper())
    private var fpsValue = 0
    private var dropped = 0
    private var boosting = false
    private var syncingSwitch = false

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshSetup() }

    private val ticker = object : Runnable {
        override fun run() {
            refreshStats()
            handler.postDelayed(this, 1500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        monitor = SystemMonitor(this)
        booster = Booster(this)
        fps = FpsMonitor(refreshRate()) { f, d ->
            fpsValue = f
            dropped = d
        }
        b.gaugeRam.title = getString(R.string.ram)
        b.gaugeCpu.title = getString(R.string.cpu)
        b.gaugeTemp.title = getString(R.string.temp)
        b.boostButton.label = getString(R.string.boost_now)
        b.tvCpuNote.setText(R.string.cpu_note)
        b.tvLimitsBody.setText(R.string.limits_body)
        b.tvLimitsBody.visibility = View.GONE
        b.tvLimitsTitle.setOnClickListener {
            b.tvLimitsBody.visibility = if (b.tvLimitsBody.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        b.tvDeviceInfo.text = deviceInfo()
        setupListeners()
        selectMode(Prefs.getMode(this))
    }

    override fun onStart() {
        super.onStart()
        fps.start()
        handler.post(ticker)
    }

    override fun onResume() {
        super.onResume()
        refreshSetup()
        refreshLifetime()
        val canDraw = Settings.canDrawOverlays(this)
        if (Prefs.assistant(this) && canDraw && !OverlayService.running) OverlayService.start(this)
        syncingSwitch = true
        b.switchOverlay.isChecked = Prefs.assistant(this) && canDraw
        syncingSwitch = false
    }

    override fun onStop() {
        fps.stop()
        handler.removeCallbacks(ticker)
        super.onStop()
    }

    @Suppress("DEPRECATION")
    private fun refreshRate(): Float = windowManager.defaultDisplay.refreshRate

    private fun deviceInfo(): String {
        val name = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
        return getString(
            R.string.device_info,
            name,
            Build.VERSION.RELEASE,
            Build.VERSION.SDK_INT,
            Runtime.getRuntime().availableProcessors(),
            Formatter.formatShortFileSize(this, monitor.ram().totalBytes)
        )
    }

    private fun openSafely(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, R.string.launch_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupListeners() {
        b.switchSplash.isChecked = Prefs.splash(this)
        b.switchSplash.setOnCheckedChangeListener { _, on -> Prefs.setSplash(this, on) }
        b.chipPerformance.setOnClickListener { selectMode(BoostMode.PERFORMANCE) }
        b.chipBalanced.setOnClickListener { selectMode(BoostMode.BALANCED) }
        b.chipBattery.setOnClickListener { selectMode(BoostMode.BATTERY_SAVER) }
        b.boostButton.setOnClickListener { runBoost() }
        b.btnGames.setOnClickListener { startActivity(Intent(this, GamesActivity::class.java)) }
        b.btnNetwork.setOnClickListener { startActivity(Intent(this, NetworkActivity::class.java)) }
        b.btnClean.setOnClickListener {
            lifecycleScope.launch {
                val freed = withContext(Dispatchers.IO) { booster.cleanOwnCache() }
                b.tvBoostStatus.text =
                    getString(R.string.clean_result, Formatter.formatShortFileSize(this@MainActivity, freed))
            }
        }
        b.btnStorage.setOnClickListener { openSafely(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
        b.btnProtected.setOnClickListener { showProtectedDialog() }
        b.btnLanguage.setOnClickListener {
            val isArabic = resources.configuration.locales[0].language == "ar"
            AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(if (isArabic) "en" else "ar")
            )
        }
        b.switchOverlay.setOnCheckedChangeListener { _, on ->
            if (syncingSwitch) return@setOnCheckedChangeListener
            if (on) {
                enableAssistant()
            } else {
                Prefs.setAssistant(this, false)
                OverlayService.stop(this)
            }
        }
        b.rowOverlayPerm.setOnClickListener {
            openSafely(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        b.rowUsagePerm.setOnClickListener { openSafely(UsageAccess.settingsIntent()) }
        b.rowNotifPerm.setOnClickListener {
            if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun notificationsGranted(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun refreshSetup() {
        setRow(b.rowOverlayPerm, Settings.canDrawOverlays(this))
        setRow(b.rowUsagePerm, UsageAccess.granted(this))
        setRow(b.rowNotifPerm, notificationsGranted())
    }

    private fun setRow(tv: TextView, ok: Boolean) {
        tv.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, if (ok) R.drawable.ic_ok else R.drawable.ic_warn, 0)
    }

    private fun refreshLifetime() {
        val n = Prefs.boostCount(this)
        b.tvLifetime.text =
            if (n == 0) "" else getString(
                R.string.lifetime_stats, n, Formatter.formatShortFileSize(this, Prefs.totalFreed(this))
            )
    }

    private fun enableAssistant() {
        if (!Settings.canDrawOverlays(this)) {
            syncingSwitch = true
            b.switchOverlay.isChecked = false
            syncingSwitch = false
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.overlay_permission_title)
                .setMessage(R.string.overlay_permission_msg)
                .setPositiveButton(R.string.open_settings) { _, _ ->
                    openSafely(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
            return
        }
        if (!notificationsGranted()) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        Prefs.setAssistant(this, true)
        OverlayService.start(this)
        if (!UsageAccess.granted(this)) {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.usage_access_title)
                .setMessage(R.string.assistant_usage_msg)
                .setPositiveButton(R.string.open_settings) { _, _ -> openSafely(UsageAccess.settingsIntent()) }
                .setNegativeButton(R.string.later, null)
                .show()
        }
    }

    private fun selectMode(mode: BoostMode) {
        Prefs.setMode(this, mode)
        val chips = mapOf(
            BoostMode.PERFORMANCE to b.chipPerformance,
            BoostMode.BALANCED to b.chipBalanced,
            BoostMode.BATTERY_SAVER to b.chipBattery
        )
        for ((m, v) in chips) {
            val sel = m == mode
            v.setBackgroundResource(if (sel) R.drawable.bg_chip_selected else R.drawable.bg_chip)
            v.setTextColor(getColor(if (sel) R.color.neon else R.color.text_secondary))
        }
        b.tvModeDesc.setText(mode.desc)
    }

    private fun runBoost() {
        if (boosting) return
        boosting = true
        val mode = Prefs.getMode(this)
        b.boostButton.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        b.boostButton.label = getString(R.string.boosting)
        b.boostButton.boosting = true
        b.tvBoostStatus.text = ""
        lifecycleScope.launch {
            val r = booster.boost(mode)
            b.boostButton.boosting = false
            b.boostButton.label = getString(R.string.boost_now)
            b.boostButton.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            boosting = false
            val sb = StringBuilder(
                getString(
                    R.string.boost_result,
                    r.appsTargeted,
                    Formatter.formatShortFileSize(this@MainActivity, r.freedBytes),
                    Formatter.formatShortFileSize(this@MainActivity, r.cacheBytes)
                )
            )
            if (r.usageAccessMissing) sb.append("\n").append(getString(R.string.boost_result_usage_note))
            if (mode == BoostMode.BATTERY_SAVER) sb.append("\n").append(getString(R.string.battery_hint))
            b.tvBoostStatus.text = sb
            refreshStats()
            refreshLifetime()
            if (r.usageAccessMissing && !Prefs.usagePrompted(this@MainActivity)) {
                Prefs.setUsagePrompted(this@MainActivity)
                showUsageDialog()
            }
        }
    }

    private fun showUsageDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.usage_access_title)
            .setMessage(R.string.usage_access_msg)
            .setPositiveButton(R.string.open_settings) { _, _ -> openSafely(UsageAccess.settingsIntent()) }
            .setNegativeButton(R.string.later, null)
            .show()
    }

    private fun showProtectedDialog() {
        lifecycleScope.launch {
            val pm = packageManager
            val apps = withContext(Dispatchers.Default) {
                AppRepository(this@MainActivity).launchableUserApps()
                    .map { it.packageName to pm.getApplicationLabel(it).toString() }
                    .sortedBy { it.second.lowercase() }
            }
            if (apps.isEmpty()) {
                Toast.makeText(this@MainActivity, R.string.protected_empty, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val selected = Prefs.protectedApps(this@MainActivity).toMutableSet()
            val names = apps.map { it.second }.toTypedArray()
            val checked = BooleanArray(apps.size) { apps[it].first in selected }
            MaterialAlertDialogBuilder(this@MainActivity)
                .setTitle(R.string.protected_apps)
                .setMultiChoiceItems(names, checked) { _, i, isChecked ->
                    if (isChecked) selected.add(apps[i].first) else selected.remove(apps[i].first)
                }
                .setPositiveButton(R.string.ok) { _, _ -> Prefs.setProtectedApps(this@MainActivity, selected) }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    private fun refreshStats() {
        val ram = monitor.ram()
        b.gaugeRam.setValue(ram.usedPercent.toFloat(), "${ram.usedPercent}%")
        b.boostButton.level = ram.usedPercent / 100f
        b.tvRamDetail.text = getString(
            R.string.ram_detail,
            Formatter.formatShortFileSize(this, ram.availBytes),
            Formatter.formatShortFileSize(this, ram.totalBytes)
        )
        val cpu = monitor.cpuPercent()
        b.gaugeCpu.setValue(cpu?.toFloat(), cpu?.let { "$it%" } ?: getString(R.string.na))

        val t = monitor.batteryTempC()
        val tempText = t?.let { getString(R.string.temp_value, it) } ?: getString(R.string.na)
        b.gaugeTemp.setValue(t?.let { ((it - 20f) / 40f * 100f).coerceIn(0f, 100f) }, tempText)
        val thermal = when (monitor.thermalStatus()) {
            PowerManager.THERMAL_STATUS_NONE -> R.string.thermal_none
            PowerManager.THERMAL_STATUS_LIGHT -> R.string.thermal_light
            PowerManager.THERMAL_STATUS_MODERATE -> R.string.thermal_moderate
            PowerManager.THERMAL_STATUS_SEVERE -> R.string.thermal_severe
            PowerManager.THERMAL_STATUS_CRITICAL -> R.string.thermal_critical
            PowerManager.THERMAL_STATUS_EMERGENCY -> R.string.thermal_emergency
            PowerManager.THERMAL_STATUS_SHUTDOWN -> R.string.thermal_shutdown
            else -> R.string.thermal_unknown
        }
        b.tvTempLine.text = getString(R.string.temp_line, tempText, getString(thermal))
        b.tvDisplay.text = getString(R.string.display_info, refreshRate(), fpsValue, dropped)
    }
}
