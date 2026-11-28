package com.nutricheck.app.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.model.ActivityLevel
import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.Gender
import com.nutricheck.app.model.NutritionGoal
import com.nutricheck.app.ui.theme.LocalHighContrast
import java.time.LocalDate
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profile: UserProfileEntity,
    targets: DailyTargets,
    dietaryPreferences: String,
    onSaveDietaryPreferences: (String) -> Unit,
    onSaveProfile: (UserProfileEntity) -> Unit,
    onTestGeminiKey: (String, (String) -> Unit) -> Unit,
    onExportBackup: ((String) -> Unit) -> Unit,
    onImportBackup: (String, Boolean, (Result<String>) -> Unit) -> Unit,
    onExportDoctorCsv: ((String) -> Unit) -> Unit,
    onReopenOnboarding: () -> Unit,
    onAnnounce: (String) -> Unit
) {
    val context = LocalContext.current
    val highContrast = LocalHighContrast.current
    val cardBorder = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null

    var ageText by remember(profile) { mutableStateOf(profile.age.toString()) }
    var heightText by remember(profile) { mutableStateOf(profile.heightCm.toString()) }
    var weightText by remember(profile) { mutableStateOf(profile.weightKg.toString()) }
    var gender by remember(profile) { mutableStateOf(profile.genderEnum()) }
    var activity by remember(profile) { mutableStateOf(profile.activityEnum()) }
    var goal by remember(profile) { mutableStateOf(profile.goalEnum()) }
    var customFiberText by remember(profile) { mutableStateOf(profile.customFiber?.roundToInt()?.toString().orEmpty()) }
    var customKcalText by remember(profile) { mutableStateOf(profile.customCalories?.roundToInt()?.toString().orEmpty()) }
    var geminiKey by remember(profile) { mutableStateOf(profile.geminiApiKey) }
    var geminiTestResult by remember { mutableStateOf<String?>(null) }
    var isTestingGemini by remember { mutableStateOf(false) }

    var pendingJsonToSave by remember { mutableStateOf<String?>(null) }
    var pendingCsvToSave by remember { mutableStateOf<String?>(null) }
    var pendingImportJson by remember { mutableStateOf<String?>(null) }

    // SAF JSON Backup Export
    val createJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val content = pendingJsonToSave
        pendingJsonToSave = null
        if (uri != null && content != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onAnnounce("JSON-Backup erfolgreich als Datei gespeichert.")
            }.onFailure {
                onAnnounce("Backup-Datei konnte nicht gespeichert werden.")
            }
        }
    }

    // SAF JSON Backup Import
    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (raw.isNullOrBlank()) {
                onAnnounce("Datei konnte nicht gelesen werden oder ist leer.")
            } else {
                pendingImportJson = raw
            }
        }
    }

    // SAF CSV Export für Arzt / Ernährungsberatung
    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val content = pendingCsvToSave
        pendingCsvToSave = null
        if (uri != null && content != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onAnnounce("CSV-Bericht für Arzt oder Ernährungsberatung gespeichert.")
            }.onFailure {
                onAnnounce("CSV-Datei konnte nicht gespeichert werden.")
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Profil, Ziele & Barrierefreiheit",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = "Alle Daten bleiben 100 % lokal auf deinem Gerät. Kein Konto, keine Kosten.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // KI-Fotoerkennung (API-Key) ganz oben und sofort auffindbar!
        item {
            val trimmedKey = geminiKey.trim()
            val statusText = when {
                trimmedKey.startsWith("AQ.") -> "✓ KI aktiv (Vertex AI Express · gemini-2.5-flash)"
                trimmedKey.isNotBlank() -> "✓ KI aktiv (Google AI Studio · gemini-2.5-flash)"
                else -> "Offline-Modus (kein Key eingetragen)"
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (highContrast) 1f else 0.6f)),
                border = cardBorder
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "KI-Fotoerkennung (API-Key)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        label = { Text("KI-API-Key eintragen (AQ.... oder AIza...)") },
                        supportingText = {
                            Text("Bleibt 100 % privat auf deinem Gerät. Mit Key laufen Foto-Erkennung und Rückfragen direkt über Gemini 2.5 Flash.")
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveProfile(profile.copy(geminiApiKey = geminiKey.trim()))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("KI-API-Key speichern")
                    }
                    OutlinedButton(
                        onClick = {
                            isTestingGemini = true
                            geminiTestResult = "Teste Verbindung zur KI…"
                            onSaveProfile(profile.copy(geminiApiKey = geminiKey.trim()))
                            onTestGeminiKey(geminiKey.trim()) { res ->
                                isTestingGemini = false
                                geminiTestResult = res
                            }
                        },
                        enabled = geminiKey.trim().isNotBlank() && !isTestingGemini,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(if (isTestingGemini) "Teste KI-Verbindung…" else "KI-Verbindung testen")
                    }
                    geminiTestResult?.let { testMsg ->
                        Text(
                            text = testMsg,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (testMsg.startsWith("✓")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Allergien & Vorlieben (für KI-Coach & Essens-Vorschläge)
        item {
            val presetOptions = listOf(
                "Vegetarisch", "Vegan", "Laktosefrei", "Glutenfrei",
                "Keine Nüsse", "Kein Schweinefleisch", "Kein Fisch"
            )
            var selectedTags by remember(dietaryPreferences) {
                val parts = dietaryPreferences.split(",").map { it.trim() }.filter { it.isNotBlank() }
                mutableStateOf(parts.filter { it in presetOptions }.toSet())
            }
            var customAllergyText by remember(dietaryPreferences) {
                val parts = dietaryPreferences.split(",").map { it.trim() }.filter { it.isNotBlank() }
                mutableStateOf(parts.filter { it !in presetOptions }.joinToString(", "))
            }

            Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Allergien & Ernährungs-Vorlieben",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Der KI-Coach berücksichtigt deine Auswahl strikt bei allen Essens-Vorschlägen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presetOptions.forEach { tag ->
                            val isSelected = tag in selectedTags
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedTags = if (isSelected) selectedTags - tag else selectedTags + tag
                                },
                                label = { Text(tag) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics {
                                        stateDescription = if (isSelected) "Ausgewählt" else "Nicht ausgewählt"
                                    }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customAllergyText,
                        onValueChange = { customAllergyText = it },
                        label = { Text("Weitere Allergien / Abneigungen (z. B. Keine Äpfel)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val combined = (selectedTags.toList() + customAllergyText.split(",").map { it.trim() })
                                .filter { it.isNotBlank() }
                                .distinct()
                                .joinToString(", ")
                            onSaveDietaryPreferences(combined)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Allergien & Vorlieben speichern")
                    }
                }
            }
        }

        // Barrierefreiheit-Einstellungen (Extra hoher Kontrast + Einfache Sprache)
        item {
            Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Barrierefreiheit & TalkBack",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .semantics(mergeDescendants = true) {
                                stateDescription = if (profile.highContrast) "Eingeschaltet" else "Ausgeschaltet"
                                contentDescription = "Extra hoher Kontrast für bessere Sichtbarkeit und klare Rahmen."
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Extra hoher Kontrast", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Maximale Farbkontraste und deutliche Kartenrahmen",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = profile.highContrast,
                            onCheckedChange = { enabled ->
                                onSaveProfile(profile.copy(highContrast = enabled))
                            }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .semantics(mergeDescendants = true) {
                                stateDescription = if (profile.simpleLanguage) "Eingeschaltet" else "Ausgeschaltet"
                                contentDescription = "Einfache Sprache und kurze Ansagen für TalkBack und Vorlesefunktion."
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Einfache Sprache / Kurze Ansagen", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Kürzere, leicht verständliche Tipps und Vorlesetexte",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = profile.simpleLanguage,
                            onCheckedChange = { enabled ->
                                onSaveProfile(profile.copy(simpleLanguage = enabled))
                            }
                        )
                    }

                    OutlinedButton(
                        onClick = onReopenOnboarding,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Einrichtungs-Assistent erneut öffnen")
                    }
                }
            }
        }

        // Aktuelle Tagesziele
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Aktuelle Tagesziele nach DGE: ${targets.nutrients.calories.roundToInt()} Kilokalorien, mindestens ${OptimalCheckEngine.formatVal(targets.nutrients.fiber)} Gramm Ballaststoffe, ${OptimalCheckEngine.formatVal(targets.nutrients.protein)} Gramm Eiweiß, ${targets.waterMl} Milliliter Wasser, 300 Mikrogramm Folat, maximal 6 Gramm Salz."
                    },
                border = cardBorder
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Aktuelle Tagesziele (DGE-orientiert)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Kalorien: ${targets.nutrients.calories.roundToInt()} kcal · Ballaststoffe: mind. ${OptimalCheckEngine.formatVal(targets.nutrients.fiber)} g")
                    Text("Eiweiß: ${OptimalCheckEngine.formatVal(targets.nutrients.protein)} g · Wasser: ${targets.waterMl} ml · Folat: 300 µg · Salz: max. 6 g")
                }
            }
        }

        // Körperdaten (einzeln bzw. groß genug für 200 % Schriftgröße)
        item {
            Text("Körperdaten", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = ageText, onValueChange = { ageText = it },
                    label = { Text("Alter (Jahre)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = heightText, onValueChange = { heightText = it },
                    label = { Text("Größe (cm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = weightText, onValueChange = { weightText = it },
                    label = { Text("Gewicht (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
            }
        }

        item {
            Text("Geschlecht", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Gender.entries.forEach { g ->
                    val isSelected = gender == g
                    FilterChip(
                        selected = isSelected,
                        onClick = { gender = g },
                        label = { Text(g.label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { stateDescription = if (isSelected) "Ausgewählt" else "Nicht ausgewählt" }
                    )
                }
            }
        }

        item {
            Text("Bewegung im Alltag", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ActivityLevel.entries.forEach { a ->
                    val isSelected = activity == a
                    FilterChip(
                        selected = isSelected,
                        onClick = { activity = a },
                        label = { Text(a.label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { stateDescription = if (isSelected) "Ausgewählt" else "Nicht ausgewählt" }
                    )
                }
            }
        }

        item {
            Text("Ernährungsziel", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NutritionGoal.entries.forEach { g ->
                    val isSelected = goal == g
                    FilterChip(
                        selected = isSelected,
                        onClick = { goal = g },
                        label = { Text(g.label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { stateDescription = if (isSelected) "Ausgewählt" else "Nicht ausgewählt" }
                    )
                }
            }
        }

        item {
            Text(
                "Optionale eigene Zielwerte (leer = automatisch)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customKcalText, onValueChange = { customKcalText = it },
                    label = { Text("Kalorien-Ziel (kcal)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = customFiberText, onValueChange = { customFiberText = it },
                    label = { Text("Ballaststoffe-Ziel (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
            }
        }

        item {
            Button(
                onClick = {
                    onSaveProfile(
                        profile.copy(
                            age = ageText.toIntOrNull()?.coerceIn(10, 110) ?: profile.age,
                            heightCm = heightText.toIntOrNull()?.coerceIn(100, 230) ?: profile.heightCm,
                            weightKg = weightText.replace(",", ".").toDoubleOrNull()?.coerceIn(30.0, 250.0) ?: profile.weightKg,
                            gender = gender.name,
                            activityLevel = activity.name,
                            goal = goal.name,
                            customCalories = customKcalText.toDoubleOrNull(),
                            customFiber = customFiberText.toDoubleOrNull(),
                            geminiApiKey = geminiKey.trim()
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Text("Profil & Ziele speichern")
            }
        }

        // Backup (Export + Import) & Arzt-/Ernährungs-CSV-Export
        item {
            Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Backup & Arzt-Export (100 % lokal)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Sichere alle Mahlzeiten, Rezepte, Wasserdaten und Ziele als JSON-Datei (z. B. für einen Handywechsel) oder exportiere eine CSV-Tabelle für Arzt oder Ernährungsberatung.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            onExportBackup { json ->
                                pendingJsonToSave = json
                                createJsonLauncher.launch("NutriCheck-Backup-${LocalDate.now()}.json")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Text("Backup als JSON-Datei speichern")
                    }

                    OutlinedButton(
                        onClick = {
                            openJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Text("Backup aus JSON-Datei importieren")
                    }

                    OutlinedButton(
                        onClick = {
                            onExportDoctorCsv { csv ->
                                pendingCsvToSave = csv
                                createCsvLauncher.launch("NutriCheck-Arztbericht-${LocalDate.now()}.csv")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Text("CSV-Bericht für Arzt / Beratung speichern")
                    }

                    OutlinedButton(
                        onClick = {
                            onExportDoctorCsv { csv ->
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/csv"
                                    putExtra(Intent.EXTRA_SUBJECT, "NutriCheck Ernährungsbericht ${LocalDate.now()}")
                                    putExtra(Intent.EXTRA_TEXT, csv)
                                }
                                context.startActivity(Intent.createChooser(intent, "CSV-Bericht teilen"))
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("CSV-Bericht direkt teilen")
                    }
                }
            }
        }
    }

    val importPayload = pendingImportJson
    if (importPayload != null) {
        AlertDialog(
            onDismissRequest = { pendingImportJson = null },
            title = { Text("Backup wiederherstellen") },
            text = {
                Text(
                    "Wie sollen die Daten aus der Backup-Datei eingelesen werden? „Zusammenführen“ behält deine bisherigen Einträge; „Ersetzen“ stellt exakt den Stand aus dem Backup her."
                )
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            pendingImportJson = null
                            onImportBackup(importPayload, false) {}
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Zusammenführen (behalten)")
                    }
                    OutlinedButton(
                        onClick = {
                            pendingImportJson = null
                            onImportBackup(importPayload, true) {}
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Alles ersetzen")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingImportJson = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Abbrechen")
                }
            }
        )
    }
}
