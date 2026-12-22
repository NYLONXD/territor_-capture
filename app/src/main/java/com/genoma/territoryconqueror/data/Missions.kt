package com.genoma.territoryconqueror.data

import com.genoma.territoryconqueror.core.model.MatchOutcome
import com.genoma.territoryconqueror.core.model.MatchResult
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** What a mission counts. */
enum class MissionGoal {
    MATCHES, WINS, TAKEDOWNS, CAPTURED, HELD, SURVIVED;

    /** "Win 5 matches". */
    fun title(target: Int): String = when (this) {
        MATCHES -> if (target == 1) "Play a match" else "Play $target matches"
        WINS -> if (target == 1) "Win a match" else "Win $target matches"
        TAKEDOWNS -> if (target == 1) "Take out a rival" else "Take out $target rivals"
        CAPTURED -> "Capture $target% of the page in total"
        HELD -> "Hold $target% at once in a match"
        SURVIVED -> if (target == 1) "Survive a match to the end" else "Survive $target matches to the end"
    }
}

/** One small task for today. */
data class Mission(
    /** Saved when its reward is collected: never change an existing id. */
    val id: String,
    val goal: MissionGoal,
    val target: Int,
    /** In coins. */
    val reward: Int,
) {
    val title: String get() = goal.title(target)
}

/**
 * Daily missions: three a day, each about something else. Everyone gets the same ones on the same
 * day. Solo and online matches both count.
 */
object Missions {
    const val PER_DAY = 3

    val pool: List<Mission> = listOf(
        Mission("play3", MissionGoal.MATCHES, 3, 30),
        Mission("play5", MissionGoal.MATCHES, 5, 50),
        Mission("win1", MissionGoal.WINS, 1, 40),
        Mission("win2", MissionGoal.WINS, 2, 70),
        Mission("takedown2", MissionGoal.TAKEDOWNS, 2, 40),
        Mission("takedown4", MissionGoal.TAKEDOWNS, 4, 70),
        Mission("capture40", MissionGoal.CAPTURED, 40, 40),
        Mission("capture80", MissionGoal.CAPTURED, 80, 70),
        Mission("hold15", MissionGoal.HELD, 15, 30),
        Mission("hold30", MissionGoal.HELD, 30, 60),
        Mission("survive1", MissionGoal.SURVIVED, 1, 30),
        Mission("survive3", MissionGoal.SURVIVED, 3, 60),
    )

    fun forDay(day: Long): List<Mission> =
        pool.shuffled(Random(day)).distinctBy { it.goal }.take(PER_DAY)
}

/** What the player has done on one day: enough to tell how far every mission is. */
data class MissionTally(
    val day: Long = DailyReward.NEVER,
    val matches: Int = 0,
    val wins: Int = 0,
    val takedowns: Int = 0,
    /** Percent of the page captured, summed over the day's matches. */
    val captured: Float = 0f,
    /** Largest share of the page held at once, in percent. */
    val held: Float = 0f,
    val survived: Int = 0,
    /** Ids of missions whose reward was collected. */
    val collected: Set<String> = emptySet(),
) {
    /** This tally if it is from [today], else a fresh one: every day starts at zero. */
    fun on(today: Long): MissionTally = if (day == today) this else MissionTally(day = today)

    /** After one more finished match. */
    fun plus(result: MatchResult, playerId: Int): MissionTally {
        val me = result.standings.getOrNull(playerId) ?: return this
        return copy(
            matches = matches + 1,
            wins = wins + if (result.outcomeFor(playerId) == MatchOutcome.VICTORY) 1 else 0,
            takedowns = takedowns + me.eliminations,
            captured = captured + me.capturedCells * 100f / result.totalCells,
            held = max(held, me.peakPercent),
            survived = survived + if (me.alive) 1 else 0,
        )
    }

    /** How far [mission] is, up to its target. */
    fun progress(mission: Mission): Int = progress(mission.goal, mission.target)

    fun progress(goal: MissionGoal, target: Int): Int = min(
        target,
        when (goal) {
            MissionGoal.MATCHES -> matches
            MissionGoal.WINS -> wins
            MissionGoal.TAKEDOWNS -> takedowns
            MissionGoal.CAPTURED -> captured.toInt()
            MissionGoal.HELD -> held.toInt()
            MissionGoal.SURVIVED -> survived
        },
    )

    fun isDone(mission: Mission): Boolean = progress(mission) >= mission.target
    fun canCollect(mission: Mission): Boolean = isDone(mission) && mission.id !in collected
}
