package com.axelfrache.salty.core.sync

import com.axelfrache.salty.core.database.entity.PendingOperationEntity

/**
 * Pushes one kind of record to the API. Each feature provides one handler per
 * [entityType] it enqueues, and contributes it to the Hilt set with `@Binds @IntoSet` (see [com.axelfrache.salty.core.di.SyncModule]).
 */
interface SyncHandler {

    /** Must match [PendingOperationEntity.entityType] of the operations it handles. */
    val entityType: String

    suspend fun push(operation: PendingOperationEntity): SyncResult
}

sealed interface SyncResult {
    /** The API accepted the operation; it is removed from the queue. */
    data object Success : SyncResult

    /** Transient failure (no network, timeout, 5xx); the operation is retried later. */
    data object Retry : SyncResult

    /** The API refused the operation for good (4xx); retrying cannot help, it is dropped. */
    data class Rejected(val reason: String) : SyncResult
}
