package com.territoryconqueror.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.territoryconqueror.data.GameSettings
import com.territoryconqueror.ui.components.Glyph
import com.territoryconqueror.ui.components.Panel
import com.territoryconqueror.ui.components.PrimaryButton
import com.territoryconqueror.ui.components.SecondaryButton
import com.territoryconqueror.ui.components.SectionLabel
import com.territoryconqueror.ui.components.SettingSliderRow
import com.territoryconqueror.ui.components.SettingSwitchRow
import com.territoryconqueror.ui.theme.TcColors
import com.territoryconqueror.ui.theme.TcType

/** Swallows all touches so nothing underneath (e.g. the joystick) reacts while an overlay is shown. */
internal fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent().changes.forEach { it.consume() }
    }
}

@Composable
fun PauseOverlay(
    settings: GameSettings,
    /** Online the match keeps running: no restart, and "main menu" means leaving the room. */
    online: Boolean,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMainMenu: () -> Unit,
    onSoundEnabled: (Boolean) -> Unit,
    onMusicPreview: (Float) -> Unit,
    onMusicCommit: (Float) -> Unit,
    onEffectsCommit: (Float) -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(TcColors.Scrim)
            .blockTouches(),
        contentAlignment = Alignment.Center,
    ) {
        Panel(
            Modifier
                .widthIn(max = 680.dp)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            padding = 28.dp,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Column(Modifier.weight(1f)) {
                    SectionLabel(if (online) "Menu" else "Paused")
                    Spacer(Modifier.height(6.dp))
                    Text(if (online) "The match plays on." else "Catch your breath.", style = TcType.Title, color = TcColors.TextPrimary)
                    Spacer(Modifier.height(22.dp))
                    PrimaryButton(if (online) "Back to the game" else "Resume", onResume, Modifier.fillMaxWidth(), glyph = Glyph.PLAY)
                    Spacer(Modifier.height(10.dp))
                    if (!online) {
                        SecondaryButton("Restart", onRestart, Modifier.fillMaxWidth(), glyph = Glyph.RESTART)
                        Spacer(Modifier.height(10.dp))
                    }
                    SecondaryButton(if (online) "Leave room" else "Main menu", onMainMenu, Modifier.fillMaxWidth(), glyph = Glyph.HOME)
                }
                Column(Modifier.weight(1f)) {
                    SectionLabel("Sound")
                    Spacer(Modifier.height(8.dp))
                    SettingSwitchRow("Sound", "Music and effects", settings.soundEnabled, onSoundEnabled)
                    SettingSliderRow("Music", settings.musicVolume, settings.soundEnabled, onMusicPreview, onMusicCommit)
                    SettingSliderRow("Effects", settings.effectsVolume, settings.soundEnabled, {}, onEffectsCommit)
                }
            }
        }
    }
}
