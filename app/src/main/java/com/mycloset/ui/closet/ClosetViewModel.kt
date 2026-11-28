package com.mycloset.ui.closet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mycloset.data.OutfitRepository
import com.mycloset.data.SettingsRepository
import com.mycloset.data.SortOrder
import com.mycloset.data.TempUnit
import com.mycloset.data.model.Occasion
import com.mycloset.data.model.OutfitSummary
import com.mycloset.data.model.Season
import com.mycloset.data.model.Tag
import com.mycloset.data.model.TemperatureBand
import com.mycloset.domain.ClosetFilter
import com.mycloset.domain.sortedBy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ClosetUiState(
    val loading: Boolean = true,
    val total: Int = 0,
    val outfits: List<OutfitSummary> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val filter: ClosetFilter = ClosetFilter(),
    val sort: SortOrder = SortOrder.NEWEST,
    val unit: TempUnit = TempUnit.CELSIUS,
)

class ClosetViewModel(
    private val repo: OutfitRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val filter = MutableStateFlow(ClosetFilter())

    val state: StateFlow<ClosetUiState> =
        combine(repo.outfits, repo.tags, filter, settings.settings) { outfits, tags, f, s ->
            val names = tags.associate { it.id to it.name }
            ClosetUiState(
                loading = false,
                total = outfits.size,
                outfits = outfits.filter { f.matches(it, names) }.sortedBy(s.sort),
                tags = tags,
                filter = f,
                sort = s.sort,
                unit = s.unit,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClosetUiState())

    fun setQuery(query: String) = filter.update { it.copy(query = query) }
    fun toggleFavorites() = filter.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    fun toggle(band: TemperatureBand) = filter.update { it.copy(temperatures = it.temperatures.toggle(band)) }
    fun toggle(season: Season) = filter.update { it.copy(seasons = it.seasons.toggle(season)) }
    fun toggle(occasion: Occasion) = filter.update { it.copy(occasions = it.occasions.toggle(occasion)) }
    fun toggleTag(id: Long) = filter.update { it.copy(tagIds = it.tagIds.toggle(id)) }
    fun clearFilters() = filter.update { ClosetFilter(query = it.query) }
    fun clearAll() = filter.update { ClosetFilter() }
    fun setSort(sort: SortOrder) = settings.setSort(sort)

    fun toggleFavorite(outfit: OutfitSummary) {
        viewModelScope.launch { repo.setFavorite(outfit.id, !outfit.favorite) }
    }

    private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item
}
