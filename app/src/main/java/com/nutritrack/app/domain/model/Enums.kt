package com.nutritrack.app.domain.model

enum class Sex(val label: String) { MALE("Uomo"), FEMALE("Donna") }

enum class ActivityLevel(
    val label: String,
    val description: String,
    val factor: Double,
    /** Passi giornalieri già "inclusi" nel fattore di attività: servono per la logica anti-doppio conteggio. */
    val baselineSteps: Int,
) {
    SEDENTARY("Sedentario", "Lavoro d'ufficio, poco movimento", 1.2, 4000),
    LIGHT("Leggermente attivo", "In piedi parte della giornata, camminate brevi", 1.375, 6500),
    MODERATE("Moderatamente attivo", "Lavoro dinamico o molto cammino", 1.55, 9000),
    VERY("Molto attivo", "Lavoro fisico pesante", 1.725, 12000),
}

enum class Goal(
    val label: String,
    val description: String,
    /** Varianti di aggiustamento calorico selezionabili (kcal/giorno). */
    val adjustments: List<Int>,
    /** Proteine in g per kg di peso di riferimento. */
    val proteinPerKg: Double,
    /** Grassi in g per kg di peso di riferimento. */
    val fatPerKg: Double,
) {
    LOSS("Dimagrimento graduale", "Deficit moderato per perdere grasso preservando la massa magra", listOf(-300, -500), 2.0, 0.8),
    RECOMP("Ricomposizione / Asciugarsi", "Leggero deficit con quota proteica alta", listOf(-200), 2.2, 0.8),
    MAINTAIN("Mantenimento", "Normocalorica", listOf(0), 1.8, 1.0),
    BULK("Massa / Surplus pulito", "Surplus controllato per costruire muscolo", listOf(250, 400), 1.8, 1.0);

    val defaultAdjustment: Int get() = adjustments.first()
}

enum class MealSlot(val label: String, val defaultHour: Int, val defaultMinute: Int) {
    BREAKFAST("Colazione", 9, 0),
    MORNING_SNACK("Spuntino mattina", 11, 0),
    LUNCH("Pranzo", 13, 30),
    AFTERNOON_SNACK("Spuntino pomeriggio", 17, 0),
    DINNER("Cena", 21, 0),
    EXTRA("Extra", 22, 30),
}

enum class Intensity(val label: String) { LOW("Bassa"), MODERATE("Media"), HIGH("Alta") }

enum class SportType(
    val label: String,
    val metLow: Double,
    val metModerate: Double,
    val metHigh: Double,
    /** Passi stimati al minuto (per sottrarli dai passi Health Connect ed evitare doppi conteggi). */
    val stepsPerMinute: Int,
) {
    FUNCTIONAL("Funzionale / CrossFit", 5.0, 8.0, 11.0, 30),
    WEIGHTS("Pesi", 3.5, 5.0, 6.0, 10),
    RUNNING("Corsa", 7.0, 9.8, 11.8, 160),
    CYCLING("Ciclismo", 5.8, 8.0, 10.0, 0),
    WALKING("Camminata", 2.8, 3.5, 5.0, 105),
    SWIMMING("Nuoto", 5.8, 8.3, 10.0, 0),
    TEAM_SPORT("Sport di squadra", 5.0, 7.0, 9.0, 90),
    HIIT("HIIT", 6.0, 8.0, 10.0, 40),
    YOGA("Yoga / Mobilità", 2.3, 3.0, 4.0, 0),
    OTHER("Altro", 4.0, 6.0, 8.0, 0);

    fun met(intensity: Intensity): Double = when (intensity) {
        Intensity.LOW -> metLow
        Intensity.MODERATE -> metModerate
        Intensity.HIGH -> metHigh
    }
}

enum class ActivitySource { MET, MANUAL }

enum class EnergyStatus(val label: String) {
    DEFICIT("Deficit"),
    ON_TARGET("In target"),
    SURPLUS("Surplus"),
}
