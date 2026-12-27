package com.genoma.territoryconqueror.tutorial

/**
 * Every size, timing and the reward of the tutorial, in one place to tune. Lengths are in board
 * cells (a character is about 10 cells wide, you walk 25 a second), times in seconds.
 */
object TutorialConfig {
    /** Paid once: per player (their save) and per phone (its settings). Nothing for skipping. */
    const val REWARD_COINS = 50

    /** The practice page: as large as a Small map. */
    const val PAGE_CELLS = 150

    /** Twice as large as in a match, so the first second of walking doesn't lead straight out of it. */
    const val HOME_RADIUS = 24

    /** Walking this long finishes the first step. */
    const val MOVE_SECONDS = 1f

    /** "Leave your land" stays up at least this long, even for someone who is outside already. */
    const val READ_SECONDS = 1.2f

    /** A line this long is a real trip outside, not a step over the border. */
    const val LINE_CELLS = 6

    /** Without progress for this long, the hint plays again, stronger. */
    const val HINT_SECONDS = 5f

    /** Time to enjoy a finished step before the next one. */
    const val CHEER_SECONDS = 2.2f

    /** From being cut to standing at home again: the knockout's slow motion fits in. */
    const val RESPAWN_SECONDS = 1.2f

    /** The rival whose line is there to be cut. It walks a loop in front of you, over and over. */
    object Target {
        const val SPEED = 9f
        const val HOME_RADIUS = 8

        /** Standing at home before each round. */
        const val REST_SECONDS = 0.7f

        /** How far from you its home is put, at best and at the most different. */
        const val DISTANCE = 46f
        const val DISTANCE_SPREAD = 6f

        /** While its home is between these distances from you, the next round starts there as well. */
        const val NEAR = 28f
        const val FAR = 60f

        /** The loop: it goes this far to each side, and comes this close towards you. */
        const val SIDE = 23f
        const val DEPTH = 18f
    }

    /** The rival who is after your line. */
    object Hunter {
        const val SPEED = 7f

        /** Each time it gets you, it comes back this much slower, down to the slowest. */
        const val SLOWER_EACH_TRY = 0.75f
        const val SLOWEST = 3f

        const val HOME_RADIUS = 6

        /** It keeps this far from your way back home when it turns up. */
        const val CLEAR_OF_WAY_BACK = 30f

        /** It turns up once your line is this long, this far away from you. */
        const val AFTER_CELLS = 14
        const val DISTANCE = 42f
        const val DISTANCE_SPREAD = 5f
    }
}
