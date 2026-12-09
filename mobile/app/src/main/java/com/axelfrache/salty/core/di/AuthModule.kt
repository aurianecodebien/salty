package com.axelfrache.salty.core.di

import com.axelfrache.salty.core.auth.AuthApi
import com.axelfrache.salty.core.auth.AuthInterceptor
import com.axelfrache.salty.core.auth.AuthRepository
import com.axelfrache.salty.core.auth.DefaultAuthRepository
import com.axelfrache.salty.core.auth.KeystoreSessionStore
import com.axelfrache.salty.core.auth.SessionStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton
import okhttp3.Interceptor
import retrofit2.Retrofit

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {

    @Binds
    abstract fun sessionStore(impl: KeystoreSessionStore): SessionStore

    @Binds
    abstract fun authRepository(impl: DefaultAuthRepository): AuthRepository

    @Binds
    @IntoSet
    abstract fun authInterceptor(impl: AuthInterceptor): Interceptor

    companion object {
        @Provides
        @Singleton
        fun authApi(retrofit: Retrofit): AuthApi = retrofit.create(AuthApi::class.java)
    }
}
