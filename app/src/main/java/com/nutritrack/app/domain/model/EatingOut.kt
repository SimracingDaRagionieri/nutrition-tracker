package com.nutritrack.app.domain.model

import com.nutritrack.app.domain.model.Allergen.CELERY
import com.nutritrack.app.domain.model.Allergen.CRUSTACEANS
import com.nutritrack.app.domain.model.Allergen.EGGS
import com.nutritrack.app.domain.model.Allergen.FISH
import com.nutritrack.app.domain.model.Allergen.GLUTEN
import com.nutritrack.app.domain.model.Allergen.MILK
import com.nutritrack.app.domain.model.Allergen.MOLLUSCS
import com.nutritrack.app.domain.model.Allergen.MUSTARD
import com.nutritrack.app.domain.model.Allergen.NUTS
import com.nutritrack.app.domain.model.Allergen.PEANUTS
import com.nutritrack.app.domain.model.Allergen.SESAME
import com.nutritrack.app.domain.model.Allergen.SOY
import com.nutritrack.app.domain.model.Allergen.SULPHITES

/**
 * Pasti fuori casa generici. Sono stime volutamente alte (porzioni da locale, condimenti, bevande):
 * meglio trovarsi con qualche caloria in più a fine giornata che il contrario.
 * L'alcol conta nelle kcal (7 kcal/g) ma non nei macro.
 */
enum class EatingOut(
    val label: String,
    val includes: String,
    val macros: MacroTotals,
    val alcoholG: Double,
    val defaultSlot: MealSlot,
    /** Allergeni che si incontrano quasi sempre in questo tipo di locale. */
    val likelyAllergens: Set<Allergen>,
    val pregnancyNote: String? = null,
) {
    RESTAURANT(
        "Cena fuori", "Antipasto, un piatto, dolce e vino",
        m(1650, 65, 140, 75, 10, 35, 6.0), 20.0, MealSlot.DINNER, setOf(GLUTEN, MILK, EGGS, SULPHITES), ALCOHOL,
    ),
    LUNCH_OUT(
        "Pranzo fuori", "Primo o secondo con contorno e pane",
        m(950, 42, 110, 38, 9, 12, 4.0), 0.0, MealSlot.LUNCH, setOf(GLUTEN, MILK),
    ),
    PIZZERIA(
        "Pizzeria", "Pizza farcita, qualcosa di fritto e una birra",
        m(1550, 50, 175, 58, 11, 18, 8.0), 16.0, MealSlot.DINNER, setOf(GLUTEN, MILK), ALCOHOL,
    ),
    PIZZA_ONLY(
        "Solo pizza", "Una pizza intera, acqua",
        m(1000, 38, 130, 36, 8, 10, 6.0), 0.0, MealSlot.DINNER, setOf(GLUTEN, MILK),
    ),
    PUB(
        "Birreria", "Hamburger, patatine e due birre medie",
        m(1750, 55, 165, 72, 11, 18, 6.0), 32.0, MealSlot.DINNER, setOf(GLUTEN, MILK, EGGS, SESAME, MUSTARD), ALCOHOL,
    ),
    AYCE_JAPAN(
        "All you can eat giapponese", "Roll, nigiri, fritti e ravioli senza contare",
        m(2000, 95, 245, 68, 10, 40, 10.0), 0.0, MealSlot.DINNER,
        setOf(FISH, CRUSTACEANS, MOLLUSCS, SOY, SESAME, GLUTEN, EGGS, MILK),
        "pesce crudo: rischio anisakis e listeria, scegli solo piatti cotti",
    ),
    SUSHI(
        "Sushi alla carta", "Un paio di roll e nigiri",
        m(1000, 48, 135, 28, 6, 22, 6.0), 0.0, MealSlot.DINNER, setOf(FISH, CRUSTACEANS, SOY, SESAME, GLUTEN),
        "pesce crudo: rischio anisakis e listeria, scegli solo piatti cotti",
    ),
    CHINESE(
        "Cinese", "Ravioli, riso o spaghetti e un secondo",
        m(1400, 55, 165, 58, 9, 30, 9.0), 0.0, MealSlot.DINNER,
        setOf(SOY, GLUTEN, SESAME, EGGS, CRUSTACEANS, PEANUTS),
    ),
    INDIAN(
        "Indiano", "Curry, riso e pane naan",
        m(1400, 55, 140, 68, 14, 18, 6.0), 0.0, MealSlot.DINNER, setOf(MILK, GLUTEN, NUTS),
    ),
    MEXICAN(
        "Messicano", "Nachos, burrito o fajitas e una birra",
        m(1500, 60, 150, 65, 18, 15, 7.0), 12.0, MealSlot.DINNER, setOf(GLUTEN, MILK), ALCOHOL,
    ),
    GRILL(
        "Grigliata / braceria", "Carne mista, contorno, pane e vino",
        m(1700, 110, 90, 85, 8, 10, 7.0), 20.0, MealSlot.DINNER, setOf(GLUTEN, SULPHITES),
        "alcol da evitare e carne sempre ben cotta",
    ),
    SEAFOOD(
        "Ristorante di pesce", "Antipasto, primo o fritto, vino",
        m(1400, 75, 115, 60, 7, 12, 7.0), 14.0, MealSlot.DINNER,
        setOf(FISH, CRUSTACEANS, MOLLUSCS, GLUTEN, SULPHITES), "alcol, pesce e frutti di mare crudi da evitare",
    ),
    FAST_FOOD(
        "Fast food", "Menù grande con patatine e bibita",
        m(1250, 42, 145, 55, 10, 45, 4.5), 0.0, MealSlot.LUNCH, setOf(GLUTEN, MILK, SESAME, EGGS, MUSTARD),
    ),
    KEBAB(
        "Kebab", "Piadina o panino farcito e patatine",
        m(1100, 50, 105, 52, 8, 10, 5.5), 0.0, MealSlot.DINNER, setOf(GLUTEN, MILK, SESAME),
    ),
    POKE(
        "Poke", "Bowl grande con salse e topping",
        m(800, 38, 95, 29, 8, 16, 4.5), 0.0, MealSlot.LUNCH, setOf(FISH, SOY, SESAME, GLUTEN),
        "pesce crudo: chiedi una base cotta",
    ),
    SANDWICH(
        "Panino / piadina al bar", "Farcito con salumi o formaggio",
        m(700, 30, 75, 31, 5, 7, 4.0), 0.0, MealSlot.LUNCH, setOf(GLUTEN, MILK), "attenzione ai salumi crudi",
    ),
    APERITIVO(
        "Aperitivo / apericena", "Due drink e buffet o taglieri",
        m(1000, 28, 85, 42, 5, 30, 5.0), 24.0, MealSlot.DINNER, setOf(GLUTEN, MILK, NUTS, SULPHITES),
        "alcol e salumi crudi da evitare",
    ),
    DRINKS(
        "Serata cocktail", "Due cocktail",
        m(450, 0, 45, 0, 0, 45, 0.1), 38.0, MealSlot.EXTRA, setOf(SULPHITES), ALCOHOL,
    ),
    BAR_BREAKFAST(
        "Colazione al bar", "Cappuccino e cornetto farcito",
        m(450, 11, 55, 20, 2, 27, 0.8), 0.0, MealSlot.BREAKFAST, setOf(GLUTEN, MILK, EGGS),
    ),
    BRUNCH(
        "Brunch", "Uova, pancake, pane e succo",
        m(1200, 48, 120, 58, 8, 45, 4.5), 0.0, MealSlot.LUNCH, setOf(GLUTEN, MILK, EGGS),
        "uova sempre ben cotte, niente salmone affumicato",
    ),
    ICE_CREAM(
        "Gelato / dolce", "Cono o coppa grande, fetta di torta",
        m(450, 8, 55, 22, 2, 45, 0.3), 0.0, MealSlot.AFTERNOON_SNACK, setOf(MILK, EGGS, NUTS, GLUTEN),
    ),
    CELEBRATION(
        "Pranzo di festa / cerimonia", "Più portate, dolce e brindisi",
        m(2500, 100, 240, 105, 15, 70, 10.0), 30.0, MealSlot.LUNCH,
        setOf(GLUTEN, MILK, EGGS, NUTS, FISH, CRUSTACEANS, SULPHITES), "alcol e cibi crudi da evitare",
    ),
    AYCE_ASIAN(
        "All you can eat asiatico", "Misto cinese, giapponese e thai, fritti compresi",
        m(2100, 95, 250, 76, 12, 45, 11.0), 0.0, MealSlot.DINNER,
        setOf(FISH, CRUSTACEANS, MOLLUSCS, SOY, SESAME, GLUTEN, EGGS, PEANUTS), "pesce crudo: rischio anisakis e listeria, scegli solo piatti cotti",
    ),
    AYCE_MEAT(
        "All you can eat di carne / churrascaria", "Carne a volontà, contorni e una birra",
        m(2100, 150, 90, 115, 9, 14, 9.0), 16.0, MealSlot.DINNER,
        setOf(GLUTEN, MILK), "alcol da evitare e carne sempre ben cotta",
    ),
    STEAKHOUSE(
        "Steakhouse", "Bistecca grande, patate, salse e una birra",
        m(1700, 95, 105, 88, 10, 14, 6.0), 16.0, MealSlot.DINNER,
        setOf(GLUTEN, MILK, EGGS, MUSTARD), "alcol da evitare e carne sempre ben cotta",
    ),
    BURGER(
        "Hamburgeria", "Burger gourmet, patatine e bibita",
        m(1500, 58, 145, 76, 10, 40, 5.5), 0.0, MealSlot.DINNER,
        setOf(GLUTEN, MILK, EGGS, SESAME, MUSTARD), "carne sempre ben cotta",
    ),
    TRATTORIA(
        "Trattoria / osteria", "Antipasto, primo abbondante, secondo e vino",
        m(1900, 80, 170, 82, 12, 20, 8.0), 24.0, MealSlot.DINNER,
        setOf(GLUTEN, MILK, EGGS, SULPHITES, CELERY), "alcol e salumi crudi da evitare",
    ),
    AGRITURISMO(
        "Agriturismo", "Menù fisso con antipasti, due primi, secondo e dolce",
        m(2400, 105, 215, 105, 16, 50, 10.0), 28.0, MealSlot.LUNCH,
        setOf(GLUTEN, MILK, EGGS, SULPHITES, CELERY), "alcol e salumi crudi da evitare",
    ),
    MOUNTAIN(
        "Rifugio / cucina di montagna", "Polenta, carne o formaggi, dolce e vino",
        m(1800, 75, 150, 86, 12, 25, 7.0), 18.0, MealSlot.LUNCH,
        setOf(GLUTEN, MILK, EGGS, SULPHITES), "alcol e formaggi non pastorizzati da evitare",
    ),
    WINE_BAR(
        "Enoteca / tagliere", "Salumi, formaggi, pane e due calici",
        m(1300, 50, 80, 68, 5, 8, 7.5), 28.0, MealSlot.DINNER,
        setOf(GLUTEN, MILK, SULPHITES), "alcol, salumi crudi e formaggi molli da evitare",
    ),
    TASTING(
        "Menù degustazione", "Molte portate piccole con abbinamento vini",
        m(2000, 85, 165, 85, 11, 45, 7.0), 32.0, MealSlot.DINNER,
        setOf(GLUTEN, MILK, EGGS, FISH, CRUSTACEANS, MOLLUSCS, NUTS, SULPHITES), "alcol e portate crude da evitare",
    ),
    PIZZA_SLICE(
        "Pizza al taglio", "Due tranci farciti",
        m(900, 34, 115, 33, 7, 9, 5.5), 0.0, MealSlot.LUNCH,
        setOf(GLUTEN, MILK),
    ),
    GOURMET_PIZZA_AYCE(
        "Giropizza", "Pizza a volontà e una birra",
        m(2100, 72, 250, 72, 15, 24, 11.0), 16.0, MealSlot.DINNER,
        setOf(GLUTEN, MILK), ALCOHOL,
    ),
    RAMEN(
        "Ramen / noodles", "Ramen ricco e gyoza",
        m(1200, 55, 130, 50, 8, 14, 10.0), 0.0, MealSlot.DINNER,
        setOf(GLUTEN, SOY, EGGS, SESAME), "uova sempre ben cotte",
    ),
    THAI(
        "Thai / vietnamita", "Pad thai o curry, riso e involtini",
        m(1350, 52, 155, 58, 9, 32, 7.5), 0.0, MealSlot.DINNER,
        setOf(PEANUTS, FISH, CRUSTACEANS, SOY, GLUTEN, EGGS),
    ),
    KOREAN(
        "Coreano / barbecue", "Carne alla griglia, riso, kimchi e una birra",
        m(1600, 85, 140, 70, 11, 28, 9.0), 12.0, MealSlot.DINNER,
        setOf(SOY, SESAME, GLUTEN, EGGS), "alcol da evitare e carne sempre ben cotta",
    ),
    GREEK(
        "Greco", "Pita gyros o souvlaki, tzatziki, feta e patate",
        m(1400, 62, 115, 76, 11, 14, 7.0), 0.0, MealSlot.DINNER,
        setOf(GLUTEN, MILK, SESAME),
    ),
    MIDDLE_EAST(
        "Libanese / mediorientale", "Mezze, hummus, falafel e carne",
        m(1400, 55, 130, 72, 20, 14, 6.5), 0.0, MealSlot.DINNER,
        setOf(SESAME, GLUTEN, MILK, NUTS),
    ),
    SPANISH(
        "Spagnolo / tapas", "Tapas, paella e sangria",
        m(1700, 68, 165, 74, 11, 28, 7.5), 16.0, MealSlot.DINNER,
        setOf(GLUTEN, CRUSTACEANS, MOLLUSCS, FISH, EGGS, MILK, SULPHITES), "alcol, salumi e pesce crudi da evitare",
    ),
    PERUVIAN(
        "Peruviano / fusion", "Ceviche, piatto principale e un cocktail",
        m(1450, 68, 145, 56, 10, 25, 7.0), 14.0, MealSlot.DINNER,
        setOf(FISH, CRUSTACEANS, MOLLUSCS, SOY, GLUTEN, SULPHITES), "alcol e pesce crudo da evitare",
    ),
    ETHIOPIAN(
        "Etiope / africano", "Zighinì con injera da condividere",
        m(1400, 65, 150, 58, 20, 12, 6.0), 0.0, MealSlot.DINNER,
        setOf(GLUTEN, MILK), "carne sempre ben cotta",
    ),
    AMERICAN(
        "Diner americano", "Ribs o burger, mac and cheese e bibita",
        m(1800, 75, 170, 90, 10, 50, 8.0), 0.0, MealSlot.DINNER,
        setOf(GLUTEN, MILK, EGGS, MUSTARD, CELERY),
    ),
    FRIED_CHICKEN(
        "Pollo fritto", "Secchiello, patatine e bibita",
        m(1400, 70, 130, 66, 8, 38, 6.5), 0.0, MealSlot.DINNER,
        setOf(GLUTEN, MILK, EGGS, MUSTARD),
    ),
    STREET_FOOD(
        "Street food / sagra", "Fritti, panino e una birra",
        m(1500, 50, 150, 68, 9, 16, 7.0), 14.0, MealSlot.DINNER,
        setOf(GLUTEN, MILK, EGGS), ALCOHOL,
    ),
    ROTISSERIE(
        "Rosticceria / tavola calda", "Lasagne o pollo con patate",
        m(1100, 55, 95, 56, 8, 10, 5.5), 0.0, MealSlot.LUNCH,
        setOf(GLUTEN, MILK, EGGS, CELERY),
    ),
    CANTEEN(
        "Mensa / self service", "Primo, secondo e contorno",
        m(1000, 48, 115, 38, 11, 14, 5.0), 0.0, MealSlot.LUNCH,
        setOf(GLUTEN, MILK, EGGS, CELERY),
    ),
    VEGGIE(
        "Vegetariano / vegano", "Antipasto, piatto principale e dolce",
        m(1200, 40, 140, 54, 20, 35, 4.5), 0.0, MealSlot.DINNER,
        setOf(GLUTEN, SOY, NUTS, SESAME, MILK),
    ),
    HOTEL_BUFFET(
        "Buffet hotel", "Colazione o cena a buffet, più giri",
        m(1500, 60, 160, 68, 12, 50, 6.0), 0.0, MealSlot.BREAKFAST,
        setOf(GLUTEN, MILK, EGGS, NUTS), "salumi crudi e uova poco cotte da evitare",
    ),
    FRIENDS(
        "Cena da amici", "Portate abbondanti, dolce e vino",
        m(1700, 65, 155, 78, 11, 40, 6.5), 20.0, MealSlot.DINNER,
        setOf(GLUTEN, MILK, EGGS, SULPHITES), ALCOHOL,
    ),
    BBQ_HOME(
        "Barbecue con amici", "Salsicce, costine, pane e birre",
        m(1900, 100, 115, 98, 8, 14, 8.0), 26.0, MealSlot.LUNCH,
        setOf(GLUTEN, MUSTARD, SULPHITES), "alcol da evitare e carne sempre ben cotta",
    ),
    CINEMA(
        "Cinema", "Popcorn grande e bibita",
        m(900, 10, 125, 40, 12, 60, 3.0), 0.0, MealSlot.EXTRA,
        setOf(MILK),
    ),
    PASTRY(
        "Pasticceria", "Due paste e una bevanda",
        m(650, 11, 80, 32, 2, 48, 0.8), 0.0, MealSlot.AFTERNOON_SNACK,
        setOf(GLUTEN, MILK, EGGS, NUTS),
    ),
    BEER_ONLY(
        "Birra con amici", "Due birre medie e stuzzichini",
        m(700, 10, 75, 18, 4, 6, 2.5), 32.0, MealSlot.EXTRA,
        setOf(GLUTEN, PEANUTS, NUTS), ALCOHOL,
    ),
    ;

    /** Avvisi in base alle condizioni dell'utente: (testo, grave). */
    fun warnings(c: HealthConditions): List<Pair<String, Boolean>> = buildList {
        val conflicts = likelyAllergens.intersect(c.allergens)
        if (conflicts.isNotEmpty()) {
            add("⚠ Di solito contiene: " + conflicts.joinToString { it.label.lowercase() } + ". Avvisa il locale." to true)
        }
        if (c.pregnancy.isActive && pregnancyNote != null) add("Gravidanza/allattamento: $pregnancyNote" to true)
        if (c.limitSalt && macros.salt >= 4.0) add("Molto salato: circa ${macros.salt.toInt()} g di sale" to false)
        if (c.hasDiabetes) {
            if (macros.carbs >= 100) add("Tanti carboidrati insieme: circa ${macros.carbs.toInt()} g" to false)
            if (alcoholG > 0) add("Alcol e terapia per il diabete: rischio di ipoglicemia, senti il diabetologo" to true)
        }
    }

    companion object {
        fun of(name: String?): EatingOut = entries.firstOrNull { it.name == name } ?: RESTAURANT
    }
}

private const val ALCOHOL = "alcol da evitare del tutto"

private fun m(kcal: Int, p: Int, c: Int, f: Int, fiber: Int, sugars: Int, salt: Double) = MacroTotals(
    kcal.toDouble(), p.toDouble(), c.toDouble(), f.toDouble(), fiber.toDouble(), sugars.toDouble(), salt,
)
