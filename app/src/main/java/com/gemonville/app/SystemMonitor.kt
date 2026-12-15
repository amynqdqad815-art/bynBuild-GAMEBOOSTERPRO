package com.gemonville.app

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import java.io.File
import java.util.Locale

object SystemMonitor {

    data class Ram(val total: Long, val avail: Long) {
        val used: Long get() = total - avail
        val usedPercent: Int get() = if (total > 0) (used * 100 / total).toInt() else 0
    }

    fun ram(ctx: Context): Ram {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return Ram(mi.totalMem, mi.availMem)
    }

    fun fmt(bytes: Long): String {
        val gb = bytes / 1024.0 / 1024.0 / 1024.0
        return if (gb >= 1.0) String.format(Locale.US, "%.2f GB", gb)
        else String.format(Locale.US, "%d MB", bytes / 1024 / 1024)
    }

    fun refreshRate(ctx: Context): Int {
        val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        return dm.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate?.toInt() ?: 60
    }

    fun deviceInfo(ctx: Context): String =
        ctx.getString(
            R.string.device_fmt,
            "${Build.MANUFACTURER} ${Build.MODEL}",
            Build.VERSION.RELEASE,
            Build.VERSION.SDK_INT,
            refreshRate(ctx),
            fmt(ram(ctx).total)
        )

    fun cpuFreq(): String = try {
        val khz = File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq").readText().trim().toLong()
        "${khz / 1000} MHz"
    } catch (e: Exception) {
        "N/A"
    }

    fun cpuInfo(ctx: Context): String =
        ctx.getString(
            R.string.cpu_fmt,
            Build.HARDWARE,
            Runtime.getRuntime().availableProcessors(),
            Build.SUPPORTED_ABIS.firstOrNull() ?: "?",
            cpuFreq()
        )

    data class Battery(val percent: Int, val tempC: Float, val charging: Boolean)

    fun battery(ctx: Context): Battery {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val temp = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val st = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else 0
        return Battery(pct, temp, charging)
    }
}
