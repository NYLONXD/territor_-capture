package com.genoma.territoryconqueror.game.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.genoma.territoryconqueror.character.CharacterSprite
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.Player
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.effects.EffectsConfig.Knockout
import com.genoma.territoryconqueror.effects.EffectsConfig.Shake
import com.genoma.territoryconqueror.effects.EffectsConfig.SlowMotion
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Players being taken out: the character bursts into paint, its line breaks into pieces, the screen
 * shakes, and when it was you, the effects run in slow motion for a moment.
 *
 * It notices knockouts by watching the world, so it works the same for solo and online matches, and
 * only ever changes the picture. Everything is reused: nothing is allocated per frame.
 *
 * Works in board coordinates, like [LandPainter].
 */
internal class KnockoutPainter(private val density: Float) {

    private val wasAlive = BooleanArray(PlayerIds.MAX)
    private val lines = Array(PlayerIds.MAX) { TrailMemory() }

    /** Seconds since each player burst, or -1. */
    private val burst = FloatArray(PlayerIds.MAX) { -1f }

    /** Splashes lying on the page: they grow, stay and fade. */
    private val splashes = Particles(Knockout.SPLASH_POOL, gravity = 0f, drag = 0f, fade = Knockout.SPLASH_FADE)

    /** Drops and trail pieces in the air. */
    private val flying = Particles(Knockout.FLYING_POOL, gravity = Knockout.GRAVITY, drag = Knockout.DRAG)

    private val shapes = Array(SHAPES) { splashShape(Random(41L + it)) }
    private val shake = ScreenShake()
    private var still = false

    /** Seconds of slow motion left, in real time. */
    private var slowLeft = 0f

    /** How fast effects run right now: 1, or less in slow motion. */
    val speed: Float get() = slowMotionSpeed(slowLeft)

    /** While you have just been taken out: the camera stays with this spot. */
    val holding: Boolean get() = slowLeft > 0f
    var holdX = 0f
        private set
    var holdY = 0f
        private set

    /** How far the picture is off right now, in pixels. */
    val shakeX: Float get() = shake.x
    val shakeY: Float get() = shake.y

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Starts over for the match in [world]. */
    fun reset(world: World) {
        splashes.clear()
        flying.clear()
        shake.stop()
        slowLeft = 0f
        burst.fill(-1f)
        for (line in lines) line.forget()
        for (p in world.players) wasAlive[p.id] = p.alive
    }

    /**
     * Looks for players taken out since the last frame, and moves everything on.
     *
     * @param seconds real time since the last frame.
     * @param view the part of the board on screen.
     * @param still no flying, shaking or slow motion: only a splash that fades (reduced motion).
     */
    fun update(world: World, now: Float, seconds: Float, palette: PlayerPalette, trailWidths: FloatArray, view: RectF, still: Boolean, localPlayerId: Int) {
        this.still = still
        slowLeft = (slowLeft - seconds).coerceAtLeast(0f)
        val slowed = seconds * speed
        splashes.update(slowed)
        flying.update(slowed)
        shake.update(seconds)
        for (id in burst.indices) if (burst[id] >= 0f) burst[id] += slowed

        for (p in world.players) {
            if (p.alive) {
                lines[p.id].remember(p.trail)
            } else if (wasAlive[p.id]) {
                // Joining or coming back to a match, some have been out for a while: no show for them.
                if (abs(now - p.eliminatedAtTick) < world.config.ticksPerSecond) knockOut(p, world, palette, trailWidths[p.id], view, localPlayerId)
                lines[p.id].forget()
            }
            wasAlive[p.id] = p.alive
        }
    }

    private fun knockOut(p: Player, world: World, palette: PlayerPalette, trailWidth: Float, view: RectF, localPlayerId: Int) {
        burst[p.id] = 0f
        splash(p.x, p.y, Knockout.SPLASH_SIZE, 0f, palette.player[p.id])
        if (still) return

        for (k in 0 until Knockout.SMALL_SPLASHES) {
            val angle = (k + splashes.random()) * TAU / Knockout.SMALL_SPLASHES
            val reach = splashes.random(Knockout.SMALL_REACH_MIN, Knockout.SMALL_REACH_MAX)
            val size = splashes.random(Knockout.SMALL_SPLASH_MIN, Knockout.SMALL_SPLASH_MAX)
            // It lands after flying there.
            splash(p.x + cos(angle) * reach, p.y + sin(angle) * reach, size, reach / Knockout.DROP_SPEED_MAX, palette.player[p.id])
        }
        throwDrops(p, palette)
        breakLine(p, palette, trailWidth)

        val mine = p.id == localPlayerId
        when {
            localPlayerId == PlayerIds.NONE -> Unit // scenery behind the menus
            mine -> shake.start(Shake.YOU_ARE_OUT_DP * density)
            p.eliminatedBy == localPlayerId && world.players[localPlayerId].alive -> shake.start(Shake.YOU_GOT_ONE_DP * density)
            view.contains(p.x, p.y) -> shake.start(Shake.OTHERS_DP * density)
        }
        if (mine) {
            slowLeft = SlowMotion.SECONDS
            holdX = p.x
            holdY = p.y
        }
    }

    private fun splash(x: Float, y: Float, size: Float, delay: Float, color: Int) = splashes.throwOne(
        x = x, y = y, vx = 0f, vy = 0f, size = size, life = Knockout.SPLASH_SECONDS, spin = 0f, color = color,
        delay = delay, shape = (splashes.random() * SHAPES).toInt(),
    )

    private fun throwDrops(p: Player, palette: PlayerPalette) {
        for (k in 0 until Knockout.DROPS) {
            val angle = (k + flying.random()) * TAU / Knockout.DROPS
            val fast = flying.random(Knockout.DROP_SPEED_MIN, Knockout.DROP_SPEED_MAX)
            flying.throwOne(
                x = p.x, y = p.y, vx = cos(angle) * fast, vy = sin(angle) * fast - Knockout.LIFT,
                size = flying.random(Knockout.DROP_MIN, Knockout.DROP_MAX),
                life = flying.random(Knockout.DROP_LIFE_MIN, Knockout.DROP_LIFE_MAX),
                spin = 0f,
                color = when (k % 4) {
                    0 -> palette.trailCore[p.id]
                    1 -> palette.edge[p.id]
                    else -> palette.player[p.id]
                },
                shape = DROP,
            )
        }
    }

    /** The line snaps into pieces, one after another from the player back towards home. */
    private fun breakLine(p: Player, palette: PlayerPalette, width: Float) {
        lines[p.id].cut(p.x, p.y, Knockout.PIECES, Knockout.PIECE_LENGTH) { x, y, degrees, half, fromPlayer ->
            flying.throwOne(
                x = x, y = y,
                vx = flying.random(-Knockout.PIECE_SPEED, Knockout.PIECE_SPEED),
                vy = flying.random(-Knockout.PIECE_SPEED, Knockout.PIECE_SPEED) - Knockout.PIECE_LIFT,
                size = half,
                life = flying.random(Knockout.PIECE_LIFE_MIN, Knockout.PIECE_LIFE_MAX),
                spin = flying.random(-Knockout.PIECE_SPIN, Knockout.PIECE_SPIN),
                color = palette.player[p.id],
                delay = fromPlayer * Knockout.BREAK_SECONDS,
                angle = degrees,
                thickness = width / 2,
                shape = PIECE,
                seenWaiting = true,
            )
        }
    }

    /** What lies on the page, under the lines and players. */
    fun drawSplashes(canvas: Canvas, view: RectF) {
        if (!splashes.busy) return
        for (i in 0 until splashes.capacity) {
            val opacity = splashes.opacity(i)
            if (opacity <= 0f) continue
            val x = splashes.x[i]
            val y = splashes.y[i]
            val size = splashes.size[i] * (if (still) 1f else landing(splashes.grown(i, Knockout.SPLASH_GROW_SECONDS)))
            if (outside(view, x, y, size * 1.5f)) continue
            val color = splashes.color[i]
            // A wet edge below it, like the cut edge of the paper.
            drawShape(canvas, i, x, y + Knockout.SPLASH_DEPTH, size, ColorMath.lerp(color, BLACK, 0.28f), opacity)
            drawShape(canvas, i, x, y, size, color, opacity)
        }
    }

    private fun drawShape(canvas: Canvas, i: Int, x: Float, y: Float, size: Float, color: Int, opacity: Float) {
        paint.color = ColorMath.withAlpha(color, (opacity * 255).toInt())
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(splashes.angle[i])
        canvas.scale(size, size)
        canvas.drawPath(shapes[splashes.shape[i]], paint)
        canvas.restore()
    }

    /** What flies over the page, and the characters bursting. */
    fun drawFlying(canvas: Canvas, world: World, palette: PlayerPalette, sprites: List<CharacterSprite>, spriteSize: Float, view: RectF) {
        if (flying.busy) {
            for (i in 0 until flying.capacity) {
                val opacity = flying.opacity(i)
                if (opacity <= 0f) continue
                val x = flying.x[i]
                val y = flying.y[i]
                val size = flying.size[i]
                if (outside(view, x, y, size + flying.thickness[i])) continue
                val alpha = (opacity * 255).toInt()
                paint.color = ColorMath.withAlpha(flying.color[i], alpha)
                if (flying.shape[i] == DROP) {
                    canvas.drawCircle(x, y, size * (0.5f + 0.5f * opacity), paint)
                    continue
                }
                val wide = flying.thickness[i]
                canvas.save()
                canvas.translate(x, y)
                canvas.rotate(flying.angle[i])
                canvas.drawRoundRect(-size, -wide, size, wide, wide * 0.5f, wide * 0.5f, paint)
                paint.color = ColorMath.withAlpha(ColorMath.lerp(flying.color[i], WHITE, 0.45f), alpha)
                canvas.drawRect(-size, -wide * 0.36f, size, wide * 0.36f, paint)
                canvas.restore()
            }
        }
        if (still) return
        for (p in world.players) {
            val t = burst[p.id] / Knockout.BURST_SECONDS
            if (t < 0f || t >= 1f || p.alive) continue
            sprites.getOrNull(p.id)?.draw(
                canvas, p.x, p.y, spriteSize * (1f + Knockout.BURST_GROWTH * t), palette.theme.players[p.id],
                heading = p.heading, alpha = 1f - t * t,
            )
        }
    }

    private fun outside(view: RectF, x: Float, y: Float, reach: Float) =
        x + reach < view.left || x - reach > view.right || y + reach < view.top || y - reach > view.bottom

    /** Splat: quickly out, a little too far, and back. */
    private fun landing(t: Float): Float {
        val u = t - 1f
        return (u * u * (2.6f * u + 1.6f) + 1f).coerceAtLeast(0.05f)
    }

    private companion object {
        const val SHAPES = 3
        const val DROP = 1
        const val PIECE = 2
        const val TAU = (2 * PI).toFloat()
        const val BLACK = 0xFF000000.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()

        /** A splash of paint about 1 across from its centre: uneven fingers, and a few loose drops. */
        fun splashShape(random: Random): Path = Path().apply {
            val points = 18
            val xs = FloatArray(points)
            val ys = FloatArray(points)
            for (k in 0 until points) {
                val reach = if (k % 2 == 0) 0.74f + 0.3f * random.nextFloat() else 0.48f + 0.12f * random.nextFloat()
                val angle = (k + 0.35f * (random.nextFloat() - 0.5f)) * TAU / points
                xs[k] = cos(angle) * reach
                ys[k] = sin(angle) * reach
            }
            moveTo((xs[points - 1] + xs[0]) / 2, (ys[points - 1] + ys[0]) / 2)
            for (k in 0 until points) {
                val after = (k + 1) % points
                quadTo(xs[k], ys[k], (xs[k] + xs[after]) / 2, (ys[k] + ys[after]) / 2)
            }
            close()
            repeat(4) {
                val angle = random.nextFloat() * TAU
                val reach = 1.08f + 0.28f * random.nextFloat()
                addCircle(cos(angle) * reach, sin(angle) * reach, 0.07f + 0.08f * random.nextFloat(), Path.Direction.CW)
            }
        }
    }
}
