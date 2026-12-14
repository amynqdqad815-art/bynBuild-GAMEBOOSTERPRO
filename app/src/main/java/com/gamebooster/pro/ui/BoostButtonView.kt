package com.gamebooster.pro.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.min

/** Big neon BOOST button: pulsing glow rings, and a rotating arc while a boost is running. */
class BoostButtonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var label: String = "BOOST NOW"
        set(value) {
            field = value
            invalidate()
        }

    var boosting: Boolean = false
        set(value) {
            field = value
            if (isAttachedToWindow) {
                if (value) spinAnim.start() else spinAnim.cancel()
            }
            invalidate()
        }

    private val neon = Color.parseColor("#00E5FF")
    private val density = resources.displayMetrics.density
    private var pulse = 0f
    private var spin = 0f
    private var cx = 0f
    private var cy = 0f
    private var radius = 0f
    private val rect = RectF()

    private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#2979FF")
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setShadowLayer(12f, 0f, 0f, neon)
    }

    private val pulseAnim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2200
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            pulse = it.animatedValue as Float
            invalidate()
        }
    }
    private val spinAnim = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 900
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            spin = it.animatedValue as Float
            invalidate()
        }
    }

    init {
        isClickable = true
        isFocusable = true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        pulseAnim.start()
        if (boosting) spinAnim.start()
    }

    override fun onDetachedFromWindow() {
        pulseAnim.cancel()
        spinAnim.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        cx = w / 2f
        cy = h / 2f
        radius = min(w, h) / 2f * 0.62f
        discPaint.shader = RadialGradient(
            cx, cy - radius * 0.2f, radius,
            intArrayOf(Color.parseColor("#1A3C8F"), Color.parseColor("#0A1330")),
            floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawCircle(cx, cy, radius, discPaint)
        for (i in 0..1) {
            val ph = (pulse + i * 0.5f) % 1f
            ringPaint.strokeWidth = 2f * density
            ringPaint.color = neon
            ringPaint.alpha = ((1f - ph) * 110).toInt()
            canvas.drawCircle(cx, cy, radius * (1.02f + 0.4f * ph), ringPaint)
        }
        ringPaint.color = neon
        ringPaint.alpha = 255
        ringPaint.strokeWidth = 4f * density
        canvas.drawCircle(cx, cy, radius, ringPaint)
        if (boosting) {
            arcPaint.strokeWidth = 6f * density
            rect.set(cx - radius * 1.12f, cy - radius * 1.12f, cx + radius * 1.12f, cy + radius * 1.12f)
            canvas.save()
            canvas.rotate(spin, cx, cy)
            canvas.drawArc(rect, 0f, 110f, false, arcPaint)
            canvas.restore()
        }
        textPaint.textSize = radius * 0.26f
        canvas.drawText(label, cx, cy + textPaint.textSize / 3f, textPaint)
    }
}
