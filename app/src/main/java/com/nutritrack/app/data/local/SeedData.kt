package com.nutritrack.app.data.local

import com.nutritrack.app.data.local.entity.FoodEntity
import com.nutritrack.app.domain.model.Allergen
import com.nutritrack.app.domain.model.Allergen.CRUSTACEANS
import com.nutritrack.app.domain.model.Allergen.EGGS
import com.nutritrack.app.domain.model.Allergen.FISH
import com.nutritrack.app.domain.model.Allergen.GLUTEN
import com.nutritrack.app.domain.model.Allergen.MILK
import com.nutritrack.app.domain.model.Allergen.NUTS
import com.nutritrack.app.domain.model.Allergen.PEANUTS
import com.nutritrack.app.domain.model.Allergen.SESAME
import com.nutritrack.app.domain.model.Allergen.SOY

/**
 * Database alimenti di base (valori medi per 100 g, fonti: tabelle CREA / USDA arrotondate).
 * servingG = porzione tipica, usata per inserimento rapido e per i suggerimenti.
 */
object SeedData {
    /** Zuccheri (g), sale (g) e allergeni per 100 g degli alimenti di base. */
    data class Extra(val sugars: Double, val salt: Double, val allergens: Set<Allergen>)

    val extras: Map<String, Extra> = mapOf(
        "Petto di pollo (crudo)" to Extra(0.0, 0.2, emptySet()),
        "Fesa di tacchino (cruda)" to Extra(0.0, 0.2, emptySet()),
        "Manzo magro (crudo)" to Extra(0.0, 0.15, emptySet()),
        "Salmone (crudo)" to Extra(0.0, 0.1, setOf(FISH)),
        "Merluzzo (crudo)" to Extra(0.0, 0.2, setOf(FISH)),
        "Tonno al naturale (sgocciolato)" to Extra(0.0, 0.9, setOf(FISH)),
        "Uovo intero" to Extra(0.4, 0.35, setOf(EGGS)),
        "Albume d'uovo" to Extra(0.7, 0.45, setOf(EGGS)),
        "Bresaola" to Extra(0.0, 3.5, emptySet()),
        "Prosciutto crudo sgrassato" to Extra(0.0, 5.0, emptySet()),
        "Fiocchi di latte" to Extra(3.0, 0.9, setOf(MILK)),
        "Yogurt greco 0%" to Extra(4.0, 0.1, setOf(MILK)),
        "Skyr" to Extra(4.0, 0.1, setOf(MILK)),
        "Ricotta vaccina" to Extra(3.5, 0.2, setOf(MILK)),
        "Mozzarella light" to Extra(1.0, 0.6, setOf(MILK)),
        "Parmigiano Reggiano" to Extra(0.0, 1.6, setOf(MILK)),
        "Proteine whey (polvere)" to Extra(5.0, 0.4, setOf(MILK)),
        "Tofu" to Extra(0.6, 0.02, setOf(SOY)),
        "Latte parzialmente scremato" to Extra(5.0, 0.1, setOf(MILK)),
        "Pasta di semola (cruda)" to Extra(3.0, 0.01, setOf(GLUTEN)),
        "Pasta integrale (cruda)" to Extra(3.0, 0.01, setOf(GLUTEN)),
        "Riso basmati (crudo)" to Extra(0.2, 0.0, emptySet()),
        "Gallette di riso" to Extra(0.5, 0.1, emptySet()),
        "Pane integrale" to Extra(3.0, 1.2, setOf(GLUTEN)),
        "Fiocchi d'avena" to Extra(1.0, 0.0, setOf(GLUTEN)),
        "Patate (crude)" to Extra(0.8, 0.0, emptySet()),
        "Patate dolci (crude)" to Extra(4.2, 0.1, emptySet()),
        "Legumi misti lessati" to Extra(1.0, 0.0, emptySet()),
        "Ceci lessati" to Extra(1.0, 0.0, emptySet()),
        "Lenticchie lessate" to Extra(1.0, 0.0, emptySet()),
        "Banana" to Extra(12.0, 0.0, emptySet()),
        "Mela" to Extra(10.4, 0.0, emptySet()),
        "Frutti di bosco" to Extra(6.0, 0.0, emptySet()),
        "Arancia" to Extra(9.4, 0.0, emptySet()),
        "Kiwi" to Extra(9.0, 0.0, emptySet()),
        "Broccoli" to Extra(1.7, 0.08, emptySet()),
        "Spinaci" to Extra(0.4, 0.2, emptySet()),
        "Zucchine" to Extra(2.5, 0.0, emptySet()),
        "Insalata mista" to Extra(1.5, 0.05, emptySet()),
        "Pomodori" to Extra(2.6, 0.0, emptySet()),
        "Carote" to Extra(4.7, 0.2, emptySet()),
        "Olio extravergine d'oliva" to Extra(0.0, 0.0, emptySet()),
        "Mandorle" to Extra(4.4, 0.0, setOf(NUTS)),
        "Noci" to Extra(2.6, 0.0, setOf(NUTS)),
        "Burro d'arachidi 100%" to Extra(6.0, 0.0, setOf(PEANUTS)),
        "Avocado" to Extra(0.7, 0.0, emptySet()),
        "Cioccolato fondente 85%" to Extra(13.0, 0.0, setOf(MILK)),
        "Semi di chia" to Extra(0.0, 0.0, emptySet()),
        "Gamberi (sgusciati)" to Extra(0.0, 0.6, setOf(CRUSTACEANS)),
        "Orata (filetto crudo)" to Extra(0.0, 0.2, setOf(FISH)),
        "Feta" to Extra(1.5, 2.5, setOf(MILK)),
        "Hummus" to Extra(1.0, 1.1, setOf(SESAME)),
        "Piselli" to Extra(5.7, 0.0, emptySet()),
        "Fagioli cannellini lessati" to Extra(0.6, 0.0, emptySet()),
        "Couscous (crudo)" to Extra(2.0, 0.0, setOf(GLUTEN)),
        "Farro (crudo)" to Extra(2.5, 0.0, setOf(GLUTEN)),
        "Piadina integrale" to Extra(2.0, 1.4, setOf(GLUTEN)),
        "Passata di pomodoro" to Extra(4.5, 0.3, emptySet()),
        "Melanzane" to Extra(2.6, 0.0, emptySet()),
        "Peperoni" to Extra(4.2, 0.0, emptySet()),
        "Funghi champignon" to Extra(1.0, 0.0, emptySet()),
        "Fagiolini" to Extra(2.4, 0.0, emptySet()),
        "Miele" to Extra(80.0, 0.0, emptySet()),
        "Pera" to Extra(9.8, 0.0, emptySet()),
    )

    private fun f(name: String, kcal: Double, p: Double, c: Double, fat: Double, fib: Double, serving: Double?): FoodEntity {
        val e = extras[name]
        return FoodEntity(
            name = name, kcal100 = kcal, protein100 = p, carbs100 = c, fat100 = fat, fiber100 = fib,
            servingG = serving, isCustom = false,
            sugars100 = e?.sugars, salt100 = e?.salt, allergens = e?.let { Allergen.encode(it.allergens) },
        )
    }

    val foods: List<FoodEntity> = listOf(
        // Proteici
        f("Petto di pollo (crudo)", 100.0, 23.3, 0.0, 0.8, 0.0, 150.0),
        f("Fesa di tacchino (cruda)", 107.0, 24.0, 0.0, 1.2, 0.0, 150.0),
        f("Manzo magro (crudo)", 129.0, 21.3, 0.0, 5.0, 0.0, 150.0),
        f("Salmone (crudo)", 185.0, 20.0, 0.0, 12.0, 0.0, 150.0),
        f("Merluzzo (crudo)", 71.0, 17.0, 0.0, 0.3, 0.0, 200.0),
        f("Tonno al naturale (sgocciolato)", 103.0, 25.0, 0.0, 0.3, 0.0, 80.0),
        f("Uovo intero", 128.0, 12.4, 0.0, 8.7, 0.0, 60.0),
        f("Albume d'uovo", 43.0, 10.7, 0.0, 0.0, 0.0, 100.0),
        f("Bresaola", 151.0, 32.0, 0.0, 2.0, 0.0, 50.0),
        f("Prosciutto crudo sgrassato", 145.0, 28.0, 0.0, 3.5, 0.0, 50.0),
        f("Fiocchi di latte", 100.0, 12.0, 3.0, 4.5, 0.0, 150.0),
        f("Yogurt greco 0%", 57.0, 10.0, 4.0, 0.0, 0.0, 170.0),
        f("Skyr", 63.0, 11.0, 4.0, 0.2, 0.0, 150.0),
        f("Ricotta vaccina", 146.0, 8.8, 3.5, 10.9, 0.0, 100.0),
        f("Mozzarella light", 163.0, 20.0, 1.0, 9.0, 0.0, 100.0),
        f("Parmigiano Reggiano", 392.0, 33.0, 0.0, 28.0, 0.0, 20.0),
        f("Proteine whey (polvere)", 380.0, 78.0, 6.0, 5.0, 0.0, 30.0),
        f("Tofu", 76.0, 8.1, 1.9, 4.8, 0.3, 150.0),
        f("Latte parzialmente scremato", 46.0, 3.5, 5.0, 1.6, 0.0, 250.0),
        // Carboidrati
        f("Pasta di semola (cruda)", 353.0, 13.0, 71.0, 1.5, 3.0, 80.0),
        f("Pasta integrale (cruda)", 340.0, 13.4, 64.0, 2.5, 8.0, 80.0),
        f("Riso basmati (crudo)", 350.0, 8.0, 78.0, 0.6, 1.0, 80.0),
        f("Gallette di riso", 380.0, 8.0, 81.0, 3.0, 4.0, 10.0),
        f("Pane integrale", 243.0, 9.0, 45.0, 3.0, 7.0, 50.0),
        f("Fiocchi d'avena", 372.0, 13.0, 60.0, 7.0, 10.0, 40.0),
        f("Patate (crude)", 77.0, 2.0, 17.0, 0.1, 2.2, 200.0),
        f("Patate dolci (crude)", 86.0, 1.6, 20.0, 0.1, 3.0, 200.0),
        f("Legumi misti lessati", 110.0, 7.5, 17.0, 0.6, 6.5, 150.0),
        f("Ceci lessati", 120.0, 7.0, 19.0, 2.0, 6.0, 150.0),
        f("Lenticchie lessate", 92.0, 7.0, 15.0, 0.4, 7.0, 150.0),
        // Frutta e verdura
        f("Banana", 89.0, 1.1, 22.0, 0.3, 2.6, 120.0),
        f("Mela", 52.0, 0.3, 13.8, 0.2, 2.4, 180.0),
        f("Frutti di bosco", 45.0, 0.9, 9.0, 0.3, 5.0, 125.0),
        f("Arancia", 47.0, 0.9, 11.8, 0.1, 2.4, 180.0),
        f("Kiwi", 61.0, 1.1, 14.7, 0.5, 3.0, 80.0),
        f("Broccoli", 34.0, 2.8, 6.6, 0.4, 2.6, 200.0),
        f("Spinaci", 23.0, 2.9, 3.6, 0.4, 2.2, 200.0),
        f("Zucchine", 17.0, 1.2, 3.1, 0.3, 1.0, 200.0),
        f("Insalata mista", 18.0, 1.5, 2.5, 0.2, 1.8, 100.0),
        f("Pomodori", 18.0, 0.9, 3.9, 0.2, 1.2, 150.0),
        f("Carote", 41.0, 0.9, 9.6, 0.2, 2.8, 100.0),
        // Grassi
        f("Olio extravergine d'oliva", 884.0, 0.0, 0.0, 100.0, 0.0, 10.0),
        f("Mandorle", 579.0, 21.0, 22.0, 50.0, 12.5, 30.0),
        f("Noci", 654.0, 15.0, 14.0, 65.0, 6.7, 30.0),
        f("Burro d'arachidi 100%", 588.0, 25.0, 20.0, 50.0, 6.0, 20.0),
        f("Avocado", 160.0, 2.0, 8.5, 14.7, 6.7, 100.0),
        f("Cioccolato fondente 85%", 600.0, 10.0, 19.0, 50.0, 12.0, 20.0),
        f("Semi di chia", 486.0, 17.0, 42.0, 31.0, 34.0, 15.0),
        // Aggiunti per le ricette consigliate
        f("Gamberi (sgusciati)", 85.0, 18.0, 0.5, 0.9, 0.0, 150.0),
        f("Orata (filetto crudo)", 121.0, 20.0, 0.0, 4.5, 0.0, 150.0),
        f("Feta", 264.0, 14.0, 1.5, 21.0, 0.0, 50.0),
        f("Hummus", 250.0, 8.0, 14.0, 18.0, 6.0, 50.0),
        f("Piselli", 81.0, 5.4, 14.5, 0.4, 5.5, 150.0),
        f("Fagioli cannellini lessati", 98.0, 7.5, 14.5, 0.5, 6.5, 150.0),
        f("Couscous (crudo)", 360.0, 12.5, 72.0, 1.5, 5.0, 70.0),
        f("Farro (crudo)", 335.0, 14.5, 64.0, 2.5, 7.0, 70.0),
        f("Piadina integrale", 300.0, 9.0, 48.0, 7.0, 6.0, 80.0),
        f("Passata di pomodoro", 32.0, 1.4, 5.5, 0.2, 1.5, 150.0),
        f("Melanzane", 25.0, 1.0, 5.5, 0.2, 3.0, 200.0),
        f("Peperoni", 28.0, 1.0, 5.8, 0.3, 2.0, 150.0),
        f("Funghi champignon", 22.0, 3.0, 2.3, 0.3, 1.5, 150.0),
        f("Fagiolini", 31.0, 1.8, 5.5, 0.2, 2.9, 200.0),
        f("Miele", 304.0, 0.3, 80.0, 0.0, 0.0, 10.0),
        f("Pera", 57.0, 0.4, 14.0, 0.1, 3.1, 170.0),
    )
}
