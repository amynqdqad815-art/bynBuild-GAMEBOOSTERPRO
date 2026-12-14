package com.gamebooster.pro.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import java.io.BufferedReader
import java.io.File
import java.io.FileReader

data class RamInfo(val totalBytes: Long, val availBytes: Long) {
    val usedBytes: Long get() = (totalBytes - availBytes).coerceAtLeast(0)
    val usedPercent: Int
        get() = if (totalBytes <= 0) 0 else (usedBytes * 100 / totalBytes).toInt().coerceIn(0, 100)
}

/** Reads RAM / CPU / temperature using only public Android APIs and world-readable system files. */
class SystemMonitor(private val ctx: Context) {
    private val am = ctx.getSystemService(ActivityManager::class.java)
    private var lastTotal = 0L
    private var lastIdle = 0L

    fun ram(): RamInfo {
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return RamInfo(mi.totalMem, mi.availMem)
    }

    /** Battery temperature in °C, or null if the device does not report it. */
    fun batteryTempC(): Float? {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        return if (t == Int.MIN_VALUE) null else t / 10f
    }

    /** PowerManager thermal status (Android 10+), or null on older versions. */
    fun thermalStatus(): Int? =
        if (Build.VERSION.SDK_INT >= 29) ctx.getSystemService(PowerManager::class.java)?.currentThermalStatus else null

    /**
     * CPU load estimate. Tries /proc/stat (works on some devices / older Android), then falls back
     * to the average current/max core frequency ratio. Returns null if neither is readable.
     */
    fun cpuPercent(): Int? = cpuFromProcStat() ?: cpuFromFreq()

    private fun cpuFromProcStat(): Int? {
        return try {
            BufferedReader(FileReader("/proc/stat")).use { r ->
                val line = r.readLine() ?: return null
                val p = line.trim().split(Regex("\\s+"))
                if (p.size < 8 || p[0] != "cpu") return null
                val v = p.drop(1).take(8).map { it.toLong() }
                val idle = v[3] + v[4]
                val total = v.sum()
                val first = lastTotal == 0L
                val dT = total - lastTotal
                val dI = idle - lastIdle
                lastTotal = total
                lastIdle = idle
                if (first || dT <= 0) null else ((dT - dI) * 100 / dT).toInt().coerceIn(0, 100)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun cpuFromFreq(): Int? {
        val dirs = File("/sys/devices/system/cpu")
            .listFiles { f -> f.isDirectory && f.name.matches(Regex("cpu\\d+")) } ?: return null
        var sum = 0.0
        var n = 0
        for (d in dirs) {
            val cur = readLong(File(d, "cpufreq/scaling_cur_freq")) ?: continue
            val max = readLong(File(d, "cpufreq/cpuinfo_max_freq")) ?: continue
            if (max > 0) {
                sum += cur.toDouble() / max
                n++
            }
        }
        return if (n == 0) null else (sum / n * 100).toInt().coerceIn(0, 100)
    }

    private fun readLong(f: File): Long? = try {
        f.readText().trim().toLong()
    } catch (e: Exception) {
        null
    }
}
