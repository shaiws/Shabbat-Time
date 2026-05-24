package com.example.ui

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.db.ShabbatEvent
import com.example.data.model.City
import com.example.data.repository.ShabbatRepository
import com.example.service.ShabbatAlarmScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ShabbatViewModel(
    application: Application,
    private val repository: ShabbatRepository
) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val prefs = context.getSharedPreferences(ShabbatAlarmScheduler.PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        const val THEME_SYSTEM = 0
        const val THEME_LIGHT = 1
        const val THEME_DARK = 2

        const val LANG_SYSTEM = 0
        const val LANG_EN = 1
        const val LANG_HE = 2
    }

    private val _appTheme = MutableStateFlow(prefs.getInt("app_theme", THEME_SYSTEM))
    val appTheme: StateFlow<Int> = _appTheme.asStateFlow()

    private val _appLang = MutableStateFlow(prefs.getInt("app_lang", LANG_SYSTEM))
    val appLang: StateFlow<Int> = _appLang.asStateFlow()

    fun updateTheme(theme: Int) {
        _appTheme.value = theme
        prefs.edit().putInt("app_theme", theme).apply()
    }

    fun updateLang(lang: Int) {
        _appLang.value = lang
        prefs.edit().putInt("app_lang", lang).apply()
        // Refresh data using the updated language
        viewModelScope.launch {
            _isLoading.value = true
            try {
                repository.refreshEvents(_selectedCity.value.geonameid, getApiLanguageParamForLang(lang))
                _errorMessage.value = null
            } catch (e: Exception) {
                Log.e("ShabbatViewModel", "Language change refresh failed", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun getApiLanguageParam(): String {
        return getApiLanguageParamForLang(_appLang.value)
    }

    private fun getApiLanguageParamForLang(lang: Int): String {
        return when (lang) {
            LANG_HE -> "h"
            LANG_EN -> "s"
            else -> {
                val sysLang = java.util.Locale.getDefault().language
                if (sysLang == "he" || sysLang == "iw") "h" else "s"
            }
        }
    }

    private val _selectedCity = MutableStateFlow(
        City.getByGeonameid(prefs.getInt(ShabbatAlarmScheduler.KEY_SELECTED_CITY, 281184)) // Default to Jerusalem
    )
    val selectedCity: StateFlow<City> = _selectedCity.asStateFlow()

    private val _isAlertEnabled = MutableStateFlow(
        prefs.getBoolean(ShabbatAlarmScheduler.KEY_ALERT_ENABLED, true)
    )
    val isAlertEnabled: StateFlow<Boolean> = _isAlertEnabled.asStateFlow()

    private val _alertOffsetMinutes = MutableStateFlow(
        prefs.getInt(ShabbatAlarmScheduler.KEY_ALERT_OFFSET, 20)
    )
    val alertOffsetMinutes: StateFlow<Int> = _alertOffsetMinutes.asStateFlow()

    private val _events = MutableStateFlow<List<ShabbatEvent>>(emptyList())
    val events: StateFlow<List<ShabbatEvent>> = _events.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        // Collect local room cache state reactively based on chosen city
        viewModelScope.launch {
            _selectedCity.collectLatest { city ->
                repository.getCachedEvents(city.geonameid).collect { cachedList ->
                    _events.value = cachedList
                    // Re-align and schedule next alarm whenever cached list changes
                    if (_isAlertEnabled.value && cachedList.isNotEmpty()) {
                        ShabbatAlarmScheduler.scheduleNextAlarm(context, cachedList)
                    }
                }
            }
        }

        // Fetch initial list automatically
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                repository.refreshEvents(_selectedCity.value.geonameid, getApiLanguageParam())
                _errorMessage.value = null
            } catch (e: Exception) {
                Log.e("ShabbatViewModel", "Initial sync failed", e)
                _errorMessage.value = "Connection issues. Displaying cached offline times if available."
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun selectCity(city: City) {
        viewModelScope.launch {
            _selectedCity.value = city
            prefs.edit().putInt(ShabbatAlarmScheduler.KEY_SELECTED_CITY, city.geonameid).apply()
            Log.d("ShabbatViewModel", "City changed to ${city.nameEn}, refreshing times...")
            
            _isLoading.value = true
            try {
                repository.refreshEvents(city.geonameid, getApiLanguageParam())
                _errorMessage.value = null
            } catch (e: Exception) {
                Log.e("ShabbatViewModel", "Refreshing city times failed", e)
                _errorMessage.value = "Offline: Showing cached times for ${city.nameHe}."
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun toggleAlert(enabled: Boolean) {
        _isAlertEnabled.value = enabled
        prefs.edit().putBoolean(ShabbatAlarmScheduler.KEY_ALERT_ENABLED, enabled).apply()
        Log.d("ShabbatViewModel", "Alert status changed: enabled=$enabled")
        ShabbatAlarmScheduler.scheduleNextAlarm(context, _events.value)
    }

    fun updateAlertOffset(offset: Int) {
        _alertOffsetMinutes.value = offset
        prefs.edit().putInt(ShabbatAlarmScheduler.KEY_ALERT_OFFSET, offset).apply()
        Log.d("ShabbatViewModel", "Alert offset set to $offset minutes preceding Shabbat")
        ShabbatAlarmScheduler.scheduleNextAlarm(context, _events.value)
    }

    fun forceRefresh() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                repository.refreshEvents(_selectedCity.value.geonameid, getApiLanguageParam())
                _errorMessage.value = null
            } catch (e: Exception) {
                Log.e("ShabbatViewModel", "Manual sync failed", e)
                _errorMessage.value = "Refreshed failed. Check internet connectivity."
            } finally {
                _isLoading.value = false
            }
        }
    }

    class Factory(
        private val application: Application,
        private val repository: ShabbatRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ShabbatViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return ShabbatViewModel(application, repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
