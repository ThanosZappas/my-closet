package com.mycloset.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Temperatures, seasons and occasions are bit masks (see [com.mycloset.data.model.BitFlag]):
 * multi-select presets without join tables. Free-form tags live in [TagEntity].
 */
@Entity(tableName = "outfits")
data class OutfitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val notes: String,
    val temperatures: Int,
    val seasons: Int,
    val occasions: Int,
    val layers: Int,
    /** In half stars: 0 = not rated, 1 = ½ … 10 = 5 stars. */
    val rating: Int,
    val favorite: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    /** Set while a delete can still be undone; purged later. */
    val deletedAt: Long? = null,
)

@Entity(
    tableName = "outfit_photos",
    foreignKeys = [ForeignKey(
        entity = OutfitEntity::class, parentColumns = ["id"], childColumns = ["outfitId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("outfitId")],
)
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val outfitId: Long,
    /** File name inside the app's private photos folder. */
    val fileName: String,
    /** 0 is the cover. */
    val position: Int,
)

@Entity(tableName = "tags", indices = [Index(value = ["name"], unique = true)])
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)

@Entity(
    tableName = "outfit_tags",
    primaryKeys = ["outfitId", "tagId"],
    foreignKeys = [
        ForeignKey(entity = OutfitEntity::class, parentColumns = ["id"], childColumns = ["outfitId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TagEntity::class, parentColumns = ["id"], childColumns = ["tagId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("tagId")],
)
data class OutfitTagEntity(val outfitId: Long, val tagId: Long)

@Entity(
    tableName = "wears",
    foreignKeys = [ForeignKey(
        entity = OutfitEntity::class, parentColumns = ["id"], childColumns = ["outfitId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("outfitId"), Index("day")],
)
data class WearEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val outfitId: Long,
    /** LocalDate.toEpochDay(). */
    val day: Long,
    val loggedAt: Long,
)

/** An outfit with the aggregates the lists need, computed in SQL. */
data class OutfitRow(
    @Embedded val outfit: OutfitEntity,
    val wornCount: Int,
    val lastWornDay: Long?,
    val coverFile: String?,
)

/** A saved weather location; coordinates rounded to about 1 km. */
@Entity(tableName = "places")
data class PlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** e.g. "Thessaloniki, Greece"; null for a saved current location without a lookup. */
    val detail: String?,
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long,
)
