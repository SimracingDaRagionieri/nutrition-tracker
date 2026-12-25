package com.nutritrack.app.domain.repository

import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.AppSettings
import com.nutritrack.app.domain.model.ChoiceGroup
import com.nutritrack.app.domain.model.ChoiceUsage
import com.nutritrack.app.domain.model.DayPlan
import com.nutritrack.app.domain.model.FoodItem
import com.nutritrack.app.domain.model.HealthDaily
import com.nutritrack.app.domain.model.Holiday
import com.nutritrack.app.domain.model.MealEntry
import com.nutritrack.app.domain.model.MealReminder
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.MenuPick
import com.nutritrack.app.domain.model.PlannedMeal
import com.nutritrack.app.domain.model.Recipe
import com.nutritrack.app.domain.model.RecipeItem
import com.nutritrack.app.domain.model.ShoppingItem
import com.nutritrack.app.domain.model.UserProfile
import com.nutritrack.app.domain.model.WeekDay
import com.nutritrack.app.domain.model.WeightEntry
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface ProfileRepository {
    fun observeProfile(): Flow<UserProfile?>
    suspend fun getProfile(): UserProfile?
    suspend fun saveProfile(profile: UserProfile)
}

sealed interface RemoteResult<out T> {
    data class Success<T>(val data: T) : RemoteResult<T>
    data object NotFound : RemoteResult<Nothing>
    data class Error(val message: String) : RemoteResult<Nothing>
}

interface FoodRepository {
    suspend fun searchLocal(query: String): List<FoodItem>
    suspend fun searchRemote(query: String): RemoteResult<List<FoodItem>>
    /** Cerca prima nel DB locale, poi su Open Food Facts (e salva il risultato in locale). */
    suspend fun findByBarcode(barcode: String): RemoteResult<FoodItem>
    /** Salva in locale un alimento proveniente da ricerca remota (id = 0) e restituisce l'id. */
    suspend fun ensureSaved(food: FoodItem): FoodItem
    suspend fun saveCustomFood(food: FoodItem): Long
    suspend fun getFood(id: Long): FoodItem?
    suspend fun setFavorite(id: Long, favorite: Boolean)
    suspend fun deleteFood(id: Long)
    fun observeRecent(): Flow<List<FoodItem>>
    fun observeCustom(): Flow<List<FoodItem>>
    suspend fun suggestionCandidates(): List<FoodItem>
    /** Aggiunge gli alimenti di base mancanti (primo avvio o nuovi arrivi con un aggiornamento). */
    suspend fun seedMissing()
    /** Alimenti di base e personali, per comporre le ricette consigliate. */
    fun observeAll(): Flow<List<FoodItem>>
}

interface DiaryRepository {
    fun observeDay(date: LocalDate): Flow<List<MealEntry>>
    fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<MealEntry>>
    suspend fun entriesBetween(from: LocalDate, to: LocalDate): List<MealEntry>
    suspend fun addFood(date: LocalDate, slot: MealSlot, food: FoodItem, grams: Double)
    /** Aggiunge in un colpo tutti gli ingredienti di una ricetta. */
    suspend fun addItems(date: LocalDate, slot: MealSlot, items: List<RecipeItem>)
    suspend fun updateGrams(entryId: Long, grams: Double)
    /** Corregge le kcal di una stima (pasto fuori), scalando i macro in proporzione. */
    suspend fun updateKcal(entryId: Long, kcal: Double)
    suspend fun deleteEntry(entryId: Long)
    suspend fun hasEntries(date: LocalDate, slot: MealSlot): Boolean
    /** Copia i pasti dall'ultimo giorno registrato prima di [date]. Restituisce il numero di voci copiate. */
    suspend fun copyFromPreviousDay(date: LocalDate, slot: MealSlot?): Int
    fun observeRecipes(): Flow<List<Recipe>>
    suspend fun saveSlotAsRecipe(date: LocalDate, slot: MealSlot, name: String): Boolean
    suspend fun saveRecipe(name: String, slot: MealSlot, items: List<RecipeItem>)
    suspend fun addRecipe(date: LocalDate, slot: MealSlot, recipeId: Long)
    suspend fun deleteRecipe(recipeId: Long)
}

interface PlanRepository {
    fun observePlan(date: LocalDate): Flow<DayPlan?>
    suspend fun plansBetween(from: LocalDate, to: LocalDate): List<DayPlan>
    suspend fun savePlan(plan: DayPlan)
    fun observeMeals(date: LocalDate): Flow<List<PlannedMeal>>
    suspend fun mealsFor(date: LocalDate): List<PlannedMeal>
    /** Salva (id = 0) o aggiorna un pasto fuori prenotato. */
    suspend fun saveMeal(meal: PlannedMeal)
    suspend fun deleteMeal(meal: PlannedMeal)
    /** Sposta la prenotazione nel diario: da "riservato" diventa "mangiato". */
    suspend fun confirmMeal(meal: PlannedMeal)
    /** Registra direttamente nel diario un pasto fuori già consumato. */
    suspend fun logMeal(meal: PlannedMeal)

    // Settimana tipo: vale da oggi in avanti per i giorni non toccati a mano.
    fun observeWeek(): Flow<List<WeekDay>>
    suspend fun saveWeekDay(day: WeekDay)
    /** Fissa il giorno di oggi com'è nella settimana tipo, così resta nello storico. */
    suspend fun materializeToday()
    /** true se l'utente ha già deciso come sarà quel giorno. */
    suspend fun isDecided(date: LocalDate): Boolean

    fun observeHolidays(): Flow<List<Holiday>>
    suspend fun saveHoliday(holiday: Holiday)
    suspend fun deleteHoliday(id: Long)

    fun observePicks(date: LocalDate): Flow<List<MenuPick>>
    suspend fun savePicks(picks: List<MenuPick>)
}

interface ShoppingRepository {
    fun observe(): Flow<List<ShoppingItem>>
    /** Sostituisce le voci generate dalle ricette; quelle scritte a mano restano. */
    suspend fun replaceGenerated(quantities: Map<String, Double>)
    suspend fun addCustom(name: String)
    suspend fun setChecked(id: Long, checked: Boolean)
    suspend fun deleteChecked()
}

interface UsageRepository {
    fun observe(): Flow<List<ChoiceUsage>>
    suspend fun markUsed(group: ChoiceGroup, key: String)
}

interface ActivityRepository {
    fun observeDay(date: LocalDate): Flow<List<ActivityEntry>>
    fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<ActivityEntry>>
    suspend fun between(from: LocalDate, to: LocalDate): List<ActivityEntry>
    suspend fun add(entry: ActivityEntry)
    suspend fun delete(id: Long)
}

interface BodyRepository {
    fun observeWeights(): Flow<List<WeightEntry>>
    suspend fun allWeights(): List<WeightEntry>
    suspend fun waterByDay(from: LocalDate, to: LocalDate): Map<LocalDate, Int>
    suspend fun addWeight(date: LocalDate, kg: Double)
    suspend fun deleteWeight(date: LocalDate)
    fun observeWater(date: LocalDate): Flow<Int>
    suspend fun waterTotal(date: LocalDate): Int
    suspend fun addWater(date: LocalDate, ml: Int)
    suspend fun removeLastWater(date: LocalDate)
}

interface HealthRepository {
    fun observeDay(date: LocalDate): Flow<HealthDaily?>
    suspend fun between(from: LocalDate, to: LocalDate): List<HealthDaily>
    suspend fun save(daily: HealthDaily)
}

interface SettingsRepository {
    fun observeReminders(): Flow<List<MealReminder>>
    suspend fun reminders(): List<MealReminder>
    suspend fun reminder(slot: MealSlot): MealReminder?
    suspend fun saveReminder(reminder: MealReminder)
    fun observeSettings(): Flow<AppSettings>
    suspend fun settings(): AppSettings
    suspend fun saveSettings(settings: AppSettings)
    suspend fun ensureDefaults()
}
