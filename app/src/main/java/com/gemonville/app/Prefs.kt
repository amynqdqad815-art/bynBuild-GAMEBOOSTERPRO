package com.gemonville.app

import android.content.Context

object Prefs {
    fun of(c: Context) = c.getSharedPreferences("gbp", Context.MODE_PRIVATE)
    fun interval(c: Context): Long = of(c).getLong("interval", 1000L)
    fun setInterval(c: Context, v: Long) { of(c).edit().putLong("interval", v).apply() }
}
