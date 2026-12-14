package com.gamebooster.pro.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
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
 * "Game Booster Activated" splash shown over a game: a dark glass disc, a drawn rocket,
 * two thin counter-rotating comet rings (blue and violet), a progress ring with a 0-100% counter
 * and a few fading particles.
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
    private val cyan = Color.parseColor("#19D3FF")
    private val violet = Color.parseColor("#8B5CF6")
    private var cx = 0f
    private var cy = 0f
    private var r = 0f
    private val oval = RectF()

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EB080D18") }
    private val hairline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#1FFFFFFF")
    }
    private val ringA = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val ringB = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#1AFFFFFF")
    }
    private val prog = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pct = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EAF0FF")
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EAF0FF")
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        letterSpacing = 0.2f
    }

    // Rocket, drawn in unit coordinates (height 1, centred on x = 0) so it scales cleanly.
    private val body = Path().apply {
        moveTo(0f, 0f)
        cubicTo(0.22f, 0.18f, 0.26f, 0.45f, 0.20f, 0.80f)
        lineTo(-0.20f, 0.80f)
        cubicTo(-0.26f, 0.45f, -0.22f, 0.18f, 0f, 0f)
        close()
    }
    private val fins = Path().apply {
        moveTo(-0.19f, 0.52f); lineTo(-0.36f, 0.86f); lineTo(-0.19f, 0.80f); close()
        moveTo(0.19f, 0.52f); lineTo(0.36f, 0.86f); lineTo(0.19f, 0.80f); close()
    }
    private val flame = Path()
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, 0f, 0.8f, Color.WHITE, Color.parseColor("#B8C6EA"), Shader.TileMode.CLAMP
        )
    }
    private val finPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = violet }
    private val nozzlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2B3553") }
    private val windowFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0A0F1C") }
    private val windowStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.025f
        color = cyan
    }
    private val flamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0.86f, 0f, 1.25f,
            intArrayOf(cyan, violet, Color.parseColor("#008B5CF6")),
            floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
        )
    }

    private val particles: List<Particle> = run {
        val rnd = Random(11)
        val colors = listOf(cyan, violet, Color.WHITE)
        List(22) {
            Particle(
                rnd.nextFloat() * 6.2832f,
                (rnd.nextFloat() - 0.5f) * 1.2f,
                rnd.nextFloat(),
                1f + rnd.nextFloat() * 1.8f,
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
            cx, cy, r * 1.6f,
            intArrayOf(Color.parseColor("#3319D3FF"), Color.parseColor("#168B5CF6"), Color.parseColor("#00000000")),
            floatArrayOf(0.4f, 0.75f, 1f), Shader.TileMode.CLAMP
        )
        ringA.shader = SweepGradient(
            cx, cy,
            intArrayOf(Color.parseColor("#0019D3FF"), Color.parseColor("#3319D3FF"), Color.parseColor("#FF19D3FF")),
            floatArrayOf(0f, 0.6f, 1f)
        )
        ringB.shader = SweepGradient(
            cx, cy,
            intArrayOf(Color.parseColor("#008B5CF6"), Color.parseColor("#338B5CF6"), Color.parseColor("#FFB794FF")),
            floatArrayOf(0f, 0.6f, 1f)
        )
        val sweep = SweepGradient(cx, cy, intArrayOf(cyan, violet), floatArrayOf(0f, 1f))
        val m = Matrix()
        m.setRotate(-90f, cx, cy)
        sweep.setLocalMatrix(m)
        prog.shader = sweep
    }

    override fun onDraw(canvas: Canvas) {
        if (r <= 0f) return
        val t = SystemClock.uptimeMillis() / 1000f

        // glow + glass disc
        val pulse = 1f + 0.03f * sin(t * 2.4f)
        canvas.save()
        canvas.scale(pulse, pulse, cx, cy)
        canvas.drawCircle(cx, cy, r * 1.6f, glowPaint)
        canvas.restore()
        canvas.drawCircle(cx, cy, r * 0.94f, discPaint)
        hairline.strokeWidth = d
        canvas.drawCircle(cx, cy, r * 0.94f, hairline)
        canvas.drawCircle(cx, cy, r * 1.10f, hairline)

        // two thin comet rings turning in opposite directions
        ringA.strokeWidth = 2.5f * d
        ringB.strokeWidth = 2f * d
        canvas.save()
        canvas.rotate((t * 140f) % 360f, cx, cy)
        canvas.drawCircle(cx, cy, r * 1.10f, ringA)
        canvas.restore()
        canvas.save()
        canvas.rotate(-((t * 95f) % 360f), cx, cy)
        canvas.drawCircle(cx, cy, r * 1.0f, ringB)
        canvas.restore()

        // progress ring with a bright tip
        val pr = r * 0.80f
        track.strokeWidth = 3f * d
        prog.strokeWidth = 3f * d
        oval.set(cx - pr, cy - pr, cx + pr, cy + pr)
        canvas.drawArc(oval, 0f, 360f, false, track)
        if (progress > 0.002f) {
            canvas.drawArc(oval, -90f, 360f * progress, false, prog)
            val a = Math.toRadians((-90f + 360f * progress).toDouble())
            val px = cx + (pr * cos(a)).toFloat()
            val py = cy + (pr * sin(a)).toFloat()
            dot.color = cyan
            dot.alpha = 70
            canvas.drawCircle(px, py, 7f * d, dot)
            dot.alpha = 255
            canvas.drawCircle(px, py, 3.2f * d, dot)
        }

        // particles drifting outward from the outer ring
        for (p in particles) {
            val life = (t * 0.5f + p.phase) % 1f
            val ang = p.a0 + p.speed * t
            val rad = r * (1.14f + 0.45f * life)
            dot.color = p.color
            dot.alpha = (sin(life * 3.1416f) * 170f).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx + cos(ang) * rad, cy + sin(ang) * rad, p.size * d, dot)
        }

        // rocket
        val k = r * 0.55f
        val bob = sin(t * 2.6f) * 2f * d
        val f = 0.85f + 0.15f * sin(t * 18f)
        flame.reset()
        flame.moveTo(-0.08f, 0.86f)
        flame.quadTo(0f, 0.86f + 0.36f * f, 0.08f, 0.86f)
        flame.close()
        canvas.save()
        canvas.translate(cx, cy - r * 0.62f + bob)
        canvas.scale(k, k)
        canvas.drawPath(flame, flamePaint)
        canvas.drawPath(fins, finPaint)
        canvas.drawPath(body, bodyPaint)
        canvas.drawRect(-0.10f, 0.80f, 0.10f, 0.86f, nozzlePaint)
        canvas.drawCircle(0f, 0.34f, 0.085f, windowFill)
        canvas.drawCircle(0f, 0.34f, 0.085f, windowStroke)
        canvas.restore()

        // counter
        pct.textSize = r * 0.26f
        canvas.drawText("${(progress * 100).toInt().coerceIn(0, 100)}%", cx, cy + r * 0.52f, pct)

        // title
        titlePaint.textSize = r * 0.115f
        titlePaint.setShadowLayer(8f, 0f, 0f, Color.BLACK)
        canvas.drawText(title, cx, cy + r * 1.10f + r * 0.34f, titlePaint)
    }
}
