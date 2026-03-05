package com.wesleywei.dohshield.data.repository

import com.wesleywei.dohshield.data.local.entity.DnsQueryLogEntity
import kotlinx.coroutines.flow.Flow

interface DnsLogRepository {
    fun getRecentLogs(limit: Int = 200): Flow<List<DnsQueryLogEntity>>
    fun getTotalQueryCount(): Flow<Long>
    fun getCachedQueryCount(): Flow<Long>
    fun getAvgResponseTimeMs(): Flow<Double?>
    suspend fun logQuery(domain: String, type: Int, cached: Boolean, responseTimeMs: Long = 0, resolvedBy: String = "")
    suspend fun clearAll()
}
