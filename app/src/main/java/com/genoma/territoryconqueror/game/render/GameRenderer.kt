package com.genoma.territoryconqueror.game.render

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.genoma.territoryconqueror.character.CharacterLibrary
import com.genoma.territoryconqueror.character.CharacterSprite
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.layout.ArenaCamera
import com.genoma.territoryconqueror.core.model.CharacterPerks
import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.core.model.Player
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.Trail
import com.genoma.territoryconqueror.effects.EffectsConfig
import com.genoma.territoryconqueror.effects.EffectsConfig.Camera as Follow
import com.genoma.territoryconqueror.effects.EffectsConfig.Capture
import com.genoma.territoryconqueror.effects.EffectsConfig.Characters
import com.genoma.territoryconqueror.effects.EffectsConfig.Confetti
import com.genoma.territoryconqueror.effects.EffectsConfig.Danger as DangerConfig
import com.genoma.territoryconqueror.effects.EffectsConfig.GainText
import com.genoma.territoryconqueror.effects.EffectsConfig.SlowMotion
import com.genoma.territoryconqueror.map.GameMap
import com.genoma.territoryconqueror.theme.GameTheme
import com.genoma.territoryconqueror.theme.GameThemes
import com.genoma.territoryconqueror.tutorial.TutorialConfig.Look
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draws a [World] onto a canvas. It reads the world and never modifies it.
 *
 * Runs on the game thread between simulation steps, so it always sees a consistent snapshot.
 *
 * Layers, bottom to top: the map around the page ([MapPainter]), the round page with everyone's land
 * ([LandPainter]), paint on the page, trails, effects, the tutorial's arrows ([GuidePainter]), heads
 * with names, and the mini-map. A camera
 * ([ArenaCamera]) follows the local player; before and after the match, and while watching, it shows
 * the whole page. The characters are [HeadPainter]'s, knockouts [KnockoutPainter]'s. The effects'
 * sizes and timings are in [EffectsConfig].
 *
 * Nothing is allocated per frame: paints and paths are reused, and land shapes are only rebuilt when
 * land changes hands.
 *
 * Colours come from [palette], which [startMatch] replaces. The renderer never
 * reads Compose state, so the theme and the map stay fixed for the whole match.
 */
class GameRenderer(private val density: Float, private val characters: CharacterLibrary) {

    /** Colour tables of the current theme. Only touched on the game thread. */
    private var palette = PlayerPalette(GameThemes.Default)

    /** Everyone's character, by player id. */
    private var sprites: List<CharacterSprite> = emptyList()

    private val camera = ArenaCamera()

    // Where the camera is heading, itself moving gently: how far ahead of the player it looks, and
    // how many cells it shows (0 = not following anyone yet).
    private var aheadX = 0f
    private var aheadY = 0f
    private var followCells = 0f

    private val land = LandPainter()
    private val scenery = MapPainter()
    private val confetti = Particles(Confetti.POOL)
    private val knockouts = KnockoutPainter(density)
    private val heads = HeadPainter()
    private val guidePainter = GuidePainter()

    /** How far the nearest rival is from each player's line, in cells ([DangerConfig.RANGE] is safe). */
    private val rivalDistance = FloatArray(PlayerIds.MAX) { DangerConfig.RANGE }

    /** The warning on your own line, and its latest beat (0 = none) until the loop has asked for it. */
    private val danger = Danger()
    private var dangerBeat = 0f

    /** No confetti, bounces or map motion, by the player's choice ([startMatch]) or the phone's. */
    private var reducedMotion = false
    private var still = false

    /** The part of the board on screen, in board cells. */
    private val view = RectF()

    private var renderedGrid: Grid? = null
    private var lastNow = 0f

    /** The time effects run on, in ticks: like the match's, but slower in slow motion. */
    private var effectNow = 0f

    private val trailPath = Path()
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    private var trailWidths = FloatArray(PlayerIds.MAX) { TRAIL_WIDTH }

    // "+3.2%" floating up from the local player after a capture.
    private var seenCapturedCells = 0
    private var gainText = ""
    private var gainStrength = 0f
    private var gainStart = Float.NEGATIVE_INFINITY

    /**
     * Gets ready for a match drawn in [theme] on [map]. Called on the game thread when a match
     * starts, never during one (the first time a map is used, its art is painted here). [characterIds]
     * are indexed by player id. [reducedMotion] keeps the effects calm.
     */
    fun startMatch(theme: GameTheme, map: GameMap, characterIds: List<String>, reducedMotion: Boolean = false) {
        this.reducedMotion = reducedMotion
        if (theme != palette.theme || map != palette.map) palette = PlayerPalette(theme, map)
        scenery.setMap(map)
        sprites = characterIds.map(characters::sprite)
        // The Wide line perk draws a thicker trail: as wide as the land it will leave.
        trailWidths = FloatArray(PlayerIds.MAX) { id -> TRAIL_WIDTH * CharacterPerks.of(characterIds.getOrNull(id)).lineWidth }
    }

    /** The longest it took to redraw the land's outlines since this was last asked, in nanoseconds. */
    fun takeSlowestLandUpdate(): Long = land.takeSlowestUpdate()

    /** How strong the danger beat is that started since this was last asked (up to 1), or 0. */
    fun takeDangerBeat(): Float = dangerBeat.also { dangerBeat = 0f }

    /** Called on the game thread whenever the surface size changes. */
    fun onSurfaceSize(width: Int, height: Int) = camera.setView(width.toFloat(), height.toFloat())

    /**
     * @param alpha interpolation between the previous and current player positions (0..1).
     * @param now fractional tick for animations.
     * @param localPlayerId the player this phone controls: the camera follows them.
     * @param names display names by player id, shown above the rivals.
     * @param guides the tutorial's arrows. It also gets no mini-map, which would only distract.
     */
    fun render(canvas: Canvas, world: World, alpha: Float, now: Float, localPlayerId: Int, names: List<String>, guides: Guides? = null) {
        canvas.drawColor(palette.screen)
        if (camera.viewWidth <= 0f || camera.viewHeight <= 0f) return
        val dt = beginFrame(world, alpha, now, localPlayerId, alarm = guides?.alarm == true)
        moveCamera(world, alpha, dt, localPlayerId)
        canvas.save()
        canvas.translate(knockouts.shakeX, knockouts.shakeY)
        drawPage(canvas, world, alpha, now, localPlayerId, guides)
        drawLabels(canvas, world, alpha, now, localPlayerId, names)
        canvas.restore()
        if (guides != null) {
            locate(guides, world, alpha, localPlayerId)
        } else if (following(world, localPlayerId)) {
            drawMiniMap(canvas, world, alpha, localPlayerId)
        }
    }

    /** Tells the tutorial where the player and its hint are on the screen, to put its words beside them. */
    private fun locate(guides: Guides, world: World, alpha: Float, localPlayerId: Int) {
        val me = world.players[localPlayerId]
        guides.scale = camera.scale
        guides.meX = camera.screenX(headX(me, alpha))
        guides.meY = camera.screenY(headY(me, alpha))
        when {
            guides.arrow != Guides.Arrow.NONE -> {
                guides.spotX = camera.screenX(guides.arrowX)
                guides.spotY = camera.screenY(guides.arrowY)
            }

            guides.showPath -> {
                guides.spotX = camera.screenX(guides.path[6])
                guides.spotY = camera.screenY(guides.path[7])
            }

            else -> {
                guides.spotX = guides.meX
                guides.spotY = guides.meY
            }
        }
    }

    /**
     * The match as scenery for the menus: nobody to follow, no names, no mini-map. The camera
     * wanders slowly around the page.
     */
    fun renderScenery(canvas: Canvas, world: World, alpha: Float, now: Float) {
        canvas.drawColor(palette.screen)
        if (camera.viewWidth <= 0f || camera.viewHeight <= 0f) return
        val dt = beginFrame(world, alpha, now, PlayerIds.NONE)
        val seconds = now / world.config.ticksPerSecond
        camera.moveTowards(
            targetX = world.grid.center + cos(seconds * 0.07f) * world.grid.radius * 0.3f,
            targetY = world.grid.center + sin(seconds * 0.11f) * world.grid.radius * 0.35f,
            cellsAcross = SCENERY_CELLS,
            dt = dt,
            quickness = 1f,
        )
        drawPage(canvas, world, alpha, now, PlayerIds.NONE)
    }

    /**
     * Moves the effects on, and starts over for a new match. Returns the time since the last frame in
     * seconds.
     */
    private fun beginFrame(world: World, alpha: Float, now: Float, localPlayerId: Int, alarm: Boolean = false): Float {
        if (world.grid !== renderedGrid) {
            renderedGrid = world.grid
            camera.reset()
            followCells = 0f
            lastNow = now
            effectNow = now
            seenCapturedCells = world.players.getOrNull(localPlayerId)?.capturedCells ?: 0
            gainStart = Float.NEGATIVE_INFINITY
            confetti.clear()
            knockouts.reset(world)
            heads.reset(world)
            danger.reset()
        }
        val dt = ((now - lastNow) / world.config.ticksPerSecond).coerceIn(0f, 0.25f)
        lastNow = now
        still = reducedMotion || !ValueAnimator.areAnimatorsEnabled()
        knockouts.update(world, now, dt, palette, trailWidths, view, still, localPlayerId)
        val slowed = dt * knockouts.speed
        effectNow += slowed * world.config.ticksPerSecond
        confetti.update(slowed)
        for (p in world.players) rivalDistance[p.id] = nearestRival(world, p)
        if (localPlayerId in world.players.indices && world.phase == MatchPhase.PLAYING) {
            val distance = if (alarm) min(rivalDistance[localPlayerId], Look.ALARM_DISTANCE) else rivalDistance[localPlayerId]
            dangerBeat = max(dangerBeat, danger.update(distance, dt))
        } else {
            danger.reset()
        }
        heads.update(world, alpha, dt, slowed, rivalDistance, still)
        return dt
    }

    private fun drawPage(canvas: Canvas, world: World, alpha: Float, now: Float, localPlayerId: Int, guides: Guides? = null) {
        // Behind the menus, captures stay quiet: no confetti under the buttons.
        val scraps = if (still || localPlayerId == PlayerIds.NONE) null else confetti
        land.update(world, effectNow, palette, scraps, still, localPlayerId)
        scenery.prepare(world.grid)
        // The map's own motion (water, falling leaves) stops too.
        scenery.time = if (still) 0f else effectNow / world.config.ticksPerSecond
        // A shaking picture shows a little more at the sides.
        val shaken = max(abs(knockouts.shakeX), abs(knockouts.shakeY))
        val halfWidth = (camera.viewWidth / 2 + shaken) / camera.scale
        val halfHeight = (camera.viewHeight / 2 + shaken) / camera.scale
        view.set(camera.x - halfWidth, camera.y - halfHeight, camera.x + halfWidth, camera.y + halfHeight)
        canvas.save()
        canvas.translate(camera.viewWidth / 2, camera.viewHeight / 2)
        canvas.scale(camera.scale, camera.scale)
        canvas.translate(-camera.x, -camera.y)
        scenery.drawSurroundings(canvas, view)
        land.draw(canvas, palette, effectNow, scenery, view)
        // Paint on the page and falling leaves come under every line, so they never hide one.
        knockouts.drawSplashes(canvas, view)
        if (!still) scenery.drawDrift(canvas, view)
        drawTrails(canvas, world, alpha, localPlayerId)
        drawTrailBreaks(canvas, world, alpha, now)
        knockouts.drawFlying(canvas, world, palette, sprites, Characters.SIZE, view)
        drawConfetti(canvas)
        if (guides != null) guidePainter.draw(canvas, guides, palette, now, world.config.ticksPerSecond, view, still)
        drawHeads(canvas, world, alpha, now, localPlayerId)
        canvas.restore()
    }

    // ---------------------------------------------------------------------------------------------
    // Camera
    // ---------------------------------------------------------------------------------------------

    /** True while the camera should stay with the local player rather than show the whole page. */
    private fun following(world: World, localPlayerId: Int): Boolean {
        val me = world.players.getOrNull(localPlayerId) ?: return false
        return me.alive && when (world.phase) {
            // A look at the whole page first, then swoop down to the player.
            MatchPhase.COUNTDOWN -> world.countdownTicksLeft < SWOOP_SECONDS * world.config.ticksPerSecond
            MatchPhase.PLAYING -> true
            MatchPhase.FINISHED -> false
        }
    }

    private fun moveCamera(world: World, alpha: Float, dt: Float, localPlayerId: Int) {
        if (knockouts.holding) {
            // You were just taken out: a close look in slow motion, then back to the whole page.
            camera.moveTowards(knockouts.holdX, knockouts.holdY, ArenaCamera.followCells(0f) * SlowMotion.ZOOM, dt, SlowMotion.CAMERA_QUICKNESS)
            return
        }
        if (!following(world, localPlayerId)) {
            camera.moveTowards(world.grid.center, world.grid.center, ArenaCamera.overviewCells(world.grid.size), dt, Follow.OVERVIEW_QUICKNESS)
            followCells = 0f // start afresh next time
            return
        }
        val me = world.players[localPlayerId]
        val h = shownHeading(me, alpha)
        val wanted = ArenaCamera.followCells(world.grid.ownedPercent(localPlayerId))
        if (followCells == 0f) {
            followCells = wanted
            aheadX = 0f
            aheadY = 0f
        }
        followCells = eased(followCells, wanted, dt, Follow.ZOOM_QUICKNESS)
        aheadX = eased(aheadX, cos(h) * Follow.LOOK_AHEAD, dt, Follow.LOOK_QUICKNESS)
        aheadY = eased(aheadY, sin(h) * Follow.LOOK_AHEAD, dt, Follow.LOOK_QUICKNESS)
        camera.moveTowards(
            // A little ahead of the player, to see what is coming.
            targetX = headX(me, alpha) + aheadX,
            targetY = headY(me, alpha) + aheadY,
            cellsAcross = followCells,
            dt = dt,
            quickness = if (world.phase == MatchPhase.COUNTDOWN) Follow.SWOOP_QUICKNESS else Follow.FOLLOW_QUICKNESS,
        )
    }

    private fun headX(p: Player, alpha: Float) = if (p.alive) p.prevX + (p.x - p.prevX) * alpha else p.x
    private fun headY(p: Player, alpha: Float) = if (p.alive) p.prevY + (p.y - p.prevY) * alpha else p.y

    // ---------------------------------------------------------------------------------------------
    // Trails
    // ---------------------------------------------------------------------------------------------

    private fun drawTrails(canvas: Canvas, world: World, alpha: Float, localPlayerId: Int) {
        for (p in world.players) {
            if (!p.alive || !p.hasTrail) continue
            buildTrailPath(p.trail, headX(p, alpha), headY(p, alpha))

            // Exposed and threatened: your line glows and swells with every beat. Held still, it just glows.
            val threat = if (p.id == localPlayerId) danger.level else 0f
            val beat = if (still) 0.5f else danger.pulse
            val warning = threat * (DangerConfig.GLOW + DangerConfig.GLOW_BEAT * beat)
            val width = trailWidths[p.id] * if (still) 1f else 1f + DangerConfig.SWELL * threat * beat
            if (palette.trailOutlined) {
                // On a map: a dark outline, so the line reads on any ground.
                if (warning >= 1f) {
                    trailPaint.color = ColorMath.withAlpha(palette.player[p.id], warning.toInt())
                    trailPaint.strokeWidth = width * 2.2f
                    canvas.drawPath(trailPath, trailPaint)
                }
                trailPaint.color = palette.trailUnder[p.id]
                trailPaint.strokeWidth = width * 1.4f
            } else {
                trailPaint.color = ColorMath.withAlpha(palette.player[p.id], (palette.theme.board.trailGlowAlpha + warning).toInt())
                trailPaint.strokeWidth = width * 1.55f
            }
            canvas.drawPath(trailPath, trailPaint)
            trailPaint.color = ColorMath.withAlpha(palette.player[p.id], if (palette.trailOutlined) 240 else 215)
            trailPaint.strokeWidth = width
            canvas.drawPath(trailPath, trailPaint)
            trailPaint.color = palette.trailCore[p.id]
            trailPaint.strokeWidth = width * 0.36f
            canvas.drawPath(trailPath, trailPaint)
        }
    }

    /** One smooth curve through the trail's points, ending at the player. */
    private fun buildTrailPath(trail: Trail, headX: Float, headY: Float) {
        trailPath.rewind()
        val start = min(1, trail.size - 1) // its round end then just reaches over the border of home
        trailPath.moveTo(trail.x(start), trail.y(start))
        var k = start + 2
        while (k + 2 < trail.size) {
            trailPath.quadTo(trail.x(k), trail.y(k), (trail.x(k) + trail.x(k + 2)) / 2, (trail.y(k) + trail.y(k + 2)) / 2)
            k += 2
        }
        val last = trail.size - 1
        trailPath.quadTo(trail.x(last), trail.y(last), headX, headY)
    }

    /** How far the nearest rival is from [p]'s line, in cells. [DangerConfig.RANGE] when there is no danger. */
    private fun nearestRival(world: World, p: Player): Float {
        if (!p.alive || !p.hasTrail) return DangerConfig.RANGE
        var best = DangerConfig.RANGE * DangerConfig.RANGE
        for (e in world.players) {
            if (e.id == p.id || !e.alive || !p.trail.mayBeNear(e.x, e.y, DangerConfig.RANGE)) continue
            for (k in 0 until p.trail.size) {
                val dx = e.x - p.trail.x(k)
                val dy = e.y - p.trail.y(k)
                best = min(best, dx * dx + dy * dy)
            }
        }
        return sqrt(best)
    }

    // ---------------------------------------------------------------------------------------------
    // Heads & effects
    // ---------------------------------------------------------------------------------------------

    private fun drawHeads(canvas: Canvas, world: World, alpha: Float, now: Float, localPlayerId: Int) {
        // All the shadows first, so none falls on another character.
        for (p in world.players) {
            if (!p.alive) continue
            val x = headX(p, alpha)
            val y = headY(p, alpha)
            if (p.id == localPlayerId && world.phase == MatchPhase.COUNTDOWN) {
                // "This is you": a beacon pulse while the countdown runs.
                val pulse = (now % 45f) / 45f
                ringPaint.strokeWidth = 0.8f
                ringPaint.color = ColorMath.withAlpha(palette.player[p.id], ((1f - pulse) * 220).toInt())
                canvas.drawCircle(x, y, HEAD_RADIUS * (1.1f + pulse * 1.8f), ringPaint)
            }
            sprites.getOrNull(p.id)?.let { heads.drawShadow(canvas, p.id, it, x, y) }
        }
        for (p in world.players) if (p.id != localPlayerId) drawHead(canvas, p, alpha)
        world.players.getOrNull(localPlayerId)?.let { drawHead(canvas, it, alpha) } // nobody covers you
    }

    private fun drawHead(canvas: Canvas, p: Player, alpha: Float) {
        if (!p.alive) return
        val sprite = sprites.getOrNull(p.id) ?: return
        heads.draw(canvas, p.id, sprite, palette.theme.players[p.id], headX(p, alpha), headY(p, alpha), shownHeading(p, alpha))
    }

    /** Someone ran into their own line and lost it: a quick ring around the head. */
    private fun drawTrailBreaks(canvas: Canvas, world: World, alpha: Float, now: Float) {
        for (p in world.players) {
            val sinceBreak = now - p.lastTrailBreakTick
            if (p.alive && sinceBreak >= 0f && sinceBreak < BREAK_TICKS) {
                val t = sinceBreak / BREAK_TICKS
                ringPaint.color = ColorMath.withAlpha(palette.marker, ((1f - t) * 210).toInt())
                ringPaint.strokeWidth = 1.2f * (1f - t) + 0.1f
                canvas.drawCircle(headX(p, alpha), headY(p, alpha), HEAD_RADIUS * (1.1f + t * 1.6f), ringPaint)
            }
        }
    }

    /** The scraps of paper in the air, turning over as they fly. */
    private fun drawConfetti(canvas: Canvas) {
        if (!confetti.busy) return
        for (i in 0 until confetti.capacity) {
            val opacity = confetti.opacity(i)
            if (opacity <= 0f) continue
            val x = confetti.x[i]
            val y = confetti.y[i]
            val half = confetti.size[i]
            if (x + half < view.left || x - half > view.right || y + half < view.top || y - half > view.bottom) continue
            fillPaint.color = ColorMath.withAlpha(confetti.color[i], (opacity * 255).toInt())
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(confetti.angle[i])
            canvas.scale(1f, 0.3f + 0.7f * abs(cos(confetti.angle[i] * 0.03f)))
            canvas.drawRect(-half, -half * 0.65f, half, half * 0.65f, fillPaint)
            canvas.restore()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Text and mini-map (in screen pixels, so they stay crisp)
    // ---------------------------------------------------------------------------------------------

    private fun drawLabels(canvas: Canvas, world: World, alpha: Float, now: Float, localPlayerId: Int, names: List<String>) {
        for (p in world.players) {
            if (!p.alive || p.id == localPlayerId) continue
            val name = names.getOrNull(p.id) ?: continue
            drawText(canvas, name, camera.screenX(headX(p, alpha)), camera.screenY(headY(p, alpha)) - roomAbove(p.id), 12f * density, palette.ink[p.id], 255)
        }

        val me = world.players.getOrNull(localPlayerId) ?: return
        if (me.capturedCells != seenCapturedCells) {
            val percent = world.grid.percentOf(me.capturedCells - seenCapturedCells)
            seenCapturedCells = me.capturedCells
            if (percent >= Capture.MIN_PERCENT) {
                gainText = gainLabel(percent)
                gainStrength = Capture.strength(percent)
                gainStart = now
            }
        }
        val seconds = (now - gainStart) / world.config.ticksPerSecond
        val t = seconds / GainText.SECONDS
        if (me.alive && t in 0f..1f) {
            val x = camera.screenX(headX(me, alpha))
            val y = camera.screenY(headY(me, alpha)) - roomAbove(me.id) - if (still) 0f else t * GainText.RISE_DP * density
            val size = EffectsConfig.between(GainText.SIZE_SMALL_DP, GainText.SIZE_BIG_DP, gainStrength) * density
            val pop = if (still) 1f else popIn(seconds / GainText.POP_SECONDS)
            canvas.save()
            canvas.scale(pop, pop, x, y)
            drawText(canvas, gainText, x, y, size, palette.ink[localPlayerId], ((1f - t * t) * 255).toInt())
            canvas.restore()
        }
    }

    /** From the middle of a character to the text above it, in pixels: clear of the crown, if it wears one. */
    private fun roomAbove(id: Int): Float =
        if (id == heads.leader) Characters.SIZE * 0.52f * camera.scale + 9f * density else Characters.SIZE * 0.44f * camera.scale + 5f * density

    /** Text with an outline in the page's colour, readable on top of anything. */
    private fun drawText(canvas: Canvas, text: String, x: Float, y: Float, size: Float, color: Int, alpha: Int) {
        textPaint.textSize = size
        textPaint.style = Paint.Style.STROKE
        textPaint.strokeJoin = Paint.Join.ROUND
        textPaint.strokeWidth = size * 0.28f
        textPaint.color = ColorMath.withAlpha(palette.neutralTile, alpha * 9 / 10)
        canvas.drawText(text, x, y, textPaint)
        textPaint.style = Paint.Style.FILL
        textPaint.color = ColorMath.withAlpha(color, alpha)
        canvas.drawText(text, x, y, textPaint)
    }

    /**
     * The whole page at the top centre, between your score and the scoreboard (lined up with the
     * top of those cards), with a dot for everyone.
     */
    private fun drawMiniMap(canvas: Canvas, world: World, alpha: Float, localPlayerId: Int) {
        val radius = MINI_MAP_RADIUS_DP * density
        val cx = camera.viewWidth / 2f
        val cy = radius + (MINI_MAP_RIM_DP + MINI_MAP_MARGIN_TOP_DP) * density
        val scale = radius / world.grid.radius
        fillPaint.color = ColorMath.withAlpha(BLACK, 40)
        canvas.drawCircle(cx, cy + 2f * density, radius + 3f * density, fillPaint)
        fillPaint.color = palette.boardOutline
        canvas.drawCircle(cx, cy, radius + MINI_MAP_RIM_DP * density, fillPaint)

        canvas.save()
        canvas.translate(cx - radius, cy - radius)
        canvas.scale(scale, scale)
        land.drawMini(canvas, palette)
        canvas.restore()

        for (p in world.players) {
            if (!p.alive) continue
            val x = cx - radius + headX(p, alpha) * scale
            val y = cy - radius + headY(p, alpha) * scale
            val mine = p.id == localPlayerId
            fillPaint.color = if (mine) palette.marker else PlayerPalette.WHITE
            canvas.drawCircle(x, y, (if (mine) 4.4f else 3.4f) * density, fillPaint)
            fillPaint.color = if (mine) PlayerPalette.WHITE else palette.edge[p.id]
            canvas.drawCircle(x, y, 2.3f * density, fillPaint)
        }
    }

    companion object {
        /** For the rings around a character, in board cells. */
        private const val HEAD_RADIUS = Characters.SIZE * 0.36f

        private const val TRAIL_WIDTH = 3.2f // what a finished line leaves behind (CaptureEngine.LINE_RADIUS)
        private const val SWOOP_SECONDS = 2f
        private const val SCENERY_CELLS = 104f
        private const val BREAK_TICKS = 26f
        private const val BLACK = 0xFF000000.toInt()

        private const val MINI_MAP_RADIUS_DP = 42f
        private const val MINI_MAP_RIM_DP = 2.5f

        /** Same as the top padding of the HUD cards (Hud.kt). */
        private const val MINI_MAP_MARGIN_TOP_DP = 16f
    }
}

/** Part of the way from [from] to [to]: after 1/[quickness] seconds about a third is left, at any frame rate. */
internal fun eased(from: Float, to: Float, seconds: Float, quickness: Float): Float =
    from + (to - from) * (1f - exp(-seconds * quickness))

/** Grows from half size to full, shooting a little past it on the way. */
internal fun popIn(t: Float): Float {
    if (t >= 1f) return 1f
    val u = t.coerceAtLeast(0f) - 1f
    val s = GainText.POP_OVERSHOOT
    return 0.5f + 0.5f * (u * u * ((s + 1f) * u + s) + 1f)
}

/** "+4.6%", or "+5%" when it is exactly that. */
internal fun gainLabel(percent: Float): String = "+" + String.format(Locale.US, "%.1f", percent).removeSuffix(".0") + "%"
