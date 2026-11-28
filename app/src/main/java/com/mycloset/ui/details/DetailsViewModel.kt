package com.mycloset.ui.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mycloset.data.OutfitRepository
import com.mycloset.data.SettingsRepository
import com.mycloset.data.TempUnit
import com.mycloset.data.model.OutfitDetail
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class DetailsUiState(
    val loaded: Boolean = false,
    val outfit: OutfitDetail? = null,
    val unit: TempUnit = TempUnit.CELSIUS,
) {
    val wornToday: Boolean get() = outfit?.wears?.any { it.day == LocalDate.now() } == true
}

class DetailsViewModel(
    handle: SavedStateHandle,
    private val repo: OutfitRepository,
    settings: SettingsRepository,
) : ViewModel() {

    val id: Long = checkNotNull(handle["id"])

    val state: StateFlow<DetailsUiState> =
        combine(repo.outfit(id), settings.settings) { outfit, s -> DetailsUiState(true, outfit, s.unit) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailsUiState())

    fun toggleFavorite() {
        val current = state.value.outfit?.summary ?: return
        viewModelScope.launch { repo.setFavorite(id, !current.favorite) }
    }

    fun toggleWornToday() {
        viewModelScope.launch { repo.toggleWornToday(id) }
    }

    /** False when that day is already in the log. */
    fun logWear(day: LocalDate): Boolean {
        if (state.value.outfit?.wears?.any { it.day == day } == true) return false
        viewModelScope.launch { repo.logWear(id, day) }
        return true
    }

    fun removeWear(wearId: Long) {
        viewModelScope.launch { repo.removeWear(wearId) }
    }
}
