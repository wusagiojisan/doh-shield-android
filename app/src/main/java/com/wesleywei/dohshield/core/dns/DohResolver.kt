package com.wesleywei.dohshield.core.dns

import com.wesleywei.dohshield.core.network.DohClient
import com.wesleywei.dohshield.core.util.Constants
import kotlinx.coroutines.delay

/**
 * DNS 解析核心邏輯：cache + circuit breaker + retry + fallback
 *
 * 解析流程（cache miss）：
 *   Circuit CLOSED：
 *     1. 主要伺服器
 *     2. 失敗 → 等 100ms → 重試主要伺服器
 *     3. 仍失敗（連續 N 次後）→ Circuit OPEN → fallback
 *   Circuit OPEN：
 *     1. 直接走 fallback（不等待）
 *     2. 30s 後 → HALF_OPEN → 試探主要伺服器 → 成功恢復 / 失敗繼續 OPEN
 */
class DohResolver(
    private val dohClient: DohClient,
    private val dnsCache: DnsCache,
    private val primaryServerUrl: String,
    private val fallbackServerUrl: String,
    private val onQueryLogged: ((domain: String, type: Int, cached: Boolean, responseTimeMs: Long, resolvedBy: String) -> Unit)? = null,
    internal val circuitBreaker: CircuitBreaker = CircuitBreaker()
) {
    suspend fun resolve(query: DnsPacketParser.DnsQuery, rawQueryBytes: ByteArray): ByteArray {
        // 1. 查 cache
        dnsCache.get(query.domain, query.type)?.let { cached ->
            onQueryLogged?.invoke(query.domain, query.type, true, 0L, "")
            return cached
        }

        val startTime = System.currentTimeMillis()

        // 2. 主要伺服器（由 Circuit Breaker 決定是否嘗試）
        if (!circuitBreaker.shouldSkipPrimary()) {
            queryServer(primaryServerUrl, rawQueryBytes)?.let { response ->
                circuitBreaker.recordSuccess()
                cacheAndLog(query, response, System.currentTimeMillis() - startTime, primaryServerUrl)
                return response
            }
            circuitBreaker.recordFailure()

            // 重試一次（僅限 CLOSED 狀態；HALF_OPEN 只給一次機會）
            if (circuitBreaker.shouldRetry()) {
                delay(Constants.DOH_RETRY_DELAY_MS)
                queryServer(primaryServerUrl, rawQueryBytes)?.let { response ->
                    circuitBreaker.recordSuccess()
                    cacheAndLog(query, response, System.currentTimeMillis() - startTime, primaryServerUrl)
                    return response
                }
                circuitBreaker.recordFailure()
            }
        }

        // 3. Fallback 伺服器
        queryServer(fallbackServerUrl, rawQueryBytes)?.let { response ->
            cacheAndLog(query, response, System.currentTimeMillis() - startTime, fallbackServerUrl)
            return response
        }

        // 4. 全部失敗 → SERVFAIL
        return DnsPacketParser.buildServfailResponse(rawQueryBytes) ?: rawQueryBytes
    }

    private suspend fun queryServer(serverUrl: String, rawQueryBytes: ByteArray): ByteArray? {
        return try {
            dohClient.query(serverUrl, rawQueryBytes)
        } catch (_: Exception) {
            null
        }
    }

    private fun cacheAndLog(query: DnsPacketParser.DnsQuery, response: ByteArray, responseTimeMs: Long, resolvedBy: String) {
        val ttl = DnsPacketParser.extractMinTtl(response)
        dnsCache.put(query.domain, query.type, response, ttl)
        onQueryLogged?.invoke(query.domain, query.type, false, responseTimeMs, resolvedBy)
    }
}
