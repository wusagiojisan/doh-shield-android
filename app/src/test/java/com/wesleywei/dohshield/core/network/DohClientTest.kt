package com.wesleywei.dohshield.core.network

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import okio.Buffer

class DohClientTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var dohClient: DohClient

    @Before
    fun setUp() {
        mockWebServer = MockWebServer()
        mockWebServer.start()
        dohClient = DohClient(OkHttpClient())
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
    }

    @Test
    fun `query sends POST with correct content type`() = runTest {
        val fakeResponse = byteArrayOf(0x00, 0x01, 0x80.toByte(), 0x00)
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/dns-message")
                .setBody(Buffer().write(fakeResponse))
        )

        val queryBytes = byteArrayOf(0x00, 0x01, 0x01, 0x00)
        val result = dohClient.query(mockWebServer.url("/dns-query").toString(), queryBytes)

        val recordedRequest = mockWebServer.takeRequest()
        assertEquals("POST", recordedRequest.method)
        assertEquals("application/dns-message", recordedRequest.getHeader("Content-Type"))
        assertArrayEquals(fakeResponse, result)
    }

    @Test
    fun `query throws IOException on HTTP error`() = runTest {
        mockWebServer.enqueue(MockResponse().setResponseCode(500))

        try {
            dohClient.query(mockWebServer.url("/dns-query").toString(), byteArrayOf(0x00, 0x01))
            fail("應該拋出 IOException")
        } catch (e: java.io.IOException) {
            assertTrue(e.message?.contains("500") == true)
        }
    }

    @Test
    fun `query sends Accept header`() = runTest {
        val fakeResponse = byteArrayOf(0x00, 0x01)
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/dns-message")
                .setBody(Buffer().write(fakeResponse))
        )

        dohClient.query(mockWebServer.url("/dns-query").toString(), byteArrayOf(0x00, 0x01))

        val request = mockWebServer.takeRequest()
        assertEquals("application/dns-message", request.getHeader("Accept"))
    }
}
