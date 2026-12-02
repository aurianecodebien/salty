package com.axelfrache.salty

import android.app.Application
import com.axelfrache.salty.core.database.SaltyDatabase

class SaltyApp : Application() {

    // Single instance for the whole app; to be moved to the DI module once it exists.
    val database: SaltyDatabase by lazy { SaltyDatabase.create(this) }
}
