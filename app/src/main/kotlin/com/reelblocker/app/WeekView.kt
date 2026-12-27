package com.reelblocker.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/** One pixel bar per day, Monday first, with the minutes of reels watched. */
class WeekView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val look = Look.current(context)
    private val u = 3 * resources.displayMetrics.density
    private val paint = Paint()
    private val font = resources.getFont(R.font.pixelify)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = resources.getDimension(R.dimen.chart_text)
        val color = context.obtainStyledAttributes(intArrayOf(R.attr.lookText))
        this.color = color.getColor(0, look.outline)
        color.recycle()
    }
    private var days = emptyList<Long>()
    private var today = 0

    fun show(days: List<Long>, today: Int) {
        this.days = days
        this.today = today
        contentDescription = days.mapIndexed { i, ms -> "${name(i, TextStyle.FULL)}: ${minutes(ms)}" }.joinToString()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val slot = width / 7f
        val line = text.textSize * 1.4f
        val base = height - line
        // At least 10 minutes, so a day with one minute does not look like a lot.
        val most = days.maxOrNull()?.coerceAtLeast(600_000) ?: return
        for ((i, ms) in days.withIndex()) {
            val middle = slot * (i + 0.5f)
            text.typeface = Typeface.create(font, if (i == today) Typeface.BOLD else Typeface.NORMAL)
            canvas.drawText(name(i, TextStyle.NARROW), middle, height - line * 0.2f, text)
            if (ms == 0L) continue
            // Whole pixels only, and never so small that the bar disappears.
            val top = base - ((base - line) * ms / most / u).toInt().coerceAtLeast(3) * u
            box(canvas, middle - slot * 0.32f, top, middle + slot * 0.32f, base, look.outline)
            val fill = if (i == today) look.primary else look.disabled
            box(canvas, middle - slot * 0.32f + u, top + u, middle + slot * 0.32f - u, base, fill)
            canvas.drawText(minutes(ms), middle, top - line * 0.25f, text)
        }
        box(canvas, 0f, base, width.toFloat(), base + u, look.outline)
    }

    private fun minutes(ms: Long) = if (ms in 1 until 60_000) "<1" else "${ms / 60_000}"

    private fun name(day: Int, style: TextStyle) = DayOfWeek.of(day + 1).getDisplayName(style, Locale.getDefault())

    private fun box(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) {
        paint.color = color
        canvas.drawRect(l, t, r, b, paint)
    }
}
