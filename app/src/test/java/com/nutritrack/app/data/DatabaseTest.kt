package com.nutritrack.app.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.nutritrack.app.data.local.AppDatabase
import com.nutritrack.app.data.local.MIGRATION_1_2
import com.nutritrack.app.data.local.MIGRATION_2_3
import com.nutritrack.app.data.local.entity.ActivityEntity
import com.nutritrack.app.data.local.entity.MealEntryEntity
import com.nutritrack.app.data.local.entity.WaterEntity
import com.nutritrack.app.data.repository.DiaryRepositoryImpl
import com.nutritrack.app.data.repository.PlanRepositoryImpl
import com.nutritrack.app.data.repository.UsageRepositoryImpl
import com.nutritrack.app.domain.model.ActivitySource
import com.nutritrack.app.domain.model.ChoiceGroup
import com.nutritrack.app.domain.model.DayPlan
import com.nutritrack.app.domain.model.DayType
import com.nutritrack.app.domain.model.EatingOut
import com.nutritrack.app.domain.model.Intensity
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.PlannedMeal
import com.nutritrack.app.domain.model.PlannedSport
import com.nutritrack.app.domain.model.SportType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class DatabaseTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 12, 23)

    private fun open() = Room.databaseBuilder(context, AppDatabase::class.java, "test.db")
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
        .allowMainThreadQueries()
        .build()

    /** Chi aggiorna l'app deve ritrovare tutto: Room qui verifica anche che lo schema migrato sia identico. */
    @Test
    fun updateFromVersion2KeepsData() = runBlocking {
        open().run {
            mealDao().insert(MealEntryEntity(epochDay = 1, slot = MealSlot.LUNCH, foodId = null, name = "Pasta", grams = 80.0, kcal = 280.0, protein = 10.0, carbs = 56.0, fat = 1.0, fiber = 2.0))
            repeat(2) { waterDao().insert(WaterEntity(epochDay = 1, ml = 250)) }
            activityDao().insert(ActivityEntity(epochDay = 1, type = SportType.YOGA, durationMin = 30, intensity = Intensity.LOW, kcal = 50.0, source = ActivitySource.MET))
            // Riporta il file com'era nella versione 2: le tabelle nuove non c'erano.
            openHelper.writableDatabase.apply {
                listOf("day_plans", "planned_meals", "choice_usage").forEach { execSQL("DROP TABLE $it") }
                version = 2
            }
            close()
        }
        val db = open()
        assertEquals("Pasta", db.mealDao().getDay(1).single().name)
        assertEquals(500, db.waterDao().total(1))
        val usage = UsageRepositoryImpl(db).observe().first().associate { (it.group to it.key) to it.count }
        assertEquals(2, usage[ChoiceGroup.WATER to "250"])
        assertEquals(1, usage[ChoiceGroup.SPORT to "YOGA"])
        db.close()
    }

    @Test
    fun plannedMealMovesToDiaryOnce() = runBlocking {
        val db = open()
        val plans = PlanRepositoryImpl(db)
        val kind = EatingOut.PIZZERIA
        plans.saveMeal(PlannedMeal(0, day, MealSlot.DINNER, kind, kind.label, kind.macros))
        val saved = plans.mealsFor(day).single()
        assertEquals(kind, saved.kind)
        plans.confirmMeal(saved.id)
        plans.confirmMeal(saved.id)
        val diary = DiaryRepositoryImpl(db)
        val entry = diary.observeDay(day).first().single()
        assertTrue(plans.mealsFor(day).isEmpty())
        assertTrue(entry.isEstimate)
        diary.updateKcal(entry.id, 775.0)
        val half = diary.observeDay(day).first().single().macros
        assertEquals(775.0, half.kcal, 0.01)
        assertEquals(kind.macros.carbs / 2, half.carbs, 0.01)
        db.close()
    }

    @Test
    fun planAndUsageRoundTrip() = runBlocking {
        val db = open()
        val plan = DayPlan(day, DayType.SPORT, PlannedSport(SportType.RUNNING, Intensity.HIGH, 45, 500.0))
        PlanRepositoryImpl(db).run {
            savePlan(DayPlan(day, DayType.SEDENTARY))
            savePlan(plan)
            assertEquals(plan, observePlan(day).first())
        }
        UsageRepositoryImpl(db).run {
            repeat(3) { markUsed(ChoiceGroup.EATING_OUT, "PUB") }
            assertEquals(3, observe().first().single { it.group == ChoiceGroup.EATING_OUT }.count)
        }
        db.close()
    }
}
