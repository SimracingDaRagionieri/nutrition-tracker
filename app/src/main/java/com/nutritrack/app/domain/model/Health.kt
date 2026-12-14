package com.nutritrack.app.domain.model

/**
 * Condizioni particolari. L'app fornisce solo indicazioni generali basate sulle linee guida
 * per la popolazione (EFSA/LARN, OMS): non sostituisce in alcun modo il medico.
 */
enum class PregnancyStatus(
    val label: String,
    /** Kcal aggiuntive giornaliere (IOM/EFSA). */
    val extraKcal: Int,
    /** Proteine aggiuntive in g/giorno (EFSA). */
    val extraProteinG: Int,
    /** Acqua aggiuntiva in ml/giorno (EFSA). */
    val extraWaterMl: Int,
) {
    NONE("No", 0, 0, 0),
    TRIMESTER_1("Gravidanza · 1° trimestre", 0, 1, 300),
    TRIMESTER_2("Gravidanza · 2° trimestre", 340, 9, 300),
    TRIMESTER_3("Gravidanza · 3° trimestre", 452, 28, 300),
    BREASTFEEDING("Allattamento", 330, 19, 700);

    val isPregnant: Boolean get() = this == TRIMESTER_1 || this == TRIMESTER_2 || this == TRIMESTER_3
    val isActive: Boolean get() = this != NONE
}

enum class DiabetesType(val label: String) {
    NONE("No"),
    TYPE_1("Tipo 1"),
    TYPE_2("Tipo 2"),
    GESTATIONAL("Gestazionale"),
}

/** I 14 allergeni del Reg. UE 1169/2011, con i tag usati da Open Food Facts. */
enum class Allergen(val label: String, val offTags: List<String>) {
    GLUTEN("Glutine", listOf("en:gluten", "en:wheat", "en:barley", "en:rye", "en:oats", "en:spelt", "en:kamut")),
    MILK("Latte / lattosio", listOf("en:milk", "en:lactose")),
    EGGS("Uova", listOf("en:eggs", "en:egg")),
    NUTS("Frutta a guscio", listOf("en:nuts", "en:almonds", "en:hazelnuts", "en:walnuts", "en:cashew-nuts", "en:pistachio-nuts")),
    PEANUTS("Arachidi", listOf("en:peanuts")),
    SOY("Soia", listOf("en:soybeans", "en:soy")),
    FISH("Pesce", listOf("en:fish")),
    CRUSTACEANS("Crostacei", listOf("en:crustaceans")),
    MOLLUSCS("Molluschi", listOf("en:molluscs")),
    SESAME("Sesamo", listOf("en:sesame-seeds", "en:sesame")),
    CELERY("Sedano", listOf("en:celery")),
    MUSTARD("Senape", listOf("en:mustard")),
    SULPHITES("Solfiti", listOf("en:sulphur-dioxide-and-sulphites", "en:sulphites")),
    LUPIN("Lupini", listOf("en:lupin"));

    companion object {
        fun fromOffTags(tags: Collection<String>): Set<Allergen> {
            val t = tags.map { it.lowercase() }.toSet()
            return entries.filter { a -> a.offTags.any { it in t } }.toSet()
        }

        fun decode(csv: String?): Set<Allergen>? =
            csv?.split(',')?.mapNotNull { n -> entries.firstOrNull { it.name == n.trim() } }?.toSet()

        fun encode(set: Set<Allergen>?): String? = set?.sortedBy { it.ordinal }?.joinToString(",") { it.name }
    }
}

data class HealthConditions(
    val pregnancy: PregnancyStatus = PregnancyStatus.NONE,
    val diabetes: DiabetesType = DiabetesType.NONE,
    val hypertension: Boolean = false,
    val kidneyDisease: Boolean = false,
    val allergens: Set<Allergen> = emptySet(),
) {
    val hasDiabetes: Boolean get() = diabetes != DiabetesType.NONE
    val limitSalt: Boolean get() = hypertension || kidneyDisease
    val any: Boolean get() = pregnancy.isActive || hasDiabetes || hypertension || kidneyDisease || allergens.isNotEmpty()

    /** Etichette brevi per riepiloghi ed esportazione. */
    fun labels(): List<String> = buildList {
        if (pregnancy.isActive) add(pregnancy.label)
        if (hasDiabetes) add("Diabete ${diabetes.label.lowercase()}")
        if (hypertension) add("Ipertensione")
        if (kidneyDisease) add("Malattia renale")
        if (allergens.isNotEmpty()) add("Allergie/intolleranze: " + allergens.joinToString { it.label.lowercase() })
    }
}

/** Avvisi di sicurezza alimentare in gravidanza (indicazioni generali ISS/Ministero della Salute). */
object PregnancyFoodSafety {
    private val risky = listOf(
        "prosciutto crudo" to "salumi crudi: rischio toxoplasmosi",
        "salame" to "salumi crudi: rischio toxoplasmosi",
        "speck" to "salumi crudi: rischio toxoplasmosi",
        "bresaola" to "carne cruda stagionata: rischio toxoplasmosi",
        "coppa" to "salumi crudi: rischio toxoplasmosi",
        "carpaccio" to "carne cruda: rischio toxoplasmosi",
        "tartare" to "carne o pesce crudi",
        "sushi" to "pesce crudo: rischio anisakis e listeria",
        "sashimi" to "pesce crudo: rischio anisakis e listeria",
        "salmone affumicato" to "pesce affumicato: rischio listeria",
        "pesce spada" to "pesce grande: mercurio",
        "tonno fresco" to "pesce grande: mercurio, da limitare",
        "gorgonzola" to "formaggio molle: rischio listeria",
        "brie" to "formaggio a crosta fiorita: rischio listeria",
        "camembert" to "formaggio a crosta fiorita: rischio listeria",
        "latte crudo" to "latte non pastorizzato: rischio listeria",
        "vino" to "alcol: da evitare del tutto in gravidanza",
        "birra" to "alcol: da evitare del tutto in gravidanza",
        "spritz" to "alcol: da evitare del tutto in gravidanza",
        "liquore" to "alcol: da evitare del tutto in gravidanza",
        "amaro" to "alcol: da evitare del tutto in gravidanza",
        "tiramis" to "possibile uovo crudo",
        "maionese fatta in casa" to "uovo crudo",
        "energy drink" to "caffeina elevata",
    )

    fun warningFor(name: String): String? {
        val n = name.lowercase()
        return risky.firstOrNull { n.contains(it.first) }?.second
    }

    val tips: List<String> = listOf(
        "Niente alcol: nessuna quantità è considerata sicura.",
        "Evita carne e pesce crudi o poco cotti, salumi crudi, sushi e frutti di mare crudi.",
        "Evita latte crudo e formaggi molli non pastorizzati (es. brie, gorgonzola).",
        "Lava bene frutta e verdura crude; uova sempre ben cotte.",
        "Caffeina entro 200 mg al giorno (circa 2 caffè).",
        "Limita il pesce grande (pesce spada, tonno fresco) per il mercurio.",
        "Acido folico, iodio e ferro: integra solo come indicato dal tuo medico o ginecologo.",
    )

    val breastfeedingTips: List<String> = listOf(
        "Evita l'alcol, o attendi almeno 2-3 ore prima della poppata.",
        "Bevi a sufficienza: in allattamento servono circa 700 ml in più al giorno.",
        "Caffeina entro 200 mg al giorno.",
        "Non fare diete ipocaloriche senza il parere del medico.",
    )
}
