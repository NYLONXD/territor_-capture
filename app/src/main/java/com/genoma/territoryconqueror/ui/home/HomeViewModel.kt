package com.genoma.territoryconqueror.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.genoma.territoryconqueror.AppContainer
import com.genoma.territoryconqueror.audio.SoundEffect
import com.genoma.territoryconqueror.audio.SoundEngine
import com.genoma.territoryconqueror.data.ChestReward
import com.genoma.territoryconqueror.data.GameSettings
import com.genoma.territoryconqueror.data.Mission
import com.genoma.territoryconqueror.data.PlayerProfile
import com.genoma.territoryconqueror.data.ProfileRepository
import com.genoma.territoryconqueror.data.SettingsRepository
import com.genoma.territoryconqueror.data.TrustedClock
import com.genoma.territoryconqueror.effects.EffectsConfig.HomeCharacter
import com.genoma.territoryconqueror.feedback.Haptics
import com.genoma.territoryconqueror.store.StoreCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

class HomeViewModel(
    private val settingsRepository: SettingsRepository,
    private val profileRepository: ProfileRepository,
    private val sound: SoundEngine,
    private val haptics: Haptics,
    private val clock: TrustedClock,
) : ViewModel() {

    val settings: StateFlow<GameSettings> = settingsRepository.settings

    /** Coins, level, daily gift and missions. */
    val profile: StateFlow<PlayerProfile> = profileRepository.profile

    private val _today = MutableStateFlow(currentDay())

    /** Today, as days since 1970: decides which gift and missions are shown. */
    val today: StateFlow<Long> = _today.asStateFlow()

    /** Call when the home screen appears: it may have become another day. */
    fun refreshDay() {
        _today.value = currentDay()
    }

    fun collectDaily() {
        sound.play(SoundEffect.CAPTURE, volume = 0.8f)
        viewModelScope.launch { profileRepository.claimDaily(today.value) }
    }

    /** The real time, or null while unknown (see [TrustedClock]). */
    fun now(): Long? = clock.now()

    private val _chestReward = MutableStateFlow<ChestReward?>(null)

    /** What the chest just gave, while its opening is shown. */
    val chestReward: StateFlow<ChestReward?> = _chestReward.asStateFlow()

    fun openChest() {
        val now = clock.now() ?: return
        viewModelScope.launch { profileRepository.openChest(now)?.let { _chestReward.value = it } }
    }

    fun onChestLidOpen() = sound.play(SoundEffect.VICTORY, volume = 0.7f)

    fun closeChest() {
        sound.play(SoundEffect.COIN, volume = 0.7f)
        _chestReward.value = null
    }

    fun collect(mission: Mission) {
        sound.play(SoundEffect.CAPTURE, volume = 0.8f)
        viewModelScope.launch { profileRepository.claimMission(mission, today.value) }
    }

    private fun currentDay(): Long = LocalDate.now().toEpochDay()

    /** The player tapped their character for the [n]th time: a pop, rising over three taps, and a light tick. */
    fun onPoke(n: Int) {
        val step = (n - 1) % 3
        sound.play(SoundEffect.POP, volume = HomeCharacter.POP_VOLUME, rate = HomeCharacter.POP_PITCH + step * HomeCharacter.POP_PITCH_STEP)
        haptics.tick()
    }

    /** Switches to the next ([step] = 1) or previous (-1) character the player owns. */
    fun stepCharacter(step: Int) {
        val owned = StoreCatalog.characters.filter { profile.value.owns(it) }.mapNotNull { it.characterId }
        if (owned.isEmpty()) return
        val next = owned[(owned.indexOf(settings.value.characterId) + step).mod(owned.size)]
        viewModelScope.launch { settingsRepository.setCharacterId(next) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { HomeViewModel(container.settingsRepository, container.profileRepository, container.soundEngine, container.haptics, container.clock) }
        }
    }
}
