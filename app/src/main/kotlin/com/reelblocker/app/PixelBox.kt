package com.reelblocker.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import kotlin.math.ceil

/** A box with stair-step corners. A [raised] one looks like a chunky button that sinks when pressed. */
class PixelBox(context: Context, private val fill: Int, private val raised: Boolean) : Drawable() {
    private val look = Look.current(context)
    private val u = 3 * context.resources.displayMetrics.density
    private val paint = Paint()

    override fun draw(canvas: Canvas) {
        val enabled = android.R.attr.state_enabled in state
        val pressed = android.R.attr.state_pressed in state
        val focused = android.R.attr.state_focused in state
        val color = if (raised && !enabled) look.disabled else fill
        val b = bounds
        val edge = if (focused) 2 * u else u
        steps(canvas, 0f, b.height().toFloat(), 0f, look.outline)
        steps(canvas, edge, b.height() - edge, edge, if (raised) darker(color) else color)
        if (raised && !pressed) steps(canvas, edge, b.height() - edge - 2 * u, edge, color)
    }

    private fun steps(canvas: Canvas, top: Float, bottom: Float, inset: Float, color: Int) {
        paint.color = color
        val l = bounds.left + inset
        val r = bounds.right - inset
        val t = bounds.top + top
        val b = bounds.top + bottom
        canvas.drawRect(l + 2 * u, t, r - 2 * u, b, paint)
        canvas.drawRect(l + u, t + u, r - u, b - u, paint)
        canvas.drawRect(l, t + 2 * u, r, b - 2 * u, paint)
    }

    private fun darker(c: Int) =
        Color.rgb(Color.red(c) * 4 / 5, Color.green(c) * 4 / 5, Color.blue(c) * 4 / 5)

    override fun isStateful() = true
    override fun onStateChange(state: IntArray): Boolean {
        invalidateSelf()
        return true
    }
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(filter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** A progress bar made of blocks, like a health bar. */
class PixelBar(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val box = PixelBox(context, Look.current(context).panel, raised = false)
    private val u = 3 * resources.displayMetrics.density
    private val paint = Paint().apply { color = Look.current(context).primary }

    var progress = 0f
        set(value) {
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        box.setBounds(0, 0, width, height)
        box.draw(canvas)
        val blocks = 20
        val start = 3 * u
        val size = (width - 2 * start) / blocks
        for (i in 0 until ceil(progress * blocks).toInt()) {
            canvas.drawRect(start + i * size, 2 * u, start + (i + 1) * size - u, height - 2 * u, paint)
        }
    }
}
