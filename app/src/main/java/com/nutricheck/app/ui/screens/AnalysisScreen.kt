package com.nutricheck.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.NutrientEvaluation
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.model.OptimalReport
import com.nutricheck.app.ui.DaySummary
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
    weekSummaries: List<DaySummary>,
    monthSummaries: List<DaySummary>,
    targets: DailyTargets,
    onSelectDateFromCalendar: (LocalDate) -> Unit
) {
    var range by remember { mutableStateOf(AnalysisRange.DAY) }

    val activeReport: OptimalReport = remember(range, todaySummary, weekSummaries, monthSummaries, targets) {
        when (range) {
            AnalysisRange.DAY -> todaySummary.report
            AnalysisRange.WEEK -> averageReport(weekSummaries, targets)
            AnalysisRange.MONTH -> averageReport(monthSummaries, targets)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Analyse & Optimal-Check",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalysisRange.entries.forEach { r ->
                    FilterChip(
                        selected = range == r,
                        onClick = { range = r },
                        label = { Text(r.label) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    )
                }
            }
        }

        // Gesamt-Score-Karte
        item {
            val statusColor = statusColor(activeReport.overallStatus)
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
                        contentDescription = "$label: Optimal-Score ${activeReport.score} Prozent, Status $statusWord."
                    }
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${activeReport.score} % · $statusWord",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor
                    )
                    activeReport.tips.forEach { tip ->
                        Text("• $tip", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Wochen-Balkendiagramm + barrierefreie Tagesliste
        if (range == AnalysisRange.WEEK && weekSummaries.isNotEmpty()) {
            item {
                WeekFiberAndCalorieChart(days = weekSummaries, targets = targets)
            }
        }

        // Monats-Kalender-Heatmap (barrierefrei antippbar)
        if (range == AnalysisRange.MONTH && monthSummaries.isNotEmpty()) {
            item {
                MonthHeatmapCard(days = monthSummaries, onDayClick = onSelectDateFromCalendar)
            }
        }

        // Vollständige 16-Nährstoff-Liste
        item {
            Text(
                text = "Alle Nährstoffe & Vitamine im Detail",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
        }

        items(activeReport.evaluations, key = { it.key }) { ev ->
            NutrientDetailCard(ev)
        }
    }
}

@Composable
private fun WeekFiberAndCalorieChart(days: List<DaySummary>, targets: DailyTargets) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val dayFmt = DateTimeFormatter.ofPattern("EE", Locale.GERMAN)
    val spokenSummary = days.joinToString("; ") { d ->
        "${d.date.format(dayFmt)}: ${d.totals.calories.roundToInt()} kcal, ${OptimalCheckEngine.formatVal(d.totals.fiber)} g Ballaststoffe, Score ${d.report.score} Prozent"
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "7-Tage-Verlauf (Kalorien & Ballaststoffe)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .semantics {
                        contentDescription = "Balkendiagramm der letzten 7 Tage. $spokenSummary"
                    }
            ) {
                val barGroupWidth = size.width / days.size.coerceAtLeast(1)
                val maxKcal = maxOf(targets.nutrients.calories * 1.2, days.maxOfOrNull { it.totals.calories } ?: 2000.0)
                val maxFiber = maxOf(targets.nutrients.fiber * 1.2, days.maxOfOrNull { it.totals.fiber } ?: 30.0)
                days.forEachIndexed { idx, d ->
                    val x = idx * barGroupWidth + barGroupWidth * 0.15f
                    val bw = barGroupWidth * 0.3f
                    val kcalH = ((d.totals.calories / maxKcal).toFloat().coerceIn(0f, 1f)) * (size.height - 12f)
                    val fiberH = ((d.totals.fiber / maxFiber).toFloat().coerceIn(0f, 1f)) * (size.height - 12f)
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(x, size.height - kcalH),
                        size = Size(bw, kcalH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = secondaryColor,
                        topLeft = Offset(x + bw + 6f, size.height - fiberH),
                        size = Size(bw, fiberH),
                        cornerRadius = CornerRadius(6f, 6f)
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
                val fullDay = d.date.format(DateTimeFormatter.ofPattern("EEEE, d.M.", Locale.GERMAN))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            contentDescription = "$fullDay: ${d.totals.calories.roundToInt()} Kilokalorien, ${OptimalCheckEngine.formatVal(d.totals.fiber)} Gramm Ballaststoffe, Wasser ${d.waterMl} Milliliter, Optimal-Score ${d.report.score} Prozent."
                        },
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(fullDay, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${d.totals.calories.roundToInt()} kcal · ${OptimalCheckEngine.formatVal(d.totals.fiber)} g Ballastst. · ${d.report.score} %",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthHeatmapCard(days: List<DaySummary>, onDayClick: (LocalDate) -> Unit) {
    val monthTitle = days.first().date.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN))
    val trackedDays = days.count { it.mealCount > 0 || it.waterMl > 0 }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Monats-Kalender: $monthTitle ($trackedDays Tage erfasst)",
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
                    val bg = if (hasData) statusColor(d.report.overallStatus).copy(alpha = 0.22f)
                    else MaterialTheme.colorScheme.surfaceVariant
                    val fg = if (hasData) statusColor(d.report.overallStatus)
                    else MaterialTheme.colorScheme.onSurfaceVariant
                    val desc = if (hasData) {
                        "${d.date.dayOfMonth}. $monthTitle: Optimal-Score ${d.report.score} Prozent, ${d.totals.calories.roundToInt()} Kilokalorien, ${OptimalCheckEngine.formatVal(d.totals.fiber)} Gramm Ballaststoffe. Tippen zum Öffnen."
                    } else {
                        "${d.date.dayOfMonth}. $monthTitle: noch keine Einträge. Tippen zum Öffnen."
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(bg)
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

@Composable
private fun NutrientDetailCard(ev: NutrientEvaluation) {
    val color = statusColor(ev.status)
    val statusText = OptimalCheckEngine.statusLabel(ev.status)
    val targetPrefix = if (ev.isUpperLimit) "max. " else "Ziel "
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "${ev.label}: ${OptimalCheckEngine.formatVal(ev.actual)} ${ev.unit}, $targetPrefix${OptimalCheckEngine.formatVal(ev.target)} ${ev.unit}. Status: $statusText. ${ev.hint}"
            },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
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

private fun averageReport(days: List<DaySummary>, targets: DailyTargets): OptimalReport {
    val active = days.filter { it.mealCount > 0 || it.waterMl > 0 }
    if (active.isEmpty()) {
        return OptimalCheckEngine.evaluate(NutrientProfile(), 0, targets)
    }
    val totalNutrients = active.fold(NutrientProfile()) { acc, d -> acc + d.totals }
    val avgNutrients = totalNutrients.divideBy(active.size.toDouble())
    val avgWater = active.sumOf { it.waterMl } / active.size
    return OptimalCheckEngine.evaluate(avgNutrients, avgWater, targets)
}
