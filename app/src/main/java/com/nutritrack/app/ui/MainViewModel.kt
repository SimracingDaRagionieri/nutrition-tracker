package com.nutritrack.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nutritrack.app.data.update.RemoteVersion
import com.nutritrack.app.di.AppContainer
import com.nutritrack.app.domain.engine.ActivityCalculator
import com.nutritrack.app.domain.engine.DayPlanner
import com.nutritrack.app.domain.engine.GapFillerEngine
import com.nutritrack.app.domain.engine.MenuMeal
import com.nutritrack.app.domain.engine.MenuPlanner
import com.nutritrack.app.domain.engine.WeightTrend
import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.ActivitySource
import com.nutritrack.app.domain.model.AppSettings
import com.nutritrack.app.domain.model.ChoiceGroup
import com.nutritrack.app.domain.model.ChoiceUsage
import com.nutritrack.app.domain.model.DayPlan
import com.nutritrack.app.domain.model.DayType
import com.nutritrack.app.domain.model.EatingOut
import com.nutritrack.app.domain.model.GapSuggestion
import com.nutritrack.app.domain.model.MacroTotals
import com.nutritrack.app.domain.model.Intensity
import com.nutritrack.app.domain.model.PregnancyFoodSafety
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.PlannedMeal
import com.nutritrack.app.domain.model.PlannedSport
import com.nutritrack.app.domain.model.Recipe
import com.nutritrack.app.domain.model.SportType
import com.nutritrack.app.domain.model.UserProfile
import com.nutritrack.app.domain.model.WeightTrendPoint
import com.nutritrack.app.domain.usecase.DailySummary
import com.nutritrack.app.health.HealthAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val version: RemoteVersion) : UpdateState
    data class Downloading(val version: RemoteVersion, val progress: Float) : UpdateState
    data class Ready(val version: RemoteVersion) : UpdateState
    data class Failed(val version: RemoteVersion?, val message: String) : UpdateState
}

sealed interface ProfileState {
    data object Loading : ProfileState
    data object Missing : ProfileState
    data class Ready(val profile: UserProfile) : ProfileState
}

/** ViewModel condiviso tra Dashboard, Diario e Sport: giorno selezionato e riepilogo. */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MainViewModel(private val c: AppContainer) : ViewModel() {

    private val _date = MutableStateFlow(LocalDate.now())
    val date: StateFlow<LocalDate> = _date.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    val profileState: StateFlow<ProfileState> = c.profileRepository.observeProfile()
        .map { if (it == null) ProfileState.Missing else ProfileState.Ready(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProfileState.Loading)

    val summary: StateFlow<DailySummary?> = _date
        .flatMapLatest { c.dailySummary(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val suggestions: StateFlow<List<GapSuggestion>> = summary
        .map { s -> s?.let { it.restGap to it.profile.conditions } }
        .distinctUntilChanged()
        .debounce(250)
        .mapLatest { pair ->
            if (pair == null) return@mapLatest emptyList()
            val (gap, cond) = pair
            // Esclude gli alimenti con allergeni dell'utente e quelli sconsigliati in gravidanza.
            val candidates = c.foodRepository.suggestionCandidates().filter { f ->
                f.conflicts(cond.allergens).isEmpty() &&
                    !(cond.allergens.isNotEmpty() && f.allergens == null) &&
                    !(cond.pregnancy.isActive && PregnancyFoodSafety.warningFor(f.name) != null)
            }
            GapFillerEngine.suggest(gap, candidates)
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Quante volte è stato chiesto "Cambia" per ogni fascia del giorno. */
    private val menuShifts = MutableStateFlow<Map<Pair<LocalDate, MealSlot>, Int>>(emptyMap())

    /** Ricette proposte per le fasce ancora aperte; null = in preparazione. */
    val menu: StateFlow<List<MenuMeal>?> = combine(
        summary, c.foodRepository.observeAll(), c.diaryRepository.observeRecipes(), menuShifts,
    ) { s, foods, saved, shifts ->
        if (s == null) return@combine null
        val slots = DayPlanner.openSlots(
            s.entries.values.flatten(), s.plannedMeals, s.date, LocalDate.now(), LocalTime.now().hour,
        )
        MenuPlanner.plan(
            budget = s.menuBudget,
            dayTargetKcal = s.targets.kcal,
            slots = slots,
            candidates = MenuPlanner.candidates(foods, saved, s.profile.conditions),
            date = s.date,
            conditions = s.profile.conditions,
            shifts = shifts.filterKeys { it.first == s.date }.mapKeys { it.key.second },
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val usage: StateFlow<List<ChoiceUsage>> = c.usageRepository.observe()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recipes: StateFlow<List<Recipe>> = c.diaryRepository.observeRecipes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> = c.settingsRepository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val weightTrend: StateFlow<List<WeightTrendPoint>> = c.bodyRepository.observeWeights()
        .map { WeightTrend.movingAverage(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ---- Aggiornamenti in-app ----
    private val _update = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val update: StateFlow<UpdateState> = _update.asStateFlow()
    val installedVersion: String get() = c.appUpdater.installedVersionName

    init {
        checkForUpdates(manual = false)
    }

    fun checkForUpdates(manual: Boolean) {
        val current = _update.value
        if (current is UpdateState.Checking || current is UpdateState.Downloading) return
        _update.value = UpdateState.Checking
        viewModelScope.launch {
            _update.value = try {
                val v = c.appUpdater.check()
                when {
                    v == null -> UpdateState.UpToDate
                    c.appUpdater.isDownloaded(v) -> UpdateState.Ready(v)
                    else -> UpdateState.Available(v)
                }
            } catch (e: Exception) {
                if (manual) UpdateState.Failed(null, "Impossibile controllare gli aggiornamenti") else UpdateState.Idle
            }
        }
    }

    fun downloadUpdate() {
        val v = when (val s = _update.value) {
            is UpdateState.Available -> s.version
            is UpdateState.Failed -> s.version ?: return
            else -> return
        }
        _update.value = UpdateState.Downloading(v, 0f)
        viewModelScope.launch {
            _update.value = try {
                c.appUpdater.download(v) { p -> _update.value = UpdateState.Downloading(v, p) }
                UpdateState.Ready(v)
            } catch (e: Exception) {
                UpdateState.Failed(v, "Download non riuscito: riprova")
            }
        }
    }

    fun canInstallPackages(): Boolean = c.appUpdater.canInstall()
    fun unknownSourcesIntent() = c.appUpdater.unknownSourcesSettingsIntent()
    fun installIntent(v: RemoteVersion) = c.appUpdater.installIntent(v)

    private val _healthStatus = MutableStateFlow<String?>(null)
    val healthStatus: StateFlow<String?> = _healthStatus.asStateFlow()

    fun setDate(d: LocalDate) {
        if (!d.isAfter(LocalDate.now().plusDays(PLAN_AHEAD_DAYS))) _date.value = d
        if (!d.isAfter(LocalDate.now())) syncHealth(silent = true)
    }

    fun prevDay() = setDate(_date.value.minusDays(1))
    fun nextDay() = setDate(_date.value.plusDays(1))
    fun today() = setDate(LocalDate.now())

    private fun say(msg: String) {
        _messages.tryEmit(msg)
    }

    fun acceptDisclaimer() = viewModelScope.launch {
        val p = c.profileRepository.getProfile() ?: return@launch
        c.profileRepository.saveProfile(p.copy(disclaimerAccepted = true))
    }

    // ---- Piano del giorno ----
    fun setDayType(type: DayType) = viewModelScope.launch {
        val current = summary.value?.takeIf { it.date == _date.value }?.plan
        c.planRepository.savePlan(DayPlan(_date.value, type, current?.sport.takeIf { type == DayType.SPORT }))
    }

    fun setSportPlan(sport: PlannedSport) = viewModelScope.launch { saveSportPlan(sport) }

    private suspend fun saveSportPlan(sport: PlannedSport) {
        c.planRepository.savePlan(DayPlan(_date.value, DayType.SPORT, sport))
        c.usageRepository.markUsed(ChoiceGroup.SPORT, sport.type.name)
    }

    /** L'allenamento previsto è stato fatto: diventa un'attività registrata. */
    fun confirmSport(sport: PlannedSport) = viewModelScope.launch {
        val profile = (profileState.value as? ProfileState.Ready)?.profile ?: return@launch
        c.activityRepository.add(
            ActivityEntry(
                id = 0, date = _date.value, type = sport.type, durationMin = sport.durationMin, intensity = sport.intensity,
                kcal = DayPlanner.sportKcal(sport, profile.weightKg),
                source = if (sport.manualKcal != null) ActivitySource.MANUAL else ActivitySource.MET,
            ),
        )
        say("${sport.type.label} registrato")
    }

    // ---- Pasti fuori ----
    /** @param eaten true = già consumato, va dritto nel diario; false = prenota le calorie. */
    fun saveEatingOut(id: Long, kind: EatingOut, slot: MealSlot, macros: MacroTotals, eaten: Boolean) = viewModelScope.launch {
        val meal = PlannedMeal(id, _date.value, slot, kind, kind.label, macros)
        if (eaten) {
            c.planRepository.logMeal(meal)
            if (id != 0L) c.planRepository.deleteMeal(id)
        } else {
            c.planRepository.saveMeal(meal)
        }
        if (id == 0L) c.usageRepository.markUsed(ChoiceGroup.EATING_OUT, kind.name)
        say(if (eaten) "${kind.label} registrato nel diario" else "${kind.label}: ${macros.kcal.toInt()} kcal messe da parte")
    }

    fun confirmEatingOut(meal: PlannedMeal) = viewModelScope.launch {
        c.planRepository.confirmMeal(meal.id)
        say("${meal.name} registrato nel diario")
    }

    fun deleteEatingOut(meal: PlannedMeal) = viewModelScope.launch { c.planRepository.deleteMeal(meal.id) }

    // ---- Menù consigliato ----
    fun changeMenuMeal(slot: MealSlot) {
        val key = _date.value to slot
        menuShifts.value = menuShifts.value + (key to (menuShifts.value[key] ?: 0) + 1)
    }

    fun addMenuMeal(meal: MenuMeal) = viewModelScope.launch {
        c.diaryRepository.addItems(_date.value, meal.slot, meal.items)
        if (meal.mine) c.usageRepository.markUsed(ChoiceGroup.RECIPE, meal.key.removePrefix("mine:"))
        say("${meal.name} aggiunto a ${meal.slot.label}")
    }

    // ---- Acqua & peso ----
    fun addWater(ml: Int) = viewModelScope.launch {
        if (ml !in 10..3000) {
            say("Quantità non valida")
            return@launch
        }
        c.bodyRepository.addWater(_date.value, ml)
        c.usageRepository.markUsed(ChoiceGroup.WATER, ml.toString())
    }
    fun removeWater() = viewModelScope.launch { c.bodyRepository.removeLastWater(_date.value) }

    fun addWeight(kg: Double) = viewModelScope.launch {
        if (kg in 25.0..350.0) {
            c.bodyRepository.addWeight(minOf(_date.value, LocalDate.now()), kg)
            say("Peso registrato: %.1f kg".format(kg))
        } else {
            say("Valore di peso non valido")
        }
    }

    // ---- Diario ----
    fun deleteEntry(id: Long) = viewModelScope.launch { c.diaryRepository.deleteEntry(id) }
    fun updateKcal(id: Long, kcal: Double) = viewModelScope.launch {
        if (kcal > 0) c.diaryRepository.updateKcal(id, kcal)
    }

    fun updateGrams(id: Long, grams: Double) = viewModelScope.launch {
        if (grams > 0) c.diaryRepository.updateGrams(id, grams)
    }

    fun copyPreviousDay(slot: MealSlot?) = viewModelScope.launch {
        val n = c.diaryRepository.copyFromPreviousDay(_date.value, slot)
        say(if (n == 0) "Nessun pasto da copiare" else "Copiati $n alimenti dal giorno precedente")
    }

    fun saveSlotAsRecipe(slot: MealSlot, name: String) = viewModelScope.launch {
        val ok = c.diaryRepository.saveSlotAsRecipe(_date.value, slot, name.ifBlank { slot.label })
        say(if (ok) "Pasto salvato: inseriscilo con un tap dalla ricerca" else "Il pasto è vuoto")
    }

    fun addRecipe(slot: MealSlot, recipe: Recipe) = viewModelScope.launch {
        c.diaryRepository.addRecipe(_date.value, slot, recipe.id)
        say("${recipe.name} aggiunto a ${slot.label}")
    }

    fun addSuggestion(s: GapSuggestion) = viewModelScope.launch {
        val slot = slotForNow()
        s.items.forEach { (food, grams) -> c.diaryRepository.addFood(_date.value, slot, food, grams) }
        say("Suggerimento aggiunto a ${slot.label}")
    }

    private fun slotForNow(): MealSlot {
        if (_date.value != LocalDate.now()) return MealSlot.EXTRA
        val h = LocalTime.now().hour
        return when {
            h < 10 -> MealSlot.BREAKFAST
            h < 12 -> MealSlot.MORNING_SNACK
            h < 15 -> MealSlot.LUNCH
            h < 19 -> MealSlot.AFTERNOON_SNACK
            h < 22 -> MealSlot.DINNER
            else -> MealSlot.EXTRA
        }
    }

    // ---- Sport ----
    fun addActivity(type: SportType, intensity: Intensity, durationMin: Int, manualKcal: Double?) = viewModelScope.launch {
        val profile = (profileState.value as? ProfileState.Ready)?.profile ?: return@launch
        if (durationMin <= 0 && manualKcal == null) {
            say("Inserisci la durata o le kcal")
            return@launch
        }
        if (_date.value.isAfter(LocalDate.now())) {
            // Un allenamento futuro non è ancora fatto: entra nel piano del giorno.
            saveSportPlan(PlannedSport(type, intensity, durationMin, manualKcal))
            say("${type.label} messo nel piano")
            return@launch
        }
        val kcal = manualKcal ?: ActivityCalculator.netKcal(type, intensity, durationMin, profile.weightKg)
        c.activityRepository.add(
            ActivityEntry(
                id = 0, date = _date.value, type = type, durationMin = durationMin.coerceAtLeast(0),
                intensity = intensity, kcal = kcal,
                source = if (manualKcal != null) ActivitySource.MANUAL else ActivitySource.MET,
            ),
        )
        c.usageRepository.markUsed(ChoiceGroup.SPORT, type.name)
        say("${type.label}: +${kcal.toInt()} kcal al target di oggi")
    }

    fun deleteActivity(id: Long) = viewModelScope.launch { c.activityRepository.delete(id) }

    // ---- Health Connect ----
    fun healthAvailability(): HealthAvailability = c.healthConnect.availability()
    val healthPermissions: Set<String> get() = c.healthConnect.permissions
    fun healthPermissionContract() = c.healthConnect.permissionContract()
    fun healthInstallIntent() = c.healthConnect.installIntent()

    fun onHealthPermissionsResult(granted: Set<String>) = viewModelScope.launch {
        val ok = granted.containsAll(c.healthConnect.permissions)
        val profile = c.profileRepository.getProfile() ?: return@launch
        c.profileRepository.saveProfile(profile.copy(healthConnectEnabled = ok))
        if (ok) syncHealth(silent = false) else say("Permessi Health Connect non concessi")
    }

    fun disableHealth() = viewModelScope.launch {
        val profile = c.profileRepository.getProfile() ?: return@launch
        c.profileRepository.saveProfile(profile.copy(healthConnectEnabled = false))
    }

    fun syncHealth(silent: Boolean) = viewModelScope.launch {
        if (_date.value.isAfter(LocalDate.now())) return@launch
        val profile = c.profileRepository.getProfile() ?: return@launch
        if (!profile.healthConnectEnabled) return@launch
        val day = c.healthConnect.readDay(_date.value)
        if (day != null) {
            c.healthRepository.save(day)
            _healthStatus.value = "Sincronizzato alle ${LocalTime.now().withSecond(0).withNano(0)}"
            if (!silent) say("Health Connect: ${day.steps} passi")
        } else {
            _healthStatus.value = "Health Connect non disponibile o permessi mancanti"
            if (!silent) say("Impossibile leggere Health Connect")
        }
    }

    companion object {
        /** Fin dove si può pianificare in anticipo. */
        const val PLAN_AHEAD_DAYS = 14L
    }
}
