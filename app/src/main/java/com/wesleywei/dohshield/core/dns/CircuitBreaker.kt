package com.wesleywei.dohshield.core.dns

import android.util.Log

/**
 * DoH 主要伺服器的 Circuit Breaker。
 *
 * 狀態流程：
 *   CLOSED → (連續失敗 N 次) → OPEN → (等待 recoveryTimeoutMs) → HALF_OPEN
 *   HALF_OPEN + 成功 → CLOSED（恢復）
 *   HALF_OPEN + 失敗 → OPEN（重置等待時間）
 */
class CircuitBreaker(
    private val failureThreshold: Int = 5,
    val recoveryTimeoutMs: Long = 30_000L,
    private val currentTimeMs: () -> Long = { System.currentTimeMillis() }
) {
    enum class State { CLOSED, OPEN, HALF_OPEN }

    @Volatile var state = State.CLOSED
        private set
    @Volatile private var failureCount = 0
    @Volatile private var openedAt = 0L

    /**
     * 是否應跳過主要伺服器。
     * 同時處理 OPEN → HALF_OPEN 的轉換。
     */
    @Synchronized
    fun shouldSkipPrimary(): Boolean {
        if (state == State.OPEN && currentTimeMs() - openedAt >= recoveryTimeoutMs) {
            state = State.HALF_OPEN
            Log.d(TAG, "→ HALF_OPEN: 開始試探主要伺服器")
        }
        return state == State.OPEN
    }

    /** CLOSED 狀態才允許重試（HALF_OPEN 只給一次機會） */
    @Synchronized
    fun shouldRetry(): Boolean = state == State.CLOSED

    @Synchronized
    fun recordSuccess() {
        val wasNotClosed = state != State.CLOSED
        state = State.CLOSED
        failureCount = 0
        if (wasNotClosed) Log.i(TAG, "→ CLOSED: 主要伺服器已恢復")
    }

    @Synchronized
    fun recordFailure() {
        when (state) {
            State.HALF_OPEN -> trip()
            State.CLOSED -> {
                failureCount++
                Log.d(TAG, "連續失敗 $failureCount/$failureThreshold")
                if (failureCount >= failureThreshold) trip()
            }
            State.OPEN -> {}
        }
    }

    @Synchronized
    private fun trip() {
        state = State.OPEN
        openedAt = currentTimeMs()
        failureCount = 0
        Log.w(TAG, "→ OPEN: 主要伺服器暫停 ${recoveryTimeoutMs / 1000}s，改走 fallback")
    }

    companion object {
        const val TAG = "CircuitBreaker"
    }
}
