package com.axelfrache.salty.core.di

import com.axelfrache.salty.BuildConfig
import com.axelfrache.salty.core.database.SaltyDatabase
import com.axelfrache.salty.core.network.networkModule
import com.axelfrache.salty.core.sync.OfflineWriter
import com.axelfrache.salty.core.sync.SyncEngine
import com.axelfrache.salty.core.sync.SyncHandler
import com.axelfrache.salty.core.sync.SyncRequester
import com.axelfrache.salty.core.sync.WorkManagerSyncRequester
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val databaseModule = module {
    single { SaltyDatabase.create(androidContext()) }
}

/**
 * A feature adds its sync handler in its own module:
 * `singleOf(::JournalSyncHandler) bind SyncHandler::class`.
 */
val syncModule = module {
    single<SyncRequester> { WorkManagerSyncRequester(androidContext()) }
    single { SyncEngine(get<SaltyDatabase>().pendingOperationDao(), getAll<SyncHandler>()) }
    single { OfflineWriter(get(), get()) }
}

/** Every Koin module of the app; feature modules are added here. */
val appModules = listOf(
    databaseModule,
    syncModule,
    networkModule(baseUrl = BuildConfig.API_BASE_URL, debug = BuildConfig.DEBUG),
)
