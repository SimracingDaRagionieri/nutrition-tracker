package com.nutritrack.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.nutritrack.app.data.local.dao.ActivityDao
import com.nutritrack.app.data.local.dao.FoodDao
import com.nutritrack.app.data.local.dao.HealthDao
import com.nutritrack.app.data.local.dao.MealDao
import com.nutritrack.app.data.local.dao.PlanDao
import com.nutritrack.app.data.local.dao.ProfileDao
import com.nutritrack.app.data.local.dao.RecipeDao
import com.nutritrack.app.data.local.dao.SettingsDao
import com.nutritrack.app.data.local.dao.ShoppingDao
import com.nutritrack.app.data.local.dao.UsageDao
import com.nutritrack.app.data.local.dao.WaterDao
import com.nutritrack.app.data.local.dao.WeightDao
import com.nutritrack.app.data.local.entity.ActivityEntity
import com.nutritrack.app.data.local.entity.AppSettingsEntity
import com.nutritrack.app.data.local.entity.ChoiceUsageEntity
import com.nutritrack.app.data.local.entity.DayPlanEntity
import com.nutritrack.app.data.local.entity.FoodEntity
import com.nutritrack.app.data.local.entity.HealthDailyEntity
import com.nutritrack.app.data.local.entity.HolidayEntity
import com.nutritrack.app.data.local.entity.MealEntryEntity
import com.nutritrack.app.data.local.entity.MealReminderEntity
import com.nutritrack.app.data.local.entity.MenuPickEntity
import com.nutritrack.app.data.local.entity.PlannedMealEntity
import com.nutritrack.app.data.local.entity.RecipeEntity
import com.nutritrack.app.data.local.entity.RecipeItemEntity
import com.nutritrack.app.data.local.entity.ShoppingItemEntity
import com.nutritrack.app.data.local.entity.UserProfileEntity
import com.nutritrack.app.data.local.entity.WaterEntity
import com.nutritrack.app.data.local.entity.WeekDayEntity
import com.nutritrack.app.data.local.entity.WeekMealEntity
import com.nutritrack.app.data.local.entity.WeightEntity

@Database(
    entities = [
        UserProfileEntity::class,
        FoodEntity::class,
        MealEntryEntity::class,
        RecipeEntity::class,
        RecipeItemEntity::class,
        ActivityEntity::class,
        WeightEntity::class,
        WaterEntity::class,
        HealthDailyEntity::class,
        MealReminderEntity::class,
        AppSettingsEntity::class,
        DayPlanEntity::class,
        PlannedMealEntity::class,
        ChoiceUsageEntity::class,
        WeekDayEntity::class,
        WeekMealEntity::class,
        MenuPickEntity::class,
        ShoppingItemEntity::class,
        HolidayEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun foodDao(): FoodDao
    abstract fun mealDao(): MealDao
    abstract fun recipeDao(): RecipeDao
    abstract fun activityDao(): ActivityDao
    abstract fun weightDao(): WeightDao
    abstract fun waterDao(): WaterDao
    abstract fun healthDao(): HealthDao
    abstract fun settingsDao(): SettingsDao
    abstract fun planDao(): PlanDao
    abstract fun usageDao(): UsageDao
    abstract fun shoppingDao(): ShoppingDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "nutritrack.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
                .also { instance = it }
        }
    }
}
