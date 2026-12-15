package com.gemonville.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat

class ArcGaugeView @JvmOverloads constructor(c: Context, a: AttributeSet? = null) : View(c, a) {

    private var progress = 0
    private var label = ""
    private val d = resources.displayMetrics.density
    private val rect = RectF()

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 7 * d
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(c, R.color.gbp_stroke)
    }
    private val fg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 7 * d
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(c, R.color.gbp_neon)
    }
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 15 * d
        typeface = Typeface.DEFAULT_BOLD
        color = ContextCompat.getColor(c, R.color.gbp_text)
    }

    fun set(p: Int, text: String) {
        progress = p.coerceIn(0, 100)
        label = text
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val pad = bg.strokeWidth
        rect.set(pad, pad, width - pad, height - pad)
        canvas.drawArc(rect, 135f, 270f, false, bg)
        canvas.drawArc(rect, 135f, 270f * progress / 100f, false, fg)
        val cy = height / 2f - (tp.ascent() + tp.descent()) / 2f
        canvas.drawText(label, width / 2f, cy, tp)
    }
}
