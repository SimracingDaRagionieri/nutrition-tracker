package com.nutritrack.app.data.repository

import com.nutritrack.app.data.local.entity.ActivityEntity
import com.nutritrack.app.data.local.entity.AppSettingsEntity
import com.nutritrack.app.data.local.entity.DayPlanEntity
import com.nutritrack.app.data.local.entity.PlannedMealEntity
import com.nutritrack.app.data.local.entity.FoodEntity
import com.nutritrack.app.domain.model.DayPlan
import com.nutritrack.app.domain.model.DayType
import com.nutritrack.app.domain.model.EatingOut
import com.nutritrack.app.domain.model.Intensity
import com.nutritrack.app.domain.model.PlannedMeal
import com.nutritrack.app.domain.model.PlannedSport
import com.nutritrack.app.domain.model.SportType
import com.nutritrack.app.data.local.entity.HealthDailyEntity
import com.nutritrack.app.data.local.entity.MealEntryEntity
import com.nutritrack.app.data.local.entity.MealReminderEntity
import com.nutritrack.app.data.local.entity.RecipeEntity
import com.nutritrack.app.data.local.entity.RecipeItemEntity
import com.nutritrack.app.data.local.entity.UserProfileEntity
import com.nutritrack.app.data.local.entity.WeekDayEntity
import com.nutritrack.app.data.local.entity.WeekMealEntity
import com.nutritrack.app.data.local.entity.WeightEntity
import com.nutritrack.app.data.remote.OffProduct
import com.nutritrack.app.domain.model.ActivityEntry
import com.nutritrack.app.domain.model.Allergen
import com.nutritrack.app.domain.model.DiabetesType
import com.nutritrack.app.domain.model.HealthConditions
import com.nutritrack.app.domain.model.PregnancyStatus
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
import com.nutritrack.app.domain.model.WeekDay
import com.nutritrack.app.domain.model.WeekMeal
import com.nutritrack.app.domain.model.WeightEntry
import java.time.DayOfWeek
import java.time.LocalDate

fun UserProfileEntity.toDomain() = UserProfile(
    sex = sex, age = age, heightCm = heightCm, weightKg = weightKg, bodyFatPct = bodyFatPct,
    activityLevel = activityLevel, goal = goal, goalAdjustmentKcal = goalAdjustmentKcal,
    overrides = TargetOverrides(
        overrideKcal, overrideProteinG, overrideCarbsG, overrideFatG, overrideFiberG, overrideWaterMl,
    ),
    healthConnectEnabled = healthConnectEnabled,
    conditions = HealthConditions(
        pregnancy = PregnancyStatus.entries.firstOrNull { it.name == pregnancy } ?: PregnancyStatus.NONE,
        diabetes = DiabetesType.entries.firstOrNull { it.name == diabetes } ?: DiabetesType.NONE,
        hypertension = hypertension,
        kidneyDisease = kidneyDisease,
        allergens = Allergen.decode(allergens).orEmpty(),
    ),
    targetWeightKg = targetWeightKg,
    disclaimerAccepted = disclaimerAccepted,
)

fun UserProfile.toEntity() = UserProfileEntity(
    sex = sex, age = age, heightCm = heightCm, weightKg = weightKg, bodyFatPct = bodyFatPct,
    activityLevel = activityLevel, goal = goal, goalAdjustmentKcal = goalAdjustmentKcal,
    overrideKcal = overrides.kcal, overrideProteinG = overrides.proteinG, overrideCarbsG = overrides.carbsG,
    overrideFatG = overrides.fatG, overrideFiberG = overrides.fiberG, overrideWaterMl = overrides.waterMl,
    healthConnectEnabled = healthConnectEnabled,
    pregnancy = conditions.pregnancy.name,
    diabetes = conditions.diabetes.name,
    hypertension = conditions.hypertension,
    kidneyDisease = conditions.kidneyDisease,
    allergens = Allergen.encode(conditions.allergens).orEmpty(),
    targetWeightKg = targetWeightKg,
    disclaimerAccepted = disclaimerAccepted,
)

fun FoodEntity.toDomain() = FoodItem(
    id = id, name = name, brand = brand, barcode = barcode, kcal100 = kcal100, protein100 = protein100,
    carbs100 = carbs100, fat100 = fat100, fiber100 = fiber100, servingG = servingG,
    isCustom = isCustom, isFavorite = isFavorite,
    sugars100 = sugars100, salt100 = salt100, allergens = Allergen.decode(allergens),
)

fun FoodItem.toEntity() = FoodEntity(
    id = id, name = name, brand = brand, barcode = barcode, kcal100 = kcal100, protein100 = protein100,
    carbs100 = carbs100, fat100 = fat100, fiber100 = fiber100, servingG = servingG,
    isCustom = isCustom, isFavorite = isFavorite,
    sugars100 = sugars100, salt100 = salt100, allergens = Allergen.encode(allergens),
)

fun OffProduct.toFoodItem(fallbackBarcode: String? = null): FoodItem? {
    val n = name ?: return null
    val kcal = kcal100 ?: return null
    return FoodItem(
        id = 0, name = n.trim(), brand = brands?.split(',')?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() },
        barcode = code ?: fallbackBarcode, kcal100 = kcal, protein100 = protein100, carbs100 = carbs100,
        fat100 = fat100, fiber100 = fiber100, servingG = serving, isCustom = false, isFavorite = false,
        sugars100 = sugars100, salt100 = salt100, allergens = allergenSet,
    )
}

fun MealEntryEntity.toDomain() = MealEntry(
    id = id, date = LocalDate.ofEpochDay(epochDay), slot = slot, foodId = foodId, name = name, grams = grams,
    macros = MacroTotals(kcal, protein, carbs, fat, fiber, sugars, salt),
)

fun RecipeItemEntity.toDomain() = RecipeItem(foodId, name, grams, MacroTotals(kcal, protein, carbs, fat, fiber, sugars, salt))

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

fun AppSettingsEntity.toDomain() = AppSettings(
    glassMl, waterRemindersEnabled, waterIntervalMin, waterStartHour, waterEndHour,
    eveningEnabled, eveningHour, eveningMinute, weeklyBudgetEnabled,
)

fun AppSettings.toEntity() = AppSettingsEntity(
    1, glassMl, waterRemindersEnabled, waterIntervalMin, waterStartHour, waterEndHour,
    eveningEnabled, eveningHour, eveningMinute, weeklyBudgetEnabled,
)

private fun sportOf(type: String?, intensity: String?, minutes: Int?, kcal: Double?): PlannedSport? =
    SportType.entries.firstOrNull { it.name == type }?.let {
        PlannedSport(it, Intensity.entries.firstOrNull { i -> i.name == intensity } ?: Intensity.MODERATE, minutes ?: 60, kcal)
    }

fun DayPlanEntity.toDomain() = DayPlan(
    LocalDate.ofEpochDay(epochDay), DayType.of(type), sportOf(sportType, sportIntensity, sportMinutes, sportKcal),
)

fun WeekDayEntity.toPlan() = WeekDay(
    DayOfWeek.of(dayOfWeek), DayType.of(type), sportOf(sportType, sportIntensity, sportMinutes, sportKcal),
)

fun WeekDay.toEntity() = WeekDayEntity(
    dayOfWeek = day.value, type = type.name, sportType = sport?.type?.name, sportIntensity = sport?.intensity?.name,
    sportMinutes = sport?.durationMin, sportKcal = sport?.manualKcal,
)

fun WeekMealEntity.toDomain(): WeekMeal = EatingOut.of(kind).let { k -> WeekMeal(slot, k, k.macros.scaled(kcal / k.macros.kcal)) }
fun WeekMeal.toEntity(dayOfWeek: Int) = WeekMealEntity(dayOfWeek = dayOfWeek, slot = slot, kind = kind.name, kcal = macros.kcal)

fun DayPlan.toEntity() = DayPlanEntity(
    epochDay = date.toEpochDay(), type = type.name, sportType = sport?.type?.name, sportIntensity = sport?.intensity?.name,
    sportMinutes = sport?.durationMin, sportKcal = sport?.manualKcal,
)

fun PlannedMealEntity.toDomain() = PlannedMeal(
    id = id, date = LocalDate.ofEpochDay(epochDay), slot = slot, kind = EatingOut.of(kind), name = name,
    macros = MacroTotals(kcal, protein, carbs, fat, fiber, sugars, salt),
)

fun PlannedMeal.toEntity() = PlannedMealEntity(
    id = id, epochDay = date.toEpochDay(), slot = slot, kind = kind.name, name = name,
    kcal = macros.kcal, protein = macros.protein, carbs = macros.carbs, fat = macros.fat, fiber = macros.fiber,
    sugars = macros.sugars, salt = macros.salt,
)

/** Voce di diario di un pasto fuori: grammi = 0 perché è una stima dell'intero pasto, non una porzione pesata. */
fun PlannedMealEntity.toMealEntry() = MealEntryEntity(
    epochDay = epochDay, slot = slot, foodId = null, name = name, grams = 0.0,
    kcal = kcal, protein = protein, carbs = carbs, fat = fat, fiber = fiber, sugars = sugars, salt = salt,
)
