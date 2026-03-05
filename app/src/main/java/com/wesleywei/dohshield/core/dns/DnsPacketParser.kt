package com.wesleywei.dohshield.core.dns

import org.xbill.DNS.Message
import org.xbill.DNS.Record
import org.xbill.DNS.Section

/**
 * DNS 封包解析（基於 dnsjava）
 */
object DnsPacketParser {

    data class DnsQuery(
        val transactionId: Int,
        val domain: String,
        val type: Int,   // Record type，如 A=1, AAAA=28
        val rawQuery: ByteArray
    )

    /**
     * 解析 DNS query bytes
     * @return null 表示不是有效的 DNS query
     */
    fun parseQuery(data: ByteArray): DnsQuery? {
        return try {
            val message = Message(data)
            val question = message.getSection(Section.QUESTION).firstOrNull() ?: return null
            DnsQuery(
                transactionId = message.header.id,
                domain = question.name.toString().trimEnd('.'),
                type = question.type,
                rawQuery = data
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 複製 response 並替換 Transaction ID
     * 用於 cache hit 場景：用原始 query 的 ID 替換 cached response 的 ID
     */
    fun replaceTransactionId(responseBytes: ByteArray, newId: Int): ByteArray {
        if (responseBytes.size < 2) return responseBytes
        val copy = responseBytes.copyOf()
        copy[0] = ((newId shr 8) and 0xFF).toByte()
        copy[1] = (newId and 0xFF).toByte()
        return copy
    }

    /**
     * 從 DNS response 中取出最小的 TTL 值
     */
    fun extractMinTtl(responseBytes: ByteArray): Long {
        return try {
            val message = Message(responseBytes)
            val answers: List<Record> = message.getSection(Section.ANSWER)
            answers.minOfOrNull { it.ttl }?.coerceAtLeast(1L) ?: 60L
        } catch (e: Exception) {
            60L
        }
    }

    /**
     * 根據原始 query bytes 建構 SERVFAIL 回應
     * 當 DoH 查詢失敗時使用，避免客戶端無限等待逾時
     *
     * DNS Header (12 bytes):
     *   [0-1]  Transaction ID
     *   [2-3]  Flags: QR(1)|Opcode(4)|AA|TC|RD|RA|Z|AD|CD|RCODE(4)
     *   [4-5]  QDCOUNT
     *   [6-7]  ANCOUNT
     *   [8-9]  NSCOUNT
     *   [10-11] ARCOUNT
     */
    fun buildServfailResponse(queryBytes: ByteArray): ByteArray? {
        if (queryBytes.size < 12) return null
        val response = queryBytes.copyOf()
        // Byte[2]: 設 bit7=1 (QR=response)，保留 Opcode，清除 AA/TC，保留 RD
        response[2] = ((response[2].toInt() or 0x80) and 0xFB).toByte()  // QR=1, TC=0
        // Byte[3]: 設 RCODE=2 (SERVFAIL)，清除 RA/Z/AD/CD
        response[3] = ((response[3].toInt() and 0xF0) or 0x02).toByte()
        // 清除 Answer/Authority/Additional counts
        response[6] = 0; response[7] = 0
        response[8] = 0; response[9] = 0
        response[10] = 0; response[11] = 0
        return response
    }
}
