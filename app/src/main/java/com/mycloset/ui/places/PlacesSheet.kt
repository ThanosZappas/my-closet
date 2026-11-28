package com.mycloset.ui.places

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mycloset.R
import com.mycloset.data.PlaceCandidate
import com.mycloset.data.PlaceRepository
import com.mycloset.data.SettingsRepository
import com.mycloset.data.WeatherRepository
import com.mycloset.data.model.Place
import com.mycloset.ui.components.FieldLabel
import com.mycloset.ui.components.SoftIconButton
import com.mycloset.ui.components.closetViewModel
import com.mycloset.ui.components.pressable
import com.mycloset.ui.editor.TagNameDialog
import com.mycloset.ui.theme.ClosetTheme
import com.mycloset.ui.theme.ClosetType
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PlacesUiState(
    val places: List<Place> = emptyList(),
    val activeId: Long? = null,
    val query: String = "",
    val results: List<PlaceCandidate> = emptyList(),
    val searching: Boolean = false,
    val searchFailed: Boolean = false,
    val locating: Boolean = false,
    val locateFailed: Boolean = false,
)

private data class SearchState(
    val results: List<PlaceCandidate> = emptyList(),
    val searching: Boolean = false,
    val failed: Boolean = false,
)

class PlacesViewModel(
    private val places: PlaceRepository,
    private val settings: SettingsRepository,
    private val weather: WeatherRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val search = MutableStateFlow(SearchState())
    private val locating = MutableStateFlow(false)
    private val locateFailed = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            @OptIn(FlowPreview::class)
            query.debounce(350).collectLatest { q ->
                if (q.trim().length < 2) {
                    search.value = SearchState()
                    return@collectLatest
                }
                search.value = search.value.copy(searching = true, failed = false)
                search.value = runCatching { places.search(q) }.fold(
                    onSuccess = { SearchState(results = it) },
                    onFailure = { SearchState(failed = true) },
                )
            }
        }
    }

    val state: StateFlow<PlacesUiState> = combine(
        places.places, settings.settings, query, search, combine(locating, locateFailed, ::Pair),
    ) { list, s, q, found, (isLocating, failed) ->
        PlacesUiState(
            places = list,
            activeId = s.activePlaceId ?: list.firstOrNull()?.id,
            query = q,
            results = found.results,
            searching = found.searching,
            searchFailed = found.failed,
            locating = isLocating,
            locateFailed = failed,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlacesUiState())

    fun setQuery(q: String) {
        query.value = q
    }

    fun hasLocationPermission() = places.hasLocationPermission()

    fun select(id: Long) {
        settings.setActivePlace(id)
        if (!settings.settings.value.weatherEnabled) settings.setWeatherEnabled(true)
        weather.refresh(force = true)
    }

    /** One approximate fix; [onFound] gets a candidate to name and save. */
    fun locate(onFound: (PlaceCandidate) -> Unit) {
        if (locating.value) return
        locateFailed.value = false
        locating.value = true
        viewModelScope.launch {
            val found = places.currentLocation()
            locating.value = false
            if (found == null) locateFailed.value = true else onFound(found)
        }
    }

    fun locationDenied() {
        locateFailed.value = true
    }

    fun save(candidate: PlaceCandidate, name: String) {
        viewModelScope.launch {
            val id = places.add(candidate, name)
            query.value = ""
            select(id)
        }
    }

    fun rename(id: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { places.rename(id, name) }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            places.delete(id)
            if (settings.settings.value.activePlaceId == id) settings.setActivePlace(null)
            weather.refresh(force = true)
        }
    }
}

/** Pick, add, rename and delete saved weather places. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacesSheet(onDismiss: () -> Unit) {
    val vm = closetViewModel { c, _ -> PlacesViewModel(c.places, c.settings, c.weather) }
    val state by vm.state.collectAsStateWithLifecycle()
    val c = ClosetTheme.colors
    val focus = LocalFocusManager.current
    var naming by remember { mutableStateOf<PlaceCandidate?>(null) }
    var renaming by remember { mutableStateOf<Place?>(null) }
    var deleting by remember { mutableStateOf<Place?>(null) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.locate { naming = it } else vm.locationDenied()
    }
    fun useCurrent() {
        focus.clearFocus()
        if (vm.hasLocationPermission()) vm.locate { naming = it }
        else permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = {
            Box(Modifier.padding(top = 12.dp, bottom = 6.dp).size(width = 38.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(c.line))
        },
    ) {
        Column(
            Modifier
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(stringResource(R.string.places_title), style = ClosetType.headline, color = c.text)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.places_body), style = ClosetType.body, color = c.text2)
            Spacer(Modifier.height(16.dp))

            if (state.places.isEmpty()) {
                Text(
                    stringResource(R.string.places_empty),
                    style = ClosetType.body,
                    color = c.text3,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            } else {
                state.places.forEach { place ->
                    PlaceRow(
                        place = place,
                        selected = place.id == state.activeId,
                        onSelect = { vm.select(place.id); onDismiss() },
                        onRename = { renaming = place },
                        onDelete = { deleting = place },
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(14.dp))
            FieldLabel(stringResource(R.string.places_add))
            ActionRow(
                icon = Icons.Rounded.MyLocation,
                text = stringResource(if (state.locating) R.string.places_locating else R.string.places_use_current),
                busy = state.locating,
                onClick = ::useCurrent,
            )
            AnimatedVisibility(state.locateFailed, enter = fadeIn(), exit = fadeOut()) {
                Text(
                    stringResource(R.string.places_locate_failed),
                    style = ClosetType.caption,
                    color = c.danger,
                    modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            SearchBox(state.query, vm::setQuery, state.searching)

            if (state.searchFailed) {
                Hint(stringResource(R.string.places_search_failed))
            } else if (state.query.trim().length >= 2 && !state.searching && state.results.isEmpty()) {
                Hint(stringResource(R.string.places_no_results))
            }
            state.results.forEach { result ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .pressable(scaleDown = 0.98f) { focus.clearFocus(); naming = result }
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.LocationCity, null, tint = c.text2, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(result.name, style = ClosetType.bodyStrong, color = c.text)
                        result.detail?.let { Text(it, style = ClosetType.caption, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    naming?.let { candidate ->
        TagNameDialog(
            title = stringResource(R.string.places_name_title),
            initial = candidate.name,
            placeholder = stringResource(R.string.places_name_hint),
            onConfirm = { name -> vm.save(candidate, name); naming = null },
            onDismiss = { naming = null },
        )
    }
    renaming?.let { place ->
        TagNameDialog(
            title = stringResource(R.string.places_rename),
            initial = place.name,
            placeholder = stringResource(R.string.places_name_hint),
            onConfirm = { name -> vm.rename(place.id, name); renaming = null },
            onDismiss = { renaming = null },
        )
    }
    deleting?.let { place ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = c.surface,
            shape = RoundedCornerShape(26.dp),
            title = { Text(stringResource(R.string.places_delete_title, place.name), style = ClosetType.headline, color = c.text) },
            text = { Text(stringResource(R.string.places_delete_body), style = ClosetType.body, color = c.text2) },
            confirmButton = {
                TextButton(onClick = { vm.delete(place.id); deleting = null }) {
                    Text(stringResource(R.string.action_delete), style = ClosetType.bodyStrong, color = c.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text(stringResource(R.string.action_cancel), style = ClosetType.bodyStrong, color = c.text2)
                }
            },
        )
    }
}

@Composable
private fun PlaceRow(place: Place, selected: Boolean, onSelect: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    val c = ClosetTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val border by animateColorAsState(if (selected) c.selectedBorder else c.line, label = "placeBorder")
    val bg by animateColorAsState(if (selected) c.selectedBg else Color.Transparent, label = "placeBg")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .pressable(scaleDown = 0.98f, onClick = onSelect)
            .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(if (selected) c.fab else c.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (selected) Icons.Rounded.Check else Icons.Rounded.Place,
                null,
                tint = if (selected) c.onFab else if (c.isDark) c.text else c.accent,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(place.name, style = ClosetType.bodyStrong, color = if (selected) c.selectedFg else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                place.detail ?: String.format(java.util.Locale.US, "%.2f, %.2f", place.latitude, place.longitude),
                style = ClosetType.caption,
                color = c.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SoftIconButton(Icons.Rounded.Edit, stringResource(R.string.places_rename), onRename, size = 34.dp)
        Spacer(Modifier.width(6.dp))
        SoftIconButton(Icons.Rounded.DeleteOutline, stringResource(R.string.action_delete), onDelete, size = 34.dp, tint = c.danger)
    }
}

@Composable
private fun ActionRow(icon: ImageVector, text: String, busy: Boolean, onClick: () -> Unit) {
    val c = ClosetTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(c.accentSoft)
            .pressable(scaleDown = 0.98f, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        else Icon(icon, null, tint = if (c.isDark) c.text else c.accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = ClosetType.bodyStrong, color = c.text)
    }
}

@Composable
private fun SearchBox(query: String, onChange: (String) -> Unit, searching: Boolean) {
    val c = ClosetTheme.colors
    val focus = LocalFocusManager.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(c.field)
            .border(1.dp, c.line, shape)
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = c.text2, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(stringResource(R.string.places_search_hint), style = ClosetType.body, color = c.text3)
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = ClosetType.body.copy(color = c.text),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        when {
            searching -> CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.padding(8.dp).size(18.dp))
            query.isNotEmpty() -> SoftIconButton(Icons.Rounded.Close, stringResource(R.string.action_clear), { onChange("") }, size = 34.dp)
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = ClosetType.caption, color = ClosetTheme.colors.text3, modifier = Modifier.padding(top = 10.dp, start = 4.dp).heightIn(min = 18.dp))
}
