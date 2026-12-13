package com.nutritrack.app.data.local.entity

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
)
