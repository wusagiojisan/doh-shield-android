package com.wesleywei.dohshield.core.packet

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

/**
 * IP / UDP checksum 計算工具
 */
object ChecksumUtil {

    /**
     * 計算 one's complement checksum（通用於 IP/UDP/TCP）
     */
    fun calculateChecksum(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): Int {
        var sum = 0L
        var i = offset
        val end = offset + length

        // 每兩個 bytes 加總
        while (i < end - 1) {
            sum += ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            i += 2
        }
        // 剩餘一個 byte（奇數長度）
        if (i < end) {
            sum += (data[i].toInt() and 0xFF) shl 8
        }
        // 折疊進位
        while (sum shr 16 != 0L) {
            sum = (sum and 0xFFFF) + (sum shr 16)
        }
        return (sum.inv() and 0xFFFF).toInt()
    }

    /**
     * 計算 IPv4 header checksum
     */
    fun ipv4HeaderChecksum(packet: ByteArray, ipHeaderLength: Int): Int {
        return calculateChecksum(packet, 0, ipHeaderLength)
    }

    /**
     * 計算 UDP checksum（需要 pseudo header）
     */
    fun udpChecksum(
        srcAddr: InetAddress,
        dstAddr: InetAddress,
        udpSegment: ByteArray // UDP header + payload
    ): Int {
        return when {
            srcAddr is Inet4Address -> udpChecksumIPv4(srcAddr, dstAddr, udpSegment)
            srcAddr is Inet6Address -> udpChecksumIPv6(srcAddr, dstAddr, udpSegment)
            else -> 0
        }
    }

    private fun udpChecksumIPv4(
        src: InetAddress,
        dst: InetAddress,
        udpSegment: ByteArray
    ): Int {
        // IPv4 pseudo header: src(4) + dst(4) + zero(1) + proto(1) + udp_len(2)
        val pseudoHeader = ByteArray(12)
        System.arraycopy(src.address, 0, pseudoHeader, 0, 4)
        System.arraycopy(dst.address, 0, pseudoHeader, 4, 4)
        pseudoHeader[8] = 0
        pseudoHeader[9] = 17 // UDP protocol
        pseudoHeader[10] = ((udpSegment.size shr 8) and 0xFF).toByte()
        pseudoHeader[11] = (udpSegment.size and 0xFF).toByte()

        val buf = pseudoHeader + udpSegment
        return calculateChecksum(buf)
    }

    private fun udpChecksumIPv6(
        src: InetAddress,
        dst: InetAddress,
        udpSegment: ByteArray
    ): Int {
        // IPv6 pseudo header: src(16) + dst(16) + udp_len(4) + zero(3) + next_header(1)
        val pseudoHeader = ByteArray(40)
        System.arraycopy(src.address, 0, pseudoHeader, 0, 16)
        System.arraycopy(dst.address, 0, pseudoHeader, 16, 16)
        val udpLen = udpSegment.size
        pseudoHeader[32] = ((udpLen shr 24) and 0xFF).toByte()
        pseudoHeader[33] = ((udpLen shr 16) and 0xFF).toByte()
        pseudoHeader[34] = ((udpLen shr 8) and 0xFF).toByte()
        pseudoHeader[35] = (udpLen and 0xFF).toByte()
        pseudoHeader[39] = 17 // UDP protocol

        val buf = pseudoHeader + udpSegment
        return calculateChecksum(buf)
    }
}
