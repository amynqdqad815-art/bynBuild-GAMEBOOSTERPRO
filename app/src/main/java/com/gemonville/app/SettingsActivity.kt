package com.gemonville.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.switchmaterial.SwitchMaterial

class SettingsActivity : AppCompatActivity() {

    private lateinit var swFloat: SwitchMaterial

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        val p = Prefs.of(this)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        val swDark = findViewById<SwitchMaterial>(R.id.swDark)
        swDark.isChecked = p.getBoolean("dark", false)
        swDark.setOnCheckedChangeListener { _, c ->
            p.edit().putBoolean("dark", c).apply()
            AppCompatDelegate.setDefaultNightMode(
                if (c) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }

        swFloat = findViewById(R.id.swFloat)
        swFloat.setOnClickListener {
            if (swFloat.isChecked) {
                if (Settings.canDrawOverlays(this)) {
                    OverlayService.start(this)
                } else {
                    swFloat.isChecked = false
                    Toast.makeText(this, R.string.permission_needed, Toast.LENGTH_LONG).show()
                    startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    )
                }
            } else {
                OverlayService.stop(this)
            }
        }

        val group = findViewById<RadioGroup>(R.id.radioInterval)
        when (Prefs.interval(this)) {
            2000L -> findViewById<RadioButton>(R.id.r2).isChecked = true
            5000L -> findViewById<RadioButton>(R.id.r5).isChecked = true
            else -> findViewById<RadioButton>(R.id.r1).isChecked = true
        }
        group.setOnCheckedChangeListener { _, id ->
            Prefs.setInterval(
                this,
                when (id) {
                    R.id.r2 -> 2000L
                    R.id.r5 -> 5000L
                    else -> 1000L
                }
            )
        }

        findViewById<View>(R.id.btnOverlayPerm).setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        }
        findViewById<View>(R.id.btnAppSettings).setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            )
        }

        findViewById<TextView>(R.id.aboutText).text = getString(R.string.about_fmt, "1.0")

        AdsManager.initialize(this, onSuccess = { AdsManager.loadRewarded() }, onError = { })
        findViewById<View>(R.id.btnSupport).setOnClickListener {
            AdsManager.showRewarded(
                this,
                onReward = { toast(R.string.reward_thanks) },
                onClose = { },
                onError = { toast(R.string.ad_not_ready) }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        swFloat.isChecked = OverlayService.running
    }

    private fun toast(res: Int) = runOnUiThread {
        Toast.makeText(this, res, Toast.LENGTH_SHORT).show()
    }
}
