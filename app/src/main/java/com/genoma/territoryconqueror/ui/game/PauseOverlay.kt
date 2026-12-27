package com.genoma.territoryconqueror.ui.game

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
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.data.ControlStyle
import com.genoma.territoryconqueror.data.GameSettings
import com.genoma.territoryconqueror.data.ThumbSide
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.blockTouches
import com.genoma.territoryconqueror.ui.components.popsUp
import com.genoma.territoryconqueror.ui.components.Panel
import com.genoma.territoryconqueror.ui.components.PrimaryButton
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.VolumeRow
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

@Composable
fun PauseOverlay(
    settings: GameSettings,
    /** Online the match keeps running: no restart, and "main menu" means leaving the room. */
    online: Boolean,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMainMenu: () -> Unit,
    onControlStyle: (ControlStyle) -> Unit,
    onThumbSide: (ThumbSide) -> Unit,
    onMusicEnabled: (Boolean) -> Unit,
    onMusicPreview: (Float) -> Unit,
    onMusicCommit: (Float) -> Unit,
    onEffectsEnabled: (Boolean) -> Unit,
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
                .popsUp()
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
                    VolumeRow("Music", settings.musicEnabled, onMusicEnabled, settings.musicVolume, onMusicPreview, onMusicCommit)
                    VolumeRow("Sound effects", settings.effectsEnabled, onEffectsEnabled, settings.effectsVolume, {}, onEffectsCommit)
                    Spacer(Modifier.height(14.dp))
                    SectionLabel("Controls")
                    Spacer(Modifier.height(8.dp))
                    ControlStylePicker(settings.controlStyle, onControlStyle, settings.thumbSide, onThumbSide)
                }
            }
        }
    }
}
