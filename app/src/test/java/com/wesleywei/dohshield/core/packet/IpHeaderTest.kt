package com.wesleywei.dohshield.core.packet

import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress

class IpHeaderTest {

    /**
     * 一個合法的 IPv4 UDP DNS query 封包（20 bytes IP header + 8 bytes UDP + DNS）
     * 來源 IP: 10.0.0.2, 目標 IP: 1.1.1.1, src port: 12345, dst port: 53
     */
    private fun buildIpv4UdpPacket(
        srcIp: ByteArray = byteArrayOf(10, 0, 0, 2),
        dstIp: ByteArray = byteArrayOf(1, 1, 1, 1),
        srcPort: Int = 12345,
        dstPort: Int = 53,
        payload: ByteArray = byteArrayOf(0, 1, 2, 3)
    ): ByteArray {
        val udpLen = 8 + payload.size
        val totalLen = 20 + udpLen
        val packet = ByteArray(totalLen)
        // IP header
        packet[0] = 0x45.toByte()
        packet[2] = ((totalLen shr 8) and 0xFF).toByte()
        packet[3] = (totalLen and 0xFF).toByte()
        packet[9] = 17  // UDP
        System.arraycopy(srcIp, 0, packet, 12, 4)
        System.arraycopy(dstIp, 0, packet, 16, 4)
        // UDP header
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
    fun `parse IPv4 UDP packet - version and protocol correct`() {
        val packet = buildIpv4UdpPacket()
        val header = IpHeader.parse(packet)
        assertNotNull(header)
        assertEquals(4, header!!.version)
        assertEquals(IpHeader.PROTOCOL_UDP, header.protocol)
    }

    @Test
    fun `parse IPv4 packet - source and destination IP correct`() {
        val packet = buildIpv4UdpPacket(
            srcIp = byteArrayOf(10, 0, 0, 2),
            dstIp = byteArrayOf(1, 1, 1, 1)
        )
        val header = IpHeader.parse(packet)!!
        assertEquals(InetAddress.getByName("10.0.0.2"), header.sourceAddress)
        assertEquals(InetAddress.getByName("1.1.1.1"), header.destAddress)
    }

    @Test
    fun `parse IPv4 packet - header length correct`() {
        val packet = buildIpv4UdpPacket()
        val header = IpHeader.parse(packet)!!
        assertEquals(20, header.headerLength)
    }

    @Test
    fun `parse returns null for empty data`() {
        assertNull(IpHeader.parse(byteArrayOf()))
    }

    @Test
    fun `parse returns null for too short data`() {
        assertNull(IpHeader.parse(ByteArray(10)))
    }

    @Test
    fun `parse returns null for unsupported IP version`() {
        val data = ByteArray(20)
        data[0] = 0x30.toByte()  // version = 3
        assertNull(IpHeader.parse(data))
    }

    @Test
    fun `parse IPv6 packet - version correct`() {
        // 建構最小合法 IPv6 header (40 bytes)
        val data = ByteArray(60)
        data[0] = 0x60.toByte()  // version = 6
        data[6] = 17             // next header = UDP
        data[7] = 64             // hop limit
        // payload length
        data[4] = 0
        data[5] = 20
        // src/dst 各 16 bytes (全 0)
        val header = IpHeader.parse(data)
        assertNotNull(header)
        assertEquals(6, header!!.version)
        assertEquals(IpHeader.PROTOCOL_UDP, header.protocol)
    }
}
