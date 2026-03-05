package com.wesleywei.dohshield.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.wesleywei.dohshield.data.local.dao.DnsQueryLogDao
import com.wesleywei.dohshield.data.local.entity.DnsQueryLogEntity

@Database(
    entities = [DnsQueryLogEntity::class],
    version = 3,
    exportSchema = true
)
abstract class DohDatabase : RoomDatabase() {
    abstract fun dnsQueryLogDao(): DnsQueryLogDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE dns_query_log ADD COLUMN responseTimeMs INTEGER NOT NULL DEFAULT 0")
            }
        }
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE dns_query_log ADD COLUMN resolvedBy TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
