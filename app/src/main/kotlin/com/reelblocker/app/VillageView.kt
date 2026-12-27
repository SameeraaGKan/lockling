package com.reelblocker.app

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import kotlin.math.sin

/** What grows next. One thing for every [POINTS_PER_THING] minutes of focus. */
enum class Thing { FLOWER, TREE, HOUSE }

const val POINTS_PER_THING = 25
private const val COLUMNS = 8
// shortcut: the village is full after about 10 hours of focus; add a second hill if people get there.
const val VILLAGE_SIZE = 3 * COLUMNS

fun thingAt(index: Int) = when {
    index % 6 == 5 -> Thing.HOUSE
    index % 2 == 1 -> Thing.TREE
    else -> Thing.FLOWER
}

private val SPRITES = mapOf(
    Thing.FLOWER to listOf(".PP..", "PSP..", ".PP.P", ".K.PS", ".K..K"),
    Thing.TREE to listOf("..LLL..", ".LLLLL.", "LLLLLLL", "LLLLLLL", ".LLLLL.", "...K...", "...K...", "...K..."),
    Thing.HOUSE to listOf("....R....", "...RRR...", "..RRRRR..", ".RRRRRRR.", ".WWWWWWW.", ".WSWWKKW.", ".WWWWKKW.", ".WWWWKKW."),
)

/** Bare hills that fill up with flowers, trees and houses. */
class VillageView(context: Context, attrs: AttributeSet?) : PixelView(context, attrs) {
    private val colors = mapOf(
        'P' to look.cheeks, 'S' to look.secondary, 'K' to look.outline, 'L' to look.reward,
        'R' to look.bodyShade, 'W' to look.face,
    )

    var things = 0
        set(value) {
            field = value
            invalidate()
        }

    override fun paint(c: Canvas, w: Int, h: Int) {
        c.drawColor(look.sky[2])
        val rows = listOf(look.farHill, look.shadow, look.ground)
        for ((row, color) in rows.withIndex()) {
            fun ground(x: Int) = h * (row + 2) / 5 - (2 * sin(x / 10.0 + row * 2)).toInt()
            for (x in 0 until w) box(c, x, ground(x), x + 1, h, color)
            for (column in 0 until COLUMNS) {
                // Spread out: 11 shares no factor with 24, so every spot is used once.
                val index = (row * COLUMNS + column) * 11 % VILLAGE_SIZE
                if (index >= things) continue
                val sprite = SPRITES.getValue(thingAt(index))
                val x = (column * 2 + 1) * w / (COLUMNS * 2) - sprite[0].length / 2 + (row - 1) * 2
                sprite(c, sprite, x, ground(x + 3) - sprite.size + 2, colors)
            }
        }
    }
}
