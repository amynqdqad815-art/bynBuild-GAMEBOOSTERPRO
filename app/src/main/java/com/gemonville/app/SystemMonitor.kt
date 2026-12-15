package com.gemonville.app

import android.app.ActivityManager
import android.content.Context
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

    private fun cpuFreq(): String = try {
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
}
