package com.genoma.territoryconqueror.effects

import kotlin.math.sqrt

/**
 * Every size and timing of the match effects, in one place to tune. Nothing here changes the rules:
 * these numbers are only seen, heard and felt.
 *
 * Units: lengths on the board are in cells (a character is about 7 cells wide, a trail 3), times are
 * in seconds unless the name says otherwise, volumes and opacities go from 0 to 1.
 *
 * Many effects have a small and a big end (`..._SMALL`, `..._BIG`): how far a capture gets from one
 * to the other is its [Capture.strength].
 */
object EffectsConfig {

    /** New land filling in. */
    object Capture {
        /** How long new land takes to fill outward from where the loop closed. */
        const val FILL_SECONDS = 0.3f

        /** How long its bright edge goes on glowing after that. */
        const val GLOW_SECONDS = 0.3f

        /** The starting territories drawing themselves at the beginning of a match. */
        const val OPENING_SECONDS = 0.6f

        /** Width of the bright edge. */
        const val EDGE_SMALL = 1.0f
        const val EDGE_BIG = 2.4f

        /** Opacity of the bright edge, and of the shine over the new land, at the start. */
        const val EDGE_OPACITY = 0.95f
        const val SHINE_OPACITY = 0.7f

        /** Smaller gains than this (in percent of the page) just appear: no edge, confetti, "+x%" or pop. */
        const val MIN_PERCENT = 0.2f

        /** A capture of this many percent of the page, or more, gets the biggest effects. */
        const val FULL_PERCENT = 12f

        /** How big the effects of a capture are: 0 at [MIN_PERCENT] of the page, 1 from [FULL_PERCENT] on. */
        fun strength(percent: Float): Float =
            sqrt(((percent - MIN_PERCENT) / (FULL_PERCENT - MIN_PERCENT)).coerceIn(0f, 1f))
    }

    /** Scraps of paper thrown up by the edge of new land. */
    object Confetti {
        /** Scraps that can be in the air at once. They are made once and reused; the oldest go first. */
        const val POOL = 160

        /** Scraps per capture. */
        const val COUNT_SMALL = 6
        const val COUNT_BIG = 44

        /** Rivals' captures get this share of them. */
        const val RIVAL_SHARE = 0.5f

        /** Half the length of a scrap. */
        const val SIZE_MIN = 0.45f
        const val SIZE_MAX = 0.85f

        /** How fast scraps fly outward, and up the screen, in cells per second. */
        const val SPEED_MIN = 5f
        const val SPEED_MAX = 15f
        const val LIFT = 11f

        /** How fast they come down again (cells per second, per second) and lose speed. */
        const val GRAVITY = 26f
        const val DRAG = 1.8f

        /** How long each one lives. The last part of it, it fades. */
        const val LIFE_MIN = 0.55f
        const val LIFE_MAX = 0.95f
        const val FADE = 0.35f

        /** Turns per second. */
        const val SPIN = 1.6f
    }

    /** The "+4.6%" rising from your character. */
    object GainText {
        const val SECONDS = 1.15f
        const val SIZE_SMALL_DP = 18f
        const val SIZE_BIG_DP = 32f

        /** It pops in: how long that takes, and how far it shoots past its size on the way. */
        const val POP_SECONDS = 0.22f
        const val POP_OVERSHOOT = 1.9f

        /** How far it rises. */
        const val RISE_DP = 34f
    }

    /** Your score at the top left. */
    object Score {
        /** How long it takes to count to its new value. */
        const val COUNT_MS = 450

        /** The bounce when you gain land: how long, and how much larger at its highest. */
        const val BOUNCE_MS = 520
        const val BOUNCE_SMALL = 0.12f
        const val BOUNCE_BIG = 0.34f
    }

    /** Volumes are shares of the player's own effects volume. A pitch of 1 is the sound as made. */
    object Sound {
        const val POP_VOLUME_SMALL = 0.55f
        const val POP_VOLUME_BIG = 1f

        /** Big captures pop deeper. */
        const val POP_PITCH_SMALL = 1.3f
        const val POP_PITCH_BIG = 0.8f

        /** The chime under the pop. */
        const val CHIME_VOLUME_SMALL = 0.3f
        const val CHIME_VOLUME_BIG = 0.9f
        const val CHIME_PITCH_SMALL = 1f
        const val CHIME_PITCH_BIG = 1.3f

        /** The two quiet notes of any line that made it home. */
        const val TRAIL_DONE_VOLUME = 0.3f
    }

    object Vibration {
        /** Length and force (1 to 255) of the tap for a capture. */
        const val CAPTURE_MS_SMALL = 10
        const val CAPTURE_MS_BIG = 26
        const val CAPTURE_FORCE_SMALL = 55
        const val CAPTURE_FORCE_BIG = 150
    }

    /** From [small] to [big], by [strength] (0..1). */
    fun between(small: Float, big: Float, strength: Float): Float = small + (big - small) * strength
}
