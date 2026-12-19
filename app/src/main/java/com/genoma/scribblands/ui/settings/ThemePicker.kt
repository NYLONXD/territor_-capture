package com.genoma.scribblands.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.genoma.scribblands.data.PlayerProfile
import com.genoma.scribblands.store.StoreCatalog
import com.genoma.scribblands.store.StoreItem
import com.genoma.scribblands.theme.GameTheme
import com.genoma.scribblands.theme.GameThemes
import com.genoma.scribblands.ui.components.CheckBadge
import com.genoma.scribblands.ui.components.CoinIcon
import com.genoma.scribblands.ui.components.Glyph
import com.genoma.scribblands.ui.components.GlyphIcon
import com.genoma.scribblands.ui.components.LockBadge
import com.genoma.scribblands.ui.components.ThemePreview
import com.genoma.scribblands.ui.components.formatCoins
import com.genoma.scribblands.ui.components.gameClickable
import com.genoma.scribblands.ui.theme.TcColors
import com.genoma.scribblands.ui.theme.TcType

/**
 * One card per theme, each a small board in that theme's own colours. Owned themes are chosen
 * with a tap (only one at a time, like radio buttons); locked ones show their price and open the
 * store.
 */
@Composable
fun ThemePicker(
    selectedId: String,
    profile: PlayerProfile,
    onSelect: (String) -> Unit,
    onOpenStore: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        for (item in StoreCatalog.themes) {
            val theme = item.themeId?.let(GameThemes::byIdOrNull) ?: continue
            ThemeCard(
                theme = theme,
                item = item,
                owned = profile.owns(item),
                selected = theme.id == selectedId,
                onSelect = { onSelect(theme.id) },
                onLocked = onOpenStore,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ThemeCard(
    theme: GameTheme,
    item: StoreItem,
    owned: Boolean,
    selected: Boolean,
    onSelect: () -> Unit,
    onLocked: () -> Unit,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    val border = if (selected) TcColors.Accent else TcColors.Stroke
    val clickable = if (owned) {
        Modifier
            .gameClickable(shape, role = Role.RadioButton, selected = selected, onClick = onSelect)
            .semantics { contentDescription = "${theme.name} theme" }
    } else {
        Modifier
            .gameClickable(shape, onClick = onLocked)
            .semantics {
                contentDescription = "${theme.name} theme"
                stateDescription = "Locked, ${item.price} coins. Opens the store"
            }
    }
    Column(
        modifier
            .then(clickable)
            .background(TcColors.Tint.copy(alpha = if (selected) 0.06f else 0.03f))
            .border(if (selected) 2.dp else 1.dp, border, shape)
            .padding(8.dp),
    ) {
        Box {
            ThemePreview(
                theme,
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.45f)
                    .clip(RoundedCornerShape(12.dp)),
            )
            if (selected) {
                // A check in the corner, so the choice isn't shown by the border colour alone.
                CheckBadge(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clearAndSetSemantics { },
                )
            }
            if (!owned) {
                LockBadge(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clearAndSetSemantics { },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .padding(horizontal = 4.dp)
                .clearAndSetSemantics { },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                theme.name,
                style = TcType.BodyStrong,
                color = TcColors.TextPrimary,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if (!owned) {
                CoinIcon(size = 14.dp)
                Spacer(Modifier.width(4.dp))
                Text(formatCoins(item.price), style = TcType.Small, color = TcColors.TextSecondary)
            }
        }
    }
}
