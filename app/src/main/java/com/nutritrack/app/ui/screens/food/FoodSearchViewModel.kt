package com.nutritrack.app.ui.screens.food

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nutritrack.app.di.AppContainer
import com.nutritrack.app.domain.model.ChoiceGroup
import com.nutritrack.app.domain.model.FoodItem
import com.nutritrack.app.domain.model.HealthConditions
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.Recipe
import com.nutritrack.app.domain.model.byFrequency
import com.nutritrack.app.domain.repository.RemoteResult
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class FoodSearchState(
    val query: String = "",
    val local: List<FoodItem> = emptyList(),
    val remote: List<FoodItem> = emptyList(),
    val remoteLoading: Boolean = false,
    val remoteMessage: String? = null,
    val barcodeLoading: Boolean = false,
    val selected: FoodItem? = null,
)

sealed interface FoodEvent {
    data class Message(val text: String) : FoodEvent
    data class CreateFromBarcode(val barcode: String) : FoodEvent
}

@OptIn(FlowPreview::class)
class FoodSearchViewModel(
    private val c: AppContainer,
    val date: LocalDate,
    val slot: MealSlot,
) : ViewModel() {

    private val _state = MutableStateFlow(FoodSearchState())
    val state: StateFlow<FoodSearchState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<FoodEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<FoodEvent> = _events

    val recent: StateFlow<List<FoodItem>> = c.foodRepository.observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val custom: StateFlow<List<FoodItem>> = c.foodRepository.observeCustom()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recipes: StateFlow<List<Recipe>> = combine(c.diaryRepository.observeRecipes(), c.usageRepository.observe()) { list, usage ->
        // Prima i pasti adatti a questa fascia, poi per frequenza d'uso.
        list.byFrequency(usage, ChoiceGroup.RECIPE) { it.id.toString() }.sortedByDescending { it.defaultSlot == slot }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val conditions: StateFlow<HealthConditions> = c.profileRepository.observeProfile()
        .map { it?.conditions ?: HealthConditions() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, HealthConditions())

    private val queryFlow = MutableStateFlow("")

    init {
        queryFlow.debounce(200).onEach { q ->
            val results = if (q.isBlank()) emptyList() else c.foodRepository.searchLocal(q)
            _state.update { it.copy(local = results) }
        }.launchIn(viewModelScope)
    }

    fun onQuery(q: String) {
        _state.update { it.copy(query = q, remote = emptyList(), remoteMessage = null) }
        queryFlow.value = q
    }

    fun searchOnline() {
        val q = _state.value.query
        if (q.isBlank()) return
        _state.update { it.copy(remoteLoading = true, remoteMessage = null) }
        viewModelScope.launch {
            when (val r = c.foodRepository.searchRemote(q)) {
                is RemoteResult.Success -> _state.update { it.copy(remote = r.data, remoteLoading = false) }
                RemoteResult.NotFound -> _state.update { it.copy(remoteLoading = false, remoteMessage = "Nessun risultato su Open Food Facts") }
                is RemoteResult.Error -> _state.update { it.copy(remoteLoading = false, remoteMessage = r.message) }
            }
        }
    }

    fun onBarcode(code: String) {
        _state.update { it.copy(barcodeLoading = true) }
        viewModelScope.launch {
            when (val r = c.foodRepository.findByBarcode(code)) {
                is RemoteResult.Success -> _state.update { it.copy(barcodeLoading = false, selected = r.data) }
                RemoteResult.NotFound -> {
                    _state.update { it.copy(barcodeLoading = false) }
                    _events.emit(FoodEvent.Message("Prodotto non trovato: crealo tu, il codice è già compilato"))
                    _events.emit(FoodEvent.CreateFromBarcode(code))
                }
                is RemoteResult.Error -> {
                    _state.update { it.copy(barcodeLoading = false) }
                    _events.emit(FoodEvent.Message(r.message))
                }
            }
        }
    }

    fun select(food: FoodItem?) = _state.update { it.copy(selected = food) }

    fun add(food: FoodItem, grams: Double) {
        viewModelScope.launch {
            val saved = c.foodRepository.ensureSaved(food)
            c.diaryRepository.addFood(date, slot, saved, grams)
            _state.update { it.copy(selected = null) }
            _events.emit(FoodEvent.Message("${saved.name} aggiunto (${grams.toInt()} g)"))
        }
    }

    fun toggleFavorite(food: FoodItem) {
        viewModelScope.launch {
            val saved = c.foodRepository.ensureSaved(food)
            c.foodRepository.setFavorite(saved.id, !food.isFavorite)
            val updated = saved.copy(isFavorite = !food.isFavorite)
            _state.update { s ->
                s.copy(
                    selected = if (s.selected?.let { it.id == food.id && it.name == food.name } == true) updated else s.selected,
                    local = s.local.map { if (it.id == saved.id) updated else it },
                )
            }
        }
    }

    fun addRecipe(recipe: Recipe) {
        viewModelScope.launch {
            c.diaryRepository.addRecipe(date, slot, recipe.id)
            c.usageRepository.markUsed(ChoiceGroup.RECIPE, recipe.id.toString())
            _events.emit(FoodEvent.Message("${recipe.name} aggiunto"))
        }
    }

    fun deleteRecipe(recipe: Recipe) {
        viewModelScope.launch { c.diaryRepository.deleteRecipe(recipe.id) }
    }

    fun deleteCustomFood(food: FoodItem) {
        viewModelScope.launch { c.foodRepository.deleteFood(food.id) }
    }
}
