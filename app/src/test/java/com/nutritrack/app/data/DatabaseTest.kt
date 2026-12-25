package com.nutritrack.app.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.nutritrack.app.data.local.AppDatabase
import com.nutritrack.app.data.local.MIGRATION_1_2
import com.nutritrack.app.data.local.MIGRATION_2_3
import com.nutritrack.app.data.local.MIGRATION_3_4
import com.nutritrack.app.data.local.MIGRATION_4_5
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
import com.nutritrack.app.domain.model.WeekDay
import com.nutritrack.app.domain.model.WeekMeal
import com.nutritrack.app.domain.model.AppSettings
import com.nutritrack.app.domain.model.Aisle
import com.nutritrack.app.domain.model.Holiday
import com.nutritrack.app.domain.model.UserProfile
import com.nutritrack.app.domain.model.Sex
import com.nutritrack.app.domain.model.ActivityLevel
import com.nutritrack.app.domain.model.Goal
import com.nutritrack.app.domain.engine.ShoppingList
import com.nutritrack.app.data.repository.SettingsRepositoryImpl
import com.nutritrack.app.di.AppContainer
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
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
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
                (V4_TABLES + listOf("day_plans", "planned_meals", "choice_usage")).forEach { execSQL("DROP TABLE $it") }
                downgrade("app_settings", V3_SETTINGS)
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
    fun updateFromVersion3KeepsPlans() = runBlocking {
        val plan = DayPlan(day, DayType.SPORT, PlannedSport(SportType.YOGA, Intensity.LOW, 40))
        open().run {
            PlanRepositoryImpl(this).run {
                savePlan(plan)
                saveMeal(PlannedMeal(0, day, MealSlot.DINNER, EatingOut.PUB, EatingOut.PUB.label, EatingOut.PUB.macros))
            }
            SettingsRepositoryImpl(this).saveSettings(AppSettings(glassMl = 150))
            openHelper.writableDatabase.apply {
                V4_TABLES.forEach { execSQL("DROP TABLE $it") }
                downgrade("app_settings", V3_SETTINGS)
                downgrade("day_plans", V3_PLANS)
                version = 3
            }
            close()
        }
        val db = open()
        assertEquals(plan, PlanRepositoryImpl(db).observePlan(day).first())
        assertTrue(PlanRepositoryImpl(db).isDecided(day))
        assertEquals(EatingOut.PUB, PlanRepositoryImpl(db).mealsFor(day).single().kind)
        assertEquals(AppSettings(glassMl = 150), SettingsRepositoryImpl(db).settings())
        db.close()
    }

    @Test
    fun updateFromVersion4KeepsWeek() = runBlocking {
        val week = WeekDay(day.dayOfWeek, DayType.SPORT, yoga, listOf(pub()))
        open().run {
            PlanRepositoryImpl(this).saveWeekDay(week)
            openHelper.writableDatabase.apply {
                execSQL("DROP TABLE holidays")
                version = 4
            }
            close()
        }
        val db = open()
        val plans = PlanRepositoryImpl(db)
        assertEquals(week, plans.observeWeek().first().single { it.day == day.dayOfWeek })
        plans.saveHoliday(Holiday(0, "Natale", day, day.plusDays(6)))
        assertEquals(day.plusDays(6), plans.observeHolidays().first().single().end)
        db.close()
    }

    /** Festa già iniziata: vale anche per i giorni passati, e dopo non si recupera nulla. */
    @Test
    fun holidayNeedsNoLogging() = runBlocking {
        val c = AppContainer(context, open())
        c.foodRepository.seedMissing()
        c.profileRepository.saveProfile(UserProfile(Sex.MALE, 38, 178.0, 85.0, null, ActivityLevel.LIGHT, Goal.LOSS, -300))
        val now = LocalDate.now()
        val normal = c.dailySummary(now.plusDays(3)).first()!!.targets.kcal
        c.planRepository.saveHoliday(Holiday(0, "Natale", now.minusDays(2), now.plusDays(2)))
        val s = c.dailySummary(now).first()!!
        assertEquals(3000.0, s.consumed.kcal, 0.01)
        assertTrue(c.menuBuilder.forDay(s).isEmpty())
        val after = c.dailySummary(now.plusDays(3)).first()!!
        assertEquals(null, after.holiday)
        assertEquals(normal, after.targets.kcal, 0.01)
        assertTrue(c.menuBuilder.forDay(after).isNotEmpty())
        val r = c.periodReport(now.minusDays(6), now)!!
        assertEquals(0, r.daysLogged)
        assertEquals(3, r.holidayDays)
        assertEquals(3000.0, r.avgKcal, 0.01)
        assertEquals(0.0, r.balanceKcal(), 0.0)
        c.database.close()
    }

    private fun pub(slot: MealSlot = MealSlot.DINNER) = WeekMeal(slot, EatingOut.PUB, EatingOut.PUB.macros)
    private val yoga = PlannedSport(SportType.YOGA, Intensity.LOW, 40)

    @Test
    fun weekTemplateFillsOnlyUntouchedDays() = runBlocking {
        val db = open()
        val plans = PlanRepositoryImpl(db) { day }
        val nextWeek = day.plusWeeks(1)
        plans.savePlan(DayPlan(nextWeek, DayType.SEDENTARY))
        plans.saveWeekDay(WeekDay(day.dayOfWeek, DayType.SPORT, yoga, listOf(pub(), pub(MealSlot.LUNCH))))

        // Oggi e le settimane dopo seguono il modello; ieri, il passato e i giorni decisi a mano no.
        assertEquals(yoga, plans.observePlan(day).first()?.sport)
        assertEquals(2, plans.mealsFor(day.plusWeeks(2)).size)
        assertEquals(DayType.SEDENTARY, plans.observePlan(nextWeek).first()?.type)
        assertTrue(plans.mealsFor(nextWeek).isEmpty())
        assertEquals(null, plans.observePlan(day.minusWeeks(1)).first())
        assertTrue(!plans.isDecided(day))

        // Togliere un solo pasto dal giorno lascia l'altro e lo sport, e non tocca il modello.
        plans.deleteMeal(plans.mealsFor(day).first { it.slot == MealSlot.DINNER })
        assertEquals(MealSlot.LUNCH, plans.mealsFor(day).single().slot)
        assertEquals(yoga, plans.observePlan(day).first()?.sport)
        assertTrue(plans.isDecided(day))
        assertEquals(2, plans.mealsFor(day.plusWeeks(2)).size)
        db.close()
    }

    @Test
    fun todayStaysInHistoryWhenTemplateChanges() = runBlocking {
        val db = open()
        val plans = PlanRepositoryImpl(db) { day }
        plans.saveWeekDay(WeekDay(day.dayOfWeek, DayType.SPORT, yoga, listOf(pub())))
        plans.materializeToday()
        // Il modello cambia lo stesso giorno: oggi, mai toccato, lo segue.
        plans.saveWeekDay(WeekDay(day.dayOfWeek, DayType.SEDENTARY, null, listOf(pub(MealSlot.LUNCH))))
        plans.materializeToday()
        assertEquals(DayType.SEDENTARY, plans.observePlan(day).first()?.type)
        // Dal giorno dopo quella giornata è storia: svuotare il modello non la cancella.
        val later = PlanRepositoryImpl(db) { day.plusDays(1) }
        later.saveWeekDay(WeekDay(day.dayOfWeek))
        assertEquals(DayType.SEDENTARY, later.observePlan(day).first()?.type)
        assertEquals(null, later.observePlan(day.plusWeeks(1)).first())
        // Confermare un pasto mai salvato di persona lo porta nel diario una volta sola.
        val meal = later.mealsFor(day).single()
        repeat(2) { later.confirmMeal(meal) }
        assertEquals(1, DiaryRepositoryImpl(db).observeDay(day).first().size)
        db.close()
    }

    @Test
    fun templateMealConfirmedOnce() = runBlocking {
        val db = open()
        val plans = PlanRepositoryImpl(db) { day }
        plans.saveWeekDay(WeekDay(day.dayOfWeek, meals = listOf(pub())))
        val meal = plans.mealsFor(day).single()
        assertTrue(meal.id < 0)
        repeat(2) { plans.confirmMeal(meal) }
        assertEquals(1, DiaryRepositoryImpl(db).observeDay(day).first().size)
        assertTrue(plans.mealsFor(day).isEmpty())
        db.close()
    }

    @Test
    fun shoppingListMatchesMenu() = runBlocking {
        val c = AppContainer(context, open())
        c.foodRepository.seedMissing()
        c.profileRepository.saveProfile(UserProfile(Sex.MALE, 38, 178.0, 85.0, null, ActivityLevel.LIGHT, Goal.LOSS, -300))
        val from = LocalDate.now().plusDays(1)
        val list = ShoppingList.merge(c.menuBuilder.ingredientsFor(from, 3))
        val again = ShoppingList.merge(
            (0L..2L).flatMap { c.menuBuilder.forDay(c.dailySummary(from.plusDays(it)).first()!!) }.flatMap { it.items },
        )
        assertTrue(list.isNotEmpty())
        assertEquals(list, again)
        list.keys.forEach { assertTrue(it, ShoppingList.aisle(it) != Aisle.OTHER) }
        c.shoppingRepository.addCustom("Caffè")
        repeat(2) { c.shoppingRepository.replaceGenerated(list) }
        assertEquals(list.size + 1, c.shoppingRepository.observe().first().size)
        c.database.close()
    }

    @Test
    fun plannedMealMovesToDiaryOnce() = runBlocking {
        val db = open()
        val plans = PlanRepositoryImpl(db)
        val kind = EatingOut.PIZZERIA
        plans.saveMeal(PlannedMeal(0, day, MealSlot.DINNER, kind, kind.label, kind.macros))
        val saved = plans.mealsFor(day).single()
        assertEquals(kind, saved.kind)
        plans.confirmMeal(saved)
        plans.confirmMeal(saved)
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

    private companion object {
        val V4_TABLES = listOf("week_days", "week_meals", "menu_picks", "shopping_items", "holidays")
        const val V3_SETTINGS = "`id` INTEGER NOT NULL, `glassMl` INTEGER NOT NULL, `waterRemindersEnabled` INTEGER NOT NULL, " +
            "`waterIntervalMin` INTEGER NOT NULL, `waterStartHour` INTEGER NOT NULL, `waterEndHour` INTEGER NOT NULL, PRIMARY KEY(`id`)"
        const val V3_PLANS = "`epochDay` INTEGER NOT NULL, `type` TEXT NOT NULL, `sportType` TEXT, `sportIntensity` TEXT, " +
            "`sportMinutes` INTEGER, `sportKcal` REAL, PRIMARY KEY(`epochDay`)"

        /** Ricrea una tabella con le colonne della versione 3, tenendo le righe. */
        fun SupportSQLiteDatabase.downgrade(table: String, columns: String) {
            val names = Regex("`(\\w+)` [A-Z]").findAll(columns).joinToString { it.groupValues[1] }
            execSQL("CREATE TABLE old_copy ($columns)")
            execSQL("INSERT INTO old_copy ($names) SELECT $names FROM $table")
            execSQL("DROP TABLE $table")
            execSQL("ALTER TABLE old_copy RENAME TO $table")
        }
    }
}
