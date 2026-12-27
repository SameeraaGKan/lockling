package com.lockling.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.os.SystemClock
import android.util.AttributeSet
import kotlin.math.abs
import kotlin.math.sin

private const val FRAME_MS = 250L
private const val CELEBRATE_MS = 1200L
const val WALK_MS = 7000L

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

/** The pixel world and its padlock guard. */
class SceneView(context: Context, attrs: AttributeSet?) : PixelView(context, attrs) {
    private val spriteColors = mapOf(
        'K' to ink, 'S' to look.shackle, 'W' to Color.WHITE, 'Y' to look.body, 'O' to look.bodyShade,
    )
    private var hopStart = 0L
    /** Counts up four times a second, or stays 0 when the phone has animations turned off. */
    private var frame = 0

    /** Only the guard, on a see-through background. */
    var alone = false
    /** Real pixels between the guard's column and the edge of a wide screen. */
    var side = 0
        set(value) {
            field = value
            invalidate()
        }
    /** Set to the current uptime to send the guard across once, from left to right. */
    var walkStart = 0L

    var mood = Mood.ASLEEP
        set(value) {
            if (field != value) invalidate()
            field = value
        }

    fun celebrate() {
        if (ValueAnimator.areAnimatorsEnabled()) hopStart = SystemClock.uptimeMillis()
        invalidate()
    }

    override fun paint(c: Canvas, w: Int, h: Int) {
        val hopAge = SystemClock.uptimeMillis() - hopStart
        val hopping = hopStart != 0L && hopAge < CELEBRATE_MS
        val animated = ValueAnimator.areAnimatorsEnabled()
        frame = if (animated) (SystemClock.uptimeMillis() / FRAME_MS % 100_000).toInt() else 0
        val lift = when {
            hopping -> (8 * abs(sin(hopAge.toDouble() / CELEBRATE_MS * 3 * Math.PI))).toInt()
            mood == Mood.HAPPY -> 2 - abs(frame % 4 - 2)
            mood == Mood.ASLEEP -> frame / 5 % 2 // Breathing.
            else -> 0
        }
        val shown = if (hopping) Mood.HAPPY else mood
        val walked = SystemClock.uptimeMillis() - walkStart
        when {
            walkStart != 0L -> guard(c, (walked * (w + 28) / WALK_MS).toInt() - 24, h - 26, (walked / 150 % 2).toInt(), shown)
            alone -> guard(c, w / 2 - 10, h - 26, lift, shown)
            else -> paintWorld(c, w, h, lift, shown)
        }
        if (hopping) confetti(c, w - side / scale - 18, h - 20, hopAge.toFloat() / CELEBRATE_MS)
        // Only draws while visible, because a hidden view never gets here to ask for the next frame.
        if (hopping || walkStart != 0L && walked < WALK_MS) postInvalidateOnAnimation() else if (animated) postInvalidateDelayed(FRAME_MS)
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
                if ((frame / 2 + i * 5) % 13 != 1) box(c, x, y, x + 1, y + 1, Color.WHITE)
            }
        }
        val drift = (4 * sin(frame / 14.0)).toInt()
        cloud(c, w - 30 + drift, 30)
        cloud(c, w - 62 - drift, h * 2 / 5 + 2)
        for (x in 0 until w) {
            val far = h - 24 - (5 * sin(x / 11.0)).toInt()
            box(c, x, far, x + 1, h, look.farHill)
            val near = h - 13 - (2 * sin(x / 9.0 + 2)).toInt()
            box(c, x, near, x + 1, h, look.ground)
        }
        guard(c, w - side / scale - 28, h - 34, lift, mood)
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
            sprite(c, SHACKLE, x, y - 4, spriteColors)
            box(c, x + 4, y + 4, x + 8, y + 7, ink)
            box(c, x + 5, y + 4, x + 7, y + 7, look.shackle)
        } else {
            sprite(c, SHACKLE, x, y, spriteColors)
        }
        sprite(c, BODY, x, y + 7, spriteColors)
        if (mood == Mood.ASLEEP) for (offset in intArrayOf(0, 8)) snore(c, x + 19, y + 6, (frame + offset) % 16)
        val eye = y + 13
        box(c, x + 3, eye - 2, x + 17, eye + 8, look.face)
        box(c, x + 3, eye + 4, x + 6, eye + 6, look.cheeks)
        box(c, x + 14, eye + 4, x + 17, eye + 6, look.cheeks)
        for (ex in intArrayOf(x + 4, x + 12)) when (mood) {
            Mood.ASLEEP -> box(c, ex, eye + 2, ex + 4, eye + 3, ink)
            Mood.WATCHING -> if (frame % 14 == 13) box(c, ex, eye + 2, ex + 4, eye + 3, ink) else {
                val glance = ex + 1 + intArrayOf(0, -1, 0, 1)[frame / 9 % 4]
                box(c, glance, eye, glance + 2, eye + 4, ink)
                box(c, glance, eye, glance + 1, eye + 1, Color.WHITE)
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

    /** A little Z that floats up and to the side; [age] goes from 0 to 15. */
    private fun snore(c: Canvas, x: Int, y: Int, age: Int) {
        val l = x + age / 6
        val t = y - age
        box(c, l, t, l + 4, t + 1, look.outline)
        box(c, l + 2, t + 1, l + 3, t + 2, look.outline)
        box(c, l + 1, t + 2, l + 2, t + 3, look.outline)
        box(c, l, t + 3, l + 4, t + 4, look.outline)
    }

    /** Bits thrown up from the guard that fall back down; [age] goes from 0 to 1. */
    private fun confetti(c: Canvas, x: Int, y: Int, age: Float) {
        val colors = intArrayOf(look.primary, look.secondary, look.reward, look.body)
        for (i in 0 until 22) {
            val px = x + ((i * 7 % 23 - 14) * 2.2f * age).toInt()
            val py = y + (-(50 + i * 13 % 40) * age + 80 * age * age).toInt()
            box(c, px, py, px + 2, py + 2, colors[i % colors.size])
        }
    }
}
