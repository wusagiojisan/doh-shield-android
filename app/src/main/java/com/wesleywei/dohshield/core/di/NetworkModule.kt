package com.wesleywei.dohshield.core.di

import com.wesleywei.dohshield.core.network.DohClient
import com.wesleywei.dohshield.core.network.DynamicBootstrapDns
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(bootstrapDns: DynamicBootstrapDns): OkHttpClient {
        return OkHttpClient.Builder()
            .dns(bootstrapDns)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideDohClient(okHttpClient: OkHttpClient): DohClient {
        return DohClient(okHttpClient)
    }
}
