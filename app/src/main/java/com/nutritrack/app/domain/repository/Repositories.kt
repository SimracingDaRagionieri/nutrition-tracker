package com.nutritrack.app.domain.repository

import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.AppSettings
import com.nutritrack.app.domain.model.FoodItem
import com.nutritrack.app.domain.model.HealthDaily
import com.nutritrack.app.domain.model.MealEntry
import com.nutritrack.app.domain.model.MealReminder
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.Recipe
import com.nutritrack.app.domain.model.UserProfile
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
    suspend fun seedIfEmpty()
}

interface DiaryRepository {
    fun observeDay(date: LocalDate): Flow<List<MealEntry>>
    suspend fun entriesBetween(from: LocalDate, to: LocalDate): List<MealEntry>
    suspend fun addFood(date: LocalDate, slot: MealSlot, food: FoodItem, grams: Double)
    suspend fun updateGrams(entryId: Long, grams: Double)
    suspend fun deleteEntry(entryId: Long)
    suspend fun hasEntries(date: LocalDate, slot: MealSlot): Boolean
    /** Copia i pasti dall'ultimo giorno registrato prima di [date]. Restituisce il numero di voci copiate. */
    suspend fun copyFromPreviousDay(date: LocalDate, slot: MealSlot?): Int
    fun observeRecipes(): Flow<List<Recipe>>
    suspend fun saveSlotAsRecipe(date: LocalDate, slot: MealSlot, name: String): Boolean
    suspend fun addRecipe(date: LocalDate, slot: MealSlot, recipeId: Long)
    suspend fun deleteRecipe(recipeId: Long)
}

interface ActivityRepository {
    fun observeDay(date: LocalDate): Flow<List<ActivityEntry>>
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
