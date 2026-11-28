package com.nutricheck.app.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.domain.CookingAccuracyHelper
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.domain.PlausibilityChecker
import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.ui.MealDraftState
import com.nutricheck.app.ui.theme.LocalHighContrast
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MealEditorScreen(
    draft: MealDraftState,
    catalog: List<FoodCatalogEntity>,
    onlineResults: List<FoodCatalogEntity>,
    isSearchingOnline: Boolean,
    onBack: () -> Unit,
    onTitleChange: (String) -> Unit,
    onMealTypeChange: (MealType) -> Unit,
    onAddCatalogItem: (FoodCatalogEntity) -> Unit,
    onAddCustomIngredient: (String, Double, NutrientProfile) -> Unit,
    onUpdateGrams: (String, Double) -> Unit,
    onRemoveIngredient: (String) -> Unit,
    onSearchOnline: (String) -> Unit,
    onSaveAsRecipe: (String, Int) -> Unit,
    onSave: () -> Unit
) {
    val highContrast = LocalHighContrast.current
    val cardBorder = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null

    var searchQuery by remember { mutableStateOf("") }
    var showCustomDialog by remember { mutableStateOf(false) }
    var showSaveRecipeDialog by remember { mutableStateOf(false) }

    val filteredLocal = remember(searchQuery, catalog) {
        if (searchQuery.isBlank()) catalog.take(18)
        else catalog.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
        }.take(30)
    }

    val allWarnings = buildList {
        draft.integrityWarning?.let { add(it) }
        draft.duplicateMealWarning?.let { add(it) }
        addAll(draft.portionWarnings)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (draft.existingMealId == 0L) "Mahlzeit speichern" else "Mahlzeit bearbeiten")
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
            if (draft.photoPath != null) {
                item {
                    AsyncImage(
                        model = draft.photoPath,
                        contentDescription = "Foto deiner Mahlzeit",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                    )
                }
            }

            // Name & Mahlzeit-Kategorie
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = onTitleChange,
                        label = { Text("Name der Mahlzeit (z. B. Nudelsuppe)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (allWarnings.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            border = cardBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {
                                    liveRegion = LiveRegionMode.Polite
                                    contentDescription = "Plausibilitäts-Hinweis: ${allWarnings.joinToString(" ")}"
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                allWarnings.forEach { warn ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(warn, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "Tageszeit wählen",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MealType.entries.forEach { type ->
                            val isSelected = draft.mealType == type
                            FilterChip(
                                selected = isSelected,
                                onClick = { onMealTypeChange(type) },
                                label = { Text(type.label) },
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

            // Live-Nährwert-Summe (immer strikt aus den Zutaten!)
            item {
                val t = draft.totalNutrients
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    border = cardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = "Gesamte Nährwerte aus deinen Zutaten: ${t.calories.roundToInt()} Kilokalorien, ${OptimalCheckEngine.formatVal(t.fiber)} Gramm Ballaststoffe, ${OptimalCheckEngine.formatVal(t.protein)} Gramm Eiweiß, ${OptimalCheckEngine.formatVal(t.carbs)} Gramm Kohlenhydrate, ${OptimalCheckEngine.formatVal(t.fat)} Gramm Fett, ${OptimalCheckEngine.formatVal(t.folate)} Mikrogramm Folat."
                        }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Exakt aus deinen Zutaten berechnet",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${t.calories.roundToInt()} kcal · ${OptimalCheckEngine.formatVal(t.fiber)} g Ballaststoffe",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Eiweiß ${OptimalCheckEngine.formatVal(t.protein)} g · KH ${OptimalCheckEngine.formatVal(t.carbs)} g · Fett ${OptimalCheckEngine.formatVal(t.fat)} g · Zucker ${OptimalCheckEngine.formatVal(t.sugar)} g · Salz ${OptimalCheckEngine.formatVal(t.salt)} g · Folat ${OptimalCheckEngine.formatVal(t.folate)} µg",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Zutatenliste
            item {
                Text(
                    text = "Deine Zutaten (${draft.ingredients.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() }
                )
            }

            if (draft.ingredients.isEmpty()) {
                item {
                    Text(
                        text = "Noch keine Zutaten ausgewählt. Wähle unten Zutaten aus der Offline-Datenbank (${catalog.size} Einträge) oder lege eine eigene Zutat an.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(draft.ingredients, key = { it.localId }) { ing ->
                    DraftIngredientCard(
                        ingredient = ing,
                        cardBorder = cardBorder,
                        onUpdateGrams = { g -> onUpdateGrams(ing.localId, g) },
                        onRemove = { onRemoveIngredient(ing.localId) }
                    )
                }
            }

            // Speichern & Als Rezept speichern
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onSave,
                        enabled = draft.ingredients.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Mahlzeit speichern")
                    }
                    OutlinedButton(
                        onClick = { showSaveRecipeDialog = true },
                        enabled = draft.ingredients.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .semantics {
                                contentDescription = "Aktuelle Zutaten als eigenes Rezept mit Portionen speichern"
                            }
                    ) {
                        Icon(Icons.Default.Book, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Als eigenes Rezept speichern (z. B. 4 Portionen)")
                    }
                }
            }

            // Zutat hinzufügen (Suche lokal + Open Food Facts + eigene Zutat)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Weitere Zutat hinzufügen",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Zutat suchen (z. B. Vollkornnudeln, Karotten, Linsen)") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSearchOnline(searchQuery) },
                            enabled = searchQuery.trim().length >= 2 && !isSearchingOnline,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            if (isSearchingOnline) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Online suchen (gratis)")
                            }
                        }
                        OutlinedButton(
                            onClick = { showCustomDialog = true },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Eigene Zutat anlegen")
                        }
                    }
                }
            }

            if (onlineResults.isNotEmpty()) {
                item {
                    Text(
                        text = "Open Food Facts Treffer (kostenlos)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                }
                items(onlineResults, key = { "online_${it.name}_${it.barcode}" }) { item ->
                    CatalogPickRow(item = item, cardBorder = cardBorder, onAdd = { onAddCatalogItem(item) })
                }
            }

            items(filteredLocal, key = { "local_${it.id}_${it.name}" }) { item ->
                CatalogPickRow(item = item, cardBorder = cardBorder, onAdd = { onAddCatalogItem(item) })
            }
        }
    }

    if (showCustomDialog) {
        CustomIngredientDialog(
            onDismiss = { showCustomDialog = false },
            onConfirm = { name, grams, profile ->
                onAddCustomIngredient(name, grams, profile)
                showCustomDialog = false
            }
        )
    }

    if (showSaveRecipeDialog) {
        SaveAsRecipeDialog(
            defaultName = draft.title.ifBlank { draft.ingredients.firstOrNull()?.name ?: "Mein Rezept" },
            onDismiss = { showSaveRecipeDialog = false },
            onConfirm = { name, servings ->
                onSaveAsRecipe(name, servings)
                showSaveRecipeDialog = false
            }
        )
    }
}

@Composable
private fun SaveAsRecipeDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Int) -> Unit
) {
    var name by remember { mutableStateOf(defaultName) }
    var servingsText by remember { mutableStateOf("4") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Als eigenes Rezept speichern") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Gib den Namen und die Anzahl der Portionen für die eingetragenen Gesamtzutaten an (z. B. 4 Portionen für einen ganzen Topf Suppe).",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Rezeptname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = servingsText,
                    onValueChange = { servingsText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Anzahl Portionen (z. B. 1, 2, 4)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val servings = servingsText.toIntOrNull()?.coerceIn(1, 50) ?: 1
                    onConfirm(name.trim().ifBlank { defaultName }, servings)
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Rezept speichern")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Abbrechen")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraftIngredientCard(
    ingredient: DraftIngredient,
    cardBorder: BorderStroke?,
    onUpdateGrams: (Double) -> Unit,
    onRemove: () -> Unit
) {
    val t = ingredient.totalNutrients
    val isRawConvertible = remember(ingredient.name) { CookingAccuracyHelper.isCookedDryStaple(ingredient.name) }
    var isRawInputMode by remember(ingredient.localId) { mutableStateOf(false) }
    var gramsText by remember(ingredient.grams, isRawInputMode) {
        val displayVal = if (isRawInputMode) CookingAccuracyHelper.cookedToRawGrams(ingredient.grams) else ingredient.grams
        mutableStateOf(displayVal.roundToInt().toString())
    }
    val measures = remember(ingredient.name) { CookingAccuracyHelper.householdMeasuresFor(ingredient.name) }

    Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "${ingredient.name}, ${ingredient.grams.roundToInt()} Gramm gekocht, ${t.calories.roundToInt()} Kilokalorien, ${OptimalCheckEngine.formatVal(t.fiber)} Gramm Ballaststoffe, ${OptimalCheckEngine.formatVal(t.protein)} Gramm Eiweiß, ${OptimalCheckEngine.formatVal(t.fat)} Gramm Fett, ${OptimalCheckEngine.formatVal(t.salt)} Gramm Salz."
                        }
                ) {
                    Text(ingredient.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${ingredient.grams.roundToInt()} g · ${t.calories.roundToInt()} kcal · ${OptimalCheckEngine.formatVal(t.fiber)} g Ballastst. · ${OptimalCheckEngine.formatVal(t.protein)} g Eiw. · ${OptimalCheckEngine.formatVal(t.fat)} g Fett · ${OptimalCheckEngine.formatVal(t.salt)} g Salz",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "${ingredient.name} entfernen")
                }
            }

            // Direktes Gramm-Feld (Küchenwaage) + optional Roh/Trocken vs. Gekocht
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = gramsText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() }
                        gramsText = cleaned
                        val parsed = cleaned.toDoubleOrNull()
                        if (parsed != null && parsed >= 1.0) {
                            val finalCooked = if (isRawInputMode) CookingAccuracyHelper.rawToCookedGrams(parsed) else parsed
                            onUpdateGrams(finalCooked)
                        }
                    },
                    label = {
                        Text(if (isRawInputMode) "Roh/Trocken (g)" else "Exakte Menge (g)")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                if (isRawConvertible) {
                    FilterChip(
                        selected = isRawInputMode,
                        onClick = { isRawInputMode = !isRawInputMode },
                        label = { Text(if (isRawInputMode) "Roh gewogen (×2,5)" else "Gekocht gewogen") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            // Einfache Haushaltsmaße (1 TL, 1 EL, 1 Scheibe, 1 Handvoll, 1 Portion)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                measures.forEach { m ->
                    OutlinedButton(
                        onClick = {
                            isRawInputMode = false
                            onUpdateGrams(m.grams)
                        },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(m.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Feine +/- Anpassung
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { onUpdateGrams((ingredient.grams - 25.0).coerceAtLeast(5.0)) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "25 Gramm weniger für ${ingredient.name}" }
                ) {
                    Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("25 g")
                }
                OutlinedButton(
                    onClick = { onUpdateGrams((ingredient.grams - 10.0).coerceAtLeast(5.0)) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "10 Gramm weniger für ${ingredient.name}" }
                ) {
                    Text("-10 g")
                }
                OutlinedButton(
                    onClick = { onUpdateGrams(ingredient.grams + 10.0) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "10 Gramm mehr für ${ingredient.name}" }
                ) {
                    Text("+10 g")
                }
                OutlinedButton(
                    onClick = { onUpdateGrams(ingredient.grams + 25.0) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "25 Gramm mehr für ${ingredient.name}" }
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("25 g")
                }
            }
        }
    }
}

@Composable
private fun CatalogPickRow(item: FoodCatalogEntity, cardBorder: BorderStroke?, onAdd: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        border = cardBorder
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${item.name}, Kategorie ${item.category}, pro 100 Gramm: ${item.calPer100g.roundToInt()} Kilokalorien, ${OptimalCheckEngine.formatVal(item.fiberPer100g)} Gramm Ballaststoffe, ${OptimalCheckEngine.formatVal(item.proteinPer100g)} Gramm Eiweiß."
                    }
            ) {
                Text(item.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                    "je 100 g: ${item.calPer100g.roundToInt()} kcal · ${OptimalCheckEngine.formatVal(item.fiberPer100g)} g Ballastst. · ${OptimalCheckEngine.formatVal(item.proteinPer100g)} g Eiweiß",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onAdd, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Add, contentDescription = "${item.name} hinzufügen")
            }
        }
    }
}

@Composable
private fun CustomIngredientDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Double, NutrientProfile) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var gramsText by remember { mutableStateOf("100") }
    var kcalText by remember { mutableStateOf("") }
    var proteinText by remember { mutableStateOf("0") }
    var carbsText by remember { mutableStateOf("0") }
    var fatText by remember { mutableStateOf("0") }
    var fiberText by remember { mutableStateOf("0") }
    var sugarText by remember { mutableStateOf("0") }
    var saltText by remember { mutableStateOf("0") }
    var errorList by remember { mutableStateOf<List<String>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eigene Zutat (pro 100 g)") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(
                        value = gramsText, onValueChange = { gramsText = it },
                        label = { Text("Gegessene Menge (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = kcalText, onValueChange = { kcalText = it },
                        label = { Text("Kalorien pro 100 g (kcal)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = proteinText, onValueChange = { proteinText = it },
                            label = { Text("Eiweiß (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f), singleLine = true
                        )
                        OutlinedTextField(
                            value = carbsText, onValueChange = { carbsText = it },
                            label = { Text("KH (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f), singleLine = true
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = fatText, onValueChange = { fatText = it },
                            label = { Text("Fett (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f), singleLine = true
                        )
                        OutlinedTextField(
                            value = fiberText, onValueChange = { fiberText = it },
                            label = { Text("Ballastst. (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f), singleLine = true
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sugarText, onValueChange = { sugarText = it },
                            label = { Text("Zucker (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f), singleLine = true
                        )
                        OutlinedTextField(
                            value = saltText, onValueChange = { saltText = it },
                            label = { Text("Salz (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f), singleLine = true
                        )
                    }
                }
                if (errorList.isNotEmpty()) {
                    item {
                        Column(modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                            errorList.forEach { err ->
                                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        errorList = listOf("Bitte einen Namen eingeben.")
                        return@Button
                    }
                    val grams = gramsText.replace(",", ".").toDoubleOrNull() ?: 100.0
                    val profile = NutrientProfile(
                        calories = kcalText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                        protein = proteinText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                        carbs = carbsText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                        fat = fatText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                        fiber = fiberText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                        sugar = sugarText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                        salt = saltText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    )
                    val check = PlausibilityChecker.validateCustomFoodPer100g(profile)
                    if (!check.isValid) {
                        errorList = check.blockingErrors
                    } else {
                        onConfirm(name, grams, profile)
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Prüfen & Hinzufügen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Abbrechen") }
        }
    )
}
