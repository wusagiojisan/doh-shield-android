package com.wesleywei.dohshield.core.packet

import org.junit.Assert.*
import org.junit.Test

class UdpHeaderTest {

    private fun buildUdpPacket(
        srcPort: Int = 12345,
        dstPort: Int = 53,
        payload: ByteArray = byteArrayOf(0xAB.toByte(), 0xCD.toByte())
    ): ByteArray {
        val udpLen = 8 + payload.size
        val totalLen = 20 + udpLen
        val packet = ByteArray(totalLen)
        // IP header (20 bytes stub)
        packet[0] = 0x45.toByte()
        // UDP header at offset 20
        packet[20] = ((srcPort shr 8) and 0xFF).toByte()
        packet[21] = (srcPort and 0xFF).toByte()
        packet[22] = ((dstPort shr 8) and 0xFF).toByte()
        packet[23] = (dstPort and 0xFF).toByte()
        packet[24] = ((udpLen shr 8) and 0xFF).toByte()
        packet[25] = (udpLen and 0xFF).toByte()
        System.arraycopy(payload, 0, packet, 28, payload.size)
        return packet
    }

    @Test
    fun `parse UDP header - ports correct`() {
        val packet = buildUdpPacket(srcPort = 12345, dstPort = 53)
        val udp = UdpHeader.parse(packet, ipHeaderLength = 20)
        assertNotNull(udp)
        assertEquals(12345, udp!!.sourcePort)
        assertEquals(53, udp.destPort)
    }

    @Test
    fun `parse UDP header - payload correct`() {
        val payload = byteArrayOf(0x01, 0x02, 0x03, 0x04)
        val packet = buildUdpPacket(payload = payload)
        val udp = UdpHeader.parse(packet, ipHeaderLength = 20)
        assertNotNull(udp)
        assertArrayEquals(payload, udp!!.payload)
    }

    @Test
    fun `parse returns null when packet too short`() {
        val packet = ByteArray(25)  // 20 IP + only 5 bytes UDP (需要 8)
        assertNull(UdpHeader.parse(packet, ipHeaderLength = 20))
    }

    @Test
    fun `parse high port number correctly`() {
        val packet = buildUdpPacket(srcPort = 65535, dstPort = 53)
        val udp = UdpHeader.parse(packet, ipHeaderLength = 20)
        assertEquals(65535, udp!!.sourcePort)
    }
}
