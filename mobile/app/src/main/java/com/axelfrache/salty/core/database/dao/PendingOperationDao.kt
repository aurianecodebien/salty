package com.axelfrache.salty.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.axelfrache.salty.core.database.entity.PendingOperationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingOperationDao {

    @Insert
    suspend fun insert(operation: PendingOperationEntity): Long

    /** Oldest operations first, so they are replayed in the order they were made. */
    @Query("SELECT * FROM pending_operations ORDER BY created_at, id LIMIT :limit")
    suspend fun getOldest(limit: Int): List<PendingOperationEntity>

    @Query("SELECT COUNT(*) FROM pending_operations")
    fun observeCount(): Flow<Int>

    @Query("UPDATE pending_operations SET attempts = attempts + 1 WHERE id = :id")
    suspend fun incrementAttempts(id: Long)

    @Query("DELETE FROM pending_operations WHERE id = :id")
    suspend fun delete(id: Long)
}
