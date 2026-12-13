package com.nutritrack.app.data.repository

import com.nutritrack.app.data.local.AppDatabase
import com.nutritrack.app.data.local.SeedData
import com.nutritrack.app.data.local.entity.ActivityEntity
import com.nutritrack.app.data.local.entity.HealthDailyEntity
import com.nutritrack.app.data.local.entity.MealEntryEntity
import com.nutritrack.app.data.local.entity.MealReminderEntity
import com.nutritrack.app.data.local.entity.RecipeEntity
import com.nutritrack.app.data.local.entity.RecipeItemEntity
import com.nutritrack.app.data.local.entity.WaterEntity
import com.nutritrack.app.data.local.entity.WeightEntity
import com.nutritrack.app.data.remote.OpenFoodFactsApi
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
import com.nutritrack.app.domain.repository.ActivityRepository
import com.nutritrack.app.domain.repository.BodyRepository
import com.nutritrack.app.domain.repository.DiaryRepository
import com.nutritrack.app.domain.repository.FoodRepository
import com.nutritrack.app.domain.repository.HealthRepository
import com.nutritrack.app.domain.repository.ProfileRepository
import com.nutritrack.app.domain.repository.RemoteResult
import com.nutritrack.app.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import java.time.LocalDate

class ProfileRepositoryImpl(private val db: AppDatabase) : ProfileRepository {
    override fun observeProfile(): Flow<UserProfile?> = db.profileDao().observe().map { it?.toDomain() }
    override suspend fun getProfile(): UserProfile? = db.profileDao().get()?.toDomain()
    override suspend fun saveProfile(profile: UserProfile) = db.profileDao().upsert(profile.toEntity())
}

class FoodRepositoryImpl(
    private val db: AppDatabase,
    private val api: OpenFoodFactsApi,
) : FoodRepository {
    private val dao get() = db.foodDao()

    override suspend fun searchLocal(query: String): List<FoodItem> =
        dao.search(query.trim()).map { it.toDomain() }

    override suspend fun searchRemote(query: String): RemoteResult<List<FoodItem>> = withContext(Dispatchers.IO) {
        try {
            val res = api.search(query.trim())
            val items = res.products.mapNotNull { it.toFoodItem() }.distinctBy { it.barcode ?: it.name }
            if (items.isEmpty()) RemoteResult.NotFound else RemoteResult.Success(items)
        } catch (e: IOException) {
            RemoteResult.Error("Connessione assente o lenta")
        } catch (e: HttpException) {
            RemoteResult.Error("Errore Open Food Facts (${e.code()})")
        } catch (e: Exception) {
            RemoteResult.Error(e.message ?: "Errore sconosciuto")
        }
    }

    override suspend fun findByBarcode(barcode: String): RemoteResult<FoodItem> = withContext(Dispatchers.IO) {
        dao.byBarcode(barcode)?.let { return@withContext RemoteResult.Success(it.toDomain()) }
        try {
            val res = api.product(barcode)
            val item = res.product?.toFoodItem(barcode)
            if (res.status != 1 || item == null) {
                RemoteResult.NotFound
            } else {
                val id = dao.insert(item.toEntity())
                RemoteResult.Success(item.copy(id = id))
            }
        } catch (e: HttpException) {
            if (e.code() == 404) RemoteResult.NotFound else RemoteResult.Error("Errore Open Food Facts (${e.code()})")
        } catch (e: IOException) {
            RemoteResult.Error("Connessione assente: puoi creare l'alimento manualmente")
        } catch (e: Exception) {
            RemoteResult.Error(e.message ?: "Errore sconosciuto")
        }
    }

    override suspend fun ensureSaved(food: FoodItem): FoodItem {
        if (food.id != 0L) return food
        food.barcode?.let { bc -> dao.byBarcode(bc)?.let { return it.toDomain() } }
        val id = dao.insert(food.toEntity())
        return food.copy(id = id)
    }

    override suspend fun saveCustomFood(food: FoodItem): Long =
        dao.insert(food.copy(isCustom = true).toEntity().copy(lastUsedAt = System.currentTimeMillis()))
    override suspend fun getFood(id: Long): FoodItem? = dao.byId(id)?.toDomain()
    override suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)
    override suspend fun deleteFood(id: Long) = dao.delete(id)
    override fun observeRecent(): Flow<List<FoodItem>> = dao.observeRecent().map { l -> l.map { it.toDomain() } }
    override fun observeCustom(): Flow<List<FoodItem>> = dao.observeCustom().map { l -> l.map { it.toDomain() } }
    override suspend fun suggestionCandidates(): List<FoodItem> = dao.candidatesForSuggestions().map { it.toDomain() }

    override suspend fun seedIfEmpty() {
        if (dao.count() == 0) dao.insertAll(SeedData.foods)
    }
}

class DiaryRepositoryImpl(private val db: AppDatabase) : DiaryRepository {
    private val meals get() = db.mealDao()
    private val recipes get() = db.recipeDao()

    override fun observeDay(date: LocalDate): Flow<List<MealEntry>> =
        meals.observeDay(date.toEpochDay()).map { l -> l.map { it.toDomain() } }

    override suspend fun addFood(date: LocalDate, slot: MealSlot, food: FoodItem, grams: Double) {
        val m = food.macrosFor(grams)
        meals.insert(
            MealEntryEntity(
                epochDay = date.toEpochDay(), slot = slot, foodId = food.id.takeIf { it != 0L },
                name = food.displayName, grams = grams,
                kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat, fiber = m.fiber,
            ),
        )
        if (food.id != 0L) db.foodDao().markUsed(food.id, System.currentTimeMillis())
    }

    override suspend fun updateGrams(entryId: Long, grams: Double) {
        val e = meals.byId(entryId) ?: return
        if (e.grams <= 0.0) return
        val f = grams / e.grams
        meals.updatePortion(entryId, grams, e.kcal * f, e.protein * f, e.carbs * f, e.fat * f, e.fiber * f)
    }

    override suspend fun deleteEntry(entryId: Long) = meals.delete(entryId)

    override suspend fun hasEntries(date: LocalDate, slot: MealSlot): Boolean =
        meals.countSlot(date.toEpochDay(), slot) > 0

    override suspend fun copyFromPreviousDay(date: LocalDate, slot: MealSlot?): Int {
        val day = date.toEpochDay()
        val source = meals.lastLoggedDayBefore(day) ?: return 0
        val entries = if (slot == null) meals.getDay(source) else meals.getSlot(source, slot)
        val now = System.currentTimeMillis()
        meals.insertAll(entries.mapIndexed { i, e -> e.copy(id = 0, epochDay = day, createdAt = now + i) })
        return entries.size
    }

    override fun observeRecipes(): Flow<List<Recipe>> =
        combine(recipes.observeRecipes(), recipes.observeAllItems()) { rs, items ->
            val byRecipe = items.groupBy { it.recipeId }
            rs.map { it.toDomain(byRecipe[it.id].orEmpty()) }
        }

    override suspend fun saveSlotAsRecipe(date: LocalDate, slot: MealSlot, name: String): Boolean {
        val entries = meals.getSlot(date.toEpochDay(), slot)
        if (entries.isEmpty()) return false
        recipes.insertWithItems(
            RecipeEntity(name = name.trim(), defaultSlot = slot.name),
            entries.map {
                RecipeItemEntity(
                    recipeId = 0, foodId = it.foodId, name = it.name, grams = it.grams,
                    kcal = it.kcal, protein = it.protein, carbs = it.carbs, fat = it.fat, fiber = it.fiber,
                )
            },
        )
        return true
    }

    override suspend fun addRecipe(date: LocalDate, slot: MealSlot, recipeId: Long) {
        val items = recipes.items(recipeId)
        val now = System.currentTimeMillis()
        meals.insertAll(
            items.mapIndexed { i, it ->
                MealEntryEntity(
                    epochDay = date.toEpochDay(), slot = slot, foodId = it.foodId, name = it.name, grams = it.grams,
                    kcal = it.kcal, protein = it.protein, carbs = it.carbs, fat = it.fat, fiber = it.fiber,
                    createdAt = now + i,
                )
            },
        )
    }

    override suspend fun deleteRecipe(recipeId: Long) = recipes.delete(recipeId)
}

class ActivityRepositoryImpl(private val db: AppDatabase) : ActivityRepository {
    override fun observeDay(date: LocalDate): Flow<List<ActivityEntry>> =
        db.activityDao().observeDay(date.toEpochDay()).map { l -> l.map { it.toDomain() } }

    override suspend fun add(entry: ActivityEntry) {
        db.activityDao().insert(
            ActivityEntity(
                epochDay = entry.date.toEpochDay(), type = entry.type, durationMin = entry.durationMin,
                intensity = entry.intensity, kcal = entry.kcal, source = entry.source,
            ),
        )
    }

    override suspend fun delete(id: Long) = db.activityDao().delete(id)
}

class BodyRepositoryImpl(private val db: AppDatabase) : BodyRepository {
    override fun observeWeights(): Flow<List<WeightEntry>> =
        db.weightDao().observeAll().map { l -> l.map { it.toDomain() } }

    override suspend fun addWeight(date: LocalDate, kg: Double) {
        db.weightDao().upsert(WeightEntity(date.toEpochDay(), kg))
        // Il peso più recente aggiorna il profilo (e quindi i target calcolati).
        val latest = db.weightDao().latest()
        if (latest != null) db.profileDao().updateWeight(latest.weightKg)
    }

    override suspend fun deleteWeight(date: LocalDate) {
        db.weightDao().delete(date.toEpochDay())
        db.weightDao().latest()?.let { db.profileDao().updateWeight(it.weightKg) }
    }

    override fun observeWater(date: LocalDate): Flow<Int> = db.waterDao().observeTotal(date.toEpochDay())
    override suspend fun waterTotal(date: LocalDate): Int = db.waterDao().total(date.toEpochDay())
    override suspend fun addWater(date: LocalDate, ml: Int) = db.waterDao().insert(WaterEntity(epochDay = date.toEpochDay(), ml = ml))
    override suspend fun removeLastWater(date: LocalDate) = db.waterDao().removeLast(date.toEpochDay())
}

class HealthRepositoryImpl(private val db: AppDatabase) : HealthRepository {
    override fun observeDay(date: LocalDate): Flow<HealthDaily?> =
        db.healthDao().observeDay(date.toEpochDay()).map { it?.toDomain() }

    override suspend fun save(daily: HealthDaily) = db.healthDao().upsert(
        HealthDailyEntity(daily.date.toEpochDay(), daily.steps, daily.activeKcal, System.currentTimeMillis()),
    )
}

class SettingsRepositoryImpl(private val db: AppDatabase) : SettingsRepository {
    private val dao get() = db.settingsDao()

    override fun observeReminders(): Flow<List<MealReminder>> =
        dao.observeReminders().map { l -> l.map { it.toDomain() }.sortedBy { it.slot.ordinal } }

    override suspend fun reminders(): List<MealReminder> = dao.reminders().map { it.toDomain() }.sortedBy { it.slot.ordinal }
    override suspend fun reminder(slot: MealSlot): MealReminder? = dao.reminder(slot)?.toDomain()
    override suspend fun saveReminder(reminder: MealReminder) = dao.upsertReminder(reminder.toEntity())
    override fun observeSettings(): Flow<AppSettings> = dao.observeSettings().map { it?.toDomain() ?: AppSettings() }
    override suspend fun settings(): AppSettings = dao.settings()?.toDomain() ?: AppSettings()
    override suspend fun saveSettings(settings: AppSettings) = dao.upsertSettings(settings.toEntity())

    override suspend fun ensureDefaults() {
        val existing = dao.reminders().map { it.slot }.toSet()
        val missing = MealSlot.entries.filter { it !in existing }.map {
            // "Extra" disattivato di default; gli spuntini attivi solo quello del pomeriggio.
            val enabled = it != MealSlot.EXTRA && it != MealSlot.MORNING_SNACK
            MealReminderEntity(it, it.defaultHour, it.defaultMinute, enabled)
        }
        if (missing.isNotEmpty()) dao.upsertReminders(missing)
        if (dao.settings() == null) dao.upsertSettings(AppSettings().toEntity())
    }
}
