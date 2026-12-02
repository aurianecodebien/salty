package com.axelfrache.salty.core.di

import android.content.Context
import com.axelfrache.salty.core.database.SaltyDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): SaltyDatabase = SaltyDatabase.create(context)
}
