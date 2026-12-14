package com.gamebooster.pro

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.gamebooster.pro.core.LatencyResult
import com.gamebooster.pro.core.NetInfo
import com.gamebooster.pro.core.NetType
import com.gamebooster.pro.core.NetworkTools
import com.gamebooster.pro.databinding.ActivityNetworkBinding
import kotlinx.coroutines.launch

class NetworkActivity : AppCompatActivity() {
    private lateinit var b: ActivityNetworkBinding
    private lateinit var tools: NetworkTools

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityNetworkBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.btnBack.setOnClickListener { finish() }
        tools = NetworkTools(this)
        b.tvTips.setText(R.string.tips_body)
        b.tvDisclaimer.setText(R.string.network_disclaimer)
        b.btnTest.setOnClickListener { runTest() }
        b.btnWifiSettings.setOnClickListener { open(Settings.ACTION_WIFI_SETTINGS) }
        b.btnMobileSettings.setOnClickListener { open(Settings.ACTION_WIRELESS_SETTINGS) }
    }

    override fun onResume() {
        super.onResume()
        showInfo()
    }

    private fun open(action: String) {
        try {
            startActivity(Intent(action))
        } catch (e: Exception) {
            Toast.makeText(this, R.string.launch_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showInfo(): NetInfo {
        val info = tools.info()
        val typeName = when (info.type) {
            NetType.WIFI -> R.string.net_wifi
            NetType.MOBILE -> R.string.net_mobile
            NetType.ETHERNET -> R.string.net_ethernet
            NetType.OTHER -> R.string.net_other
            else -> R.string.net_none
        }
        b.tvNetType.text =
            if (info.type == NetType.NONE) getString(R.string.net_none)
            else getString(R.string.net_type, getString(typeName))
        if (info.type == NetType.NONE) {
            b.tvNetSpeed.visibility = View.GONE
        } else {
            b.tvNetSpeed.visibility = View.VISIBLE
            b.tvNetSpeed.text = getString(R.string.net_speed, info.downMbps, info.upMbps)
        }
        val rssi = info.wifiRssi
        if (rssi != null) {
            val q = when {
                rssi >= -60 -> R.string.signal_strong
                rssi >= -75 -> R.string.signal_ok
                else -> R.string.signal_weak
            }
            b.tvWifi.visibility = View.VISIBLE
            b.tvWifi.text = getString(R.string.wifi_signal, rssi, getString(q))
        } else {
            b.tvWifi.visibility = View.GONE
        }
        return info
    }

    private fun runTest() {
        b.btnTest.isEnabled = false
        b.progress.visibility = View.VISIBLE
        b.tvLatency.text = getString(R.string.testing)
        b.tvJitter.text = ""
        b.tvQuality.text = ""
        lifecycleScope.launch {
            val info = showInfo()
            if (info.type == NetType.NONE) {
                b.tvLatency.text = getString(R.string.net_none)
            } else {
                val r = tools.latency()
                showLatency(r)
            }
            b.progress.visibility = View.GONE
            b.btnTest.isEnabled = true
        }
    }

    private fun showLatency(r: LatencyResult) {
        if (r.lossPercent >= 100) {
            b.tvLatency.text = getString(R.string.latency_failed)
            return
        }
        b.tvLatency.text = getString(R.string.latency_line, r.host, r.avgMs)
        b.tvJitter.text = getString(R.string.jitter_line, r.jitterMs, r.lossPercent)
        val q = when {
            r.lossPercent == 0 && r.avgMs < 40 && r.jitterMs < 10 -> R.string.q_excellent
            r.lossPercent <= 5 && r.avgMs < 80 && r.jitterMs < 25 -> R.string.q_good
            r.lossPercent <= 15 && r.avgMs < 150 -> R.string.q_fair
            else -> R.string.q_poor
        }
        b.tvQuality.text = getString(R.string.quality_line, getString(q))
    }
}
