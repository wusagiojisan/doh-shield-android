package com.wesleywei.dohshield.core.packet

import java.net.InetAddress

/**
 * IPv4/IPv6 header 解析與存取
 */
data class IpHeader(
    val version: Int,          // 4 or 6
    val protocol: Int,         // e.g. 17 = UDP
    val sourceAddress: InetAddress,
    val destAddress: InetAddress,
    val headerLength: Int,     // IP header 長度（bytes）
    val totalLength: Int,      // 整個 IP packet 長度（bytes）
    val rawPacket: ByteArray   // 原始完整封包
) {
    companion object {
        const val PROTOCOL_UDP = 17

        /**
         * 解析 raw IP packet，支援 IPv4 與 IPv6
         */
        fun parse(data: ByteArray): IpHeader? {
            if (data.isEmpty()) return null
            val version = (data[0].toInt() and 0xFF) shr 4
            return when (version) {
                4 -> parseIPv4(data)
                6 -> parseIPv6(data)
                else -> null
            }
        }

        private fun parseIPv4(data: ByteArray): IpHeader? {
            if (data.size < 20) return null
            val ihl = (data[0].toInt() and 0x0F) * 4  // IP header length
            val totalLength = ((data[2].toInt() and 0xFF) shl 8) or (data[3].toInt() and 0xFF)
            val protocol = data[9].toInt() and 0xFF
            val src = InetAddress.getByAddress(data.copyOfRange(12, 16))
            val dst = InetAddress.getByAddress(data.copyOfRange(16, 20))
            return IpHeader(
                version = 4,
                protocol = protocol,
                sourceAddress = src,
                destAddress = dst,
                headerLength = ihl,
                totalLength = totalLength,
                rawPacket = data
            )
        }

        private fun parseIPv6(data: ByteArray): IpHeader? {
            if (data.size < 40) return null
            val payloadLength = ((data[4].toInt() and 0xFF) shl 8) or (data[5].toInt() and 0xFF)
            val nextHeader = data[6].toInt() and 0xFF  // next header = protocol
            val src = InetAddress.getByAddress(data.copyOfRange(8, 24))
            val dst = InetAddress.getByAddress(data.copyOfRange(24, 40))
            return IpHeader(
                version = 6,
                protocol = nextHeader,
                sourceAddress = src,
                destAddress = dst,
                headerLength = 40,
                totalLength = 40 + payloadLength,
                rawPacket = data
            )
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is IpHeader) return false
        return version == other.version &&
            protocol == other.protocol &&
            sourceAddress == other.sourceAddress &&
            destAddress == other.destAddress &&
            headerLength == other.headerLength &&
            totalLength == other.totalLength
    }

    override fun hashCode(): Int {
        var result = version
        result = 31 * result + protocol
        result = 31 * result + sourceAddress.hashCode()
        result = 31 * result + destAddress.hashCode()
        result = 31 * result + headerLength
        result = 31 * result + totalLength
        return result
    }
}
