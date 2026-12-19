package com.genoma.territoryconqueror.game.render

import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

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

    // --- Measuring colours (used by the theme tests, and to pick readable text colours) ---------

    /** How bright a colour is to the eye, from 0 (black) to 1 (white), as WCAG defines it. Alpha is ignored. */
    fun luminance(color: Int): Double =
        0.2126 * linear((color shr 16) and 0xFF) + 0.7152 * linear((color shr 8) and 0xFF) + 0.0722 * linear(color and 0xFF)

    /**
     * WCAG contrast ratio between two colours, from 1 (identical) to 21 (black on white).
     * Normal text needs at least 4.5, large text and icons at least 3.
     */
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /** Perceived lightness (CIE L*), from 0 (black) to 100 (white). */
    fun lightness(color: Int): Double {
        val y = luminance(color)
        return if (y > 216.0 / 24389.0) 116.0 * cbrt(y) - 16.0 else y * 24389.0 / 27.0
    }

    /** Hue angle in degrees (0 red, 120 green, 240 blue). Greys return 0. */
    fun hue(color: Int): Float {
        val r = ((color shr 16) and 0xFF) / 255f
        val g = ((color shr 8) and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        val maxC = max(r, max(g, b))
        val delta = maxC - min(r, min(g, b))
        if (delta == 0f) return 0f
        val h = when (maxC) {
            r -> ((g - b) / delta) % 6f
            g -> (b - r) / delta + 2f
            else -> (r - g) / delta + 4f
        } * 60f
        return if (h < 0f) h + 360f else h
    }

    /** The shorter way round the colour wheel between two hues, 0..180 degrees. */
    fun hueDistance(a: Int, b: Int): Float {
        val d = abs(hue(a) - hue(b))
        return min(d, 360f - d)
    }

    private fun linear(channel: Int): Double {
        val c = channel / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
}
