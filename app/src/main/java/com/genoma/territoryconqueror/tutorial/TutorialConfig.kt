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

    /** The arrows, the dotted way home and the ghost hand. */
    object Look {
        /** Length of an arrow, and how much larger everything gets when the hint is repeated. */
        const val ARROW = 13f
        const val STRONGER = 1.35f
        const val POP_SECONDS = 0.3f

        /** Arrows bounce towards what they point at: how far, and how often a second. */
        const val BOUNCE = 3.5f
        const val BOUNCES_PER_SECOND = 1.4f

        /** The tip of the arrow out of your land is this far outside; the one on a line this far off it. */
        const val OVER_BORDER = 8f
        const val OFF_LINE = 3f

        /** The ring around a repeated hint. */
        const val RING = 13f
        const val RINGS_PER_SECOND = 0.9f

        /** The way home: size of its dots, one every so many cells, how fast they walk, how wide it swings. */
        const val DOT = 1.05f
        const val DOT_EVERY = 5f
        const val DOTS_SPEED = 9f
        const val CURVE = 0.45f

        /** How often a hint checks whether its place still makes sense, and how far off an exit may get. */
        const val RETHINK_TICKS = 10
        const val FAR_EXIT = 50f

        /** How quickly the arrow on a line follows it: the share of the gap closed each tick. */
        const val GLIDE = 0.12f

        /** With the rival coming, your line pulses as if they were this close to it. */
        const val ALARM_DISTANCE = 13f

        /** The ghost hand: one round of press, drag and let go, and how dark the rest of the screen gets. */
        const val HAND_ROUND_MS = 2400
        const val HAND_DRAG_DP = 38f
        const val DIM = 0.42f
    }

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

        /** And this far from every part of your line: there has to be time to see it coming. */
        const val CLEAR_OF_LINE = 28f

        /** It turns up once your line is this long, this far away from you. */
        const val AFTER_CELLS = 14
        const val DISTANCE = 42f
        const val DISTANCE_SPREAD = 5f
    }
}
