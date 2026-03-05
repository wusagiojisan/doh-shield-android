package com.wesleywei.dohshield.vpn

import com.wesleywei.dohshield.core.dns.DnsCache
import com.wesleywei.dohshield.core.dns.DnsPacketParser
import com.wesleywei.dohshield.core.dns.DohResolver
import com.wesleywei.dohshield.core.network.DohClient
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * 測試 DohResolver 的 cache + retry + fallback 邏輯
 */
class DohResolverTest {

    private lateinit var primaryServer: MockWebServer
    private lateinit var fallbackServer: MockWebServer
    private lateinit var dohClient: DohClient
    private lateinit var dnsCache: DnsCache

    // 最小合法 DNS query bytes（查詢 example.com A record，ID=0x1234）
    private val rawQuery = byteArrayOf(
        0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        0x07, 0x65, 0x78, 0x61, 0x6d, 0x70, 0x6c, 0x65,
        0x03, 0x63, 0x6f, 0x6d, 0x00, 0x00, 0x01, 0x00, 0x01
    )

    private val fakeDnsQuery = DnsPacketParser.DnsQuery(
        transactionId = 0x1234,
        domain = "example.com",
        type = 1,
        rawQuery = rawQuery
    )

    // 偽造一個合法的 DNS response（A record response, RCODE=0）
    private val fakeSuccessResponse = byteArrayOf(
        0x12, 0x34,              // Transaction ID
        0x81.toByte(), 0x80.toByte(), // Flags: QR=1, RD=1, RA=1
        0x00, 0x01,              // QDCOUNT = 1
        0x00, 0x01,              // ANCOUNT = 1
        0x00, 0x00, 0x00, 0x00  // NS/AR = 0
    )

    @Before
    fun setUp() {
        primaryServer = MockWebServer()
        fallbackServer = MockWebServer()
        primaryServer.start()
        fallbackServer.start()
        dohClient = DohClient(OkHttpClient())
        dnsCache = DnsCache()
    }

    @After
    fun tearDown() {
        primaryServer.shutdown()
        fallbackServer.shutdown()
    }

    private fun makeResolver(
        logged: MutableList<Triple<String, Int, Boolean>> = mutableListOf()
    ) = DohResolver(
        dohClient = dohClient,
        dnsCache = dnsCache,
        primaryServerUrl = primaryServer.url("/dns-query").toString(),
        fallbackServerUrl = fallbackServer.url("/dns-query").toString(),
        onQueryLogged = { domain, type, cached, _, _ -> logged.add(Triple(domain, type, cached)) }
    )

    // ─── Cache 情境 ───────────────────────────────────────────────

    @Test
    fun `cache hit returns without any server request`() = runTest {
        dnsCache.put("example.com", 1, fakeSuccessResponse, ttlSeconds = 300)
        val logged = mutableListOf<Triple<String, Int, Boolean>>()
        val resolver = makeResolver(logged)

        val result = resolver.resolve(fakeDnsQuery, rawQuery)

        assertFalse(isServfail(result))
        assertEquals(0, primaryServer.requestCount)
        assertEquals(0, fallbackServer.requestCount)
        assertTrue("應記錄 cached=true", logged.first().third)
    }

    // ─── 成功情境 ─────────────────────────────────────────────────

    @Test
    fun `primary server succeeds on first attempt`() = runTest {
        primaryServer.enqueue(successResponse())
        val resolver = makeResolver()

        val result = resolver.resolve(fakeDnsQuery, rawQuery)

        assertFalse(isServfail(result))
        assertEquals(1, primaryServer.requestCount)
        assertEquals(0, fallbackServer.requestCount)
    }

    @Test
    fun `successful response is stored in cache`() = runTest {
        primaryServer.enqueue(successResponse())
        val resolver = makeResolver()

        resolver.resolve(fakeDnsQuery, rawQuery)

        assertNotNull("查詢結果應存入 cache", dnsCache.get("example.com", 1))
    }

    @Test
    fun `successful response logs cached=false`() = runTest {
        primaryServer.enqueue(successResponse())
        val logged = mutableListOf<Triple<String, Int, Boolean>>()
        val resolver = makeResolver(logged)

        resolver.resolve(fakeDnsQuery, rawQuery)

        assertFalse("應記錄 cached=false", logged.first().third)
    }

    // ─── 重試情境 ─────────────────────────────────────────────────

    @Test
    fun `primary fails once then succeeds on retry`() = runTest {
        primaryServer.enqueue(MockResponse().setResponseCode(500))  // 第一次失敗
        primaryServer.enqueue(successResponse())                    // 重試成功
        val resolver = makeResolver()

        val result = resolver.resolve(fakeDnsQuery, rawQuery)

        assertFalse(isServfail(result))
        assertEquals("主要伺服器應被請求 2 次", 2, primaryServer.requestCount)
        assertEquals("fallback 不應被使用", 0, fallbackServer.requestCount)
    }

    // ─── Fallback 情境 ────────────────────────────────────────────

    @Test
    fun `primary fails twice then fallback succeeds`() = runTest {
        primaryServer.enqueue(MockResponse().setResponseCode(500))
        primaryServer.enqueue(MockResponse().setResponseCode(500))
        fallbackServer.enqueue(successResponse())
        val resolver = makeResolver()

        val result = resolver.resolve(fakeDnsQuery, rawQuery)

        assertFalse(isServfail(result))
        assertEquals("主要伺服器應被請求 2 次", 2, primaryServer.requestCount)
        assertEquals("fallback 應被請求 1 次", 1, fallbackServer.requestCount)
    }

    @Test
    fun `fallback result is stored in cache`() = runTest {
        primaryServer.enqueue(MockResponse().setResponseCode(500))
        primaryServer.enqueue(MockResponse().setResponseCode(500))
        fallbackServer.enqueue(successResponse())
        val resolver = makeResolver()

        resolver.resolve(fakeDnsQuery, rawQuery)

        assertNotNull("fallback 結果應存入 cache", dnsCache.get("example.com", 1))
    }

    // ─── SERVFAIL 情境 ────────────────────────────────────────────

    @Test
    fun `all servers fail returns SERVFAIL`() = runTest {
        primaryServer.enqueue(MockResponse().setResponseCode(500))
        primaryServer.enqueue(MockResponse().setResponseCode(500))
        fallbackServer.enqueue(MockResponse().setResponseCode(500))
        val resolver = makeResolver()

        val result = resolver.resolve(fakeDnsQuery, rawQuery)

        assertTrue("全部失敗應回傳 SERVFAIL", isServfail(result))
        assertEquals(2, primaryServer.requestCount)
        assertEquals(1, fallbackServer.requestCount)
    }

    @Test
    fun `SERVFAIL response preserves original transaction ID`() = runTest {
        primaryServer.enqueue(MockResponse().setResponseCode(500))
        primaryServer.enqueue(MockResponse().setResponseCode(500))
        fallbackServer.enqueue(MockResponse().setResponseCode(500))
        val resolver = makeResolver()

        val result = resolver.resolve(fakeDnsQuery, rawQuery)

        assertEquals("Transaction ID 應保留", 0x12.toByte(), result[0])
        assertEquals("Transaction ID 應保留", 0x34.toByte(), result[1])
    }

    // ─── 工具方法 ─────────────────────────────────────────────────

    private fun successResponse() = MockResponse()
        .setResponseCode(200)
        .addHeader("Content-Type", "application/dns-message")
        .setBody(Buffer().write(fakeSuccessResponse))

    /** 判斷 DNS response 是否為 SERVFAIL（RCODE bits = 2） */
    private fun isServfail(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        return (bytes[3].toInt() and 0x0F) == 2
    }
}
