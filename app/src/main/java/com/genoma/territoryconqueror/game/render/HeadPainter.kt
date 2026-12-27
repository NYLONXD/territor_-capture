package com.genoma.territoryconqueror.game.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.genoma.territoryconqueror.character.CharacterArt
import com.genoma.territoryconqueror.character.CharacterSprite
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.effects.EffectsConfig.Characters
import com.genoma.territoryconqueror.theme.PlayerShades
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws the characters on the page, alive: they trot, lean into turns, blink, smile with their eyes
 * after a capture, get scared for their line, and the leader wears a crown. Characters drawn from
 * above have no face to show, so they hop for joy and shiver instead.
 *
 * Only the picture moves: a player is always exactly where the engine says. Works in board
 * coordinates and allocates nothing per frame.
 */
internal class HeadPainter {

    private val moods = Moods()
    private var still = false

    /** Seconds, on the effects' clock. */
    private var time = 0f

    /** Who wears the crown right now, or [PlayerIds.NONE]. */
    val leader: Int get() = moods.leader

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val dark = ColorMath.withAlpha(BLACK, (Characters.SHADOW_OPACITY * 255).toInt())
        shader = RadialGradient(0f, 0f, 1f, intArrayOf(dark, dark, BLACK and 0xFFFFFF), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    /** Both in the characters' own units (100 across). The crown stands on (0, 0). */
    private val crown = Path().apply {
        moveTo(-15f, 0f)
        lineTo(-17f, -13f)
        lineTo(-8f, -6.5f)
        lineTo(0f, -17f)
        lineTo(8f, -6.5f)
        lineTo(17f, -13f)
        lineTo(15f, 0f)
        close()
    }
    private val drop = Path().apply {
        moveTo(0f, -9f)
        cubicTo(2f, -4f, 5.5f, -1f, 5.5f, 3f)
        cubicTo(5.5f, 6f, 3f, 8.5f, 0f, 8.5f)
        cubicTo(-3f, 8.5f, -5.5f, 6f, -5.5f, 3f)
        cubicTo(-5.5f, -1f, -2f, -4f, 0f, -9f)
        close()
    }

    fun reset(world: World) {
        moods.reset(world)
        time = 0f
    }

    /**
     * @param seconds real time since the last frame, [slowed] the same on the effects' clock.
     * @param rivalDistance how far the nearest rival is from each player's line, in cells.
     * @param still faces only, no trotting, leaning or hopping (reduced motion).
     */
    fun update(world: World, alpha: Float, seconds: Float, slowed: Float, rivalDistance: FloatArray, still: Boolean) {
        this.still = still
        time += slowed
        moods.update(world, alpha, seconds, rivalDistance)
    }

    /** Soft and on the ground: a little smaller while the character is in the air. */
    fun drawShadow(canvas: Canvas, id: Int, sprite: CharacterSprite, x: Float, y: Float) {
        val size = Characters.SIZE * (1f - Characters.SHADOW_SHRINK * lift(id, sprite))
        canvas.save()
        canvas.translate(x, y + Characters.SIZE * 0.41f)
        canvas.scale(size * 0.44f, size * 0.17f)
        canvas.drawCircle(0f, 0f, 1f, shadowPaint)
        canvas.restore()
    }

    fun draw(canvas: Canvas, id: Int, sprite: CharacterSprite, shades: PlayerShades, x: Float, y: Float, heading: Float) {
        val happy = moods.happy(id)
        val fear = if (happy) 0f else moods.fear[id]
        val top = sprite.turns
        val lean = if (still) 0f else moods.turn[id]
        val tilt = if (still) 0f else Characters.WADDLE_DEGREES * sin(step(id)) + lean * leanDirection(heading)
        val shiver = if (still || !top) 0f else Characters.SHIVER * fear * sin(time * Characters.SHIVERS_PER_SECOND * TAU)
        val cx = x + shiver
        val cy = y - lift(id, sprite)
        sprite.draw(
            canvas, cx, cy, Characters.SIZE, shades,
            heading = if (top) heading + lean * TAU / 360f else heading, // seen from above, it steers into the turn
            tilt = tilt,
            openEyes = if (still) 1f else openEyes(time, id),
            happy = happy,
            fear = fear,
        )

        val crowned = id == moods.leader
        if (!crowned && fear < 0.1f) return
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(Characters.SIZE / CharacterArt.SIZE, Characters.SIZE / CharacterArt.SIZE)
        if (fear >= 0.1f) drawSweat(canvas, id, fear)
        if (crowned) {
            if (!top) canvas.rotate(tilt)
            drawCrown(canvas)
        }
        canvas.restore()
    }

    /** How far off the ground, in cells. */
    private fun lift(id: Int, sprite: CharacterSprite): Float {
        if (still) return 0f
        // Highest in the middle of a step, when it stands upright.
        val bob = Characters.BOB * abs(cos(step(id)))
        return if (sprite.turns) bob + Characters.HOP * moods.hop(id) else bob
    }

    private fun step(id: Int) = time * Characters.STEPS_PER_SECOND * TAU + id

    private fun drawCrown(canvas: Canvas) {
        val size = Characters.CROWN_SIZE * if (still) 1f else popIn(moods.leaderFor / Characters.CROWN_POP_SECONDS)
        canvas.translate(0f, CROWN_Y)
        canvas.scale(size, size)
        fill.color = GOLD
        canvas.drawPath(crown, fill)
        line.color = GOLD_RIM
        line.strokeWidth = 2.6f
        canvas.drawPath(crown, line)
        fill.color = RUBY
        canvas.drawCircle(0f, -17f, 3f, fill)
        canvas.drawCircle(0f, -4f, 2.2f, fill)
    }

    /** A drop of sweat running down beside the forehead, over and over. */
    private fun drawSweat(canvas: Canvas, id: Int, fear: Float) {
        val t = if (still) 0.3f else (time / Characters.SWEAT_SECONDS + id * 0.3f) % 1f
        val alpha = (fear * (1f - t * t) * 255).toInt()
        canvas.save()
        canvas.translate(38f, -34f + Characters.SWEAT_FALL * t)
        canvas.scale(Characters.SWEAT_SIZE, Characters.SWEAT_SIZE)
        line.color = ColorMath.withAlpha(WATER_RIM, alpha)
        line.strokeWidth = 3f
        canvas.drawPath(drop, line)
        fill.color = ColorMath.withAlpha(WATER, alpha)
        canvas.drawPath(drop, fill)
        canvas.restore()
    }

    private companion object {
        const val TAU = (2 * PI).toFloat()

        /** Where the crown stands, from the middle of the picture: on top of every head. */
        const val CROWN_Y = -34f

        const val BLACK = 0xFF000000.toInt()

        /** The gold of the crown on the results screen. */
        const val GOLD = 0xFFFFC83D.toInt()
        const val GOLD_RIM = 0xFFC98A0B.toInt()
        const val RUBY = 0xFFE2483D.toInt()
        const val WATER = 0xFFC9EEFF.toInt()
        const val WATER_RIM = 0xFF2F6FA8.toInt()
    }
}
