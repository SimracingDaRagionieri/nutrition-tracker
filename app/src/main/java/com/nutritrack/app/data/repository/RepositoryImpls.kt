package com.nutritrack.app.data.repository

import androidx.room.withTransaction
import com.nutritrack.app.data.local.AppDatabase
import com.nutritrack.app.data.local.SeedData
import com.nutritrack.app.data.local.entity.ActivityEntity
import com.nutritrack.app.data.local.entity.HealthDailyEntity
import com.nutritrack.app.data.local.entity.MealEntryEntity
import com.nutritrack.app.data.local.entity.MealReminderEntity
import com.nutritrack.app.data.local.entity.HolidayEntity
import com.nutritrack.app.data.local.entity.MenuPickEntity
import com.nutritrack.app.data.local.entity.RecipeEntity
import com.nutritrack.app.data.local.entity.RecipeItemEntity
import com.nutritrack.app.data.local.entity.ShoppingItemEntity
import com.nutritrack.app.data.local.entity.WaterEntity
import com.nutritrack.app.data.local.entity.WeightEntity
import com.nutritrack.app.data.remote.OpenFoodFactsApi
import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.AppSettings
import com.nutritrack.app.domain.model.ChoiceGroup
import com.nutritrack.app.domain.model.ChoiceUsage
import com.nutritrack.app.domain.model.DayPlan
import com.nutritrack.app.domain.model.DayType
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
import com.nutritrack.app.domain.repository.ActivityRepository
import com.nutritrack.app.domain.repository.BodyRepository
import com.nutritrack.app.domain.repository.DiaryRepository
import com.nutritrack.app.domain.repository.FoodRepository
import com.nutritrack.app.domain.repository.HealthRepository
import com.nutritrack.app.domain.repository.PlanRepository
import com.nutritrack.app.domain.repository.ProfileRepository
import com.nutritrack.app.domain.repository.RemoteResult
import com.nutritrack.app.domain.repository.SettingsRepository
import com.nutritrack.app.domain.repository.ShoppingRepository
import com.nutritrack.app.domain.repository.UsageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import java.time.DayOfWeek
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

    /**
     * Ricerca online robusta: prima Search-a-licious, poi la ricerca classica come riserva,
     * con retry e backoff su 429/5xx ed errori di rete.
     */
    override suspend fun searchRemote(query: String): RemoteResult<List<FoodItem>> = withContext(Dispatchers.IO) {
        val q = query.trim()
        val fromNew = runCatching {
            withRetry(attempts = 2) { api.searchNew(q = q).hits.map { it.toProduct() } }
        }.getOrNull().orEmpty().mapNotNull { it.toFoodItem() }
        if (fromNew.isNotEmpty()) return@withContext RemoteResult.Success(fromNew.distinctBy { it.barcode ?: it.name })
        try {
            val res = withRetry(attempts = 3) { api.search(q) }
            val items = res.products.mapNotNull { it.toFoodItem() }.distinctBy { it.barcode ?: it.name }
            if (items.isEmpty()) RemoteResult.NotFound else RemoteResult.Success(items)
        } catch (e: IOException) {
            RemoteResult.Error("Connessione assente o lenta")
        } catch (e: HttpException) {
            RemoteResult.Error(httpMessage(e.code()))
        } catch (e: Exception) {
            RemoteResult.Error(e.message ?: "Errore sconosciuto")
        }
    }

    override suspend fun findByBarcode(barcode: String): RemoteResult<FoodItem> = withContext(Dispatchers.IO) {
        dao.byBarcode(barcode)?.let { return@withContext RemoteResult.Success(it.toDomain()) }
        try {
            val res = withRetry(attempts = 3) { api.product(barcode) }
            val item = res.product?.toFoodItem(barcode)
            if (res.status != 1 || item == null) {
                RemoteResult.NotFound
            } else {
                val id = dao.insert(item.toEntity())
                RemoteResult.Success(item.copy(id = id))
            }
        } catch (e: HttpException) {
            if (e.code() == 404) RemoteResult.NotFound
            else RemoteResult.Error(httpMessage(e.code()) + " Puoi creare l'alimento manualmente.")
        } catch (e: IOException) {
            RemoteResult.Error("Connessione assente: puoi creare l'alimento manualmente")
        } catch (e: Exception) {
            RemoteResult.Error(e.message ?: "Errore sconosciuto")
        }
    }

    private fun httpMessage(code: Int): String = when {
        code == 429 -> "Troppe ricerche ravvicinate su Open Food Facts: riprova tra un minuto."
        code >= 500 -> "Open Food Facts è sovraccarico in questo momento. Riprova tra qualche minuto, oppure scansiona il codice a barre."
        else -> "Errore Open Food Facts ($code)"
    }

    /** Ripete la chiamata su errori di rete, 429 e 5xx con backoff 0,7 s → 1,4 s. */
    private suspend fun <T> withRetry(attempts: Int, block: suspend () -> T): T {
        var delayMs = 700L
        repeat(attempts - 1) {
            try {
                return block()
            } catch (e: HttpException) {
                if (e.code() != 429 && e.code() < 500) throw e
            } catch (_: IOException) {
            }
            kotlinx.coroutines.delay(delayMs)
            delayMs *= 2
        }
        return block()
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
    override fun observeRecent(): Flow<List<FoodItem>> = dao.observeFrequent().map { l -> l.map { it.toDomain() } }
    override fun observeCustom(): Flow<List<FoodItem>> = dao.observeCustom().map { l -> l.map { it.toDomain() } }
    override suspend fun suggestionCandidates(): List<FoodItem> = dao.candidatesForSuggestions().map { it.toDomain() }

    override fun observeAll(): Flow<List<FoodItem>> = dao.observeAll().map { l -> l.map { it.toDomain() } }

    override suspend fun seedMissing() {
        val present = dao.baseNames().toSet()
        val missing = SeedData.foods.filter { it.name !in present }
        if (missing.isNotEmpty()) dao.insertAll(missing)
    }
}

class DiaryRepositoryImpl(private val db: AppDatabase) : DiaryRepository {
    private val meals get() = db.mealDao()
    private val recipes get() = db.recipeDao()

    override fun observeDay(date: LocalDate): Flow<List<MealEntry>> =
        meals.observeDay(date.toEpochDay()).map { l -> l.map { it.toDomain() } }

    override fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<MealEntry>> =
        meals.observeBetween(from.toEpochDay(), to.toEpochDay()).map { l -> l.map { it.toDomain() } }

    override suspend fun entriesBetween(from: LocalDate, to: LocalDate): List<MealEntry> =
        meals.between(from.toEpochDay(), to.toEpochDay()).map { it.toDomain() }

    override suspend fun addFood(date: LocalDate, slot: MealSlot, food: FoodItem, grams: Double) {
        val m = food.macrosFor(grams)
        meals.insert(
            MealEntryEntity(
                epochDay = date.toEpochDay(), slot = slot, foodId = food.id.takeIf { it != 0L },
                name = food.displayName, grams = grams,
                kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat, fiber = m.fiber,
                sugars = m.sugars, salt = m.salt,
            ),
        )
        if (food.id != 0L) db.foodDao().markUsed(food.id, System.currentTimeMillis())
    }

    override suspend fun addItems(date: LocalDate, slot: MealSlot, items: List<RecipeItem>) {
        val now = System.currentTimeMillis()
        meals.insertAll(
            items.mapIndexed { i, it ->
                val m = it.macros
                MealEntryEntity(
                    epochDay = date.toEpochDay(), slot = slot, foodId = it.foodId, name = it.name, grams = it.grams,
                    kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat, fiber = m.fiber,
                    createdAt = now + i, sugars = m.sugars, salt = m.salt,
                )
            },
        )
    }

    override suspend fun updateKcal(entryId: Long, kcal: Double) {
        val e = meals.byId(entryId) ?: return
        if (e.kcal <= 0.0) return
        val f = kcal / e.kcal
        meals.updatePortion(entryId, e.grams, kcal, e.protein * f, e.carbs * f, e.fat * f, e.fiber * f, e.sugars * f, e.salt * f)
    }

    override suspend fun updateGrams(entryId: Long, grams: Double) {
        val e = meals.byId(entryId) ?: return
        if (e.grams <= 0.0) return
        val f = grams / e.grams
        meals.updatePortion(entryId, grams, e.kcal * f, e.protein * f, e.carbs * f, e.fat * f, e.fiber * f, e.sugars * f, e.salt * f)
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
                    sugars = it.sugars, salt = it.salt,
                )
            },
        )
        return true
    }

    override suspend fun saveRecipe(name: String, slot: MealSlot, items: List<RecipeItem>) {
        recipes.insertWithItems(
            RecipeEntity(name = name.trim(), defaultSlot = slot.name),
            items.map {
                val m = it.macros
                RecipeItemEntity(
                    recipeId = 0, foodId = it.foodId, name = it.name, grams = it.grams,
                    kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat, fiber = m.fiber, sugars = m.sugars, salt = m.salt,
                )
            },
        )
    }

    override suspend fun addRecipe(date: LocalDate, slot: MealSlot, recipeId: Long) {
        val items = recipes.items(recipeId)
        val now = System.currentTimeMillis()
        meals.insertAll(
            items.mapIndexed { i, it ->
                MealEntryEntity(
                    epochDay = date.toEpochDay(), slot = slot, foodId = it.foodId, name = it.name, grams = it.grams,
                    kcal = it.kcal, protein = it.protein, carbs = it.carbs, fat = it.fat, fiber = it.fiber,
                    createdAt = now + i, sugars = it.sugars, salt = it.salt,
                )
            },
        )
    }

    override suspend fun deleteRecipe(recipeId: Long) = recipes.delete(recipeId)
}

class PlanRepositoryImpl(private val db: AppDatabase, private val today: () -> LocalDate = LocalDate::now) : PlanRepository {
    private val dao get() = db.planDao()

    // ---- Lettura: il giorno salvato vince, altrimenti (da oggi in poi) vale la settimana tipo ----
    override fun observePlan(date: LocalDate): Flow<DayPlan?> =
        combine(dao.observePlan(date.toEpochDay()), dao.observeMeals(date.toEpochDay()), observeWeek()) { row, meals, week ->
            row?.toDomain() ?: if (meals.isEmpty()) template(week, date)?.toPlan(date) else null
        }

    override fun observeMeals(date: LocalDate): Flow<List<PlannedMeal>> =
        combine(dao.observePlan(date.toEpochDay()), dao.observeMeals(date.toEpochDay()), observeWeek()) { row, meals, week ->
            if (row != null || meals.isNotEmpty()) meals.map { it.toDomain() } else template(week, date)?.toMeals(date).orEmpty()
        }

    override suspend fun plansBetween(from: LocalDate, to: LocalDate): List<DayPlan> {
        val rows = dao.plansBetween(from.toEpochDay(), to.toEpochDay()).associate { it.epochDay to it.toDomain() }
        val week = observeWeek().first()
        return generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }
            .mapNotNull { rows[it.toEpochDay()] ?: template(week, it)?.toPlan(it) }.toList()
    }

    override suspend fun mealsFor(date: LocalDate): List<PlannedMeal> = observeMeals(date).first()

    private fun template(week: List<WeekDay>, date: LocalDate): WeekDay? =
        if (date.isBefore(today())) null else week.firstOrNull { it.day == date.dayOfWeek && !it.isEmpty }

    private fun WeekDay.toPlan(date: LocalDate) = DayPlan(date, type, sport)

    /** Id negativi: pasti ancora solo nel modello, senza una riga propria. */
    private fun WeekDay.toMeals(date: LocalDate) =
        meals.mapIndexed { i, m -> PlannedMeal(-(i + 1L), date, m.slot, m.kind, m.kind.label, m.macros) }

    // ---- Scrittura: prima si crea il giorno reale, poi lo si modifica ----
    private suspend fun createDay(date: LocalDate, auto: Boolean) {
        val t = template(observeWeek().first(), date)
        if (t == null && auto) return
        dao.createDay(
            (t?.toPlan(date) ?: DayPlan(date, DayType.NORMAL)).toEntity().copy(auto = auto),
            t?.toMeals(date).orEmpty().map { it.toEntity().copy(id = 0) },
        )
        if (!auto) dao.plan(date.toEpochDay())?.takeIf { it.auto }?.let { dao.upsertPlan(it.copy(auto = false)) }
    }

    /** Dopo [createDay] un pasto del modello ha una riga vera: ne trova l'id. */
    private suspend fun realId(meal: PlannedMeal): Long =
        if (meal.id >= 0) meal.id else dao.meals(meal.date.toEpochDay()).getOrNull((-meal.id - 1).toInt())?.id ?: 0L

    override suspend fun materializeToday() {
        if (dao.meals(today().toEpochDay()).isEmpty()) createDay(today(), auto = true)
    }

    override suspend fun isDecided(date: LocalDate): Boolean = dao.plan(date.toEpochDay())?.auto == false

    override suspend fun savePlan(plan: DayPlan) = db.withTransaction {
        createDay(plan.date, auto = false)
        dao.upsertPlan(plan.toEntity())
    }

    override suspend fun saveMeal(meal: PlannedMeal) = db.withTransaction {
        createDay(meal.date, auto = false)
        dao.upsertMeal(meal.toEntity().copy(id = realId(meal)))
    }

    override suspend fun deleteMeal(meal: PlannedMeal) = db.withTransaction {
        createDay(meal.date, auto = false)
        dao.deleteMeal(realId(meal))
    }

    override suspend fun confirmMeal(meal: PlannedMeal) = db.withTransaction {
        createDay(meal.date, auto = false)
        val id = realId(meal)
        dao.meal(id)?.let { dao.confirm(id, it.toMealEntry()) }
        Unit
    }

    override suspend fun logMeal(meal: PlannedMeal) = dao.insertEntry(meal.toEntity().toMealEntry())

    // ---- Settimana tipo e ricette fissate ----
    override fun observeWeek(): Flow<List<WeekDay>> = combine(dao.observeWeekDays(), dao.observeWeekMeals()) { days, meals ->
        val byDay = meals.groupBy { it.dayOfWeek }
        DayOfWeek.entries.map { d ->
            val plan = days.firstOrNull { it.dayOfWeek == d.value }?.toPlan()
            WeekDay(d, plan?.type ?: DayType.NORMAL, plan?.sport, byDay[d.value].orEmpty().map { it.toDomain() })
        }
    }

    override suspend fun saveWeekDay(day: WeekDay) {
        val dow = day.day.value
        dao.replaceWeekDay(
            dow, if (day.isEmpty) null else day.toEntity(), day.meals.map { it.toEntity(dow) },
            today().takeIf { it.dayOfWeek == day.day }?.toEpochDay(),
        )
    }

    override fun observeHolidays(): Flow<List<Holiday>> = dao.observeHolidays().map { l ->
        l.map { Holiday(it.id, it.name, LocalDate.ofEpochDay(it.startDay), LocalDate.ofEpochDay(it.endDay), it.dailyKcal) }
    }

    override suspend fun saveHoliday(holiday: Holiday) =
        dao.upsertHoliday(HolidayEntity(holiday.id, holiday.name, holiday.start.toEpochDay(), holiday.end.toEpochDay(), holiday.dailyKcal))

    override suspend fun deleteHoliday(id: Long) = dao.deleteHoliday(id)

    override fun observePicks(date: LocalDate): Flow<List<MenuPick>> = dao.observePicks(date.toEpochDay()).map { l ->
        l.map { MenuPick(LocalDate.ofEpochDay(it.epochDay), it.slot, it.recipe) }
    }

    override suspend fun savePicks(picks: List<MenuPick>) =
        dao.upsertPicks(picks.map { MenuPickEntity(it.date.toEpochDay(), it.slot, it.key) })
}

class ShoppingRepositoryImpl(private val db: AppDatabase) : ShoppingRepository {
    private val dao get() = db.shoppingDao()

    override fun observe(): Flow<List<ShoppingItem>> =
        dao.observe().map { l -> l.map { ShoppingItem(it.id, it.name, it.grams, it.checked, it.custom) } }

    override suspend fun replaceGenerated(quantities: Map<String, Double>) =
        dao.replaceGenerated(quantities.map { (n, g) -> ShoppingItemEntity(name = n, grams = g, checked = false, custom = false) })

    override suspend fun addCustom(name: String) =
        dao.insert(listOf(ShoppingItemEntity(name = name, grams = 0.0, checked = false, custom = true)))

    override suspend fun setChecked(id: Long, checked: Boolean) = dao.setChecked(id, checked)
    override suspend fun deleteChecked() = dao.deleteChecked()
}

class UsageRepositoryImpl(private val db: AppDatabase) : UsageRepository {
    override fun observe(): Flow<List<ChoiceUsage>> = db.usageDao().observe().map { l ->
        l.mapNotNull { u ->
            ChoiceGroup.entries.firstOrNull { it.name == u.category }?.let { ChoiceUsage(it, u.choice, u.count, u.lastUsedAt) }
        }
    }

    override suspend fun markUsed(group: ChoiceGroup, key: String) =
        db.usageDao().increment(group.name, key, System.currentTimeMillis())
}

class ActivityRepositoryImpl(private val db: AppDatabase) : ActivityRepository {
    override fun observeDay(date: LocalDate): Flow<List<ActivityEntry>> =
        db.activityDao().observeDay(date.toEpochDay()).map { l -> l.map { it.toDomain() } }

    override fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<ActivityEntry>> =
        db.activityDao().observeBetween(from.toEpochDay(), to.toEpochDay()).map { l -> l.map { it.toDomain() } }

    override suspend fun between(from: LocalDate, to: LocalDate): List<ActivityEntry> =
        db.activityDao().between(from.toEpochDay(), to.toEpochDay()).map { it.toDomain() }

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

    override suspend fun allWeights(): List<WeightEntry> = db.weightDao().all().map { it.toDomain() }

    override suspend fun waterByDay(from: LocalDate, to: LocalDate): Map<LocalDate, Int> =
        db.waterDao().dailyTotals(from.toEpochDay(), to.toEpochDay()).associate { LocalDate.ofEpochDay(it.epochDay) to it.ml }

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

    override suspend fun between(from: LocalDate, to: LocalDate): List<HealthDaily> =
        db.healthDao().between(from.toEpochDay(), to.toEpochDay()).map { it.toDomain() }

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
