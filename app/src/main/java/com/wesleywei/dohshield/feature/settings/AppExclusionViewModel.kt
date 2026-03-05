package com.wesleywei.dohshield.feature.settings

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wesleywei.dohshield.data.preferences.UserPreferencesRepository
import com.wesleywei.dohshield.vpn.VpnConnectionManager
import com.wesleywei.dohshield.vpn.VpnState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.wesleywei.dohshield.R
import javax.inject.Inject

@HiltViewModel
class AppExclusionViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val connectionManager: VpnConnectionManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    data class AppItem(
        val packageName: String,
        val label: String,
        val icon: Drawable
    )

    val excludedApps: StateFlow<Set<String>> = preferencesRepository.userPreferences
        .map { it.excludedApps }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _snackbarMessage = MutableSharedFlow<String>()
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    // 只列出使用者看得到的 App（有 launcher icon），排除 App 自身
    val installedApps: StateFlow<List<AppItem>> = flow {
        val pm = context.packageManager
        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { appInfo ->
                appInfo.packageName != context.packageName &&
                        (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0
            }
            .map { appInfo ->
                AppItem(
                    packageName = appInfo.packageName,
                    label = pm.getApplicationLabel(appInfo).toString(),
                    icon = pm.getApplicationIcon(appInfo.packageName)
                )
            }
            .sortedBy { it.label.lowercase() }
        emit(apps)
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleExclusion(packageName: String, excluded: Boolean) {
        viewModelScope.launch {
            val current = excludedApps.value.toMutableSet()
            if (excluded) current.add(packageName) else current.remove(packageName)
            preferencesRepository.setExcludedApps(current)

            // VPN 連線中才需要重啟
            if (connectionManager.state.value is VpnState.Connected) {
                _snackbarMessage.emit(context.getString(R.string.app_exclusion_restarting))
                connectionManager.stopVpn()
                delay(800)
                connectionManager.startVpn()
            }
        }
    }
}
