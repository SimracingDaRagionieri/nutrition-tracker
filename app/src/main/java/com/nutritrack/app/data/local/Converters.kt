package com.nutritrack.app.data.local

import androidx.room.TypeConverter
import com.nutritrack.app.domain.model.ActivityLevel
import com.nutritrack.app.domain.model.ActivitySource
import com.nutritrack.app.domain.model.Goal
import com.nutritrack.app.domain.model.Intensity
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.Sex
import com.nutritrack.app.domain.model.SportType

class Converters {
    @TypeConverter fun sexToString(v: Sex): String = v.name
    @TypeConverter fun stringToSex(v: String): Sex = Sex.valueOf(v)

    @TypeConverter fun levelToString(v: ActivityLevel): String = v.name
    @TypeConverter fun stringToLevel(v: String): ActivityLevel = ActivityLevel.valueOf(v)

    @TypeConverter fun goalToString(v: Goal): String = v.name
    @TypeConverter fun stringToGoal(v: String): Goal = Goal.valueOf(v)

    @TypeConverter fun slotToString(v: MealSlot): String = v.name
    @TypeConverter fun stringToSlot(v: String): MealSlot = MealSlot.valueOf(v)

    @TypeConverter fun intensityToString(v: Intensity): String = v.name
    @TypeConverter fun stringToIntensity(v: String): Intensity = Intensity.valueOf(v)

    @TypeConverter fun sportToString(v: SportType): String = v.name
    @TypeConverter fun stringToSport(v: String): SportType = SportType.valueOf(v)

    @TypeConverter fun sourceToString(v: ActivitySource): String = v.name
    @TypeConverter fun stringToSource(v: String): ActivitySource = ActivitySource.valueOf(v)
}
