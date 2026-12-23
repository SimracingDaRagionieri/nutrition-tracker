package com.nutritrack.app.widget

import android.app.Application
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.nutritrack.app.R
import com.nutritrack.app.domain.model.ActivityLevel
import com.nutritrack.app.domain.model.EatingOut
import com.nutritrack.app.domain.model.Goal
import com.nutritrack.app.domain.model.PlannedMeal
import com.nutritrack.app.domain.model.Sex
import com.nutritrack.app.domain.model.UserProfile
import com.nutritrack.app.domain.usecase.DailySummaryUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class TodayWidgetTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 12, 23)
    private val profile = UserProfile(Sex.MALE, 38, 178.0, 85.0, null, ActivityLevel.LIGHT, Goal.LOSS, -300)

    private fun content() = TodayWidget.content(
        DailySummaryUseCase.build(
            today, profile, emptyList(), emptyList(), 300, null, null,
            listOf(EatingOut.PIZZERIA.let { PlannedMeal(1, today, it.defaultSlot, it, it.label, it.macros) }), today = today,
        ),
        "Pranzo: Insalatona di pollo", 150, 13,
    )

    private fun render(c: WidgetContent?, height: Int): View =
        TodayWidget.build(context, c, height).apply(context, FrameLayout(context))

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()

    @Test
    fun showsWhatIsLeftAfterDinnerOut() {
        val c = content()
        val v = render(c, 220)
        assertEquals("594 kcal restano", v.text(R.id.widget_main))
        assertEquals("Già in conto: Pizzeria", v.text(R.id.widget_sub))
        assertEquals("+150 ml", v.text(R.id.widget_water))
        assertEquals("Pranzo: Insalatona di pollo", v.text(R.id.widget_menu))
        assertEquals(View.VISIBLE, v.findViewById<View>(R.id.widget_macros).visibility)
    }

    @Test
    fun adaptsToHeightAndMissingProfile() {
        assertEquals(View.GONE, render(content(), 140).findViewById<View>(R.id.widget_macros).visibility)
        assertEquals("594 kcal restano", render(content(), 60).text(R.id.widget_main))
        listOf(60, 140, 220).forEach { assertTrue(render(null, it).text(R.id.widget_sub).startsWith("Apri l'app")) }
    }
}
