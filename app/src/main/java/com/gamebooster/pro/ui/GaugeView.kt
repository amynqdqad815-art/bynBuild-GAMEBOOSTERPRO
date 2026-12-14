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

/**
 * Compact metric card: small caption, large value and a thin progress bar that shifts
 * from cyan to amber to red as the value rises. Draws its own card background.
 */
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

    private val d = resources.displayMetrics.density
    private var shown = 0f
    private var hasValue = false
    private var text = "--"
    private var animator: ValueAnimator? = null
    private val rect = RectF()
    private val bar = RectF()

    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0E1422") }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#1E2742")
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#8B97B5")
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        letterSpacing = 0.1f
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1B2440") }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)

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
        v < 60f -> Color.parseColor("#19D3FF")
        v < 85f -> Color.parseColor("#FBBF24")
        else -> Color.parseColor("#F87171")
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        borderPaint.strokeWidth = d
        rect.set(d, d, w - d, h - d)
        canvas.drawRoundRect(rect, 16f * d, 16f * d, cardPaint)
        canvas.drawRoundRect(rect, 16f * d, 16f * d, borderPaint)

        val pad = 14f * d
        val avail = w - 2f * pad
        val align = if (rtl) Paint.Align.RIGHT else Paint.Align.LEFT
        val x = if (rtl) w - pad else pad
        titlePaint.textAlign = align
        titlePaint.textSize = 10.5f * d
        canvas.drawText(title.uppercase(), x, pad + 10.5f * d, titlePaint)

        valuePaint.textAlign = align
        valuePaint.color = if (hasValue) Color.parseColor("#EAF0FF") else Color.parseColor("#5C6788")
        var size = 22f * d
        valuePaint.textSize = size
        val tw = valuePaint.measureText(text)
        if (tw > avail) {
            size *= avail / tw
            valuePaint.textSize = size
        }
        canvas.drawText(text, x, pad + 10.5f * d + 10f * d + size * 0.8f, valuePaint)

        val barH = 4f * d
        val top = h - pad - barH
        bar.set(pad, top, w - pad, top + barH)
        canvas.drawRoundRect(bar, barH / 2f, barH / 2f, trackPaint)
        if (hasValue && shown > 0.5f) {
            val fw = avail * shown / 100f
            if (rtl) bar.set(w - pad - fw, top, w - pad, top + barH) else bar.set(pad, top, pad + fw, top + barH)
            barPaint.color = colorFor(shown)
            canvas.drawRoundRect(bar, barH / 2f, barH / 2f, barPaint)
        }
    }
}
