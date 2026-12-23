package com.genoma.territoryconqueror.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.genoma.territoryconqueror.R
import com.genoma.territoryconqueror.game.render.ColorMath
import com.genoma.territoryconqueror.theme.GameTheme
import com.genoma.territoryconqueror.theme.GameThemes

/**
 * The theme the UI is drawn in. [TerritoryTheme] provides it at the app root; read it with
 * `LocalGameTheme.current`, or through the [TcColors] shortcuts.
 *
 * "Static" because it changes rarely (only when the player picks another theme): reading it is
 * cheaper, and a change simply redraws everything below the provider.
 */
val LocalGameTheme = staticCompositionLocalOf { GameThemes.Default }

/**
 * Colour tokens for the UI, read from the current [GameTheme].
 *
 * Each one is a `@Composable` getter, so it can only be read inside a composable function. Inside
 * draw blocks (`Canvas { }`, `drawBehind { }`) read the colour into a local first, outside the block:
 *
 * ```
 * val accent = TcColors.Human        // composable code: fine
 * Canvas(modifier) { drawRect(accent) }
 * ```
 */
object TcColors {
    private val theme: GameTheme
        @Composable @ReadOnlyComposable get() = LocalGameTheme.current

    val Background: Color @Composable @ReadOnlyComposable get() = Color(theme.ui.background)
    val Surface: Color @Composable @ReadOnlyComposable get() = Color(theme.ui.surface)
    val SurfaceRaised: Color @Composable @ReadOnlyComposable get() = Color(theme.ui.surfaceRaised)
    val Stroke: Color @Composable @ReadOnlyComposable get() = Color(theme.ui.stroke)
    val StrokeStrong: Color @Composable @ReadOnlyComposable get() = Color(theme.ui.strokeStrong)
    val TextPrimary: Color @Composable @ReadOnlyComposable get() = Color(theme.ui.textPrimary)
    val TextSecondary: Color @Composable @ReadOnlyComposable get() = Color(theme.ui.textSecondary)
    val TextMuted: Color @Composable @ReadOnlyComposable get() = Color(theme.ui.textMuted)
    val Accent: Color @Composable @ReadOnlyComposable get() = Color(theme.ui.accent)
    val Warning: Color @Composable @ReadOnlyComposable get() = Color(theme.ui.warning)
    val Scrim: Color @Composable @ReadOnlyComposable get() = Color(theme.ui.scrim)

    /** For washes and tracks: use it very transparent, e.g. `TcColors.Tint.copy(alpha = 0.06f)`. */
    val Tint: Color @Composable @ReadOnlyComposable get() = Color(theme.ui.tint)

    // The four player colours, by their solo-play names. Player 0 is you.
    val Human: Color @Composable @ReadOnlyComposable get() = player(0)
    val Ember: Color @Composable @ReadOnlyComposable get() = player(1)
    val Saffron: Color @Composable @ReadOnlyComposable get() = player(2)
    val Iris: Color @Composable @ReadOnlyComposable get() = player(3)

    /** Main colour of player [id] (0 until PlayerIds.MAX): for dots, bars and fills. */
    @Composable
    @ReadOnlyComposable
    fun player(id: Int): Color = Color(theme.players[id].base)

    /** Player [id]'s colour for text on the background: readable in light themes too. */
    @Composable
    @ReadOnlyComposable
    fun playerInk(id: Int): Color = Color(theme.players[id].ink)

    /**
     * Text and icon colour for something filled with [background] (a button, a selected chip):
     * the theme's dark `onAccent` or white, whichever stands out more.
     */
    @Composable
    @ReadOnlyComposable
    fun contentOn(background: Color): Color {
        val dark = Color(theme.ui.onAccent)
        val bg = background.toArgb()
        return if (ColorMath.contrast(dark.toArgb(), bg) >= ColorMath.contrast(WHITE, bg)) dark else Color.White
    }

    private const val WHITE = 0xFFFFFFFF.toInt()
}

/** Fredoka (SIL Open Font License, see assets/licenses). One file holds every weight. */
@OptIn(ExperimentalTextApi::class)
val PlayfulFont = FontFamily(
    listOf(FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(R.font.fredoka, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    },
)

/**
 * Type scale. Headings, buttons and small caps labels use the logo's rounded font ([PlayfulFont]);
 * running text uses the system sans-serif. So do numbers that change live and codes to copy: they
 * need its tabular figures, which the playful font lacks.
 */
object TcType {
    private val Family = FontFamily.SansSerif
    private const val TABULAR = "tnum"

    val Hero = TextStyle(fontFamily = PlayfulFont, fontWeight = FontWeight.Bold, fontSize = 46.sp, lineHeight = 48.sp)
    val Display = TextStyle(fontFamily = PlayfulFont, fontWeight = FontWeight.Bold, fontSize = 40.sp)
    val Title = TextStyle(fontFamily = PlayfulFont, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 30.sp)
    val Heading = TextStyle(fontFamily = PlayfulFont, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
    val Body = TextStyle(fontFamily = Family, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp)
    val BodyStrong = Body.copy(fontWeight = FontWeight.SemiBold)
    val Small = TextStyle(fontFamily = Family, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp)
    val Label = TextStyle(fontFamily = PlayfulFont, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.8.sp)
    val Number = TextStyle(fontFamily = Family, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, fontFeatureSettings = TABULAR)
    val Timer = TextStyle(fontFamily = Family, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, letterSpacing = (-0.5).sp, fontFeatureSettings = TABULAR)
    val Button = TextStyle(fontFamily = PlayfulFont, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, letterSpacing = 0.3.sp)
}

/**
 * Material's colour scheme, built from the game theme so stock Material widgets (switches, sliders,
 * text selection) match the rest of the UI. Light themes get a light scheme, dark themes a dark one.
 */
private fun colorSchemeFor(theme: GameTheme): ColorScheme {
    val ui = theme.ui
    val primary = Color(ui.accent)
    val onPrimary = Color(ui.onAccent)
    val secondary = Color(theme.players[2].base)
    val background = Color(ui.background)
    val surface = Color(ui.surface)
    val surfaceVariant = Color(ui.surfaceRaised)
    val text = Color(ui.textPrimary)
    val textSecondary = Color(ui.textSecondary)
    val outline = Color(ui.strokeStrong)
    return if (theme.isLight) {
        lightColorScheme(
            primary = primary, onPrimary = onPrimary,
            secondary = secondary, onSecondary = onPrimary,
            background = background, onBackground = text,
            surface = surface, onSurface = text,
            surfaceVariant = surfaceVariant, onSurfaceVariant = textSecondary,
            outline = outline,
        )
    } else {
        darkColorScheme(
            primary = primary, onPrimary = onPrimary,
            secondary = secondary, onSecondary = onPrimary,
            background = background, onBackground = text,
            surface = surface, onSurface = text,
            surfaceVariant = surfaceVariant, onSurfaceVariant = textSecondary,
            outline = outline,
        )
    }
}

/** Wraps the whole app: provides [theme] to [LocalGameTheme] and to Material. */
@Composable
fun TerritoryTheme(theme: GameTheme = GameThemes.Default, content: @Composable () -> Unit) {
    val colorScheme = remember(theme) { colorSchemeFor(theme) }
    CompositionLocalProvider(LocalGameTheme provides theme) {
        MaterialTheme(colorScheme = colorScheme) {
            CompositionLocalProvider(LocalContentColor provides Color(theme.ui.textPrimary), content = content)
        }
    }
}
