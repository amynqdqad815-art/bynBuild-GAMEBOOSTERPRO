package com.gemonville.app

import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

object NetworkTester {

    /** عينة Ping واحدة (زمن اتصال TCP بالملي ثانية) أو null عند الفشل. */
    fun pingOnce(host: String = "8.8.8.8", port: Int = 53): Long? {
        val s = Socket()
        val t = System.nanoTime()
        return try {
            s.connect(InetSocketAddress(host, port), 2000)
            (System.nanoTime() - t) / 1_000_000
        } catch (e: Exception) {
            null
        } finally {
            try { s.close() } catch (e: Exception) { }
        }
    }

    data class PingResult(val min: Long, val avg: Long, val max: Long, val sent: Int, val lost: Int)

    /** قياس زمن اتصال TCP (لا يغيّر الاتصال، قياس فقط). يُستدعى من خيط خلفي. */
    fun ping(host: String = "8.8.8.8", port: Int = 53, count: Int = 6): PingResult {
        val times = ArrayList<Long>()
        var lost = 0
        for (i in 0 until count) {
            val s = Socket()
            val t = System.nanoTime()
            try {
                s.connect(InetSocketAddress(host, port), 2000)
                times.add((System.nanoTime() - t) / 1_000_000)
            } catch (e: Exception) {
                lost++
            } finally {
                try { s.close() } catch (e: Exception) { }
            }
            try { Thread.sleep(200) } catch (e: InterruptedException) { }
        }
        return if (times.isEmpty()) PingResult(0, 0, 0, count, lost)
        else PingResult(times.min(), times.sum() / times.size, times.max(), count, lost)
    }

    /** اختبار سرعة تنزيل مبسّط (حتى 8 ثوانٍ). يعيد null عند الفشل. */
    fun downloadMbps(maxMs: Long = 8000): Double? {
        var conn: HttpURLConnection? = null
        return try {
            conn = URL("https://speed.cloudflare.com/__down?bytes=25000000").openConnection() as HttpURLConnection
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            val input = conn.inputStream
            val buf = ByteArray(32 * 1024)
            var total = 0L
            val start = System.nanoTime()
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if ((System.nanoTime() - start) / 1_000_000 >= maxMs) break
            }
            val sec = (System.nanoTime() - start) / 1e9
            if (total == 0L || sec <= 0.0) null else total * 8 / 1e6 / sec
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
