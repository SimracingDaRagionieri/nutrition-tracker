package com.nutritrack.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nutritrack.app.domain.model.ActivityLevel
import com.nutritrack.app.domain.model.ActivitySource
import com.nutritrack.app.domain.model.Goal
import com.nutritrack.app.domain.model.Intensity
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.Sex
import com.nutritrack.app.domain.model.SportType

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val sex: Sex,
    val age: Int,
    val heightCm: Double,
    val weightKg: Double,
    val bodyFatPct: Double?,
    val activityLevel: ActivityLevel,
    val goal: Goal,
    val goalAdjustmentKcal: Int,
    val overrideKcal: Int? = null,
    val overrideProteinG: Int? = null,
    val overrideCarbsG: Int? = null,
    val overrideFatG: Int? = null,
    val overrideFiberG: Int? = null,
    val overrideWaterMl: Int? = null,
    val healthConnectEnabled: Boolean = false,
    // v2: condizioni particolari
    @ColumnInfo(defaultValue = "'NONE'") val pregnancy: String = "NONE",
    @ColumnInfo(defaultValue = "'NONE'") val diabetes: String = "NONE",
    @ColumnInfo(defaultValue = "0") val hypertension: Boolean = false,
    @ColumnInfo(defaultValue = "0") val kidneyDisease: Boolean = false,
    @ColumnInfo(defaultValue = "''") val allergens: String = "",
    val targetWeightKg: Double? = null,
    @ColumnInfo(defaultValue = "0") val disclaimerAccepted: Boolean = false,
)

@Entity(
    tableName = "foods",
    indices = [Index(value = ["barcode"]), Index(value = ["name"])],
)
data class FoodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val brand: String? = null,
    val barcode: String? = null,
    val kcal100: Double,
    val protein100: Double,
    val carbs100: Double,
    val fat100: Double,
    val fiber100: Double = 0.0,
    val servingG: Double? = null,
    val isCustom: Boolean = false,
    val isFavorite: Boolean = false,
    val useCount: Int = 0,
    val lastUsedAt: Long = 0,
    // v2
    val sugars100: Double? = null,
    val salt100: Double? = null,
    /** CSV di [com.nutritrack.app.domain.model.Allergen]; null = non noti. */
    val allergens: String? = null,
)

@Entity(
    tableName = "meal_entries",
    indices = [Index(value = ["epochDay", "slot"]), Index(value = ["foodId"])],
)
data class MealEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val slot: MealSlot,
    val foodId: Long?,
    val name: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val sugars: Double = 0.0,
    @ColumnInfo(defaultValue = "0") val salt: Double = 0.0,
)

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Nome di [MealSlot] o null. */
    val defaultSlot: String?,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "recipe_items",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["recipeId"])],
)
data class RecipeItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: Long,
    val foodId: Long?,
    val name: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    @ColumnInfo(defaultValue = "0") val sugars: Double = 0.0,
    @ColumnInfo(defaultValue = "0") val salt: Double = 0.0,
)

@Entity(tableName = "activities", indices = [Index(value = ["epochDay"])])
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val type: SportType,
    val durationMin: Int,
    val intensity: Intensity,
    val kcal: Double,
    val source: ActivitySource,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "weights")
data class WeightEntity(
    @PrimaryKey val epochDay: Long,
    val weightKg: Double,
)

@Entity(tableName = "water", indices = [Index(value = ["epochDay"])])
data class WaterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val ml: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "health_daily")
data class HealthDailyEntity(
    @PrimaryKey val epochDay: Long,
    val steps: Long,
    val activeKcal: Double,
    val syncedAt: Long,
)

@Entity(tableName = "meal_reminders")
data class MealReminderEntity(
    @PrimaryKey val slot: MealSlot,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean,
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val glassMl: Int = 250,
    val waterRemindersEnabled: Boolean = true,
    val waterIntervalMin: Int = 90,
    val waterStartHour: Int = 9,
    val waterEndHour: Int = 21,
    // v4
    @ColumnInfo(defaultValue = "1") val eveningEnabled: Boolean = true,
    @ColumnInfo(defaultValue = "21") val eveningHour: Int = 21,
    @ColumnInfo(defaultValue = "0") val eveningMinute: Int = 0,
    @ColumnInfo(defaultValue = "1") val weeklyBudgetEnabled: Boolean = true,
)

// ---- v3: piano giornaliero, pasti fuori, frequenza d'uso ----

@Entity(tableName = "day_plans")
data class DayPlanEntity(
    @PrimaryKey val epochDay: Long,
    /** Nome di [com.nutritrack.app.domain.model.DayType]. */
    val type: String,
    val sportType: String?,
    val sportIntensity: String?,
    val sportMinutes: Int?,
    val sportKcal: Double?,
    /** v4: true = copiato dalla settimana tipo e mai toccato a mano. */
    @ColumnInfo(defaultValue = "0") val auto: Boolean = false,
)

@Entity(tableName = "planned_meals", indices = [Index(value = ["epochDay"])])
data class PlannedMealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val slot: MealSlot,
    /** Nome di [com.nutritrack.app.domain.model.EatingOut]. */
    val kind: String,
    val name: String,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    val sugars: Double,
    val salt: Double,
)

@Entity(tableName = "choice_usage", primaryKeys = ["category", "choice"])
data class ChoiceUsageEntity(
    /** Nome di [com.nutritrack.app.domain.model.ChoiceGroup]. */
    val category: String,
    val choice: String,
    val count: Int,
    val lastUsedAt: Long,
)

// ---- v4: settimana tipo, ricette fissate, lista della spesa ----

@Entity(tableName = "week_days")
data class WeekDayEntity(
    /** 1 = lunedì … 7 = domenica. */
    @PrimaryKey val dayOfWeek: Int,
    val type: String,
    val sportType: String?,
    val sportIntensity: String?,
    val sportMinutes: Int?,
    val sportKcal: Double?,
)

@Entity(tableName = "week_meals", indices = [Index(value = ["dayOfWeek"])])
data class WeekMealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayOfWeek: Int,
    val slot: MealSlot,
    val kind: String,
    val kcal: Double,
)

@Entity(tableName = "menu_picks", primaryKeys = ["epochDay", "slot"])
data class MenuPickEntity(val epochDay: Long, val slot: MealSlot, val recipe: String)

@Entity(tableName = "shopping_items")
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val grams: Double,
    val checked: Boolean,
    val custom: Boolean,
)

/** v5: periodi di festa, senza registrazione. */
@Entity(tableName = "holidays")
data class HolidayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startDay: Long,
    val endDay: Long,
    val dailyKcal: Int,
)
