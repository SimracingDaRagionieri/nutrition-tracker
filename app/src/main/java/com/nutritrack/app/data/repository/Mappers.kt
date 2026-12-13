package com.nutritrack.app.data.repository

import com.nutritrack.app.data.local.entity.ActivityEntity
import com.nutritrack.app.data.local.entity.AppSettingsEntity
import com.nutritrack.app.data.local.entity.FoodEntity
import com.nutritrack.app.data.local.entity.HealthDailyEntity
import com.nutritrack.app.data.local.entity.MealEntryEntity
import com.nutritrack.app.data.local.entity.MealReminderEntity
import com.nutritrack.app.data.local.entity.RecipeEntity
import com.nutritrack.app.data.local.entity.RecipeItemEntity
import com.nutritrack.app.data.local.entity.UserProfileEntity
import com.nutritrack.app.data.local.entity.WeightEntity
import com.nutritrack.app.data.remote.OffProduct
import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.AppSettings
import com.nutritrack.app.domain.model.FoodItem
import com.nutritrack.app.domain.model.HealthDaily
import com.nutritrack.app.domain.model.MacroTotals
import com.nutritrack.app.domain.model.MealEntry
import com.nutritrack.app.domain.model.MealReminder
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.Recipe
import com.nutritrack.app.domain.model.RecipeItem
import com.nutritrack.app.domain.model.TargetOverrides
import com.nutritrack.app.domain.model.UserProfile
import com.nutritrack.app.domain.model.WeightEntry
import java.time.LocalDate

fun UserProfileEntity.toDomain() = UserProfile(
    sex = sex, age = age, heightCm = heightCm, weightKg = weightKg, bodyFatPct = bodyFatPct,
    activityLevel = activityLevel, goal = goal, goalAdjustmentKcal = goalAdjustmentKcal,
    overrides = TargetOverrides(
        overrideKcal, overrideProteinG, overrideCarbsG, overrideFatG, overrideFiberG, overrideWaterMl,
    ),
    healthConnectEnabled = healthConnectEnabled,
)

fun UserProfile.toEntity() = UserProfileEntity(
    sex = sex, age = age, heightCm = heightCm, weightKg = weightKg, bodyFatPct = bodyFatPct,
    activityLevel = activityLevel, goal = goal, goalAdjustmentKcal = goalAdjustmentKcal,
    overrideKcal = overrides.kcal, overrideProteinG = overrides.proteinG, overrideCarbsG = overrides.carbsG,
    overrideFatG = overrides.fatG, overrideFiberG = overrides.fiberG, overrideWaterMl = overrides.waterMl,
    healthConnectEnabled = healthConnectEnabled,
)

fun FoodEntity.toDomain() = FoodItem(
    id = id, name = name, brand = brand, barcode = barcode, kcal100 = kcal100, protein100 = protein100,
    carbs100 = carbs100, fat100 = fat100, fiber100 = fiber100, servingG = servingG,
    isCustom = isCustom, isFavorite = isFavorite,
)

fun FoodItem.toEntity() = FoodEntity(
    id = id, name = name, brand = brand, barcode = barcode, kcal100 = kcal100, protein100 = protein100,
    carbs100 = carbs100, fat100 = fat100, fiber100 = fiber100, servingG = servingG,
    isCustom = isCustom, isFavorite = isFavorite,
)

fun OffProduct.toFoodItem(fallbackBarcode: String? = null): FoodItem? {
    val n = name ?: return null
    val kcal = kcal100 ?: return null
    return FoodItem(
        id = 0, name = n.trim(), brand = brands?.split(',')?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() },
        barcode = code ?: fallbackBarcode, kcal100 = kcal, protein100 = protein100, carbs100 = carbs100,
        fat100 = fat100, fiber100 = fiber100, servingG = serving, isCustom = false, isFavorite = false,
    )
}

fun MealEntryEntity.toDomain() = MealEntry(
    id = id, date = LocalDate.ofEpochDay(epochDay), slot = slot, foodId = foodId, name = name, grams = grams,
    macros = MacroTotals(kcal, protein, carbs, fat, fiber),
)

fun RecipeItemEntity.toDomain() = RecipeItem(foodId, name, grams, MacroTotals(kcal, protein, carbs, fat, fiber))

fun RecipeEntity.toDomain(items: List<RecipeItemEntity>) = Recipe(
    id = id, name = name,
    defaultSlot = defaultSlot?.let { s -> MealSlot.entries.firstOrNull { it.name == s } },
    items = items.map { it.toDomain() },
)

fun ActivityEntity.toDomain() = ActivityEntry(
    id = id, date = LocalDate.ofEpochDay(epochDay), type = type, durationMin = durationMin,
    intensity = intensity, kcal = kcal, source = source,
)

fun WeightEntity.toDomain() = WeightEntry(LocalDate.ofEpochDay(epochDay), weightKg)

fun HealthDailyEntity.toDomain() = HealthDaily(LocalDate.ofEpochDay(epochDay), steps, activeKcal)

fun MealReminderEntity.toDomain() = MealReminder(slot, hour, minute, enabled)
fun MealReminder.toEntity() = MealReminderEntity(slot, hour, minute, enabled)

fun AppSettingsEntity.toDomain() = AppSettings(glassMl, waterRemindersEnabled, waterIntervalMin, waterStartHour, waterEndHour)
fun AppSettings.toEntity() = AppSettingsEntity(1, glassMl, waterRemindersEnabled, waterIntervalMin, waterStartHour, waterEndHour)
