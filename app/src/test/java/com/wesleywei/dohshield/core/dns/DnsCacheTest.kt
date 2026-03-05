package com.wesleywei.dohshield.core.dns

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class DnsCacheTest {

    private lateinit var cache: DnsCache

    @Before
    fun setUp() {
        cache = DnsCache(maxSize = 5)
    }

    @Test
    fun `get returns null for missing entry`() {
        assertNull(cache.get("google.com", 1))
    }

    @Test
    fun `put and get returns correct response`() {
        val response = byteArrayOf(0x01, 0x02, 0x03)
        cache.put("google.com", 1, response, ttlSeconds = 300)
        assertArrayEquals(response, cache.get("google.com", 1))
    }

    @Test
    fun `expired entry returns null`() {
        val response = byteArrayOf(0x01, 0x02)
        cache.put("google.com", 1, response, ttlSeconds = -1)  // 已過期
        assertNull(cache.get("google.com", 1))
    }

    @Test
    fun `different types are cached separately`() {
        val responseA = byteArrayOf(0x01)
        val responseAAAA = byteArrayOf(0x02)
        cache.put("google.com", 1, responseA, 300)   // A record
        cache.put("google.com", 28, responseAAAA, 300) // AAAA record
        assertArrayEquals(responseA, cache.get("google.com", 1))
        assertArrayEquals(responseAAAA, cache.get("google.com", 28))
    }

    @Test
    fun `LRU eviction works when exceeding max size`() {
        val smallCache = DnsCache(maxSize = 3)
        smallCache.put("a.com", 1, byteArrayOf(1), 300)
        smallCache.put("b.com", 1, byteArrayOf(2), 300)
        smallCache.put("c.com", 1, byteArrayOf(3), 300)
        smallCache.put("d.com", 1, byteArrayOf(4), 300)  // 應該淘汰 a.com
        // 總數不超過 maxSize
        assertTrue(smallCache.size() <= 3)
    }

    @Test
    fun `clear removes all entries`() {
        cache.put("google.com", 1, byteArrayOf(1), 300)
        cache.put("yahoo.com", 1, byteArrayOf(2), 300)
        cache.clear()
        assertEquals(0, cache.size())
        assertNull(cache.get("google.com", 1))
    }
}
