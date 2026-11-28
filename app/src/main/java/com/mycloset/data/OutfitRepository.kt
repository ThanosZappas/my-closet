package com.mycloset.data

import com.mycloset.data.db.OutfitDao
import com.mycloset.data.db.OutfitEntity
import com.mycloset.data.db.OutfitRow
import com.mycloset.data.db.TagEntity
import com.mycloset.data.db.WearEntity
import com.mycloset.data.model.Occasion
import com.mycloset.data.model.OutfitDetail
import com.mycloset.data.model.OutfitDraft
import com.mycloset.data.model.OutfitSummary
import com.mycloset.data.model.Season
import com.mycloset.data.model.Tag
import com.mycloset.data.model.TemperatureBand
import com.mycloset.data.model.Wear
import com.mycloset.data.model.maskToSet
import com.mycloset.data.model.toMask
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class OutfitRepository(
    private val dao: OutfitDao,
    private val photos: PhotoStorage,
    private val now: () -> Long = System::currentTimeMillis,
    private val today: () -> LocalDate = LocalDate::now,
) {

    val outfits: Flow<List<OutfitSummary>> =
        combine(dao.observeAll(), dao.observeOutfitTags()) { rows, links ->
            val tagsByOutfit = links.groupBy({ it.outfitId }, { it.tagId })
            rows.map { it.toSummary(tagsByOutfit[it.outfit.id].orEmpty().toSet()) }
        }

    val tags: Flow<List<Tag>> = dao.observeTags().map { list -> list.map { Tag(it.id, it.name) } }

    /** How many (not deleted) outfits use each tag. */
    val tagUsage: Flow<Map<Long, Int>> = dao.observeOutfitTags().map { links ->
        links.groupingBy { it.tagId }.eachCount()
    }

    val wears: Flow<List<Wear>> = dao.observeAllWears().map { list -> list.map { it.toWear() } }

    fun outfit(id: Long): Flow<OutfitDetail?> = combine(
        dao.observe(id),
        dao.observePhotos(id),
        dao.observeWears(id),
        tags,
        dao.observeOutfitTags(),
    ) { row, photoRows, wearRows, allTags, links ->
        row ?: return@combine null
        val tagIds = links.filter { it.outfitId == id }.map { it.tagId }.toSet()
        OutfitDetail(
            summary = row.toSummary(tagIds),
            photos = photoRows.map { it.fileName },
            tags = allTags.filter { it.id in tagIds },
            wears = wearRows.map { it.toWear() },
        )
    }

    suspend fun draft(id: Long): OutfitDraft? {
        val o = dao.get(id) ?: return null
        return OutfitDraft(
            id = o.id,
            name = o.name,
            notes = o.notes,
            photos = dao.photos(id).map { it.fileName },
            temperatures = maskToSet(o.temperatures),
            seasons = maskToSet(o.seasons),
            occasions = maskToSet(o.occasions),
            tagIds = dao.tagIds(id).toSet(),
            layers = o.layers,
            rating = o.rating,
            favorite = o.favorite,
            createdAt = o.createdAt,
        )
    }

    suspend fun save(draft: OutfitDraft): Long {
        val time = now()
        val entity = OutfitEntity(
            id = draft.id,
            name = draft.name.trim(),
            notes = draft.notes.trim(),
            temperatures = draft.temperatures.toMask(),
            seasons = draft.seasons.toMask(),
            occasions = draft.occasions.toMask(),
            layers = draft.layers,
            rating = draft.rating,
            favorite = draft.favorite,
            createdAt = if (draft.id == 0L) time else draft.createdAt,
            updatedAt = time,
        )
        return dao.save(entity, draft.photos, draft.tagIds)
    }

    suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite, now())

    /** Logs a wear for [day] unless one exists already. */
    suspend fun logWear(outfitId: Long, day: LocalDate = today()) {
        if (dao.wearOn(outfitId, day.toEpochDay()) == null) {
            dao.insertWear(WearEntity(outfitId = outfitId, day = day.toEpochDay(), loggedAt = now()))
        }
    }

    suspend fun removeWear(wearId: Long) = dao.deleteWear(wearId)

    /** "Wore it today" as a toggle. Returns whether the outfit is now marked worn today. */
    suspend fun toggleWornToday(outfitId: Long): Boolean {
        val existing = dao.wearOn(outfitId, today().toEpochDay())
        return if (existing != null) {
            dao.deleteWear(existing.id); false
        } else {
            logWear(outfitId); true
        }
    }

    /** Hides the outfit; [restore] brings it back until [purgeDeleted] runs. */
    suspend fun softDelete(id: Long) = dao.setDeletedAt(id, now())

    suspend fun restore(id: Long) = dao.setDeletedAt(id, null)

    suspend fun purgeDeleted() {
        dao.deletedIds().forEach { id -> photos.delete(dao.purge(id)) }
    }

    /** Clears photos left behind by an editor session the system killed before it finished. */
    suspend fun cleanOrphanPhotos() {
        photos.deleteUnreferenced(dao.allPhotoFiles().toSet(), minAgeMs = 6 * 60 * 60 * 1000L)
    }

    /** Returns the existing tag when one with the same name (any case) exists. */
    suspend fun createTag(name: String): Tag {
        val clean = name.trim()
        dao.tagByName(clean)?.let { return Tag(it.id, it.name) }
        val id = dao.insertTag(TagEntity(name = clean, createdAt = now()))
        return Tag(id, clean)
    }

    /** False when another tag already has that name. */
    suspend fun renameTag(id: Long, name: String): Boolean {
        val clean = name.trim()
        val clash = dao.tagByName(clean)
        if (clash != null && clash.id != id) return false
        dao.renameTag(id, clean)
        return true
    }

    suspend fun deleteTag(id: Long) = dao.deleteTag(id)

    private fun OutfitRow.toSummary(tagIds: Set<Long>) = OutfitSummary(
        id = outfit.id,
        name = outfit.name,
        notes = outfit.notes,
        coverFile = coverFile,
        temperatures = maskToSet<TemperatureBand>(outfit.temperatures),
        seasons = maskToSet<Season>(outfit.seasons),
        occasions = maskToSet<Occasion>(outfit.occasions),
        tagIds = tagIds,
        layers = outfit.layers,
        rating = outfit.rating,
        favorite = outfit.favorite,
        wornCount = wornCount,
        lastWorn = lastWornDay?.let(LocalDate::ofEpochDay),
        createdAt = outfit.createdAt,
    )

    private fun WearEntity.toWear() = Wear(id, outfitId, LocalDate.ofEpochDay(day))
}
