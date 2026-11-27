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
 * Einfacher 1-Tipp-Nachfrage-Assistent mit 14 typischen Alltagsgerichten.
 * Fragt gezielt nach den versteckten Nährstoff-Treibern (Vollkorn vs. Weißmehl,
 * Öl/Butter/Sahne, Käse, Soße, Gemüse-Anteil), statt blind Durchschnittswerte zu raten.
 */
object DishQuestionTemplates {

    val allTemplates: List<DishTemplate> = listOf(
        // 1. Nudelsuppe / Klare Suppe
        DishTemplate(
            id = "noodle_soup",
            title = "Nudelsuppe / Klare Suppe",
            subtitle = "Fragt Nudelsorte, Brühe, Öl & Einlagen genau ab",
            mlKeywords = listOf("soup", "noodle", "broth", "ramen", "suppe", "nudelsuppe"),
            steps = listOf(
                DishQuestionStep(
                    id = "noodle_type",
                    question = "1. Welche Nudeln sind drin?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Weiße Suppennudeln", "Suppennudeln (Weizen, gekocht)", 80.0),
                        IngredientOption("Vollkornnudeln", "Vollkornnudeln (gekocht)", 90.0),
                        IngredientOption("Dinkelnudeln", "Dinkelnudeln (gekocht)", 90.0),
                        IngredientOption("Linsennudeln", "Linsennudeln (gekocht)", 90.0),
                        IngredientOption("Reisnudeln", "Reisnudeln (gekocht)", 90.0)
                    )
                ),
                DishQuestionStep(
                    id = "broth_type",
                    question = "2. Welche Brühe ist die Basis?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Gemüsebrühe", "Klare Gemüsebrühe", 300.0),
                        IngredientOption("Hühnerbrühe", "Klare Hühnerbrühe", 300.0),
                        IngredientOption("Rinderbrühe", "Klare Rinderbrühe", 300.0)
                    )
                ),
                DishQuestionStep(
                    id = "extras",
                    question = "3. Welche Zutaten / Einlagen sind wirklich drin?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Karotten", "Karotten / Möhren", 60.0),
                        IngredientOption("Lauch", "Lauch / Porree", 40.0),
                        IngredientOption("Sellerie", "Sellerie", 40.0),
                        IngredientOption("Erbsen", "Erbsen (gekocht)", 50.0),
                        IngredientOption("Kartoffeln", "Kartoffeln (gekocht)", 80.0),
                        IngredientOption("Linsen", "Linsen (gekocht)", 60.0),
                        IngredientOption("Hähnchen", "Hähnchenbrust (gegart)", 70.0),
                        IngredientOption("Ei", "Hühnerei (gekocht)", 60.0),
                        IngredientOption("Etwas Öl (1 TL)", "Olivenöl", 5.0)
                    )
                )
            )
        ),

        // 2. Eintopf (Linsen, Kartoffel, Erbsen, Gemüse)
        DishTemplate(
            id = "stew",
            title = "Eintopf (Linsen / Kartoffel / Gemüse)",
            subtitle = "Fragt Basis, Gemüse-Anteil, Einlage & Fett/Sahne ab",
            mlKeywords = listOf("stew", "chili", "lentil", "bean", "eintopf", "linseneintopf", "goulash"),
            steps = listOf(
                DishQuestionStep(
                    id = "stew_base",
                    question = "1. Was ist die Hauptbasis des Eintopfs?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Linsen", "Linsen (gekocht)", 180.0),
                        IngredientOption("Kartoffeln", "Kartoffeln (gekocht)", 200.0),
                        IngredientOption("Schälerbsen", "Schälerbsen (gekocht)", 180.0),
                        IngredientOption("Weiße Bohnen", "Weiße Bohnen (gekocht)", 160.0),
                        IngredientOption("Kichererbsen", "Kichererbsen (gekocht)", 160.0),
                        IngredientOption("Gemüsebrühe", "Klare Gemüsebrühe", 250.0)
                    )
                ),
                DishQuestionStep(
                    id = "stew_veg",
                    question = "2. Welches Gemüse ist im Eintopf?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Karotten", "Karotten / Möhren", 80.0),
                        IngredientOption("Lauch", "Lauch / Porree", 60.0),
                        IngredientOption("Sellerie", "Sellerie", 50.0),
                        IngredientOption("Grüne Bohnen", "Grüne Bohnen (gegart)", 90.0),
                        IngredientOption("Wirsing / Kohl", "Wirsing (gegart)", 100.0),
                        IngredientOption("Tomaten", "Passierte Tomaten (ungewürzt)", 100.0),
                        IngredientOption("Zwiebeln", "Zwiebeln", 40.0)
                    )
                ),
                DishQuestionStep(
                    id = "stew_extras",
                    question = "3. Einlage & versteckte Fette (Wurst, Öl, Sahne)?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Wiener Würstchen", "Wiener Würstchen", 60.0),
                        IngredientOption("Räuchertofu", "Räuchertofu", 80.0),
                        IngredientOption("Hähnchen", "Hähnchenbrust (gegart)", 80.0),
                        IngredientOption("Olivenöl / Rapsöl (1 EL)", "Rapsöl", 10.0),
                        IngredientOption("Schuss Sahne / Schmand", "Schmand (24 % Fett)", 30.0),
                        IngredientOption("Vollkornbrot dazu", "Vollkornbrot (Roggen)", 50.0)
                    )
                )
            )
        ),

        // 3. Cremesuppe (Kürbis, Tomate, Brokkoli)
        DishTemplate(
            id = "cream_soup",
            title = "Cremesuppe (Kürbis / Tomate / Gemüse)",
            subtitle = "Fragt Gemüse, Sahne/Kokosmilch & Toppings genau ab",
            mlKeywords = listOf("pumpkin", "bisque", "chowder", "cremesuppe", "kürbissuppe", "tomatensuppe"),
            steps = listOf(
                DishQuestionStep(
                    id = "cream_base",
                    question = "1. Aus welchem Gemüse besteht die Suppe?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Kürbis (Hokkaido)", "Kürbis (Hokkaido, gegart)", 220.0),
                        IngredientOption("Tomaten", "Passierte Tomaten (ungewürzt)", 250.0),
                        IngredientOption("Brokkoli", "Brokkoli (gegart)", 200.0),
                        IngredientOption("Kartoffel-Lauch", "Kartoffeln (gekocht)", 200.0),
                        IngredientOption("Rote Linsen", "Rote Linsen (gekocht)", 180.0)
                    )
                ),
                DishQuestionStep(
                    id = "cream_fat",
                    question = "2. Womit wurde verfeinert? (wichtiger Kalorien-Treiber!)",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Nur Gemüsebrühe (leicht)", "Klare Gemüsebrühe", 200.0),
                        IngredientOption("Schlagsahne (30 %)", "Schlagsahne (30 % Fett)", 40.0),
                        IngredientOption("Kochsahne (15 %)", "Kochsahne (15 % Fett)", 50.0),
                        IngredientOption("Kokosmilch", "Kokosmilch (vollfett)", 70.0),
                        IngredientOption("Crème fraîche", "Crème fraîche (30 % Fett)", 30.0),
                        IngredientOption("Olivenöl / Butter", "Olivenöl", 10.0)
                    )
                ),
                DishQuestionStep(
                    id = "cream_top",
                    question = "3. Toppings & Brot dazu?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Kürbiskerne", "Kürbiskerne", 15.0),
                        IngredientOption("Croûtons", "Croûtons (geröstetes Brot)", 20.0),
                        IngredientOption("Vollkornbrot (1 Scheibe)", "Vollkornbrot (Roggen)", 50.0),
                        IngredientOption("Weißbrot / Brötchen", "Weißbrot / Weizenbrötchen", 60.0)
                    )
                )
            )
        ),

        // 4. Nudelgericht / Pasta
        DishTemplate(
            id = "pasta_dish",
            title = "Nudelgericht / Pasta",
            subtitle = "Fragt Nudelsorte, Soße, Käse & Gemüse/Protein ab",
            mlKeywords = listOf("pasta", "spaghetti", "macaroni", "penne", "tagliatelle", "fusilli", "nudeln"),
            steps = listOf(
                DishQuestionStep(
                    id = "pasta_type",
                    question = "1. Welche Nudeln wurden verwendet?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Weizennudeln", "Weizennudeln (gekocht)", 180.0),
                        IngredientOption("Vollkornnudeln", "Vollkornnudeln (gekocht)", 180.0),
                        IngredientOption("Dinkelnudeln", "Dinkelnudeln (gekocht)", 180.0),
                        IngredientOption("Linsennudeln", "Linsennudeln (gekocht)", 180.0),
                        IngredientOption("Spätzle", "Spätzle (Eierspätzle, gekocht)", 180.0),
                        IngredientOption("Gnocchi", "Gnocchi (gekocht)", 180.0)
                    )
                ),
                DishQuestionStep(
                    id = "sauce",
                    question = "2. Welche Soße ist drauf?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Tomatensoße", "Tomatensoße (hausgemacht)", 130.0),
                        IngredientOption("Bolognesesoße", "Bolognesesoße (Rind & Tomate)", 150.0),
                        IngredientOption("Sahnesoße", "Sahnesoße / Rahmsoße", 110.0),
                        IngredientOption("Pesto (grün)", "Pesto (grün, Basilikum)", 35.0),
                        IngredientOption("Pesto (rot)", "Pesto (rot, getrocknete Tomaten)", 35.0),
                        IngredientOption("Olivenöl (1,5 EL)", "Olivenöl", 15.0)
                    )
                ),
                DishQuestionStep(
                    id = "pasta_extras",
                    question = "3. Käse, Eiweiß & Gemüse?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Parmesan (gerieben)", "Parmesan (gerieben)", 20.0),
                        IngredientOption("Gouda / Reibekäse", "Gouda / Schnittkäse", 30.0),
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

        // 5. Pfannengericht / Gemüsepfanne / Curry
        DishTemplate(
            id = "pan_fry",
            title = "Pfannengericht / Gemüsepfanne / Curry",
            subtitle = "Fragt Bratfett, Gemüse, Protein, Beilage & Soße ab",
            mlKeywords = listOf("stir fry", "curry", "wok", "skillet", "pan", "saute", "pfanne", "gemüsepfanne"),
            steps = listOf(
                DishQuestionStep(
                    id = "pan_fat",
                    question = "1. Womit wurde gebraten? (versteckter Kalorien-Treiber)",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Rapsöl (1 EL)", "Rapsöl", 10.0),
                        IngredientOption("Olivenöl (1 EL)", "Olivenöl", 10.0),
                        IngredientOption("Butter (1 EL)", "Butter", 12.0),
                        IngredientOption("Kokosöl (1 EL)", "Kokosöl", 10.0),
                        IngredientOption("Viel Öl (2 EL)", "Rapsöl", 20.0)
                    )
                ),
                DishQuestionStep(
                    id = "pan_veg",
                    question = "2. Welches Gemüse ist in der Pfanne?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Brokkoli", "Brokkoli (gegart)", 100.0),
                        IngredientOption("Paprika", "Paprika (rot)", 90.0),
                        IngredientOption("Zucchini", "Zucchini (gegart)", 100.0),
                        IngredientOption("Karotten", "Karotten / Möhren", 80.0),
                        IngredientOption("Champignons", "Champignons (frisch/gegart)", 100.0),
                        IngredientOption("Spinat", "Spinat (gegart)", 90.0),
                        IngredientOption("Zwiebeln", "Zwiebeln", 50.0)
                    )
                ),
                DishQuestionStep(
                    id = "pan_protein_base",
                    question = "3. Protein, Beilage & Soße?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Hähnchenbrust", "Hähnchenbrust (gegart)", 120.0),
                        IngredientOption("Tofu / Räuchertofu", "Tofu (natur)", 120.0),
                        IngredientOption("Kichererbsen", "Kichererbsen (gekocht)", 100.0),
                        IngredientOption("Garnelen", "Garnelen (gegart)", 100.0),
                        IngredientOption("Naturreis (Vollkorn)", "Naturreis / Vollkornreis (gekocht)", 150.0),
                        IngredientOption("Weißer Reis / Basmati", "Basmatireis (gekocht)", 150.0),
                        IngredientOption("Kartoffeln", "Kartoffeln (gekocht)", 180.0),
                        IngredientOption("Kokosmilch / Currysoße", "Currysoße (Kokos-Gemüse)", 120.0),
                        IngredientOption("Sojasoße (1 EL)", "Sojasoße", 15.0)
                    )
                )
            )
        ),

        // 6. Auflauf / Gratin
        DishTemplate(
            id = "casserole",
            title = "Auflauf / Gratin / Lasagne",
            subtitle = "Fragt Basis, Soße (Sahne/Tomate) & Käse zum Überbacken",
            mlKeywords = listOf("casserole", "gratin", "lasagna", "baked", "auflauf", "lasagne"),
            steps = listOf(
                DishQuestionStep(
                    id = "cass_base",
                    question = "1. Was ist die Hauptbasis im Auflauf?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Kartoffeln", "Kartoffeln (gekocht)", 200.0),
                        IngredientOption("Weizennudeln", "Weizennudeln (gekocht)", 160.0),
                        IngredientOption("Vollkornnudeln", "Vollkornnudeln (gekocht)", 160.0),
                        IngredientOption("Brokkoli", "Brokkoli (gegart)", 140.0),
                        IngredientOption("Blumenkohl", "Blumenkohl (gegart)", 140.0),
                        IngredientOption("Spinat", "Spinat (gegart)", 120.0),
                        IngredientOption("Zucchini", "Zucchini (gegart)", 120.0)
                    )
                ),
                DishQuestionStep(
                    id = "cass_sauce",
                    question = "2. Welche Soße bindet den Auflauf?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Sahnesoße", "Sahnesoße / Rahmsoße", 120.0),
                        IngredientOption("Béchamelsoße", "Béchamelsoße", 120.0),
                        IngredientOption("Tomatensoße (leichter)", "Tomatensoße (hausgemacht)", 130.0),
                        IngredientOption("Kochsahne (15 %)", "Kochsahne (15 % Fett)", 90.0),
                        IngredientOption("Ei-Milch-Guss", "Hühnerei (gekocht)", 60.0)
                    )
                ),
                DishQuestionStep(
                    id = "cass_cheese_protein",
                    question = "3. Käse zum Überbacken & Einlage?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Wenig Käse (25 g)", "Gouda / Schnittkäse", 25.0),
                        IngredientOption("Viel Käse (55 g)", "Gouda / Schnittkäse", 55.0),
                        IngredientOption("Mozzarella", "Mozzarella", 60.0),
                        IngredientOption("Feta", "Feta / Hirtenkäse", 50.0),
                        IngredientOption("Hackfleisch", "Rinderhackfleisch (gegart)", 100.0),
                        IngredientOption("Kochschinken", "Kochschinken (mager)", 50.0),
                        IngredientOption("Linsen", "Linsen (gekocht)", 100.0)
                    )
                )
            )
        ),

        // 7. Pizza / Flammkuchen
        DishTemplate(
            id = "pizza_flammkuchen",
            title = "Pizza / Flammkuchen",
            subtitle = "Fragt Teig (Weizen/Vollkorn), Soße, Käse & Belag ab",
            mlKeywords = listOf("pizza", "flatbread", "flammkuchen", "pie", "crust", "margherita"),
            steps = listOf(
                DishQuestionStep(
                    id = "pizza_dough",
                    question = "1. Welcher Boden / Teig?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Weizen-Pizzateig", "Pizzateig (Weizen, gebacken)", 180.0),
                        IngredientOption("Vollkorn-Pizzateig", "Pizzateig (Vollkorn, gebacken)", 180.0),
                        IngredientOption("Flammkuchenteig (dünn)", "Flammkuchenteig (gebacken)", 120.0)
                    )
                ),
                DishQuestionStep(
                    id = "pizza_sauce",
                    question = "2. Welche Basis-Soße / Creme?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Tomatensoße", "Tomatensoße (hausgemacht)", 70.0),
                        IngredientOption("Crème fraîche / Schmand", "Crème fraîche (30 % Fett)", 60.0),
                        IngredientOption("Saure Sahne (leichter)", "Saure Sahne (10 % Fett)", 60.0)
                    )
                ),
                DishQuestionStep(
                    id = "pizza_cheese_top",
                    question = "3. Käse & Belag (alle zutreffenden antippen)",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Mozzarella (normal)", "Mozzarella", 80.0),
                        IngredientOption("Gouda / Reibekäse", "Gouda / Schnittkäse", 70.0),
                        IngredientOption("Champignons", "Champignons (frisch/gegart)", 50.0),
                        IngredientOption("Paprika", "Paprika (rot)", 50.0),
                        IngredientOption("Spinat", "Spinat (gegart)", 60.0),
                        IngredientOption("Rucola", "Rucola", 30.0),
                        IngredientOption("Zwiebeln", "Zwiebeln", 35.0),
                        IngredientOption("Oliven", "Oliven (schwarz/grün)", 25.0),
                        IngredientOption("Salami", "Salami", 40.0),
                        IngredientOption("Kochschinken", "Kochschinken (mager)", 45.0),
                        IngredientOption("Thunfisch", "Thunfisch (im eigenen Saft)", 60.0)
                    )
                )
            )
        ),

        // 8. Wrap / Döner / Dürüm
        DishTemplate(
            id = "wrap_doener",
            title = "Wrap / Döner / Dürüm",
            subtitle = "Fragt Brot/Wrap, Füllung, Salat & Soße genau ab",
            mlKeywords = listOf("wrap", "burrito", "taco", "kebab", "doner", "döner", "dürüm", "falafel", "pita"),
            steps = listOf(
                DishQuestionStep(
                    id = "wrap_shell",
                    question = "1. Welches Brot / welcher Wrap?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Fladenbrot (Döner)", "Fladenbrot / Pita (Weizen)", 110.0),
                        IngredientOption("Weizen-Wrap / Dürüm", "Tortilla-Wrap (Weizen)", 75.0),
                        IngredientOption("Vollkorn-Wrap", "Tortilla-Wrap (Vollkorn)", 75.0)
                    )
                ),
                DishQuestionStep(
                    id = "wrap_protein",
                    question = "2. Welche Hauptfüllung?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Hähnchen-Döner", "Dönerfleisch (Hähnchen)", 130.0),
                        IngredientOption("Kalb/Rind-Döner", "Dönerfleisch (Kalb/Rind)", 130.0),
                        IngredientOption("Falafel", "Falafel (gebacken)", 110.0),
                        IngredientOption("Hähnchenbrust", "Hähnchenbrust (gegart)", 100.0),
                        IngredientOption("Feta / Hirtenkäse", "Feta / Hirtenkäse", 50.0),
                        IngredientOption("Kidneybohnen", "Kidneybohnen (gekocht)", 80.0),
                        IngredientOption("Räuchertofu", "Räuchertofu", 90.0)
                    )
                ),
                DishQuestionStep(
                    id = "wrap_veg_sauce",
                    question = "3. Salat, Gemüse & Soße?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Salat / Kohl", "Weißkohl (gegart)", 60.0),
                        IngredientOption("Tomaten", "Tomaten", 50.0),
                        IngredientOption("Gurke", "Gurke", 50.0),
                        IngredientOption("Zwiebeln", "Zwiebeln", 25.0),
                        IngredientOption("Knoblauch- / Tzatziki-Soße", "Tzatziki / Knoblauchsoße (Joghurt)", 45.0),
                        IngredientOption("Hummus", "Hummus (Kichererbsenmus)", 45.0),
                        IngredientOption("Frischkäse", "Frischkäse", 30.0)
                    )
                )
            )
        ),

        // 9. Brotzeit / Brötchen
        DishTemplate(
            id = "bread_meal",
            title = "Brotzeit / Brötchen",
            subtitle = "Fragt Brotsorte, Streichfett & Belag genau ab",
            mlKeywords = listOf("bread", "sandwich", "toast", "roll", "bagel", "pretzel", "brot", "brötchen"),
            steps = listOf(
                DishQuestionStep(
                    id = "bread_type",
                    question = "1. Welches Brot / Brötchen?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Vollkornbrot (2 Scheiben)", "Vollkornbrot (Roggen)", 100.0),
                        IngredientOption("Dinkelvollkornbrot (2 Sch.)", "Dinkelvollkornbrot", 100.0),
                        IngredientOption("Mischbrot (2 Scheiben)", "Mischbrot", 100.0),
                        IngredientOption("Vollkornbrötchen", "Vollkornbrötchen", 75.0),
                        IngredientOption("Weißbrot / Brötchen", "Weißbrot / Weizenbrötchen", 80.0),
                        IngredientOption("Knäckebrot (3 Scheiben)", "Knäckebrot (Vollkorn)", 36.0),
                        IngredientOption("Laugenbrezel", "Laugenbrezel", 85.0)
                    )
                ),
                DishQuestionStep(
                    id = "bread_spread",
                    question = "2. Streichfett oder Aufstrich?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Butter (dünn)", "Butter", 10.0),
                        IngredientOption("Margarine", "Pflanzenmargarine", 10.0),
                        IngredientOption("Frischkäse", "Frischkäse", 30.0),
                        IngredientOption("Hummus", "Hummus (Kichererbsenmus)", 40.0),
                        IngredientOption("Kräuterquark", "Kräuterquark", 45.0),
                        IngredientOption("Avocado", "Avocado", 50.0),
                        IngredientOption("Marmelade", "Marmelade / Konfitüre", 25.0),
                        IngredientOption("Erdnussmus (100 %)", "Erdnussmus (100 % Erdnüsse)", 20.0)
                    )
                ),
                DishQuestionStep(
                    id = "bread_toppings",
                    question = "3. Belag & Rohkost dazu?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Gouda / Käse", "Gouda / Schnittkäse", 35.0),
                        IngredientOption("Schinken / Aufschnitt", "Schinken / Aufschnitt", 35.0),
                        IngredientOption("Salami", "Salami", 30.0),
                        IngredientOption("Räucherlachs", "Räucherlachs", 45.0),
                        IngredientOption("Ei", "Hühnerei (gekocht)", 60.0),
                        IngredientOption("Tomate", "Tomaten", 60.0),
                        IngredientOption("Gurke", "Gurke", 60.0),
                        IngredientOption("Paprika", "Paprika (rot)", 60.0)
                    )
                )
            )
        ),

        // 10. Haferbrei / Porridge / Smoothie
        DishTemplate(
            id = "porridge_smoothie",
            title = "Haferbrei / Porridge / Smoothie",
            subtitle = "Fragt Basis, Flüssigkeit, Obst, Samen & Süßung ab",
            mlKeywords = listOf("porridge", "oatmeal", "smoothie", "shake", "juice", "haferbrei", "overnight"),
            steps = listOf(
                DishQuestionStep(
                    id = "por_base",
                    question = "1. Basis (Flocken / Joghurt / Gemüse)?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Haferflocken (60 g)", "Haferflocken (zart/kernig)", 60.0),
                        IngredientOption("Dinkelflocken (60 g)", "Dinkelflocken (Vollkorn)", 60.0),
                        IngredientOption("Haferkleie (2 EL)", "Haferkleie", 20.0),
                        IngredientOption("Magerquark", "Magerquark", 150.0),
                        IngredientOption("Skyr", "Skyr (natur)", 150.0),
                        IngredientOption("Babyspinat (Smoothie)", "Babyspinat (roh)", 50.0)
                    )
                ),
                DishQuestionStep(
                    id = "por_liquid",
                    question = "2. Flüssigkeit?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Milch (1,5 %)", "Milch (1,5 %)", 200.0),
                        IngredientOption("Vollmilch (3,5 %)", "Vollmilch (3,5 %)", 200.0),
                        IngredientOption("Haferdrink (ungesüßt)", "Haferdrink (ungesüßt, Calcium)", 200.0),
                        IngredientOption("Sojadrink (ungesüßt)", "Sojadrink (ungesüßt, Calcium)", 200.0),
                        IngredientOption("Naturjoghurt (3,5 %)", "Naturjoghurt (3,5 %)", 150.0),
                        IngredientOption("Orangensaft", "Orangensaft (100 % Direktsaft)", 150.0)
                    )
                ),
                DishQuestionStep(
                    id = "por_toppings",
                    question = "3. Obst, Samen, Nussmus & Süßung?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Beeren-Mix", "Beeren-Mix (Himbeeren/Blaubeeren)", 100.0),
                        IngredientOption("Banane", "Banane", 110.0),
                        IngredientOption("Apfel", "Apfel", 120.0),
                        IngredientOption("Leinsamen / Chia", "Leinsamen / Chiasamen", 15.0),
                        IngredientOption("Walnüsse / Mandeln", "Walnüsse / Mandeln", 20.0),
                        IngredientOption("Mandelmus / Erdnussmus", "Mandelmus (100 % Mandeln)", 15.0),
                        IngredientOption("Honig (1 TL)", "Honig", 10.0)
                    )
                )
            )
        ),

        // 11. Müsli / Quark-Bowl
        DishTemplate(
            id = "muesli_bowl",
            title = "Müsli / Haferflocken / Quark",
            subtitle = "Fragt Basis, Milch/Joghurt & Toppings ab",
            mlKeywords = listOf("cereal", "oat", "yogurt", "fruit", "berry", "breakfast", "muesli", "granola", "quark"),
            steps = listOf(
                DishQuestionStep(
                    id = "base",
                    question = "1. Welche Basis?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Haferflocken", "Haferflocken (zart/kernig)", 60.0),
                        IngredientOption("Magerquark", "Magerquark", 200.0),
                        IngredientOption("Skyr (natur)", "Skyr (natur)", 200.0),
                        IngredientOption("Naturjoghurt (3,5 %)", "Naturjoghurt (3,5 %)", 200.0),
                        IngredientOption("Sojajoghurt", "Sojajoghurt (ungesüßt, Calcium)", 200.0)
                    )
                ),
                DishQuestionStep(
                    id = "liquid",
                    question = "2. Flüssigkeit / Milchprodukt dazu?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Milch (1,5 %)", "Milch (1,5 %)", 150.0),
                        IngredientOption("Haferdrink", "Haferdrink (ungesüßt, Calcium)", 150.0),
                        IngredientOption("Sojadrink", "Sojadrink (ungesüßt, Calcium)", 150.0),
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
                        IngredientOption("Kiwi", "Kiwi", 90.0),
                        IngredientOption("Walnüsse / Mandeln", "Walnüsse / Mandeln", 20.0),
                        IngredientOption("Leinsamen / Chia", "Leinsamen / Chiasamen", 15.0),
                        IngredientOption("Kürbiskerne", "Kürbiskerne", 15.0)
                    )
                )
            )
        ),

        // 12. Salat / Gemüse-Bowl
        DishTemplate(
            id = "salad_bowl",
            title = "Salat / Gemüse-Bowl",
            subtitle = "Fragt Gemüse, Eiweiß, Kerne & Dressing genau ab",
            mlKeywords = listOf("salad", "vegetable", "greens", "leaf", "bowl", "salat", "lettuce"),
            steps = listOf(
                DishQuestionStep(
                    id = "salad_base",
                    question = "1. Welche Gemüse-Zutaten sind drin?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Blattsalat / Feldsalat", "Blattsalat / Feldsalat", 80.0),
                        IngredientOption("Rucola", "Rucola", 50.0),
                        IngredientOption("Tomaten", "Tomaten", 80.0),
                        IngredientOption("Gurke", "Gurke", 80.0),
                        IngredientOption("Paprika", "Paprika (rot)", 70.0),
                        IngredientOption("Karotten", "Karotten / Möhren", 60.0),
                        IngredientOption("Avocado", "Avocado", 60.0),
                        IngredientOption("Mais", "Mais (Zuckermais, abgetropft)", 50.0)
                    )
                ),
                DishQuestionStep(
                    id = "salad_protein",
                    question = "2. Sättigungs- & Eiweiß-Zutaten?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Kichererbsen", "Kichererbsen (gekocht)", 80.0),
                        IngredientOption("Kidneybohnen", "Kidneybohnen (gekocht)", 80.0),
                        IngredientOption("Quinoa / Bulgur", "Quinoa (gekocht)", 100.0),
                        IngredientOption("Hähnchen", "Hähnchenbrust (gegart)", 100.0),
                        IngredientOption("Lachs", "Lachs (gegart)", 100.0),
                        IngredientOption("Thunfisch", "Thunfisch (im eigenen Saft)", 80.0),
                        IngredientOption("Ei", "Hühnerei (gekocht)", 60.0),
                        IngredientOption("Feta", "Feta / Hirtenkäse", 45.0),
                        IngredientOption("Tofu", "Tofu (natur)", 100.0)
                    )
                ),
                DishQuestionStep(
                    id = "salad_dressing",
                    question = "3. Dressing, Öl & Kerne?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Essig & Öl Dressing", "Salatdressing (Essig & Öl)", 25.0),
                        IngredientOption("Joghurt-Dressing", "Joghurt-Salatdressing", 40.0),
                        IngredientOption("Olivenöl (1 EL)", "Olivenöl", 10.0),
                        IngredientOption("Sonnenblumenkerne", "Sonnenblumenkerne", 15.0),
                        IngredientOption("Kürbiskerne", "Kürbiskerne", 15.0),
                        IngredientOption("Walnüsse", "Walnüsse", 20.0)
                    )
                )
            )
        ),

        // 13. Reis- oder Kartoffelgericht
        DishTemplate(
            id = "warm_plate",
            title = "Reis- oder Kartoffelgericht",
            subtitle = "Fragt Beilage, Gemüse, Protein & Soße/Öl genau ab",
            mlKeywords = listOf("rice", "potato", "meat", "fish", "chicken", "steak", "dish", "plate", "food", "meal"),
            steps = listOf(
                DishQuestionStep(
                    id = "carb_base",
                    question = "1. Welche Beilage / Basis?",
                    multiSelect = false,
                    options = listOf(
                        IngredientOption("Kartoffeln", "Kartoffeln (gekocht)", 200.0),
                        IngredientOption("Süßkartoffeln", "Süßkartoffeln (gegart)", 200.0),
                        IngredientOption("Kartoffelpüree", "Kartoffelpüree (mit Milch & Butter)", 200.0),
                        IngredientOption("Weißer Reis", "Weißer Reis (gekocht)", 180.0),
                        IngredientOption("Naturreis / Vollkorn", "Naturreis / Vollkornreis (gekocht)", 180.0),
                        IngredientOption("Quinoa", "Quinoa (gekocht)", 160.0),
                        IngredientOption("Bulgur (Vollkorn)", "Bulgur (Vollkorn, gekocht)", 160.0),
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
                        IngredientOption("Kabeljau / Seelachs", "Kabeljau / Seelachs (gegart)", 140.0),
                        IngredientOption("Rinderhack", "Rinderhackfleisch (gegart)", 120.0),
                        IngredientOption("Tofu", "Tofu (natur)", 120.0),
                        IngredientOption("Kichererbsen", "Kichererbsen (gekocht)", 100.0),
                        IngredientOption("Spiegelei / Ei", "Hühnerei (gekocht)", 60.0)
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
                        IngredientOption("Butter (1 TL)", "Butter", 8.0),
                        IngredientOption("Tomatensoße", "Tomatensoße (hausgemacht)", 100.0),
                        IngredientOption("Sahnesoße", "Sahnesoße / Rahmsoße", 80.0)
                    )
                )
            )
        ),

        // 14. Snacks & Zwischenmahlzeiten
        DishTemplate(
            id = "snacks",
            title = "Snack / Zwischenmahlzeit",
            subtitle = "Obst, Nüsse, Joghurt, Schokolade oder Gebäck ehrlich erfassen",
            mlKeywords = listOf("snack", "dessert", "cake", "cookie", "chocolate", "nut", "apple", "banana", "chips", "kuchen"),
            steps = listOf(
                DishQuestionStep(
                    id = "snack_healthy",
                    question = "1. Obst, Rohkost oder Nüsse?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Apfel", "Apfel", 150.0),
                        IngredientOption("Banane", "Banane", 120.0),
                        IngredientOption("Orange", "Orange", 150.0),
                        IngredientOption("Beeren-Mix", "Beeren-Mix (Himbeeren/Blaubeeren)", 100.0),
                        IngredientOption("Karotten-Sticks", "Karotten / Möhren", 100.0),
                        IngredientOption("Walnüsse / Mandeln (Handvoll)", "Walnüsse / Mandeln", 25.0),
                        IngredientOption("Magerquark / Skyr", "Skyr (natur)", 150.0)
                    )
                ),
                DishQuestionStep(
                    id = "snack_treat",
                    question = "2. Süßes, Gebäck oder Knabberei?",
                    multiSelect = true,
                    options = listOf(
                        IngredientOption("Zartbitterschokolade (70 %)", "Zartbitterschokolade (70 %)", 20.0),
                        IngredientOption("Vollmilchschokolade", "Vollmilchschokolade", 25.0),
                        IngredientOption("Müsliriegel", "Müsliriegel (Hafer & Nuss)", 35.0),
                        IngredientOption("Stück Kuchen", "Rührkuchen / Marmorkuchen", 80.0),
                        IngredientOption("Käsekuchen", "Käsekuchen", 120.0),
                        IngredientOption("Kartoffelchips", "Kartoffelchips", 40.0),
                        IngredientOption("Salzstangen", "Salzstangen", 35.0),
                        IngredientOption("Reiswaffeln", "Reiswaffeln (ungesalzen)", 20.0)
                    )
                )
            )
        )
    )

    fun findById(id: String?): DishTemplate? = allTemplates.firstOrNull { it.id == id }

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
