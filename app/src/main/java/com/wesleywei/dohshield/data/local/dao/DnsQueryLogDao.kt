package com.wesleywei.dohshield.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.wesleywei.dohshield.data.local.entity.DnsQueryLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DnsQueryLogDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: DnsQueryLogEntity)

    @Query("SELECT * FROM dns_query_log ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentLogs(limit: Int = 200): Flow<List<DnsQueryLogEntity>>

    @Query("SELECT COUNT(*) FROM dns_query_log")
    fun getTotalQueryCount(): Flow<Long>

    @Query("SELECT COUNT(*) FROM dns_query_log WHERE cached = 1")
    fun getCachedQueryCount(): Flow<Long>

    @Query("SELECT AVG(responseTimeMs) FROM dns_query_log WHERE cached = 0 AND responseTimeMs > 0")
    fun getAvgResponseTimeMs(): Flow<Double?>

    @Query("DELETE FROM dns_query_log")
    suspend fun clearAll()

    @Query("DELETE FROM dns_query_log WHERE id NOT IN (SELECT id FROM dns_query_log ORDER BY timestamp DESC LIMIT 1000)")
    suspend fun trimOldEntries()
}
