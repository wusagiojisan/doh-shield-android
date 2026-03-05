package com.wesleywei.dohshield.feature.home

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.VpnService
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wesleywei.dohshield.data.preferences.UserPreferencesRepository
import com.wesleywei.dohshield.data.repository.DnsLogRepository
import com.wesleywei.dohshield.vpn.VpnConnectionManager
import com.wesleywei.dohshield.vpn.VpnState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val connectionManager: VpnConnectionManager,
    private val dnsLogRepository: DnsLogRepository,
    private val preferencesRepository: UserPreferencesRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val vpnState: StateFlow<VpnState> = connectionManager.state
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VpnState.Disconnected)

    val queryLogEnabled: StateFlow<Boolean> = preferencesRepository.userPreferences
        .map { it.queryLogEnabled }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val totalQueryCount: StateFlow<Long> = preferencesRepository.userPreferences
        .map { it.queryLogEnabled }
        .flatMapLatest { enabled ->
            if (enabled) dnsLogRepository.getTotalQueryCount()
            else connectionManager.inMemoryTotalCount
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val cachedQueryCount: StateFlow<Long> = preferencesRepository.userPreferences
        .map { it.queryLogEnabled }
        .flatMapLatest { enabled ->
            if (enabled) dnsLogRepository.getCachedQueryCount()
            else connectionManager.inMemoryCachedCount
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val avgResponseTimeMs: StateFlow<Double?> = preferencesRepository.userPreferences
        .map { it.queryLogEnabled }
        .flatMapLatest { enabled ->
            if (enabled) dnsLogRepository.getAvgResponseTimeMs()
            else connectionManager.inMemoryAvgResponseMs
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val currentServerName: StateFlow<String> = connectionManager.currentServerName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val connectionDuration: StateFlow<String> = flow {
        while (true) {
            val at = connectionManager.getConnectedAtMs()
            emit(if (at > 0) formatDuration(System.currentTimeMillis() - at) else "")
            delay(1000)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    private fun formatDuration(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%02d:%02d:%02d".format(h, m, sec)
        else "%02d:%02d".format(m, sec)
    }

    /**
     * 嘗試切換 VPN 狀態
     * @return VPN 權限 Intent（若尚未授權），或 null（已授權或正在停止）
     */
    fun toggleVpn(): Intent? {
        return when (vpnState.value) {
            is VpnState.Connected -> {
                connectionManager.stopVpn()
                null
            }
            is VpnState.Disconnected, is VpnState.Error -> {
                val vpnIntent = VpnService.prepare(context)
                if (vpnIntent != null) {
                    vpnIntent  // 需要向使用者請求 VPN 權限
                } else {
                    connectionManager.startVpn()
                    null
                }
            }
            else -> null
        }
    }

    fun onVpnPermissionGranted() {
        connectionManager.startVpn()
    }
}
