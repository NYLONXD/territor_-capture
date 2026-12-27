package com.genoma.territoryconqueror.game

import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.view.Choreographer
import android.view.Surface
import com.genoma.territoryconqueror.BuildConfig
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.game.render.GameRenderer
import com.genoma.territoryconqueror.map.GameMap
import com.genoma.territoryconqueror.theme.GameTheme
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The game loop: a dedicated thread driven by vsync ([Choreographer]) that
 * 1. advances the match through its [WorldDriver] (local simulation in fixed 1/60 s steps, or
 *    the server's snapshots for online play),
 * 2. renders once per frame with interpolation,
 * 3. forwards events and a throttled HUD signal to the [Listener].
 *
 * Simulation and rendering share this one thread, so the renderer always sees a consistent world
 * without locking. Every public method may be called from any thread: work is posted to the loop.
 */
class GameLoop(
    private val renderer: GameRenderer,
    private val listener: Listener,
) : Choreographer.FrameCallback {

    interface Listener {
        /** Called on the game thread about 10 times per second and on state changes. */
        fun onHudUpdate(driver: WorldDriver)

        /** Called on the game thread with this frame's events. Do not keep the list. */
        fun onGameEvents(events: List<GameEvent>, driver: WorldDriver)

        /** Called on the game thread for each beat of the warning on your line, [strength] above 0 up to 1. */
        fun onDangerBeat(strength: Float)
    }

    private val thread = HandlerThread("TerritoryGameLoop", Process.THREAD_PRIORITY_DISPLAY).apply { start() }
    private val handler = Handler(thread.looper)
    private var choreographer: Choreographer? = null

    // --- State confined to the loop thread ---------------------------------------------------
    private var driver: WorldDriver? = null
    private var surface: Surface? = null
    private var paused = false
    private var frameScheduled = false
    private var lastFrameNanos = 0L
    private var framesSinceHud = 0
    private var lastPhase: MatchPhase? = null
    private val eventBuffer = ArrayList<GameEvent>()
    private val meter = if (BuildConfig.DEBUG) FrameMeter() else null

    @Volatile
    private var released = false

    init {
        handler.post { choreographer = Choreographer.getInstance() }
    }

    /**
     * Starts showing a new match, drawn in [theme] on [map]. Both are handed to the renderer here,
     * on the game thread, and stay the same until the next match starts. So does [reducedMotion].
     */
    fun setDriver(newDriver: WorldDriver, theme: GameTheme, map: GameMap, reducedMotion: Boolean) = post {
        renderer.startMatch(theme, map, newDriver.characters, reducedMotion)
        driver = newDriver
        lastFrameNanos = 0L
        lastPhase = null
        listener.onHudUpdate(newDriver)
        requestFrame()
    }

    fun attachSurface(target: Surface, width: Int, height: Int) = post {
        surface = target
        renderer.onSurfaceSize(width, height)
        lastFrameNanos = 0L
        requestFrame()
    }

    /**
     * Detaches the surface. Blocks briefly until the loop has stopped drawing on it: the system
     * destroys the surface as soon as `surfaceDestroyed` returns.
     */
    fun detachSurface() {
        if (released) return
        if (Thread.currentThread() === thread) {
            dropSurface()
            return
        }
        val latch = CountDownLatch(1)
        if (handler.post { dropSurface(); latch.countDown() }) {
            latch.await(500, TimeUnit.MILLISECONDS)
        }
    }

    /** Stops time for solo matches. Online matches ignore it: the room plays on. */
    fun setPaused(value: Boolean) = post {
        if (paused == value) return@post
        paused = value
        lastFrameNanos = 0L
        requestFrame() // when pausing this draws one last frame; when resuming it restarts the loop
    }

    fun release() {
        if (released) return
        // Stop drawing first: the surface may be destroyed right after the caller returns.
        detachSurface()
        released = true
        handler.post {
            choreographer?.removeFrameCallback(this)
            frameScheduled = false
            surface = null
            driver = null
        }
        thread.quitSafely()
    }

    private fun post(action: () -> Unit) {
        if (!released) handler.post(action)
    }

    private fun dropSurface() {
        surface = null
        meter?.interrupted()
        if (frameScheduled) {
            choreographer?.removeFrameCallback(this)
            frameScheduled = false
        }
    }

    private fun requestFrame() {
        val c = choreographer ?: return
        if (frameScheduled || surface == null || driver == null) return
        frameScheduled = true
        c.postFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        frameScheduled = false
        val target = surface ?: return
        val d = driver ?: return
        val startedAt = if (meter != null) System.nanoTime() else 0L

        val stopped = paused && d.canPause
        if (!stopped) {
            val dt = if (lastFrameNanos == 0L) 0.0 else ((frameTimeNanos - lastFrameNanos) / 1_000_000_000.0).coerceIn(0.0, MAX_FRAME_SECONDS)
            lastFrameNanos = frameTimeNanos
            d.advance(dt, eventBuffer)
        }

        draw(target, d)

        val world = d.world
        if (eventBuffer.isNotEmpty()) {
            listener.onGameEvents(eventBuffer, d)
            eventBuffer.clear()
        }
        val beat = renderer.takeDangerBeat()
        if (beat > 0f) listener.onDangerBeat(beat)
        if (++framesSinceHud >= HUD_INTERVAL_FRAMES || world.phase != lastPhase) {
            framesSinceHud = 0
            lastPhase = world.phase
            listener.onHudUpdate(d)
        }

        if (meter != null) {
            if (stopped) meter.interrupted() else meter.frame(frameTimeNanos, System.nanoTime() - startedAt, renderer.takeSlowestLandUpdate())
        }

        // Keep the loop running while playing. After a match ends, let the final animations play
        // out, then go idle to save battery.
        if (!stopped && !d.settled) requestFrame()
    }

    private fun draw(target: Surface, d: WorldDriver) {
        val canvas = try {
            target.lockHardwareCanvas()
        } catch (e: IllegalArgumentException) {
            return
        } catch (e: IllegalStateException) {
            return
        }
        try {
            renderer.render(canvas, d.world, d.alpha, d.now, d.localPlayerId, d.names, d.guides)
        } finally {
            target.unlockCanvasAndPost(canvas)
        }
    }

    private companion object {
        const val MAX_FRAME_SECONDS = 0.25
        const val HUD_INTERVAL_FRAMES = 6
    }
}
