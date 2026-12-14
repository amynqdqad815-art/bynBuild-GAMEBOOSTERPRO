package com.gamebooster.pro.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.min

/** Animated 270° arc gauge. Colour shifts from neon blue to amber to red as the value rises. */
class GaugeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var title: String = ""
        set(value) {
            field = value
            invalidate()
        }

    private var shown = 0f
    private var hasValue = false
    private var text = "--"
    private var animator: ValueAnimator? = null
    private val oval = RectF()

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#1B2540")
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#8FA3C7")
        textAlign = Paint.Align.CENTER
    }

    /** percent: 0..100, or null when the value is unavailable. */
    fun setValue(percent: Float?, label: String) {
        text = label
        hasValue = percent != null
        val target = (percent ?: 0f).coerceIn(0f, 100f)
        animator?.cancel()
        animator = ValueAnimator.ofFloat(shown, target).apply {
            duration = 600
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                shown = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        invalidate()
    }

    private fun colorFor(v: Float): Int = when {
        v < 60f -> Color.parseColor("#00E5FF")
        v < 85f -> Color.parseColor("#FFC400")
        else -> Color.parseColor("#FF1744")
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val size = min(width, height).toFloat()
        val stroke = size * 0.09f
        track.strokeWidth = stroke
        arc.strokeWidth = stroke
        val left = (width - size) / 2f + stroke / 2f
        val top = (height - size) / 2f + stroke / 2f
        oval.set(left, top, left + size - stroke, top + size - stroke)
        canvas.drawArc(oval, 135f, 270f, false, track)
        if (hasValue && shown > 0.5f) {
            arc.color = colorFor(shown)
            canvas.drawArc(oval, 135f, 270f * shown / 100f, false, arc)
        }
        valuePaint.textSize = size * 0.2f
        titlePaint.textSize = size * 0.12f
        val cx = width / 2f
        val cy = height / 2f
        canvas.drawText(text, cx, cy + valuePaint.textSize * 0.1f, valuePaint)
        canvas.drawText(title, cx, cy + valuePaint.textSize * 0.1f + titlePaint.textSize * 1.6f, titlePaint)
    }
}
