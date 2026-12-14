package com.territoryconqueror.game

import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.view.Choreographer
import android.view.Surface
import com.territoryconqueror.core.engine.World
import com.territoryconqueror.core.model.GameEvent
import com.territoryconqueror.core.model.MatchPhase
import com.territoryconqueror.game.render.GameRenderer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The game loop: a dedicated thread driven by vsync ([Choreographer]) that
 * 1. advances the [World] in fixed 1/60 s steps (accumulator pattern, so speed is identical on
 *    60/90/120 Hz screens and under load),
 * 2. renders once per frame with interpolation between the last two steps,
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
        fun onHudUpdate(world: World)

        /** Called on the game thread with this frame's events. Do not keep the list. */
        fun onGameEvents(events: List<GameEvent>)
    }

    private val thread = HandlerThread("TerritoryGameLoop", Process.THREAD_PRIORITY_DISPLAY).apply { start() }
    private val handler = Handler(thread.looper)
    private var choreographer: Choreographer? = null

    // --- State confined to the loop thread ---------------------------------------------------
    private var world: World? = null
    private var surface: Surface? = null
    private var paused = false
    private var frameScheduled = false
    private var lastFrameNanos = 0L
    private var accumulator = 0.0
    private var alpha = 0f
    private var framesSinceHud = 0
    private var lastPhase: MatchPhase? = null
    private val eventBuffer = ArrayList<GameEvent>()

    @Volatile
    private var released = false

    init {
        handler.post { choreographer = Choreographer.getInstance() }
    }

    /** Starts simulating and drawing a new match. */
    fun setWorld(newWorld: World) = post {
        world = newWorld
        accumulator = 0.0
        alpha = 0f
        lastFrameNanos = 0L
        lastPhase = null
        listener.onHudUpdate(newWorld)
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
            world = null
        }
        thread.quitSafely()
    }

    private fun post(action: () -> Unit) {
        if (!released) handler.post(action)
    }

    private fun dropSurface() {
        surface = null
        if (frameScheduled) {
            choreographer?.removeFrameCallback(this)
            frameScheduled = false
        }
    }

    private fun requestFrame() {
        val c = choreographer ?: return
        if (frameScheduled || surface == null || world == null) return
        frameScheduled = true
        c.postFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        frameScheduled = false
        val target = surface ?: return
        val w = world ?: return

        if (!paused) {
            val stepSeconds = 1.0 / w.config.ticksPerSecond
            if (lastFrameNanos != 0L) {
                val dt = ((frameTimeNanos - lastFrameNanos) / 1_000_000_000.0).coerceIn(0.0, MAX_FRAME_SECONDS)
                accumulator += dt
            }
            lastFrameNanos = frameTimeNanos
            var steps = 0
            while (accumulator >= stepSeconds && steps < MAX_STEPS_PER_FRAME) {
                w.step()
                accumulator -= stepSeconds
                steps++
            }
            if (steps == MAX_STEPS_PER_FRAME) accumulator = 0.0 // far behind: drop time instead of spiralling
            alpha = (accumulator / stepSeconds).toFloat()
        }

        draw(target, w)

        w.drainEventsTo(eventBuffer)
        if (eventBuffer.isNotEmpty()) {
            listener.onGameEvents(eventBuffer)
            eventBuffer.clear()
        }
        if (++framesSinceHud >= HUD_INTERVAL_FRAMES || w.phase != lastPhase) {
            framesSinceHud = 0
            lastPhase = w.phase
            listener.onHudUpdate(w)
        }

        // Keep the loop running while playing. After a match ends, let the final animations play
        // out, then go idle to save battery.
        val settled = w.phase == MatchPhase.FINISHED && w.tick - w.finishedAtTick > IDLE_AFTER_FINISH_TICKS
        if (!paused && !settled) requestFrame()
    }

    private fun draw(target: Surface, w: World) {
        val canvas = try {
            target.lockHardwareCanvas()
        } catch (e: IllegalArgumentException) {
            return
        } catch (e: IllegalStateException) {
            return
        }
        try {
            renderer.render(canvas, w, alpha)
        } finally {
            target.unlockCanvasAndPost(canvas)
        }
    }

    private companion object {
        const val MAX_FRAME_SECONDS = 0.25
        const val MAX_STEPS_PER_FRAME = 8
        const val HUD_INTERVAL_FRAMES = 6
        const val IDLE_AFTER_FINISH_TICKS = 150
    }
}
