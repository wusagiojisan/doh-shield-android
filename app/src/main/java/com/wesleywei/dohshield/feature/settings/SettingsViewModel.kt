package com.wesleywei.dohshield.feature.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wesleywei.dohshield.core.network.DohServerConfig
import com.wesleywei.dohshield.core.network.DohServers
import com.wesleywei.dohshield.data.preferences.UserPreferences
import com.wesleywei.dohshield.data.preferences.UserPreferencesRepository
import com.wesleywei.dohshield.data.repository.DnsLogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val dnsLogRepository: DnsLogRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.userPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    fun selectPresetServer(config: DohServerConfig) {
        viewModelScope.launch {
            preferencesRepository.selectPresetServer(config)
        }
    }

    fun setCustomServerUrl(url: String) {
        viewModelScope.launch {
            preferencesRepository.setCustomServer(url)
        }
    }

    fun disableCustomServer() {
        viewModelScope.launch {
            preferencesRepository.disableCustomServer()
        }
    }

    fun setQueryLogEnabled(enabled: Boolean) {
        viewModelScope.launch {
            dnsLogRepository.clearAll()
            preferencesRepository.setQueryLogEnabled(enabled)
        }
    }

    fun setLanguage(tag: String) {
        val localeList = if (tag == "system") {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        AppCompatDelegate.setApplicationLocales(localeList)
    }

    val presetServers: List<DohServerConfig> = DohServers.presets
}
