package com.wesleywei.dohshield.core.dns

import org.junit.Assert.*
import org.junit.Test

class DnsPacketParserTest {

    /**
     * 建構一個最小合法的 DNS query bytes（12 bytes header + question section）
     * Transaction ID = 0x1234，查詢 example.com A record
     */
    private fun minimalDnsQuery(): ByteArray {
        return byteArrayOf(
            // Header
            0x12, 0x34,              // Transaction ID = 0x1234
            0x01, 0x00,              // Flags: QR=0 (query), RD=1
            0x00, 0x01,              // QDCOUNT = 1
            0x00, 0x00,              // ANCOUNT = 0
            0x00, 0x00,              // NSCOUNT = 0
            0x00, 0x00,              // ARCOUNT = 0
            // Question: example.com A
            0x07, 0x65, 0x78, 0x61, 0x6d, 0x70, 0x6c, 0x65, // "example"
            0x03, 0x63, 0x6f, 0x6d,  // "com"
            0x00,                    // root label
            0x00, 0x01,              // QTYPE = A (1)
            0x00, 0x01               // QCLASS = IN (1)
        )
    }

    @Test
    fun `replaceTransactionId replaces first two bytes`() {
        val original = byteArrayOf(0x12, 0x34, 0x00, 0x01)
        val result = DnsPacketParser.replaceTransactionId(original, 0xABCD)
        assertEquals(0xAB.toByte(), result[0])
        assertEquals(0xCD.toByte(), result[1])
        // 其他 bytes 不變
        assertEquals(0x00.toByte(), result[2])
        assertEquals(0x01.toByte(), result[3])
    }

    @Test
    fun `replaceTransactionId returns original for short data`() {
        val short = byteArrayOf(0x01)
        val result = DnsPacketParser.replaceTransactionId(short, 0xABCD)
        assertArrayEquals(short, result)
    }

    @Test
    fun `buildServfailResponse sets QR bit`() {
        val query = minimalDnsQuery()
        val servfail = DnsPacketParser.buildServfailResponse(query)
        assertNotNull(servfail)
        // Byte[2] bit7 (QR) 應為 1
        assertTrue((servfail!![2].toInt() and 0x80) != 0)
    }

    @Test
    fun `buildServfailResponse sets RCODE to SERVFAIL(2)`() {
        val query = minimalDnsQuery()
        val servfail = DnsPacketParser.buildServfailResponse(query)!!
        // Byte[3] low nibble = RCODE
        val rcode = servfail[3].toInt() and 0x0F
        assertEquals(2, rcode)
    }

    @Test
    fun `buildServfailResponse preserves transaction ID`() {
        val query = minimalDnsQuery()  // ID = 0x1234
        val servfail = DnsPacketParser.buildServfailResponse(query)!!
        assertEquals(0x12.toByte(), servfail[0])
        assertEquals(0x34.toByte(), servfail[1])
    }

    @Test
    fun `buildServfailResponse clears answer counts`() {
        val query = minimalDnsQuery()
        val servfail = DnsPacketParser.buildServfailResponse(query)!!
        // ANCOUNT, NSCOUNT, ARCOUNT 都應為 0
        assertEquals(0, servfail[6].toInt())
        assertEquals(0, servfail[7].toInt())
        assertEquals(0, servfail[8].toInt())
        assertEquals(0, servfail[9].toInt())
        assertEquals(0, servfail[10].toInt())
        assertEquals(0, servfail[11].toInt())
    }

    @Test
    fun `buildServfailResponse returns null for too short input`() {
        assertNull(DnsPacketParser.buildServfailResponse(ByteArray(5)))
    }

    @Test
    fun `extractMinTtl returns default when no answers`() {
        val ttl = DnsPacketParser.extractMinTtl(minimalDnsQuery())
        assertEquals(60L, ttl)
    }
}
