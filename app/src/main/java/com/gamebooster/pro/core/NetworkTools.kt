package com.gamebooster.pro.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.abs

object NetType {
    const val NONE = 0
    const val WIFI = 1
    const val MOBILE = 2
    const val ETHERNET = 3
    const val OTHER = 4
}

data class NetInfo(val type: Int, val downMbps: Double, val upMbps: Double, val wifiRssi: Int?)

data class LatencyResult(val host: String, val avgMs: Double, val jitterMs: Double, val lossPercent: Int)

/** Read-only network diagnostics. Nothing here changes system settings or bypasses any limit. */
class NetworkTools(private val ctx: Context) {

    @Suppress("DEPRECATION")
    fun info(): NetInfo {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val net = cm.activeNetwork ?: return NetInfo(NetType.NONE, 0.0, 0.0, null)
        val caps = cm.getNetworkCapabilities(net) ?: return NetInfo(NetType.NONE, 0.0, 0.0, null)
        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetType.MOBILE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetType.ETHERNET
            else -> NetType.OTHER
        }
        var rssi: Int? = null
        if (type == NetType.WIFI) {
            try {
                val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                val v = wm.connectionInfo?.rssi
                if (v != null && v in -126..0) rssi = v
            } catch (e: Exception) {
                rssi = null
            }
        }
        return NetInfo(
            type,
            caps.linkDownstreamBandwidthKbps / 1000.0,
            caps.linkUpstreamBandwidthKbps / 1000.0,
            rssi
        )
    }

    /** Measures TCP connect time to public DNS servers (several samples) to estimate latency/jitter/loss. */
    suspend fun latency(count: Int = 8): LatencyResult = withContext(Dispatchers.IO) {
        val targets = listOf("1.1.1.1" to 443, "8.8.8.8" to 443)
        var last = LatencyResult(targets[0].first, 0.0, 0.0, 100)
        for ((host, port) in targets) {
            val times = ArrayList<Double>()
            var lost = 0
            repeat(count) {
                val t0 = System.nanoTime()
                try {
                    Socket().use { it.connect(InetSocketAddress(host, port), 1500) }
                    times.add((System.nanoTime() - t0) / 1_000_000.0)
                } catch (e: Exception) {
                    lost++
                }
                delay(150)
            }
            val jitter = if (times.size < 2) 0.0 else
                times.zipWithNext { a, b -> abs(b - a) }.average()
            last = LatencyResult(
                host,
                if (times.isEmpty()) 0.0 else times.average(),
                jitter,
                lost * 100 / count
            )
            if (times.isNotEmpty()) return@withContext last
        }
        last
    }
}
