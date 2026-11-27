package com.nutricheck.app.domain

import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.model.DraftIngredient

data class IngredientOption(
    val label: String,
    val catalogName: String,
    val defaultGrams: Double
)

data class DishQuestionStep(
    val id: String,
    val question: String,
    val multiSelect: Boolean,
    val options: List<IngredientOption>
)

data class DishTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val mlKeywords: List<String>,
    val steps: List<DishQuestionStep>
)

enum class PortionSize(val label: String, val multiplier: Double) {
    SMALL("Klein (0,7×)", 0.7),
    MEDIUM("Normal (1,0×)", 1.0),
    LARGE("Groß (1,4×)", 1.4)
}

/**
 * Einfacher 1-Tipp-Nachfrage-Assistent:
 * Statt blind Durchschnittswerte für "Nudelsuppe" zu raten, fragt die App kurz und
 * barrierefrei nach den entscheidenden Zutaten (Nudelsorte, Gemüse, Brühe, Portionsgröße).
 */
object DishQuestionTemplates {

    val allTemplates: List<DishTemplate> = listOf(
        DishTemplate(
            id = "noodle_soup",
            title = "Nudelsuppe / Suppe",
            subtitle = "Fragt Nudelsorte, Brühe & Einlagen genau ab",
            mlKeywords = listOf("soup", "noodle", "broth", "ramen", "bowl", "stew", "suppe"),
            steps = listOf(
                DishQuestionStep(
                    id = "noodle_type",
                    question = "1. Welche Nudeln sind drin?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Weiße Suppennudeln", "Suppennudeln (Weizen, gekocht)", 80.0),
                        IngredientOption("Vollkornnudeln", "Vollkornnudeln (gekocht)", 90.0),
                        IngredientOption("Dinkelnudeln", "Dinkelnudeln (gekocht)", 90.0),
                        IngredientOption("Linsennudeln", "Linsennudeln (gekocht)", 90.0)
                    )
                ),
                DishQuestionStep(
                    id = "broth_type",
                    question = "2. Welche Brühe ist die Basis?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Gemüsebrühe", "Klare Gemüsebrühe", 300.0),
                        IngredientOption("Hühnerbrühe", "Klare Hühnerbrühe", 300.0)
                    )
                ),
                DishQuestionStep(
                    id = "extras",
                    question = "3. Welche Zutaten / Einlagen sind wirklich drin? (antippen)",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Karotten", "Karotten / Möhren", 60.0),
                        IngredientOption("Lauch", "Lauch / Porree", 40.0),
                        IngredientOption("Sellerie", "Sellerie", 40.0),
                        IngredientOption("Erbsen", "Erbsen (gekocht)", 50.0),
                        IngredientOption("Kartoffeln", "Kartoffeln (gekocht)", 80.0),
                        IngredientOption("Linsen", "Linsen (gekocht)", 60.0),
                        IngredientOption("Hähnchen", "Hähnchenbrust (gegart)", 70.0),
                        IngredientOption("Ei", "Hühnerei (gekocht)", 60.0)
                    )
                )
            )
        ),
        DishTemplate(
            id = "pasta_dish",
            title = "Nudelgericht / Pasta",
            subtitle = "Fragt Nudelsorte, Soße & Extras ab",
            mlKeywords = listOf("pasta", "spaghetti", "macaroni", "penne", "noodle"),
            steps = listOf(
                DishQuestionStep(
                    id = "pasta_type",
                    question = "1. Welche Nudeln wurden verwendet?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Weizennudeln", "Weizennudeln (gekocht)", 180.0),
                        IngredientOption("Vollkornnudeln", "Vollkornnudeln (gekocht)", 180.0),
                        IngredientOption("Dinkelnudeln", "Dinkelnudeln (gekocht)", 180.0),
                        IngredientOption("Linsennudeln", "Linsennudeln (gekocht)", 180.0)
                    )
                ),
                DishQuestionStep(
                    id = "sauce",
                    question = "2. Welche Soße ist drauf?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Tomatensoße", "Tomatensoße (hausgemacht)", 130.0),
                        IngredientOption("Sahnesoße", "Sahnesoße / Rahmsoße", 110.0),
                        IngredientOption("Olivenöl", "Olivenöl", 15.0)
                    )
                ),
                DishQuestionStep(
                    id = "pasta_extras",
                    question = "3. Weitere Zutaten?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Käse", "Gouda / Schnittkäse", 25.0),
                        IngredientOption("Hackfleisch", "Rinderhackfleisch (gegart)", 100.0),
                        IngredientOption("Hähnchen", "Hähnchenbrust (gegart)", 100.0),
                        IngredientOption("Tofu", "Tofu (natur)", 100.0),
                        IngredientOption("Spinat", "Spinat (gegart)", 80.0),
                        IngredientOption("Brokkoli", "Brokkoli (gegart)", 100.0),
                        IngredientOption("Linsen", "Linsen (gekocht)", 80.0)
                    )
                )
            )
        ),
        DishTemplate(
            id = "bread_meal",
            title = "Brotzeit / Brötchen",
            subtitle = "Fragt Brotsorte & Belag genau ab",
            mlKeywords = listOf("bread", "sandwich", "toast", "roll", "baked", "brot"),
            steps = listOf(
                DishQuestionStep(
                    id = "bread_type",
                    question = "1. Welches Brot / Brötchen?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Vollkornbrot (2 Scheiben)", "Vollkornbrot (Roggen)", 100.0),
                        IngredientOption("Mischbrot (2 Scheiben)", "Mischbrot", 100.0),
                        IngredientOption("Weißbrot / Brötchen", "Weißbrot / Weizenbrötchen", 80.0),
                        IngredientOption("Knäckebrot (3 Scheiben)", "Knäckebrot (Vollkorn)", 36.0)
                    )
                ),
                DishQuestionStep(
                    id = "bread_toppings",
                    question = "2. Was ist drauf? (mehrere möglich)",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Butter", "Butter", 10.0),
                        IngredientOption("Frischkäse", "Frischkäse", 30.0),
                        IngredientOption("Käse", "Gouda / Schnittkäse", 35.0),
                        IngredientOption("Schinken / Aufschnitt", "Schinken / Aufschnitt", 35.0),
                        IngredientOption("Ei", "Hühnerei (gekocht)", 60.0),
                        IngredientOption("Avocado", "Avocado", 50.0),
                        IngredientOption("Marmelade", "Marmelade / Konfitüre", 25.0),
                        IngredientOption("Tomate", "Tomaten", 50.0),
                        IngredientOption("Gurke", "Gurke", 50.0)
                    )
                )
            )
        ),
        DishTemplate(
            id = "muesli_bowl",
            title = "Müsli / Haferflocken / Quark",
            subtitle = "Fragt Basis, Milch/Joghurt & Toppings ab",
            mlKeywords = listOf("cereal", "oat", "yogurt", "fruit", "berry", "breakfast", "muesli"),
            steps = listOf(
                DishQuestionStep(
                    id = "base",
                    question = "1. Welche Basis?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Haferflocken", "Haferflocken (zart/kernig)", 60.0),
                        IngredientOption("Magerquark", "Magerquark", 200.0),
                        IngredientOption("Naturjoghurt", "Naturjoghurt (3,5 %)", 200.0)
                    )
                ),
                DishQuestionStep(
                    id = "liquid",
                    question = "2. Flüssigkeit / Milchprodukt dazu?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Milch (1,5 %)", "Milch (1,5 %)", 150.0),
                        IngredientOption("Haferdrink", "Haferdrink (ungesüßt, Calcium)", 150.0),
                        IngredientOption("Naturjoghurt", "Naturjoghurt (3,5 %)", 100.0),
                        IngredientOption("Magerquark", "Magerquark", 100.0)
                    )
                ),
                DishQuestionStep(
                    id = "toppings",
                    question = "3. Obst, Nüsse & Samen?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Beeren-Mix", "Beeren-Mix (Himbeeren/Blaubeeren)", 80.0),
                        IngredientOption("Banane", "Banane", 100.0),
                        IngredientOption("Apfel", "Apfel", 100.0),
                        IngredientOption("Walnüsse / Mandeln", "Walnüsse / Mandeln", 20.0),
                        IngredientOption("Leinsamen / Chia", "Leinsamen / Chiasamen", 15.0)
                    )
                )
            )
        ),
        DishTemplate(
            id = "salad_bowl",
            title = "Salat / Gemüse-Bowl",
            subtitle = "Fragt Gemüse, Eiweiß & Dressing ab",
            mlKeywords = listOf("salad", "vegetable", "greens", "leaf", "bowl", "salat"),
            steps = listOf(
                DishQuestionStep(
                    id = "salad_base",
                    question = "1. Welche Gemüse-Zutaten sind drin?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Blattsalat", "Blattsalat / Feldsalat", 80.0),
                        IngredientOption("Tomaten", "Tomaten", 80.0),
                        IngredientOption("Gurke", "Gurke", 80.0),
                        IngredientOption("Paprika", "Paprika (rot)", 70.0),
                        IngredientOption("Karotten", "Karotten / Möhren", 60.0),
                        IngredientOption("Avocado", "Avocado", 60.0)
                    )
                ),
                DishQuestionStep(
                    id = "salad_protein",
                    question = "2. Sättigungs- & Eiweiß-Zutaten?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Kichererbsen", "Kichererbsen (gekocht)", 80.0),
                        IngredientOption("Kidneybohnen", "Kidneybohnen (gekocht)", 80.0),
                        IngredientOption("Hähnchen", "Hähnchenbrust (gegart)", 100.0),
                        IngredientOption("Lachs", "Lachs (gegart)", 100.0),
                        IngredientOption("Ei", "Hühnerei (gekocht)", 60.0),
                        IngredientOption("Käse", "Gouda / Schnittkäse", 40.0),
                        IngredientOption("Tofu", "Tofu (natur)", 100.0),
                        IngredientOption("Dressing (Essig/Öl)", "Salatdressing (Essig & Öl)", 25.0)
                    )
                )
            )
        ),
        DishTemplate(
            id = "warm_plate",
            title = "Reis-, Kartoffel- oder Eintopfgericht",
            subtitle = "Fragt Beilage, Gemüse & Protein genau ab",
            mlKeywords = listOf("rice", "potato", "meat", "fish", "chicken", "curry", "dish", "plate", "food", "meal"),
            steps = listOf(
                DishQuestionStep(
                    id = "carb_base",
                    question = "1. Welche Beilage / Basis?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Kartoffeln", "Kartoffeln (gekocht)", 200.0),
                        IngredientOption("Weißer Reis", "Weißer Reis (gekocht)", 180.0),
                        IngredientOption("Naturreis / Vollkorn", "Naturreis / Vollkornreis (gekocht)", 180.0),
                        IngredientOption("Quinoa", "Quinoa (gekocht)", 160.0),
                        IngredientOption("Linsen", "Linsen (gekocht)", 180.0)
                    )
                ),
                DishQuestionStep(
                    id = "protein_part",
                    question = "2. Welche Eiweißquelle?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Hähnchenbrust", "Hähnchenbrust (gegart)", 120.0),
                        IngredientOption("Lachs", "Lachs (gegart)", 125.0),
                        IngredientOption("Rinderhack", "Rinderhackfleisch (gegart)", 120.0),
                        IngredientOption("Tofu", "Tofu (natur)", 120.0),
                        IngredientOption("Kichererbsen", "Kichererbsen (gekocht)", 100.0)
                    )
                ),
                DishQuestionStep(
                    id = "veg_part",
                    question = "3. Welches Gemüse & Öl/Soße?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Brokkoli", "Brokkoli (gegart)", 120.0),
                        IngredientOption("Karotten", "Karotten / Möhren", 80.0),
                        IngredientOption("Erbsen", "Erbsen (gekocht)", 80.0),
                        IngredientOption("Paprika", "Paprika (rot)", 80.0),
                        IngredientOption("Spinat", "Spinat (gegart)", 100.0),
                        IngredientOption("Olivenöl (1 EL)", "Olivenöl", 10.0),
                        IngredientOption("Tomatensoße", "Tomatensoße (hausgemacht)", 100.0)
                    )
                )
            )
        )
    )

    fun matchTemplatesForLabels(labels: List<String>): List<DishTemplate> {
        val lower = labels.map { it.lowercase() }
        val scored = allTemplates.map { tpl ->
            val hits = tpl.mlKeywords.count { kw -> lower.any { it.contains(kw) } }
            tpl to hits
        }.sortedByDescending { it.second }
        val matched = scored.filter { it.second > 0 }.map { it.first }
        return if (matched.isNotEmpty()) matched else allTemplates
    }

    fun buildIngredientsFromSelection(
        selectedOptions: List<IngredientOption>,
        portionSize: PortionSize,
        catalog: List<FoodCatalogEntity>
    ): List<DraftIngredient> {
        val byName = catalog.associateBy { it.name }
        return selectedOptions.mapNotNull { opt ->
            val item = byName[opt.catalogName] ?: return@mapNotNull null
            DraftIngredient(
                name = item.name,
                grams = (opt.defaultGrams * portionSize.multiplier).toInt().toDouble().coerceAtLeast(5.0),
                per100g = item.per100gProfile(),
                fromDatabase = true
            )
        }
    }
}
