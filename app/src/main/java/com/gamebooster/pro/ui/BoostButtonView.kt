package com.gamebooster.pro.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Hero control: a ring that shows current RAM usage, a ring of ticks with a light sweeping around
 * while boosting, and a calm centre disc with a bolt and the label.
 */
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

    /** Current RAM usage 0..1, shown as the progress ring. */
    var level: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    private val d = resources.displayMetrics.density
    private val accent = Color.parseColor("#19D3FF")
    private val violet = Color.parseColor("#8B5CF6")
    private var cx = 0f
    private var cy = 0f
    private var radius = 0f
    private var pulse = 0f
    private var spin = 0f
    private val oval = RectF()
    private val boltPath = Path()

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#1A2238")
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val discBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#26FFFFFF")
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EAF0FF")
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        letterSpacing = 0.12f
    }

    private val pulseAnim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 3000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            pulse = it.animatedValue as Float
            invalidate()
        }
    }
    private val spinAnim = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 1400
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

    override fun setPressed(pressed: Boolean) {
        super.setPressed(pressed)
        val s = if (pressed) 0.97f else 1f
        animate().scaleX(s).scaleY(s).setDuration(120).start()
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
        val s = min(w, h).toFloat()
        cx = w / 2f
        cy = h / 2f
        radius = s * 0.38f
        glowPaint.shader = RadialGradient(
            cx, cy, radius * 1.35f,
            intArrayOf(Color.parseColor("#3319D3FF"), Color.parseColor("#00000000")),
            floatArrayOf(0.55f, 1f), Shader.TileMode.CLAMP
        )
        discPaint.shader = RadialGradient(
            cx, cy - radius * 0.3f, radius,
            intArrayOf(Color.parseColor("#17203A"), Color.parseColor("#0A0F1B")),
            floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
        )
        val sweep = SweepGradient(cx, cy, intArrayOf(accent, violet), floatArrayOf(0f, 1f))
        val m = Matrix()
        m.setRotate(-90f, cx, cy)
        sweep.setLocalMatrix(m)
        arcPaint.shader = sweep

        val bh = radius * 0.46f
        val top = cy - radius * 0.52f
        val pts = floatArrayOf(0.60f, 0f, 0.20f, 0.55f, 0.48f, 0.55f, 0.38f, 1f, 0.82f, 0.40f, 0.54f, 0.40f, 0.70f, 0f)
        boltPath.reset()
        var i = 0
        while (i < pts.size) {
            val x = cx + (pts[i] - 0.5f) * bh * 0.9f
            val y = top + pts[i + 1] * bh
            if (i == 0) boltPath.moveTo(x, y) else boltPath.lineTo(x, y)
            i += 2
        }
        boltPath.close()
    }

    override fun onDraw(canvas: Canvas) {
        if (radius <= 0f) return
        val breathe = sin(pulse * 2f * PI.toFloat())

        // soft breathing glow
        glowPaint.alpha = (200 + 55 * breathe).toInt().coerceIn(0, 255)
        canvas.drawCircle(cx, cy, radius * 1.35f, glowPaint)

        // tick ring, with a light sweeping around while boosting
        val n = 72
        val inner = radius + 10f * d
        tickPaint.strokeWidth = 1.6f * d
        for (i in 0 until n) {
            val ang = i * 360f / n
            var bright = 0f
            if (boosting) {
                val diff = (((spin - ang) % 360f) + 360f) % 360f
                if (diff < 110f) bright = 1f - diff / 110f
            }
            if (bright > 0.02f) {
                tickPaint.color = accent
                tickPaint.alpha = (60 + 195 * bright).toInt()
            } else {
                tickPaint.color = Color.WHITE
                tickPaint.alpha = 40
            }
            val len = (5f + 5f * bright) * d
            canvas.save()
            canvas.rotate(ang, cx, cy)
            canvas.drawLine(cx, cy - inner, cx, cy - inner - len, tickPaint)
            canvas.restore()
        }

        // RAM ring
        trackPaint.strokeWidth = 8f * d
        canvas.drawCircle(cx, cy, radius, trackPaint)
        if (level > 0.005f) {
            arcPaint.strokeWidth = 8f * d
            oval.set(cx - radius, cy - radius, cx + radius, cy + radius)
            canvas.drawArc(oval, -90f, 360f * level, false, arcPaint)
        }

        // centre disc
        val dr = radius - 14f * d
        canvas.drawCircle(cx, cy, dr, discPaint)
        discBorder.strokeWidth = d
        canvas.drawCircle(cx, cy, dr, discBorder)

        // bolt + label
        boltPaint.alpha = if (boosting) (180 + 75 * breathe).toInt().coerceIn(0, 255) else 255
        canvas.drawPath(boltPath, boltPaint)
        textPaint.textSize = radius * 0.15f
        canvas.drawText(label, cx, cy + radius * 0.42f, textPaint)
    }
}
