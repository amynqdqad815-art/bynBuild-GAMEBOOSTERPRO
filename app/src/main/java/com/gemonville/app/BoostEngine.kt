package com.gemonville.app

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo

/**
 * التسريع الحقيقي المسموح به: طلب إنهاء عمليات خلفية لتطبيقات المستخدم
 * (killBackgroundProcesses) مع استثناء الألعاب. لا يغيّر CPU/GPU.
 */
object BoostEngine {

    data class Report(
        val availBefore: Long,
        val availAfter: Long,
        val scanned: Int,
        val cleaned: Int
    ) {
        val freed: Long get() = maxOf(0L, availAfter - availBefore)
    }

    /** يُستدعى من خيط خلفي (يستغرق ~1.5 ثانية). */
    fun run(ctx: Context, protect: Set<String>): Report {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val pm = ctx.packageManager

        val before = SystemMonitor.ram(ctx).avail

        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }

        val targets = apps.filter {
            (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 &&
                it.packageName != ctx.packageName &&
                it.packageName !in protect
        }
        for (t in targets) {
            try {
                am.killBackgroundProcesses(t.packageName)
            } catch (e: Exception) { /* تجاهل */ }
        }
        System.gc()
        try { Thread.sleep(1500) } catch (e: InterruptedException) { }

        val after = SystemMonitor.ram(ctx).avail
        return Report(before, after, apps.size, targets.size)
    }
}
