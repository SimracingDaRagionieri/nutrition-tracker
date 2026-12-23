package com.nutritrack.app.domain.model

/** Cosa scegliere e cosa pesa di più in ogni tipo di locale. */
data class OrderTips(val better: List<String>, val heavier: List<String>)

private fun t(better: String, heavier: String) = OrderTips(better.split(" | "), heavier.split(" | "))

/** Niente alcol tra i consigli; con una gravidanza in corso si tolgono anche i piatti a rischio. */
fun EatingOut.orderTips(c: HealthConditions): OrderTips {
    val all = tips()
    return if (c.pregnancy.isActive) all.copy(better = all.better.filter { PregnancyFoodSafety.warningFor(it) == null }) else all
}

private fun EatingOut.tips(): OrderTips = when (this) {
    EatingOut.RESTAURANT -> t(
        "Secondo alla griglia con verdure | Un solo piatto più contorno | Frutta o sorbetto a fine pasto",
        "Antipasto misto e cestino del pane | Primi con panna o ragù abbondante | Dolci al cucchiaio",
    )
    EatingOut.LUNCH_OUT -> t(
        "Carne o pesce alla piastra con contorno | Pasta al pomodoro, porzione singola | Insalatona condita da te",
        "Primo e secondo insieme | Fritti e patatine | Bibite zuccherate",
    )
    EatingOut.PIZZERIA, EatingOut.PIZZA_ONLY -> t(
        "Marinara o margherita | Pizza con verdure o prosciutto cotto | Dividere l'antipasto",
        "Quattro formaggi, salsiccia, patatine | Bordo ripieno | Supplì e crocchette prima della pizza",
    )
    EatingOut.GOURMET_PIZZA_AYCE -> t(
        "Partire dalle pizze con verdure | Lasciare i bordi | Una pausa di dieci minuti a metà giro",
        "Pizze con salumi e formaggi | Pizza dolce alla crema di nocciole | Birra a ogni giro",
    )
    EatingOut.PIZZA_SLICE -> t(
        "Pizza rossa o con verdure | Un trancio più un frutto | Base sottile",
        "Pizza farcita e ripiena | Trancio con patate e salsiccia | Supplì",
    )
    EatingOut.PUB, EatingOut.BURGER -> t(
        "Hamburger singolo con insalata al posto delle patatine | Panino al pollo alla griglia | Salse a parte",
        "Doppio burger con bacon e formaggio | Patatine con cheddar | Anelli di cipolla",
    )
    EatingOut.STEAKHOUSE -> t(
        "Filetto o tagliata con verdure grigliate | Insalata con condimento a parte | Patata al forno senza burro",
        "Costata e costine con salsa barbecue | Patatine e anelli di cipolla | Salse al formaggio",
    )
    EatingOut.GRILL, EatingOut.AYCE_MEAT, EatingOut.BBQ_HOME -> t(
        "Pollo, tacchino e tagli magri | Verdure grigliate | Togliere il grasso visibile",
        "Salsicce e costine | Pane e patate a ogni giro | Salse dolci",
    )
    EatingOut.AYCE_JAPAN -> t(
        "Sashimi e nigiri | Edamame, zuppa di miso e alghe | Pesce o pollo alla piastra",
        "Tempura e roll fritti | Roll con philadelphia e maionese | Riso e noodles saltati",
    )
    EatingOut.AYCE_ASIAN -> t(
        "Ravioli al vapore | Gamberi, pollo e verdure alla piastra | Zuppa come primo piatto",
        "Involtini e tempura | Riso e spaghetti saltati | Salse agrodolci",
    )
    EatingOut.SUSHI -> t(
        "Sashimi e nigiri | Hosomaki al posto dei roll grandi | Edamame per cominciare",
        "Roll in tempura | Salse alla maionese e teriyaki | Doppio riso",
    )
    EatingOut.POKE -> t(
        "Metà riso e più verdure | Doppia proteina | Salsa di soia o limone",
        "Maionese piccante | Cipolla fritta e anacardi | Bowl grande con riso pieno",
    )
    EatingOut.RAMEN -> t(
        "Brodo di pollo o miso | Lasciare parte del brodo, molto salato | Verdure e uovo ben cotto",
        "Tonkotsu, il brodo di maiale | Doppia porzione di noodles | Gyoza fritti",
    )
    EatingOut.CHINESE -> t(
        "Ravioli al vapore | Pollo o gamberi con verdure | Riso bianco al posto di quello saltato",
        "Maiale in agrodolce | Involtini e nuvole di drago | Spaghetti saltati",
    )
    EatingOut.THAI -> t(
        "Zuppe e insalate thai | Pollo o gamberi con basilico | Involtini freschi, non fritti",
        "Curry con molto latte di cocco | Pad thai abbondante | Fritti con salsa dolce",
    )
    EatingOut.KOREAN -> t(
        "Carni magre alla griglia | Avvolgere la carne nella lattuga | Bibimbap con poca salsa",
        "Pollo fritto coreano | Pancetta di maiale | Gnocchi di riso piccanti",
    )
    EatingOut.INDIAN -> t(
        "Pollo tandoori o tikka | Dal di lenticchie | Riso bianco, un pane da dividere",
        "Curry con panna e burro | Samosa e pakora | Naan al formaggio",
    )
    EatingOut.MEXICAN -> t(
        "Fajitas di pollo con verdure | Tacos di mais | Salsa di pomodoro al posto della panna acida",
        "Nachos con formaggio | Burrito gigante | Chimichanga e altri fritti",
    )
    EatingOut.GREEK -> t(
        "Souvlaki con insalata greca | Tzatziki con verdure | Pesce alla griglia",
        "Pita gyros con patatine dentro | Moussaka | Feta fritta",
    )
    EatingOut.MIDDLE_EAST -> t(
        "Spiedini di pollo con insalata | Tabbouleh | Hummus con verdure",
        "Falafel fritti in quantità | Pane pita a volontà | Baklava",
    )
    EatingOut.KEBAB -> t(
        "Kebab al piatto con insalata | Salsa allo yogurt | Senza patatine",
        "Piadina con patatine dentro | Maionese e salse miste | Formato maxi",
    )
    EatingOut.SPANISH -> t(
        "Gamberi e polpo alla piastra | Paella di pesce, una porzione | Verdure grigliate",
        "Crocchette e patatas bravas | Chorizo | Churros con cioccolata",
    )
    EatingOut.PERUVIAN -> t(
        "Pesce o pollo alla griglia | Quinoa e verdure | Un antipasto da dividere",
        "Fritti misti di mare | Lomo saltado con patatine e riso | Cocktail con sciroppo",
    )
    EatingOut.ETHIOPIAN -> t(
        "Verdure e legumi speziati | Pollo in umido | Una sola injera",
        "Stufati con molto burro speziato | Injera a volontà | Sambusa fritti",
    )
    EatingOut.AMERICAN, EatingOut.FRIED_CHICKEN -> t(
        "Pollo alla griglia | Insalata di cavolo con poca salsa | Acqua o bibita senza zuccheri",
        "Secchiello di pollo fritto | Mac and cheese | Milkshake",
    )
    EatingOut.FAST_FOOD -> t(
        "Panino semplice, senza menù | Insalata con pollo | Acqua o bibita zero",
        "Menù grande con patatine | Panini doppi con bacon | Milkshake e gelati",
    )
    EatingOut.SEAFOOD -> t(
        "Pesce al forno o alla griglia | Insalata di polpo | Zuppa di pesce con poco pane",
        "Fritto misto | Risotto o spaghetti abbondanti | Crostini e salse",
    )
    EatingOut.TRATTORIA -> t(
        "Un primo oppure un secondo | Verdure di stagione | Mezza porzione di primo",
        "Antipasto della casa | Carbonara, amatriciana, lasagne | Tiramisù",
    )
    EatingOut.AGRITURISMO, EatingOut.CELEBRATION -> t(
        "Assaggi piccoli di ogni portata | Saltare il bis | Tenere il pane per ultimo",
        "Tutti gli antipasti fritti | Due primi pieni | Dolce più pasticcini",
    )
    EatingOut.MOUNTAIN -> t(
        "Polenta con funghi | Carne alla griglia | Minestrone o zuppa d'orzo",
        "Polenta concia | Canederli al burro | Strudel con panna",
    )
    EatingOut.WINE_BAR, EatingOut.APERITIVO -> t(
        "Verdure, olive e affettati magri | Un piatto solo, senza tornare al buffet | Acqua tonica o analcolico secco",
        "Patatine e arachidi | Focacce e pizzette | Secondo giro di drink",
    )
    EatingOut.TASTING -> t(
        "Goderselo: le porzioni sono piccole | Saltare pane e burro | Meno calici nell'abbinamento",
        "Pane, burro e grissini | Abbinamento vini completo | Piccola pasticceria",
    )
    EatingOut.SANDWICH -> t(
        "Tacchino o prosciutto cotto e verdure | Pane integrale | Senza salse",
        "Piadina con salsiccia e formaggio | Maionese | Focaccia farcita",
    )
    EatingOut.STREET_FOOD -> t(
        "Una cosa sola, scelta bene | Arrosticini o pannocchia | Frutta fresca",
        "Cartoccio di fritti | Panino con salsiccia | Dolci fritti",
    )
    EatingOut.ROTISSERIE, EatingOut.CANTEEN -> t(
        "Pollo arrosto senza pelle | Verdure e legumi | Un primo semplice, senza secondo",
        "Lasagne e pasta al forno | Patate fritte o arrosto | Cotolette",
    )
    EatingOut.VEGGIE -> t(
        "Piatti con legumi o tofu | Verdure al forno | Cereali integrali",
        "Burger vegetale con patatine | Formaggi e panna vegetale | Dolci crudisti alla frutta secca",
    )
    EatingOut.DRINKS, EatingOut.BEER_ONLY -> t(
        "Alternare con acqua | Fermarsi al primo giro | Mangiare qualcosa di proteico prima",
        "Cocktail con sciroppi e panna | Birre doppio malto | Patatine e arachidi",
    )
    EatingOut.BAR_BREAKFAST -> t(
        "Cappuccino e cornetto vuoto | Yogurt e frutta | Toast semplice",
        "Cornetto alla crema o al cioccolato | Cioccolata calda | Succo confezionato",
    )
    EatingOut.BRUNCH, EatingOut.HOTEL_BUFFET -> t(
        "Uova ben cotte e pane integrale | Yogurt e frutta fresca | Un solo giro al buffet",
        "Pancake con sciroppo | Bacon e salsicce | Croissant e succhi",
    )
    EatingOut.ICE_CREAM, EatingOut.PASTRY -> t(
        "Due gusti alla frutta, coppetta piccola | Una pasta mignon | Dividere la fetta di torta",
        "Panna e topping | Gusti crema, nocciola e pistacchio | Cannoli e bignè",
    )
    EatingOut.FRIENDS -> t(
        "Un piatto pieno invece di tanti assaggi | Portare tu un contorno | Dolce, una fetta sola",
        "Stuzzichini prima di sedersi | Il bis di primo | Salumi e formaggi a fine pasto",
    )
    EatingOut.CINEMA -> t(
        "Popcorn piccolo | Acqua o bibita zero | Mangiare prima di entrare",
        "Secchiello grande | Bibita maxi | Nachos con formaggio",
    )
}
