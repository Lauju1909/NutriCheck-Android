package com.nutricheck.app.domain

import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.MealType
import kotlin.math.roundToInt

data class SmartFollowUpOption(
    val label: String,
    val catalogName: String?, // null = "Nichts / Ohne"
    val grams: Double = 0.0
)

data class SmartFollowUpQuestion(
    val id: String,
    val question: String,
    val reason: String,
    val multiSelect: Boolean = false,
    val required: Boolean = true,
    val options: List<SmartFollowUpOption>
)

data class ParsedMealInput(
    val rawText: String,
    val suggestedTitle: String,
    val detectedMealType: MealType?,
    val detectedPortionSize: PortionSize,
    val recognizedIngredients: List<DraftIngredient>,
    val followUpQuestions: List<SmartFollowUpQuestion>,
    val matchedTemplate: DishTemplate?,
    val spokenSummary: String
)

/**
 * 100 % kostenlose, lokale Offline-Spracherkennung & Alltagsdeutsch-Auswertung
 * für einfache Eingabe per Stimme oder Text.
 *
 * Grundprinzip:
 * - Erkennt Gerichte, Einzelzutaten, Mengen (g, ml, Scheiben, EL, TL, Stück, Teller),
 *   Tageszeit und Verneinungen ("ohne Butter", "ohne Soße").
 * - Berechnet Nährwerte IMMER strikt aus der geprüften Offline-Datenbank.
 * - Rät NIEMALS blind bei unklaren Begriffen (z. B. "Brot", "Nudeln", "Suppe", "Reis",
 *   "Salat", "Milch"), sondern stellt kurze, leicht verständliche 1-Tipp-Rückfragen.
 */
object NaturalLanguageMealParser {

    private data class AliasRule(
        val keywords: List<String>,
        val catalogName: String,
        val unitGrams: Double? = null // optionales Stückgewicht (z. B. 1 Scheibe Brot = 50 g)
    )

    private val numberWords = mapOf(
        "ein" to 1.0, "eine" to 1.0, "einen" to 1.0, "einem" to 1.0, "einer" to 1.0, "eins" to 1.0,
        "halbe" to 0.5, "halber" to 0.5, "halbes" to 0.5, "halben" to 0.5,
        "anderthalb" to 1.5, "eineinhalb" to 1.5,
        "zwei" to 2.0, "zwo" to 2.0, "drei" to 3.0, "vier" to 4.0, "fünf" to 5.0,
        "sechs" to 6.0, "sieben" to 7.0, "acht" to 8.0, "neun" to 9.0, "zehn" to 10.0
    )

    // Spezifische Synonyme (längere/spezifischere Begriffe zuerst!)
    private val aliasRules: List<AliasRule> = listOf(
        // Nudeln (spezifisch)
        AliasRule(listOf("vollkornnudeln", "vollkornpasta", "vollkornspaghetti"), "Vollkornnudeln (gekocht)"),
        AliasRule(listOf("dinkelnudeln", "dinkelpasta"), "Dinkelnudeln (gekocht)"),
        AliasRule(listOf("linsennudeln", "linsenpasta"), "Linsennudeln (gekocht)"),
        AliasRule(listOf("kichererbsennudeln"), "Kichererbsennudeln (gekocht)"),
        AliasRule(listOf("suppennudeln"), "Suppennudeln (Weizen, gekocht)"),
        AliasRule(listOf("weizennudeln", "weiße nudeln"), "Weizennudeln (gekocht)"),
        AliasRule(listOf("reisnudeln"), "Reisnudeln (gekocht)"),
        AliasRule(listOf("glasnudeln"), "Glasnudeln (gekocht)"),
        AliasRule(listOf("spätzle", "käsespätzle"), "Spätzle (Eierspätzle, gekocht)"),
        AliasRule(listOf("gnocchi"), "Gnocchi (gekocht)"),

        // Reis & Getreide (spezifisch)
        AliasRule(listOf("vollkornreis", "naturreis", "brauner reis"), "Naturreis / Vollkornreis (gekocht)"),
        AliasRule(listOf("basmatireis", "basmati"), "Basmatireis (gekocht)"),
        AliasRule(listOf("weißer reis", "weisser reis"), "Weißer Reis (gekocht)"),
        AliasRule(listOf("risotto"), "Risotto-Reis (gekocht)"),
        AliasRule(listOf("haferflocken", "haferbrei", "porridge", "overnight oats"), "Haferflocken (zart/kernig)"),
        AliasRule(listOf("dinkelflocken"), "Dinkelflocken (Vollkorn)"),
        AliasRule(listOf("haferkleie"), "Haferkleie"),
        AliasRule(listOf("hirse"), "Hirse (gekocht)"),
        AliasRule(listOf("couscous"), "Couscous (gekocht)"),
        AliasRule(listOf("bulgur"), "Bulgur (Vollkorn, gekocht)"),
        AliasRule(listOf("quinoa"), "Quinoa (gekocht)"),
        AliasRule(listOf("buchweizen"), "Buchweizen (gekocht)"),
        AliasRule(listOf("polenta"), "Polenta / Maisgrieß (gekocht)"),
        AliasRule(listOf("süßkartoffeln", "süßkartoffel"), "Süßkartoffeln (gegart)"),
        AliasRule(listOf("kartoffelpüree", "kartoffelbrei"), "Kartoffelpüree (mit Milch & Butter)"),
        AliasRule(listOf("kartoffelklöße", "klöße", "knödel"), "Kartoffelklöße (gekocht)"),
        AliasRule(listOf("pommes", "fritten"), "Backofen-Pommes (ungefettet)"),
        AliasRule(listOf("kartoffeln", "kartoffel", "salzkartoffeln", "pellkartoffeln"), "Kartoffeln (gekocht)"),

        // Brot & Backwaren (spezifisch)
        AliasRule(listOf("dinkelvollkornbrot"), "Dinkelvollkornbrot", 50.0),
        AliasRule(listOf("vollkornbrot", "roggenvollkornbrot", "roggenbrot"), "Vollkornbrot (Roggen)", 50.0),
        AliasRule(listOf("pumpernickel"), "Pumpernickel", 50.0),
        AliasRule(listOf("mehrkornbrot", "körnerbrot"), "Mehrkornbrot", 50.0),
        AliasRule(listOf("mischbrot"), "Mischbrot", 50.0),
        AliasRule(listOf("bauernbrot", "graubrot"), "Bauernbrot / Graubrot", 50.0),
        AliasRule(listOf("vollkornbrötchen", "körnerbrötchen"), "Vollkornbrötchen", 65.0),
        AliasRule(listOf("vollkorntoast"), "Vollkorntoast", 25.0),
        AliasRule(listOf("knäckebrot", "knäcke"), "Knäckebrot (Vollkorn)", 12.0),
        AliasRule(listOf("zwieback"), "Zwieback", 10.0),
        AliasRule(listOf("brezel", "laugenbrezel"), "Laugenbrezel", 80.0),
        AliasRule(listOf("croissant"), "Croissant (Butter)", 60.0),
        AliasRule(listOf("weißbrot", "weizenbrötchen", "brötchen", "semmel", "baguette"), "Weißbrot / Weizenbrötchen", 60.0),
        AliasRule(listOf("toastbrot", "toast"), "Toastbrot (Weizen)", 25.0),
        AliasRule(listOf("vollkornwrap", "vollkorn-wrap"), "Tortilla-Wrap (Vollkorn)", 65.0),
        AliasRule(listOf("fladenbrot", "pita"), "Fladenbrot / Pita (Weizen)", 100.0),

        // Brühen & Soßen
        AliasRule(listOf("gemüsebrühe"), "Klare Gemüsebrühe"),
        AliasRule(listOf("hühnerbrühe"), "Klare Hühnerbrühe"),
        AliasRule(listOf("rinderbrühe"), "Klare Rinderbrühe"),
        AliasRule(listOf("bolognesesoße", "bolognese"), "Bolognesesoße (Rind & Tomate)"),
        AliasRule(listOf("tomatensoße", "tomatensauce"), "Tomatensoße (hausgemacht)"),
        AliasRule(listOf("sahnesoße", "rahmsoße", "sahnesauce"), "Sahnesoße / Rahmsoße"),
        AliasRule(listOf("béchamel", "bechamel"), "Béchamelsoße"),
        AliasRule(listOf("currysoße", "currysauce"), "Currysoße (Kokos-Gemüse)"),
        AliasRule(listOf("kokosmilch"), "Kokosmilch (vollfett)"),
        AliasRule(listOf("rotes pesto"), "Pesto (rot, getrocknete Tomaten)"),
        AliasRule(listOf("pesto"), "Pesto (grün, Basilikum)"),
        AliasRule(listOf("sojasoße", "sojasauce"), "Sojasoße"),
        AliasRule(listOf("ketchup"), "Tomatenketchup"),
        AliasRule(listOf("mayonnaise", "mayo"), "Mayonnaise (klassisch)"),
        AliasRule(listOf("senf"), "Senf (mittelscharf)"),
        AliasRule(listOf("tzatziki", "knoblauchsoße", "knoblauchsauce", "kräutersoße"), "Tzatziki / Knoblauchsoße (Joghurt)"),
        AliasRule(listOf("kräuterquark"), "Kräuterquark"),
        AliasRule(listOf("joghurtdressing", "joghurt-dressing"), "Joghurt-Salatdressing"),
        AliasRule(listOf("essig und öl", "essig-öl", "vinaigrette"), "Salatdressing (Essig & Öl)"),

        // Gemüse & Hülsenfrüchte
        AliasRule(listOf("karotten", "karotte", "möhren", "möhre", "wurzelgemüse"), "Karotten / Möhren", 70.0),
        AliasRule(listOf("lauch", "porree"), "Lauch / Porree"),
        AliasRule(listOf("sellerie"), "Sellerie"),
        AliasRule(listOf("erbsen"), "Erbsen (gekocht)"),
        AliasRule(listOf("brokkoli", "broccoli"), "Brokkoli (gegart)"),
        AliasRule(listOf("blumenkohl"), "Blumenkohl (gegart)"),
        AliasRule(listOf("weißkohl", "krautsalat"), "Weißkohl (gegart)"),
        AliasRule(listOf("rotkohl", "blaukraut"), "Rotkohl (gegart)"),
        AliasRule(listOf("wirsing"), "Wirsing (gegart)"),
        AliasRule(listOf("grünkohl"), "Grünkohl (gegart)"),
        AliasRule(listOf("rosenkohl"), "Rosenkohl (gegart)"),
        AliasRule(listOf("sauerkraut"), "Sauerkraut (abgetropft)"),
        AliasRule(listOf("paprika"), "Paprika (rot)", 120.0),
        AliasRule(listOf("kirschtomaten", "cherrytomaten"), "Kirschtomaten / Cherrytomaten"),
        AliasRule(listOf("tomaten", "tomate"), "Tomaten", 90.0),
        AliasRule(listOf("gurke", "gurken", "salatgurke"), "Gurke"),
        AliasRule(listOf("zucchini"), "Zucchini (gegart)"),
        AliasRule(listOf("aubergine"), "Aubergine (gegart)"),
        AliasRule(listOf("kürbis", "hokkaido"), "Kürbis (Hokkaido, gegart)"),
        AliasRule(listOf("babyspinat"), "Babyspinat (roh)"),
        AliasRule(listOf("spinat"), "Spinat (gegart)"),
        AliasRule(listOf("feldsalat", "blattsalat", "grüner salat"), "Blattsalat / Feldsalat"),
        AliasRule(listOf("rucola"), "Rucola"),
        AliasRule(listOf("eisbergsalat", "kopfsalat"), "Eisbergsalat / Kopfsalat"),
        AliasRule(listOf("zwiebeln", "zwiebel"), "Zwiebeln", 60.0),
        AliasRule(listOf("champignons", "pilze", "pilzen"), "Champignons (frisch/gegart)"),
        AliasRule(listOf("mais"), "Mais (Zuckermais, abgetropft)"),
        AliasRule(listOf("grüne bohnen"), "Grüne Bohnen (gegart)"),
        AliasRule(listOf("spargel"), "Spargel (weiß/grün, gegart)"),
        AliasRule(listOf("rote bete", "rote beete"), "Rote Bete (gegart)"),
        AliasRule(listOf("radieschen"), "Radieschen"),
        AliasRule(listOf("kohlrabi"), "Kohlrabi"),
        AliasRule(listOf("avocado"), "Avocado", 140.0),
        AliasRule(listOf("oliven"), "Oliven (schwarz/grün)"),
        AliasRule(listOf("rote linsen"), "Rote Linsen (gekocht)"),
        AliasRule(listOf("belugalinsen"), "Belugalinsen (gekocht)"),
        AliasRule(listOf("linsen"), "Linsen (gekocht)"),
        AliasRule(listOf("kichererbsen"), "Kichererbsen (gekocht)"),
        AliasRule(listOf("kidneybohnen", "bohnen"), "Kidneybohnen (gekocht)"),
        AliasRule(listOf("edamame"), "Edamame (gegart)"),
        AliasRule(listOf("hummus"), "Hummus (Kichererbsenmus)"),
        AliasRule(listOf("falafel"), "Falafel (gebacken)"),

        // Obst
        AliasRule(listOf("äpfel", "apfel"), "Apfel", 150.0),
        AliasRule(listOf("birnen", "birne"), "Birne", 150.0),
        AliasRule(listOf("bananen", "banane"), "Banane", 120.0),
        AliasRule(listOf("erdbeeren"), "Erdbeeren"),
        AliasRule(listOf("himbeeren"), "Himbeeren"),
        AliasRule(listOf("blaubeeren", "heidelbeeren"), "Blaubeeren / Heidelbeeren"),
        AliasRule(listOf("brombeeren"), "Brombeeren"),
        AliasRule(listOf("beeren", "beerenmix"), "Beeren-Mix (Himbeeren/Blaubeeren)"),
        AliasRule(listOf("orangen", "orange", "apfelsine"), "Orange", 150.0),
        AliasRule(listOf("mandarinen", "mandarine", "clementine"), "Mandarine / Clementine", 80.0),
        AliasRule(listOf("kiwis", "kiwi"), "Kiwi", 90.0),
        AliasRule(listOf("mango"), "Mango"),
        AliasRule(listOf("ananas"), "Ananas (frisch)"),
        AliasRule(listOf("weintrauben", "trauben"), "Weintrauben"),
        AliasRule(listOf("kirschen"), "Kirschen (süß)"),
        AliasRule(listOf("pflaumen", "zwetschgen"), "Pflaumen / Zwetschgen"),
        AliasRule(listOf("pfirsich", "nektarine"), "Pfirsich / Nektarine", 130.0),
        AliasRule(listOf("wassermelone", "melone"), "Wassermelone"),
        AliasRule(listOf("datteln", "dattel"), "Datteln (getrocknet)", 10.0),
        AliasRule(listOf("rosinen"), "Rosinen / Sultaninen"),

        // Milchprodukte & Eier
        AliasRule(listOf("magerquark", "quark"), "Magerquark"),
        AliasRule(listOf("skyr"), "Skyr (natur)"),
        AliasRule(listOf("griechischer joghurt"), "Griechischer Joghurt (10 %)"),
        AliasRule(listOf("sojajoghurt"), "Sojajoghurt (ungesüßt, Calcium)"),
        AliasRule(listOf("joghurt", "naturjoghurt"), "Naturjoghurt (3,5 %)"),
        AliasRule(listOf("buttermilch"), "Buttermilch"),
        AliasRule(listOf("kefir"), "Kefir (1,5 %)"),
        AliasRule(listOf("hafermilch", "haferdrink"), "Haferdrink (ungesüßt, Calcium)"),
        AliasRule(listOf("sojamilch", "sojadrink"), "Sojadrink (ungesüßt, Calcium)"),
        AliasRule(listOf("mandelmilch", "mandeldrink"), "Mandeldrink (ungesüßt, Calcium)"),
        AliasRule(listOf("vollmilch"), "Vollmilch (3,5 %)"),
        AliasRule(listOf("fettarme milch", "milch 1,5"), "Milch (1,5 %)"),
        AliasRule(listOf("schlagsahne", "sahne"), "Schlagsahne (30 % Fett)"),
        AliasRule(listOf("schmand"), "Schmand (24 % Fett)"),
        AliasRule(listOf("crème fraîche", "creme fraiche"), "Crème fraîche (30 % Fett)"),
        AliasRule(listOf("saure sahne"), "Saure Sahne (10 % Fett)"),
        AliasRule(listOf("hüttenkäse", "körniger frischkäse"), "Hüttenkäse / Körniger Frischkäse"),
        AliasRule(listOf("frischkäse"), "Frischkäse"),
        AliasRule(listOf("mozzarella"), "Mozzarella"),
        AliasRule(listOf("feta", "hirtenkäse", "schafskäse"), "Feta / Hirtenkäse"),
        AliasRule(listOf("parmesan"), "Parmesan (gerieben)"),
        AliasRule(listOf("emmentaler"), "Emmentaler", 30.0),
        AliasRule(listOf("camembert"), "Camembert (45 % Fett i. Tr.)"),
        AliasRule(listOf("gouda", "schnittkäse", "käse"), "Gouda / Schnittkäse", 30.0),
        AliasRule(listOf("rührei", "spiegelei", "hühnerei", "eier", "ei"), "Hühnerei (gekocht)", 60.0),

        // Fleisch, Fisch & Tofu
        AliasRule(listOf("hähnchenbrust", "hähnchen", "hühnchen", "hühnerfleisch", "geflügel"), "Hähnchenbrust (gegart)"),
        AliasRule(listOf("putenbrust", "pute"), "Putenbrust (gegart)"),
        AliasRule(listOf("rinderhack", "hackfleisch", "hack"), "Rinderhackfleisch (gegart)"),
        AliasRule(listOf("rindersteak", "steak", "rindfleisch"), "Rindersteak (mager, gegart)"),
        AliasRule(listOf("schnitzel", "schweinefleisch"), "Schweineschnitzel (natur, gegart)"),
        AliasRule(listOf("kochschinken"), "Kochschinken (mager)", 25.0),
        AliasRule(listOf("schinken", "aufschnitt"), "Schinken / Aufschnitt", 25.0),
        AliasRule(listOf("salami"), "Salami", 20.0),
        AliasRule(listOf("bratwurst"), "Bratwurst (gebraten)", 100.0),
        AliasRule(listOf("wiener", "würstchen", "bockwurst"), "Wiener Würstchen", 50.0),
        AliasRule(listOf("räucherlachs"), "Räucherlachs"),
        AliasRule(listOf("lachs"), "Lachs (gegart)"),
        AliasRule(listOf("thunfisch"), "Thunfisch (im eigenen Saft)"),
        AliasRule(listOf("seelachs", "kabeljau", "fischfilet", "fisch"), "Kabeljau / Seelachs (gegart)"),
        AliasRule(listOf("forelle"), "Forelle (gegart)"),
        AliasRule(listOf("makrele"), "Makrele (gegart/geräuchert)"),
        AliasRule(listOf("hering", "matjes"), "Hering / Matjes"),
        AliasRule(listOf("garnelen", "shrimps"), "Garnelen (gegart)"),
        AliasRule(listOf("räuchertofu"), "Räuchertofu"),
        AliasRule(listOf("tofu"), "Tofu (natur)"),
        AliasRule(listOf("tempeh"), "Tempeh"),

        // Fette, Nüsse, Samen & Süßes
        AliasRule(listOf("olivenöl"), "Olivenöl"),
        AliasRule(listOf("rapsöl"), "Rapsöl"),
        AliasRule(listOf("leinöl"), "Leinöl"),
        AliasRule(listOf("kokosöl"), "Kokosöl"),
        AliasRule(listOf("butter"), "Butter"),
        AliasRule(listOf("margarine"), "Pflanzenmargarine"),
        AliasRule(listOf("walnüsse"), "Walnüsse"),
        AliasRule(listOf("mandeln"), "Mandeln"),
        AliasRule(listOf("haselnüsse"), "Haselnüsse"),
        AliasRule(listOf("cashews", "cashewkerne"), "Cashewkerne"),
        AliasRule(listOf("erdnüsse"), "Erdnüsse (ungeröstet/ungesalzen)"),
        AliasRule(listOf("pistazien"), "Pistazien (ungesalzen)"),
        AliasRule(listOf("nüsse", "nussmix"), "Walnüsse / Mandeln"),
        AliasRule(listOf("kürbiskerne"), "Kürbiskerne"),
        AliasRule(listOf("sonnenblumenkerne"), "Sonnenblumenkerne"),
        AliasRule(listOf("leinsamen", "chiasamen", "chia"), "Leinsamen / Chiasamen"),
        AliasRule(listOf("erdnussmus", "erdnussbutter"), "Erdnussmus (100 % Erdnüsse)"),
        AliasRule(listOf("mandelmus"), "Mandelmus (100 % Mandeln)"),
        AliasRule(listOf("marmelade", "konfitüre"), "Marmelade / Konfitüre"),
        AliasRule(listOf("honig"), "Honig"),
        AliasRule(listOf("nutella", "nuss-nougat", "schokocreme"), "Nuss-Nougat-Creme"),
        AliasRule(listOf("zartbitterschokolade", "dunkle schokolade", "bitterschokolade"), "Zartbitterschokolade (70 %)"),
        AliasRule(listOf("vollmilchschokolade"), "Vollmilchschokolade"),
        AliasRule(listOf("müsliriegel"), "Müsliriegel (Hafer & Nuss)", 35.0),
        AliasRule(listOf("reiswaffeln", "reiswaffel"), "Reiswaffeln (ungesalzen)", 10.0),
        AliasRule(listOf("salzstangen"), "Salzstangen"),
        AliasRule(listOf("chips", "kartoffelchips"), "Kartoffelchips"),
        AliasRule(listOf("popcorn"), "Popcorn (ungesüßt, luftgepoppt)"),
        AliasRule(listOf("apfelmus"), "Apfelmus (ungesüßt)"),
        AliasRule(listOf("käsekuchen"), "Käsekuchen", 120.0),
        AliasRule(listOf("apfelkuchen", "apfelstrudel"), "Apfelkuchen / Apfelstrudel", 120.0),
        AliasRule(listOf("kuchen", "marmorkuchen"), "Rührkuchen / Marmorkuchen", 80.0),
        AliasRule(listOf("eiscreme", "vanilleeis", "eis"), "Eiscreme (Vanille)"),
        AliasRule(listOf("kekse", "butterkekse", "keks"), "Butterkekse", 15.0),
        AliasRule(listOf("orangensaft", "o-saft"), "Orangensaft (100 % Direktsaft)"),
        AliasRule(listOf("apfelschorle", "apfelsaftschorle"), "Apfelsaftschorle (50/50)"),
        AliasRule(listOf("cola", "limonade", "limo"), "Cola / Limonade (gezuckert)"),
        AliasRule(listOf("cappuccino", "milchkaffee", "latte"), "Cappuccino (mit Milch 1,5 %)"),
        AliasRule(listOf("kaffee"), "Kaffee (schwarz, ungesüßt)"),
        AliasRule(listOf("kakao"), "Kakaogetränk (Milch 1,5 %, leicht gesüßt)")
    )

    fun parse(
        rawText: String,
        catalog: List<FoodCatalogEntity>,
        simpleLanguage: Boolean = true
    ): ParsedMealInput {
        val text = rawText.trim()
        val lower = text.lowercase()
        val catalogByName = catalog.associateBy { it.name }

        val detectedMealType = detectMealType(lower)
        val portionSize = detectPortionSize(lower)

        val matchedIngredients = linkedMapOf<String, DraftIngredient>()
        val usedKeywords = mutableListOf<String>()

        // 1. Alias-Matching mit Mengen- & Verneinungs-Erkennung
        for (rule in aliasRules) {
            val item = catalogByName[rule.catalogName] ?: continue
            for (kw in rule.keywords) {
                if (containsWholeWordOrCompound(lower, kw)) {
                    // Prüfen, ob schon durch längeren spezifischeren Treffer abgedeckt (z. B. "vollkornbrot" enthält "brot")
                    if (usedKeywords.any { it.contains(kw) && it != kw }) continue
                    if (isNegated(lower, kw)) continue

                    val grams = extractGramsBeforeKeyword(lower, kw, rule.unitGrams ?: item.defaultPortionGrams, portionSize)
                    matchedIngredients[item.name] = DraftIngredient(
                        name = item.name,
                        grams = grams,
                        per100g = item.per100gProfile(),
                        fromDatabase = true
                    )
                    usedKeywords.add(kw)
                    break
                }
            }
        }

        // 2. Direkte Rückfragen erzeugen, wenn etwas unklar oder unvollständig ist!
        val questions = mutableListOf<SmartFollowUpQuestion>()
        var matchedTemplate: DishTemplate? = null

        val hasAnyNoodle = matchedIngredients.keys.any { it.contains("nudel", ignoreCase = true) || it.contains("Spätzle") || it.contains("Gnocchi") }
        val hasAnyBroth = matchedIngredients.keys.any { it.contains("brühe", ignoreCase = true) }
        val hasAnyBread = matchedIngredients.keys.any {
            it.contains("brot", ignoreCase = true) || it.contains("brötchen", ignoreCase = true) ||
                it.contains("Toast", ignoreCase = true) || it.contains("Wrap", ignoreCase = true) ||
                it.contains("Pumpernickel", ignoreCase = true)
        }
        val hasAnySauce = matchedIngredients.keys.any {
            it.contains("soße", ignoreCase = true) || it.contains("Pesto", ignoreCase = true) ||
                it.contains("Dressing", ignoreCase = true) || it.contains("Tzatziki", ignoreCase = true)
        }
        val hasAnySpread = matchedIngredients.keys.any {
            it == "Butter" || it.contains("Margarine") || it == "Frischkäse" || it.contains("Hummus") ||
                it.contains("Kräuterquark") || it == "Avocado" || it.contains("Marmelade") || it.contains("Nuss-Nougat")
        }
        val hasAnyCheese = matchedIngredients.keys.any {
            it.contains("käse", ignoreCase = true) || it == "Mozzarella" || it.contains("Feta") ||
                it.contains("Parmesan") || it.contains("Emmentaler") || it.contains("Camembert")
        }
        val hasAnyVeggie = matchedIngredients.keys.any { name ->
            catalogByName[name]?.category == "Gemüse"
        }
        val hasAnyLiquid = matchedIngredients.keys.any {
            it.contains("Milch", ignoreCase = true) || it.contains("drink", ignoreCase = true) ||
                it.contains("Joghurt", ignoreCase = true) || it.contains("saft", ignoreCase = true)
        }

        // A) Nudelsuppe / Suppe
        if (containsAny(lower, listOf("nudelsuppe", "suppe", "hühnersuppe", "gemüsesuppe", "kürbissuppe", "tomatensuppe"))) {
            val isCreamSoup = containsAny(lower, listOf("cremesuppe", "kürbissuppe", "tomatensuppe", "brokkolisuppe"))
            matchedTemplate = DishQuestionTemplates.findById(if (isCreamSoup) "cream_soup" else "noodle_soup")

            if (lower.contains("kürbissuppe") && "Kürbis (Hokkaido, gegart)" !in matchedIngredients) {
                catalogByName["Kürbis (Hokkaido, gegart)"]?.let {
                    matchedIngredients[it.name] = DraftIngredient(name = it.name, grams = (220.0 * portionSize.multiplier).roundToInt().toDouble(), per100g = it.per100gProfile())
                }
            }
            if (lower.contains("tomatensuppe") && "Passierte Tomaten (ungewürzt)" !in matchedIngredients) {
                catalogByName["Passierte Tomaten (ungewürzt)"]?.let {
                    matchedIngredients[it.name] = DraftIngredient(name = it.name, grams = (250.0 * portionSize.multiplier).roundToInt().toDouble(), per100g = it.per100gProfile())
                }
            }

            if (!isCreamSoup && !hasAnyNoodle && (lower.contains("nudelsuppe") || lower.contains("suppe"))) {
                questions.add(
                    SmartFollowUpQuestion(
                        id = "q_soup_noodles",
                        question = "Welche Nudeln waren in der Suppe?",
                        reason = "Vollkorn- und Linsennudeln haben viel mehr Ballaststoffe als weiße Nudeln.",
                        required = lower.contains("nudelsuppe"),
                        options = listOf(
                            SmartFollowUpOption("Weiße Suppennudeln", "Suppennudeln (Weizen, gekocht)", 80.0 * portionSize.multiplier),
                            SmartFollowUpOption("Vollkornnudeln", "Vollkornnudeln (gekocht)", 90.0 * portionSize.multiplier),
                            SmartFollowUpOption("Dinkelnudeln", "Dinkelnudeln (gekocht)", 90.0 * portionSize.multiplier),
                            SmartFollowUpOption("Linsennudeln", "Linsennudeln (gekocht)", 90.0 * portionSize.multiplier),
                            SmartFollowUpOption("Keine Nudeln", null)
                        )
                    )
                )
            }
            if (!hasAnyBroth && !isCreamSoup) {
                questions.add(
                    SmartFollowUpQuestion(
                        id = "q_soup_broth",
                        question = "Welche Brühe war die Basis?",
                        reason = "Brühe bestimmt vor allem den Salzgehalt.",
                        required = true,
                        options = listOf(
                            SmartFollowUpOption("Gemüsebrühe", "Klare Gemüsebrühe", 300.0 * portionSize.multiplier),
                            SmartFollowUpOption("Hühnerbrühe", "Klare Hühnerbrühe", 300.0 * portionSize.multiplier),
                            SmartFollowUpOption("Rinderbrühe", "Klare Rinderbrühe", 300.0 * portionSize.multiplier)
                        )
                    )
                )
            }
            if (isCreamSoup && !isNegated(lower, "sahne") && !containsAny(lower, listOf("sahne", "kokosmilch", "schmand", "crème"))) {
                questions.add(
                    SmartFollowUpQuestion(
                        id = "q_cream_soup_fat",
                        question = "War Sahne oder Kokosmilch in der Suppe?",
                        reason = "Sahne und Kokosmilch verändern die Kalorien stark.",
                        required = true,
                        options = listOf(
                            SmartFollowUpOption("Nein, nur Brühe", "Klare Gemüsebrühe", 200.0 * portionSize.multiplier),
                            SmartFollowUpOption("Schlagsahne", "Schlagsahne (30 % Fett)", 40.0 * portionSize.multiplier),
                            SmartFollowUpOption("Kochsahne (15 %)", "Kochsahne (15 % Fett)", 50.0 * portionSize.multiplier),
                            SmartFollowUpOption("Kokosmilch", "Kokosmilch (vollfett)", 70.0 * portionSize.multiplier)
                        )
                    )
                )
            }
            if (!hasAnyVeggie && !isCreamSoup) {
                questions.add(
                    SmartFollowUpQuestion(
                        id = "q_soup_extras",
                        question = "War noch Gemüse oder Einlage drin?",
                        reason = "Gemüse liefert wichtige Vitamine und Ballaststoffe.",
                        multiSelect = true,
                        required = false,
                        options = listOf(
                            SmartFollowUpOption("Karotten", "Karotten / Möhren", 60.0 * portionSize.multiplier),
                            SmartFollowUpOption("Lauch", "Lauch / Porree", 40.0 * portionSize.multiplier),
                            SmartFollowUpOption("Erbsen", "Erbsen (gekocht)", 50.0 * portionSize.multiplier),
                            SmartFollowUpOption("Kartoffeln", "Kartoffeln (gekocht)", 80.0 * portionSize.multiplier),
                            SmartFollowUpOption("Hähnchen", "Hähnchenbrust (gegart)", 70.0 * portionSize.multiplier),
                            SmartFollowUpOption("Ei", "Hühnerei (gekocht)", 60.0)
                        )
                    )
                )
            }
        }

        // B) Eintopf
        if (containsAny(lower, listOf("eintopf", "linseneintopf", "kartoffeleintopf", "erbseneintopf", "gemüseeintopf", "chili"))) {
            matchedTemplate = matchedTemplate ?: DishQuestionTemplates.findById("stew")
            if (lower.contains("linseneintopf") && "Linsen (gekocht)" !in matchedIngredients) {
                catalogByName["Linsen (gekocht)"]?.let {
                    matchedIngredients[it.name] = DraftIngredient(name = it.name, grams = (180.0 * portionSize.multiplier).roundToInt().toDouble(), per100g = it.per100gProfile())
                }
            }
            if (lower.contains("kartoffeleintopf") && "Kartoffeln (gekocht)" !in matchedIngredients) {
                catalogByName["Kartoffeln (gekocht)"]?.let {
                    matchedIngredients[it.name] = DraftIngredient(name = it.name, grams = (220.0 * portionSize.multiplier).roundToInt().toDouble(), per100g = it.per100gProfile())
                }
            }
            if (lower.contains("erbseneintopf") && "Schälerbsen (gekocht)" !in matchedIngredients) {
                catalogByName["Schälerbsen (gekocht)"]?.let {
                    matchedIngredients[it.name] = DraftIngredient(name = it.name, grams = (200.0 * portionSize.multiplier).roundToInt().toDouble(), per100g = it.per100gProfile())
                }
            }
            if (!hasAnyBroth) {
                catalogByName["Klare Gemüsebrühe"]?.let {
                    matchedIngredients[it.name] = DraftIngredient(name = it.name, grams = (200.0 * portionSize.multiplier).roundToInt().toDouble(), per100g = it.per100gProfile())
                }
            }
            if (!hasAnyVeggie) {
                questions.add(
                    SmartFollowUpQuestion(
                        id = "q_stew_veg",
                        question = "Welches Gemüse war im Eintopf?",
                        reason = "So werden Vitamine und Ballaststoffe genau gezählt.",
                        multiSelect = true,
                        required = false,
                        options = listOf(
                            SmartFollowUpOption("Karotten", "Karotten / Möhren", 80.0 * portionSize.multiplier),
                            SmartFollowUpOption("Lauch", "Lauch / Porree", 60.0 * portionSize.multiplier),
                            SmartFollowUpOption("Kartoffeln", "Kartoffeln (gekocht)", 120.0 * portionSize.multiplier),
                            SmartFollowUpOption("Sellerie", "Sellerie", 50.0 * portionSize.multiplier)
                        )
                    )
                )
            }
            if (!containsAny(lower, listOf("würstchen", "wiener", "tofu", "speck", "wurst")) && !isNegated(lower, "wurst")) {
                questions.add(
                    SmartFollowUpQuestion(
                        id = "q_stew_extra",
                        question = "War noch Wurst, Tofu oder Öl im Eintopf?",
                        reason = "Versteckte Fette machen einen großen Unterschied.",
                        multiSelect = true,
                        required = false,
                        options = listOf(
                            SmartFollowUpOption("Wiener Würstchen", "Wiener Würstchen", 60.0),
                            SmartFollowUpOption("Räuchertofu", "Räuchertofu", 80.0),
                            SmartFollowUpOption("1 EL Öl", "Rapsöl", 10.0),
                            SmartFollowUpOption("Nichts davon", null)
                        )
                    )
                )
            }
        }

        // C) Generische Nudeln / Pasta / Spaghetti (ohne Nudelsuppe)
        val mentionedGenericPasta = containsAny(lower, listOf("nudeln", "pasta", "spaghetti", "penne", "makkaroni", "tagliatelle")) && !lower.contains("nudelsuppe")
        if (mentionedGenericPasta) {
            matchedTemplate = matchedTemplate ?: DishQuestionTemplates.findById("pasta_dish")
            if (!hasAnyNoodle) {
                val pastaGrams = extractGramsBeforeKeyword(lower, "nudeln", 180.0, portionSize)
                questions.add(
                    SmartFollowUpQuestion(
                        id = "q_pasta_type",
                        question = "Welche Nudelsorte war es?",
                        reason = "Vollkornnudeln haben mehr als dreimal so viele Ballaststoffe wie Weizennudeln.",
                        required = true,
                        options = listOf(
                            SmartFollowUpOption("Weizennudeln (normal)", "Weizennudeln (gekocht)", pastaGrams),
                            SmartFollowUpOption("Vollkornnudeln", "Vollkornnudeln (gekocht)", pastaGrams),
                            SmartFollowUpOption("Dinkelnudeln", "Dinkelnudeln (gekocht)", pastaGrams),
                            SmartFollowUpOption("Linsennudeln", "Linsennudeln (gekocht)", pastaGrams)
                        )
                    )
                )
            }
            if (!hasAnySauce && !isNegated(lower, "soße") && !isNegated(lower, "sauce")) {
                questions.add(
                    SmartFollowUpQuestion(
                        id = "q_pasta_sauce",
                        question = "Welche Soße war auf den Nudeln?",
                        reason = "Tomatensoße und Sahnesoße unterscheiden sich stark bei Fett und Kalorien.",
                        required = true,
                        options = listOf(
                            SmartFollowUpOption("Tomatensoße", "Tomatensoße (hausgemacht)", 130.0 * portionSize.multiplier),
                            SmartFollowUpOption("Bolognesesoße", "Bolognesesoße (Rind & Tomate)", 150.0 * portionSize.multiplier),
                            SmartFollowUpOption("Sahnesoße", "Sahnesoße / Rahmsoße", 110.0 * portionSize.multiplier),
                            SmartFollowUpOption("Pesto (grün)", "Pesto (grün, Basilikum)", 35.0 * portionSize.multiplier),
                            SmartFollowUpOption("Nur Olivenöl", "Olivenöl", 15.0),
                            SmartFollowUpOption("Ohne Soße", null)
                        )
                    )
                )
            }
            if (!hasAnyCheese && !isNegated(lower, "käse")) {
                questions.add(
                    SmartFollowUpQuestion(
                        id = "q_pasta_cheese",
                        question = "War noch Käse drüber?",
                        reason = "Käse liefert Eiweiß und Calcium, aber auch gesättigte Fette.",
                        required = false,
                        options = listOf(
                            SmartFollowUpOption("Ohne Käse", null),
                            SmartFollowUpOption("Parmesan (20 g)", "Parmesan (gerieben)", 20.0),
                            SmartFollowUpOption("Reibekäse / Gouda (30 g)", "Gouda / Schnittkäse", 30.0)
                        )
                    )
                )
            }
        }

        // D) Generisches Brot / Stulle / Sandwich
        val mentionedGenericBread = containsWholeWordOrCompound(lower, "brot") || containsAny(lower, listOf("stulle", "butterbrot", "sandwich", "käsebrot", "wurstbrot"))
        if (mentionedGenericBread) {
            matchedTemplate = matchedTemplate ?: DishQuestionTemplates.findById("bread_meal")
            if (lower.contains("käsebrot") && !hasAnyCheese) {
                catalogByName["Gouda / Schnittkäse"]?.let {
                    matchedIngredients[it.name] = DraftIngredient(name = it.name, grams = 35.0, per100g = it.per100gProfile())
                }
            }
            if (lower.contains("butterbrot") && "Butter" !in matchedIngredients) {
                catalogByName["Butter"]?.let {
                    matchedIngredients[it.name] = DraftIngredient(name = it.name, grams = 10.0, per100g = it.per100gProfile())
                }
            }
            if (!hasAnyBread) {
                val breadGrams = extractGramsBeforeKeyword(lower, "brot", 50.0, portionSize)
                questions.add(
                    SmartFollowUpQuestion(
                        id = "q_bread_type",
                        question = "Welches Brot war es genau?",
                        reason = "Vollkornbrot hat fast viermal so viele Ballaststoffe wie Weißbrot.",
                        required = true,
                        options = listOf(
                            SmartFollowUpOption("Vollkornbrot (${breadGrams.roundToInt()} g)", "Vollkornbrot (Roggen)", breadGrams),
                            SmartFollowUpOption("Mischbrot (${breadGrams.roundToInt()} g)", "Mischbrot", breadGrams),
                            SmartFollowUpOption("Weißbrot (${breadGrams.roundToInt()} g)", "Weißbrot / Weizenbrötchen", breadGrams),
                            SmartFollowUpOption("Knäckebrot (36 g)", "Knäckebrot (Vollkorn)", 36.0)
                        )
                    )
                )
            }
            if (!hasAnySpread && !isNegated(lower, "butter") && !isNegated(lower, "aufstrich")) {
                questions.add(
                    SmartFollowUpQuestion(
                        id = "q_bread_spread",
                        question = "War Butter oder Aufstrich auf dem Brot?",
                        reason = "Butter, Frischkäse oder Hummus beeinflussen Fett und Kalorien.",
                        required = false,
                        options = listOf(
                            SmartFollowUpOption("Ohne Aufstrich", null),
                            SmartFollowUpOption("Butter (10 g)", "Butter", 10.0),
                            SmartFollowUpOption("Margarine (10 g)", "Pflanzenmargarine", 10.0),
                            SmartFollowUpOption("Frischkäse (30 g)", "Frischkäse", 30.0),
                            SmartFollowUpOption("Hummus (40 g)", "Hummus (Kichererbsenmus)", 40.0)
                        )
                    )
                )
            }
        }

        // E) Generischer Reis
        val hasAnyRice = matchedIngredients.keys.any { it.contains("reis", ignoreCase = true) || it.contains("Risotto", ignoreCase = true) }
        if (containsWholeWordOrCompound(lower, "reis") && !hasAnyRice) {
            matchedTemplate = matchedTemplate ?: DishQuestionTemplates.findById("warm_plate")
            val riceGrams = extractGramsBeforeKeyword(lower, "reis", 160.0, portionSize)
            questions.add(
                SmartFollowUpQuestion(
                    id = "q_rice_type",
                    question = "Welcher Reis war es?",
                    reason = "Naturreis (Vollkorn) liefert deutlich mehr Ballaststoffe und Magnesium.",
                    required = true,
                    options = listOf(
                        SmartFollowUpOption("Weißer Reis", "Weißer Reis (gekocht)", riceGrams),
                        SmartFollowUpOption("Naturreis / Vollkornreis", "Naturreis / Vollkornreis (gekocht)", riceGrams),
                        SmartFollowUpOption("Basmatireis", "Basmatireis (gekocht)", riceGrams)
                    )
                )
            )
        }

        // F) Generische Milch
        val hasAnyMilk = matchedIngredients.keys.any { it.contains("Milch", ignoreCase = true) || it.contains("drink", ignoreCase = true) }
        if (containsWholeWordOrCompound(lower, "milch") && !hasAnyMilk && !lower.contains("kokosmilch")) {
            val milkGrams = extractGramsBeforeKeyword(lower, "milch", 200.0, portionSize)
            questions.add(
                SmartFollowUpQuestion(
                    id = "q_milk_type",
                    question = "Welche Milch oder welcher Drink war es?",
                    reason = "Fettgehalt und Calcium unterscheiden sich je nach Sorte.",
                    required = true,
                    options = listOf(
                        SmartFollowUpOption("Milch 1,5 %", "Milch (1,5 %)", milkGrams),
                        SmartFollowUpOption("Vollmilch 3,5 %", "Vollmilch (3,5 %)", milkGrams),
                        SmartFollowUpOption("Haferdrink (ungesüßt)", "Haferdrink (ungesüßt, Calcium)", milkGrams),
                        SmartFollowUpOption("Sojadrink (ungesüßt)", "Sojadrink (ungesüßt, Calcium)", milkGrams)
                    )
                )
            )
        }

        // G) Pizza / Flammkuchen
        if (containsAny(lower, listOf("pizza", "flammkuchen"))) {
            matchedTemplate = matchedTemplate ?: DishQuestionTemplates.findById("pizza_flammkuchen")
            if (lower.contains("flammkuchen")) {
                catalogByName["Flammkuchenteig (gebacken)"]?.let {
                    matchedIngredients[it.name] = DraftIngredient(name = it.name, grams = (120.0 * portionSize.multiplier).roundToInt().toDouble(), per100g = it.per100gProfile())
                }
                if (!containsAny(lower, listOf("crème", "creme", "schmand", "saure sahne"))) {
                    catalogByName["Crème fraîche (30 % Fett)"]?.let {
                        matchedIngredients[it.name] = DraftIngredient(name = it.name, grams = (60.0 * portionSize.multiplier).roundToInt().toDouble(), per100g = it.per100gProfile())
                    }
                }
            } else {
                questions.add(
                    SmartFollowUpQuestion(
                        id = "q_pizza_dough",
                        question = "Welcher Pizzateig war es?",
                        reason = "Vollkornteig hat deutlich mehr Ballaststoffe.",
                        required = true,
                        options = listOf(
                            SmartFollowUpOption("Normaler Weizenteig", "Pizzateig (Weizen, gebacken)", 180.0 * portionSize.multiplier),
                            SmartFollowUpOption("Vollkornteig", "Pizzateig (Vollkorn, gebacken)", 180.0 * portionSize.multiplier)
                        )
                    )
                )
                if (!hasAnySauce) {
                    catalogByName["Tomatensoße (hausgemacht)"]?.let {
                        matchedIngredients[it.name] = DraftIngredient(name = it.name, grams = (70.0 * portionSize.multiplier).roundToInt().toDouble(), per100g = it.per100gProfile())
                    }
                }
                if (!hasAnyCheese && !isNegated(lower, "käse")) {
                    questions.add(
                        SmartFollowUpQuestion(
                            id = "q_pizza_cheese",
                            question = "Welcher Käse war auf der Pizza?",
                            reason = "Käse ist einer der Hauptlieferanten für Fett und Eiweiß auf Pizza.",
                            required = true,
                            options = listOf(
                                SmartFollowUpOption("Mozzarella (80 g)", "Mozzarella", 80.0 * portionSize.multiplier),
                                SmartFollowUpOption("Gouda / Reibekäse (70 g)", "Gouda / Schnittkäse", 70.0 * portionSize.multiplier),
                                SmartFollowUpOption("Ohne Käse", null)
                            )
                        )
                    )
                }
            }
        }

        // H) Döner / Wrap / Dürüm
        if (containsAny(lower, listOf("döner", "doner", "dürüm", "wrap", "kebab"))) {
            matchedTemplate = matchedTemplate ?: DishQuestionTemplates.findById("wrap_doener")
            if (!hasAnyBread) {
                if (lower.contains("döner") || lower.contains("doner")) {
                    catalogByName["Fladenbrot / Pita (Weizen)"]?.let {
                        matchedIngredients[it.name] = DraftIngredient(name = it.name, grams = (110.0 * portionSize.multiplier).roundToInt().toDouble(), per100g = it.per100gProfile())
                    }
                } else {
                    questions.add(
                        SmartFollowUpQuestion(
                            id = "q_wrap_shell",
                            question = "Welcher Wrap war es?",
                            reason = "Vollkorn-Wraps liefern doppelt so viele Ballaststoffe.",
                            required = true,
                            options = listOf(
                                SmartFollowUpOption("Weizen-Wrap / Dürüm", "Tortilla-Wrap (Weizen)", 75.0 * portionSize.multiplier),
                                SmartFollowUpOption("Vollkorn-Wrap", "Tortilla-Wrap (Vollkorn)", 75.0 * portionSize.multiplier)
                            )
                        )
                    )
                }
            }
            val hasProteinInWrap = matchedIngredients.keys.any {
                it.contains("Döner") || it.contains("Hähnchen") || it.contains("Falafel") || it.contains("Feta") || it.contains("Tofu")
            }
            if (!hasProteinInWrap) {
                questions.add(
                    SmartFollowUpQuestion(
                        id = "q_wrap_fill",
                        question = "Was war die Hauptfüllung?",
                        reason = "Fleisch, Falafel oder Feta bestimmen Eiweiß und Fett.",
                        required = true,
                        options = listOf(
                            SmartFollowUpOption("Hähnchen-Döner", "Dönerfleisch (Hähnchen)", 130.0 * portionSize.multiplier),
                            SmartFollowUpOption("Kalb / Rind", "Dönerfleisch (Kalb/Rind)", 130.0 * portionSize.multiplier),
                            SmartFollowUpOption("Falafel", "Falafel (gebacken)", 110.0 * portionSize.multiplier),
                            SmartFollowUpOption("Vegetarisch mit Feta", "Feta / Hirtenkäse", 60.0 * portionSize.multiplier)
                        )
                    )
                )
            }
            if (!hasAnySauce && !isNegated(lower, "soße")) {
                questions.add(
                    SmartFollowUpQuestion(
                        id = "q_wrap_sauce",
                        question = "War Soße drauf?",
                        reason = "Knoblauch- oder Kräutersoße enthält oft extra Kalorien und Salz.",
                        required = false,
                        options = listOf(
                            SmartFollowUpOption("Knoblauch- / Kräutersoße", "Tzatziki / Knoblauchsoße (Joghurt)", 45.0 * portionSize.multiplier),
                            SmartFollowUpOption("Hummus", "Hummus (Kichererbsenmus)", 45.0 * portionSize.multiplier),
                            SmartFollowUpOption("Ohne Soße", null)
                        )
                    )
                )
            }
        }

        // I) Salat
        if (containsWholeWordOrCompound(lower, "salat") && !hasAnySauce && !isNegated(lower, "dressing") && !isNegated(lower, "öl")) {
            matchedTemplate = matchedTemplate ?: DishQuestionTemplates.findById("salad_bowl")
            if (!hasAnyVeggie) {
                catalogByName["Blattsalat / Feldsalat"]?.let {
                    matchedIngredients[it.name] = DraftIngredient(name = it.name, grams = (90.0 * portionSize.multiplier).roundToInt().toDouble(), per100g = it.per100gProfile())
                }
            }
            questions.add(
                SmartFollowUpQuestion(
                    id = "q_salad_dressing",
                    question = "Welches Dressing war am Salat?",
                    reason = "Öl-Dressing hat oft mehr Kalorien als der ganze Salat selbst.",
                    required = true,
                    options = listOf(
                        SmartFollowUpOption("Essig & Öl Dressing", "Salatdressing (Essig & Öl)", 25.0 * portionSize.multiplier),
                        SmartFollowUpOption("Joghurt-Dressing", "Joghurt-Salatdressing", 40.0 * portionSize.multiplier),
                        SmartFollowUpOption("Olivenöl (1 EL)", "Olivenöl", 10.0),
                        SmartFollowUpOption("Ohne Dressing", null)
                    )
                )
            )
        }

        // J) Müsli / Haferbrei / Porridge ohne Flüssigkeit
        if (containsAny(lower, listOf("müsli", "haferbrei", "porridge")) && !hasAnyLiquid && !containsWholeWordOrCompound(lower, "milch")) {
            matchedTemplate = matchedTemplate ?: DishQuestionTemplates.findById("porridge_smoothie")
            if ("Haferflocken (zart/kernig)" !in matchedIngredients) {
                catalogByName["Haferflocken (zart/kernig)"]?.let {
                    matchedIngredients[it.name] = DraftIngredient(name = it.name, grams = (60.0 * portionSize.multiplier).roundToInt().toDouble(), per100g = it.per100gProfile())
                }
            }
            questions.add(
                SmartFollowUpQuestion(
                    id = "q_muesli_liquid",
                    question = "Womit hast du es gemischt?",
                    reason = "Milch, Joghurt oder Haferdrink liefern Eiweiß und Calcium.",
                    required = true,
                    options = listOf(
                        SmartFollowUpOption("Milch 1,5 %", "Milch (1,5 %)", 200.0 * portionSize.multiplier),
                        SmartFollowUpOption("Haferdrink (ungesüßt)", "Haferdrink (ungesüßt, Calcium)", 200.0 * portionSize.multiplier),
                        SmartFollowUpOption("Naturjoghurt", "Naturjoghurt (3,5 %)", 150.0 * portionSize.multiplier),
                        SmartFollowUpOption("Magerquark", "Magerquark", 150.0 * portionSize.multiplier),
                        SmartFollowUpOption("Nur Wasser", null)
                    )
                )
            )
        }

        // K) Generische Schokolade
        val hasChoc = matchedIngredients.keys.any { it.contains("schokolade", ignoreCase = true) }
        if (containsWholeWordOrCompound(lower, "schokolade") && !hasChoc) {
            val chocGrams = extractGramsBeforeKeyword(lower, "schokolade", 25.0, portionSize)
            questions.add(
                SmartFollowUpQuestion(
                    id = "q_choc_type",
                    question = "Welche Schokolade war es?",
                    reason = "Zartbitterschokolade hat viel weniger Zucker und mehr Ballaststoffe.",
                    required = true,
                    options = listOf(
                        SmartFollowUpOption("Vollmilchschokolade", "Vollmilchschokolade", chocGrams),
                        SmartFollowUpOption("Zartbitterschokolade (70 %)", "Zartbitterschokolade (70 %)", chocGrams)
                    )
                )
            )
        }

        // L) Pfannengericht / Gebraten ohne erwähntes Öl
        val hasAnyOilOrFat = matchedIngredients.keys.any { it.contains("öl", ignoreCase = true) || it == "Butter" || it.contains("Margarine") }
        if (containsAny(lower, listOf("pfanne", "gebraten", "gemüsepfanne", "curry", "auflauf")) && !hasAnyOilOrFat && !isNegated(lower, "öl")) {
            matchedTemplate = matchedTemplate ?: DishQuestionTemplates.findById(
                if (lower.contains("auflauf")) "casserole" else "pan_fry"
            )
            questions.add(
                SmartFollowUpQuestion(
                    id = "q_pan_fat",
                    question = "Womit wurde gebraten oder verfeinert?",
                    reason = "1 EL Öl oder Butter hat ca. 80 bis 90 kcal.",
                    required = false,
                    options = listOf(
                        SmartFollowUpOption("1 EL Rapsöl", "Rapsöl", 10.0),
                        SmartFollowUpOption("1 EL Olivenöl", "Olivenöl", 10.0),
                        SmartFollowUpOption("1 EL Butter", "Butter", 12.0),
                        SmartFollowUpOption("Ohne extra Fett", null)
                    )
                )
            )
        }

        // Titel sauber bestimmen
        val suggestedTitle = buildCleanTitle(text, matchedTemplate, matchedIngredients.values.toList())

        // Ruhige, einfache deutsche Sprach-Zusammenfassung
        val ingredientsList = matchedIngredients.values.toList()
        val spokenSummary = buildSpokenSummary(
            ingredients = ingredientsList,
            questions = questions,
            simpleLanguage = simpleLanguage
        )

        return ParsedMealInput(
            rawText = text,
            suggestedTitle = suggestedTitle,
            detectedMealType = detectedMealType,
            detectedPortionSize = portionSize,
            recognizedIngredients = ingredientsList,
            followUpQuestions = questions,
            matchedTemplate = matchedTemplate,
            spokenSummary = spokenSummary
        )
    }

    /**
     * Kombiniert die automatisch erkannten Zutaten mit den 1-Tipp-Antworten des Nutzers.
     * Alle Nährwerte stammen zu 100 % aus der lokalen Datenbank.
     */
    fun combineWithAnswers(
        parsed: ParsedMealInput,
        selectedIngredientNames: Set<String>,
        answers: Map<String, List<SmartFollowUpOption>>,
        catalog: List<FoodCatalogEntity>
    ): List<DraftIngredient> {
        val byName = catalog.associateBy { it.name }
        val result = linkedMapOf<String, DraftIngredient>()

        parsed.recognizedIngredients
            .filter { it.name in selectedIngredientNames }
            .forEach { result[it.name] = it }

        parsed.followUpQuestions.forEach { q ->
            answers[q.id].orEmpty().forEach { opt ->
                val catName = opt.catalogName ?: return@forEach
                val item = byName[catName] ?: return@forEach
                result[item.name] = DraftIngredient(
                    name = item.name,
                    grams = opt.grams.coerceAtLeast(5.0).roundToInt().toDouble(),
                    per100g = item.per100gProfile(),
                    fromDatabase = true
                )
            }
        }
        return result.values.toList()
    }

    private fun detectMealType(lower: String): MealType? = when {
        containsAny(lower, listOf("frühstück", "gefrühstückt", "morgens")) -> MealType.BREAKFAST
        containsAny(lower, listOf("mittagessen", "mittags", "zum mittag")) -> MealType.LUNCH
        containsAny(lower, listOf("abendbrot", "abendessen", "abends", "zu abend")) -> MealType.DINNER
        containsAny(lower, listOf("snack", "zwischendurch", "nachmittags", "knabberei")) -> MealType.SNACK
        else -> null
    }

    private fun detectPortionSize(lower: String): PortionSize = when {
        containsAny(lower, listOf("kleine portion", "kleiner teller", "kleine schüssel", "kleinen teller", "wenig")) -> PortionSize.SMALL
        containsAny(lower, listOf("große portion", "großer teller", "große schüssel", "großen teller", "großer döner", "großen döner", "riesig")) -> PortionSize.LARGE
        else -> PortionSize.MEDIUM
    }

    private fun extractGramsBeforeKeyword(
        lower: String,
        keyword: String,
        defaultUnitGrams: Double,
        portionSize: PortionSize
    ): Double {
        val idx = lower.indexOf(keyword)
        if (idx < 0) return (defaultUnitGrams * portionSize.multiplier).roundToInt().toDouble().coerceAtLeast(5.0)

        // Bis zu 28 Zeichen vor dem Keyword untersuchen
        val prefix = lower.substring((idx - 28).coerceAtLeast(0), idx).trim()

        // 1. Exakte Gramm oder Milliliter: z. B. "200 g", "250ml", "15 gramm", "0,5 l"
        Regex("(\\d+(?:[.,]\\d+)?)\\s*(g|gramm|ml|milliliter|l|liter)\\s*$").find(prefix)?.let { m ->
            val value = m.groupValues[1].replace(",", ".").toDoubleOrNull() ?: return@let
            val unit = m.groupValues[2]
            val grams = if (unit == "l" || unit == "liter") value * 1000.0 else value
            return grams.coerceIn(1.0, 2500.0).roundToInt().toDouble()
        }

        // 2. Haushaltsmaße: Scheiben, EL, TL, Tassen, Gläser, Becher, Handvoll, Teller, Stück
        val householdRegex = Regex("(\\d+(?:[.,]\\d+)?|[a-zäöüß]+)\\s*(scheiben|scheibe|el|esslöffel|tl|teelöffel|tassen|tasse|gläser|glas|becher|handvoll|teller|schüsseln|schüssel|portionen|portion|stück)\\s*$")
        householdRegex.find(prefix)?.let { m ->
            val rawNum = m.groupValues[1]
            val count = rawNum.replace(",", ".").toDoubleOrNull() ?: numberWords[rawNum] ?: 1.0
            val unit = m.groupValues[2]
            val grams = when (unit) {
                "el", "esslöffel" -> count * 10.0
                "tl", "teelöffel" -> count * 5.0
                "tasse", "tassen", "glas", "gläser" -> count * 200.0
                "becher" -> count * 150.0
                "handvoll" -> count * 25.0
                "scheibe", "scheiben", "stück" -> count * defaultUnitGrams
                else -> count * defaultUnitGrams * portionSize.multiplier
            }
            return grams.coerceIn(5.0, 2500.0).roundToInt().toDouble()
        }

        // 3. Direkte Zahl oder Zahlwort direkt davor: z. B. "2 eier", "zwei äpfel", "eine banane"
        Regex("(\\d+(?:[.,]\\d+)?|[a-zäöüß]+)\\s*$").find(prefix)?.let { m ->
            val token = m.groupValues[1]
            val count = token.replace(",", ".").toDoubleOrNull() ?: numberWords[token]
            if (count != null) {
                return (count * defaultUnitGrams).coerceIn(5.0, 2500.0).roundToInt().toDouble()
            }
        }

        return (defaultUnitGrams * portionSize.multiplier).roundToInt().toDouble().coerceAtLeast(5.0)
    }

    private fun isNegated(lower: String, keyword: String): Boolean {
        val idx = lower.indexOf(keyword)
        if (idx < 0) return false
        val before = lower.substring((idx - 16).coerceAtLeast(0), idx)
        return Regex("\\b(ohne|kein|keine|keinen|keiner|nicht)\\b").containsMatchIn(before)
    }

    private fun containsWholeWordOrCompound(lower: String, keyword: String): Boolean {
        if (keyword.contains(" ")) return lower.contains(keyword)
        // Für kurze Wörter wie "ei", "reis", "brot", "milch" Wortgrenzen prüfen, damit "ei" nicht in "weizen" matcht!
        return if (keyword.length <= 4) {
            Regex("(^|[^a-zäöüß])${Regex.escape(keyword)}($|[^a-zäöüß])").containsMatchIn(lower)
        } else {
            lower.contains(keyword)
        }
    }

    private fun containsAny(lower: String, words: List<String>): Boolean =
        words.any { containsWholeWordOrCompound(lower, it) }

    private fun buildCleanTitle(
        rawText: String,
        template: DishTemplate?,
        ingredients: List<DraftIngredient>
    ): String {
        val cleaned = rawText
            .replace(Regex("(?i)^(ich habe|ich hatte|heute gab es|zum frühstück|zum mittagessen|zum abendbrot|als snack|ich aß)\\s+"), "")
            .replace(Regex("(?i)\\s+(gegessen|getrunken)\\.?$"), "")
            .trim()
        return when {
            cleaned.length in 3..42 -> cleaned.replaceFirstChar { it.uppercaseChar() }
            template != null -> template.title
            ingredients.isNotEmpty() -> ingredients.take(2).joinToString(" & ") { it.name.substringBefore(" (") }
            else -> "Meine Mahlzeit"
        }
    }

    private fun buildSpokenSummary(
        ingredients: List<DraftIngredient>,
        questions: List<SmartFollowUpQuestion>,
        simpleLanguage: Boolean
    ): String {
        if (ingredients.isEmpty() && questions.isEmpty()) {
            return "Ich habe leider noch kein Lebensmittel erkannt. Sag oder schreib zum Beispiel: Zwei Scheiben Brot mit Käse, oder Nudelsuppe mit Karotten."
        }
        val ingNames = ingredients.joinToString(", ") { "${it.grams.roundToInt()} Gramm ${it.name.substringBefore(" (")}" }
        return buildString {
            if (ingredients.isNotEmpty()) {
                append(if (simpleLanguage) "Ich habe erkannt: $ingNames. " else "Automatisch aus deiner Datenbank erkannt: $ingNames. ")
            }
            if (questions.isNotEmpty()) {
                val countWord = if (questions.size == 1) "eine kurze Frage" else "${questions.size} kurze Fragen"
                append("Ich habe noch $countWord, damit alles genau stimmt: ${questions.first().question}")
            } else {
                append("Alles ist klar erkannt. Du kannst direkt speichern oder die Mengen anpassen.")
            }
        }.trim()
    }
}
