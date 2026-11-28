package com.nutricheck.app.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.data.remote.PhotoAnalysisResult
import com.nutricheck.app.domain.CookingAccuracyHelper
import com.nutricheck.app.domain.CookingFatOption
import com.nutricheck.app.domain.DishQuestionTemplates
import com.nutricheck.app.domain.DishTemplate
import com.nutricheck.app.domain.IngredientOption
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.domain.PhotoClarificationOption
import com.nutricheck.app.domain.PortionSize
import com.nutricheck.app.domain.PreparationOrigin
import com.nutricheck.app.domain.SaltSeasoningOption
import com.nutricheck.app.domain.SmartPhotoClarifier
import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.MealSource
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.ui.theme.LocalHighContrast
import java.io.File
import kotlin.math.roundToInt

@Composable
fun AddHubScreen(
    defaultMealType: MealType,
    lastMealForType: MealWithIngredients?,
    recipeCount: Int,
    onOpenVoiceInput: () -> Unit,
    onPhotoCaptured: (Uri, String) -> Unit,
    onOpenNutritionLabelScanner: () -> Unit,
    onOpenBarcodeScanner: () -> Unit,
    onOpenDishWizard: () -> Unit,
    onOpenRecipes: () -> Unit,
    onCopyLastMeal: (MealWithIngredients) -> Unit,
    onOpenManualEditor: () -> Unit
) {
    val context = LocalContext.current
    val highContrast = LocalHighContrast.current
    val cardBorder = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null

    var pendingPhotoFile by remember { mutableStateOf<File?>(null) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingPhotoUri
        val file = pendingPhotoFile
        if (success && uri != null && file != null) {
            onPhotoCaptured(uri, file.absolutePath)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = copyUriToInternalPhoto(context, uri)
            onPhotoCaptured(uri, savedPath ?: uri.toString())
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.semantics(mergeDescendants = true) { heading() }) {
                Text(
                    text = "Mahlzeit erfassen",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Ausgewählt: ${defaultMealType.label}. Alle Methoden sind 100 % kostenlos und berechnen Nährwerte strikt aus echten Zutaten.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            ActionTileCard(
                icon = Icons.Default.Mic,
                title = "Einfach sagen oder schreiben (Mikrofon)",
                subtitle = "Sag z. B. „2 Scheiben Brot mit Käse“ oder „1 Teller Nudelsuppe“ – die App erkennt alles und fragt bei Unklarheiten kurz nach.",
                cardBorder = cardBorder,
                onClick = onOpenVoiceInput
            )
        }

        if (lastMealForType != null) {
            item {
                ActionTileCard(
                    icon = Icons.Default.ContentCopy,
                    title = "Letztes ${defaultMealType.label} kopieren",
                    subtitle = "„${lastMealForType.meal.title}“ (${lastMealForType.totalNutrients.calories.roundToInt()} kcal) mit 1 Tipp übernehmen & bei Bedarf anpassen.",
                    cardBorder = cardBorder,
                    onClick = { onCopyLastMeal(lastMealForType) }
                )
            }
        }

        item {
            ActionTileCard(
                icon = Icons.Default.Book,
                title = "Eigene Rezepte & Favoriten ($recipeCount)",
                subtitle = "Gespeicherte Lieblingsgerichte mit 1 Tipp als halbe, ganze oder doppelte Portion eintragen.",
                cardBorder = cardBorder,
                onClick = onOpenRecipes
            )
        }

        item {
            ActionTileCard(
                icon = Icons.Default.CameraAlt,
                title = "Foto aufnehmen & Zutaten prüfen",
                subtitle = "Kostenlose Erkennung auf dem Handy (Deutsch-Mapping) + kurze 1-Tipp-Rückfragen.",
                cardBorder = cardBorder,
                onClick = {
                    val file = createMealPhotoFile(context)
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    pendingPhotoFile = file
                    pendingPhotoUri = uri
                    cameraLauncher.launch(uri)
                }
            )
        }

        item {
            ActionTileCard(
                icon = Icons.Default.PhotoLibrary,
                title = "Foto aus Galerie wählen",
                subtitle = "Vorhandenes Essensfoto auswählen und die Zutaten mit wenigen Tipps bestätigen.",
                cardBorder = cardBorder,
                onClick = {
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            )
        }

        item {
            ActionTileCard(
                icon = Icons.Default.QrCodeScanner,
                title = "Barcode scannen (Open Food Facts)",
                subtitle = "Mit Signalton, Vibration & TalkBack-Ansage – oder Barcode-Nummer manuell eintippen.",
                cardBorder = cardBorder,
                onClick = onOpenBarcodeScanner
            )
        }

        item {
            ActionTileCard(
                icon = Icons.Default.CameraAlt,
                title = "Nährwerttabelle fotografieren & vorlesen",
                subtitle = "Packungsrückseite abfotografieren – KI liest Kalorien, Ballaststoffe & Co. exakt ab und liest sie vor.",
                cardBorder = cardBorder,
                onClick = onOpenNutritionLabelScanner
            )
        }

        item {
            ActionTileCard(
                icon = Icons.Default.RestaurantMenu,
                title = "1-Tipp-Zutaten-Assistent (14 Gerichte)",
                subtitle = "Suppe, Eintopf, Pfanne, Auflauf, Pizza, Wrap/Döner, Porridge, Brotzeit & mehr.",
                cardBorder = cardBorder,
                onClick = onOpenDishWizard
            )
        }

        item {
            ActionTileCard(
                icon = Icons.Default.EditNote,
                title = "Suche & Manuelle Eingabe",
                subtitle = "Über 230 Offline-Grundzutaten durchsuchen, online suchen oder eigene Zutat anlegen.",
                cardBorder = cardBorder,
                onClick = onOpenManualEditor
            )
        }
    }
}

@Composable
private fun ActionTileCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    cardBorder: BorderStroke?,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$title. $subtitle"
            },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.size(52.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DishWizardScreen(
    photoPath: String?,
    photoAnalysis: PhotoAnalysisResult?,
    isAnalyzingPhoto: Boolean,
    catalog: List<FoodCatalogEntity>,
    mealType: MealType,
    onBack: () -> Unit,
    onRefinePhotoWithCorrection: (String) -> Unit,
    onSaveDirectly: (String, MealSource, String?, List<DraftIngredient>) -> Unit,
    onContinueToEditor: (String, MealSource, String?, List<DraftIngredient>) -> Unit
) {
    val highContrast = LocalHighContrast.current
    val cardBorder = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null

    val isPhotoMode = photoPath != null
    val smartPlan = remember(photoAnalysis, catalog) {
        photoAnalysis?.smartPlan ?: photoAnalysis?.let {
            SmartPhotoClarifier.buildPlan(it.detectedLabels, it.germanLabels, it.structuredAiResult, catalog)
        }
    }

    val templates = photoAnalysis?.suggestedTemplates ?: DishQuestionTemplates.allTemplates
    var selectedTemplate by remember(templates) { mutableStateOf<DishTemplate>(templates.first()) }
    var portionSize by remember { mutableStateOf(PortionSize.MEDIUM) }
    var preparationOrigin by remember(photoAnalysis) { mutableStateOf(PreparationOrigin.HOMEMADE) }
    var cookingFat by remember(photoAnalysis) { mutableStateOf(CookingFatOption.NONE) }
    var saltSeasoning by remember(photoAnalysis) { mutableStateOf(SaltSeasoningOption.NONE) }
    val selections = remember(selectedTemplate.id) { mutableStateMapOf<String, List<IngredientOption>>() }

    // Wenn ein Foto etwas Konkretes erkannt hat, blenden wir die 14 allgemeinen Vorlagen aus
    // und zeigen NUR das Erkannte + die wirklich nötigen Rückfragen (mit optionalem Fallback-Button).
    var showAllTemplatesManually by remember(photoAnalysis) {
        mutableStateOf(!isPhotoMode || (smartPlan != null && !smartPlan.hasSpecificRecognition))
    }

    // Direkt eindeutig erkannte Zutaten vom Foto (automatisch vorausgewählt, abwählbar)
    val selectedRecognizedItems = remember(smartPlan) {
        mutableStateListOf<Pair<FoodCatalogEntity, Double>>().apply {
            smartPlan?.recognizedItems
                ?.filter { it.isCertain && it.catalogItem != null }
                ?.forEach { rec -> add(rec.catalogItem!! to rec.defaultGrams) }
        }
    }

    // Antworten auf die gezielten, realistischen Rückfragen zum Foto
    val clarificationAnswers = remember(smartPlan) {
        mutableStateMapOf<String, List<PhotoClarificationOption>>()
    }
    val dismissedQuestions = remember(smartPlan) {
        mutableStateMapOf<String, Boolean>()
    }

    val catalogByName = remember(catalog) { catalog.associateBy { it.name } }

    val selectedOptions: List<IngredientOption> = if (showAllTemplatesManually) {
        selectedTemplate.steps.flatMap { step -> selections[step.id].orEmpty() }
    } else {
        emptyList()
    }

    val previewIngredients = remember(
        selectedOptions,
        portionSize,
        preparationOrigin,
        cookingFat,
        saltSeasoning,
        catalog,
        selectedRecognizedItems.toList(),
        clarificationAnswers.toMap(),
        showAllTemplatesManually
    ) {
        val fromTemplate = if (showAllTemplatesManually) {
            DishQuestionTemplates.buildIngredientsFromSelection(selectedOptions, portionSize, catalog)
        } else {
            emptyList()
        }
        val fromClarifications = clarificationAnswers.values.flatten().mapNotNull { opt ->
            val matched = opt.directItem ?: opt.catalogName?.let { catalogByName[it] } ?: return@mapNotNull null
            DraftIngredient(
                name = matched.name,
                grams = (opt.grams * portionSize.multiplier).roundToInt().toDouble().coerceAtLeast(5.0),
                per100g = matched.per100gProfile(),
                fromDatabase = true
            )
        }
        val fromRecognized = selectedRecognizedItems.map { (item, grams) ->
            DraftIngredient(
                name = item.name,
                grams = (grams * portionSize.multiplier).roundToInt().toDouble().coerceAtLeast(5.0),
                per100g = item.per100gProfile(),
                fromDatabase = true
            )
        }
        val baseItems = fromRecognized + fromClarifications + fromTemplate
        val originExtras = CookingAccuracyHelper.toOriginIngredients(
            origin = preparationOrigin,
            hasMainIngredients = baseItems.isNotEmpty(),
            portionMultiplier = portionSize.multiplier
        )
        val extras = listOfNotNull(
            CookingAccuracyHelper.toFatIngredient(cookingFat),
            CookingAccuracyHelper.toSaltIngredient(saltSeasoning)
        ) + originExtras
        val combined = linkedMapOf<String, DraftIngredient>()
        (baseItems + extras).forEach { ing ->
            combined[ing.name.lowercase()] = ing
        }
        combined.values.toList()
    }
    val previewTotals = previewIngredients.fold(NutrientProfile()) { acc, ing -> acc + ing.totalNutrients }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (isPhotoMode) "Foto-Erkennung & Prüfung" else "Zutaten kurz bestätigen")
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (photoPath != null) {
                item {
                    AsyncImage(
                        model = photoPath,
                        contentDescription = "Aufgenommenes Foto deiner Mahlzeit",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    )
                }
            }

            if (isAnalyzingPhoto) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Text("Foto wird kostenlos auf dem Gerät ausgewertet…")
                    }
                }
            } else if (isPhotoMode && smartPlan != null) {
                // 1. Klare Anzeige: Was wurde auf dem Foto erkannt?
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (highContrast) 1f else 0.65f),
                        shape = MaterialTheme.shapes.medium,
                        border = cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                liveRegion = LiveRegionMode.Polite
                            }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val engineBadge = photoAnalysis?.usedModel?.let { "KI-Analyse ($it)" }
                                ?: "Offline-Erkennung (auf dem Gerät)"
                            Text(
                                text = "Auf dem Foto erkannt · $engineBadge",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = smartPlan.summaryNote,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            photoAnalysis?.aiFallbackNote?.let { note ->
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            if (smartPlan.recognizedItems.isNotEmpty()) {
                                val labelsLine = smartPlan.recognizedItems.joinToString(" · ") { item ->
                                    if (item.isCertain) "✓ ${item.displayName}" else "? ${item.displayName}"
                                }
                                Text(
                                    text = labelsLine,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // 2. ALLE sicher erkannten Zutaten einzeln gelistet – ohne Frage, nur mit "Passt nicht / Bearbeiten"
                val certainItems = smartPlan.recognizedItems.filter { it.isCertain && it.catalogItem != null }
                if (certainItems.isNotEmpty()) {
                    item {
                        Text(
                            text = "Erkannt (keine Rückfrage nötig)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                    certainItems.forEach { rec ->
                        item(key = "certain_${rec.catalogItem!!.name}") {
                            val item = rec.catalogItem!!
                            val currentPair = selectedRecognizedItems.firstOrNull { it.first.name == item.name }
                            val isActive = currentPair != null
                            val activeGrams = ((currentPair?.second ?: rec.defaultGrams) * portionSize.multiplier).roundToInt()
                            val nutrients = item.per100gProfile().scaleByGrams(activeGrams.toDouble())
                            var showEditControls by remember(item.name) { mutableStateOf(false) }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isActive) MaterialTheme.colorScheme.surface
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ),
                                border = cardBorder
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .semantics(mergeDescendants = true) {
                                                    contentDescription = if (isActive) {
                                                        "Erkannt: ${rec.displayName}, $activeGrams Gramm, ${nutrients.calories.roundToInt()} Kilokalorien, ${OptimalCheckEngine.formatVal(nutrients.fiber)} Gramm Ballaststoffe."
                                                    } else {
                                                        "${rec.displayName} entfernt, als passt nicht markiert."
                                                    }
                                                }
                                        ) {
                                            Text(
                                                text = if (isActive) "✓ ${rec.displayName} ($activeGrams g)" else "✕ ${rec.displayName} (entfernt)",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (isActive) {
                                                Text(
                                                    text = "${nutrients.calories.roundToInt()} kcal · ${OptimalCheckEngine.formatVal(nutrients.fiber)} g Ballaststoffe",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                if (!isActive) {
                                                    selectedRecognizedItems.add(item to rec.defaultGrams)
                                                    showEditControls = false
                                                } else {
                                                    showEditControls = !showEditControls
                                                }
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(if (!isActive) "Wieder rein" else "Passt nicht / Bearbeiten")
                                        }
                                    }

                                    if (isActive && showEditControls) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    val idx = selectedRecognizedItems.indexOfFirst { it.first.name == item.name }
                                                    if (idx >= 0) {
                                                        val cur = selectedRecognizedItems[idx]
                                                        selectedRecognizedItems[idx] = cur.first to (cur.second - 25.0).coerceAtLeast(10.0)
                                                    }
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) { Text("-25 g") }
                                            OutlinedButton(
                                                onClick = {
                                                    val idx = selectedRecognizedItems.indexOfFirst { it.first.name == item.name }
                                                    if (idx >= 0) {
                                                        val cur = selectedRecognizedItems[idx]
                                                        selectedRecognizedItems[idx] = cur.first to (cur.second + 25.0)
                                                    }
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) { Text("+25 g") }
                                            OutlinedButton(
                                                onClick = {
                                                    selectedRecognizedItems.removeAll { it.first.name == item.name }
                                                    showEditControls = false
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) { Text("Entfernen (passt nicht)") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Rückfragen (nur wo mehrere realistische Möglichkeiten passen) + danach "Passt nicht"
                if (smartPlan.questions.isNotEmpty()) {
                    item {
                        Text(
                            text = "Kurze Rückfragen (wo mehrere Möglichkeiten passen)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                    smartPlan.questions.forEach { q ->
                        item(key = "smart_q_${q.id}") {
                            val chosenList = clarificationAnswers[q.id].orEmpty()
                            val markedNotMatching = dismissedQuestions[q.id] == true

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                border = cardBorder
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = q.question,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        q.options.forEach { opt ->
                                            val isSelected = !markedNotMatching && chosenList.any { it.label == opt.label }
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    dismissedQuestions[q.id] = false
                                                    clarificationAnswers[q.id] = if (q.multiSelect) {
                                                        if (opt.catalogName == null) {
                                                            if (isSelected) emptyList() else listOf(opt)
                                                        } else {
                                                            val withoutNone = chosenList.filter { it.catalogName != null }
                                                            if (isSelected) withoutNone.filterNot { it.label == opt.label }
                                                            else withoutNone + opt
                                                        }
                                                    } else {
                                                        if (isSelected) emptyList() else listOf(opt)
                                                    }
                                                },
                                                label = { Text(opt.label) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .semantics {
                                                        stateDescription = if (isSelected) "Ausgewählt" else "Nicht ausgewählt"
                                                    }
                                            )
                                        }
                                    }
                                    // Direkt ohne Nachschauen beantwortbar: "Weiß nicht (Normal annehmen)" + "Passt nicht"
                                    if (q.options.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = {
                                                dismissedQuestions[q.id] = false
                                                val fallbackOpt = q.options.firstOrNull { it.catalogName != null || it.directItem != null }
                                                    ?: q.options.first()
                                                clarificationAnswers[q.id] = listOf(fallbackOpt)
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text("Weiß nicht (Normal annehmen)")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val next = !markedNotMatching
                                            dismissedQuestions[q.id] = next
                                            if (next) {
                                                clarificationAnswers.remove(q.id)
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            if (markedNotMatching) "Als „Passt nicht“ markiert (später im Editor selbst wählen)"
                                            else "Passt nicht (später selbst bearbeiten)"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Sofort per Sprache oder Text korrigieren -> KI gleicht nochmal mit dem Foto ab!
                item {
                    var correctionText by remember(photoAnalysis) { mutableStateOf("") }
                    val speechLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartActivityForResult()
                    ) { result ->
                        if (result.resultCode == Activity.RESULT_OK) {
                            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                                ?.firstOrNull()?.trim().orEmpty()
                            if (spoken.isNotBlank()) {
                                correctionText = spoken
                                onRefinePhotoWithCorrection(spoken)
                            }
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (highContrast) 1f else 0.55f)
                        ),
                        border = cardBorder
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Passt etwas nicht? Per Sprache oder Text korrigieren",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                text = "Sag oder schreib z. B. „Das sind Vollkornnudeln und da ist noch Hähnchen drin“ – die KI gleicht es sofort nochmal mit dem Foto ab.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            OutlinedTextField(
                                value = correctionText,
                                onValueChange = { correctionText = it },
                                label = { Text("Korrektur für die KI") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Was soll die KI am Foto korrigieren?")
                                        }
                                        runCatching { speechLauncher.launch(intent) }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Per Sprache korrigieren")
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (correctionText.isNotBlank()) {
                                            onRefinePhotoWithCorrection(correctionText)
                                        }
                                    },
                                    enabled = correctionText.isNotBlank(),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("KI nochmal mit Foto abgleichen")
                                }
                            }
                        }
                    }
                }

                // 5. Optionaler Fallback-Button, falls Erkennung daneben lag
                if (smartPlan.hasSpecificRecognition) {
                    item {
                        OutlinedButton(
                            onClick = { showAllTemplatesManually = !showAllTemplatesManually },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                if (showAllTemplatesManually) "Allgemeine Gerichts-Vorlagen ausblenden"
                                else "Erkennung passt nicht? Anderes Gericht wählen"
                            )
                        }
                    }
                }
            }

            // Allgemeine 14 Gerichts-Vorlagen: nur im manuellen Assistenten oder wenn Foto nichts erkannte / Nutzer umstellt
            if (showAllTemplatesManually) {
                item {
                    val orderedTemplates = (templates + DishQuestionTemplates.allTemplates).distinctBy { it.id }
                    Text(
                        text = "Was für ein Gericht ist es?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        orderedTemplates.forEach { tpl ->
                            val isSelected = selectedTemplate.id == tpl.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedTemplate = tpl },
                                label = { Text(tpl.title) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics {
                                        stateDescription = if (isSelected) "Ausgewählt" else "Nicht ausgewählt"
                                    }
                            )
                        }
                    }
                }

                selectedTemplate.steps.forEach { step ->
                    item(key = "${selectedTemplate.id}_${step.id}") {
                        val chosen = selections[step.id].orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = step.question,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                step.options.forEach { opt ->
                                    val isSelected = chosen.any { it.label == opt.label && it.catalogName == opt.catalogName }
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selections[step.id] = if (step.multiSelect) {
                                                if (isSelected) chosen.filterNot { it.label == opt.label && it.catalogName == opt.catalogName }
                                                else chosen + opt
                                            } else {
                                                if (isSelected) emptyList() else listOf(opt)
                                            }
                                        },
                                        label = { Text(opt.label) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .semantics {
                                                stateDescription = if (isSelected) "Ausgewählt" else "Nicht ausgewählt"
                                            }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Zubereitung (Selber gemacht vs. Gekauft/Restaurant) + Bratfett & Salz – alles ohne Nachschauen!
            item {
                Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Zubereitung, Bratfett & Salz (ohne Nachschauen)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "War das selber gemacht oder gekauft? ${preparationOrigin.shortHint}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PreparationOrigin.entries.forEach { origin ->
                                val isSelected = preparationOrigin == origin
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { preparationOrigin = origin },
                                    label = { Text(origin.label) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics { stateDescription = if (isSelected) "Ausgewählt" else "Nicht ausgewählt" }
                                )
                            }
                        }
                        Text(
                            text = "Wurde mit Öl oder Butter gebraten?",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CookingFatOption.entries.forEach { fatOpt ->
                                val isSelected = cookingFat == fatOpt
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { cookingFat = fatOpt },
                                    label = { Text(fatOpt.label) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics { stateDescription = if (isSelected) "Ausgewählt" else "Nicht ausgewählt" }
                                )
                            }
                        }
                        Text(
                            text = "Wurde zusätzlich gesalzen?",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SaltSeasoningOption.entries.forEach { saltOpt ->
                                val isSelected = saltSeasoning == saltOpt
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { saltSeasoning = saltOpt },
                                    label = { Text(saltOpt.label) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics { stateDescription = if (isSelected) "Ausgewählt" else "Nicht ausgewählt" }
                                )
                            }
                        }
                    }
                }
            }

            // Portionsgröße
            item {
                Text(
                    text = "Portionsgröße",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PortionSize.entries.forEach { size ->
                        val isSelected = portionSize == size
                        FilterChip(
                            selected = isSelected,
                            onClick = { portionSize = size },
                            label = { Text(size.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics {
                                    stateDescription = if (isSelected) "Ausgewählt" else "Nicht ausgewählt"
                                }
                        )
                    }
                }
            }

            // Live-Vorschau
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    border = cardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = "Aktuelle Auswahl: ${previewIngredients.size} Zutaten, ${previewTotals.calories.roundToInt()} Kilokalorien, ${OptimalCheckEngine.formatVal(previewTotals.fiber)} Gramm Ballaststoffe, ${OptimalCheckEngine.formatVal(previewTotals.protein)} Gramm Eiweiß."
                        }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Aus deinen Zutaten (${previewIngredients.size} ausgewählt):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${previewTotals.calories.roundToInt()} kcal · ${OptimalCheckEngine.formatVal(previewTotals.fiber)} g Ballaststoffe · ${OptimalCheckEngine.formatVal(previewTotals.protein)} g Eiweiß",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            item {
                val openQuestions = if (isPhotoMode && !showAllTemplatesManually && smartPlan != null) {
                    smartPlan.questions.count { q ->
                        clarificationAnswers[q.id].isNullOrEmpty() && dismissedQuestions[q.id] != true
                    }
                } else {
                    0
                }
                val src = if (photoPath != null) MealSource.PHOTO else MealSource.MANUAL
                val chosenTitle = if (isPhotoMode && !showAllTemplatesManually && smartPlan != null) {
                    smartPlan.title
                } else {
                    photoAnalysis?.structuredAiResult?.dishName?.ifBlank { null } ?: selectedTemplate.title
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (openQuestions > 0) {
                        Text(
                            text = "Noch $openQuestions kurze Frage(n) offen – bitte oben kurz antippen oder auf „Passt nicht“ drücken.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Button(
                        onClick = {
                            onSaveDirectly(chosenTitle, src, photoPath, previewIngredients)
                        },
                        enabled = previewIngredients.isNotEmpty() && openQuestions == 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Alles direkt übernehmen & speichern (${mealType.label})")
                    }

                    OutlinedButton(
                        onClick = {
                            onContinueToEditor(chosenTitle, src, photoPath, previewIngredients)
                        },
                        enabled = previewIngredients.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                    ) {
                        Text("Vorher noch Mengen / Zutaten bearbeiten")
                    }
                }
            }
        }
    }
}

private fun createMealPhotoFile(context: Context): File {
    val dir = File(context.filesDir, "meal_photos").apply { mkdirs() }
    return File(dir, "meal_${System.currentTimeMillis()}.jpg")
}

private fun copyUriToInternalPhoto(context: Context, uri: Uri): String? = runCatching {
    val dest = createMealPhotoFile(context)
    context.contentResolver.openInputStream(uri)?.use { input ->
        dest.outputStream().use { output -> input.copyTo(output) }
    }
    dest.absolutePath
}.getOrNull()
