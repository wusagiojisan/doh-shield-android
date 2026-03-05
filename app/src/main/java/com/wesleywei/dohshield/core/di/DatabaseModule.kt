package com.wesleywei.dohshield.core.di

import android.content.Context
import androidx.room.Room
import com.wesleywei.dohshield.data.local.DohDatabase
import com.wesleywei.dohshield.data.local.dao.DnsQueryLogDao
import com.wesleywei.dohshield.data.repository.DnsLogRepository
import com.wesleywei.dohshield.data.repository.DnsLogRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseModule {

    @Binds
    @Singleton
    abstract fun bindDnsLogRepository(impl: DnsLogRepositoryImpl): DnsLogRepository

    companion object {
        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): DohDatabase {
            return Room.databaseBuilder(
                context,
                DohDatabase::class.java,
                "doh_shield.db"
            ).addMigrations(DohDatabase.MIGRATION_1_2, DohDatabase.MIGRATION_2_3).build()
        }

        @Provides
        @Singleton
        fun provideDnsQueryLogDao(db: DohDatabase): DnsQueryLogDao {
            return db.dnsQueryLogDao()
        }
    }
}
