package com.gamebooster.pro.core

import android.view.Choreographer
import kotlin.math.roundToInt

/**
 * Counts frames delivered by Choreographer for THIS process' own window (screen refresh pacing).
 * Android does not allow reading the FPS of other apps/games without root.
 */
class FpsMonitor(
    refreshHz: Float,
    private val onUpdate: (fps: Int, dropped: Int) -> Unit
) : Choreographer.FrameCallback {
    private val frameMs = 1000.0 / (if (refreshHz > 1f) refreshHz else 60f)
    private var running = false
    private var last = 0L
    private var windowStart = 0L
    private var frames = 0
    private var dropped = 0

    fun start() {
        if (running) return
        running = true
        last = 0L
        windowStart = 0L
        frames = 0
        dropped = 0
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        if (windowStart == 0L) windowStart = frameTimeNanos
        frames++
        if (last != 0L && (frameTimeNanos - last) / 1_000_000.0 > frameMs * 1.5) dropped++
        last = frameTimeNanos
        val elapsed = frameTimeNanos - windowStart
        if (elapsed >= 1_000_000_000L) {
            onUpdate((frames * 1_000_000_000.0 / elapsed).roundToInt(), dropped)
            frames = 0
            dropped = 0
            windowStart = frameTimeNanos
        }
        Choreographer.getInstance().postFrameCallback(this)
    }
}
