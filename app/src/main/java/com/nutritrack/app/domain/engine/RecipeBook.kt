package com.nutritrack.app.domain.engine

import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.domain.model.MealSlot.AFTERNOON_SNACK
import com.nutritrack.app.domain.model.MealSlot.BREAKFAST
import com.nutritrack.app.domain.model.MealSlot.DINNER
import com.nutritrack.app.domain.model.MealSlot.LUNCH
import com.nutritrack.app.domain.model.MealSlot.MORNING_SNACK

/** [food] è il nome esatto di un alimento di base; [step] l'arrotondamento in grammi (es. 60 = un uovo). */
data class BookIngredient(val food: String, val grams: Double, val step: Double = 5.0)

data class BookRecipe(
    val name: String,
    val slots: Set<MealSlot>,
    val ingredients: List<BookIngredient>,
    val method: String,
)

/** Ricettario di base: valori e allergeni si ricavano dagli alimenti, le porzioni si adattano alla giornata. */
object RecipeBook {
    private val MAIN = setOf(LUNCH, DINNER)
    private val SNACK = setOf(MORNING_SNACK, AFTERNOON_SNACK)
    private val MORNING = setOf(BREAKFAST)

    private const val EGG = "Uovo intero"
    private const val OIL = "Olio extravergine d'oliva"

    private fun r(name: String, slots: Set<MealSlot>, method: String, vararg ing: Pair<String, Int>) = BookRecipe(
        name, slots,
        ing.map { (f, g) ->
            BookIngredient(
                f, g.toDouble(),
                step = when (f) {
                    EGG, "Banana" -> 60.0
                    "Gallette di riso" -> 10.0
                    "Piadina integrale" -> 40.0
                    "Mela", "Pera", "Kiwi", "Arancia" -> 10.0
                    else -> 5.0
                },
            )
        },
        method,
    )

    val recipes: List<BookRecipe> = listOf(
        // Colazioni
        r("Porridge con frutti di bosco", MORNING, "Cuoci l'avena nel latte 5 minuti, completa con frutti di bosco e mandorle.",
            "Fiocchi d'avena" to 50, "Latte parzialmente scremato" to 200, "Frutti di bosco" to 100, "Mandorle" to 10),
        r("Yogurt greco, avena e banana", MORNING, "Mescola tutto in una ciotola; con l'avena ammollata la sera prima è più cremoso.",
            "Yogurt greco 0%" to 200, "Fiocchi d'avena" to 40, "Banana" to 120, "Noci" to 10),
        r("Pancake proteici di avena", MORNING, "Frulla avena, uova e albume, cuoci in padella e servi con frutti di bosco.",
            "Fiocchi d'avena" to 50, EGG to 60, "Albume d'uovo" to 100, "Frutti di bosco" to 100, "Miele" to 10),
        r("Pane, ricotta e frutta", MORNING, "Tosta il pane, spalma la ricotta e completa con miele e frutta.",
            "Pane integrale" to 80, "Ricotta vaccina" to 80, "Miele" to 10, "Kiwi" to 80),
        r("Uova strapazzate e pane tostato", MORNING, "Cuoci le uova a fuoco basso, servi con pane tostato e pomodori.",
            EGG to 120, "Pane integrale" to 70, "Pomodori" to 100),
        r("Toast avocado e uovo", MORNING, "Schiaccia l'avocado sul pane e aggiungi l'uovo sodo a fette.",
            "Pane integrale" to 70, "Avocado" to 50, EGG to 60),
        r("Skyr, frutta e cioccolato", MORNING, "Taglia la frutta nello skyr e grattugia sopra il cioccolato.",
            "Skyr" to 200, "Pera" to 150, "Fiocchi d'avena" to 30, "Cioccolato fondente 85%" to 10),
        r("Gallette, burro d'arachidi e banana", MORNING, "Spalma le gallette e copri con la banana a fette.",
            "Gallette di riso" to 40, "Burro d'arachidi 100%" to 20, "Banana" to 120, "Proteine whey (polvere)" to 20),
        r("Frullato di banana e whey", MORNING, "Frulla tutto con ghiaccio.",
            "Latte parzialmente scremato" to 250, "Banana" to 120, "Proteine whey (polvere)" to 30, "Fiocchi d'avena" to 30),

        // Spuntini
        r("Yogurt greco e frutti di bosco", SNACK, "Mescola e via.", "Yogurt greco 0%" to 170, "Frutti di bosco" to 100),
        r("Mela e mandorle", SNACK, "Comodo da portare con te.", "Mela" to 180, "Mandorle" to 15),
        r("Gallette e bresaola", SNACK, "Farcisci le gallette con la bresaola.", "Gallette di riso" to 20, "Bresaola" to 50),
        r("Skyr e kiwi", SNACK, "Taglia il kiwi nello skyr.", "Skyr" to 150, "Kiwi" to 80),
        r("Carote e hummus", SNACK, "Taglia le carote a bastoncini e intingile.", "Carote" to 150, "Hummus" to 40),
        r("Banana e burro d'arachidi", SNACK, "Ottimo un'ora prima di allenarti.", "Banana" to 120, "Burro d'arachidi 100%" to 15),
        r("Fiocchi di latte e pomodori", SNACK, "Condisci con origano e pepe.", "Fiocchi di latte" to 150, "Pomodori" to 150),
        r("Pera e cioccolato fondente", SNACK, "Uno spuntino dolce che sazia.", "Pera" to 170, "Cioccolato fondente 85%" to 15),
        r("Pane e tacchino", SNACK, "Tosta il pane e farcisci con tacchino cotto alla piastra.", "Pane integrale" to 40, "Fesa di tacchino (cruda)" to 60),
        r("Shake proteico", SNACK, "Agita con acqua fredda.", "Proteine whey (polvere)" to 30),
        r("Arancia e noci", SNACK, "Comodo da portare con te.", "Arancia" to 180, "Noci" to 15),

        // Pranzi e cene
        r("Pollo, riso e zucchine", MAIN, "Salta zucchine e pollo a cubetti in padella, unisci il riso lessato.",
            "Petto di pollo (crudo)" to 160, "Riso basmati (crudo)" to 80, "Zucchine" to 200, OIL to 10),
        r("Pasta al tonno e pomodoro", MAIN, "Scalda la passata con il tonno, salta la pasta e completa con prezzemolo.",
            "Pasta di semola (cruda)" to 80, "Tonno al naturale (sgocciolato)" to 110, "Passata di pomodoro" to 150, OIL to 10),
        r("Pasta e ceci", MAIN, "Frulla metà dei ceci, cuoci la pasta nella crema con passata e rosmarino.",
            "Pasta integrale (cruda)" to 60, "Ceci lessati" to 150, "Passata di pomodoro" to 80, OIL to 10),
        r("Salmone con patate e broccoli", MAIN, "In forno a 200 °C: patate 35 minuti, salmone e broccoli gli ultimi 15.",
            "Salmone (crudo)" to 150, "Patate (crude)" to 250, "Broccoli" to 200, OIL to 5),
        r("Merluzzo in umido con patate", MAIN, "Cuoci patate e passata 20 minuti, aggiungi il merluzzo per altri 10.",
            "Merluzzo (crudo)" to 250, "Patate (crude)" to 250, "Passata di pomodoro" to 150, OIL to 10),
        r("Orata al forno con fagiolini", MAIN, "Orata in forno 15 minuti a 190 °C, fagiolini al vapore, pane a parte.",
            "Orata (filetto crudo)" to 200, "Fagiolini" to 250, "Pane integrale" to 60, OIL to 10),
        r("Riso con gamberi e piselli", MAIN, "Salta gamberi e piselli 5 minuti, unisci il riso lessato e limone.",
            "Riso basmati (crudo)" to 80, "Gamberi (sgusciati)" to 180, "Piselli" to 100, OIL to 10),
        r("Couscous con pollo e verdure", MAIN, "Fai rinvenire il couscous, unisci pollo, peperoni e zucchine saltati.",
            "Couscous (crudo)" to 70, "Petto di pollo (crudo)" to 150, "Peperoni" to 120, "Zucchine" to 150, OIL to 10),
        r("Insalata di farro, feta e pomodori", MAIN, "Lessa il farro, raffreddalo e condisci con feta, pomodori e basilico.",
            "Farro (crudo)" to 70, "Feta" to 60, "Pomodori" to 200, "Tonno al naturale (sgocciolato)" to 60, OIL to 5),
        r("Tagliata di manzo con patate", MAIN, "Piastra ben calda 2-3 minuti per lato, patate al forno e insalata.",
            "Manzo magro (crudo)" to 180, "Patate (crude)" to 250, "Insalata mista" to 100, OIL to 10),
        r("Polpette di tacchino al sugo", MAIN, "Trita e forma le polpette con l'uovo, cuoci nella passata 20 minuti, pane a parte.",
            "Fesa di tacchino (cruda)" to 180, EGG to 60, "Passata di pomodoro" to 200, "Pane integrale" to 60, OIL to 10),
        r("Tacchino alla piastra con spinaci", MAIN, "Piastra il tacchino, salta gli spinaci con aglio.",
            "Fesa di tacchino (cruda)" to 200, "Spinaci" to 250, OIL to 10, "Pane integrale" to 40),
        r("Insalatona di pollo", MAIN, "Pollo alla piastra a strisce su insalata, pomodori e carote.",
            "Petto di pollo (crudo)" to 180, "Insalata mista" to 150, "Pomodori" to 150, "Carote" to 80, OIL to 10),
        r("Insalatona tonno e uova", MAIN, "Uova sode, tonno, fagiolini e pomodori: tutto in una ciotola.",
            "Tonno al naturale (sgocciolato)" to 120, EGG to 60, "Fagiolini" to 150, "Pomodori" to 150, "Insalata mista" to 80, OIL to 5),
        r("Frittata di zucchine", MAIN, "Rosola le zucchine, versa uova e albumi, cuoci coperto. Pane a parte.",
            EGG to 120, "Albume d'uovo" to 100, "Zucchine" to 200, "Pane integrale" to 60, OIL to 5),
        r("Merluzzo con broccoli e limone", MAIN, "Tutto al vapore 12 minuti, poi olio e limone.",
            "Merluzzo (crudo)" to 280, "Broccoli" to 250, OIL to 10),
        r("Lenticchie in umido con riso", MAIN, "Scalda le lenticchie con passata e carote, servi con il riso.",
            "Lenticchie lessate" to 200, "Riso basmati (crudo)" to 60, "Passata di pomodoro" to 100, "Carote" to 60, OIL to 10),
        r("Tofu saltato con verdure e riso", MAIN, "Rosola il tofu a cubetti, aggiungi peperoni e broccoli, unisci il riso.",
            "Tofu" to 200, "Peperoni" to 120, "Broccoli" to 150, "Riso basmati (crudo)" to 70, OIL to 5),
        r("Piadina con pollo e insalata", MAIN, "Scalda la piadina e farciscila con pollo, insalata e pomodori.",
            "Piadina integrale" to 80, "Petto di pollo (crudo)" to 140, "Insalata mista" to 60, "Pomodori" to 100),
        r("Patata dolce ripiena di tacchino", MAIN, "Cuoci la patata al forno, riempila con tacchino saltato e fiocchi di latte.",
            "Patate dolci (crude)" to 300, "Fesa di tacchino (cruda)" to 150, "Fiocchi di latte" to 60, OIL to 5),
        r("Cannellini, gamberi e rosmarino", MAIN, "Salta i gamberi 3 minuti, unisci fagioli e rosmarino.",
            "Fagioli cannellini lessati" to 200, "Gamberi (sgusciati)" to 180, "Pomodori" to 100, OIL to 10),
        r("Melanzane al forno con mozzarella", MAIN, "Strati di melanzane, passata, mozzarella e parmigiano: 25 minuti a 190 °C.",
            "Melanzane" to 300, "Passata di pomodoro" to 150, "Mozzarella light" to 125, "Parmigiano Reggiano" to 10, "Pane integrale" to 50, OIL to 5),
        r("Bowl di riso, salmone e avocado", MAIN, "Riso tiepido, salmone cotto alla piastra, avocado e carote a julienne.",
            "Riso basmati (crudo)" to 70, "Salmone (crudo)" to 120, "Avocado" to 50, "Carote" to 60),
        r("Pollo ai funghi", MAIN, "Rosola il pollo, aggiungi i funghi e sfuma con brodo. Pane a parte.",
            "Petto di pollo (crudo)" to 200, "Funghi champignon" to 200, "Pane integrale" to 50, OIL to 10),
        r("Zuppa di legumi e pane tostato", MAIN, "Scalda i legumi con passata e carote, completa con pane e parmigiano.",
            "Legumi misti lessati" to 250, "Passata di pomodoro" to 100, "Carote" to 60, "Pane integrale" to 40, "Parmigiano Reggiano" to 10, OIL to 5),
    )
}
