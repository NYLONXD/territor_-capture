package com.territoryconqueror.game.render

/** Allocation-free ARGB colour helpers (colours are packed Ints, as in android.graphics.Color). */
object ColorMath {

    fun lerp(from: Int, to: Int, t: Float): Int {
        val k = when {
            t <= 0f -> return from
            t >= 1f -> return to
            else -> t
        }
        val a = channel(from, 24, to, k)
        val r = channel(from, 16, to, k)
        val g = channel(from, 8, to, k)
        val b = channel(from, 0, to, k)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    private fun channel(from: Int, shift: Int, to: Int, t: Float): Int {
        val a = (from ushr shift) and 0xFF
        val b = (to ushr shift) and 0xFF
        return (a + (b - a) * t + 0.5f).toInt().coerceIn(0, 255)
    }
}
