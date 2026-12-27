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

/** One pixel bar for each value, with one of them highlighted. */
class BarsView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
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
    private var values = emptyList<Long>()
    private var highlight = 0
    private var fullAt = 1L
    private var name: (Int) -> String = { "" }
    private var label: (Int) -> String = { "" }

    /** Minutes watched each day, Monday first. */
    fun showWeek(days: List<Long>, today: Int) {
        // At least 10 minutes, so a day with one minute does not look like a lot.
        show(days, today, 600_000, { day(it, TextStyle.NARROW) }) { minutes(days[it]) }
        contentDescription = days.indices.joinToString { "${day(it, TextStyle.FULL)}: ${minutes(days[it])}" }
    }

    /** Blocks in each hour of the day. Only the highest gets a number, because 24 would not fit. */
    fun showHours(hours: List<Int>, top: Int, clock: (Int) -> String) {
        show(hours.map { it.toLong() }, top, 5, { if (it % 6 == 0) "$it" else "" }) { if (it == top) "${hours[it]}" else "" }
        contentDescription = hours.indices.filter { hours[it] > 0 }.joinToString { "${clock(it)}: ${hours[it]}" }
    }

    private fun show(values: List<Long>, highlight: Int, fullAt: Long, name: (Int) -> String, label: (Int) -> String) {
        this.values = values
        this.highlight = highlight
        this.fullAt = fullAt
        this.name = name
        this.label = label
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (values.isEmpty()) return
        val slot = width.toFloat() / values.size
        val edge = if (slot > 10 * u) u else u / 3
        val line = text.textSize * 1.4f
        val base = height - line
        val most = values.max().coerceAtLeast(fullAt)
        for ((i, value) in values.withIndex()) {
            val middle = slot * (i + 0.5f)
            text.typeface = Typeface.create(font, if (i == highlight) Typeface.BOLD else Typeface.NORMAL)
            canvas.drawText(name(i), middle, height - line * 0.2f, text)
            if (value == 0L) continue
            // Whole pixels only, and never so small that the bar disappears.
            val top = base - ((base - line) * value / most / u).toInt().coerceAtLeast(3) * u
            box(canvas, middle - slot * 0.32f, top, middle + slot * 0.32f, base, look.outline)
            val fill = if (i == highlight) look.primary else look.disabled
            box(canvas, middle - slot * 0.32f + edge, top + edge, middle + slot * 0.32f - edge, base, fill)
            canvas.drawText(label(i), middle, top - line * 0.25f, text)
        }
        box(canvas, 0f, base, width.toFloat(), base + u, look.outline)
    }

    private fun minutes(ms: Long) = if (ms in 1 until 60_000) "<1" else "${ms / 60_000}"

    private fun day(day: Int, style: TextStyle) = DayOfWeek.of(day + 1).getDisplayName(style, Locale.getDefault())

    private fun box(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) {
        paint.color = color
        canvas.drawRect(l, t, r, b, paint)
    }
}
