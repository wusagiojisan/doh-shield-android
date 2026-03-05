package com.wesleywei.dohshield.core.packet

/**
 * UDP header 解析
 * UDP header 固定 8 bytes:
 *   2 bytes source port
 *   2 bytes dest port
 *   2 bytes length
 *   2 bytes checksum
 */
data class UdpHeader(
    val sourcePort: Int,
    val destPort: Int,
    val length: Int,      // UDP header + payload 總長度
    val payload: ByteArray // UDP payload（DNS message）
) {
    companion object {
        const val HEADER_SIZE = 8

        fun parse(data: ByteArray, ipHeaderLength: Int): UdpHeader? {
            val udpOffset = ipHeaderLength
            if (data.size < udpOffset + HEADER_SIZE) return null

            val srcPort = ((data[udpOffset].toInt() and 0xFF) shl 8) or
                (data[udpOffset + 1].toInt() and 0xFF)
            val dstPort = ((data[udpOffset + 2].toInt() and 0xFF) shl 8) or
                (data[udpOffset + 3].toInt() and 0xFF)
            val length = ((data[udpOffset + 4].toInt() and 0xFF) shl 8) or
                (data[udpOffset + 5].toInt() and 0xFF)

            val payloadOffset = udpOffset + HEADER_SIZE
            val payloadLength = length - HEADER_SIZE
            if (payloadLength < 0 || data.size < payloadOffset + payloadLength) return null

            val payload = data.copyOfRange(payloadOffset, payloadOffset + payloadLength)

            return UdpHeader(
                sourcePort = srcPort,
                destPort = dstPort,
                length = length,
                payload = payload
            )
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is UdpHeader) return false
        return sourcePort == other.sourcePort &&
            destPort == other.destPort &&
            length == other.length &&
            payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = sourcePort
        result = 31 * result + destPort
        result = 31 * result + length
        result = 31 * result + payload.contentHashCode()
        return result
    }
}
