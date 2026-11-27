package com.nutricheck.app.ui.screens

import android.content.Context
import android.net.Uri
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
import com.nutricheck.app.domain.AiFollowUpOption
import com.nutricheck.app.domain.DishQuestionTemplates
import com.nutricheck.app.domain.DishTemplate
import com.nutricheck.app.domain.GeminiPhotoParser
import com.nutricheck.app.domain.IngredientOption
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.domain.PortionSize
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
    onContinueToEditor: (String, MealSource, String?, List<DraftIngredient>) -> Unit
) {
    val highContrast = LocalHighContrast.current
    val cardBorder = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null

    val templates = photoAnalysis?.suggestedTemplates ?: DishQuestionTemplates.allTemplates
    var selectedTemplate by remember(templates) { mutableStateOf<DishTemplate>(templates.first()) }
    var portionSize by remember { mutableStateOf(PortionSize.MEDIUM) }
    val selections = remember(selectedTemplate.id) { mutableStateMapOf<String, List<IngredientOption>>() }

    // Direkt erkannte Zutaten aus ML-Kit-Vorschlägen oder strukturiertem Gemini-Modus
    val selectedSuggestedCatalog = remember(photoAnalysis) {
        mutableStateListOf<Pair<FoodCatalogEntity, Double>>().apply {
            val aiDrafts = photoAnalysis?.structuredAiResult?.recognizedIngredients.orEmpty()
            aiDrafts.filter { !it.uncertain && it.matchedCatalogItem != null }.forEach { rec ->
                add(rec.matchedCatalogItem!! to rec.grams)
            }
        }
    }
    val aiQuestionAnswers = remember(photoAnalysis) { mutableStateMapOf<String, AiFollowUpOption>() }

    val selectedOptions: List<IngredientOption> = selectedTemplate.steps.flatMap { step ->
        selections[step.id].orEmpty()
    }

    val previewIngredients = remember(
        selectedOptions,
        portionSize,
        catalog,
        selectedSuggestedCatalog.toList(),
        aiQuestionAnswers.toMap()
    ) {
        val fromTemplate = DishQuestionTemplates.buildIngredientsFromSelection(selectedOptions, portionSize, catalog)
        val fromAiQuestions = aiQuestionAnswers.values.mapNotNull { opt ->
            val matched = GeminiPhotoParser.matchCatalogItem(opt.catalogHint, catalog) ?: return@mapNotNull null
            DraftIngredient(
                name = matched.name,
                grams = (opt.grams * portionSize.multiplier).roundToInt().toDouble().coerceAtLeast(5.0),
                per100g = matched.per100gProfile(),
                fromDatabase = true
            )
        }
        val fromDirectSuggestions = selectedSuggestedCatalog.map { (item, grams) ->
            DraftIngredient(
                name = item.name,
                grams = (grams * portionSize.multiplier).roundToInt().toDouble().coerceAtLeast(5.0),
                per100g = item.per100gProfile(),
                fromDatabase = true
            )
        }
        // Duplikate nach Name zusammenführen (Auswahl aus Template/Rückfrage hat Vorrang)
        val combined = linkedMapOf<String, DraftIngredient>()
        (fromDirectSuggestions + fromTemplate + fromAiQuestions).forEach { ing ->
            combined[ing.name.lowercase()] = ing
        }
        combined.values.toList()
    }
    val previewTotals = previewIngredients.fold(NutrientProfile()) { acc, ing -> acc + ing.totalNutrients }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Zutaten kurz bestätigen") },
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
            } else if (photoAnalysis != null) {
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
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Ich rate nicht blind – bitte kurz bestätigen:",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val hintText = photoAnalysis.aiHint
                                ?: if (photoAnalysis.germanLabels.isNotEmpty())
                                    "Auf dem Foto erkannt: ${photoAnalysis.germanLabels.joinToString(", ")}. Bitte wähle unten die genauen Zutaten."
                                else
                                    "Wähle unten einfach die passende Gerichtsart und tippe die genauen Zutaten an."
                            Text(hintText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                // Direkt vorgeschlagene Einzelzutaten (On-Device ML Kit oder Gemini)
                val quickCandidates = buildList {
                    photoAnalysis.structuredAiResult?.recognizedIngredients?.forEach { rec ->
                        rec.matchedCatalogItem?.let { add(it to rec.grams) }
                    }
                    photoAnalysis.suggestedCatalogItems.forEach { item ->
                        if (none { it.first.name == item.name }) {
                            add(item to item.defaultPortionGrams)
                        }
                    }
                }.take(8)

                if (quickCandidates.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Erkannte Zutaten direkt antippen",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                quickCandidates.forEach { (item, grams) ->
                                    val isChosen = selectedSuggestedCatalog.any { it.first.name == item.name }
                                    FilterChip(
                                        selected = isChosen,
                                        onClick = {
                                            if (isChosen) {
                                                selectedSuggestedCatalog.removeAll { it.first.name == item.name }
                                            } else {
                                                selectedSuggestedCatalog.add(item to grams)
                                            }
                                        },
                                        label = { Text("${item.name} (${grams.roundToInt()} g)") },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .semantics {
                                                stateDescription = if (isChosen) "Ausgewählt" else "Nicht ausgewählt"
                                            }
                                    )
                                }
                            }
                        }
                    }
                }

                // Strukturierte Gemini-Rückfragen direkt als 1-Tipp-Buttons
                val aiQuestions = photoAnalysis.structuredAiResult?.followUpQuestions.orEmpty()
                if (aiQuestions.isNotEmpty()) {
                    item {
                        Text(
                            text = "Gezielte Rückfragen zum Foto",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                    aiQuestions.forEach { q ->
                        item(key = q.id) {
                            val chosenOpt = aiQuestionAnswers[q.id]
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                        val isSelected = chosenOpt?.label == opt.label
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                if (isSelected) aiQuestionAnswers.remove(q.id)
                                                else aiQuestionAnswers[q.id] = opt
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
            }

            // Schritt 0: Gerichtsart wählen (alle 14 Vorlagen, beste Treffer zuerst)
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

            // Fragen zu den genauen Zutaten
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
                Button(
                    onClick = {
                        val src = if (photoPath != null) MealSource.PHOTO else MealSource.MANUAL
                        val chosenTitle = photoAnalysis?.structuredAiResult?.dishName?.ifBlank { null }
                            ?: selectedTemplate.title
                        onContinueToEditor(chosenTitle, src, photoPath, previewIngredients)
                    },
                    enabled = previewIngredients.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Weiter zu Mengen & Speichern (${mealType.label})")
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
