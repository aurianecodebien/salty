package com.axelfrache.salty.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.axelfrache.salty.core.database.dao.PendingOperationDao
import com.axelfrache.salty.core.database.entity.PendingOperationEntity

/**
 * Local database, the single source of truth for the UI.
 *
 * Features add their entities to [entities] and expose their DAO here.
 * Any schema change bumps [version] and needs a migration (see mobile/README.md).
 */
@Database(
    entities = [PendingOperationEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class SaltyDatabase : RoomDatabase() {

    abstract fun pendingOperationDao(): PendingOperationDao

    companion object {
        private const val NAME = "salty.db"

        fun create(context: Context): SaltyDatabase =
            Room.databaseBuilder(context.applicationContext, SaltyDatabase::class.java, NAME)
                .build()
    }
}
