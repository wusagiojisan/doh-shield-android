package com.wesleywei.dohshield.feature.querylog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wesleywei.dohshield.data.local.entity.DnsQueryLogEntity
import com.wesleywei.dohshield.data.repository.DnsLogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class QueryLogViewModel @Inject constructor(
    private val dnsLogRepository: DnsLogRepository
) : ViewModel() {

    val searchQuery = MutableStateFlow("")
    /** null = All；1 = A；28 = AAAA；5 = CNAME */
    val typeFilter = MutableStateFlow<Int?>(null)

    private val rawLogs: StateFlow<List<DnsQueryLogEntity>> = dnsLogRepository.getRecentLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredLogs: StateFlow<List<DnsQueryLogEntity>> =
        combine(rawLogs, searchQuery, typeFilter) { logs, q, type ->
            logs.filter { log ->
                (q.isBlank() || log.domain.contains(q, ignoreCase = true)) &&
                (type == null || log.type == type)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun clearLogs() {
        viewModelScope.launch {
            dnsLogRepository.clearAll()
        }
    }
}
