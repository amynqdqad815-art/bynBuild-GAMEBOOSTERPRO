package com.gemonville.app

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class VpnActivity : AppCompatActivity() {

    companion object {
        fun isVpnActive(ctx: Context): Boolean {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
            return caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        }
    }

    private lateinit var status: TextView
    private lateinit var result: TextView
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_vpn)
        status = findViewById(R.id.vpnStatus)
        result = findViewById(R.id.vpnResult)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnVpnSettings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_VPN_SETTINGS))
        }
        findViewById<View>(R.id.btnVpnPing).setOnClickListener { ping() }
    }

    override fun onResume() {
        super.onResume()
        status.setText(if (isVpnActive(this)) R.string.vpn_status_on else R.string.vpn_status_off)
    }

    private fun ping() {
        if (busy) return
        busy = true
        result.setText(R.string.testing)
        Thread {
            val ms = NetworkTester.pingOnce()
            runOnUiThread {
                busy = false
                result.text = if (ms == null) getString(R.string.ping_fail)
                else getString(R.string.vpn_ping_fmt, ms)
            }
        }.start()
    }
}
