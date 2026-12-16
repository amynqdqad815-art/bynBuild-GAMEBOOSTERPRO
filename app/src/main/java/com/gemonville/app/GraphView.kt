package com.gemonville.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat

class GraphView @JvmOverloads constructor(c: Context, a: AttributeSet? = null) : View(c, a) {

    private var data: List<Float> = emptyList()
    private val maxPoints = 60

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(c, R.color.gbp_neon)
        strokeWidth = 5f
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val grid = Paint().apply {
        color = ContextCompat.getColor(c, R.color.gbp_stroke)
        strokeWidth = 1.5f
    }

    fun setData(d: List<Float>) {
        data = ArrayList(d)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        for (i in 0..4) {
            val y = h * i / 4f
            canvas.drawLine(0f, y, w, y, grid)
        }
        if (data.size < 2) return
        val step = w / (maxPoints - 1)
        val path = Path()
        val n = data.size
        for (i in 0 until n) {
            val x = w - (n - 1 - i) * step
            val y = h - (data[i].coerceIn(0f, 100f) / 100f) * h
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, line)
    }
}
