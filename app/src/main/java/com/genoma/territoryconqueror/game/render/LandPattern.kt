package com.genoma.territoryconqueror.game.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Shader
import com.genoma.territoryconqueror.core.model.PlayerIds

/**
 * Everyone's land as printed paper: their colour with a soft pattern, a different one for each
 * player (dots, stripes, crosses, waves), which also helps to tell two colours apart.
 *
 * The pattern is painted into the fill itself, once per match, so patterned land takes no more
 * drawing than plain land does.
 */
internal class LandPattern(palette: PlayerPalette) {

    /** What to fill each player's land with, in board coordinates. */
    val fill: Array<Shader> = Array(PlayerIds.MAX) { id -> shader(id, palette.territory[id], palette.landMark[id]) }

    private fun shader(id: Int, land: Int, mark: Int): Shader {
        val bitmap = Bitmap.createBitmap(TILE_PX, TILE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(land)
        canvas.scale(TILE_PX / TILE_CELLS, TILE_PX / TILE_CELLS)
        val brush = Brush(canvas)
        when (id % 4) {
            0 -> brush.dots(mark)
            1 -> brush.stripes(mark)
            2 -> brush.crosses(mark)
            else -> brush.waves(mark)
        }
        return BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            setLocalMatrix(Matrix().apply { setScale(TILE_CELLS / TILE_PX, TILE_CELLS / TILE_PX) })
        }
    }

    // Every pattern repeats without a seam after TILE_CELLS, across and down.

    private fun Brush.dots(color: Int) = staggered { x, y -> circle(x, y, 0.62f, color) }

    private fun Brush.stripes(color: Int) {
        for (c in 0..4) line(c * 6f + 2f, -2f, -2f, c * 6f + 2f, 0.8f, color)
    }

    private fun Brush.crosses(color: Int) = staggered { x, y ->
        line(x - 0.7f, y - 0.7f, x + 0.7f, y + 0.7f, 0.5f, color)
        line(x - 0.7f, y + 0.7f, x + 0.7f, y - 0.7f, 0.5f, color)
    }

    private fun Brush.waves(color: Int) {
        for (row in 0..1) shapeLine(color, 0.75f) {
            val y = 3f + row * 6f
            moveTo(-3f, y)
            for (k in 0..4) rQuadTo(1.5f, if (k % 2 == 0) -2.4f else 2.4f, 3f, 0f)
            rQuadTo(1.5f, 2.4f, 3f, 0f)
        }
    }

    /** Rows 3 cells apart, every other one shifted by half a step, like the spots on a playing card. */
    private inline fun staggered(mark: (Float, Float) -> Unit) {
        for (row in 0 until 4) for (col in 0 until 2) mark(1.5f + col * 6f + (row % 2) * 3f, 1.5f + row * 3f)
    }

    private companion object {
        const val TILE_CELLS = 12f

        /** About as sharp as the screen when the camera is close. */
        const val TILE_PX = 160
    }
}
