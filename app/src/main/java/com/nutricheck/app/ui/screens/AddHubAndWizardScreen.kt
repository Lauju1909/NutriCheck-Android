package com.nutricheck.app.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EditNote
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.data.remote.PhotoAnalysisResult
import com.nutricheck.app.domain.DishQuestionTemplates
import com.nutricheck.app.domain.DishTemplate
import com.nutricheck.app.domain.IngredientOption
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.domain.PortionSize
import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.MealSource
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientProfile
import java.io.File
import kotlin.math.roundToInt

@Composable
fun AddHubScreen(
    defaultMealType: MealType,
    onPhotoCaptured: (Uri, String) -> Unit,
    onOpenBarcodeScanner: () -> Unit,
    onOpenDishWizard: () -> Unit,
    onOpenManualEditor: () -> Unit
) {
    val context = LocalContext.current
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
                    text = "Ausgewählt: ${defaultMealType.label}. Alle Methoden sind 100 % kostenlos und fragen die genauen Zutaten ab.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            ActionTileCard(
                icon = Icons.Default.CameraAlt,
                title = "Foto aufnehmen & Zutaten prüfen",
                subtitle = "Kostenlose Erkennung auf dem Handy + kurze einfache Rückfragen zu den genauen Zutaten.",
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
                onClick = {
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            )
        }

        item {
            ActionTileCard(
                icon = Icons.Default.QrCodeScanner,
                title = "Barcode scannen (Open Food Facts)",
                subtitle = "Verpackte Lebensmittel kostenlos per Kamera scannen oder Barcode-Nummer eintippen.",
                onClick = onOpenBarcodeScanner
            )
        }

        item {
            ActionTileCard(
                icon = Icons.Default.RestaurantMenu,
                title = "Einfacher Zutaten-Assistent",
                subtitle = "Z. B. Nudelsuppe, Brotzeit, Müsli oder Salat: wähle mit großen Buttons genau, was drin ist.",
                onClick = onOpenDishWizard
            )
        }

        item {
            ActionTileCard(
                icon = Icons.Default.EditNote,
                title = "Suche & Manuelle Eingabe",
                subtitle = "Einzelne Lebensmittel suchen oder eigene Zutaten mit Plausibilitätsprüfung anlegen.",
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
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
    val templates = photoAnalysis?.suggestedTemplates ?: DishQuestionTemplates.allTemplates
    var selectedTemplate by remember(templates) { mutableStateOf<DishTemplate>(templates.first()) }
    var portionSize by remember { mutableStateOf(PortionSize.MEDIUM) }
    val selections = remember(selectedTemplate.id) { mutableStateMapOf<String, List<IngredientOption>>() }

    val selectedOptions: List<IngredientOption> = selectedTemplate.steps.flatMap { step ->
        selections[step.id].orEmpty()
    }
    val previewIngredients = remember(selectedOptions, portionSize, catalog) {
        DishQuestionTemplates.buildIngredientsFromSelection(selectedOptions, portionSize, catalog)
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Text("Foto wird kostenlos auf dem Gerät ausgewertet…")
                    }
                }
            } else if (photoAnalysis != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Ich rate nicht blind – bitte kurz bestätigen:",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val hintText = photoAnalysis.aiHint
                                ?: if (photoAnalysis.detectedLabels.isNotEmpty())
                                    "Erkannte Hinweise: ${photoAnalysis.detectedLabels.take(4).joinToString(", ")}. Wähle unten das Gericht und die genauen Zutaten."
                                else
                                    "Wähle unten einfach die passende Gerichtsart und tippe die genauen Zutaten an."
                            Text(hintText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Schritt 0: Gerichtsart wählen
            item {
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
                    DishQuestionTemplates.allTemplates.forEach { tpl ->
                        FilterChip(
                            selected = selectedTemplate.id == tpl.id,
                            onClick = { selectedTemplate = tpl },
                            label = { Text(tpl.title) },
                            modifier = Modifier.heightIn(min = 48.dp)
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
                                val isSelected = chosen.any { it.catalogName == opt.catalogName }
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selections[step.id] = if (step.multiSelect) {
                                            if (isSelected) chosen.filterNot { it.catalogName == opt.catalogName }
                                            else chosen + opt
                                        } else {
                                            if (isSelected) emptyList() else listOf(opt)
                                        }
                                    },
                                    label = { Text(opt.label) },
                                    modifier = Modifier.heightIn(min = 48.dp)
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
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PortionSize.entries.forEach { size ->
                        FilterChip(
                            selected = portionSize == size,
                            onClick = { portionSize = size },
                            label = { Text(size.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            // Live-Vorschau
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Aktuelle Auswahl: ${previewIngredients.size} Zutaten, ${previewTotals.calories.roundToInt()} Kilokalorien, ${OptimalCheckEngine.formatVal(previewTotals.fiber)} Gramm Ballaststoffe."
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
                        onContinueToEditor(selectedTemplate.title, src, photoPath, previewIngredients)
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
