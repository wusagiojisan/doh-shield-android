package com.wesleywei.dohshield.data.repository

import com.wesleywei.dohshield.data.local.dao.DnsQueryLogDao
import com.wesleywei.dohshield.data.local.entity.DnsQueryLogEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class DnsLogRepositoryImpl @Inject constructor(
    private val dao: DnsQueryLogDao
) : DnsLogRepository {

    override fun getRecentLogs(limit: Int): Flow<List<DnsQueryLogEntity>> =
        dao.getRecentLogs(limit)

    override fun getTotalQueryCount(): Flow<Long> = dao.getTotalQueryCount()

    override fun getCachedQueryCount(): Flow<Long> = dao.getCachedQueryCount()

    override fun getAvgResponseTimeMs(): Flow<Double?> = dao.getAvgResponseTimeMs()

    override suspend fun logQuery(domain: String, type: Int, cached: Boolean, responseTimeMs: Long, resolvedBy: String) {
        dao.insert(DnsQueryLogEntity(domain = domain, type = type, cached = cached, responseTimeMs = responseTimeMs, resolvedBy = resolvedBy))
        dao.trimOldEntries()
    }

    override suspend fun clearAll() = dao.clearAll()
}
