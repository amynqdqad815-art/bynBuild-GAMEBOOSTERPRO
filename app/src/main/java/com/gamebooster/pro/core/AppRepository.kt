package com.gamebooster.pro.core

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.os.Build

data class AppEntry(
    val packageName: String,
    val label: String,
    val icon: Drawable,
    val isGame: Boolean,
    val autoGame: Boolean
)

/** Lists launchable apps (uses a <queries> LAUNCHER intent, so no QUERY_ALL_PACKAGES permission). */
class AppRepository(private val ctx: Context) {
    private val pm = ctx.packageManager

    @Suppress("DEPRECATION")
    private fun launchables(): List<ResolveInfo> =
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)

    /** Installed, launchable, non-system apps except this one. */
    fun launchableUserApps(): List<ApplicationInfo> = launchables()
        .mapNotNull { it.activityInfo?.applicationInfo }
        .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != ctx.packageName }
        .distinctBy { it.packageName }

    @Suppress("DEPRECATION")
    private fun autoGame(ai: ApplicationInfo): Boolean {
        if (Build.VERSION.SDK_INT >= 26 && ai.category == ApplicationInfo.CATEGORY_GAME) return true
        return (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0
    }

    /** Package names of apps detected as games (or marked manually). Lightweight: no icons loaded. */
    fun gamePackages(manual: Set<String>): Set<String> = launchables()
        .mapNotNull { it.activityInfo?.applicationInfo }
        .filter { it.packageName != ctx.packageName && (autoGame(it) || it.packageName in manual) }
        .map { it.packageName }
        .toSet()

    fun loadApps(showAll: Boolean, manual: Set<String>): List<AppEntry> {
        val out = LinkedHashMap<String, AppEntry>()
        for (ri in launchables()) {
            val ai = ri.activityInfo?.applicationInfo ?: continue
            if (ai.packageName == ctx.packageName || out.containsKey(ai.packageName)) continue
            val auto = autoGame(ai)
            val isGame = auto || ai.packageName in manual
            if (!showAll && !isGame) continue
            out[ai.packageName] = AppEntry(ai.packageName, ri.loadLabel(pm).toString(), ri.loadIcon(pm), isGame, auto)
        }
        return out.values.sortedBy { it.label.lowercase() }
    }
}
