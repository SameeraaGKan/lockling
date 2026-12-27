package com.reelblocker.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class Mood { ASLEEP, WATCHING, HAPPY }

private val SHACKLE = listOf(
    "......KKKKKKKK......",
    ".....KSSSSSSSSK.....",
    "....KSSKKKKKKSSK....",
    "....KSSK....KSSK....",
    "....KSSK....KSSK....",
    "....KSSK....KSSK....",
    "....KSSK....KSSK....",
    "....KSSK....KSSK....",
)
private val BODY = listOf("..KKKKKKKKKKKKKKKK..", ".KWWWYYYYYYYYYYYYYK.", "KWYYYYYYYYYYYYYYYYOK") +
    List(10) { "KYYYYYYYYYYYYYYYYYOK" } +
    listOf("KOYYYYYYYYYYYYYYYOOK", ".KOOOOOOOOOOOOOOOOK.", "..KKKKKKKKKKKKKKKK..", "....KKK......KKK....")

/** The pixel world and its padlock guard, drawn tiny and scaled up so every pixel stays square. */
class SceneView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val look = Look.current(context)
    private val ink = context.getColor(R.color.ink)
    private val spriteColors = mapOf(
        'K' to ink, 'S' to look.shackle, 'W' to Color.WHITE, 'Y' to look.body, 'O' to look.bodyShade,
    )
    private val paint = Paint()
    private var small = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    private var scale = 1
    private var hopStart = 0L

    var mood = Mood.ASLEEP
        set(value) {
            if (field != value) invalidate()
            field = value
        }

    fun celebrate() {
        if (ValueAnimator.areAnimatorsEnabled()) hopStart = SystemClock.uptimeMillis()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w == 0 || h == 0) return
        scale = max(1, min(w / 90, (5 * resources.displayMetrics.density).toInt()))
        small = Bitmap.createBitmap(w / scale + 1, h / scale + 1, Bitmap.Config.ARGB_8888)
    }

    override fun onDraw(canvas: Canvas) {
        val hopAge = SystemClock.uptimeMillis() - hopStart
        val hopping = hopStart != 0L && hopAge < 1200
        val lift = if (hopping) (8 * kotlin.math.abs(sin(hopAge / 1200.0 * 3 * Math.PI))).toInt() else 0
        paintWorld(Canvas(small), small.width, small.height, lift, if (hopping) Mood.HAPPY else mood)
        paint.isFilterBitmap = false
        canvas.drawBitmap(small, null, Rect(0, 0, small.width * scale, small.height * scale), paint)
        if (hopping) postInvalidateOnAnimation()
    }

    private fun paintWorld(c: Canvas, w: Int, h: Int, lift: Int, mood: Mood) {
        c.drawColor(look.sky[0])
        dither(c, w, h * 2 / 5, look.sky[1])
        dither(c, w, h * 3 / 5, look.sky[2])
        if (look == Look.ARCADE) {
            // Right half only: the minutes are written on the left.
            for (i in 0 until 14) {
                val x = w / 2 + i * 17 % (w / 2)
                val y = i * 23 % (h / 2)
                box(c, x, y, x + 1, y + 1, Color.WHITE)
            }
        }
        cloud(c, w - 30, 30)
        cloud(c, w - 62, h * 2 / 5 + 2)
        for (x in 0 until w) {
            val far = h - 24 - (5 * sin(x / 11.0)).toInt()
            box(c, x, far, x + 1, h, look.farHill)
            val near = h - 13 - (2 * sin(x / 9.0 + 2)).toInt()
            box(c, x, near, x + 1, h, look.ground)
        }
        guard(c, w - 28, h - 34, lift, mood)
    }

    /** Fills everything below [y], with a dotted edge like old game skies. */
    private fun dither(c: Canvas, w: Int, y: Int, color: Int) {
        box(c, 0, y, w, c.height, color)
        for (row in 1..6) {
            val gap = if (row <= 2) 2 else 4
            for (x in (row % 2) * gap / 2 until w step gap) box(c, x, y - row, x + 1, y - row + 1, color)
        }
    }

    private fun cloud(c: Canvas, x: Int, y: Int) {
        box(c, x + 5, y, x + 15, y + 3, look.cloud)
        box(c, x + 2, y + 3, x + 21, y + 6, look.cloud)
        box(c, x, y + 6, x + 24, y + 9, look.cloud)
    }

    private fun guard(c: Canvas, x: Int, ground: Int, lift: Int, mood: Mood) {
        box(c, x + 2, ground + 23, x + 18, ground + 25, look.shadow)
        val y = ground - lift
        if (mood == Mood.HAPPY) {
            // Unlocked: the shackle lifts out on the right and stays hinged on the left.
            sprite(c, SHACKLE, x, y - 4)
            box(c, x + 4, y + 4, x + 8, y + 7, ink)
            box(c, x + 5, y + 4, x + 7, y + 7, look.shackle)
        } else {
            sprite(c, SHACKLE, x, y)
        }
        sprite(c, BODY, x, y + 7)
        val eye = y + 13
        box(c, x + 3, eye - 2, x + 17, eye + 8, look.face)
        box(c, x + 3, eye + 4, x + 6, eye + 6, look.cheeks)
        box(c, x + 14, eye + 4, x + 17, eye + 6, look.cheeks)
        for (ex in intArrayOf(x + 4, x + 12)) when (mood) {
            Mood.ASLEEP -> box(c, ex, eye + 2, ex + 4, eye + 3, ink)
            Mood.WATCHING -> {
                box(c, ex + 1, eye, ex + 3, eye + 4, ink)
                box(c, ex + 1, eye, ex + 2, eye + 1, Color.WHITE)
            }
            Mood.HAPPY -> {
                box(c, ex, eye + 1, ex + 1, eye + 3, ink)
                box(c, ex + 1, eye, ex + 3, eye + 1, ink)
                box(c, ex + 3, eye + 1, ex + 4, eye + 3, ink)
            }
        }
        if (mood == Mood.HAPPY) {
            box(c, x + 7, eye + 5, x + 13, eye + 6, ink)
            box(c, x + 8, eye + 6, x + 12, eye + 7, ink)
        } else {
            box(c, x + 8, eye + 5, x + 12, eye + 6, ink)
        }
    }

    private fun sprite(c: Canvas, rows: List<String>, x: Int, y: Int) {
        rows.forEachIndexed { dy, row ->
            row.forEachIndexed { dx, ch ->
                spriteColors[ch]?.let { box(c, x + dx, y + dy, x + dx + 1, y + dy + 1, it) }
            }
        }
    }

    private fun box(c: Canvas, l: Int, t: Int, r: Int, b: Int, color: Int) {
        paint.color = color
        c.drawRect(l.toFloat(), t.toFloat(), r.toFloat(), b.toFloat(), paint)
    }
}
