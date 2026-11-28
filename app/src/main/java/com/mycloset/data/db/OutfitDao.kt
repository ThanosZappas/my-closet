package com.mycloset.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

private const val ROW_SELECT = """
    SELECT o.*,
        (SELECT COUNT(*) FROM wears w WHERE w.outfitId = o.id) AS wornCount,
        (SELECT MAX(w.day) FROM wears w WHERE w.outfitId = o.id) AS lastWornDay,
        (SELECT p.fileName FROM outfit_photos p WHERE p.outfitId = o.id ORDER BY p.position LIMIT 1) AS coverFile
    FROM outfits o
"""

@Dao
abstract class OutfitDao {

    // Outfits

    @Query("$ROW_SELECT WHERE o.deletedAt IS NULL ORDER BY o.createdAt DESC")
    abstract fun observeAll(): Flow<List<OutfitRow>>

    @Query("$ROW_SELECT WHERE o.id = :id AND o.deletedAt IS NULL")
    abstract fun observe(id: Long): Flow<OutfitRow?>

    @Query("SELECT * FROM outfits WHERE id = :id")
    abstract suspend fun get(id: Long): OutfitEntity?

    @Insert
    abstract suspend fun insert(outfit: OutfitEntity): Long

    @Update
    abstract suspend fun update(outfit: OutfitEntity)

    @Query("UPDATE outfits SET favorite = :favorite, updatedAt = :now WHERE id = :id")
    abstract suspend fun setFavorite(id: Long, favorite: Boolean, now: Long)

    @Query("UPDATE outfits SET deletedAt = :at WHERE id = :id")
    abstract suspend fun setDeletedAt(id: Long, at: Long?)

    @Query("SELECT id FROM outfits WHERE deletedAt IS NOT NULL")
    abstract suspend fun deletedIds(): List<Long>

    @Query("DELETE FROM outfits WHERE id = :id")
    abstract suspend fun deleteRow(id: Long)

    // Photos

    @Query("SELECT * FROM outfit_photos WHERE outfitId = :outfitId ORDER BY position")
    abstract fun observePhotos(outfitId: Long): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM outfit_photos WHERE outfitId = :outfitId ORDER BY position")
    abstract suspend fun photos(outfitId: Long): List<PhotoEntity>

    @Query("SELECT fileName FROM outfit_photos")
    abstract suspend fun allPhotoFiles(): List<String>

    @Query("DELETE FROM outfit_photos WHERE outfitId = :outfitId")
    abstract suspend fun clearPhotos(outfitId: Long)

    @Insert
    abstract suspend fun insertPhotos(photos: List<PhotoEntity>)

    // Tags

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE")
    abstract fun observeTags(): Flow<List<TagEntity>>

    @Query("SELECT ot.* FROM outfit_tags ot JOIN outfits o ON o.id = ot.outfitId WHERE o.deletedAt IS NULL")
    abstract fun observeOutfitTags(): Flow<List<OutfitTagEntity>>

    @Query("SELECT tagId FROM outfit_tags WHERE outfitId = :outfitId")
    abstract suspend fun tagIds(outfitId: Long): List<Long>

    @Query("DELETE FROM outfit_tags WHERE outfitId = :outfitId")
    abstract suspend fun clearTags(outfitId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertOutfitTags(links: List<OutfitTagEntity>)

    @Insert
    abstract suspend fun insertTag(tag: TagEntity): Long

    @Query("SELECT * FROM tags WHERE name = :name COLLATE NOCASE LIMIT 1")
    abstract suspend fun tagByName(name: String): TagEntity?

    @Query("UPDATE tags SET name = :name WHERE id = :id")
    abstract suspend fun renameTag(id: Long, name: String)

    @Query("DELETE FROM outfit_tags WHERE tagId = :id")
    abstract suspend fun unlinkTag(id: Long)

    @Query("DELETE FROM tags WHERE id = :id")
    abstract suspend fun deleteTagRow(id: Long)

    // Wears

    @Query("SELECT * FROM wears WHERE outfitId = :outfitId ORDER BY day DESC, loggedAt DESC")
    abstract fun observeWears(outfitId: Long): Flow<List<WearEntity>>

    @Query("SELECT w.* FROM wears w JOIN outfits o ON o.id = w.outfitId WHERE o.deletedAt IS NULL")
    abstract fun observeAllWears(): Flow<List<WearEntity>>

    @Query("SELECT * FROM wears WHERE outfitId = :outfitId AND day = :day LIMIT 1")
    abstract suspend fun wearOn(outfitId: Long, day: Long): WearEntity?

    @Insert
    abstract suspend fun insertWear(wear: WearEntity): Long

    @Query("DELETE FROM wears WHERE id = :id")
    abstract suspend fun deleteWear(id: Long)

    @Query("DELETE FROM wears WHERE outfitId = :outfitId")
    abstract suspend fun clearWears(outfitId: Long)

    // Transactions

    @Transaction
    open suspend fun save(outfit: OutfitEntity, photoFiles: List<String>, tagIds: Collection<Long>): Long {
        val id = if (outfit.id == 0L) insert(outfit) else outfit.id.also { update(outfit) }
        clearPhotos(id)
        insertPhotos(photoFiles.mapIndexed { i, f -> PhotoEntity(outfitId = id, fileName = f, position = i) })
        clearTags(id)
        insertOutfitTags(tagIds.map { OutfitTagEntity(id, it) })
        return id
    }

    /** Removes the outfit and everything hanging off it; returns its photo files to delete. */
    @Transaction
    open suspend fun purge(id: Long): List<String> {
        val files = photos(id).map { it.fileName }
        clearPhotos(id)
        clearTags(id)
        clearWears(id)
        deleteRow(id)
        return files
    }

    @Transaction
    open suspend fun deleteTag(id: Long) {
        unlinkTag(id)
        deleteTagRow(id)
    }
}
