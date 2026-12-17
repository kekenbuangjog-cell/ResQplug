package com.example.resqplug.view.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.example.resqplug.R
import com.example.resqplug.model.location.GeoMath
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * A radar drawn ONLY from coordinates: no map tiles, no internet, no signal.
 *
 * The phone detects its own position automatically from GPS and puts you at the center. Each
 * other person is a blip placed at their real distance and direction, with range rings and a
 * compass. With a compass heading the radar turns so "up" is the way you are facing.
 *
 * It does not animate (no sweep) on purpose: it only redraws when a position changes, which
 * keeps battery use low.
 */
class RadarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    /** Each kind of dot has its own shape too, so it can be told apart without relying on colour. */
    enum class Shape { CIRCLE, TRIANGLE, SQUARE, DIAMOND }

    /**
     * Something on the radar, as metres east / north of you.
     * SOS = red circle, responder = orange triangle, evacuation = yellow square, status = green diamond.
     */
    class Target(
        val id: String,
        val label: String,
        val eastM: Double,
        val northM: Double,
        val color: Int,
        val selected: Boolean,
        val shape: Shape = Shape.CIRCLE,
        /** An extra ring around the dot, e.g. orange when a rescuer is already on the way. 0 = none. */
        val ringColor: Int = 0,
        /** Faded (e.g. an SOS that is already resolved). */
        val dim: Boolean = false
    )

    /** Tapped a blip. */
    var onTargetTapped: ((String) -> Unit)? = null

    /** Tapped empty space (used to switch between "zoom to selected" and "show everyone"). */
    var onBackgroundTapped: (() -> Unit)? = null

    private var hasFix = false
    private var targets: List<Target> = emptyList()
    private var heading: Float? = null       // degrees clockwise from true north; null = unknown
    private var fitAll = false

    private class Hit(val id: String, val x: Float, val y: Float)
    private val hits = mutableListOf<Hit>()

    private val d = resources.displayMetrics.density
    private val amber = ContextCompat.getColor(context, R.color.alert_amber)
    private val white = ContextCompat.getColor(context, R.color.text_white)
    private val gray = ContextCompat.getColor(context, R.color.text_gray)
    private val panel = ContextCompat.getColor(context, R.color.bg_navy)
    private val blue = ContextCompat.getColor(context, R.color.signal_cyan)
    private val typeface = try { ResourcesCompat.getFont(context, R.font.ibm_plex_sans) } catch (e: Exception) { null }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1f * d; color = 0xFF3A4452.toInt()
    }
    private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = (panel and 0x00FFFFFF) or 0xAA000000.toInt()
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2.5f * d; color = amber
        pathEffect = DashPathEffect(floatArrayOf(12f * d, 9f * d), 0f)
    }
    private val blipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2f * d; color = white
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12f * d; color = white; typeface = this@RadarView.typeface
    }
    private val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 10f * d; color = gray; typeface = this@RadarView.typeface
    }
    private val mePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = blue }
    private val path = Path()

    fun setData(hasFix: Boolean, targets: List<Target>) {
        this.hasFix = hasFix
        this.targets = targets
        invalidate()
    }

    /** Degrees clockwise from true north, or null if there is no compass. */
    fun setHeading(deg: Float?) {
        heading = deg
        invalidate()
    }

    /** true = scale to include everyone; false = scale to the selected person. */
    fun setFitAll(value: Boolean) {
        fitAll = value
        invalidate()
    }

    private fun distanceOf(t: Target) = hypot(t.eastM, t.northM)

    private fun computeRange(): Double {
        val basis = if (fitAll) {
            targets.maxOfOrNull { distanceOf(it) }
        } else {
            (targets.firstOrNull { it.selected } ?: targets.minByOrNull { distanceOf(it) })?.let { distanceOf(it) }
        }
        val need = ((basis ?: 100.0) * 1.25).coerceAtLeast(20.0)
        return NICE.firstOrNull { it >= need } ?: need
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Square-ish by default, but respect an explicit height.
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val hMode = MeasureSpec.getMode(heightMeasureSpec)
        val h = if (hMode == MeasureSpec.EXACTLY) MeasureSpec.getSize(heightMeasureSpec) else (w * 0.95f).toInt()
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        val legendH = 30f * d
        val cx = width / 2f
        val cy = legendH + (height - legendH) / 2f - 6f * d
        val radius = max(50f * d, min(width / 2f, (height - legendH) / 2f) - 34f * d)
        val range = computeRange()
        val scale = radius / range
        val h = Math.toRadians((heading ?: 0f).toDouble())

        // Disc + range rings
        canvas.drawCircle(cx, cy, radius, discPaint)
        for (k in 1..4) {
            val r = radius * k / 4f
            canvas.drawCircle(cx, cy, r, ringPaint)
            canvas.drawText(
                GeoMath.formatDistancePrecise(range * k / 4.0),
                cx + r * 0.7071f + 3f * d, cy - r * 0.7071f - 2f * d, smallPaint
            )
        }
        canvas.drawLine(cx - radius, cy, cx + radius, cy, ringPaint)
        canvas.drawLine(cx, cy - radius, cx, cy + radius, ringPaint)

        // Compass letters: "N" always points to true north
        cardinal(canvas, "N", 0.0, 1.0, h, cx, cy, radius, amber, true)
        cardinal(canvas, "E", 1.0, 0.0, h, cx, cy, radius, gray, false)
        cardinal(canvas, "S", 0.0, -1.0, h, cx, cy, radius, gray, false)
        cardinal(canvas, "W", -1.0, 0.0, h, cx, cy, radius, gray, false)

        hits.clear()

        if (hasFix) {
            // Selected last, so it is drawn on top.
            for (t in targets.sortedBy { it.selected }) {
                var x = (t.eastM * cos(h) - t.northM * sin(h)) * scale
                var y = (t.eastM * sin(h) + t.northM * cos(h)) * scale
                val len = hypot(x, y)
                val outside = len > radius * 0.95
                if (outside && len > 0) {
                    val f = radius * 0.95 / len
                    x *= f; y *= f
                }
                val px = cx + x.toFloat()
                val py = cy - y.toFloat()
                hits.add(Hit(t.id, px, py))

                if (t.selected) canvas.drawLine(cx, cy, px, py, linePaint)

                val r = (if (t.selected) 10f else 7f) * d
                val fade = if (t.dim) 0x66 else 0xFF
                if (t.ringColor != 0) {
                    edgePaint.color = t.ringColor
                    canvas.drawCircle(px, py, r + 5f * d, edgePaint)  // e.g. a rescuer is on the way
                    edgePaint.color = white
                }
                blipPaint.color = (t.color and 0x00FFFFFF) or (fade shl 24)
                if (outside) {
                    edgePaint.color = t.color
                    drawShape(canvas, t.shape, px, py, r, blipPaint, edgePaint, hollow = true)   // hollow = beyond the range
                    edgePaint.color = white
                } else {
                    edgePaint.color = (white and 0x00FFFFFF) or (fade shl 24)
                    drawShape(canvas, t.shape, px, py, r, blipPaint, edgePaint, hollow = false)
                    edgePaint.color = white
                }

                val dist = GeoMath.formatDistancePrecise(distanceOf(t))
                label(canvas, if (t.selected) "${shorten(t.label)} · $dist" else shorten(t.label), px, py - r - 6f * d, t.selected)
            }
        }

        // You (center): an arrow when the compass works, a dot otherwise
        if (heading != null) {
            path.reset()
            path.moveTo(cx, cy - 13f * d)
            path.lineTo(cx - 9f * d, cy + 10f * d)
            path.lineTo(cx, cy + 5f * d)
            path.lineTo(cx + 9f * d, cy + 10f * d)
            path.close()
            canvas.drawPath(path, mePaint)
        } else {
            canvas.drawCircle(cx, cy, 7f * d, mePaint)
        }

        drawLegend(canvas, legendH)

        val caption = when {
            !hasFix -> "Detecting your location…"
            heading != null -> "You are at the center · up is the way you face"
            else -> "You are at the center · north is up"
        }
        centered(canvas, caption, cx, height - 8f * d, if (hasFix) smallPaint else textPaint)
    }

    private fun drawShape(canvas: Canvas, shape: Shape, x: Float, y: Float, r: Float, fill: Paint, edge: Paint, hollow: Boolean) {
        path.reset()
        when (shape) {
            Shape.CIRCLE -> {
                if (!hollow) canvas.drawCircle(x, y, r, fill)
                canvas.drawCircle(x, y, r, edge)
                return
            }
            Shape.TRIANGLE -> {
                path.moveTo(x, y - r * 1.15f)
                path.lineTo(x - r * 1.05f, y + r * 0.85f)
                path.lineTo(x + r * 1.05f, y + r * 0.85f)
                path.close()
            }
            Shape.SQUARE -> {
                path.addRect(x - r, y - r, x + r, y + r, Path.Direction.CW)
            }
            Shape.DIAMOND -> {
                path.moveTo(x, y - r * 1.2f)
                path.lineTo(x + r * 1.2f, y)
                path.lineTo(x, y + r * 1.2f)
                path.lineTo(x - r * 1.2f, y)
                path.close()
            }
        }
        if (!hollow) canvas.drawPath(path, fill)
        canvas.drawPath(path, edge)
    }

    /** A small key at the top: which colour and shape means what. */
    private fun drawLegend(canvas: Canvas, legendH: Float) {
        val items = listOf(
            Triple("SOS", Shape.CIRCLE, R.color.radar_sos),
            Triple("Responder", Shape.TRIANGLE, R.color.radar_responder),
            Triple("Evac", Shape.SQUARE, R.color.radar_evac),
            Triple("Status", Shape.DIAMOND, R.color.radar_status)
        )
        val icon = 5f * d
        val gap = 12f * d
        val widths = items.map { icon * 2 + 5f * d + smallPaint.measureText(it.first) }
        val total = widths.sum() + gap * (items.size - 1)
        var x = (width - total) / 2f
        val y = legendH / 2f
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        for ((i, item) in items.withIndex()) {
            fill.color = ContextCompat.getColor(context, item.third)
            drawShape(canvas, item.second, x + icon, y, icon, fill, edgePaint, hollow = false)
            canvas.drawText(item.first, x + icon * 2 + 5f * d, y + 4f * d, smallPaint)
            x += widths[i] + gap
        }
    }

    private fun cardinal(
        canvas: Canvas, text: String, e: Double, n: Double, h: Double,
        cx: Float, cy: Float, radius: Float, color: Int, bold: Boolean
    ) {
        val x = (e * cos(h) - n * sin(h)).toFloat()
        val y = (e * sin(h) + n * cos(h)).toFloat()
        val p = Paint(smallPaint).apply { this.color = color; isFakeBoldText = bold; textSize = 12f * d }
        canvas.drawText(text, cx + x * (radius + 14f * d) - p.measureText(text) / 2f, cy - y * (radius + 14f * d) + 4f * d, p)
    }

    private fun label(canvas: Canvas, text: String, px: Float, baseY: Float, strong: Boolean) {
        val p = if (strong) textPaint else smallPaint
        val w = p.measureText(text)
        canvas.drawText(text, (px - w / 2f).coerceIn(6f * d, width - w - 6f * d), baseY, p)
    }

    private fun centered(canvas: Canvas, text: String, x: Float, y: Float, p: Paint) {
        canvas.drawText(text, x - p.measureText(text) / 2f, y, p)
    }

    private fun shorten(s: String) = if (s.length > 16) s.take(15) + "…" else s

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val best = hits.minByOrNull { hypot((it.x - event.x).toDouble(), (it.y - event.y).toDouble()) }
            if (best != null && hypot((best.x - event.x).toDouble(), (best.y - event.y).toDouble()) < 34f * d) {
                onTargetTapped?.invoke(best.id)
            } else {
                onBackgroundTapped?.invoke()
            }
            performClick()
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    companion object {
        /** Ring ranges that read nicely: 20 m, 50 m, 100 m, 1 km, 10 km... */
        private val NICE = doubleArrayOf(
            20.0, 40.0, 50.0, 100.0, 200.0, 400.0, 600.0, 1_000.0, 2_000.0,
            4_000.0, 6_000.0, 10_000.0, 20_000.0, 40_000.0, 100_000.0
        )
    }
}
