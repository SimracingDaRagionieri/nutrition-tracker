package com.nutritrack.app.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nutritrack.app.di.AppContainer
import com.nutritrack.app.domain.engine.NutritionCalculator
import com.nutritrack.app.domain.model.ActivityLevel
import com.nutritrack.app.domain.model.Goal
import com.nutritrack.app.domain.model.HealthConditions
import com.nutritrack.app.domain.model.PregnancyStatus
import com.nutritrack.app.domain.model.NutritionTargets
import com.nutritrack.app.domain.model.Sex
import com.nutritrack.app.domain.model.TargetOverrides
import com.nutritrack.app.domain.model.UserProfile
import com.nutritrack.app.util.toDoubleSafe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ProfileForm(
    val sex: Sex = Sex.MALE,
    val age: String = "",
    val height: String = "",
    val weight: String = "",
    val bodyFat: String = "",
    val activityLevel: ActivityLevel = ActivityLevel.LIGHT,
    val goal: Goal = Goal.LOSS,
    val adjustment: Int = Goal.LOSS.defaultAdjustment,
    val overrides: TargetOverrides = TargetOverrides(),
    val healthConnectEnabled: Boolean = false,
    val conditions: HealthConditions = HealthConditions(),
    val targetWeight: String = "",
    val disclaimerAccepted: Boolean = false,
    val loaded: Boolean = false,
    val isNew: Boolean = true,
) {
    fun toProfile(): UserProfile? {
        val a = age.toIntOrNull()?.takeIf { it in 14..100 } ?: return null
        val h = height.toDoubleSafe()?.takeIf { it in 120.0..230.0 } ?: return null
        val w = weight.toDoubleSafe()?.takeIf { it in 30.0..300.0 } ?: return null
        val bf = bodyFat.toDoubleSafe()?.takeIf { it in 3.0..70.0 }
        val cond = if (sex == Sex.MALE) conditions.copy(pregnancy = PregnancyStatus.NONE) else conditions
        return UserProfile(
            sex, a, h, w, bf, activityLevel, goal, adjustment, overrides, healthConnectEnabled,
            conditions = cond,
            targetWeightKg = targetWeight.toDoubleSafe()?.takeIf { it in 30.0..300.0 },
            disclaimerAccepted = disclaimerAccepted,
        )
    }

    val errors: List<String>
        get() = buildList {
            if (age.toIntOrNull()?.let { it in 14..100 } != true) add("Età tra 14 e 100 anni")
            if (height.toDoubleSafe()?.let { it in 120.0..230.0 } != true) add("Altezza tra 120 e 230 cm")
            if (weight.toDoubleSafe()?.let { it in 30.0..300.0 } != true) add("Peso tra 30 e 300 kg")
            if (bodyFat.isNotBlank() && bodyFat.toDoubleSafe()?.let { it in 3.0..70.0 } != true) add("Massa grassa tra 3 e 70%")
        }
}

class ProfileViewModel(private val c: AppContainer) : ViewModel() {
    private val _form = MutableStateFlow(ProfileForm())
    val form: StateFlow<ProfileForm> = _form.asStateFlow()

    init {
        viewModelScope.launch {
            val p = c.profileRepository.getProfile()
            _form.value = if (p == null) {
                ProfileForm(loaded = true)
            } else {
                ProfileForm(
                    sex = p.sex, age = p.age.toString(), height = fmt(p.heightCm), weight = fmt(p.weightKg),
                    bodyFat = p.bodyFatPct?.let { fmt(it) } ?: "", activityLevel = p.activityLevel, goal = p.goal,
                    adjustment = p.goalAdjustmentKcal, overrides = p.overrides,
                    healthConnectEnabled = p.healthConnectEnabled, conditions = p.conditions,
                    targetWeight = p.targetWeightKg?.let { fmt(it) } ?: "", disclaimerAccepted = p.disclaimerAccepted,
                    loaded = true, isNew = false,
                )
            }
        }
    }

    private fun fmt(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()

    fun update(transform: (ProfileForm) -> ProfileForm) = _form.update(transform)

    fun setGoal(goal: Goal) = _form.update {
        it.copy(goal = goal, adjustment = if (it.adjustment in goal.adjustments) it.adjustment else goal.defaultAdjustment)
    }

    fun updateConditions(transform: (HealthConditions) -> HealthConditions) =
        _form.update { it.copy(conditions = transform(it.conditions)) }

    fun preview(): NutritionTargets? = _form.value.toProfile()?.let { NutritionCalculator.computeTargets(it) }

    fun save(onDone: () -> Unit) {
        val profile = _form.value.toProfile() ?: return
        viewModelScope.launch {
            val isNew = _form.value.isNew
            c.profileRepository.saveProfile(profile)
            if (isNew) {
                // Prima pesata registrata automaticamente: il grafico del peso parte da oggi.
                c.bodyRepository.addWeight(LocalDate.now(), profile.weightKg)
            }
            onDone()
        }
    }
}
