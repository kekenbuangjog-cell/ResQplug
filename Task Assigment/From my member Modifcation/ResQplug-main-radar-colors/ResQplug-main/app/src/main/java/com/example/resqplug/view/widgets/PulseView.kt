package com.example.resqplug.view.widgets

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import com.example.resqplug.R
import kotlin.math.min

/**
 * The "heartbeat": a solid circle that grows with signal strength and a ring that spreads out
 * on every [beat]. It only animates when a beat happens, so it costs almost nothing when idle.
 */
class PulseView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val d = resources.displayMetrics.density
    private var level = 0           // 0..100
    private var color = ContextCompat.getColor(context, R.color.text_gray)
    private var ringProgress = 1f   // 0 = just started, 1 = finished
    private var animator: ValueAnimator? = null

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f * d }
    private val guide = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1f * d; color = 0xFF3A4452.toInt()
    }

    /** [level] 0..100 sets the size; [color] the colour (grey far, amber near, green very close). */
    fun setSignal(level: Int, color: Int) {
        this.level = level.coerceIn(0, 100)
        this.color = color
        invalidate()
    }

    /** One heartbeat: a ring spreads out and fades. */
    fun beat() {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 700L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                ringProgress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val maxR = min(width, height) / 2f - 8f * d
        val minR = maxR * 0.28f

        // Faint guide circles so the size change is easy to read
        canvas.drawCircle(cx, cy, maxR, guide)
        canvas.drawCircle(cx, cy, maxR * 0.66f, guide)
        canvas.drawCircle(cx, cy, maxR * 0.33f, guide)

        // Solid core: bigger = stronger signal
        val coreR = minR + (maxR * 0.55f - minR) * (level / 100f)
        fill.color = (color and 0x00FFFFFF) or 0x55000000
        canvas.drawCircle(cx, cy, coreR, fill)
        fill.color = color
        canvas.drawCircle(cx, cy, coreR * 0.55f, fill)

        // Heartbeat ring
        if (ringProgress < 1f) {
            val r = coreR + (maxR - coreR) * ringProgress
            ring.color = (color and 0x00FFFFFF) or (((1f - ringProgress) * 200).toInt() shl 24)
            canvas.drawCircle(cx, cy, r, ring)
        }
    }
}
