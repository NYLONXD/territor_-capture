package com.genoma.territoryconqueror.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.data.GameSettings
import com.genoma.territoryconqueror.store.StoreCategory
import com.genoma.territoryconqueror.ui.components.Panel
import com.genoma.territoryconqueror.ui.game.ControlStylePicker
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.SegmentedControl
import com.genoma.territoryconqueror.ui.components.SettingSwitchRow
import com.genoma.territoryconqueror.ui.components.VolumeRow
import com.genoma.territoryconqueror.ui.home.ScreenHeader
import com.genoma.territoryconqueror.ui.home.difficultyLabel
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit, onOpenStore: (StoreCategory) -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 40.dp, vertical = 24.dp),
    ) {
        ScreenHeader("Settings", onBack)
        Spacer(Modifier.height(24.dp))
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Theme", Modifier.weight(1f))
                Text(
                    "Menus change straight away; the game from your next match.",
                    style = TcType.Small,
                    color = TcColors.TextMuted,
                )
            }
            Spacer(Modifier.height(14.dp))
            ThemePicker(
                selectedId = settings.themeId,
                profile = profile,
                onSelect = viewModel::setTheme,
                onOpenStore = { onOpenStore(StoreCategory.THEMES) },
            )
        }
        Spacer(Modifier.height(20.dp))
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Map", Modifier.weight(1f))
                Text(
                    "Where your matches are played, from the next one. Looks only.",
                    style = TcType.Small,
                    color = TcColors.TextMuted,
                )
            }
            Spacer(Modifier.height(14.dp))
            MapPicker(
                selectedId = settings.mapId,
                profile = profile,
                onSelect = viewModel::setMap,
                onOpenStore = { onOpenStore(StoreCategory.MAPS) },
            )
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.Top) {
            Panel(Modifier.weight(1f)) {
                SectionLabel("Gameplay")
                Spacer(Modifier.height(14.dp))
                Text("Controls", style = TcType.BodyStrong, color = TcColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                ControlStylePicker(settings.controlStyle, viewModel::setControlStyle, settings.thumbSide, viewModel::setThumbSide)
                Spacer(Modifier.height(20.dp))
                Text("Opponent difficulty", style = TcType.BodyStrong, color = TcColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                SegmentedControl(
                    options = Difficulty.entries,
                    selected = settings.difficulty,
                    label = ::difficultyLabel,
                    onSelect = viewModel::setDifficulty,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    when (settings.difficulty) {
                        Difficulty.EASY -> "Slower rivals with small, cautious loops."
                        Difficulty.MEDIUM -> "Rivals as quick as you, who hunt exposed trails."
                    },
                    style = TcType.Small,
                    color = TcColors.TextMuted,
                )
                Spacer(Modifier.height(20.dp))
                Text("Match length", style = TcType.BodyStrong, color = TcColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                SegmentedControl(
                    options = GameSettings.MATCH_DURATIONS,
                    selected = settings.matchDurationSeconds,
                    label = { "${it / 60}:00" },
                    onSelect = viewModel::setMatchDuration,
                )
                Spacer(Modifier.height(12.dp))
                SettingSwitchRow(
                    "Capture enemy territory",
                    "Your loops take rival land too. Off: rival land is safe",
                    settings.captureEnemyTerritory,
                    viewModel::setCaptureEnemyTerritory,
                )
            }
            Panel(Modifier.weight(1f)) {
                SectionLabel("Sound & feel")
                Spacer(Modifier.height(6.dp))
                VolumeRow("Music", settings.musicEnabled, viewModel::setMusicEnabled, settings.musicVolume, viewModel::previewMusicVolume, viewModel::commitMusicVolume)
                VolumeRow("Sound effects", settings.effectsEnabled, viewModel::setEffectsEnabled, settings.effectsVolume, {}, viewModel::commitEffectsVolume)
                SettingSwitchRow("Vibration", "On captures, crashes and takedowns", settings.hapticsEnabled, viewModel::setHapticsEnabled)
                SettingSwitchRow("Reduced motion", "No confetti, bounces or moving backgrounds", settings.reducedMotion, viewModel::setReducedMotion)
            }
        }
    }
}
