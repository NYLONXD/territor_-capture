package com.genoma.territoryconqueror.ui.online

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.core.net.RoomInfo
import com.genoma.territoryconqueror.ui.components.CircleIconButton
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.Panel
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.SkeletonBlock
import com.genoma.territoryconqueror.ui.components.loadingMessage
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/** The outline of [LobbyScreen] while the server is still answering. Cancel always works. */
@Composable
fun LobbySkeleton(onCancel: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 40.dp, vertical = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Glyph.BACK, "Cancel connecting", onCancel, size = 44.dp)
            Spacer(Modifier.width(16.dp))
            Column {
                SectionLabel("Room code", heading = false)
                Spacer(Modifier.height(4.dp))
                SkeletonBlock(Modifier.size(width = 170.dp, height = 38.dp))
            }
            Spacer(Modifier.width(20.dp))
            Text(
                loadingMessage("Connecting to the room…"),
                style = TcType.BodyStrong,
                color = TcColors.TextSecondary,
                modifier = Modifier.weight(1f).semantics {
                    liveRegion = LiveRegionMode.Polite
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                },
            )
            Spacer(Modifier.width(16.dp))
            SecondaryButton("Cancel", onCancel)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.weight(1f).fillMaxWidth().clipToBounds(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Panel(Modifier.weight(1f), padding = 20.dp) {
                SkeletonBlock(Modifier.size(width = 90.dp, height = 12.dp), RoundedCornerShape(6.dp))
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(RoomInfo.SEATS) { SkeletonBlock(Modifier.fillMaxWidth().height(40.dp)) }
                }
            }
            Panel(Modifier.weight(1f), padding = 20.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(3) {
                        SkeletonBlock(Modifier.size(width = 120.dp, height = 12.dp), RoundedCornerShape(6.dp))
                        SkeletonBlock(Modifier.fillMaxWidth().height(44.dp))
                    }
                }
            }
        }
    }
}
