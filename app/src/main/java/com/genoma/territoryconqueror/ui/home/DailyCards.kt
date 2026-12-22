package com.genoma.territoryconqueror.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.data.DailyReward
import com.genoma.territoryconqueror.data.DailyStatus
import com.genoma.territoryconqueror.data.Mission
import com.genoma.territoryconqueror.data.MissionTally
import com.genoma.territoryconqueror.data.PlayerProfile
import com.genoma.territoryconqueror.data.UnlockMission
import com.genoma.territoryconqueror.data.UnlockMissions
import com.genoma.territoryconqueror.data.UnlockReward
import com.genoma.territoryconqueror.store.StoreCatalog
import com.genoma.territoryconqueror.ui.components.CoinIcon
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.GlyphIcon
import com.genoma.territoryconqueror.ui.components.ItemPicture
import com.genoma.territoryconqueror.ui.components.LockBadge
import com.genoma.territoryconqueror.ui.components.ModalCard
import com.genoma.territoryconqueror.ui.components.SegmentedControl
import com.genoma.territoryconqueror.ui.components.PrimaryButton
import com.genoma.territoryconqueror.ui.components.RaisedButton
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/** The week of daily gifts, with today's ready to collect. */
@Composable
fun DailyRewardCard(status: DailyStatus, onCollect: () -> Unit, onClose: () -> Unit) {
    ModalCard(title = "Daily reward", onDismiss = onClose) {
        SectionLabel(if (status.streak > 1) "Day ${status.streak} in a row" else "Daily reward")
        Spacer(Modifier.height(4.dp))
        Text(
            if (status.claimable) "Your gift is ready" else "Come back tomorrow",
            style = TcType.Title,
            color = TcColors.TextPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (status.claimable) {
                "Visit every day and the gift grows. Miss a day and the week starts over."
            } else {
                "Tomorrow's gift: ${status.coinsTomorrow} coins."
            },
            style = TcType.Body,
            color = TcColors.TextSecondary,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DailyReward.COINS.forEachIndexed { index, coins ->
                val day = index + 1
                val collected = day < status.day || (day == status.day && !status.claimable)
                DayTile(day, coins, collected, isToday = day == status.day, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(18.dp))
        if (status.claimable) {
            PrimaryButton("Collect ${status.coins} coins", onCollect, Modifier.fillMaxWidth(), glyph = Glyph.GIFT)
        } else {
            SecondaryButton("Close", onClose, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun DayTile(day: Int, coins: Int, collected: Boolean, isToday: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(12.dp)
    val state = when {
        collected -> "collected"
        isToday -> "ready"
        else -> "later"
    }
    Column(
        modifier
            .clip(shape)
            .background(if (isToday) TcColors.Human.copy(alpha = 0.16f) else TcColors.Tint.copy(alpha = 0.04f))
            .border(if (isToday) 2.dp else 1.dp, if (isToday) TcColors.Human else TcColors.Stroke, shape)
            .padding(vertical = 8.dp)
            .clearAndSetSemantics { contentDescription = "Day $day, $coins coins, $state" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$day", style = TcType.Small, color = TcColors.TextMuted)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            if (collected) GlyphIcon(Glyph.CHECK, TcColors.playerInk(0), size = 20.dp) else CoinIcon(size = 22.dp)
        }
        Spacer(Modifier.height(4.dp))
        Text("$coins", style = TcType.BodyStrong, color = if (collected) TcColors.TextMuted else TcColors.TextPrimary)
    }
}

/**
 * Two lists: today's three missions with their progress (finished ones can be collected), and the
 * permanent missions that unlock characters, themes and maps.
 */
@Composable
fun MissionsCard(missions: List<Mission>, tally: MissionTally, profile: PlayerProfile, onCollect: (Mission) -> Unit, onClose: () -> Unit) {
    var unlocks by rememberSaveable { mutableStateOf(false) }
    ModalCard(title = "Missions", onDismiss = onClose) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("Missions", style = TcType.Title, color = TcColors.TextPrimary)
            Spacer(Modifier.height(10.dp))
            SegmentedControl(
                options = listOf(false, true),
                selected = unlocks,
                label = { if (it) "Unlocks" else "Daily" },
                onSelect = { unlocks = it },
            )
            Spacer(Modifier.height(12.dp))
            Text(
                if (unlocks) "Finish a mission once and its reward is yours for good. Every match counts." else "New ones every day.",
                style = TcType.Small,
                color = TcColors.TextSecondary,
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (unlocks) {
                    for (mission in UnlockMissions.all) UnlockRow(mission, profile)
                } else {
                    for (mission in missions) MissionRow(mission, tally, onCollect)
                }
            }
            Spacer(Modifier.height(16.dp))
            SecondaryButton("Close", onClose, Modifier.fillMaxWidth())
        }
    }
}

/** A permanent mission: a picture of its reward (with a lock until it is won), and how far you are. */
@Composable
private fun UnlockRow(mission: UnlockMission, profile: PlayerProfile) {
    val item = mission.itemId?.let(StoreCatalog::byId)
    val done = profile.isDone(mission)
    val progress = profile.progress(mission)
    val coins = (mission.reward as? UnlockReward.Coins)?.amount
    val rewardName = when {
        item?.characterId != null -> "${item.name}, character"
        item?.themeId != null -> "${item.name}, theme"
        item?.mapId != null -> "${item.name}, map"
        else -> "$coins coins"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(TcColors.Tint.copy(alpha = 0.04f))
            .padding(10.dp)
            .clearAndSetSemantics {
                contentDescription = "${mission.title}. $progress of ${mission.target}. Reward: $rewardName." + if (done) " Unlocked." else " Locked."
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(width = 76.dp, height = 56.dp).clip(RoundedCornerShape(12.dp)).background(TcColors.Tint.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            if (item != null) ItemPicture(item, Modifier.fillMaxSize()) else CoinIcon(size = 34.dp)
            if (!done) LockBadge(Modifier.align(Alignment.BottomEnd).padding(3.dp), size = 20.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(mission.title, style = TcType.BodyStrong, color = TcColors.TextPrimary)
            Text(rewardName, style = TcType.Small, color = TcColors.TextSecondary)
            Spacer(Modifier.height(5.dp))
            MissionBar(progress, mission.target)
        }
        if (done) {
            Spacer(Modifier.width(10.dp))
            GlyphIcon(Glyph.CHECK, TcColors.playerInk(0), size = 24.dp)
        }
    }
}

/** A progress bar with "4 / 10" beside it. */
@Composable
internal fun MissionBar(progress: Int, target: Int) {
    val bar = RoundedCornerShape(50)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(8.dp).clip(bar).background(TcColors.Tint.copy(alpha = 0.1f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progress.toFloat() / target).clip(bar).background(TcColors.Human))
        }
        Spacer(Modifier.width(10.dp))
        Text("$progress / $target", style = TcType.Small, color = TcColors.TextSecondary)
    }
}

@Composable
private fun MissionRow(mission: Mission, tally: MissionTally, onCollect: (Mission) -> Unit) {
    val progress = tally.progress(mission)
    val collected = mission.id in tally.collected
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(TcColors.Tint.copy(alpha = 0.04f))
            .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier
                .weight(1f)
                .alpha(if (collected) 0.55f else 1f)
                .clearAndSetSemantics {
                    contentDescription = "${mission.title}. $progress of ${mission.target}. Reward: ${mission.reward} coins." +
                        if (collected) " Collected." else ""
                },
        ) {
            Text(mission.title, style = TcType.BodyStrong, color = TcColors.TextPrimary)
            Spacer(Modifier.height(6.dp))
            MissionBar(progress, mission.target)
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.width(112.dp), contentAlignment = Alignment.CenterEnd) {
            when {
                collected -> GlyphIcon(Glyph.CHECK, TcColors.playerInk(0), Modifier.padding(end = 10.dp), size = 24.dp)
                tally.canCollect(mission) -> {
                    // No taller than the text beside it, so the card keeps its height.
                    val shades = LocalGameTheme.current.players[2]
                    RaisedButton(
                        "+${mission.reward}", Glyph.GIFT, { onCollect(mission) }, Color(shades.base), Color(shades.dark),
                        Modifier.width(104.dp).semantics { contentDescription = "Collect ${mission.reward} coins" },
                        height = 44.dp, iconSize = 18.dp,
                    )
                }
                else -> Row(Modifier.clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
                    CoinIcon(size = 18.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("${mission.reward}", style = TcType.Number, color = TcColors.TextPrimary)
                    Spacer(Modifier.width(8.dp))
                }
            }
        }
    }
}
