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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nutricheck.app.data.local.RecipeWithIngredients
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.model.MealType
import com.nutricheck.app.ui.theme.LocalHighContrast
import kotlin.math.roundToInt

/**
 * „Eigene Rezepte & Lieblingsmahlzeiten“:
 * Nutzer können eigene Rezepte aus Einzelzutaten (z. B. „Meine Gemüsenudelsuppe – 4 Portionen“)
 * mit einem Tipp als halbe, ganze, anderthalbfache oder doppelte Portion eintragen oder
 * direkt im Editor weiter anpassen.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipesScreen(
    recipes: List<RecipeWithIngredients>,
    targetMealType: MealType,
    onBack: () -> Unit,
    onCreateNewRecipeViaEditor: () -> Unit,
    onQuickLogRecipe: (RecipeWithIngredients, Double) -> Unit,
    onOpenRecipeInEditor: (RecipeWithIngredients, Double) -> Unit,
    onDeleteRecipe: (Long) -> Unit
) {
    val highContrast = LocalHighContrast.current
    val cardBorder = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Eigene Rezepte & Favoriten") },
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
            item {
                Text(
                    text = "Speichere eigene Gerichte mit exakten Zutaten (z. B. für 4 Portionen) und trage sie später mit einem Tipp für ${targetMealType.label} ein.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onCreateNewRecipeViaEditor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .semantics {
                            contentDescription = "Neues Rezept aus Einzelzutaten im Editor erstellen"
                        }
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Neues Rezept aus Zutaten anlegen")
                }
            }

            if (recipes.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = cardBorder
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Noch keine eigenen Rezepte gespeichert",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                text = "Tipp: Du kannst jede Mahlzeit direkt im Mahlzeiten-Editor über den Button „Als Rezept speichern“ für spätere 1-Tipp-Portionen ablegen.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            } else {
                items(recipes, key = { it.recipe.id }) { recipe ->
                    val perServing = recipe.perServingNutrients
                    val ingList = recipe.ingredients.joinToString(", ") { "${it.name} (${it.grams.roundToInt()} g)" }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = cardBorder
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .semantics(mergeDescendants = true) {
                                            heading()
                                            contentDescription = "Rezept ${recipe.recipe.name}, ausgelegt für ${recipe.recipe.servings} Portionen. Pro Portion: ${perServing.calories.roundToInt()} Kilokalorien, ${OptimalCheckEngine.formatVal(perServing.fiber)} Gramm Ballaststoffe, ${OptimalCheckEngine.formatVal(perServing.protein)} Gramm Eiweiß. Gesamtzutaten: $ingList."
                                        }
                                ) {
                                    Text(
                                        text = "${recipe.recipe.name} (${recipe.recipe.servings} Port.)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Pro Portion: ${perServing.calories.roundToInt()} kcal · ${OptimalCheckEngine.formatVal(perServing.fiber)} g Ballastst. · ${OptimalCheckEngine.formatVal(perServing.protein)} g Eiweiß",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Zutaten gesamt: $ingList",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteRecipe(recipe.recipe.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Rezept ${recipe.recipe.name} löschen")
                                }
                            }

                            HorizontalDivider()

                            Text(
                                text = "Direkt für ${targetMealType.label} eintragen:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onQuickLogRecipe(recipe, 0.5) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics { contentDescription = "Halbe Portion von ${recipe.recipe.name} sofort eintragen" }
                                ) {
                                    Text("½ Port.")
                                }
                                Button(
                                    onClick = { onQuickLogRecipe(recipe, 1.0) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics { contentDescription = "Eine Portion von ${recipe.recipe.name} sofort eintragen" }
                                ) {
                                    Text("1 Portion")
                                }
                                OutlinedButton(
                                    onClick = { onQuickLogRecipe(recipe, 1.5) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics { contentDescription = "Eineinhalb Portionen von ${recipe.recipe.name} sofort eintragen" }
                                ) {
                                    Text("1½ Port.")
                                }
                                OutlinedButton(
                                    onClick = { onQuickLogRecipe(recipe, 2.0) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics { contentDescription = "Zwei Portionen von ${recipe.recipe.name} sofort eintragen" }
                                ) {
                                    Text("2 Port.")
                                }
                            }

                            FilledTonalButton(
                                onClick = { onOpenRecipeInEditor(recipe, 1.0) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .semantics {
                                        contentDescription = "1 Portion von ${recipe.recipe.name} im Editor öffnen und vor dem Speichern anpassen"
                                    }
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("1 Portion im Editor anpassen")
                            }
                        }
                    }
                }
            }
        }
    }
}
