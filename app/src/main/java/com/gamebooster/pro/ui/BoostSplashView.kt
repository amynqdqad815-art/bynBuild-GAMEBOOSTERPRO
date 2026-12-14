package com.gamebooster.pro.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * "Game Booster Activated" splash drawn over a game: glowing disc, rocket, two counter-rotating
 * neon rings (blue + purple), radiating particles, a progress ring and a 0-100% counter.
 */
class BoostSplashView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var title: String = "GAME BOOSTER ACTIVATED"
    var progress: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    private class Particle(val a0: Float, val speed: Float, val phase: Float, val size: Float, val color: Int)

    private val d = resources.displayMetrics.density
    private var cx = 0f
    private var cy = 0f
    private var r = 0f
    private val oval = RectF()

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E6070C18") }
    private val ring1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val ring2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#26FFFFFF")
    }
    private val prog = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#00E5FF")
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val emoji = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val pct = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00E5FF")
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        letterSpacing = 0.08f
    }

    private val particles: List<Particle> = run {
        val rnd = Random(7)
        val colors = listOf(Color.parseColor("#00E5FF"), Color.parseColor("#B040FF"), Color.WHITE)
        List(44) {
            Particle(
                rnd.nextFloat() * 6.2832f,
                (rnd.nextFloat() - 0.5f) * 1.6f,
                rnd.nextFloat(),
                1.5f + rnd.nextFloat() * 3f,
                colors[rnd.nextInt(colors.size)]
            )
        }
    }

    private val ticker = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { invalidate() }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ticker.start()
    }

    override fun onDetachedFromWindow() {
        ticker.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val s = min(w, h).toFloat()
        r = s * 0.30f
        cx = w / 2f
        cy = h / 2f - s * 0.04f
        glowPaint.shader = RadialGradient(
            cx, cy, r * 1.7f,
            intArrayOf(Color.parseColor("#6600E5FF"), Color.parseColor("#33B040FF"), Color.parseColor("#00000000")),
            floatArrayOf(0.35f, 0.7f, 1f), Shader.TileMode.CLAMP
        )
        ring1.shader = SweepGradient(
            cx, cy,
            intArrayOf(Color.parseColor("#002979FF"), Color.parseColor("#FF2979FF"), Color.parseColor("#FF00E5FF")),
            floatArrayOf(0f, 0.7f, 1f)
        )
        ring2.shader = SweepGradient(
            cx, cy,
            intArrayOf(Color.parseColor("#00B040FF"), Color.parseColor("#FFB040FF"), Color.parseColor("#FFE040FB")),
            floatArrayOf(0f, 0.7f, 1f)
        )
    }

    override fun onDraw(canvas: Canvas) {
        if (r <= 0f) return
        val t = SystemClock.uptimeMillis() / 1000f

        // pulsing glow + dark disc (keeps text readable over any game)
        val pulse = 1f + 0.06f * sin(t * 3f)
        canvas.save()
        canvas.scale(pulse, pulse, cx, cy)
        canvas.drawCircle(cx, cy, r * 1.7f, glowPaint)
        canvas.restore()
        canvas.drawCircle(cx, cy, r * 0.92f, discPaint)

        // two counter-rotating neon rings: blue/cyan and purple
        ring1.strokeWidth = 6f * d
        ring2.strokeWidth = 5f * d
        canvas.save()
        canvas.rotate((t * 150f) % 360f, cx, cy)
        canvas.drawCircle(cx, cy, r, ring1)
        canvas.restore()
        canvas.save()
        canvas.rotate(-((t * 110f) % 360f), cx, cy)
        canvas.drawCircle(cx, cy, r * 1.13f, ring2)
        canvas.restore()

        // progress ring
        track.strokeWidth = 4f * d
        prog.strokeWidth = 4f * d
        val pr = r * 0.84f
        oval.set(cx - pr, cy - pr, cx + pr, cy + pr)
        canvas.drawArc(oval, 0f, 360f, false, track)
        canvas.drawArc(oval, -90f, 360f * progress, false, prog)

        // radiating particles
        for (p in particles) {
            val life = (t * 0.55f + p.phase) % 1f
            val ang = p.a0 + p.speed * t
            val rad = r * (0.95f + 0.75f * life)
            dot.color = p.color
            dot.alpha = ((1f - life) * 230).toInt()
            canvas.drawCircle(cx + cos(ang) * rad, cy + sin(ang) * rad, p.size * d * (1f - 0.5f * life), dot)
        }

        // rocket (gentle bob)
        emoji.textSize = r * 0.75f
        val bob = sin(t * 3f) * 3f * d
        canvas.drawText("\uD83D\uDE80", cx, cy - r * 0.12f + bob + emoji.textSize * 0.35f, emoji)

        // counter
        pct.textSize = r * 0.30f
        pct.setShadowLayer(10f, 0f, 0f, Color.parseColor("#00E5FF"))
        canvas.drawText("${(progress * 100).toInt().coerceIn(0, 100)}%", cx, cy + r * 0.62f, pct)

        // title under the rings
        titlePaint.textSize = r * 0.14f
        titlePaint.setShadowLayer(8f, 0f, 0f, Color.BLACK)
        canvas.drawText(title, cx, cy + r * 1.13f + r * 0.30f, titlePaint)
    }
}
