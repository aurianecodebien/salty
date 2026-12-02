package com.axelfrache.salty

import android.app.Application
import com.axelfrache.salty.core.database.SaltyDatabase
import com.axelfrache.salty.core.sync.OfflineWriter
import com.axelfrache.salty.core.sync.SyncEngine
import com.axelfrache.salty.core.sync.SyncHandler
import com.axelfrache.salty.core.sync.SyncRequester
import com.axelfrache.salty.core.sync.WorkManagerSyncRequester

// Single instances for the whole app; to be moved to the DI module once it exists.
class SaltyApp : Application() {

    val database: SaltyDatabase by lazy { SaltyDatabase.create(this) }

    /** One handler per entityType enqueued by the features. */
    private val syncHandlers: List<SyncHandler> by lazy { emptyList() }

    val syncRequester: SyncRequester by lazy { WorkManagerSyncRequester(this) }

    val syncEngine: SyncEngine by lazy {
        SyncEngine(database.pendingOperationDao(), syncHandlers)
    }

    val offlineWriter: OfflineWriter by lazy { OfflineWriter(database, syncRequester) }

    override fun onCreate() {
        super.onCreate()
        // Flush operations left over from a previous session.
        syncRequester.requestSync()
    }
}
