package com.nutricheck.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientStatus
import com.nutricheck.app.ui.DaySummary
import com.nutricheck.app.ui.theme.statusColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TodayScreen(
    selectedDate: LocalDate,
    summary: DaySummary,
    targets: DailyTargets,
    meals: List<MealWithIngredients>,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onSelectToday: () -> Unit,
    onAddWater: (Int) -> Unit,
    onAddMealForType: (MealType) -> Unit,
    onEditMeal: (Long) -> Unit,
    onDeleteMeal: (Long) -> Unit,
    onOpenAnalysis: () -> Unit
) {
    val dateFormatter = DateTimeFormatter.ofPattern("EEEE, d. MMM yyyy", Locale.GERMAN)
    val isToday = selectedDate == LocalDate.now()
    val dateLabel = if (isToday) "Heute – ${selectedDate.format(dateFormatter)}" else selectedDate.format(dateFormatter)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Datum-Navigation
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onPreviousDay,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Vorheriger Tag"
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {
                                heading()
                                contentDescription = "Ausgewählter Tag: $dateLabel"
                            }
                    ) {
                        Text(
                            text = if (isToday) "Heute" else selectedDate.format(DateTimeFormatter.ofPattern("EEEE", Locale.GERMAN)),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = selectedDate.format(DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMAN)),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    IconButton(
                        onClick = onNextDay,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Nächster Tag"
                        )
                    }
                }
                if (!isToday) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        OutlinedButton(onClick = onSelectToday) {
                            Text("Zurück zu Heute")
                        }
                    }
                }
            }
        }

        // Optimal-Check & Tages-Zusammenfassung
        item {
            val scoreColor = statusColor(summary.report.overallStatus)
            val statusWord = OptimalCheckEngine.statusLabel(summary.report.overallStatus)
            val kcalActual = summary.totals.calories.roundToInt()
            val kcalTarget = targets.nutrients.calories.roundToInt()
            val fiberActual = OptimalCheckEngine.formatVal(summary.totals.fiber)
            val fiberTarget = OptimalCheckEngine.formatVal(targets.nutrients.fiber)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = false) {
                        liveRegion = LiveRegionMode.Polite
                    },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                contentDescription = "Tages-Optimal-Check: ${summary.report.score} Prozent, Status $statusWord. $kcalActual von $kcalTarget Kilokalorien. Ballaststoffe $fiberActual von $fiberTarget Gramm."
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Tages-Optimal-Check",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$kcalActual / $kcalTarget kcal",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Surface(
                            color = scoreColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (summary.report.overallStatus == NutrientStatus.OPTIMAL)
                                        Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = scoreColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${summary.report.score} % · $statusWord",
                                    color = scoreColor,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    // Wichtige Balken: Ballaststoffe ganz prominent!
                    NutrientProgressRow(
                        label = "Ballaststoffe",
                        actual = summary.totals.fiber,
                        target = targets.nutrients.fiber,
                        unit = "g",
                        status = summary.report.evaluations.first { it.key == "fiber" }.status
                    )
                    NutrientProgressRow(
                        label = "Eiweiß",
                        actual = summary.totals.protein,
                        target = targets.nutrients.protein,
                        unit = "g",
                        status = summary.report.evaluations.first { it.key == "protein" }.status
                    )
                    NutrientProgressRow(
                        label = "Kohlenhydrate",
                        actual = summary.totals.carbs,
                        target = targets.nutrients.carbs,
                        unit = "g",
                        status = summary.report.evaluations.first { it.key == "carbs" }.status
                    )
                    NutrientProgressRow(
                        label = "Fett",
                        actual = summary.totals.fat,
                        target = targets.nutrients.fat,
                        unit = "g",
                        status = summary.report.evaluations.first { it.key == "fat" }.status
                    )

                    // Wichtigster Tipp direkt sichtbar
                    summary.report.tips.firstOrNull()?.let { tip ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(text = tip, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenAnalysis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Alle 16 Nährstoffe & Vitamine prüfen")
                    }
                }
            }
        }

        // Wasser-Tracker
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                contentDescription = "Wasser getrunken: ${summary.waterMl} von ${targets.waterMl} Milliliter."
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocalDrink, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Text("Wasser", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "${summary.waterMl} / ${targets.waterMl} ml",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (summary.waterMl.toFloat() / targets.waterMl.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onAddWater(-250) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = "250 Milliliter Wasser abziehen" }
                        ) {
                            Text("-250 ml")
                        }
                        FilledTonalButton(
                            onClick = { onAddWater(250) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = "250 Milliliter Wasser hinzufügen" }
                        ) {
                            Text("+250 ml")
                        }
                        Button(
                            onClick = { onAddWater(500) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = "500 Milliliter Wasser hinzufügen" }
                        ) {
                            Text("+500 ml")
                        }
                    }
                }
            }
        }

        // Mahlzeiten: Frühstück, Mittagessen, Abendbrot, Snacks
        item {
            Text(
                text = "Mahlzeiten",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
        }

        MealType.entries.forEach { mealType ->
            item(key = mealType.name) {
                val typeMeals = meals.filter { it.meal.mealTypeEnum() == mealType }
                val typeTotals = typeMeals.fold(com.nutricheck.app.model.NutrientProfile()) { acc, m -> acc + m.totalNutrients }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                        contentDescription = "${mealType.label}: ${typeTotals.calories.roundToInt()} Kilokalorien, ${OptimalCheckEngine.formatVal(typeTotals.fiber)} Gramm Ballaststoffe, ${typeMeals.size} Einträge."
                                    }
                            ) {
                                Text(
                                    text = mealType.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${typeTotals.calories.roundToInt()} kcal · ${OptimalCheckEngine.formatVal(typeTotals.fiber)} g Ballaststoffe",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = { onAddMealForType(mealType) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { contentDescription = "Eintrag zu ${mealType.label} hinzufügen" }
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Hinzufügen")
                            }
                        }

                        if (typeMeals.isEmpty()) {
                            Text(
                                text = "Noch nichts eingetragen.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            typeMeals.forEach { m ->
                                HorizontalDivider()
                                MealRowItem(
                                    meal = m,
                                    onEdit = { onEditMeal(m.meal.id) },
                                    onDelete = { onDeleteMeal(m.meal.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MealRowItem(
    meal: MealWithIngredients,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val t = meal.totalNutrients
    val ingredientSummary = meal.ingredients.joinToString(", ") { "${it.name} (${it.grams.roundToInt()} g)" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {
                    contentDescription = "${meal.meal.title}, ${t.calories.roundToInt()} Kilokalorien, ${OptimalCheckEngine.formatVal(t.fiber)} Gramm Ballaststoffe, ${OptimalCheckEngine.formatVal(t.protein)} Gramm Eiweiß. Zutaten: $ingredientSummary."
                }
        ) {
            Text(
                text = meal.meal.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${t.calories.roundToInt()} kcal · ${OptimalCheckEngine.formatVal(t.fiber)} g Ballaststoffe · ${OptimalCheckEngine.formatVal(t.protein)} g Eiweiß",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            if (ingredientSummary.isNotBlank()) {
                Text(
                    text = "Zutaten: $ingredientSummary",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            meal.meal.integrityNote?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Edit, contentDescription = "${meal.meal.title} bearbeiten")
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Delete, contentDescription = "${meal.meal.title} löschen")
        }
    }
}

@Composable
fun NutrientProgressRow(
    label: String,
    actual: Double,
    target: Double,
    unit: String,
    status: NutrientStatus
) {
    val color = statusColor(status)
    val ratio = if (target > 0.0) (actual / target).toFloat().coerceIn(0f, 1f) else 0f
    val statusText = OptimalCheckEngine.statusLabel(status)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "$label: ${OptimalCheckEngine.formatVal(actual)} von ${OptimalCheckEngine.formatVal(target)} $unit. Status: $statusText."
            }
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = "${OptimalCheckEngine.formatVal(actual)} / ${OptimalCheckEngine.formatVal(target)} $unit · $statusText",
                style = MaterialTheme.typography.bodySmall,
                color = color,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { ratio },
            color = color,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        )
    }
}
