package com.territoryconqueror.theme

/**
 * Everything visual about the game, in one immutable object: the board colours the renderer uses,
 * the four player colours, and the colours of the menus and HUD.
 *
 * Colours are packed ARGB Ints (`0xAARRGGBB`), the format `android.graphics` uses. The renderer
 * uses them as they are; Compose wraps them with `Color(int)` (see `TcColors`).
 *
 * How a theme reaches the screen:
 * - **Compose** reads it from `LocalGameTheme`, provided at the app root from the saved settings.
 * - **The renderer** gets its own copy when a match starts (`GameSession.startMatch`) and keeps it
 *   for the whole match. It never reads Compose state, so changing the theme can't disturb a
 *   running match.
 *
 * Because it is a `data class` with only `val`s, a theme can be shared between threads safely.
 */
data class GameTheme(
    /** Saved in the settings file. Never rename an existing id, or players lose their choice. */
    val id: String,
    /** Shown in the theme picker. */
    val name: String,
    /** True for a light UI (dark text on pale surfaces), false for a dark UI. */
    val isLight: Boolean,
    val board: BoardColors,
    /** One entry per player id, exactly `PlayerIds.MAX` of them (player 0 is you in solo play). */
    val players: List<PlayerShades>,
    val ui: UiColors,
)

/** Colours the game renderer paints the board with. */
data class BoardColors(
    /** Behind everything, around the board. */
    val screen: Int,
    /** The rounded slab under the board; it also shows in the gaps between tiles. */
    val plate: Int,
    /** Thin line around the plate. */
    val outline: Int,
    /** A cell nobody owns. */
    val neutralTile: Int,
    /** Faint grid lines or dots on the board. */
    val gridLine: Int,
    /** Captured land briefly brightens towards this colour... */
    val flash: Int,
    /** ...by this much (0 = no flash, 1 = all the way to [flash]). */
    val flashAmount: Float,
    /** Opacity (0..255) of the soft halo drawn under every trail. */
    val trailGlowAlpha: Int,
)

/**
 * One player's colour in four shades. Players keep the same hue family in every theme (0 blue,
 * 1 red, 2 yellow, 3 purple), so the solo rival names still fit, and the shades differ in
 * brightness as well as hue so colour-blind players can tell them apart.
 */
data class PlayerShades(
    /** The player's colour: their head, HUD dot and score bar. */
    val base: Int,
    /** The trail line. */
    val light: Int,
    /** Shadows and the raised edge under owned land. */
    val dark: Int,
    /** Owned land on the board. Bright themes use [base]; Midnight blends it into the tile. */
    val land: Int,
)

/** Colours of the Compose UI: menus, panels, HUD text and buttons. */
data class UiColors(
    /** Behind every screen. */
    val background: Int,
    /** Large areas such as dialogs. */
    val surface: Int,
    /** Cards and panels that sit on top of the background. */
    val surfaceRaised: Int,
    /** Hairline borders. */
    val stroke: Int,
    /** Borders that must stand out (buttons, inputs). */
    val strokeStrong: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textMuted: Int,
    /** The main button colour (Play, Resume...). */
    val accent: Int,
    /** The darker "lip" under the main button that makes it look raised. */
    val accentLip: Int,
    /** Text and icons drawn on top of [accent] or any player colour. */
    val onAccent: Int,
    /** Warnings: the timer's last seconds, errors. */
    val warning: Int,
    /** Dims the game behind the pause and game-over cards. */
    val scrim: Int,
)
