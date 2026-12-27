package com.reelblocker.app

import android.content.Context
import android.graphics.Color

private const val KEY = "look"

/** The color schemes. Button text is always dark, so button colors must be light. */
enum class Look(
    val ground: Int, val primary: Int, val secondary: Int, val reward: Int,
    val sky: List<Int>, val farHill: Int, val shadow: Int,
    val body: Int, val bodyShade: Int, val shackle: Int, val face: Int, val cheeks: Int,
    val theme: Int = R.style.AppTheme, val panel: Int = Color.WHITE, val outline: Int = 0xFF2F3B66.toInt(),
    val quiet: Int = Color.WHITE, val disabled: Int = 0xFFDEE3EF.toInt(), val cloud: Int = Color.WHITE,
) {
    PASTEL(
        ground = 0xFFECE7FD.toInt(), primary = 0xFF97E3E1.toInt(),
        secondary = 0xFFBFE4FB.toInt(), reward = 0xFFFFC4DC.toInt(),
        sky = listOf(0xFF97E3E1.toInt(), 0xFFB2ECEC.toInt(), 0xFFCFF3F6.toInt()),
        farHill = 0xFFCBE0FA.toInt(), shadow = 0xFFCDC3F0.toInt(),
        body = 0xFF96D0F3.toInt(), bodyShade = 0xFF74AEE2.toInt(), shackle = 0xFFDED6FA.toInt(),
        face = 0xFFC4F5F1.toInt(), cheeks = 0xFFFFA8C8.toInt(),
    ),
    DAYTIME(
        ground = 0xFF7CD089.toInt(), primary = 0xFFFFCB3D.toInt(),
        secondary = 0xFF9ADCF7.toInt(), reward = 0xFF8FE09B.toInt(),
        sky = listOf(0xFF9ADCF7.toInt(), 0xFFB8E8FA.toInt(), 0xFFD4F2FC.toInt()),
        farHill = 0xFFA5E3B4.toInt(), shadow = 0xFF56AD68.toInt(),
        body = 0xFFFFCB3D.toInt(), bodyShade = 0xFFE8962E.toInt(), shackle = 0xFFD6E0F0.toInt(),
        face = 0xFFFFE595.toInt(), cheeks = 0xFFFF9E7A.toInt(),
    ),
    ARCADE(
        ground = 0xFF231846.toInt(), primary = 0xFF4FE3F2.toInt(),
        secondary = 0xFFFFD84D.toInt(), reward = 0xFFFF7FC0.toInt(),
        sky = listOf(0xFF1A1138.toInt(), 0xFF3A1F6E.toInt(), 0xFF6B2C91.toInt()),
        farHill = 0xFF3E2A7A.toInt(), shadow = 0xFF150D30.toInt(),
        body = 0xFFFF7FC0.toInt(), bodyShade = 0xFFC94A98.toInt(), shackle = 0xFF4FE3F2.toInt(),
        face = 0xFFFFD0E8.toInt(), cheeks = 0xFFFF5C9E.toInt(),
        theme = R.style.AppTheme_Dark, panel = 0xFF33245F.toInt(), outline = 0xFF9C7BFF.toInt(),
        quiet = 0xFFC3B8F2.toInt(), disabled = 0xFFA79FD0.toInt(), cloud = 0xFF4A2F85.toInt(),
    );

    fun next() = entries[(ordinal + 1) % entries.size]

    fun save(context: Context) = prefs(context).edit().putString(KEY, name).apply()

    companion object {
        fun current(context: Context): Look {
            val saved = prefs(context).getString(KEY, null)
            return entries.find { it.name == saved } ?: PASTEL
        }

        private fun prefs(context: Context) = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    }
}
