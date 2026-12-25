package com.nutritrack.app.di

import android.content.Context
import com.nutritrack.app.data.local.AppDatabase
import com.nutritrack.app.data.remote.NetworkModule
import com.nutritrack.app.data.update.AppUpdater
import com.nutritrack.app.data.repository.ActivityRepositoryImpl
import com.nutritrack.app.data.repository.BodyRepositoryImpl
import com.nutritrack.app.data.repository.DiaryRepositoryImpl
import com.nutritrack.app.data.repository.FoodRepositoryImpl
import com.nutritrack.app.data.repository.HealthRepositoryImpl
import com.nutritrack.app.data.repository.PlanRepositoryImpl
import com.nutritrack.app.data.repository.ProfileRepositoryImpl
import com.nutritrack.app.data.repository.SettingsRepositoryImpl
import com.nutritrack.app.data.repository.ShoppingRepositoryImpl
import com.nutritrack.app.data.repository.UsageRepositoryImpl
import com.nutritrack.app.domain.repository.ActivityRepository
import com.nutritrack.app.domain.repository.BodyRepository
import com.nutritrack.app.domain.repository.DiaryRepository
import com.nutritrack.app.domain.repository.FoodRepository
import com.nutritrack.app.domain.repository.HealthRepository
import com.nutritrack.app.domain.repository.PlanRepository
import com.nutritrack.app.domain.repository.ProfileRepository
import com.nutritrack.app.domain.repository.SettingsRepository
import com.nutritrack.app.domain.repository.ShoppingRepository
import com.nutritrack.app.domain.repository.UsageRepository
import com.nutritrack.app.domain.usecase.DailySummaryUseCase
import com.nutritrack.app.domain.usecase.MenuBuilder
import com.nutritrack.app.domain.usecase.PeriodReportUseCase
import com.nutritrack.app.export.ExportManager
import com.nutritrack.app.health.HealthConnectManager
import com.nutritrack.app.notifications.ReminderScheduler

/** Dependency injection manuale: un'unica istanza per processo, creata da [com.nutritrack.app.NutriApp]. */
class AppContainer(context: Context, db: AppDatabase? = null) {
    private val appContext = context.applicationContext
    val database: AppDatabase by lazy { db ?: AppDatabase.get(appContext) }
    private val offApi by lazy { NetworkModule.openFoodFactsApi() }

    val profileRepository: ProfileRepository by lazy { ProfileRepositoryImpl(database) }
    val foodRepository: FoodRepository by lazy { FoodRepositoryImpl(database, offApi) }
    val diaryRepository: DiaryRepository by lazy { DiaryRepositoryImpl(database) }
    val activityRepository: ActivityRepository by lazy { ActivityRepositoryImpl(database) }
    val bodyRepository: BodyRepository by lazy { BodyRepositoryImpl(database) }
    val healthRepository: HealthRepository by lazy { HealthRepositoryImpl(database) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepositoryImpl(database) }

    val planRepository: PlanRepository by lazy { PlanRepositoryImpl(database) }
    val shoppingRepository: ShoppingRepository by lazy { ShoppingRepositoryImpl(database) }
    val menuBuilder: MenuBuilder by lazy { MenuBuilder(dailySummary, foodRepository, diaryRepository, planRepository) }
    val usageRepository: UsageRepository by lazy { UsageRepositoryImpl(database) }

    val dailySummary: DailySummaryUseCase by lazy {
        DailySummaryUseCase(profileRepository, diaryRepository, activityRepository, bodyRepository, healthRepository, planRepository, settingsRepository)
    }

    val periodReport: PeriodReportUseCase by lazy {
        PeriodReportUseCase(profileRepository, diaryRepository, activityRepository, bodyRepository, healthRepository, planRepository, settingsRepository)
    }
    val exportManager: ExportManager by lazy { ExportManager(appContext, this) }

    val healthConnect: HealthConnectManager by lazy { HealthConnectManager(appContext) }
    val reminderScheduler: ReminderScheduler by lazy { ReminderScheduler(appContext) }
    val appUpdater: AppUpdater by lazy { AppUpdater(appContext) }
}
