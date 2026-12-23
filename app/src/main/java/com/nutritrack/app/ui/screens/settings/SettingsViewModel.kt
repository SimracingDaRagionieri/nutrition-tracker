package com.nutritrack.app.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nutritrack.app.di.AppContainer
import com.nutritrack.app.domain.model.AppSettings
import com.nutritrack.app.domain.model.MealReminder
import com.nutritrack.app.domain.model.TargetOverrides
import com.nutritrack.app.domain.model.UserProfile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val c: AppContainer) : ViewModel() {

    val profile: StateFlow<UserProfile?> = c.profileRepository.observeProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val reminders: StateFlow<List<MealReminder>> = c.settingsRepository.observeReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> = c.settingsRepository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun canScheduleExact(): Boolean = c.reminderScheduler.canScheduleExact()

    fun saveOverrides(o: TargetOverrides) = viewModelScope.launch {
        val p = c.profileRepository.getProfile() ?: return@launch
        c.profileRepository.saveProfile(p.copy(overrides = o))
    }

    fun updateReminder(r: MealReminder) = viewModelScope.launch {
        c.settingsRepository.saveReminder(r)
        c.reminderScheduler.scheduleMeal(r)
    }

    fun updateSettings(s: AppSettings) = viewModelScope.launch {
        val fixed = s.copy(
            waterIntervalMin = s.waterIntervalMin.coerceAtLeast(15),
            waterStartHour = s.waterStartHour.coerceIn(0, 23),
            waterEndHour = s.waterEndHour.coerceIn(s.waterStartHour.coerceIn(0, 23), 23),
        )
        c.settingsRepository.saveSettings(fixed)
        c.reminderScheduler.scheduleWater(fixed)
        c.reminderScheduler.scheduleEvening(fixed)
    }

    private val _exporting = kotlinx.coroutines.flow.MutableStateFlow(false)
    val exporting: StateFlow<Boolean> = _exporting

    /** Prepara i file e restituisce l'Intent di condivisione (null in caso di errore). */
    fun export(days: Int?, onReady: (android.content.Intent?) -> Unit) = viewModelScope.launch {
        _exporting.value = true
        val intent = runCatching { c.exportManager.export(days) }.getOrNull()
        _exporting.value = false
        onReady(intent)
    }

    fun rescheduleAll() = viewModelScope.launch { c.reminderScheduler.rescheduleAll(c.settingsRepository) }
}
