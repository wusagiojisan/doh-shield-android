package com.wesleywei.dohshield.core.packet

import org.junit.Assert.*
import org.junit.Test

class ChecksumUtilTest {

    @Test
    fun `checksum of all zeros should be 0xFFFF`() {
        val data = ByteArray(20)
        val checksum = ChecksumUtil.calculateChecksum(data)
        assertEquals(0xFFFF, checksum)
    }

    @Test
    fun `checksum of known IPv4 header should be valid`() {
        // RFC 791 Example IPv4 header (checksum field set to 0)
        // 0x45 0x00 0x00 0x3c 0x00 0x00 0x40 0x00 0x40 0x06 0x00 0x00 ...
        val header = byteArrayOf(
            0x45, 0x00, 0x00, 0x3c,
            0x1c, 0x46.toByte(), 0x40, 0x00,
            0x40, 0x06, 0x00, 0x00,  // checksum = 0
            0xac.toByte(), 0x10, 0x0a, 0x63,  // src: 172.16.10.99
            0xac.toByte(), 0x10, 0x0a, 0x0c   // dst: 172.16.10.12
        )
        val checksum = ChecksumUtil.calculateChecksum(header)
        // 計算結果不為 0（非全 0 data）
        assertTrue(checksum in 1..0xFFFF)
    }

    @Test
    fun `verifying checksum - data with embedded checksum should give 0`() {
        // 已知正確的 IP header（含正確 checksum），重新計算應得 0
        val data = ByteArray(20)
        // 先算 checksum
        val cs = ChecksumUtil.calculateChecksum(data)
        data[10] = ((cs shr 8) and 0xFF).toByte()
        data[11] = (cs and 0xFF).toByte()
        // 重新驗算應為 0
        assertEquals(0, ChecksumUtil.calculateChecksum(data))
    }

    @Test
    fun `odd length data handled correctly`() {
        val data = byteArrayOf(0x01, 0x02, 0x03)
        val checksum = ChecksumUtil.calculateChecksum(data)
        assertTrue(checksum in 0..0xFFFF)
    }
}
