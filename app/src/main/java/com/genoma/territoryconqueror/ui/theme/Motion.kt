package com.genoma.territoryconqueror.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * True when things should hold still: "Reduced motion" is on in the game's settings, or animations
 * are switched off on the phone. Provided at the app root.
 */
val LocalReducedMotion = compositionLocalOf { false }

/** Shoots a little past the end and comes back: for things that pop up. */
internal val Springy = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

/** Whether animations are switched off in the phone's own settings. */
@Composable
fun phoneAnimationsOff(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}
