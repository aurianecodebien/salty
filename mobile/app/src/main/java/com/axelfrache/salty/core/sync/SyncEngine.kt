package com.axelfrache.salty.core.sync

import android.util.Log
import com.axelfrache.salty.core.database.dao.PendingOperationDao
import kotlin.coroutines.cancellation.CancellationException

/**
 * Replays the pending operations queue against the API, oldest first.
 *
 * Processing stops at the first operation that must be retried, so that later
 * operations on the same record are never sent before earlier ones.
 */
class SyncEngine(
    private val dao: PendingOperationDao,
    handlers: Collection<SyncHandler>,
    private val batchSize: Int = DEFAULT_BATCH_SIZE,
) {

    private val handlers: Map<String, SyncHandler> = handlers.associateBy { it.entityType }

    init {
        require(this.handlers.size == handlers.size) { "Duplicate SyncHandler entityType" }
    }

    suspend fun syncPending(): SyncOutcome {
        while (true) {
            val batch = dao.getOldest(batchSize)
            if (batch.isEmpty()) return SyncOutcome.Done

            for (operation in batch) {
                val handler = handlers[operation.entityType]
                    ?: error("No SyncHandler registered for entityType '${operation.entityType}'")

                val result = try {
                    handler.push(operation)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Push failed for operation ${operation.id}", e)
                    SyncResult.Retry
                }

                when (result) {
                    SyncResult.Success -> dao.delete(operation.id)
                    is SyncResult.Rejected -> {
                        Log.w(TAG, "Operation ${operation.id} rejected: ${result.reason}")
                        dao.delete(operation.id)
                    }
                    SyncResult.Retry -> {
                        dao.incrementAttempts(operation.id)
                        return SyncOutcome.Retry
                    }
                }
            }
        }
    }

    private companion object {
        const val TAG = "SyncEngine"
        const val DEFAULT_BATCH_SIZE = 50
    }
}

enum class SyncOutcome { Done, Retry }
