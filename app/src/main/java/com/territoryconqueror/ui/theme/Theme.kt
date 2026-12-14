package com.territoryconqueror.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.territoryconqueror.game.render.PlayerPalette

/** Colour tokens. Player hues come from [PlayerPalette] so UI and board always match. */
object TcColors {
    val Background = Color(PlayerPalette.SCREEN)
    val Surface = Color(0xFF0D121E)
    val SurfaceRaised = Color(0xFF121827)
    val Stroke = Color(0x14FFFFFF)
    val StrokeStrong = Color(0x26FFFFFF)
    val TextPrimary = Color(0xFFEDF2FA)
    val TextSecondary = Color(0xFF9AA4B8)
    val TextMuted = Color(0xFF5E6980)
    val Human = Color(PlayerPalette.PLAYER[0])
    val Ember = Color(PlayerPalette.PLAYER[1])
    val Saffron = Color(PlayerPalette.PLAYER[2])
    val Iris = Color(PlayerPalette.PLAYER[3])
    val OnAccent = Color(0xFF041318)
    val Scrim = Color(0xCC05070D)
}

/**
 * Type scale. The system sans-serif (Roboto / Google Sans on most devices) with tight tracking for
 * headlines, wide tracking for small caps labels, and tabular figures wherever numbers change live.
 */
object TcType {
    private val Family = FontFamily.SansSerif
    private const val TABULAR = "tnum"

    val Hero = TextStyle(fontFamily = Family, fontWeight = FontWeight.Bold, fontSize = 46.sp, letterSpacing = (-1.2).sp, lineHeight = 48.sp)
    val Display = TextStyle(fontFamily = Family, fontWeight = FontWeight.Bold, fontSize = 40.sp, letterSpacing = (-1).sp, fontFeatureSettings = TABULAR)
    val Title = TextStyle(fontFamily = Family, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, letterSpacing = (-0.4).sp, lineHeight = 30.sp)
    val Heading = TextStyle(fontFamily = Family, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, letterSpacing = (-0.1).sp)
    val Body = TextStyle(fontFamily = Family, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp)
    val BodyStrong = Body.copy(fontWeight = FontWeight.SemiBold)
    val Small = TextStyle(fontFamily = Family, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp)
    val Label = TextStyle(fontFamily = Family, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.8.sp)
    val Number = TextStyle(fontFamily = Family, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, fontFeatureSettings = TABULAR)
    val Timer = TextStyle(fontFamily = Family, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, letterSpacing = (-0.5).sp, fontFeatureSettings = TABULAR)
    val Button = TextStyle(fontFamily = Family, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, letterSpacing = 0.3.sp)
}

private val TcColorScheme = darkColorScheme(
    primary = TcColors.Human,
    onPrimary = TcColors.OnAccent,
    secondary = TcColors.Saffron,
    onSecondary = TcColors.OnAccent,
    background = TcColors.Background,
    onBackground = TcColors.TextPrimary,
    surface = TcColors.Surface,
    onSurface = TcColors.TextPrimary,
    surfaceVariant = TcColors.SurfaceRaised,
    onSurfaceVariant = TcColors.TextSecondary,
    outline = TcColors.StrokeStrong,
)

@Composable
fun TerritoryTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TcColorScheme) {
        CompositionLocalProvider(LocalContentColor provides TcColors.TextPrimary, content = content)
    }
}
