package com.genoma.territoryconqueror.game

import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.core.net.ProtocolException
import com.genoma.territoryconqueror.core.net.SnapshotApplier
import com.genoma.territoryconqueror.core.net.SnapshotFrame
import com.genoma.territoryconqueror.online.NetworkMatch

/**
 * Online play: shows the server's world a little in the past, smoothly.
 *
 * Snapshots arrive about 30 times a second with network jitter. The driver keeps a display clock
 * ([now], in server ticks) a short [delayTicks] behind the newest snapshot and always holds the
 * snapshot just ahead of that clock, so positions interpolate between the last two. The delay
 * grows when the buffer runs dry and shrinks again on a steady connection.
 *
 * Nothing is predicted locally: the server decides everything, so what you see is always what
 * happened. The cost is latency (your turns show up roughly one round trip plus ~0.1 s later).
 */
class NetworkDriver(private val match: NetworkMatch) : WorldDriver {

    private val applier = SnapshotApplier(match.config)
    private val pending = ArrayDeque<SnapshotFrame>()
    private val tps = match.config.ticksPerSecond

    override val world: World get() = applier.world
    override val names: List<String> get() = match.names
    override val characters: List<String> get() = match.characters
    override val localPlayerId: Int get() = match.localPlayerId
    override val canPause: Boolean = false

    private var started = false
    private var clock = 0.0
    private var delayTicks = INITIAL_DELAY_TICKS
    private var steadySeconds = 0.0
    private val skipped = ArrayList<GameEvent>()
    private var desynced = false

    /** Called (on the game thread) if the snapshot stream breaks; the owner should reconnect. */
    var onDesync: (() -> Unit)? = null

    override val now: Float get() = clock.toFloat()

    override var alpha: Float = 1f
        private set

    override fun advance(dtSeconds: Double, events: MutableList<GameEvent>) {
        while (true) pending.addLast(match.frames.poll() ?: break)

        if (!started) {
            val first = pending.removeFirstOrNull() ?: return
            apply(first, events)
            clock = first.tick.toDouble()
            started = true
        }

        val finished = world.phase == MatchPhase.FINISHED
        val newest = pending.lastOrNull()?.tick ?: world.tick
        val lag = (newest - delayTicks) - clock

        when {
            // Far behind (the app was in the background, or the connection hiccuped): jump ahead.
            lag > JUMP_TICKS -> {
                clock = (newest - delayTicks).toDouble()
                while (pending.isNotEmpty() && pending.first().tick <= clock) {
                    apply(pending.removeFirst(), skipped)
                }
                // Sounds from the skipped stretch would all play at once: keep only the result.
                skipped.filterIsInstanceTo(events, GameEvent.MatchFinished::class.java)
                skipped.clear()
            }

            // Gently speed up or slow down towards the target delay (never noticeable).
            else -> {
                val rate = when {
                    finished && pending.isEmpty() -> 1.0
                    lag > 2 -> 1.08
                    lag < -2 -> 0.92
                    else -> 1.0
                }
                clock += dtSeconds * tps * rate
            }
        }

        // Hold the snapshot just ahead of the clock: interpolate from the previous one to it.
        while (pending.isNotEmpty() && clock >= world.tick) apply(pending.removeFirst(), events)

        if (!finished && world.phase != MatchPhase.FINISHED && clock > world.tick) {
            // Ran out of snapshots: wait for the next one and allow a longer delay from now on.
            clock = world.tick.toDouble()
            delayTicks = minOf(delayTicks + 1, MAX_DELAY_TICKS)
            steadySeconds = 0.0
        } else {
            steadySeconds += dtSeconds
            if (steadySeconds > 5.0 && delayTicks > MIN_DELAY_TICKS) {
                delayTicks--
                steadySeconds = 0.0
            }
        }

        val from = applier.previousTick
        val to = world.tick
        alpha = if (to > from) ((clock - from) / (to - from)).toFloat().coerceIn(0f, 1f) else 1f
    }

    /** Applies one frame. A frame that does not fit means the stream is broken: stop and resync. */
    private fun apply(frame: SnapshotFrame, out: MutableList<GameEvent>) {
        if (desynced) return
        try {
            applier.apply(frame, out)
        } catch (e: ProtocolException) {
            desynced = true
            pending.clear()
            onDesync?.invoke()
        }
    }

    override val settled: Boolean
        get() = desynced ||
            (world.phase == MatchPhase.FINISHED && pending.isEmpty() && clock - world.finishedAtTick > IDLE_AFTER_FINISH_TICKS)

    private companion object {
        const val INITIAL_DELAY_TICKS = 5
        const val MIN_DELAY_TICKS = 3
        const val MAX_DELAY_TICKS = 14
        const val JUMP_TICKS = 40
        const val IDLE_AFTER_FINISH_TICKS = 150
    }
}
