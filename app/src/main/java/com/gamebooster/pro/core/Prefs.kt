package com.gamebooster.pro.core

import android.content.Context

/** Small wrapper around SharedPreferences for user settings. */
object Prefs {
    private const val FILE = "gbp_prefs"
    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun getMode(c: Context): BoostMode = BoostMode.from(sp(c).getString("mode", null))
    fun setMode(c: Context, m: BoostMode) = sp(c).edit().putString("mode", m.id).apply()

    fun protectedApps(c: Context): Set<String> =
        sp(c).getStringSet("protected", emptySet())?.toSet() ?: emptySet()

    fun setProtectedApps(c: Context, s: Set<String>) =
        sp(c).edit().putStringSet("protected", HashSet(s)).apply()

    fun manualGames(c: Context): Set<String> =
        sp(c).getStringSet("manual_games", emptySet())?.toSet() ?: emptySet()

    fun setManualGames(c: Context, s: Set<String>) =
        sp(c).edit().putStringSet("manual_games", HashSet(s)).apply()

    fun usagePrompted(c: Context): Boolean = sp(c).getBoolean("usage_prompted", false)
    fun setUsagePrompted(c: Context) = sp(c).edit().putBoolean("usage_prompted", true).apply()

    // Game assistant (floating monitor) state
    fun assistant(c: Context): Boolean = sp(c).getBoolean("assistant", false)
    fun setAssistant(c: Context, v: Boolean) = sp(c).edit().putBoolean("assistant", v).apply()
    fun overlayRight(c: Context): Boolean = sp(c).getBoolean("ov_right", false)
    fun setOverlayRight(c: Context, v: Boolean) = sp(c).edit().putBoolean("ov_right", v).apply()
    fun overlayY(c: Context): Int = sp(c).getInt("ov_y", 220)
    fun setOverlayY(c: Context, y: Int) = sp(c).edit().putInt("ov_y", y).apply()

    // Boost circle shown over a game when it opens
    fun splash(c: Context): Boolean = sp(c).getBoolean("splash", true)
    fun setSplash(c: Context, v: Boolean) = sp(c).edit().putBoolean("splash", v).apply()

    // Lifetime statistics
    fun boostCount(c: Context): Int = sp(c).getInt("boost_count", 0)
    fun totalFreed(c: Context): Long = sp(c).getLong("total_freed", 0L)
    fun recordBoost(c: Context, freed: Long) {
        sp(c).edit()
            .putInt("boost_count", boostCount(c) + 1)
            .putLong("total_freed", totalFreed(c) + freed)
            .apply()
    }
}
