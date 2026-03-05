package com.wesleywei.dohshield.core.dns

/**
 * DNS cache 中的一筆記錄
 * @param responseBytes raw DNS response bytes
 * @param expiresAt     過期時間（System.currentTimeMillis()，毫秒）
 */
data class DnsCacheEntry(
    val responseBytes: ByteArray,
    val expiresAt: Long
) {
    fun isExpired(): Boolean = System.currentTimeMillis() > expiresAt

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DnsCacheEntry) return false
        return expiresAt == other.expiresAt && responseBytes.contentEquals(other.responseBytes)
    }

    override fun hashCode(): Int {
        var result = responseBytes.contentHashCode()
        result = 31 * result + expiresAt.hashCode()
        return result
    }
}
