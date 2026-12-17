package com.example.resqplug.view.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.example.resqplug.R

/**
 * App background: a calm dark vertical gradient.
 *
 * The class keeps its old name (and a no-op [tick]) so the layouts and the splash animator that
 * reference it keep working, but there is no animation and no pattern any more.
 */
class StarfieldView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint()
    private val top = ContextCompat.getColor(context, R.color.bg_gradient_top)
    private val bottom = ContextCompat.getColor(context, R.color.bg_gradient_bottom)

    /** Kept for compatibility with the old animated background. Does nothing. */
    fun tick() {}

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        paint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), top, bottom, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    }
}
