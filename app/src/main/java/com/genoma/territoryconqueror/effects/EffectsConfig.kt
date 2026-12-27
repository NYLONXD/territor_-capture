package com.genoma.territoryconqueror.effects

import kotlin.math.sqrt

/**
 * Every size and timing of the match effects, in one place to tune. Nothing here changes the rules:
 * these numbers are only seen, heard and felt.
 *
 * Units: lengths on the board are in cells (a character is about 10 cells wide, a trail 3), times are
 * in seconds unless the name says otherwise, volumes and opacities go from 0 to 1.
 *
 * Many effects have a small and a big end (`..._SMALL`, `..._BIG`): how far a capture gets from one
 * to the other is its [Capture.strength].
 */
object EffectsConfig {

    /** The characters on the page. Only their pictures: how close counts as a hit is the engine's. */
    object Characters {
        /** The square a character is drawn on; most fill three quarters of it. It was 10 before. */
        const val SIZE = 14f

        /** Trotting along: steps (left and right) per second, how far it tips and how high it bobs. */
        const val STEPS_PER_SECOND = 2.6f
        const val WADDLE_DEGREES = 5f
        const val BOB = 0.55f

        /** Leaning into a turn: degrees for each radian per second it turns, at most, and how quickly. */
        const val LEAN_PER_TURN = 2.2f
        const val LEAN_MAX = 16f
        const val LEAN_QUICKNESS = 11f

        /** Blinking: about how often, and how long the eyes take to close and open. */
        const val BLINK_EVERY_SECONDS = 3.1f
        const val BLINK_SECONDS = 0.16f

        /** Smiling eyes after a capture: how long, for a small one and a big one. */
        const val HAPPY_SECONDS_SMALL = 0.8f
        const val HAPPY_SECONDS_BIG = 1.5f

        /** Characters seen from above hop for joy instead: how high, and how often in that time. */
        const val HOP = 2.4f
        const val HOPS = 3

        /** Scared: from a rival this close to their line (in cells), and at its worst this close. */
        const val SCARED_AT = 17f
        const val TERRIFIED_AT = 7f
        const val FEAR_QUICKNESS = 9f

        /** Scared eyes: how much larger the whites get, and how much smaller the pupils. */
        const val WIDE_EYES = 0.24f
        const val SMALL_PUPILS = 0.42f

        /** The drop of sweat: how long each takes to run down, how far (100 is the character) and its size. */
        const val SWEAT_SECONDS = 0.75f
        const val SWEAT_FALL = 20f
        const val SWEAT_SIZE = 1.15f

        /** Characters seen from above shiver as well. */
        const val SHIVER = 0.4f
        const val SHIVERS_PER_SECOND = 11f

        /** The soft shadow: how dark in the middle, and how much it shrinks per cell off the ground. */
        const val SHADOW_OPACITY = 0.32f
        const val SHADOW_SHRINK = 0.06f

        /** The leader's crown: its size, how long it takes to pop up, and the lead (in percent) to win it. */
        const val CROWN_SIZE = 1f
        const val CROWN_POP_SECONDS = 0.3f
        const val CLEAR_LEAD_PERCENT = 0.3f
    }

    /** The page and the land on it. Lengths in cells. */
    object Arena {
        /** The classic page: how strongly the grain of the paper and the pencil doodles show. */
        const val GRAIN_OPACITY = 0.16f
        const val DOODLE_OPACITY = 0.15f

        /** One place for a doodle every this many cells each way, and the share of places that get one. */
        const val DOODLE_SPACING = 27f
        const val DOODLE_DENSITY = 0.6f

        /** The line around the page. */
        const val BORDER = 1.5f

        /** Land: how clearly its pattern shows, in any theme (0 = plain, 2 = barely, 6 = soft, 12 = bold). */
        const val PATTERN_CONTRAST = 6f

        /** Its line, and how thick the paper looks. */
        const val LAND_LINE = 0.75f
        const val LAND_LINE_INK = 0.95f
        const val LAND_THICKNESS = 1.9f

        /** The shadow of land on the page: how far down it reaches past the edge, and how dark it is. */
        const val LAND_SHADOW = 0.9f
        const val LAND_SHADOW_OPACITY = 0.16f
    }

    /**
     * Following you across the page. How far out it goes as your land grows is in `ArenaCamera`.
     * The higher a quickness, the faster it catches up.
     */
    object Camera {
        const val FOLLOW_QUICKNESS = 5.5f

        /** It looks this many cells ahead of you, and swings round gently when you turn. */
        const val LOOK_AHEAD = 8f
        const val LOOK_QUICKNESS = 3f

        /** It zooms out slowly, so a big capture does not make the picture jump. */
        const val ZOOM_QUICKNESS = 1.6f

        /** The swoop down to you during the countdown, and back up to the whole page. */
        const val SWOOP_QUICKNESS = 3f
        const val OVERVIEW_QUICKNESS = 2.5f
    }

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

    /** A player bursting into paint, and their line breaking apart. */
    object Knockout {
        /** Splashes on the page, and drops and pieces in the air, that can be there at once. */
        const val SPLASH_POOL = 28
        const val FLYING_POOL = 210

        /** The character swells and fades: how long that takes, and by how much. */
        const val BURST_SECONDS = 0.2f
        const val BURST_GROWTH = 0.7f

        /** The big splash where they were (from its centre to its edge), and the depth of its wet edge. */
        const val SPLASH_SIZE = 8.5f
        const val SPLASH_DEPTH = 0.45f

        /** Splashes take this long to land, stay, and fade in the last part of their life. */
        const val SPLASH_GROW_SECONDS = 0.16f
        const val SPLASH_SECONDS = 2.4f
        const val SPLASH_FADE = 0.4f

        /** Small splashes around it: how many, how large and how far away. */
        const val SMALL_SPLASHES = 6
        const val SMALL_SPLASH_MIN = 0.9f
        const val SMALL_SPLASH_MAX = 2.1f
        const val SMALL_REACH_MIN = 9f
        const val SMALL_REACH_MAX = 15f

        /** Drops of paint flying off, in cells and cells per second. */
        const val DROPS = 26
        const val DROP_MIN = 0.45f
        const val DROP_MAX = 1.25f
        const val DROP_SPEED_MIN = 14f
        const val DROP_SPEED_MAX = 38f
        const val DROP_LIFE_MIN = 0.45f
        const val DROP_LIFE_MAX = 0.85f

        /** How fast drops and pieces start up the screen, come down again and lose speed. */
        const val LIFT = 8f
        const val GRAVITY = 30f
        const val DRAG = 2.2f

        /** The line: at most this many pieces, each at least this long, all loose after BREAK_SECONDS. */
        const val PIECES = 40
        const val PIECE_LENGTH = 2.6f
        const val BREAK_SECONDS = 0.3f

        /** How the pieces come away: speed, how long they live, turns per second. */
        const val PIECE_SPEED = 7f
        const val PIECE_LIFT = 6f
        const val PIECE_LIFE_MIN = 0.45f
        const val PIECE_LIFE_MAX = 0.85f
        const val PIECE_SPIN = 1.1f
    }

    /** The screen shaking when someone bursts. Off with reduced motion. */
    object Shake {
        const val SECONDS = 0.35f
        const val SWINGS_PER_SECOND = 13f

        /** How far it moves at first: you are out, you got someone, others on your screen. */
        const val YOU_ARE_OUT_DP = 7f
        const val YOU_GOT_ONE_DP = 4f
        const val OTHERS_DP = 1.5f
    }

    /** When you are taken out. Only the effects slow down: an online match runs on for the others. */
    object SlowMotion {
        /** How long it lasts, its last part speeding up again, and how fast effects run in it. */
        const val SECONDS = 1.1f
        const val EASE_OUT_SECONDS = 0.35f
        const val SPEED = 0.3f

        /** The camera moves in on the spot: the part of the usual view it shows, and how quickly. */
        const val ZOOM = 0.75f
        const val CAMERA_QUICKNESS = 6f
    }

    /** The warning when a rival comes close to cutting your line. Distances in cells: rivals run about 24 a second. */
    object Danger {
        /** The line starts to glow with a rival this close to it, and glows most at the second number. */
        const val RANGE = 28f
        const val WORST_AT = 6f
        const val GLOW_QUICKNESS = 10f

        /** A heartbeat starts this close, and stops once they are this far away again. */
        const val BEAT_AT = 22f
        const val CALM_AT = 25f

        /** Beats per second, far and near. More than 3 would flicker. */
        const val BEATS_PER_SECOND_FAR = 1.8f
        const val BEATS_PER_SECOND_NEAR = 3f

        /** Each beat swells the line by this share of its width, for this long. */
        const val SWELL = 0.35f
        const val PULSE_SECONDS = 0.3f

        /** Opacity of the glow (1 to 255) between beats, and how much a beat adds. */
        const val GLOW = 90f
        const val GLOW_BEAT = 120f
    }

    /** The scoreboard. */
    object Ranking {
        /** Rows sliding past each other when players change places. */
        const val SLIDE_MS = 380

        /** The bars behind the names growing and shrinking. */
        const val BAR_MS = 350
    }

    /** 3, 2, 1, GO! */
    object Countdown {
        const val POP_MS = 300
        const val OUT_MS = 180

        /** The size each one pops up from. */
        const val START_SCALE = 0.4f
    }

    /** The end of a match: the clock pulses red and ticks. */
    object LastSeconds {
        const val FROM = 10

        /** The last few ticks are higher. */
        const val FINAL = 3

        /** Each second: how much larger the time jumps, how long it takes to settle, how red the card is. */
        const val GROWTH = 0.2f
        const val PULSE_MS = 620
        const val RED = 0.14f
        const val RED_BEAT = 0.3f
    }

    /** The joystick: hidden until you touch, then it grows under your thumb. */
    object Joystick {
        const val APPEAR_MS = 110
        const val FADE_MS = 180
        const val START_SCALE = 0.7f
    }

    /** "You got Ember!" and "You're out!". */
    object Banner {
        const val IN_MS = 260
        const val OUT_MS = 200

        /** How long each stays. */
        const val YOU_GOT_ONE_MS = 1500L
        const val YOU_ARE_OUT_MS = 1900L

        /** How far below the middle of the screen. */
        const val BELOW_CENTRE_DP = 96
    }

    /** Buttons and cards you can press. */
    object Buttons {
        /** Pressed: how much wider and flatter, and how fast. */
        const val WIDER = 0.035f
        const val FLATTER = 0.09f
        const val PRESS_MS = 60

        /** Springing back: the lower the damping, the longer it wobbles. */
        const val DAMPING = 0.42f
        const val STIFFNESS = 620f

        /** With reduced motion, they only get this much smaller. */
        const val SHRINK = 0.03f

        /** Cards, chips and tiles are bigger, and give less. */
        const val CARDS = 0.4f
    }

    /** Popups, and moving from screen to screen. */
    object Popup {
        const val IN_MS = 240
        const val OUT_MS = 130
        const val START_SCALE = 0.82f

        const val SCREEN_IN_MS = 210
        const val SCREEN_OUT_MS = 130
        const val SCREEN_START_SCALE = 0.95f
    }

    /** Your character on the home screen, when you poke it; and any character that is cheering. */
    object HomeCharacter {
        const val REACTION_MS = 850

        /** How high it jumps, as a share of its size, and how far it wiggles. */
        const val JUMP = 0.2f
        const val WIGGLE_DEGREES = 15f

        /** Cheering: hops in every nine seconds (a whole number), and how high. */
        const val CHEER_HOPS = 14
        const val CHEER_HOP = 0.11f

        /** The pop of each poke, higher for every one in a row of three. */
        const val POP_VOLUME = 0.6f
        const val POP_PITCH = 1.1f
        const val POP_PITCH_STEP = 0.14f
    }

    /** The first match teaches the game as you play it. */
    object Lesson {
        /** Outside your land for this long, you have left it. */
        const val LEFT_SECONDS = 0.25f

        /** After this long it is time to turn back: a small loop is a safe one. */
        const val LOOP_SECONDS = 1.6f

        /** How long the last card stays. */
        const val DONE_SECONDS = 4f
    }

    /** From the end of a match to its results. */
    object Results {
        const val DELAY_MS = 1700L

        /** When you were taken out at that moment: room for the slow motion. */
        const val DELAY_AFTER_KNOCKOUT_MS = 2300L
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

        /** Someone bursting: a splat of paint, with the falling tone under it at a share of its volume. */
        const val YOU_GOT_ONE_VOLUME = 1f
        const val YOU_GOT_ONE_PITCH = 1f
        const val YOU_ARE_OUT_VOLUME = 0.9f
        const val YOU_ARE_OUT_PITCH = 0.75f
        const val OTHERS_OUT_VOLUME = 0.35f
        const val OTHERS_OUT_PITCH = 1.2f
        const val FALL_SHARE = 0.75f

        /** The heartbeat while a rival is close to your line, far and near. */
        const val DANGER_VOLUME_FAR = 0.3f
        const val DANGER_VOLUME_NEAR = 0.85f
        const val DANGER_PITCH_FAR = 0.95f
        const val DANGER_PITCH_NEAR = 1.25f

        /** The clock in the last seconds, and its last few ticks. */
        const val TICK_VOLUME = 0.5f
        const val TICK_PITCH = 1f
        const val FINAL_TICK_VOLUME = 0.75f
        const val FINAL_TICK_PITCH = 1.35f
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
