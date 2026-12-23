package com.nutritrack.app.domain.engine

import com.nutritrack.app.domain.model.Aisle
import com.nutritrack.app.domain.model.RecipeItem
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

object ShoppingList {
    /** Somma gli stessi ingredienti delle ricette dei prossimi giorni. */
    fun merge(items: List<RecipeItem>): Map<String, Double> =
        items.filter { it.grams > 0 }.groupBy { it.name }.mapValues { (_, l) -> l.sumOf { it.grams } }

    /** "Uovo intero" 180 → "3 pezzi"; sopra il chilo si passa ai kg. */
    fun quantity(name: String, grams: Double): String {
        val piece = PIECES[name]
        return when {
            grams <= 0 -> ""
            piece != null -> ceil(grams / piece - 0.15).toInt().coerceAtLeast(1).let { if (it == 1) "1 pezzo" else "$it pezzi" }
            grams >= 1000 -> String.format(Locale.ITALY, "%.1f kg", grams / 1000)
            else -> "${(grams / 10).roundToInt().coerceAtLeast(1) * 10} g"
        }
    }

    private val PIECES = mapOf(
        "Uovo intero" to 60.0, "Banana" to 120.0, "Mela" to 180.0, "Pera" to 170.0, "Arancia" to 180.0, "Kiwi" to 80.0,
        "Avocado" to 150.0, "Piadina integrale" to 80.0,
    )

    fun aisle(name: String): Aisle = when {
        name in PRODUCE -> Aisle.PRODUCE
        name in MEAT_FISH -> Aisle.MEAT_FISH
        name in FRIDGE -> Aisle.FRIDGE
        name in PANTRY -> Aisle.PANTRY
        else -> Aisle.OTHER
    }

    private val PRODUCE = setOf(
        "Patate (crude)", "Patate dolci (crude)", "Banana", "Mela", "Frutti di bosco", "Arancia", "Kiwi", "Pera", "Broccoli", "Spinaci",
        "Zucchine", "Insalata mista", "Pomodori", "Carote", "Avocado", "Melanzane", "Peperoni", "Funghi champignon", "Fagiolini",
    )
    private val MEAT_FISH = setOf(
        "Petto di pollo (crudo)", "Fesa di tacchino (cruda)", "Manzo magro (crudo)", "Salmone (crudo)", "Merluzzo (crudo)",
        "Bresaola", "Prosciutto crudo sgrassato", "Gamberi (sgusciati)", "Orata (filetto crudo)",
    )
    private val FRIDGE = setOf(
        "Uovo intero", "Albume d'uovo", "Fiocchi di latte", "Yogurt greco 0%", "Skyr", "Ricotta vaccina", "Mozzarella light",
        "Parmigiano Reggiano", "Tofu", "Latte parzialmente scremato", "Feta", "Hummus",
    )
    private val PANTRY = setOf(
        "Tonno al naturale (sgocciolato)", "Proteine whey (polvere)", "Pasta di semola (cruda)", "Pasta integrale (cruda)",
        "Riso basmati (crudo)", "Gallette di riso", "Pane integrale", "Fiocchi d'avena", "Legumi misti lessati", "Ceci lessati",
        "Lenticchie lessate", "Olio extravergine d'oliva", "Mandorle", "Noci", "Burro d'arachidi 100%", "Cioccolato fondente 85%",
        "Semi di chia", "Piselli", "Fagioli cannellini lessati", "Couscous (crudo)", "Farro (crudo)", "Piadina integrale",
        "Passata di pomodoro", "Miele",
    )
}
