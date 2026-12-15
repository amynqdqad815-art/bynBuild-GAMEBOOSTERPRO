package com.gemonville.app

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class NetworkActivity : AppCompatActivity() {

    private lateinit var wifiText: TextView
    private lateinit var resultText: TextView
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_network)
        wifiText = findViewById(R.id.wifiText)
        resultText = findViewById(R.id.resultText)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnPing).setOnClickListener { runPing() }
        findViewById<View>(R.id.btnSpeed).setOnClickListener { runSpeed() }
        findViewById<View>(R.id.btnWifiSettings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
        }
    }

    override fun onResume() {
        super.onResume()
        showWifi()
    }

    @Suppress("DEPRECATION")
    private fun showWifi() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        if (caps == null) {
            wifiText.setText(R.string.wifi_none)
            return
        }
        when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                val i = wm.connectionInfo
                wifiText.text = if (i != null) getString(R.string.wifi_fmt, i.linkSpeed, i.rssi, i.frequency)
                else "Wi-Fi"
            }
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ->
                wifiText.setText(R.string.net_mobile)
            else -> wifiText.setText(R.string.net_other)
        }
    }

    private fun runPing() {
        if (busy) return
        busy = true
        resultText.setText(R.string.testing)
        Thread {
            val r = NetworkTester.ping()
            runOnUiThread {
                busy = false
                resultText.text =
                    if (r.sent == r.lost) getString(R.string.ping_fail)
                    else getString(R.string.ping_fmt, r.min, r.avg, r.max, r.lost, r.sent)
            }
        }.start()
    }

    private fun runSpeed() {
        if (busy) return
        busy = true
        resultText.setText(R.string.testing)
        Thread {
            val mbps = NetworkTester.downloadMbps()
            runOnUiThread {
                busy = false
                resultText.text =
                    if (mbps == null) getString(R.string.speed_fail)
                    else getString(R.string.speed_fmt, mbps)
            }
        }.start()
    }
}
