package com.lockling.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import android.view.View
import kotlin.math.max
import kotlin.math.min

/** The widest a pop-up gets, in dp. */
const val MAX_DIALOG = 520
/** Below this height, in dp, the guard makes room for the buttons, like on a phone held sideways. */
const val SHORT_SCREEN = 480

/** Draws tiny and scales up, so every pixel stays square. */
abstract class PixelView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    protected val look = Look.current(context)
    protected val ink = context.getColor(R.color.ink)
    private val paint = Paint()
    private var small = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    protected var scale = 1
        private set

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w == 0 || h == 0) return
        scale = max(1, min(w / 90, (5 * resources.displayMetrics.density).toInt()))
        small = Bitmap.createBitmap(w / scale + 1, h / scale + 1, Bitmap.Config.ARGB_8888)
    }

    override fun onDraw(canvas: Canvas) {
        small.eraseColor(0)
        paint(Canvas(small), small.width, small.height)
        paint.isFilterBitmap = false
        canvas.drawBitmap(small, null, Rect(0, 0, small.width * scale, small.height * scale), paint)
    }

    protected abstract fun paint(c: Canvas, w: Int, h: Int)

    protected fun sprite(c: Canvas, rows: List<String>, x: Int, y: Int, colors: Map<Char, Int>) {
        rows.forEachIndexed { dy, row ->
            row.forEachIndexed { dx, ch -> colors[ch]?.let { box(c, x + dx, y + dy, x + dx + 1, y + dy + 1, it) } }
        }
    }

    protected fun box(c: Canvas, l: Int, t: Int, r: Int, b: Int, color: Int) {
        paint.color = color
        c.drawRect(l.toFloat(), t.toFloat(), r.toFloat(), b.toFloat(), paint)
    }
}
