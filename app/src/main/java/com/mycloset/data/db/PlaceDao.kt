package com.mycloset.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaceDao {
    @Query("SELECT * FROM places ORDER BY createdAt")
    fun observeAll(): Flow<List<PlaceEntity>>

    @Query("SELECT * FROM places WHERE id = :id")
    suspend fun get(id: Long): PlaceEntity?

    @Query("SELECT * FROM places ORDER BY createdAt LIMIT 1")
    suspend fun first(): PlaceEntity?

    @Insert
    suspend fun insert(place: PlaceEntity): Long

    @Query("UPDATE places SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM places WHERE id = :id")
    suspend fun delete(id: Long)
}
