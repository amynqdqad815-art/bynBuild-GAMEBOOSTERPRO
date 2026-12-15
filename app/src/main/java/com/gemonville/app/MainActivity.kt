package com.gemonville.app

import android.os.Bundle
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var btnRewarded: Button
    private lateinit var btnInterstitial: Button
    private lateinit var bannerContainer: FrameLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        btnRewarded = findViewById(R.id.btnRewarded)
        btnInterstitial = findViewById(R.id.btnInterstitial)
        bannerContainer = findViewById(R.id.bannerContainer)

        AdsManager.initialize(
            this,
            onSuccess = {
                runOnUiThread {
                    statusText.text = "Unity Ads جاهز ✅ (testMode=${AdsManager.TEST_MODE})"
                    AdsManager.loadRewarded(onLoaded = { runOnUiThread { btnRewarded.isEnabled = true } })
                    AdsManager.loadInterstitial(onLoaded = { runOnUiThread { btnInterstitial.isEnabled = true } })
                    AdsManager.showBanner(this, bannerContainer) { toast(it) }
                }
            },
            onError = { runOnUiThread { statusText.text = "فشلت التهيئة: $it" } }
        )

        btnRewarded.setOnClickListener {
            AdsManager.showRewarded(
                this,
                onReward = { toast("🎁 تم منح المكافأة!") },
                onClose = { btnRewarded.isEnabled = false },
                onError = { toast(it) }
            )
        }

        btnInterstitial.setOnClickListener {
            AdsManager.showInterstitial(
                this,
                onClose = { btnInterstitial.isEnabled = false },
                onError = { toast(it) }
            )
        }
    }

    override fun onDestroy() {
        AdsManager.destroyBanner()
        super.onDestroy()
    }

    private fun toast(msg: String) =
        runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
}
