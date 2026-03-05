package com.wesleywei.dohshield.vpn

import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 管理 VPN 啟動/停止，並廣播 VPN 狀態
 * 同時維護記憶體計數器（查詢紀錄關閉時的統計來源）
 */
@Singleton
class VpnConnectionManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _state = MutableStateFlow<VpnState>(VpnState.Disconnected)
    val state: StateFlow<VpnState> = _state.asStateFlow()

    private val _currentServerName = MutableStateFlow("")
    val currentServerName: StateFlow<String> = _currentServerName.asStateFlow()

    @Volatile private var connectedAt: Long = 0

    // 記憶體計數器（VPN 啟動時重置，查詢紀錄關閉時作為統計來源）
    private val _inMemoryTotalCount = MutableStateFlow(0L)
    val inMemoryTotalCount: StateFlow<Long> = _inMemoryTotalCount.asStateFlow()

    private val _inMemoryCachedCount = MutableStateFlow(0L)
    val inMemoryCachedCount: StateFlow<Long> = _inMemoryCachedCount.asStateFlow()

    private val _inMemoryAvgResponseMs = MutableStateFlow<Double?>(null)
    val inMemoryAvgResponseMs: StateFlow<Double?> = _inMemoryAvgResponseMs.asStateFlow()

    private var totalResponseMs = 0L
    private var responseCount = 0L

    fun updateState(state: VpnState) {
        _state.value = state
        if (state == VpnState.Connected) {
            connectedAt = System.currentTimeMillis()
        } else {
            connectedAt = 0
        }
    }

    fun setCurrentServer(name: String) {
        _currentServerName.value = name
    }

    fun getConnectedAtMs(): Long = connectedAt

    /** VPN 啟動時呼叫，重置記憶體計數器 */
    fun resetStats() {
        _inMemoryTotalCount.value = 0L
        _inMemoryCachedCount.value = 0L
        _inMemoryAvgResponseMs.value = null
        _currentServerName.value = ""
        totalResponseMs = 0L
        responseCount = 0L
    }

    /** 每筆查詢完成後呼叫（主執行緒）*/
    fun onQueryResolved(cached: Boolean, responseTimeMs: Long) {
        _inMemoryTotalCount.value++
        if (cached) {
            _inMemoryCachedCount.value++
        } else if (responseTimeMs > 0) {
            totalResponseMs += responseTimeMs
            responseCount++
            _inMemoryAvgResponseMs.value = totalResponseMs.toDouble() / responseCount
        }
    }

    fun startVpn() {
        val intent = Intent(context, DohVpnService::class.java).apply {
            action = DohVpnService.ACTION_START
        }
        context.startForegroundService(intent)
    }

    fun stopVpn() {
        val intent = Intent(context, DohVpnService::class.java).apply {
            action = DohVpnService.ACTION_STOP
        }
        context.startService(intent)
    }

    fun isConnected(): Boolean = _state.value is VpnState.Connected
}
