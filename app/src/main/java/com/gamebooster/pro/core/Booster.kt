package com.gamebooster.pro.core

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.annotation.StringRes
import com.gamebooster.pro.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

enum class BoostMode(
    val id: String,
    @StringRes val label: Int,
    @StringRes val desc: Int,
    val sparesRecentApps: Boolean,
    val overlayIntervalMs: Long
) {
    PERFORMANCE("performance", R.string.mode_performance, R.string.mode_desc_performance, false, 1000L),
    BALANCED("balanced", R.string.mode_balanced, R.string.mode_desc_balanced, true, 1500L),
    BATTERY_SAVER("battery", R.string.mode_battery, R.string.mode_desc_battery, false, 4000L);

    companion object {
        fun from(id: String?): BoostMode = values().firstOrNull { it.id == id } ?: BALANCED
    }
}

data class BoostResult(
    val appsTargeted: Int,
    val freedBytes: Long,
    val cacheBytes: Long,
    val usageAccessMissing: Boolean
)

object UsageAccess {
    @Suppress("DEPRECATION")
    fun granted(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        } else {
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun settingsIntent(): Intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
}

/**
 * Safe boost: asks Android to stop background processes of user-installed apps through
 * ActivityManager.killBackgroundProcesses (official API, no root). Never touches system apps,
 * the launcher, the keyboard, protected apps, the game being launched, or any user files.
 */
class Booster(private val ctx: Context) {
    private val am = ctx.getSystemService(ActivityManager::class.java)

    suspend fun boost(mode: BoostMode, keepPackage: String? = null): BoostResult =
        withContext(Dispatchers.Default) {
            val monitor = SystemMonitor(ctx)
            val before = monitor.ram().availBytes
            val keep = protectedPackages(keepPackage)
            val recent = if (mode.sparesRecentApps) recentlyUsed(30) else null
            val targets = AppRepository(ctx).launchableUserApps()
                .map { it.packageName }
                .filter { it !in keep && (recent == null || it !in recent) }
            for (pkg in targets) {
                try {
                    am.killBackgroundProcesses(pkg)
                } catch (e: SecurityException) {
                    // Not allowed for this package: skip.
                }
            }
            val cache = cleanOwnCache()
            delay(900) // give the system a moment to reclaim memory
            val after = monitor.ram().availBytes
            val freed = (after - before).coerceAtLeast(0)
            Prefs.recordBoost(ctx, freed)
            BoostResult(
                appsTargeted = targets.size,
                freedBytes = freed,
                cacheBytes = cache,
                usageAccessMissing = mode.sparesRecentApps && recent == null
            )
        }

    private fun protectedPackages(keepPackage: String?): Set<String> {
        val s = HashSet<String>()
        s += ctx.packageName
        keepPackage?.let { s += it }
        s += Prefs.protectedApps(ctx)
        val home = ctx.packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName
        home?.let { s += it }
        Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.substringBefore('/')?.let { s += it }
        return s
    }

    private fun recentlyUsed(minutes: Int): Set<String>? {
        if (!UsageAccess.granted(ctx)) return null
        val usm = ctx.getSystemService(UsageStatsManager::class.java) ?: return null
        val now = System.currentTimeMillis()
        val from = now - minutes * 60_000L
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 24 * 3_600_000L, now)
            ?: return null
        return stats.filter { it.lastTimeUsed >= from }.map { it.packageName }.toSet()
    }

    /** Deletes only this app's own cache directories. Returns bytes freed. */
    fun cleanOwnCache(): Long {
        var freed = 0L
        listOfNotNull(ctx.cacheDir, ctx.externalCacheDir).forEach { dir ->
            dir.listFiles()?.forEach { f ->
                freed += sizeOf(f)
                f.deleteRecursively()
            }
        }
        return freed
    }

    private fun sizeOf(f: File): Long =
        if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}
