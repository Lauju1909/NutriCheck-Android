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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.ui.unit.dp
import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.HonestyMetrics
import com.nutricheck.app.model.MealEvaluation
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientFoodSuggestion
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.model.NutrientStatus
import com.nutricheck.app.ui.DaySummary
import com.nutricheck.app.ui.theme.LocalHighContrast
import com.nutricheck.app.ui.theme.statusColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    selectedDate: LocalDate,
    summary: DaySummary,
    targets: DailyTargets,
    meals: List<MealWithIngredients>,
    latestMealsByType: Map<MealType, MealWithIngredients>,
    isSpeakingStatus: Boolean,
    simpleLanguage: Boolean,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onSelectToday: () -> Unit,
    onToggleSpeakDailyStatus: () -> Unit,
    onSpeakCoachText: (String) -> Unit,
    onRequestHonestEvaluation: ((String, String?) -> Unit) -> Unit,
    onRequestMealEvaluation: (MealType, (String, String?) -> Unit) -> Unit,
    onRequestCoachTip: ((String, String?) -> Unit) -> Unit,
    onOpenVoiceInput: () -> Unit,
    onAddWater: (Int) -> Unit,
    onAddMealForType: (MealType) -> Unit,
    onCopyLastMealForType: (MealWithIngredients, MealType) -> Unit,
    onOpenRecipes: () -> Unit,
    onEditMeal: (Long) -> Unit,
    onDeleteMeal: (Long) -> Unit,
    onOpenAnalysis: () -> Unit
) {
    val dateFormatter = DateTimeFormatter.ofPattern("EEEE, d. MMM yyyy", Locale.GERMAN)
    val isToday = selectedDate == LocalDate.now()
    val dateLabel = if (isToday) "Heute – ${selectedDate.format(dateFormatter)}" else selectedDate.format(dateFormatter)
    val highContrast = LocalHighContrast.current
    val cardBorder = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null

    var coachTip by remember(selectedDate) { mutableStateOf<String?>(null) }
    var coachModel by remember(selectedDate) { mutableStateOf<String?>(null) }
    var isLoadingCoach by remember(selectedDate) { mutableStateOf(false) }

    var evalText by remember(selectedDate) { mutableStateOf<String?>(null) }
    var evalModel by remember(selectedDate) { mutableStateOf<String?>(null) }
    var isLoadingEval by remember(selectedDate) { mutableStateOf(false) }

    var mealAiEvalMap by remember(selectedDate) { mutableStateOf<Map<MealType, Pair<String, String?>>>(emptyMap()) }
    var mealAiLoadingSet by remember(selectedDate) { mutableStateOf<Set<MealType>>(emptySet()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Datum-Navigation
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = cardBorder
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
                        OutlinedButton(
                            onClick = onSelectToday,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Zurück zu Heute")
                        }
                    }
                }
            }
        }

        // 1. OBEN: Mahlzeiten (Frühstück, Mittagessen, Abendbrot, Zwischendurch)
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
                val typeTotals = typeMeals.fold(NutrientProfile()) { acc, m -> acc + m.totalNutrients }
                val lastMealForType = latestMealsByType[mealType]

                Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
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

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { onAddMealForType(mealType) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { contentDescription = "Neuen Eintrag zu ${mealType.label} hinzufügen" }
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Hinzufügen")
                            }

                            if (lastMealForType != null) {
                                OutlinedButton(
                                    onClick = { onCopyLastMealForType(lastMealForType, mealType) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics {
                                            contentDescription = "Letzte Mahlzeit kopieren für ${mealType.label}: ${lastMealForType.meal.title}. Öffnet im Editor zum Anpassen."
                                        }
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Letztes: ${lastMealForType.meal.title.take(18)}")
                                }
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

                            val mealEval = OptimalCheckEngine.evaluateMeal(
                                mealType = mealType,
                                meals = typeMeals,
                                targets = targets,
                                simpleLanguage = simpleLanguage
                            )
                            val isMealAiLoading = mealType in mealAiLoadingSet
                            val mealAiResult = mealAiEvalMap[mealType]

                            HorizontalDivider()
                            MealSectionEvaluationBox(
                                evaluation = mealEval,
                                highContrast = highContrast,
                                cardBorder = cardBorder,
                                isLoadingAi = isMealAiLoading,
                                aiResult = mealAiResult,
                                onRequestAi = {
                                    mealAiLoadingSet = mealAiLoadingSet + mealType
                                    onRequestMealEvaluation(mealType) { text, model ->
                                        mealAiLoadingSet = mealAiLoadingSet - mealType
                                        mealAiEvalMap = mealAiEvalMap + (mealType to (text to model))
                                    }
                                },
                                onSpeak = onSpeakCoachText
                            )
                        }
                    }
                }
            }
        }

        // Schneller Einstieg: Spracheingabe & Eigene Rezepte
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenVoiceInput,
                    modifier = Modifier
                        .heightIn(min = 50.dp)
                        .semantics {
                            contentDescription = "Essen einfach sagen oder schreiben. Mit Spracheingabe und automatischen kurzen Rückfragen."
                        }
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sagen / Schreiben")
                }
                OutlinedButton(
                    onClick = onOpenRecipes,
                    modifier = Modifier
                        .heightIn(min = 50.dp)
                        .semantics {
                            contentDescription = "Eigene Rezepte und Lieblingsmahlzeiten öffnen."
                        }
                ) {
                    Icon(Icons.Default.Book, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Rezepte")
                }
            }
        }

        // 2. DARUNTER: Alle Anzeigen (Optimal-Check, Kalorien, Ballaststoffe, Makros, Wasser & Tipps)
        item {
            Text(
                text = "Alle Anzeigen & Optimal-Check",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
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
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = cardBorder
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                heading()
                                contentDescription = if (simpleLanguage) {
                                    "Tages-Check: ${summary.report.score} Prozent, $statusWord. $kcalActual von $kcalTarget Kalorien. $fiberActual von $fiberTarget Gramm Ballaststoffe."
                                } else {
                                    "Tages-Optimal-Check: ${summary.report.score} Prozent, Status $statusWord. $kcalActual von $kcalTarget Kilokalorien. Ballaststoffe $fiberActual von $fiberTarget Gramm."
                                }
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            color = scoreColor.copy(alpha = if (highContrast) 0.22f else 0.14f),
                            shape = RoundedCornerShape(16.dp),
                            border = if (highContrast) BorderStroke(1.dp, scoreColor) else null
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
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (highContrast) 1f else 0.6f),
                            shape = RoundedCornerShape(12.dp),
                            border = cardBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "Wichtigster Tipp: $tip"
                                }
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

                    Button(
                        onClick = onToggleSpeakDailyStatus,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .semantics {
                                stateDescription = if (isSpeakingStatus) "Vorlesen aktiv" else "Bereit zum Vorlesen"
                                contentDescription = if (isSpeakingStatus) {
                                    "Vorlesen des Tagesstatus stoppen"
                                } else {
                                    "Tagesstatus vorlesen. Liest Kalorien, Ballaststoffe, Wasser, Optimal-Score und die zwei wichtigsten Tipps auf Deutsch vor."
                                }
                            }
                    ) {
                        Icon(
                            imageVector = if (isSpeakingStatus) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (isSpeakingStatus) "Vorlesen stoppen" else "Tagesstatus vorlesen")
                    }

                    OutlinedButton(
                        onClick = onOpenAnalysis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Alle 17 Nährstoffe, Vitamine & Trends prüfen")
                    }

                    // Ehrliche, faktenbasierte KI-Tagesauswertung (prüft vorher echte bessere Alternativen!)
                    Button(
                        onClick = {
                            isLoadingEval = true
                            onRequestHonestEvaluation { text, model ->
                                isLoadingEval = false
                                evalText = text
                                evalModel = model
                            }
                        },
                        enabled = !isLoadingEval,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Text(
                            if (isLoadingEval) "KI prüft deine echten Zutaten…"
                            else "Ehrliche KI-Auswertung & Verbesserungen"
                        )
                    }

                    evalText?.let { evaluation ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (highContrast) 1f else 0.7f),
                            shape = RoundedCornerShape(12.dp),
                            border = cardBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {
                                    liveRegion = LiveRegionMode.Polite
                                    contentDescription = "Ehrliche KI-Tagesauswertung: $evaluation"
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = evalModel?.let { "Ehrliche KI-Auswertung ($it)" } ?: "Fakten-Auswertung (offline)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(text = evaluation, style = MaterialTheme.typography.bodyMedium)
                                OutlinedButton(
                                    onClick = { onSpeakCoachText(evaluation) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Auswertung vorlesen")
                                }
                            }
                        }
                    }

                    // Persönlicher KI-Coach auf Knopfdruck (+ vorlesbar!)
                    FilledTonalButton(
                        onClick = {
                            isLoadingCoach = true
                            onRequestCoachTip { text, model ->
                                isLoadingCoach = false
                                coachTip = text
                                coachModel = model
                            }
                        },
                        enabled = !isLoadingCoach,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                    ) {
                        Text(if (isLoadingCoach) "KI-Coach überlegt…" else "KI-Essensidee für heute holen")
                    }

                    coachTip?.let { tipText ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (highContrast) 1f else 0.7f),
                            shape = RoundedCornerShape(12.dp),
                            border = cardBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {
                                    liveRegion = LiveRegionMode.Polite
                                    contentDescription = "Persönlicher KI-Coach: $tipText"
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = coachModel?.let { "KI-Coach ($it)" } ?: "Coach-Idee (offline)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(text = tipText, style = MaterialTheme.typography.bodyMedium)
                                OutlinedButton(
                                    onClick = { onSpeakCoachText(tipText) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Idee vorlesen")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Wasser-Tracker
        item {
            Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                heading()
                                contentDescription = "Wasser getrunken: ${summary.waterMl} von ${targets.waterMl} Milliliter."
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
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
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onAddWater(-250) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = "250 Milliliter Wasser abziehen" }
                        ) {
                            Text("-250 ml")
                        }
                        FilledTonalButton(
                            onClick = { onAddWater(250) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = "250 Milliliter Wasser hinzufügen" }
                        ) {
                            Text("+250 ml")
                        }
                        Button(
                            onClick = { onAddWater(500) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = "500 Milliliter Wasser hinzufügen" }
                        ) {
                            Text("+500 ml")
                        }
                    }
                }
            }
        }

        // Automatische konkrete Lebensmittel-Vorschläge für heute fehlende Nährstoffe
        if (summary.report.foodSuggestions.isNotEmpty()) {
            item {
                SmartFoodSuggestionsCard(
                    title = "Smarte Lebensmittel-Ideen für heute",
                    suggestions = summary.report.foodSuggestions.take(2),
                    cardBorder = cardBorder
                )
            }
        }

        // Transparente „Ehrlichkeit & Genauigkeit“-Anzeige
        item {
            HonestyMetricsCard(
                honesty = summary.honesty,
                simpleLanguage = simpleLanguage,
                cardBorder = cardBorder
            )
        }
    }
}

@Composable
fun HonestyMetricsCard(
    honesty: HonestyMetrics,
    simpleLanguage: Boolean,
    cardBorder: BorderStroke? = null
) {
    val badgeColor = when {
        honesty.totalMeals == 0 || honesty.exactPercent >= 80 -> statusColor(NutrientStatus.OPTIMAL)
        honesty.exactPercent >= 50 -> statusColor(NutrientStatus.SLIGHTLY_LOW)
        else -> statusColor(NutrientStatus.CRITICAL_LOW)
    }
    val text = if (simpleLanguage) honesty.shortSummaryText else honesty.summaryText

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "Ehrlichkeit und Genauigkeit: ${honesty.exactPercent} Prozent geprüft. $text"
            },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = null,
                tint = badgeColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Ehrlichkeit & Genauigkeit (${honesty.exactPercent} %)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SmartFoodSuggestionsCard(
    title: String,
    suggestions: List<NutrientFoodSuggestion>,
    cardBorder: BorderStroke? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            suggestions.forEach { sug ->
                val recLine = sug.recommendations.joinToString(" oder ") { r ->
                    "${r.recommendedGrams} g ${r.foodName} (+${OptimalCheckEngine.formatVal(r.nutrientGain)} ${r.unit})"
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Fehlender Nährstoff ${sug.nutrientLabel}, es fehlen ${OptimalCheckEngine.formatVal(sug.missingAmount)} ${sug.unit}. Vorschläge aus der lokalen Datenbank: $recLine."
                        },
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${sug.nutrientLabel} (fehlen ${OptimalCheckEngine.formatVal(sug.missingAmount)} ${sug.unit}):",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "z. B. $recLine",
                        style = MaterialTheme.typography.bodySmall
                    )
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
                    contentDescription = "${meal.meal.title}, Quelle ${meal.meal.sourceEnum().label}, ${t.calories.roundToInt()} Kilokalorien, ${OptimalCheckEngine.formatVal(t.fiber)} Gramm Ballaststoffe, ${OptimalCheckEngine.formatVal(t.protein)} Gramm Eiweiß. Zutaten: $ingredientSummary."
                }
        ) {
            Text(
                text = "${meal.meal.title} (${meal.meal.sourceEnum().label})",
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

@OptIn(ExperimentalLayoutApi::class)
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
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealSectionEvaluationBox(
    evaluation: MealEvaluation,
    highContrast: Boolean,
    cardBorder: BorderStroke?,
    isLoadingAi: Boolean,
    aiResult: Pair<String, String?>?,
    onRequestAi: () -> Unit,
    onSpeak: (String) -> Unit
) {
    val badgeColor = statusColor(evaluation.status)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (highContrast) 1f else 0.55f),
            shape = RoundedCornerShape(12.dp),
            border = cardBorder,
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    contentDescription = "Auswertung ${evaluation.spokenSummary}"
                }
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Auswertung ${evaluation.mealType.label}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = badgeColor.copy(alpha = if (highContrast) 0.22f else 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = if (highContrast) BorderStroke(1.dp, badgeColor) else null
                    ) {
                        Text(
                            text = evaluation.statusLabel,
                            color = badgeColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (evaluation.positives.isNotEmpty()) {
                    Text(
                        text = "Gut: ${evaluation.positives.joinToString(" · ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor(NutrientStatus.OPTIMAL),
                        fontWeight = FontWeight.Medium
                    )
                }
                if (evaluation.missingOrLow.isNotEmpty()) {
                    Text(
                        text = "Zu wenig / fehlt: ${evaluation.missingOrLow.joinToString(" · ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (evaluation.tooHigh.isNotEmpty()) {
                    Text(
                        text = "Zu hoch: ${evaluation.tooHigh.joinToString(" · ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor(NutrientStatus.CRITICAL_HIGH),
                        fontWeight = FontWeight.Medium
                    )
                }
                Text(
                    text = evaluation.tip,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OutlinedButton(
            onClick = onRequestAi,
            enabled = !isLoadingAi,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics {
                    contentDescription = if (isLoadingAi) {
                        "KI-Auswertung für ${evaluation.mealType.label} wird geladen."
                    } else {
                        "KI-Auswertung für ${evaluation.mealType.label} starten. Bewertet genau diese Mahlzeit und gibt ein bis zwei konkrete Tipps."
                    }
                }
        ) {
            Text(
                if (isLoadingAi) "KI prüft ${evaluation.mealType.label}…"
                else "KI-Auswertung für ${evaluation.mealType.label}"
            )
        }

        aiResult?.let { (aiText, aiModel) ->
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (highContrast) 1f else 0.7f),
                shape = RoundedCornerShape(12.dp),
                border = cardBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = "KI-Auswertung für ${evaluation.mealType.label}: $aiText"
                    }
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = aiModel?.let { "KI-Auswertung ${evaluation.mealType.label} ($it)" }
                            ?: "Auswertung ${evaluation.mealType.label} (offline)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(text = aiText, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(
                        onClick = { onSpeak(aiText) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Vorlesen")
                    }
                }
            }
        }
    }
}
