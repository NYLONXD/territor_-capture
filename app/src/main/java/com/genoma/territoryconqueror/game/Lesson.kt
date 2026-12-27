package com.genoma.territoryconqueror.game

import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.effects.EffectsConfig
import com.genoma.territoryconqueror.effects.EffectsConfig.Capture

/** What a new player is asked to do next. */
enum class LessonStep { LEAVE, LOOP, RETURN, DONE }

/**
 * The first match teaches the game while you play it: leave your land, draw a loop, return home. It
 * only watches the match and says what comes next; nothing about the match is different.
 *
 * Used from the game thread only.
 */
internal class Lesson {

    /** Finished, or the match is over for this player: there is nothing more to show. */
    var over = false
        private set

    /** They closed their first loop. */
    var learned = false
        private set

    private var outSince = NEVER
    private var doneAt = NEVER

    /** The step to show now, or null for none. Call it with every update of the HUD. */
    fun update(world: World, playerId: Int): LessonStep? {
        val me = world.players.getOrNull(playerId)
        if (over || me == null || !me.alive || world.phase == MatchPhase.FINISHED) {
            over = true
            return null
        }
        if (world.phase == MatchPhase.COUNTDOWN) return null
        if (!learned && world.grid.percentOf(me.capturedCells) >= Capture.MIN_PERCENT) {
            learned = true
            doneAt = world.tick
        }
        if (learned) {
            if (seconds(world, doneAt) < EffectsConfig.Lesson.DONE_SECONDS) return LessonStep.DONE
            over = true
            return null
        }
        // Back home with nothing, or their line is gone because they crossed it: from the top.
        if (!me.hasTrail) {
            outSince = NEVER
            return LessonStep.LEAVE
        }
        if (outSince == NEVER) outSince = world.tick
        val out = seconds(world, outSince)
        return when {
            out < EffectsConfig.Lesson.LEFT_SECONDS -> LessonStep.LEAVE // brushing along the border is not leaving
            out < EffectsConfig.Lesson.LOOP_SECONDS -> LessonStep.LOOP
            else -> LessonStep.RETURN
        }
    }

    private fun seconds(world: World, since: Int): Float = (world.tick - since).toFloat() / world.config.ticksPerSecond

    private companion object {
        const val NEVER = -1
    }
}
