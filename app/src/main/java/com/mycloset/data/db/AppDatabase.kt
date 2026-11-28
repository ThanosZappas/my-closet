package com.mycloset.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        OutfitEntity::class, PhotoEntity::class, TagEntity::class, OutfitTagEntity::class,
        WearEntity::class, PlaceEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun outfitDao(): OutfitDao
    abstract fun placeDao(): PlaceDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "mycloset.db")
                .addMigrations(MIGRATION_1_2)
                .build()

        /** v2: ratings move to half stars (×2), and saved weather places. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE outfits SET rating = rating * 2")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `places` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `detail` TEXT, `latitude` REAL NOT NULL, " +
                        "`longitude` REAL NOT NULL, `createdAt` INTEGER NOT NULL)",
                )
            }
        }
    }
}
