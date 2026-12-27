package com.genoma.territoryconqueror.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/**
 * "No internet connection": shown over the menus for as long as the phone is offline, and gone by
 * itself once it's back. It can't be dismissed, since the game needs the connection (guests too).
 * Back sends the app to the background rather than leaving the player stuck.
 *
 * @param onTryAgain looks at the connection again; returns whether the phone is online.
 */
@Composable
fun NoInternetPopup(onTryAgain: () -> Boolean) {
    val activity = LocalActivity.current
    val context = LocalContext.current
    var stillOffline by rememberSaveable { mutableStateOf(false) }
    BackHandler { activity?.moveTaskToBack(true) }

    Box(
        Modifier
            .fillMaxSize()
            .background(TcColors.Scrim)
            .blockTouches(),
        contentAlignment = Alignment.Center,
    ) {
        Panel(
            Modifier
                .popsUp()
                .widthIn(max = 470.dp)
                .padding(20.dp)
                .semantics { paneTitle = "No internet connection" },
            padding = 26.dp,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(TcColors.Warning.copy(alpha = 0.14f))
                        .clearAndSetSemantics { },
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphIcon(Glyph.NO_SIGNAL, TcColors.Warning, size = 28.dp)
                }
                Spacer(Modifier.width(16.dp))
                Text("No internet connection", style = TcType.Title, color = TcColors.TextPrimary)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "Please connect to the internet first. Scribblands needs a connection to play, even as a guest.",
                style = TcType.Body,
                color = TcColors.TextSecondary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Turn on Wi-Fi or mobile data. This closes by itself once you're back online.",
                style = TcType.Small,
                color = TcColors.TextMuted,
            )
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryButton("Open settings", { openConnectionSettings(context) }, Modifier.weight(1f))
                SecondaryButton("Try again", { stillOffline = !onTryAgain() }, Modifier.weight(1f), glyph = Glyph.RESTART)
            }
            if (stillOffline) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Still no connection.",
                    style = TcType.Small,
                    color = TcColors.Warning,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

/** The phone's Wi-Fi and mobile data switches: a panel over the game on Android 10+, else Settings. */
private fun openConnectionSettings(context: Context) {
    val panel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
    } else {
        Intent(Settings.ACTION_WIRELESS_SETTINGS)
    }
    for (intent in listOf(panel, Intent(Settings.ACTION_SETTINGS))) {
        try {
            context.startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // Try the next one.
        }
    }
}
