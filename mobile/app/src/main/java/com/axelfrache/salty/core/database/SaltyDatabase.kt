package com.axelfrache.salty.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.axelfrache.salty.core.database.dao.PendingOperationDao
import com.axelfrache.salty.core.database.entity.PendingOperationEntity
import com.axelfrache.salty.feature.catalogue.data.local.CachedMovieEntity
import com.axelfrache.salty.feature.catalogue.data.local.CatalogueDao

/**
 * Local database, the single source of truth for the UI.
 *
 * Features add their entities to [entities] and expose their DAO here.
 * Any schema change bumps [version] and needs a migration (see mobile/README.md).
 */
@Database(
    entities = [
        PendingOperationEntity::class,
        CachedMovieEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class SaltyDatabase : RoomDatabase() {

    abstract fun pendingOperationDao(): PendingOperationDao

    abstract fun catalogueDao(): CatalogueDao

    companion object {
        private const val NAME = "salty.db"

        /** Adds the catalogue cache (trending and popular movies). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `catalogue_movies` (
                        `list` TEXT NOT NULL,
                        `position` INTEGER NOT NULL,
                        `movie_id` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `overview` TEXT NOT NULL,
                        `release_date` TEXT NOT NULL,
                        `poster_url` TEXT,
                        `backdrop_url` TEXT,
                        `vote_average` REAL NOT NULL,
                        `vote_count` INTEGER NOT NULL,
                        `cached_at` INTEGER NOT NULL,
                        PRIMARY KEY(`list`, `movie_id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        fun create(context: Context): SaltyDatabase =
            Room.databaseBuilder(context.applicationContext, SaltyDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
