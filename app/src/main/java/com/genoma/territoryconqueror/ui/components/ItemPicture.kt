package com.genoma.territoryconqueror.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.genoma.territoryconqueror.map.GameMaps
import com.genoma.territoryconqueror.store.StoreItem
import com.genoma.territoryconqueror.theme.GameThemes
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme

/** What a store item looks like, at any size: the character, a board in the theme, or a view of the map. */
@Composable
fun ItemPicture(item: StoreItem, modifier: Modifier = Modifier) {
    val theme = item.themeId?.let(GameThemes::byIdOrNull)
    val map = item.mapId?.let(GameMaps::byIdOrNull)
    Box(modifier, contentAlignment = Alignment.Center) {
        when {
            item.characterId != null -> CharacterImage(item.characterId, Modifier.fillMaxHeight(0.86f).aspectRatio(1f))
            theme != null -> ThemePreview(theme, Modifier.fillMaxSize())
            map != null -> MapPreview(map, LocalGameTheme.current, Modifier.fillMaxSize())
        }
    }
}
