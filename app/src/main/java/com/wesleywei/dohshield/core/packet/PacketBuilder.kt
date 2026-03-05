package com.wesleywei.dohshield.core.packet

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

/**
 * 建構 DNS 回應封包
 * 將 DoH 取得的 DNS 回應包裝成 IP+UDP 封包寫回 TUN
 */
object PacketBuilder {

    /**
     * 建構完整的 IP+UDP+DNS 回應封包
     * @param originalIp  原始請求的 IP header（用來取得 src/dst 資訊）
     * @param originalUdp 原始請求的 UDP header（用來取得 src/dst port）
     * @param dnsResponse DNS 回應的 raw bytes
     */
    fun buildResponse(
        originalIp: IpHeader,
        originalUdp: UdpHeader,
        dnsResponse: ByteArray
    ): ByteArray {
        return when (originalIp.version) {
            4 -> buildIPv4Response(originalIp, originalUdp, dnsResponse)
            6 -> buildIPv6Response(originalIp, originalUdp, dnsResponse)
            else -> throw IllegalArgumentException("不支援的 IP 版本: ${originalIp.version}")
        }
    }

    private fun buildIPv4Response(
        ip: IpHeader,
        udp: UdpHeader,
        dnsResponse: ByteArray
    ): ByteArray {
        val udpLength = UdpHeader.HEADER_SIZE + dnsResponse.size
        val ipHeaderLen = 20
        val totalLength = ipHeaderLen + udpLength

        val packet = ByteArray(totalLength)

        // === IPv4 Header ===
        packet[0] = 0x45.toByte()  // version=4, IHL=5 (20 bytes)
        packet[1] = 0              // DSCP/ECN
        packet[2] = ((totalLength shr 8) and 0xFF).toByte()
        packet[3] = (totalLength and 0xFF).toByte()
        packet[4] = 0; packet[5] = 0   // Identification
        packet[6] = 0x40.toByte()       // Don't Fragment
        packet[7] = 0                   // Fragment offset
        packet[8] = 64                  // TTL
        packet[9] = IpHeader.PROTOCOL_UDP.toByte()
        packet[10] = 0; packet[11] = 0  // Checksum (先清零，後面計算)

        // swap src <-> dst
        val srcBytes = ip.destAddress.address  // 原始 dst 變成新的 src
        val dstBytes = ip.sourceAddress.address // 原始 src 變成新的 dst
        System.arraycopy(srcBytes, 0, packet, 12, 4)
        System.arraycopy(dstBytes, 0, packet, 16, 4)

        // 計算 IP header checksum
        val ipChecksum = ChecksumUtil.ipv4HeaderChecksum(packet, ipHeaderLen)
        packet[10] = ((ipChecksum shr 8) and 0xFF).toByte()
        packet[11] = (ipChecksum and 0xFF).toByte()

        // === UDP Header ===
        val udpOffset = ipHeaderLen
        // swap ports
        packet[udpOffset] = ((udp.destPort shr 8) and 0xFF).toByte()
        packet[udpOffset + 1] = (udp.destPort and 0xFF).toByte()
        packet[udpOffset + 2] = ((udp.sourcePort shr 8) and 0xFF).toByte()
        packet[udpOffset + 3] = (udp.sourcePort and 0xFF).toByte()
        packet[udpOffset + 4] = ((udpLength shr 8) and 0xFF).toByte()
        packet[udpOffset + 5] = (udpLength and 0xFF).toByte()
        packet[udpOffset + 6] = 0; packet[udpOffset + 7] = 0  // checksum 先清零

        // DNS payload
        System.arraycopy(dnsResponse, 0, packet, udpOffset + UdpHeader.HEADER_SIZE, dnsResponse.size)

        // 計算 UDP checksum
        val udpSegment = packet.copyOfRange(udpOffset, totalLength)
        val newSrc = InetAddress.getByAddress(srcBytes)
        val newDst = InetAddress.getByAddress(dstBytes)
        val udpChecksum = ChecksumUtil.udpChecksum(newSrc, newDst, udpSegment)
        packet[udpOffset + 6] = ((udpChecksum shr 8) and 0xFF).toByte()
        packet[udpOffset + 7] = (udpChecksum and 0xFF).toByte()

        return packet
    }

    private fun buildIPv6Response(
        ip: IpHeader,
        udp: UdpHeader,
        dnsResponse: ByteArray
    ): ByteArray {
        val udpLength = UdpHeader.HEADER_SIZE + dnsResponse.size
        val ipHeaderLen = 40
        val totalLength = ipHeaderLen + udpLength

        val packet = ByteArray(totalLength)

        // === IPv6 Header ===
        packet[0] = 0x60.toByte()  // version=6
        // Traffic class + Flow label = 0
        val payloadLen = udpLength
        packet[4] = ((payloadLen shr 8) and 0xFF).toByte()
        packet[5] = (payloadLen and 0xFF).toByte()
        packet[6] = IpHeader.PROTOCOL_UDP.toByte()  // Next Header
        packet[7] = 64  // Hop limit

        // swap src <-> dst
        val srcBytes = ip.destAddress.address
        val dstBytes = ip.sourceAddress.address
        System.arraycopy(srcBytes, 0, packet, 8, 16)
        System.arraycopy(dstBytes, 0, packet, 24, 16)

        // === UDP Header ===
        val udpOffset = ipHeaderLen
        packet[udpOffset] = ((udp.destPort shr 8) and 0xFF).toByte()
        packet[udpOffset + 1] = (udp.destPort and 0xFF).toByte()
        packet[udpOffset + 2] = ((udp.sourcePort shr 8) and 0xFF).toByte()
        packet[udpOffset + 3] = (udp.sourcePort and 0xFF).toByte()
        packet[udpOffset + 4] = ((udpLength shr 8) and 0xFF).toByte()
        packet[udpOffset + 5] = (udpLength and 0xFF).toByte()
        packet[udpOffset + 6] = 0; packet[udpOffset + 7] = 0

        // DNS payload
        System.arraycopy(dnsResponse, 0, packet, udpOffset + UdpHeader.HEADER_SIZE, dnsResponse.size)

        // 計算 UDP checksum
        val udpSegment = packet.copyOfRange(udpOffset, totalLength)
        val newSrc = InetAddress.getByAddress(srcBytes)
        val newDst = InetAddress.getByAddress(dstBytes)
        val udpChecksum = ChecksumUtil.udpChecksum(newSrc, newDst, udpSegment)
        packet[udpOffset + 6] = ((udpChecksum shr 8) and 0xFF).toByte()
        packet[udpOffset + 7] = (udpChecksum and 0xFF).toByte()

        return packet
    }
}
