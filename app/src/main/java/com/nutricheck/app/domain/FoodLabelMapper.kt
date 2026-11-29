package com.nutricheck.app.domain

import com.nutricheck.app.data.local.FoodCatalogEntity

data class MappedPhotoHints(
    val germanLabels: List<String>,
    val suggestedTemplates: List<DishTemplate>,
    val suggestedCatalogItems: List<FoodCatalogEntity>
)

/**
 * Umfangreiches Englisch-Deutsch-Lebensmittel-Mapping für Google ML Kit On-Device Image Labeling.
 * Filtert unspezifische ML-Kit-Begriffe ("Tableware", "Furniture", "Plate") heraus, übersetzt
 * erkannte Lebensmittel verständlich auf Deutsch und ordnet passende Gerichts-Vorlagen sowie
 * konkrete Zutaten aus der lokalen Datenbank zu.
 */
object FoodLabelMapper {

    private data class LabelRule(
        val englishKeyword: String,
        val germanLabel: String,
        val templateIds: List<String> = emptyList(),
        val catalogHints: List<String> = emptyList()
    )

    private val rules: List<LabelRule> = listOf(
        // Suppen & Eintöpfe
        LabelRule("noodle soup", "Nudelsuppe", listOf("noodle_soup", "stew"), listOf("Suppennudeln (Weizen, gekocht)", "Klare Gemüsebrühe")),
        LabelRule("ramen", "Nudelsuppe / Ramen", listOf("noodle_soup"), listOf("Suppennudeln (Weizen, gekocht)", "Klare Gemüsebrühe")),
        LabelRule("soup", "Suppe", listOf("noodle_soup", "cream_soup", "stew"), listOf("Klare Gemüsebrühe", "Karotten / Möhren")),
        LabelRule("broth", "Brühe / Suppe", listOf("noodle_soup"), listOf("Klare Gemüsebrühe")),
        LabelRule("stew", "Eintopf", listOf("stew", "noodle_soup"), listOf("Linsen (gekocht)", "Kartoffeln (gekocht)")),
        LabelRule("chili", "Chili / Eintopf", listOf("stew"), listOf("Kidneybohnen (gekocht)", "Tomatensoße (hausgemacht)")),
        LabelRule("goulash", "Eintopf / Gulasch", listOf("stew", "warm_plate"), listOf("Kartoffeln (gekocht)")),
        LabelRule("pumpkin", "Kürbis", listOf("cream_soup", "pan_fry"), listOf("Kürbis (Hokkaido, gegart)")),
        LabelRule("chowder", "Cremesuppe", listOf("cream_soup"), listOf("Kartoffeln (gekocht)", "Kochsahne (15 % Fett)")),

        // Pasta & Nudeln
        LabelRule("spaghetti", "Spaghetti / Pasta", listOf("pasta_dish"), listOf("Weizennudeln (gekocht)", "Tomatensoße (hausgemacht)")),
        LabelRule("pasta", "Pasta / Nudeln", listOf("pasta_dish", "casserole"), listOf("Weizennudeln (gekocht)", "Vollkornnudeln (gekocht)")),
        LabelRule("macaroni", "Makkaroni / Nudeln", listOf("pasta_dish", "casserole"), listOf("Weizennudeln (gekocht)")),
        LabelRule("penne", "Penne / Nudeln", listOf("pasta_dish"), listOf("Weizennudeln (gekocht)")),
        LabelRule("noodle", "Nudeln", listOf("pasta_dish", "noodle_soup"), listOf("Weizennudeln (gekocht)")),
        LabelRule("lasagna", "Lasagne / Auflauf", listOf("casserole", "pasta_dish"), listOf("Bolognesesoße (Rind & Tomate)", "Gouda / Schnittkäse")),
        LabelRule("gnocchi", "Gnocchi", listOf("pasta_dish"), listOf("Gnocchi (gekocht)")),
        LabelRule("pesto", "Pesto", listOf("pasta_dish"), listOf("Pesto (grün, Basilikum)")),

        // Auflauf, Pfanne, Curry
        LabelRule("casserole", "Auflauf", listOf("casserole"), listOf("Kartoffeln (gekocht)", "Gouda / Schnittkäse")),
        LabelRule("gratin", "Gratin / Auflauf", listOf("casserole"), listOf("Kartoffeln (gekocht)", "Sahnesoße / Rahmsoße")),
        LabelRule("curry", "Curry / Pfannengericht", listOf("pan_fry", "warm_plate"), listOf("Currysoße (Kokos-Gemüse)", "Basmatireis (gekocht)")),
        LabelRule("stir fry", "Gemüsepfanne / Wok", listOf("pan_fry"), listOf("Brokkoli (gegart)", "Paprika (rot)")),
        LabelRule("wok", "Wok / Pfannengericht", listOf("pan_fry"), listOf("Paprika (rot)", "Sojasoße")),

        // Pizza & Flammkuchen
        LabelRule("pizza", "Pizza", listOf("pizza_flammkuchen"), listOf("Pizzateig (Weizen, gebacken)", "Mozzarella", "Tomatensoße (hausgemacht)")),
        LabelRule("flatbread", "Fladenbrot / Flammkuchen", listOf("pizza_flammkuchen", "wrap_doener"), listOf("Flammkuchenteig (gebacken)")),

        // Wrap, Döner, Burger, Sandwich
        LabelRule("wrap", "Wrap / Dürüm", listOf("wrap_doener"), listOf("Tortilla-Wrap (Weizen)", "Blattsalat / Feldsalat")),
        LabelRule("burrito", "Wrap / Burrito", listOf("wrap_doener"), listOf("Tortilla-Wrap (Weizen)", "Kidneybohnen (gekocht)")),
        LabelRule("taco", "Wrap / Taco", listOf("wrap_doener"), listOf("Tortilla-Wrap (Weizen)")),
        LabelRule("kebab", "Döner / Kebab", listOf("wrap_doener"), listOf("Fladenbrot / Pita (Weizen)", "Dönerfleisch (Hähnchen)")),
        LabelRule("falafel", "Falafel", listOf("wrap_doener", "salad_bowl"), listOf("Falafel (gebacken)", "Hummus (Kichererbsenmus)")),
        LabelRule("sandwich", "Belegtes Brot / Sandwich", listOf("bread_meal"), listOf("Vollkornbrot (Roggen)", "Gouda / Schnittkäse")),
        LabelRule("burger", "Burger / Brötchen", listOf("bread_meal", "warm_plate"), listOf("Weißbrot / Weizenbrötchen", "Rinderhackfleisch (gegart)")),

        // Brot & Backwaren
        LabelRule("bread", "Brot", listOf("bread_meal"), listOf("Vollkornbrot (Roggen)", "Mischbrot")),
        LabelRule("toast", "Toastbrot", listOf("bread_meal"), listOf("Toastbrot (Weizen)", "Vollkorntoast")),
        LabelRule("baguette", "Baguette / Weißbrot", listOf("bread_meal"), listOf("Weißbrot / Weizenbrötchen")),
        LabelRule("bagel", "Brötchen / Bagel", listOf("bread_meal"), listOf("Weißbrot / Weizenbrötchen")),
        LabelRule("pretzel", "Laugenbrezel", listOf("bread_meal", "snacks"), listOf("Laugenbrezel")),
        LabelRule("croissant", "Croissant", listOf("bread_meal", "snacks"), listOf("Croissant (Butter)")),
        LabelRule("bun", "Brötchen", listOf("bread_meal"), listOf("Weißbrot / Weizenbrötchen")),
        LabelRule("roll", "Brötchen", listOf("bread_meal"), listOf("Vollkornbrötchen")),
        LabelRule("baked goods", "Backwaren / Brot", listOf("bread_meal", "snacks"), listOf("Vollkornbrot (Roggen)")),

        // Frühstück: Haferbrei, Müsli, Joghurt, Smoothie
        LabelRule("porridge", "Haferbrei / Porridge", listOf("porridge_smoothie", "muesli_bowl"), listOf("Haferflocken (zart/kernig)", "Milch (1,5 %)")),
        LabelRule("oatmeal", "Haferflocken / Porridge", listOf("porridge_smoothie", "muesli_bowl"), listOf("Haferflocken (zart/kernig)")),
        LabelRule("oat", "Haferflocken", listOf("porridge_smoothie", "muesli_bowl"), listOf("Haferflocken (zart/kernig)")),
        LabelRule("muesli", "Müsli", listOf("muesli_bowl", "porridge_smoothie"), listOf("Haferflocken (zart/kernig)", "Naturjoghurt (3,5 %)")),
        LabelRule("granola", "Müsli / Granola", listOf("muesli_bowl"), listOf("Haferflocken (zart/kernig)")),
        LabelRule("cereal", "Müsli / Flocken", listOf("muesli_bowl", "porridge_smoothie"), listOf("Haferflocken (zart/kernig)", "Milch (1,5 %)")),
        LabelRule("yogurt", "Joghurt / Quark", listOf("muesli_bowl", "porridge_smoothie"), listOf("Naturjoghurt (3,5 %)", "Magerquark")),
        LabelRule("smoothie", "Smoothie", listOf("porridge_smoothie"), listOf("Beeren-Mix (Himbeeren/Blaubeeren)", "Banane")),
        LabelRule("milkshake", "Shake / Smoothie", listOf("porridge_smoothie"), listOf("Milch (1,5 %)", "Banane")),
        LabelRule("breakfast", "Frühstück", listOf("muesli_bowl", "bread_meal", "porridge_smoothie")),

        // Salat & Gemüse
        LabelRule("salad", "Salat", listOf("salad_bowl"), listOf("Blattsalat / Feldsalat", "Tomaten", "Gurke")),
        LabelRule("lettuce", "Blattsalat", listOf("salad_bowl"), listOf("Blattsalat / Feldsalat")),
        LabelRule("spinach", "Spinat", listOf("salad_bowl", "pan_fry"), listOf("Spinat (gegart)")),
        LabelRule("broccoli", "Brokkoli", listOf("warm_plate", "pan_fry", "casserole"), listOf("Brokkoli (gegart)")),
        LabelRule("cauliflower", "Blumenkohl", listOf("warm_plate", "casserole"), listOf("Blumenkohl (gegart)")),
        LabelRule("carrot", "Karotten", listOf("noodle_soup", "stew", "salad_bowl"), listOf("Karotten / Möhren")),
        LabelRule("tomato", "Tomaten", listOf("salad_bowl", "pasta_dish"), listOf("Tomaten")),
        LabelRule("cucumber", "Gurke", listOf("salad_bowl", "bread_meal"), listOf("Gurke")),
        LabelRule("pepper", "Paprika", listOf("pan_fry", "salad_bowl"), listOf("Paprika (rot)")),
        LabelRule("bell pepper", "Paprika", listOf("pan_fry", "salad_bowl"), listOf("Paprika (rot)")),
        LabelRule("zucchini", "Zucchini", listOf("pan_fry", "casserole"), listOf("Zucchini (gegart)")),
        LabelRule("mushroom", "Pilze / Champignons", listOf("pan_fry", "pizza_flammkuchen"), listOf("Champignons (frisch/gegart)")),
        LabelRule("onion", "Zwiebeln", listOf("pan_fry", "stew"), listOf("Zwiebeln")),
        LabelRule("corn", "Mais", listOf("salad_bowl", "pan_fry"), listOf("Mais (Zuckermais, abgetropft)")),
        LabelRule("pea", "Erbsen", listOf("warm_plate", "noodle_soup"), listOf("Erbsen (gekocht)")),
        LabelRule("bean", "Bohnen", listOf("stew", "salad_bowl"), listOf("Kidneybohnen (gekocht)")),
        LabelRule("lentil", "Linsen", listOf("stew", "warm_plate"), listOf("Linsen (gekocht)")),
        LabelRule("chickpea", "Kichererbsen", listOf("salad_bowl", "pan_fry"), listOf("Kichererbsen (gekocht)")),
        LabelRule("avocado", "Avocado", listOf("salad_bowl", "bread_meal"), listOf("Avocado")),
        LabelRule("cabbage", "Kohl", listOf("stew", "wrap_doener"), listOf("Weißkohl (gegart)")),
        LabelRule("asparagus", "Spargel", listOf("warm_plate"), listOf("Spargel (weiß/grün, gegart)")),
        LabelRule("vegetable", "Gemüse", listOf("salad_bowl", "pan_fry", "warm_plate")),
        LabelRule("greens", "Blattsalat / Grünzeug", listOf("salad_bowl"), listOf("Blattsalat / Feldsalat")),

        // Beilagen: Reis, Kartoffeln, Pommes
        LabelRule("rice", "Reis", listOf("warm_plate", "pan_fry"), listOf("Weißer Reis (gekocht)", "Naturreis / Vollkornreis (gekocht)")),
        LabelRule("risotto", "Risotto", listOf("warm_plate"), listOf("Risotto-Reis (gekocht)")),
        LabelRule("potato", "Kartoffeln", listOf("warm_plate", "stew", "casserole"), listOf("Kartoffeln (gekocht)")),
        LabelRule("french fries", "Pommes", listOf("warm_plate", "snacks"), listOf("Backofen-Pommes (ungefettet)")),
        LabelRule("fries", "Pommes", listOf("warm_plate", "snacks"), listOf("Backofen-Pommes (ungefettet)")),
        LabelRule("quinoa", "Quinoa", listOf("salad_bowl", "warm_plate"), listOf("Quinoa (gekocht)")),
        LabelRule("couscous", "Couscous", listOf("salad_bowl", "warm_plate"), listOf("Couscous (gekocht)")),

        // Fleisch, Fisch, Eier, Käse, Tofu
        LabelRule("chicken", "Hähnchen", listOf("warm_plate", "pan_fry", "salad_bowl"), listOf("Hähnchenbrust (gegart)")),
        LabelRule("poultry", "Geflügel", listOf("warm_plate", "pan_fry"), listOf("Hähnchenbrust (gegart)")),
        LabelRule("beef", "Rindfleisch", listOf("warm_plate", "stew"), listOf("Rindersteak (mager, gegart)")),
        LabelRule("steak", "Steak / Fleisch", listOf("warm_plate"), listOf("Rindersteak (mager, gegart)")),
        LabelRule("pork", "Schweinefleisch", listOf("warm_plate"), listOf("Schweineschnitzel (natur, gegart)")),
        LabelRule("schnitzel", "Schnitzel", listOf("warm_plate"), listOf("Schweineschnitzel (natur, gegart)")),
        LabelRule("sausage", "Wurst / Bratwurst", listOf("warm_plate", "stew"), listOf("Bratwurst (gebraten)")),
        LabelRule("ham", "Schinken", listOf("bread_meal", "pizza_flammkuchen"), listOf("Kochschinken (mager)")),
        LabelRule("meat", "Fleisch", listOf("warm_plate", "pan_fry")),
        LabelRule("salmon", "Lachs", listOf("warm_plate", "salad_bowl"), listOf("Lachs (gegart)")),
        LabelRule("fish", "Fisch", listOf("warm_plate", "salad_bowl"), listOf("Lachs (gegart)", "Kabeljau / Seelachs (gegart)")),
        LabelRule("tuna", "Thunfisch", listOf("salad_bowl", "pizza_flammkuchen"), listOf("Thunfisch (im eigenen Saft)")),
        LabelRule("shrimp", "Garnelen", listOf("pan_fry", "pasta_dish"), listOf("Garnelen (gegart)")),
        LabelRule("seafood", "Fisch / Meeresfrüchte", listOf("warm_plate", "pan_fry"), listOf("Lachs (gegart)")),
        LabelRule("tofu", "Tofu", listOf("pan_fry", "salad_bowl", "warm_plate"), listOf("Tofu (natur)")),
        LabelRule("egg", "Ei", listOf("bread_meal", "warm_plate", "salad_bowl"), listOf("Hühnerei (gekocht)")),
        LabelRule("omelette", "Omelett / Ei", listOf("pan_fry", "bread_meal"), listOf("Hühnerei (gekocht)")),
        LabelRule("cheese", "Käse", listOf("bread_meal", "pizza_flammkuchen", "casserole"), listOf("Gouda / Schnittkäse")),
        LabelRule("mozzarella", "Mozzarella", listOf("pizza_flammkuchen", "salad_bowl"), listOf("Mozzarella")),

        // Obst
        LabelRule("apple", "Apfel", listOf("snacks", "muesli_bowl"), listOf("Apfel")),
        LabelRule("banana", "Banane", listOf("snacks", "porridge_smoothie", "muesli_bowl"), listOf("Banane")),
        LabelRule("berry", "Beeren", listOf("muesli_bowl", "porridge_smoothie", "snacks"), listOf("Beeren-Mix (Himbeeren/Blaubeeren)")),
        LabelRule("strawberry", "Erdbeeren", listOf("muesli_bowl", "snacks"), listOf("Erdbeeren")),
        LabelRule("blueberry", "Blaubeeren", listOf("muesli_bowl", "snacks"), listOf("Blaubeeren / Heidelbeeren")),
        LabelRule("raspberry", "Himbeeren", listOf("muesli_bowl", "snacks"), listOf("Himbeeren")),
        LabelRule("orange", "Orange", listOf("snacks"), listOf("Orange")),
        LabelRule("citrus", "Zitrusfrucht", listOf("snacks"), listOf("Orange")),
        LabelRule("grape", "Weintrauben", listOf("snacks"), listOf("Weintrauben")),
        LabelRule("melon", "Melone", listOf("snacks"), listOf("Wassermelone")),
        LabelRule("kiwi", "Kiwi", listOf("snacks", "muesli_bowl"), listOf("Kiwi")),
        LabelRule("mango", "Mango", listOf("snacks", "porridge_smoothie"), listOf("Mango")),
        LabelRule("pear", "Birne", listOf("snacks"), listOf("Birne")),
        LabelRule("peach", "Pfirsich", listOf("snacks"), listOf("Pfirsich / Nektarine")),
        LabelRule("cherry", "Kirschen", listOf("snacks"), listOf("Kirschen (süß)")),
        LabelRule("fruit", "Obst", listOf("snacks", "muesli_bowl", "porridge_smoothie")),

        // Nüsse, Süßes, Kuchen, Getränke
        LabelRule("nut", "Nüsse", listOf("snacks", "muesli_bowl"), listOf("Walnüsse / Mandeln")),
        LabelRule("almond", "Mandeln", listOf("snacks", "muesli_bowl"), listOf("Mandeln")),
        LabelRule("walnut", "Walnüsse", listOf("snacks", "muesli_bowl"), listOf("Walnüsse")),
        LabelRule("chocolate", "Schokolade", listOf("snacks"), listOf("Zartbitterschokolade (70 %)", "Vollmilchschokolade")),
        LabelRule("cake", "Kuchen", listOf("snacks"), listOf("Rührkuchen / Marmorkuchen")),
        LabelRule("cheesecake", "Käsekuchen", listOf("snacks"), listOf("Käsekuchen")),
        LabelRule("cookie", "Kekse", listOf("snacks"), listOf("Butterkekse")),
        LabelRule("pastry", "Gebäck / Kuchen", listOf("snacks", "bread_meal"), listOf("Croissant (Butter)")),
        LabelRule("ice cream", "Eiscreme", listOf("snacks"), listOf("Eiscreme (Vanille)")),
        LabelRule("dessert", "Dessert / Süßes", listOf("snacks")),
        LabelRule("snack", "Snack", listOf("snacks")),
        LabelRule("chips", "Chips", listOf("snacks"), listOf("Kartoffelchips")),
        LabelRule("coffee", "Kaffee", listOf("snacks"), listOf("Cappuccino (mit Milch 1,5 %)", "Kaffee (schwarz, ungesüßt)")),
        LabelRule("tea", "Tee", listOf("snacks"), listOf("Grüner Tee / Kräutertee (ungesüßt)")),
        LabelRule("juice", "Saft", listOf("snacks", "porridge_smoothie"), listOf("Orangensaft (100 % Direktsaft)")),

        // Allgemeine Schüssel-/Teller-Labels (niedrige Priorität)
        LabelRule("bowl", "Schüssel-Gericht", listOf("salad_bowl", "muesli_bowl", "noodle_soup")),
        LabelRule("dish", "Warmes Gericht", listOf("warm_plate", "pan_fry", "pasta_dish")),
        LabelRule("meal", "Mahlzeit", listOf("warm_plate", "bread_meal")),
        LabelRule("cuisine", "Gericht", listOf("warm_plate", "pan_fry"))
    )

    private val ignoredGenericLabels = setOf(
        "tableware", "plate", "dishware", "serveware", "kitchen utensil", "cutlery",
        "spoon", "fork", "knife", "table", "wood", "furniture", "hand", "finger",
        "ingredient", "recipe", "produce", "natural foods", "staple food", "food",
        "superfood", "whole food", "plant", "flower", "room", "indoor", "napkin"
    )

    private fun matchesEnglishKeyword(labelLower: String, keyword: String): Boolean {
        val escaped = Regex.escape(keyword)
        // Match whole word/phrase, allowing standard English plural forms (s, es, or y -> ies)
        val pattern = if (keyword.endsWith("y") && keyword.length >= 3) {
            val stem = Regex.escape(keyword.dropLast(1))
            "(?<![a-z])(?:$escaped|${stem}ies)(?![a-z])"
        } else {
            "(?<![a-z])$escaped(?:e?s)?(?![a-z])"
        }
        return Regex(pattern).containsMatchIn(labelLower)
    }

    fun mapLabels(rawLabels: List<String>, catalog: List<FoodCatalogEntity>): MappedPhotoHints {
        val cleaned = rawLabels
            .map { it.trim() }
            .filter { it.isNotBlank() && it.lowercase() !in ignoredGenericLabels }

        val germanLabels = mutableListOf<String>()
        val templateScore = mutableMapOf<String, Int>()
        val catalogHintNames = linkedSetOf<String>()

        for (raw in cleaned) {
            val lower = raw.lowercase()
            var matchedAny = false
            for (rule in rules) {
                if (matchesEnglishKeyword(lower, rule.englishKeyword)) {
                    matchedAny = true
                    if (rule.germanLabel !in germanLabels) {
                        germanLabels.add(rule.germanLabel)
                    }
                    rule.templateIds.forEachIndexed { idx, tplId ->
                        val weight = if (idx == 0) 3 else 1
                        templateScore[tplId] = (templateScore[tplId] ?: 0) + weight
                    }
                    catalogHintNames.addAll(rule.catalogHints)
                }
            }
            // Falls bereits deutsch erkannt oder nicht im Mapping, aber kein generisches Störwort
            if (!matchedAny && lower !in ignoredGenericLabels) {
                // Direkt gegen Templates matchen
                DishQuestionTemplates.allTemplates.forEach { tpl ->
                    if (tpl.mlKeywords.any { matchesEnglishKeyword(lower, it) }) {
                        templateScore[tpl.id] = (templateScore[tpl.id] ?: 0) + 2
                    }
                }
            }
        }

        val rankedTemplates = if (templateScore.isNotEmpty()) {
            DishQuestionTemplates.allTemplates
                .sortedByDescending { templateScore[it.id] ?: 0 }
                .filter { (templateScore[it.id] ?: 0) > 0 }
        } else {
            DishQuestionTemplates.matchTemplatesForLabels(rawLabels)
        }

        val catalogByName = catalog.associateBy { it.name }
        val suggestedItems = catalogHintNames.mapNotNull { catalogByName[it] }.take(8)

        return MappedPhotoHints(
            germanLabels = germanLabels.take(6),
            suggestedTemplates = if (rankedTemplates.isNotEmpty()) rankedTemplates else DishQuestionTemplates.allTemplates,
            suggestedCatalogItems = suggestedItems
        )
    }
}
