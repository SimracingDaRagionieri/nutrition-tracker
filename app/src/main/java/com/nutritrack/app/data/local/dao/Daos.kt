package com.nutritrack.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.nutritrack.app.data.local.entity.ActivityEntity
import com.nutritrack.app.data.local.entity.AppSettingsEntity
import com.nutritrack.app.data.local.entity.FoodEntity
import com.nutritrack.app.data.local.entity.HealthDailyEntity
import com.nutritrack.app.data.local.entity.MealEntryEntity
import com.nutritrack.app.data.local.entity.MealReminderEntity
import com.nutritrack.app.data.local.entity.RecipeEntity
import com.nutritrack.app.data.local.entity.RecipeItemEntity
import com.nutritrack.app.data.local.entity.UserProfileEntity
import com.nutritrack.app.data.local.entity.WaterEntity
import com.nutritrack.app.data.local.entity.WeightEntity
import com.nutritrack.app.domain.model.MealSlot
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observe(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun get(): UserProfileEntity?

    @Upsert
    suspend fun upsert(profile: UserProfileEntity)

    @Query("UPDATE user_profile SET weightKg = :weightKg WHERE id = 1")
    suspend fun updateWeight(weightKg: Double)
}

@Dao
interface FoodDao {
    @Query(
        """SELECT * FROM foods WHERE name LIKE '%' || :q || '%' OR brand LIKE '%' || :q || '%'
           ORDER BY isFavorite DESC, useCount DESC, name ASC LIMIT :limit""",
    )
    suspend fun search(q: String, limit: Int = 50): List<FoodEntity>

    @Query("SELECT * FROM foods ORDER BY isFavorite DESC, lastUsedAt DESC, useCount DESC LIMIT :limit")
    fun observeRecent(limit: Int = 30): Flow<List<FoodEntity>>

    @Query("SELECT * FROM foods WHERE isCustom = 1 ORDER BY name")
    fun observeCustom(): Flow<List<FoodEntity>>

    @Query("SELECT * FROM foods ORDER BY isFavorite DESC, useCount DESC LIMIT :limit")
    suspend fun candidatesForSuggestions(limit: Int = 250): List<FoodEntity>

    @Query("SELECT * FROM foods WHERE barcode = :barcode LIMIT 1")
    suspend fun byBarcode(barcode: String): FoodEntity?

    @Query("SELECT * FROM foods WHERE id = :id")
    suspend fun byId(id: Long): FoodEntity?

    @Query("SELECT COUNT(*) FROM foods")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(food: FoodEntity): Long

    @Insert
    suspend fun insertAll(foods: List<FoodEntity>)

    @Query("UPDATE foods SET useCount = useCount + 1, lastUsedAt = :now WHERE id = :id")
    suspend fun markUsed(id: Long, now: Long)

    @Query("UPDATE foods SET isFavorite = :fav WHERE id = :id")
    suspend fun setFavorite(id: Long, fav: Boolean)

    @Query("DELETE FROM foods WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface MealDao {
    @Query("SELECT * FROM meal_entries WHERE epochDay = :day ORDER BY createdAt")
    fun observeDay(day: Long): Flow<List<MealEntryEntity>>

    @Query("SELECT * FROM meal_entries WHERE epochDay = :day ORDER BY createdAt")
    suspend fun getDay(day: Long): List<MealEntryEntity>

    @Query("SELECT * FROM meal_entries WHERE epochDay = :day AND slot = :slot ORDER BY createdAt")
    suspend fun getSlot(day: Long, slot: MealSlot): List<MealEntryEntity>

    @Query("SELECT COUNT(*) FROM meal_entries WHERE epochDay = :day AND slot = :slot")
    suspend fun countSlot(day: Long, slot: MealSlot): Int

    @Query("SELECT * FROM meal_entries WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, createdAt")
    suspend fun between(from: Long, to: Long): List<MealEntryEntity>

    @Query("SELECT MAX(epochDay) FROM meal_entries WHERE epochDay < :day")
    suspend fun lastLoggedDayBefore(day: Long): Long?

    @Insert
    suspend fun insert(entry: MealEntryEntity): Long

    @Insert
    suspend fun insertAll(entries: List<MealEntryEntity>)

    @Query("UPDATE meal_entries SET grams = :grams, kcal = :kcal, protein = :protein, carbs = :carbs, fat = :fat, fiber = :fiber, sugars = :sugars, salt = :salt WHERE id = :id")
    suspend fun updatePortion(id: Long, grams: Double, kcal: Double, protein: Double, carbs: Double, fat: Double, fiber: Double, sugars: Double, salt: Double)

    @Query("DELETE FROM meal_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM meal_entries WHERE id = :id")
    suspend fun byId(id: Long): MealEntryEntity?
}

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipes ORDER BY name")
    fun observeRecipes(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipe_items")
    fun observeAllItems(): Flow<List<RecipeItemEntity>>

    @Query("SELECT * FROM recipe_items WHERE recipeId = :recipeId")
    suspend fun items(recipeId: Long): List<RecipeItemEntity>

    @Insert
    suspend fun insertRecipe(recipe: RecipeEntity): Long

    @Insert
    suspend fun insertItems(items: List<RecipeItemEntity>)

    @Transaction
    suspend fun insertWithItems(recipe: RecipeEntity, items: List<RecipeItemEntity>): Long {
        val id = insertRecipe(recipe)
        insertItems(items.map { it.copy(recipeId = id) })
        return id
    }

    @Query("DELETE FROM recipes WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activities WHERE epochDay = :day ORDER BY createdAt")
    fun observeDay(day: Long): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, createdAt")
    suspend fun between(from: Long, to: Long): List<ActivityEntity>

    @Insert
    suspend fun insert(a: ActivityEntity): Long

    @Query("DELETE FROM activities WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface WeightDao {
    @Query("SELECT * FROM weights ORDER BY epochDay")
    fun observeAll(): Flow<List<WeightEntity>>

    @Query("SELECT * FROM weights ORDER BY epochDay")
    suspend fun all(): List<WeightEntity>

    @Query("SELECT * FROM weights ORDER BY epochDay DESC LIMIT 1")
    suspend fun latest(): WeightEntity?

    @Upsert
    suspend fun upsert(w: WeightEntity)

    @Query("DELETE FROM weights WHERE epochDay = :day")
    suspend fun delete(day: Long)
}

@Dao
interface WaterDao {
    @Query("SELECT COALESCE(SUM(ml), 0) FROM water WHERE epochDay = :day")
    fun observeTotal(day: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(ml), 0) FROM water WHERE epochDay = :day")
    suspend fun total(day: Long): Int

    @Query("SELECT epochDay, SUM(ml) AS ml FROM water WHERE epochDay BETWEEN :from AND :to GROUP BY epochDay")
    suspend fun dailyTotals(from: Long, to: Long): List<DayWater>

    @Insert
    suspend fun insert(w: WaterEntity)

    @Query("DELETE FROM water WHERE id = (SELECT id FROM water WHERE epochDay = :day ORDER BY createdAt DESC LIMIT 1)")
    suspend fun removeLast(day: Long)
}

@Dao
interface HealthDao {
    @Query("SELECT * FROM health_daily WHERE epochDay = :day")
    fun observeDay(day: Long): Flow<HealthDailyEntity?>

    @Query("SELECT * FROM health_daily WHERE epochDay BETWEEN :from AND :to")
    suspend fun between(from: Long, to: Long): List<HealthDailyEntity>

    @Upsert
    suspend fun upsert(h: HealthDailyEntity)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM meal_reminders")
    fun observeReminders(): Flow<List<MealReminderEntity>>

    @Query("SELECT * FROM meal_reminders")
    suspend fun reminders(): List<MealReminderEntity>

    @Query("SELECT * FROM meal_reminders WHERE slot = :slot")
    suspend fun reminder(slot: MealSlot): MealReminderEntity?

    @Upsert
    suspend fun upsertReminder(r: MealReminderEntity)

    @Upsert
    suspend fun upsertReminders(r: List<MealReminderEntity>)

    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun settings(): AppSettingsEntity?

    @Upsert
    suspend fun upsertSettings(s: AppSettingsEntity)
}

/** Totale acqua di un giorno (risultato di query aggregata). */
data class DayWater(val epochDay: Long, val ml: Int)
