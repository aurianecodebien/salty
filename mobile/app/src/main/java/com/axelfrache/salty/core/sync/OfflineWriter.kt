package com.axelfrache.salty.core.sync

import androidx.room.withTransaction
import com.axelfrache.salty.core.database.SaltyDatabase
import com.axelfrache.salty.core.database.entity.OperationType
import com.axelfrache.salty.core.database.entity.PendingOperationEntity
import java.time.Clock
import java.time.Instant

/**
 * Entry point for every write made by a repository: saves locally first, then syncs.
 *
 * ```
 * offlineWriter.write("journal_entry", entry.id, OperationType.CREATE, json) {
 *     journalDao.upsert(entry)
 * }
 * ```
 */
class OfflineWriter(
    private val database: SaltyDatabase,
    private val syncRequester: SyncRequester,
    private val clock: Clock = Clock.systemUTC(),
) {

    /**
     * Runs [localWrite] and enqueues the matching operation in one transaction,
     * so the local data and the queue can never get out of step, then requests a sync.
     */
    suspend fun write(
        entityType: String,
        entityId: String,
        type: OperationType,
        payload: String?,
        localWrite: suspend () -> Unit,
    ) {
        database.withTransaction {
            localWrite()
            database.pendingOperationDao().insert(
                PendingOperationEntity(
                    entityType = entityType,
                    entityId = entityId,
                    type = type,
                    payload = payload,
                    createdAt = Instant.now(clock),
                ),
            )
        }
        syncRequester.requestSync()
    }
}
