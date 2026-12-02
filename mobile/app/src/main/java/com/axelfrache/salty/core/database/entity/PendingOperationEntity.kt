package com.axelfrache.salty.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

/**
 * A local write that has not been pushed to the API yet.
 *
 * Repositories write the data to its own table and enqueue an operation here in the
 * same transaction; the sync layer then replays operations in [createdAt] order.
 */
@Entity(
    tableName = "pending_operations",
    indices = [Index(value = ["entity_type", "entity_id"])],
)
data class PendingOperationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** Kind of record, e.g. "journal_entry". */
    @ColumnInfo(name = "entity_type")
    val entityType: String,
    /** Client-side id of the record. */
    @ColumnInfo(name = "entity_id")
    val entityId: String,
    val type: OperationType,
    /** JSON body to send, null for a delete. */
    val payload: String?,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    val attempts: Int = 0,
)

enum class OperationType { CREATE, UPDATE, DELETE }
