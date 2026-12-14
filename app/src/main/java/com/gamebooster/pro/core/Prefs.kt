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
}
