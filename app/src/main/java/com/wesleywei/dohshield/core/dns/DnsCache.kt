package com.wesleywei.dohshield.core.dns

import com.wesleywei.dohshield.core.util.Constants

/**
 * DNS LRU Cache + TTL 支援
 * key = "domain:type"（例如 "google.com:1"）
 */
class DnsCache(private val maxSize: Int = Constants.DNS_CACHE_MAX_SIZE) {

    private val cache = object : LinkedHashMap<String, DnsCacheEntry>(maxSize, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, DnsCacheEntry>): Boolean {
            return size > maxSize
        }
    }

    private fun key(domain: String, type: Int) = "$domain:$type"

    /**
     * 查詢 cache
     * @return 有效的 DNS response bytes，或 null（未命中或已過期）
     */
    @Synchronized
    fun get(domain: String, type: Int): ByteArray? {
        val entry = cache[key(domain, type)] ?: return null
        if (entry.isExpired()) {
            cache.remove(key(domain, type))
            return null
        }
        return entry.responseBytes
    }

    /**
     * 存入 cache
     * @param ttlSeconds TTL（秒）
     */
    @Synchronized
    fun put(domain: String, type: Int, responseBytes: ByteArray, ttlSeconds: Long) {
        val expiresAt = System.currentTimeMillis() + ttlSeconds * 1000L
        cache[key(domain, type)] = DnsCacheEntry(responseBytes, expiresAt)
    }

    @Synchronized
    fun clear() = cache.clear()

    @Synchronized
    fun size() = cache.size
}
