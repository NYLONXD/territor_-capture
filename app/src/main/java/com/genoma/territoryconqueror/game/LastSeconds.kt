package com.genoma.territoryconqueror.game

import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.effects.EffectsConfig

/** Finds the moments to tick at the end of a match: once for each of its last seconds. */
internal class LastSeconds {

    private var ticked = 0

    /** The second to tick for now, or 0. Call it with every update of the clock. */
    fun next(phase: MatchPhase, secondsRemaining: Int): Int {
        val second = if (isLastSeconds(phase, secondsRemaining)) secondsRemaining else 0
        val fresh = second != ticked
        ticked = second
        return if (fresh) second else 0
    }
}

/** Whether the clock should pulse red. */
internal fun isLastSeconds(phase: MatchPhase, secondsRemaining: Int): Boolean =
    phase == MatchPhase.PLAYING && secondsRemaining in 1..EffectsConfig.LastSeconds.FROM
