package com.genoma.territoryconqueror.character

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.PathParser
import com.genoma.territoryconqueror.effects.EffectsConfig.Characters
import com.genoma.territoryconqueror.game.render.ColorMath
import com.genoma.territoryconqueror.theme.PlayerShades
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws a [CharacterArt] at any size and in any player's colours. Nothing is allocated per frame.
 *
 * Not thread-safe (it reuses its paint): the game thread and the menus each get their own from
 * [CharacterLibrary.sprite].
 */
class CharacterSprite(private val art: CharacterArt) {

    /** True if it rotates towards its heading, false if only its eyes do. */
    val turns: Boolean get() = art.turns

    private val paths: List<Path> = art.layers.map { PathParser.createPathFromPathData(it.path) }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    /** The left and the right eye. Empty for characters without a face (those that turn). */
    private val eyes = arrayOf(RectF(), RectF())

    /** Which of the two [eyes] each layer belongs to. */
    private val eyeOf = IntArray(paths.size)

    /** The height of the eyes, which blinking closes towards. */
    private val eyeLine: Float

    /** Smiling eyes are drawn in the colour of the eyes, or in ink where those are white. */
    private val smileColor: Int

    init {
        val all = RectF()
        val one = RectF()
        fun eachEyeLayer(action: (Int) -> Unit) = art.layers.forEachIndexed { i, layer ->
            if (layer.part != CharacterArt.Part.BODY) {
                paths[i].computeBounds(one, true)
                action(i)
            }
        }
        eachEyeLayer { all.union(one) }
        eyeLine = all.centerY()
        eachEyeLayer { i ->
            eyeOf[i] = if (one.centerX() < all.centerX()) 0 else 1
            eyes[eyeOf[i]].union(one)
        }
        smileColor = art.layers.firstOrNull { it.part == CharacterArt.Part.EYES }?.fill?.takeIf { it != WHITE } ?: INK
    }

    /**
     * @param size how large the art's 100 x 100 square is drawn, centred on (cx, cy).
     * @param heading where the character is going (radians, 0 = right), or NaN to look straight at you.
     * @param tilt leans the whole picture, in degrees. Ignored by characters that turn.
     * @param openEyes 1 = wide open, 0 = closed.
     * @param happy smiles with its eyes.
     * @param fear widens its eyes, from 0 (calm) to 1 (terrified). Like [happy], only for faces.
     */
    fun draw(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        size: Float,
        shades: PlayerShades,
        heading: Float = Float.NaN,
        tilt: Float = 0f,
        openEyes: Float = 1f,
        alpha: Float = 1f,
        happy: Boolean = false,
        fear: Float = 0f,
    ) {
        val looks = !heading.isNaN()
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(size / CharacterArt.SIZE, size / CharacterArt.SIZE)
        if (art.turns) {
            // Drawn facing right. Without a direction, the nose points up and to the right.
            canvas.rotate(if (looks) (heading * 180 / PI).toFloat() else -35f)
        } else if (tilt != 0f) {
            canvas.rotate(tilt)
        }
        canvas.translate(-CharacterArt.SIZE / 2, -CharacterArt.SIZE / 2)

        val lookX = if (looks) cos(heading) else 0f
        val lookY = if (looks) sin(heading) else 0f
        var smiling = false
        for (i in paths.indices) {
            val layer = art.layers[i]
            if (layer.part == CharacterArt.Part.BODY || art.turns) {
                drawLayer(canvas, i, shades, alpha)
                continue
            }
            if (happy) {
                // Once, where the first eye would have been: whatever covers the eyes still does.
                if (!smiling) drawSmilingEyes(canvas, lookX * EYE_REACH, lookY * EYE_REACH, alpha)
                smiling = true
                continue
            }
            val pupil = layer.part == CharacterArt.Part.PUPILS
            val reach = if (pupil) EYE_REACH + PUPIL_REACH else EYE_REACH
            canvas.save()
            canvas.translate(lookX * reach, lookY * reach)
            if (openEyes < 1f) canvas.scale(1f, openEyes.coerceAtLeast(0.08f), 0f, eyeLine)
            if (fear > 0f) {
                val eye = eyes[eyeOf[i]]
                val wide = if (pupil) 1f - Characters.SMALL_PUPILS * fear else 1f + Characters.WIDE_EYES * fear
                canvas.scale(wide, wide, eye.centerX(), eye.centerY())
            }
            drawLayer(canvas, i, shades, alpha)
            canvas.restore()
        }
        canvas.restore()
    }

    /** Two arches, as eyes squeezed shut by a grin. */
    private fun drawSmilingEyes(canvas: Canvas, dx: Float, dy: Float, alpha: Float) {
        paint.style = Paint.Style.STROKE
        paint.color = ColorMath.withAlpha(smileColor, (alpha * 255).toInt())
        for (eye in eyes) {
            if (eye.isEmpty) continue
            val x = eye.centerX() + dx
            val y = eye.centerY() + dy
            val across = eye.width() * 0.4f
            val up = eye.height() * 0.4f
            paint.strokeWidth = (eye.width() * 0.22f).coerceAtLeast(3f)
            canvas.drawArc(x - across, y - up * 0.6f, x + across, y + up * 1.4f, 195f, 150f, false, paint)
        }
    }

    private fun drawLayer(canvas: Canvas, index: Int, shades: PlayerShades, alpha: Float) {
        val layer = art.layers[index]
        val opacity = (layer.opacity * alpha * 255).toInt()
        layer.fill?.let {
            paint.style = Paint.Style.FILL
            paint.color = ColorMath.withAlpha(recolor(it, shades), opacity)
            canvas.drawPath(paths[index], paint)
        }
        layer.stroke?.let {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = layer.strokeWidth
            paint.color = ColorMath.withAlpha(recolor(it, shades), opacity)
            canvas.drawPath(paths[index], paint)
        }
    }

    private fun recolor(color: Int, shades: PlayerShades): Int = when (color) {
        CharacterArt.BASE -> shades.base
        CharacterArt.LIGHT -> shades.light
        CharacterArt.DARK -> shades.dark
        else -> color
    }

    private companion object {
        /** How far the eyes, and the pupils within them, move when looking around. */
        const val EYE_REACH = 3.5f
        const val PUPIL_REACH = 3f

        const val WHITE = 0xFFFFFFFF.toInt()
        const val INK = 0xFF1B1730.toInt()
    }
}
