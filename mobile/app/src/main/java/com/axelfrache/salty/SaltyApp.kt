package com.axelfrache.salty

import android.app.Application
import com.axelfrache.salty.core.di.appModules
import com.axelfrache.salty.core.sync.SyncRequester
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.android.get
import org.koin.core.context.startKoin

class SaltyApp : Application() {

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@SaltyApp)
            modules(appModules)
        }
        // Flush operations left over from a previous session.
        get<SyncRequester>().requestSync()
    }
}
