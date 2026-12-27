package com.genoma.territoryconqueror.game.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.genoma.territoryconqueror.effects.EffectsConfig.Characters
import com.genoma.territoryconqueror.tutorial.TutorialConfig.Look
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Draws [Guides] on the page, in board cells: under the characters, over everything else. Ink in the
 * page's own colours with a paper edge, so it reads on any land and map.
 */
internal class GuidePainter {

    /** An arrow of length 1 pointing right, its tip at 0, 0. */
    private val arrowShape = Path().apply {
        moveTo(0f, 0f)
        lineTo(-0.48f, -0.4f)
        lineTo(-0.48f, -0.16f)
        lineTo(-1f, -0.16f)
        lineTo(-1f, 0.16f)
        lineTo(-0.48f, 0.16f)
        lineTo(-0.48f, 0.4f)
        close()
    }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Points along the way home, close enough together to walk along. */
    private val wayX = FloatArray(WAY_POINTS + 1)
    private val wayY = FloatArray(WAY_POINTS + 1)

    /**
     * @param now the time effects run on, in ticks.
     * @param view the part of the board on screen.
     * @param still nothing bounces or flows (reduced motion).
     */
    fun draw(canvas: Canvas, guides: Guides, palette: PlayerPalette, now: Float, ticksPerSecond: Int, view: RectF, still: Boolean) {
        val seconds = ((now - guides.since) / ticksPerSecond).coerceAtLeast(0f)
        val pop = if (still) 1f else popIn(seconds / Look.POP_SECONDS)
        val size = Look.ARROW * (if (guides.strong) Look.STRONGER else 1f) * pop
        if (guides.showPath) drawWay(canvas, guides, palette, seconds, still, size)
        if (guides.arrow != Guides.Arrow.NONE) {
            val push = if (still) 0f else (0.5f - 0.5f * cos(seconds * Look.BOUNCES_PER_SECOND * TAU)) * Look.BOUNCE
            if (guides.arrow == Guides.Arrow.OUT) {
                val tip = Look.OVER_BORDER + push
                val x = guides.arrowX + cos(guides.arrowAngle) * tip
                val y = guides.arrowY + sin(guides.arrowAngle) * tip
                halo(canvas, guides, palette, x - cos(guides.arrowAngle) * size / 2, y - sin(guides.arrowAngle) * size / 2, seconds, still)
                arrow(canvas, palette.ink[0], palette, x, y, guides.arrowAngle, size)
            } else {
                drawMark(canvas, guides, palette, push, size, seconds, view, still)
            }
        }
    }

    /** From above, or from below near the top of the screen; off the screen, at its edge. */
    private fun drawMark(canvas: Canvas, guides: Guides, palette: PlayerPalette, push: Float, size: Float, seconds: Float, view: RectF, still: Boolean) {
        val x = guides.arrowX.coerceIn(view.left + EDGE, view.right - EDGE)
        val y = guides.arrowY.coerceIn(view.top + EDGE, view.bottom - EDGE)
        val offX = guides.arrowX - x
        val offY = guides.arrowY - y
        val offScreen = offX != 0f || offY != 0f
        val angle = when {
            offScreen -> atan2(offY, offX)
            y - view.top < size + ROOM_ABOVE -> -HALF_PI
            else -> HALF_PI
        }
        if (!offScreen) halo(canvas, guides, palette, x, y, seconds, still) // a ring means: it is here
        val back = Look.OFF_LINE + push
        arrow(canvas, palette.ink[1], palette, x - cos(angle) * back, y - sin(angle) * back, angle, size)
    }

    /** A second hint gets a ring that spreads out behind it. */
    private fun halo(canvas: Canvas, guides: Guides, palette: PlayerPalette, x: Float, y: Float, seconds: Float, still: Boolean) {
        if (!guides.strong) return
        val t = if (still) 0.4f else seconds * Look.RINGS_PER_SECOND % 1f
        edge.color = ColorMath.withAlpha(palette.marker, ((1f - t) * 230).toInt())
        edge.strokeWidth = 1.1f
        canvas.drawCircle(x, y, Look.RING * (0.4f + 0.6f * t), edge)
    }

    private fun arrow(canvas: Canvas, color: Int, palette: PlayerPalette, x: Float, y: Float, angle: Float, size: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(angle * 180f / PI.toFloat())
        canvas.scale(size, size)
        edge.color = palette.neutralTile
        edge.strokeWidth = 0.22f
        canvas.drawPath(arrowShape, edge)
        fill.color = color
        canvas.drawPath(arrowShape, fill)
        canvas.restore()
    }

    /** Dots walking home along the curve, and an arrow where it reaches the land. */
    private fun drawWay(canvas: Canvas, guides: Guides, palette: PlayerPalette, seconds: Float, still: Boolean, arrowSize: Float) {
        val p = guides.path
        for (i in 0..WAY_POINTS) {
            val t = i / WAY_POINTS.toFloat()
            val u = 1f - t
            val a = u * u * u
            val b = 3 * u * u * t
            val c = 3 * u * t * t
            val d = t * t * t
            wayX[i] = a * p[0] + b * p[2] + c * p[4] + d * p[6]
            wayY[i] = a * p[1] + b * p[3] + c * p[5] + d * p[7]
        }
        val radius = Look.DOT * if (guides.strong) Look.STRONGER else 1f
        val flow = if (still) 0f else seconds * Look.DOTS_SPEED % Look.DOT_EVERY
        for (pass in 0..1) { // all the paper edges first, so no dot covers its neighbour
            var next = Characters.SIZE * 0.5f + flow // clear of the character
            var walked = 0f
            for (i in 1..WAY_POINTS) {
                val dx = wayX[i] - wayX[i - 1]
                val dy = wayY[i] - wayY[i - 1]
                val length = hypot(dx, dy)
                while (length > 0f && next <= walked + length) {
                    val t = (next - walked) / length
                    fill.color = if (pass == 0) palette.neutralTile else palette.ink[0]
                    canvas.drawCircle(wayX[i - 1] + dx * t, wayY[i - 1] + dy * t, if (pass == 0) radius * 1.6f else radius, fill)
                    next += Look.DOT_EVERY
                }
                walked += length
            }
        }
        val angle = atan2(p[7] - p[5], p[6] - p[4])
        arrow(canvas, palette.ink[0], palette, p[6], p[7], angle, arrowSize * 0.8f)
    }

    private companion object {
        const val TAU = (2 * PI).toFloat()
        const val HALF_PI = (PI / 2).toFloat()
        const val WAY_POINTS = 32

        /** An arrow at the edge of the screen stays this far inside. */
        const val EDGE = 6f
        const val ROOM_ABOVE = 10f
    }
}
