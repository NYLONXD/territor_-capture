package com.genoma.territoryconqueror.game

import android.util.Log
import java.util.Locale

/**
 * Debug builds only: writes how smoothly the match runs to the log every few seconds, for example:
 *
 *     adb logcat -s ScribblandsFrames
 *     60 fps, 0 slow of 300, work 3.1 ms (worst 7.9), land rebuild worst 2.4 ms
 *
 * "Slow" frames came later than a 60 FPS screen needs them. "Work" is the time the game thread spent
 * on a frame: under 16.6 ms, every frame, is what keeps it smooth.
 */
internal class FrameMeter {
    private var lastFrame = 0L
    private var frames = 0
    private var slow = 0
    private var elapsed = 0L
    private var work = 0L
    private var worstWork = 0L
    private var worstLand = 0L

    /** The loop stopped (paused, no surface): the gap until the next frame doesn't count. */
    fun interrupted() {
        lastFrame = 0L
    }

    fun frame(frameTimeNanos: Long, workNanos: Long, landNanos: Long) {
        if (lastFrame != 0L) {
            val gap = frameTimeNanos - lastFrame
            frames++
            elapsed += gap
            if (gap > SLOW_NANOS) slow++
            work += workNanos
            worstWork = maxOf(worstWork, workNanos)
            worstLand = maxOf(worstLand, landNanos)
        }
        lastFrame = frameTimeNanos
        if (elapsed >= REPORT_NANOS) report()
    }

    private fun report() {
        Log.i(
            TAG,
            String.format(
                Locale.US, "%.0f fps, %d slow of %d, work %.1f ms (worst %.1f), land rebuild worst %.1f ms",
                frames * 1e9 / elapsed, slow, frames, work / 1e6 / frames, worstWork / 1e6, worstLand / 1e6,
            ),
        )
        frames = 0
        slow = 0
        elapsed = 0L
        work = 0L
        worstWork = 0L
        worstLand = 0L
    }

    private companion object {
        const val TAG = "ScribblandsFrames"
        const val REPORT_NANOS = 5_000_000_000L

        /** A frame and a half at 60 FPS: one was missed. */
        const val SLOW_NANOS = 25_000_000L
    }
}
