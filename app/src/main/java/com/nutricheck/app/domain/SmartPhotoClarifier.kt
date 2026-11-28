package com.nutricheck.app.domain

import com.nutricheck.app.data.local.FoodCatalogEntity

data class RecognizedPhotoItem(
    val displayName: String,
    val catalogItem: FoodCatalogEntity?,
    val defaultGrams: Double,
    val isCertain: Boolean
)

data class PhotoClarificationOption(
    val label: String,
    val catalogName: String?, // null = z. B. "Ohne Soße" / "Ohne Dressing"
    val grams: Double,
    val directItem: FoodCatalogEntity? = null
)

data class PhotoClarificationQuestion(
    val id: String,
    val question: String,
    val multiSelect: Boolean,
    val options: List<PhotoClarificationOption>
)

data class SmartPhotoPlan(
    val title: String,
    val recognizedItems: List<RecognizedPhotoItem>,
    val questions: List<PhotoClarificationQuestion>,
    val hasSpecificRecognition: Boolean,
    val summaryNote: String
)

/**
 * Baut aus einer Foto-Analyse (kostenloses On-Device ML Kit oder optionales Gemini) einen
 * fokussierten, ehrlichen Rückfrage-Plan:
 * 1. Zeigt klar an, was auf dem Foto erkannt wurde.
 * 2. Stellt NUR dort Rückfragen, wo es wirklich mehrere realistische Möglichkeiten gibt.
 * 3. Bietet NUR Antwort-Optionen an, die zum erkannten Bild auch tatsächlich passen können.
 */
object SmartPhotoClarifier {

    private data class CertainFoodRule(
        val keyword: String,
        val displayName: String,
        val catalogName: String
    )

    private val certainFoodRules = listOf(
        CertainFoodRule("apple", "Apfel", "Apfel"),
        CertainFoodRule("banana", "Banane", "Banane"),
        CertainFoodRule("pear", "Birne", "Birne"),
        CertainFoodRule("orange", "Orange", "Orange"),
        CertainFoodRule("strawberry", "Erdbeeren", "Erdbeeren"),
        CertainFoodRule("blueberry", "Blaubeeren", "Blaubeeren / Heidelbeeren"),
        CertainFoodRule("raspberry", "Himbeeren", "Himbeeren"),
        CertainFoodRule("berry", "Beeren-Mix", "Beeren-Mix (Himbeeren/Blaubeeren)"),
        CertainFoodRule("kiwi", "Kiwi", "Kiwi"),
        CertainFoodRule("mango", "Mango", "Mango"),
        CertainFoodRule("grape", "Weintrauben", "Weintrauben"),
        CertainFoodRule("cherry", "Kirschen", "Kirschen (süß)"),
        CertainFoodRule("peach", "Pfirsich / Nektarine", "Pfirsich / Nektarine"),
        CertainFoodRule("melon", "Wassermelone", "Wassermelone"),
        CertainFoodRule("tomato", "Tomaten", "Tomaten"),
        CertainFoodRule("cucumber", "Gurke", "Gurke"),
        CertainFoodRule("broccoli", "Brokkoli", "Brokkoli (gegart)"),
        CertainFoodRule("cauliflower", "Blumenkohl", "Blumenkohl (gegart)"),
        CertainFoodRule("carrot", "Karotten", "Karotten / Möhren"),
        CertainFoodRule("bell pepper", "Paprika", "Paprika (rot)"),
        CertainFoodRule("pepper", "Paprika", "Paprika (rot)"),
        CertainFoodRule("zucchini", "Zucchini", "Zucchini (gegart)"),
        CertainFoodRule("spinach", "Spinat", "Spinat (gegart)"),
        CertainFoodRule("mushroom", "Champignons", "Champignons (frisch/gegart)"),
        CertainFoodRule("onion", "Zwiebeln", "Zwiebeln"),
        CertainFoodRule("corn", "Mais", "Mais (Zuckermais, abgetropft)"),
        CertainFoodRule("pea", "Erbsen", "Erbsen (gekocht)"),
        CertainFoodRule("lentil", "Linsen", "Linsen (gekocht)"),
        CertainFoodRule("chickpea", "Kichererbsen", "Kichererbsen (gekocht)"),
        CertainFoodRule("bean", "Kidneybohnen", "Kidneybohnen (gekocht)"),
        CertainFoodRule("avocado", "Avocado", "Avocado"),
        CertainFoodRule("asparagus", "Spargel", "Spargel (weiß/grün, gegart)"),
        CertainFoodRule("egg", "Hühnerei", "Hühnerei (gekocht)"),
        CertainFoodRule("omelette", "Omelett / Ei", "Hühnerei (gekocht)"),
        CertainFoodRule("salmon", "Lachs", "Lachs (gegart)"),
        CertainFoodRule("tuna", "Thunfisch", "Thunfisch (im eigenen Saft)"),
        CertainFoodRule("shrimp", "Garnelen", "Garnelen (gegart)"),
        CertainFoodRule("chicken", "Hähnchenbrust", "Hähnchenbrust (gegart)"),
        CertainFoodRule("poultry", "Hähnchenbrust", "Hähnchenbrust (gegart)"),
        CertainFoodRule("tofu", "Tofu", "Tofu (natur)"),
        CertainFoodRule("falafel", "Falafel", "Falafel (gebacken)"),
        CertainFoodRule("mozzarella", "Mozzarella", "Mozzarella"),
        CertainFoodRule("pretzel", "Laugenbrezel", "Laugenbrezel"),
        CertainFoodRule("croissant", "Croissant", "Croissant (Butter)"),
        CertainFoodRule("cheesecake", "Käsekuchen", "Käsekuchen"),
        CertainFoodRule("french fries", "Pommes", "Backofen-Pommes (ungefettet)"),
        CertainFoodRule("fries", "Pommes", "Backofen-Pommes (ungefettet)"),
        CertainFoodRule("almond", "Mandeln", "Mandeln"),
        CertainFoodRule("walnut", "Walnüsse", "Walnüsse"),
        CertainFoodRule("nut", "Walnüsse / Mandeln", "Walnüsse / Mandeln"),
        CertainFoodRule("gnocchi", "Gnocchi", "Gnocchi (gekocht)"),
        CertainFoodRule("quinoa", "Quinoa", "Quinoa (gekocht)"),
        CertainFoodRule("couscous", "Couscous", "Couscous (gekocht)")
    )

    fun buildPlan(
        rawLabels: List<String>,
        germanLabels: List<String>,
        structuredAiResult: StructuredGeminiPhotoResult?,
        catalog: List<FoodCatalogEntity>
    ): SmartPhotoPlan {
        // 1. Falls strukturierte Gemini-Antwort vorliegt: direkt nutzen (nur realistische Fragen)
        if (structuredAiResult != null) {
            val aiQuestions = structuredAiResult.followUpQuestions
                .filter { it.options.size >= 2 }
                .map { q ->
                    PhotoClarificationQuestion(
                        id = q.id,
                        question = q.question,
                        multiSelect = false,
                        options = q.options.map { opt ->
                            val matched = GeminiPhotoParser.matchCatalogItem(opt.catalogHint, catalog) ?: opt.fallbackItem
                            PhotoClarificationOption(
                                label = opt.label,
                                catalogName = matched?.name,
                                grams = opt.grams,
                                directItem = matched
                            )
                        }
                    )
                }
            val optionCatalogNames = aiQuestions.flatMap { it.options }.mapNotNull { it.catalogName?.lowercase() }.toSet()
            val recItems = structuredAiResult.recognizedIngredients.map { rec ->
                val matchedName = rec.matchedCatalogItem?.name
                val coveredByQuestion = matchedName != null && matchedName.lowercase() in optionCatalogNames
                RecognizedPhotoItem(
                    displayName = matchedName ?: rec.name,
                    catalogItem = rec.matchedCatalogItem,
                    defaultGrams = rec.grams,
                    // Alles, was in der Datenbank gefunden wurde und nicht über eine Rückfrage geklärt wird,
                    // direkt mit aufnehmen, damit beim Übernehmen nichts verloren geht!
                    isCertain = rec.matchedCatalogItem != null && !coveredByQuestion
                )
            }
            return SmartPhotoPlan(
                title = structuredAiResult.dishName,
                recognizedItems = recItems,
                questions = aiQuestions,
                hasSpecificRecognition = recItems.isNotEmpty() || aiQuestions.isNotEmpty(),
                summaryNote = structuredAiResult.confidenceNote
            )
        }

        // 2. Kostenlose On-Device ML Kit Auswertung (100 % offline)
        val byName = catalog.associateBy { it.name }
        val lowerLabels = rawLabels.map { it.trim().lowercase() }.filter { it.isNotBlank() }

        fun hasAny(vararg keywords: String): Boolean =
            keywords.any { kw -> lowerLabels.any { it.contains(kw) } }

        val recognized = linkedMapOf<String, RecognizedPhotoItem>()
        val questions = linkedMapOf<String, PhotoClarificationQuestion>()

        // A) Eindeutig erkennbare Zutaten direkt vormerken (keine unnötige Rückfrage!)
        for (rule in certainFoodRules) {
            if (lowerLabels.any { it.contains(rule.keyword) }) {
                val item = byName[rule.catalogName]
                if (item != null && !recognized.containsKey(item.name)) {
                    recognized[item.name] = RecognizedPhotoItem(
                        displayName = rule.displayName,
                        catalogItem = item,
                        defaultGrams = item.defaultPortionGrams,
                        isCertain = true
                    )
                }
            }
        }

        // B) Nur dort gezielt nachfragen, wo es wirklich mehrere realistische Möglichkeiten gibt!
        val isNoodleSoup = hasAny("noodle soup", "ramen") || (hasAny("soup", "broth") && hasAny("noodle", "pasta"))
        val isSoup = hasAny("soup", "broth", "chowder")
        val isStew = hasAny("stew", "chili", "goulash")
        val isPasta = !isNoodleSoup && hasAny("pasta", "spaghetti", "macaroni", "penne", "noodle")
        val isToast = hasAny("toast")
        val isBread = !isToast && hasAny("bread", "sandwich", "baguette", "bagel", "roll", "bun")
        val isRice = hasAny("rice", "risotto")
        val isPotato = hasAny("potato") && !hasAny("fries", "french fries")
        val isYogurt = hasAny("yogurt")
        val isMuesli = hasAny("muesli", "cereal", "porridge", "oatmeal", "oat", "granola")
        val isSalad = hasAny("salad", "lettuce", "greens")
        val isPizza = hasAny("pizza", "flatbread")
        val isWrap = hasAny("wrap", "burrito", "taco", "kebab")
        val isChocolate = hasAny("chocolate")
        val isCoffee = hasAny("coffee")
        val isGenericFish = hasAny("fish", "seafood") && !hasAny("salmon", "tuna", "shrimp")
        val isGenericMeat = hasAny("meat", "steak", "beef", "pork", "schnitzel", "sausage") && !hasAny("chicken", "poultry")
        val isGenericCheese = hasAny("cheese") && !hasAny("mozzarella")
        val isCake = hasAny("cake") && !hasAny("cheesecake")

        if (isNoodleSoup) {
            recognized.putIfAbsent("Nudelsuppe", RecognizedPhotoItem("Nudelsuppe", null, 380.0, isCertain = false))
            questions["soup_noodles"] = PhotoClarificationQuestion(
                id = "soup_noodles",
                question = "Welche Nudeln sind in der Suppe?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Weiße Suppennudeln", "Suppennudeln (Weizen, gekocht)", 80.0),
                    PhotoClarificationOption("Vollkornnudeln", "Vollkornnudeln (gekocht)", 90.0),
                    PhotoClarificationOption("Dinkelnudeln", "Dinkelnudeln (gekocht)", 90.0),
                    PhotoClarificationOption("Linsennudeln", "Linsennudeln (gekocht)", 90.0)
                )
            )
            questions["soup_broth"] = PhotoClarificationQuestion(
                id = "soup_broth",
                question = "Welche Brühe ist die Basis?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Gemüsebrühe", "Klare Gemüsebrühe", 300.0),
                    PhotoClarificationOption("Hühnerbrühe", "Klare Hühnerbrühe", 300.0),
                    PhotoClarificationOption("Rinderbrühe", "Klare Rinderbrühe", 300.0)
                )
            )
        } else if (isSoup) {
            recognized.putIfAbsent("Suppe", RecognizedPhotoItem("Suppe", null, 350.0, isCertain = false))
            questions["soup_kind"] = PhotoClarificationQuestion(
                id = "soup_kind",
                question = "Was für eine Suppe ist auf dem Foto?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Gemüsebrühe / Gemüsesuppe", "Klare Gemüsebrühe", 300.0),
                    PhotoClarificationOption("Hühnersuppe", "Klare Hühnerbrühe", 300.0),
                    PhotoClarificationOption("Kürbissuppe", "Kürbis (Hokkaido, gegart)", 250.0),
                    PhotoClarificationOption("Kartoffelsuppe", "Kartoffeln (gekocht)", 220.0),
                    PhotoClarificationOption("Linsensuppe", "Linsen (gekocht)", 200.0)
                )
            )
            questions["soup_extras"] = PhotoClarificationQuestion(
                id = "soup_extras",
                question = "Sind Nudeln oder Sahne drin?",
                multiSelect = true,
                options = listOf(
                    PhotoClarificationOption("Weiße Suppennudeln", "Suppennudeln (Weizen, gekocht)", 80.0),
                    PhotoClarificationOption("Vollkornnudeln", "Vollkornnudeln (gekocht)", 90.0),
                    PhotoClarificationOption("Schuss Kochsahne", "Kochsahne (15 % Fett)", 40.0),
                    PhotoClarificationOption("Ohne Nudeln / Sahne", null, 0.0)
                )
            )
        }

        if (isStew) {
            recognized.putIfAbsent("Eintopf", RecognizedPhotoItem("Eintopf", null, 350.0, isCertain = false))
            questions["stew_base"] = PhotoClarificationQuestion(
                id = "stew_base",
                question = "Was ist die Hauptzutat im Eintopf?",
                multiSelect = true,
                options = listOf(
                    PhotoClarificationOption("Linsen", "Linsen (gekocht)", 180.0),
                    PhotoClarificationOption("Kartoffeln", "Kartoffeln (gekocht)", 180.0),
                    PhotoClarificationOption("Kidneybohnen", "Kidneybohnen (gekocht)", 150.0),
                    PhotoClarificationOption("Erbsen", "Erbsen (gekocht)", 150.0),
                    PhotoClarificationOption("Vollkornnudeln", "Vollkornnudeln (gekocht)", 120.0)
                )
            )
        }

        if (isPasta) {
            recognized.putIfAbsent("Nudeln / Pasta", RecognizedPhotoItem("Nudeln / Pasta", null, 180.0, isCertain = false))
            questions["pasta_type"] = PhotoClarificationQuestion(
                id = "pasta_type",
                question = "Welche Nudelsorte ist es?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Weizennudeln", "Weizennudeln (gekocht)", 180.0),
                    PhotoClarificationOption("Vollkornnudeln", "Vollkornnudeln (gekocht)", 180.0),
                    PhotoClarificationOption("Dinkelnudeln", "Dinkelnudeln (gekocht)", 180.0),
                    PhotoClarificationOption("Linsennudeln", "Linsennudeln (gekocht)", 180.0)
                )
            )
            if (!hasAny("pesto")) {
                questions["pasta_sauce"] = PhotoClarificationQuestion(
                    id = "pasta_sauce",
                    question = "Welche Soße ist auf den Nudeln?",
                    multiSelect = false,
                    options = listOf(
                        PhotoClarificationOption("Tomatensoße", "Tomatensoße (hausgemacht)", 130.0),
                        PhotoClarificationOption("Bolognesesoße", "Bolognesesoße (Rind & Tomate)", 140.0),
                        PhotoClarificationOption("Sahnesoße", "Sahnesoße / Rahmsoße", 110.0),
                        PhotoClarificationOption("Grünes Pesto", "Pesto (grün, Basilikum)", 35.0),
                        PhotoClarificationOption("Nur Olivenöl", "Olivenöl", 15.0),
                        PhotoClarificationOption("Ohne Soße", null, 0.0)
                    )
                )
            } else {
                byName["Pesto (grün, Basilikum)"]?.let {
                    recognized[it.name] = RecognizedPhotoItem("Pesto", it, 35.0, isCertain = true)
                }
            }
        }

        if (isToast) {
            recognized.putIfAbsent("Toastbrot", RecognizedPhotoItem("Toastbrot", null, 60.0, isCertain = false))
            questions["toast_type"] = PhotoClarificationQuestion(
                id = "toast_type",
                question = "Welcher Toast ist es?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Weizentoast (2 Scheiben)", "Toastbrot (Weizen)", 60.0),
                    PhotoClarificationOption("Vollkorntoast (2 Scheiben)", "Vollkorntoast", 60.0)
                )
            )
            questions["bread_topping"] = breadToppingsQuestion()
        } else if (isBread) {
            recognized.putIfAbsent("Brot / Brötchen", RecognizedPhotoItem("Brot / Brötchen", null, 90.0, isCertain = false))
            questions["bread_type"] = PhotoClarificationQuestion(
                id = "bread_type",
                question = "Welche Brotsorte ist auf dem Foto?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Vollkornbrot (2 Scheiben)", "Vollkornbrot (Roggen)", 100.0),
                    PhotoClarificationOption("Mischbrot (2 Scheiben)", "Mischbrot", 100.0),
                    PhotoClarificationOption("Weißbrot / Weizenbrötchen", "Weißbrot / Weizenbrötchen", 80.0),
                    PhotoClarificationOption("Vollkornbrötchen", "Vollkornbrötchen", 80.0),
                    PhotoClarificationOption("Knäckebrot (Vollkorn)", "Knäckebrot (Vollkorn)", 36.0)
                )
            )
            questions["bread_topping"] = breadToppingsQuestion()
        }

        if (isRice) {
            recognized.putIfAbsent("Reis", RecognizedPhotoItem("Reis", null, 150.0, isCertain = false))
            questions["rice_type"] = PhotoClarificationQuestion(
                id = "rice_type",
                question = "Welche Reissorte ist es?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Weißer Reis", "Weißer Reis (gekocht)", 160.0),
                    PhotoClarificationOption("Basmatireis", "Basmatireis (gekocht)", 160.0),
                    PhotoClarificationOption("Naturreis / Vollkornreis", "Naturreis / Vollkornreis (gekocht)", 160.0)
                )
            )
        }

        if (isPotato) {
            recognized.putIfAbsent("Kartoffeln", RecognizedPhotoItem("Kartoffeln", null, 200.0, isCertain = false))
            questions["potato_kind"] = PhotoClarificationQuestion(
                id = "potato_kind",
                question = "Wie sind die Kartoffeln zubereitet?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Gekochte Kartoffeln", "Kartoffeln (gekocht)", 200.0),
                    PhotoClarificationOption("Kartoffelpüree", "Kartoffelpüree (mit Milch & Butter)", 200.0),
                    PhotoClarificationOption("Süßkartoffeln", "Süßkartoffeln (gegart)", 200.0),
                    PhotoClarificationOption("Kartoffelklöße", "Kartoffelklöße (gekocht)", 160.0)
                )
            )
        }

        if (isYogurt) {
            recognized.putIfAbsent("Joghurt / Quark", RecognizedPhotoItem("Joghurt / Quark", null, 150.0, isCertain = false))
            questions["yogurt_kind"] = PhotoClarificationQuestion(
                id = "yogurt_kind",
                question = "Welches Milchprodukt ist es genau?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Normaler Naturjoghurt", "Naturjoghurt (3,5 %)", 150.0),
                    PhotoClarificationOption("Fettarmer Naturjoghurt", "Naturjoghurt (1,5 %)", 150.0),
                    PhotoClarificationOption("Magerquark", "Magerquark", 150.0),
                    PhotoClarificationOption("Skyr (natur)", "Skyr (natur)", 150.0),
                    PhotoClarificationOption("Pflanzenjoghurt (Soja)", "Sojajoghurt (ungesüßt, Calcium)", 150.0)
                )
            )
        }

        if (isMuesli) {
            byName["Haferflocken (zart/kernig)"]?.let {
                recognized.putIfAbsent(it.name, RecognizedPhotoItem("Haferflocken / Müsli", it, 60.0, isCertain = true))
            }
            if (!isYogurt) {
                questions["muesli_liquid"] = PhotoClarificationQuestion(
                    id = "muesli_liquid",
                    question = "Womit ist das Müsli / Porridge angerührt?",
                    multiSelect = false,
                    options = listOf(
                        PhotoClarificationOption("Normale Milch", "Milch (1,5 %)", 150.0),
                        PhotoClarificationOption("Haferdrink", "Haferdrink (ungesüßt, Calcium)", 150.0),
                        PhotoClarificationOption("Naturjoghurt", "Naturjoghurt (3,5 %)", 150.0),
                        PhotoClarificationOption("Magerquark", "Magerquark", 150.0),
                        PhotoClarificationOption("Wasser / pur", null, 0.0)
                    )
                )
            }
        }

        if (isSalad) {
            byName["Blattsalat / Feldsalat"]?.let {
                recognized.putIfAbsent(it.name, RecognizedPhotoItem("Blattsalat", it, 80.0, isCertain = true))
            }
            questions["salad_dressing"] = PhotoClarificationQuestion(
                id = "salad_dressing",
                question = "Welches Dressing ist auf dem Salat?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Essig & Öl", "Salatdressing (Essig & Öl)", 25.0),
                    PhotoClarificationOption("Joghurt-Dressing", "Joghurt-Salatdressing", 40.0),
                    PhotoClarificationOption("Ohne Dressing", null, 0.0)
                )
            )
        }

        if (isPizza) {
            recognized.putIfAbsent("Pizza / Flammkuchen", RecognizedPhotoItem("Pizza / Flammkuchen", null, 250.0, isCertain = false))
            questions["pizza_dough"] = PhotoClarificationQuestion(
                id = "pizza_dough",
                question = "Welcher Boden ist es?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Weizen-Pizzateig", "Pizzateig (Weizen, gebacken)", 180.0),
                    PhotoClarificationOption("Vollkorn-Pizzateig", "Pizzateig (Vollkorn, gebacken)", 180.0),
                    PhotoClarificationOption("Flammkuchenteig", "Flammkuchenteig (gebacken)", 120.0)
                )
            )
        }

        if (isWrap) {
            recognized.putIfAbsent("Wrap / Döner", RecognizedPhotoItem("Wrap / Döner", null, 250.0, isCertain = false))
            questions["wrap_shell"] = PhotoClarificationQuestion(
                id = "wrap_shell",
                question = "Welcher Teig / welches Brot?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Weizen-Wrap", "Tortilla-Wrap (Weizen)", 65.0),
                    PhotoClarificationOption("Vollkorn-Wrap", "Tortilla-Wrap (Vollkorn)", 65.0),
                    PhotoClarificationOption("Fladenbrot / Pita", "Fladenbrot / Pita (Weizen)", 100.0)
                )
            )
            questions["wrap_filling"] = PhotoClarificationQuestion(
                id = "wrap_filling",
                question = "Welche Füllung ist drin?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Hähnchen-Dönerfleisch", "Dönerfleisch (Hähnchen)", 120.0),
                    PhotoClarificationOption("Kalb/Rind-Dönerfleisch", "Dönerfleisch (Kalb/Rind)", 120.0),
                    PhotoClarificationOption("Falafel", "Falafel (gebacken)", 100.0),
                    PhotoClarificationOption("Nur Gemüse / Salat", null, 0.0)
                )
            )
        }

        if (isChocolate) {
            recognized.putIfAbsent("Schokolade", RecognizedPhotoItem("Schokolade", null, 25.0, isCertain = false))
            questions["chocolate_type"] = PhotoClarificationQuestion(
                id = "chocolate_type",
                question = "Welche Schokolade ist es?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Dunkle / Zartbitterschokolade", "Zartbitterschokolade (70 %)", 25.0),
                    PhotoClarificationOption("Vollmilchschokolade", "Vollmilchschokolade", 25.0)
                )
            )
        }

        if (isCoffee) {
            recognized.putIfAbsent("Kaffee", RecognizedPhotoItem("Kaffee", null, 200.0, isCertain = false))
            questions["coffee_type"] = PhotoClarificationQuestion(
                id = "coffee_type",
                question = "Wie trinkst du den Kaffee?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Schwarz, ungesüßt", "Kaffee (schwarz, ungesüßt)", 200.0),
                    PhotoClarificationOption("Cappuccino / mit Milch", "Cappuccino (mit Milch 1,5 %)", 200.0),
                    PhotoClarificationOption("Mit Haferdrink", "Haferdrink (ungesüßt, Calcium)", 100.0)
                )
            )
        }

        if (isGenericFish) {
            recognized.putIfAbsent("Fisch", RecognizedPhotoItem("Fisch", null, 130.0, isCertain = false))
            questions["fish_kind"] = PhotoClarificationQuestion(
                id = "fish_kind",
                question = "Welcher Fisch ist auf dem Foto?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Lachs", "Lachs (gegart)", 125.0),
                    PhotoClarificationOption("Kabeljau / Seelachs", "Kabeljau / Seelachs (gegart)", 140.0),
                    PhotoClarificationOption("Thunfisch", "Thunfisch (im eigenen Saft)", 100.0),
                    PhotoClarificationOption("Forelle", "Forelle (gegart)", 140.0)
                )
            )
        }

        if (isGenericMeat) {
            recognized.putIfAbsent("Fleisch", RecognizedPhotoItem("Fleisch", null, 125.0, isCertain = false))
            questions["meat_kind"] = PhotoClarificationQuestion(
                id = "meat_kind",
                question = "Welches Fleisch ist es genau?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Hähnchenbrust", "Hähnchenbrust (gegart)", 120.0),
                    PhotoClarificationOption("Rindersteak (mager)", "Rindersteak (mager, gegart)", 140.0),
                    PhotoClarificationOption("Rinderhackfleisch", "Rinderhackfleisch (gegart)", 120.0),
                    PhotoClarificationOption("Schweineschnitzel", "Schweineschnitzel (natur, gegart)", 140.0),
                    PhotoClarificationOption("Bratwurst", "Bratwurst (gebraten)", 100.0)
                )
            )
        }

        if (isGenericCheese) {
            recognized.putIfAbsent("Käse", RecognizedPhotoItem("Käse", null, 35.0, isCertain = false))
            questions["cheese_kind"] = PhotoClarificationQuestion(
                id = "cheese_kind",
                question = "Welcher Käse ist es?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Gouda / Schnittkäse", "Gouda / Schnittkäse", 35.0),
                    PhotoClarificationOption("Mozzarella", "Mozzarella", 60.0),
                    PhotoClarificationOption("Feta / Hirtenkäse", "Feta / Hirtenkäse", 50.0),
                    PhotoClarificationOption("Parmesan", "Parmesan (gerieben)", 15.0)
                )
            )
        }

        if (isCake) {
            recognized.putIfAbsent("Kuchen", RecognizedPhotoItem("Kuchen", null, 100.0, isCertain = false))
            questions["cake_kind"] = PhotoClarificationQuestion(
                id = "cake_kind",
                question = "Welcher Kuchen ist auf dem Foto?",
                multiSelect = false,
                options = listOf(
                    PhotoClarificationOption("Rührkuchen / Marmorkuchen", "Rührkuchen / Marmorkuchen", 80.0),
                    PhotoClarificationOption("Käsekuchen", "Käsekuchen", 120.0),
                    PhotoClarificationOption("Apfelkuchen", "Apfelkuchen / Apfelstrudel", 120.0)
                )
            )
        }

        val recList = recognized.values.toList()
        val qList = questions.values.toList()
        val hasSpecific = recList.isNotEmpty() || qList.isNotEmpty()

        val title = when {
            recList.size == 1 -> recList.first().displayName
            recList.size > 1 -> recList.take(2).joinToString(" & ") { it.displayName }
            germanLabels.isNotEmpty() -> germanLabels.first()
            else -> "Mahlzeit vom Foto"
        }

        val summaryNote = when {
            !hasSpecific -> "Auf dem Foto konnte kein konkretes Lebensmittel eindeutig erkannt werden. Wähle unten einfach ein passendes Gericht."
            qList.isEmpty() -> "Eindeutig erkannt: ${recList.joinToString(", ") { it.displayName }}. Keine Rückfragen nötig!"
            else -> "Erkannt: ${recList.joinToString(", ") { it.displayName }}. Bitte beantworte nur die ${qList.size} kurze(n) Rückfrage(n) zu den möglichen Varianten."
        }

        return SmartPhotoPlan(
            title = title,
            recognizedItems = recList,
            questions = qList,
            hasSpecificRecognition = hasSpecific,
            summaryNote = summaryNote
        )
    }

    private fun breadToppingsQuestion() = PhotoClarificationQuestion(
        id = "bread_topping",
        question = "Was ist auf dem Brot / Brötchen? (mehrere möglich)",
        multiSelect = true,
        options = listOf(
            PhotoClarificationOption("Butter", "Butter", 10.0),
            PhotoClarificationOption("Frischkäse", "Frischkäse", 30.0),
            PhotoClarificationOption("Gouda / Käse", "Gouda / Schnittkäse", 35.0),
            PhotoClarificationOption("Schinken", "Kochschinken (mager)", 35.0),
            PhotoClarificationOption("Ei", "Hühnerei (gekocht)", 60.0),
            PhotoClarificationOption("Avocado", "Avocado", 50.0),
            PhotoClarificationOption("Marmelade", "Marmelade / Konfitüre", 20.0),
            PhotoClarificationOption("Ohne Belag", null, 0.0)
        )
    )
}
