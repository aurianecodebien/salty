package com.axelfrache.salty.core.di

import com.axelfrache.salty.core.database.SaltyDatabase
import com.axelfrache.salty.core.sync.OfflineWriter
import com.axelfrache.salty.core.sync.SyncEngine
import com.axelfrache.salty.core.sync.SyncHandler
import com.axelfrache.salty.core.sync.SyncRequester
import com.axelfrache.salty.core.sync.WorkManagerSyncRequester
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SyncModule {

    @Binds
    abstract fun syncRequester(impl: WorkManagerSyncRequester): SyncRequester

    /**
     * Declares the set of handlers, empty until a feature contributes one:
     * `@Binds @IntoSet abstract fun journalHandler(impl: JournalSyncHandler): SyncHandler`.
     */
    @Multibinds
    abstract fun syncHandlers(): Set<@JvmSuppressWildcards SyncHandler>

    companion object {
        @Provides
        @Singleton
        fun syncEngine(database: SaltyDatabase, handlers: Set<@JvmSuppressWildcards SyncHandler>): SyncEngine =
            SyncEngine(database.pendingOperationDao(), handlers.toList())

        @Provides
        @Singleton
        fun offlineWriter(database: SaltyDatabase, syncRequester: SyncRequester): OfflineWriter =
            OfflineWriter(database, syncRequester)
    }
}
