package com.nutricheck.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.domain.ChartNutrient
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.domain.PeriodTrendItem
import com.nutricheck.app.domain.RecurringPattern
import com.nutricheck.app.domain.TrendAnalyticsEngine
import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.NutrientEvaluation
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.model.NutrientStatus
import com.nutricheck.app.model.OptimalReport
import com.nutricheck.app.ui.DaySummary
import com.nutricheck.app.ui.PeriodBundle
import com.nutricheck.app.ui.theme.LocalHighContrast
import com.nutricheck.app.ui.theme.statusColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private enum class AnalysisRange(val label: String) {
    DAY("Tag"),
    WEEK("Woche"),
    MONTH("Monat")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalysisScreen(
    todaySummary: DaySummary,
    weekBundle: PeriodBundle,
    monthBundle: PeriodBundle,
    targets: DailyTargets,
    catalog: List<FoodCatalogEntity>,
    simpleLanguage: Boolean,
    onSelectDateFromCalendar: (LocalDate) -> Unit
) {
    var range by remember { mutableStateOf(AnalysisRange.DAY) }
    var selectedNutrient by remember { mutableStateOf(ChartNutrient.FIBER) }

    val highContrast = LocalHighContrast.current
    val cardBorder = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null

    val activeReport: OptimalReport = remember(range, todaySummary, weekBundle, monthBundle, targets, catalog, simpleLanguage) {
        when (range) {
            AnalysisRange.DAY -> todaySummary.report
            AnalysisRange.WEEK -> averageReport(weekBundle.currentDays, targets, catalog, simpleLanguage)
            AnalysisRange.MONTH -> averageReport(monthBundle.currentDays, targets, catalog, simpleLanguage)
        }
    }

    val activeHonesty = when (range) {
        AnalysisRange.DAY -> todaySummary.honesty
        AnalysisRange.WEEK -> weekBundle.honesty
        AnalysisRange.MONTH -> monthBundle.honesty
    }

    val activeTrends: List<PeriodTrendItem> = remember(range, weekBundle, monthBundle) {
        when (range) {
            AnalysisRange.DAY -> emptyList()
            AnalysisRange.WEEK -> TrendAnalyticsEngine.comparePeriods(
                currentDays = weekBundle.currentDays.map { it.toMetricPoint() },
                previousDays = weekBundle.previousDays.map { it.toMetricPoint() },
                comparisonLabel = "letzte Woche"
            )
            AnalysisRange.MONTH -> TrendAnalyticsEngine.comparePeriods(
                currentDays = monthBundle.currentDays.map { it.toMetricPoint() },
                previousDays = monthBundle.previousDays.map { it.toMetricPoint() },
                comparisonLabel = "letzten Monat"
            )
        }
    }

    val activePatterns: List<RecurringPattern> = remember(range, weekBundle, monthBundle, targets) {
        when (range) {
            AnalysisRange.DAY -> emptyList()
            AnalysisRange.WEEK -> TrendAnalyticsEngine.detectPatterns(
                days = weekBundle.currentDays.map { it.toMetricPoint() },
                targets = targets,
                periodLabel = "den letzten 7 Tagen"
            )
            AnalysisRange.MONTH -> TrendAnalyticsEngine.detectPatterns(
                days = monthBundle.currentDays.map { it.toMetricPoint() },
                targets = targets,
                periodLabel = "diesem Monat"
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Analyse & Optimal-Coach",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnalysisRange.entries.forEach { r ->
                    val isSelected = range == r
                    FilterChip(
                        selected = isSelected,
                        onClick = { range = r },
                        label = { Text(r.label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics {
                                stateDescription = if (isSelected) "Ausgewählt" else "Nicht ausgewählt"
                                contentDescription = "Zeitraum ${r.label}"
                            }
                    )
                }
            }
        }

        // Gesamt-Score-Karte
        item {
            val scoreColor = statusColor(activeReport.overallStatus)
            val label = when (range) {
                AnalysisRange.DAY -> "Tages-Bewertung"
                AnalysisRange.WEEK -> "Wochen-Durchschnitt (erfasste Tage)"
                AnalysisRange.MONTH -> "Monats-Durchschnitt (erfasste Tage)"
            }
            val statusWord = OptimalCheckEngine.statusLabel(activeReport.overallStatus)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = "$label: Optimal-Score ${activeReport.score} Prozent, Status $statusWord."
                    },
                border = cardBorder
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${activeReport.score} % · $statusWord",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = scoreColor
                    )
                    activeReport.tips.forEach { tip ->
                        Text("• $tip", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Ehrlichkeit & Genauigkeit
        item {
            HonestyMetricsCard(
                honesty = activeHonesty,
                simpleLanguage = simpleLanguage,
                cardBorder = cardBorder
            )
        }

        // Konkrete Lebensmittel-Vorschläge aus der lokalen Datenbank
        if (activeReport.foodSuggestions.isNotEmpty()) {
            item {
                SmartFoodSuggestionsCard(
                    title = if (range == AnalysisRange.DAY)
                        "Konkrete Lebensmittel-Tipps für heute"
                    else
                        "Lebensmittel-Tipps für deinen ${if (range == AnalysisRange.WEEK) "Wochen" else "Monats"}-Schnitt",
                    suggestions = activeReport.foodSuggestions,
                    cardBorder = cardBorder
                )
            }
        }

        // Nährstoff-Filter für Wochen- & Monatsverlauf
        if (range == AnalysisRange.WEEK || range == AnalysisRange.MONTH) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Nährstoff im Verlauf filtern",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ChartNutrient.entries.forEach { nut ->
                            val isSelected = selectedNutrient == nut
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedNutrient = nut },
                                label = { Text(nut.label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics {
                                        stateDescription = if (isSelected) "Ausgewählt" else "Nicht ausgewählt"
                                        contentDescription = "Verlauf nach ${nut.label} filtern"
                                    }
                            )
                        }
                    }
                }
            }
        }

        // Trend-Vergleich zur Vorwoche / zum Vormonat
        if (activeTrends.isNotEmpty()) {
            item {
                PeriodTrendsCard(
                    title = if (range == AnalysisRange.WEEK) "Vergleich zur Vorwoche" else "Vergleich zum Vormonat",
                    trends = activeTrends,
                    highlighted = selectedNutrient,
                    cardBorder = cardBorder
                )
            }
        }

        // Wiederkehrende Muster
        if (activePatterns.isNotEmpty()) {
            item {
                RecurringPatternsCard(
                    patterns = activePatterns,
                    cardBorder = cardBorder
                )
            }
        }

        // Wochen-Balkendiagramm (gefiltert nach gewähltem Nährstoff!) + barrierefreie Tagesliste
        if (range == AnalysisRange.WEEK && weekBundle.currentDays.isNotEmpty()) {
            item {
                WeekNutrientChart(
                    days = weekBundle.currentDays,
                    nutrient = selectedNutrient,
                    targets = targets,
                    cardBorder = cardBorder
                )
            }
        }

        // Monats-Kalender-Heatmap (barrierefrei antippbar, 48dp, nach Nährstoff gefärbt!)
        if (range == AnalysisRange.MONTH && monthBundle.currentDays.isNotEmpty()) {
            item {
                MonthHeatmapCard(
                    days = monthBundle.currentDays,
                    nutrient = selectedNutrient,
                    targets = targets,
                    cardBorder = cardBorder,
                    onDayClick = onSelectDateFromCalendar
                )
            }
        }

        // Vollständige 17-Nährstoff-Liste (inkl. Folat + Wasser)
        item {
            Text(
                text = "Alle 17 Nährstoffe, Vitamine & Wasser im Detail",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
        }

        items(activeReport.evaluations, key = { it.key }) { ev ->
            NutrientDetailCard(ev, cardBorder)
        }
    }
}

@Composable
private fun PeriodTrendsCard(
    title: String,
    trends: List<PeriodTrendItem>,
    highlighted: ChartNutrient,
    cardBorder: BorderStroke?
) {
    Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            // Gewählten Nährstoff ganz oben anzeigen, danach den Rest
            val ordered = listOfNotNull(trends.firstOrNull { it.nutrient == highlighted }) +
                trends.filterNot { it.nutrient == highlighted }
            ordered.forEach { item ->
                val color = if (item.isImprovement) {
                    statusColor(NutrientStatus.OPTIMAL)
                } else {
                    statusColor(NutrientStatus.SLIGHTLY_LOW)
                }
                Text(
                    text = item.displayText,
                    style = if (item.nutrient == highlighted) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                    fontWeight = if (item.nutrient == highlighted) FontWeight.Bold else FontWeight.Normal,
                    color = color,
                    modifier = Modifier.semantics { contentDescription = item.spokenText }
                )
            }
        }
    }
}

@Composable
private fun RecurringPatternsCard(
    patterns: List<RecurringPattern>,
    cardBorder: BorderStroke?
) {
    Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Erkannte Muster",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            patterns.forEach { p ->
                val c = statusColor(p.status)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Muster: ${p.title}. ${p.detail}"
                        }
                ) {
                    Text(
                        text = p.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = c
                    )
                    Text(
                        text = p.detail,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekNutrientChart(
    days: List<DaySummary>,
    nutrient: ChartNutrient,
    targets: DailyTargets,
    cardBorder: BorderStroke?
) {
    val targetVal = TrendAnalyticsEngine.targetFor(nutrient, targets)
    val targetLineColor = MaterialTheme.colorScheme.outline
    val dayFmt = DateTimeFormatter.ofPattern("EE", Locale.GERMAN)
    val points = days.map { it.toMetricPoint() }

    val spokenSummary = points.joinToString("; ") { p ->
        val v = OptimalCheckEngine.formatVal(p.valueFor(nutrient))
        "${p.date.format(dayFmt)}: $v ${nutrient.unit}"
    }

    Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "7-Tage-Verlauf: ${nutrient.label} (${if (nutrient.isUpperLimit) "max." else "Ziel"} ${OptimalCheckEngine.formatVal(targetVal)} ${nutrient.unit})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            val barColors = points.map { p ->
                val st = TrendAnalyticsEngine.statusForDayNutrient(p, nutrient, targets)
                statusColor(st)
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .semantics {
                        contentDescription = "Balkendiagramm für ${nutrient.label} der letzten 7 Tage. Zielwert ${OptimalCheckEngine.formatVal(targetVal)} ${nutrient.unit}. $spokenSummary"
                    }
            ) {
                val barGroupWidth = size.width / points.size.coerceAtLeast(1)
                val maxVal = maxOf(targetVal * 1.25, points.maxOfOrNull { it.valueFor(nutrient) } ?: targetVal).coerceAtLeast(1.0)
                val usableHeight = size.height - 16f

                // Gestrichelte Ziellinie
                val targetY = size.height - ((targetVal / maxVal).toFloat().coerceIn(0f, 1f) * usableHeight)
                drawLine(
                    color = targetLineColor,
                    start = Offset(0f, targetY),
                    end = Offset(size.width, targetY),
                    strokeWidth = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )

                points.forEachIndexed { idx, p ->
                    val x = idx * barGroupWidth + barGroupWidth * 0.22f
                    val bw = barGroupWidth * 0.56f
                    val h = ((p.valueFor(nutrient) / maxVal).toFloat().coerceIn(0f, 1f)) * usableHeight
                    drawRoundRect(
                        color = barColors[idx],
                        topLeft = Offset(x, size.height - h),
                        size = Size(bw, h),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                days.forEach { d ->
                    Text(d.date.format(dayFmt), style = MaterialTheme.typography.labelSmall)
                }
            }
            HorizontalDivider()
            // Barrierefreie Einzelzeilen für TalkBack
            days.forEach { d ->
                val p = d.toMetricPoint()
                val fullDay = d.date.format(DateTimeFormatter.ofPattern("EEEE, d.M.", Locale.GERMAN))
                val valStr = OptimalCheckEngine.formatVal(p.valueFor(nutrient))
                val stLabel = OptimalCheckEngine.statusLabel(TrendAnalyticsEngine.statusForDayNutrient(p, nutrient, targets))
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            contentDescription = "$fullDay: ${nutrient.label} $valStr ${nutrient.unit}, Status $stLabel. Tages-Score ${d.report.score} Prozent."
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(fullDay, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "$valStr ${nutrient.unit} · $stLabel · Score ${d.report.score} %",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthHeatmapCard(
    days: List<DaySummary>,
    nutrient: ChartNutrient,
    targets: DailyTargets,
    cardBorder: BorderStroke?,
    onDayClick: (LocalDate) -> Unit
) {
    val highContrast = LocalHighContrast.current
    val monthTitle = days.first().date.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN))
    val trackedDays = days.count { it.mealCount > 0 || it.waterMl > 0 }

    Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Monats-Kalender (${nutrient.label}): $monthTitle ($trackedDays Tage erfasst)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = "Tippe auf einen Tag, um seine Mahlzeiten anzusehen oder zu bearbeiten.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                days.forEach { d ->
                    val hasData = d.mealCount > 0 || d.waterMl > 0
                    val p = d.toMetricPoint()
                    val dayStatus = TrendAnalyticsEngine.statusForDayNutrient(p, nutrient, targets)
                    val stColor = statusColor(dayStatus)
                    val bg = if (hasData) stColor.copy(alpha = if (highContrast) 0.28f else 0.20f)
                    else MaterialTheme.colorScheme.surfaceVariant
                    val fg = if (hasData) stColor else MaterialTheme.colorScheme.onSurfaceVariant
                    val valStr = OptimalCheckEngine.formatVal(p.valueFor(nutrient))
                    val desc = if (hasData) {
                        "${d.date.dayOfMonth}. $monthTitle: ${nutrient.label} $valStr ${nutrient.unit}, Status ${OptimalCheckEngine.statusLabel(dayStatus)}, Optimal-Score ${d.report.score} Prozent. Tippen zum Öffnen."
                    } else {
                        "${d.date.dayOfMonth}. $monthTitle: noch keine Einträge. Tippen zum Öffnen."
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp) // Mindestens 48dp Barrierefreiheit!
                            .clip(CircleShape)
                            .background(bg)
                            .then(if (highContrast && hasData) Modifier.border(1.5.dp, stColor, CircleShape) else Modifier)
                            .clickable { onDayClick(d.date) }
                            .semantics { contentDescription = desc },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = d.date.dayOfMonth.toString(),
                            color = fg,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NutrientDetailCard(ev: NutrientEvaluation, cardBorder: BorderStroke?) {
    val color = statusColor(ev.status)
    val statusText = OptimalCheckEngine.statusLabel(ev.status)
    val targetPrefix = if (ev.isUpperLimit) "max. " else "Ziel "
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "${ev.label}: ${OptimalCheckEngine.formatVal(ev.actual)} ${ev.unit}, $targetPrefix${OptimalCheckEngine.formatVal(ev.target)} ${ev.unit}. Status: $statusText. ${ev.hint}"
            },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(ev.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "${OptimalCheckEngine.formatVal(ev.actual)} / $targetPrefix${OptimalCheckEngine.formatVal(ev.target)} ${ev.unit}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = color
                )
            }
            Text(
                text = "$statusText · ${ev.hint}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun averageReport(
    days: List<DaySummary>,
    targets: DailyTargets,
    catalog: List<FoodCatalogEntity>,
    simpleLanguage: Boolean
): OptimalReport {
    val active = days.filter { it.mealCount > 0 || it.waterMl > 0 }
    if (active.isEmpty()) {
        return OptimalCheckEngine.evaluate(NutrientProfile(), 0, targets, catalog, simpleLanguage)
    }
    val totalNutrients = active.fold(NutrientProfile()) { acc, d -> acc + d.totals }
    val avgNutrients = totalNutrients.divideBy(active.size.toDouble())
    val avgWater = active.sumOf { it.waterMl } / active.size
    return OptimalCheckEngine.evaluate(avgNutrients, avgWater, targets, catalog, simpleLanguage)
}
