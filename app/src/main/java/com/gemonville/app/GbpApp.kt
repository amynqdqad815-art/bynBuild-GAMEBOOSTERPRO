package com.gemonville.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class GbpApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val dark = Prefs.of(this).getBoolean("dark", false)
        AppCompatDelegate.setDefaultNightMode(
            if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
    }
}
