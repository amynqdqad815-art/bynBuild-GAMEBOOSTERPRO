package com.gamebooster.pro.core

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context

/** Detects the app currently in the foreground using UsageStats events (needs Usage access). */
class ForegroundDetector(ctx: Context) {
    private val usm = ctx.getSystemService(UsageStatsManager::class.java)
    private var last: String? = null
    private var since = 0L

    @Suppress("DEPRECATION")
    fun current(): String? {
        val u = usm ?: return null
        val now = System.currentTimeMillis()
        val from = if (since == 0L) now - 6 * 3_600_000L else since - 1500L
        val events = u.queryEvents(from, now) ?: return last
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            when (e.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> last = e.packageName
                UsageEvents.Event.MOVE_TO_BACKGROUND -> if (e.packageName == last) last = null
            }
        }
        since = now
        return last
    }
}
