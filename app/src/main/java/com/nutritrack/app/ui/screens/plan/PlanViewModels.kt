package com.nutritrack.app.ui.screens.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nutritrack.app.di.AppContainer
import com.nutritrack.app.domain.engine.ShoppingList
import com.nutritrack.app.domain.model.ShoppingItem
import com.nutritrack.app.domain.model.WeekDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class WeekViewModel(private val c: AppContainer) : ViewModel() {
    val week: StateFlow<List<WeekDay>> = c.planRepository.observeWeek()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(day: WeekDay) = viewModelScope.launch {
        c.planRepository.saveWeekDay(day)
        if (day.day == LocalDate.now().dayOfWeek) c.planRepository.materializeToday()
    }
}

class ShoppingViewModel(private val c: AppContainer) : ViewModel() {
    /** null = ancora in lettura. */
    val items: StateFlow<List<ShoppingItem>?> = c.shoppingRepository.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _building = MutableStateFlow(false)
    val building: StateFlow<Boolean> = _building

    /** Lista per i prossimi [days] giorni, oggi compreso; le ricette usate restano fissate nel menù. */
    fun build(days: Int) = viewModelScope.launch {
        if (_building.value) return@launch
        _building.value = true
        try {
            val items = withContext(Dispatchers.Default) { ShoppingList.merge(c.menuBuilder.ingredientsFor(LocalDate.now(), days)) }
            c.shoppingRepository.replaceGenerated(items)
        } finally {
            _building.value = false
        }
    }

    fun add(name: String) = viewModelScope.launch {
        if (name.isNotBlank()) c.shoppingRepository.addCustom(name.trim())
    }

    fun check(item: ShoppingItem, checked: Boolean) = viewModelScope.launch { c.shoppingRepository.setChecked(item.id, checked) }
    fun deleteChecked() = viewModelScope.launch { c.shoppingRepository.deleteChecked() }
}
