package com.mycloset.ui.editor

import android.graphics.RectF
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mycloset.R
import com.mycloset.data.OutfitRepository
import com.mycloset.data.PhotoStorage
import com.mycloset.data.SettingsRepository
import com.mycloset.data.TempUnit
import com.mycloset.data.model.Occasion
import com.mycloset.data.model.OutfitDraft
import com.mycloset.data.model.Season
import com.mycloset.data.model.Tag
import com.mycloset.data.model.TemperatureBand
import com.mycloset.data.model.maskToSet
import com.mycloset.data.model.toMask
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditorUiState(
    val loaded: Boolean = false,
    val draft: OutfitDraft = OutfitDraft(),
    val importing: Int = 0,
    val saving: Boolean = false,
    /** Photo being cropped, if the crop tool is open. */
    val cropping: String? = null,
) {
    val isNew: Boolean get() = draft.id == 0L
}

/**
 * Holds the outfit being edited. Everything is mirrored into [SavedStateHandle], because
 * opening the camera can get the app killed in the background and the edit must survive that.
 */
class EditorViewModel(
    private val handle: SavedStateHandle,
    private val repo: OutfitRepository,
    private val photos: PhotoStorage,
    settings: SettingsRepository,
    private val appScope: CoroutineScope,
) : ViewModel() {

    private val outfitId: Long = handle["id"] ?: 0L
    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    val tags: StateFlow<List<Tag>> = repo.tags.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val unit: TempUnit = settings.settings.value.unit

    private val errors = Channel<Int>(Channel.BUFFERED)
    val errorEvents = errors.receiveAsFlow()

    private var original: OutfitDraft = OutfitDraft()
    /** Files written during this edit; deleted again unless the outfit is saved with them. */
    private val created = linkedSetOf<String>()
    private var saved = false
    /** After the system recreated us we can't tell what changed, so always ask before discarding. */
    private var restoredAfterDeath = false

    init {
        val restored = restore()
        if (restored != null) {
            _state.value = EditorUiState(loaded = true, draft = restored, cropping = handle[K_CROP])
        } else if (outfitId != 0L) {
            viewModelScope.launch {
                val draft = repo.draft(outfitId) ?: OutfitDraft()
                original = draft
                _state.value = EditorUiState(loaded = true, draft = draft)
                persist()
            }
        } else {
            _state.value = EditorUiState(loaded = true)
            persist()
        }
    }

    val isDirty: Boolean get() = restoredAfterDeath || _state.value.draft != original

    private fun edit(change: OutfitDraft.() -> OutfitDraft) {
        _state.update { it.copy(draft = it.draft.change()) }
        persist()
    }

    fun setName(name: String) = edit { copy(name = name.take(60)) }
    fun setNotes(notes: String) = edit { copy(notes = notes.take(500)) }
    fun toggle(band: TemperatureBand) = edit { copy(temperatures = temperatures.toggle(band)) }
    fun toggle(season: Season) = edit { copy(seasons = seasons.toggle(season)) }
    fun toggle(occasion: Occasion) = edit { copy(occasions = occasions.toggle(occasion)) }
    fun toggleTag(id: Long) = edit { copy(tagIds = tagIds.toggle(id)) }
    fun setRating(halves: Int) = edit { copy(rating = halves.coerceIn(0, 10)) }
    fun setLayers(layers: Int) = edit { copy(layers = layers.coerceIn(1, 5)) }
    fun makeCover(file: String) = edit { copy(photos = listOf(file) + (photos - file)) }
    fun removePhoto(file: String) = edit { copy(photos = photos - file) }

    fun addTag(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val tag = repo.createTag(name)
            edit { copy(tagIds = tagIds + tag.id) }
        }
    }

    fun importPhotos(uris: List<Uri>, cropAfter: Boolean = false) {
        if (uris.isEmpty()) return
        _state.update { it.copy(importing = it.importing + uris.size) }
        viewModelScope.launch {
            for (uri in uris) {
                val result = runCatching { photos.import(uri) }
                _state.update { it.copy(importing = it.importing - 1) }
                result.onSuccess { file ->
                    created += file
                    edit { copy(photos = photos + file) }
                    if (cropAfter) openCrop(file)
                }.onFailure { errors.send(R.string.editor_import_failed) }
            }
        }
    }

    fun openCrop(file: String?) {
        _state.update { it.copy(cropping = file) }
        handle[K_CROP] = file
    }

    fun applyCrop(file: String, quarterTurns: Int, rect: RectF) {
        openCrop(null)
        _state.update { it.copy(importing = it.importing + 1) }
        viewModelScope.launch {
            val result = runCatching { photos.crop(file, quarterTurns, rect) }
            _state.update { it.copy(importing = it.importing - 1) }
            result.onSuccess { newFile ->
                created += newFile
                edit { copy(photos = photos.map { if (it == file) newFile else it }) }
            }.onFailure { errors.send(R.string.editor_import_failed) }
        }
    }

    /** Calls [onSaved] with the outfit's id once stored. */
    fun save(onSaved: (id: Long, isNew: Boolean) -> Unit) {
        val draft = _state.value.draft
        if (_state.value.saving) return
        if (draft.photos.isEmpty() && draft.name.isBlank()) {
            errors.trySend(R.string.editor_need_something)
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val id = repo.save(draft)
            saved = true
            val unused = (original.photos + created).toSet() - draft.photos.toSet()
            appScope.launch { photos.delete(unused) }
            onSaved(id, draft.id == 0L)
        }
    }

    override fun onCleared() {
        if (!saved) {
            // Abandoned edit: drop only the files this session created.
            val leftovers = created - original.photos.toSet()
            appScope.launch { photos.delete(leftovers) }
        }
    }

    private fun persist() {
        val d = _state.value.draft
        handle[K_LOADED] = true
        handle[K_ID] = d.id
        handle[K_NAME] = d.name
        handle[K_NOTES] = d.notes
        handle[K_PHOTOS] = ArrayList(d.photos)
        handle[K_TEMPS] = d.temperatures.toMask()
        handle[K_SEASONS] = d.seasons.toMask()
        handle[K_OCCASIONS] = d.occasions.toMask()
        handle[K_TAGS] = d.tagIds.toLongArray()
        handle[K_LAYERS] = d.layers
        handle[K_RATING] = d.rating
        handle[K_FAVORITE] = d.favorite
        handle[K_CREATED_AT] = d.createdAt
        handle[K_ORIGINAL_PHOTOS] = ArrayList(original.photos)
        handle[K_NEW_FILES] = ArrayList(created)
    }

    private fun restore(): OutfitDraft? {
        if (handle.get<Boolean>(K_LOADED) != true) return null
        val draft = OutfitDraft(
            id = handle[K_ID] ?: 0L,
            name = handle[K_NAME] ?: "",
            notes = handle[K_NOTES] ?: "",
            photos = handle.get<ArrayList<String>>(K_PHOTOS).orEmpty(),
            temperatures = maskToSet(handle[K_TEMPS] ?: 0),
            seasons = maskToSet(handle[K_SEASONS] ?: 0),
            occasions = maskToSet(handle[K_OCCASIONS] ?: 0),
            tagIds = handle.get<LongArray>(K_TAGS)?.toSet().orEmpty(),
            layers = handle[K_LAYERS] ?: 2,
            rating = handle[K_RATING] ?: 0,
            favorite = handle[K_FAVORITE] ?: false,
            createdAt = handle[K_CREATED_AT] ?: 0L,
        )
        created += handle.get<ArrayList<String>>(K_NEW_FILES).orEmpty()
        // Only the original photo list matters from here on (for cleaning up files).
        original = draft.copy(photos = handle.get<ArrayList<String>>(K_ORIGINAL_PHOTOS).orEmpty())
        restoredAfterDeath = true
        return draft
    }

    private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item

    private companion object {
        const val K_LOADED = "draft_loaded"
        const val K_ID = "draft_id"
        const val K_NAME = "draft_name"
        const val K_NOTES = "draft_notes"
        const val K_PHOTOS = "draft_photos"
        const val K_TEMPS = "draft_temps"
        const val K_SEASONS = "draft_seasons"
        const val K_OCCASIONS = "draft_occasions"
        const val K_TAGS = "draft_tags"
        const val K_LAYERS = "draft_layers"
        const val K_RATING = "draft_rating"
        const val K_FAVORITE = "draft_favorite"
        const val K_CREATED_AT = "draft_created_at"
        const val K_ORIGINAL_PHOTOS = "draft_original_photos"
        const val K_NEW_FILES = "draft_new_files"
        const val K_CROP = "draft_crop"
    }
}
