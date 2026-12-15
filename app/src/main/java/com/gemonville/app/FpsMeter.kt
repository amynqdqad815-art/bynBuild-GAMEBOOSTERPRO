package com.gemonville.app

import android.view.Choreographer

/** يقيس معدل إطارات واجهة هذا التطبيق فقط. FPS الألعاب الأخرى غير متاح لتطبيق عادي. */
class FpsMeter : Choreographer.FrameCallback {
    @Volatile var fps: Int = 0
        private set
    private var frames = 0
    private var last = 0L
    private var running = false

    fun start() {
        if (running) return
        running = true
        frames = 0
        last = System.nanoTime()
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        frames++
        val now = System.nanoTime()
        if (now - last >= 1_000_000_000L) {
            fps = Math.round(frames * 1_000_000_000.0 / (now - last)).toInt()
            frames = 0
            last = now
        }
        Choreographer.getInstance().postFrameCallback(this)
    }
}
