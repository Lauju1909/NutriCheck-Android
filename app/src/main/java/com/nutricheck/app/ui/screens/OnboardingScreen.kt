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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.model.ActivityLevel
import com.nutricheck.app.model.Gender
import com.nutricheck.app.model.NutritionGoal
import com.nutricheck.app.ui.theme.LocalHighContrast

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialProfile: UserProfileEntity,
    onComplete: (UserProfileEntity) -> Unit,
    onSkip: () -> Unit
) {
    val highContrast = LocalHighContrast.current
    val cardBorder = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null

    var ageText by remember { mutableStateOf(initialProfile.age.toString()) }
    var heightText by remember { mutableStateOf(initialProfile.heightCm.toString()) }
    var weightText by remember { mutableStateOf(initialProfile.weightKg.toString()) }
    var gender by remember { mutableStateOf(initialProfile.genderEnum()) }
    var activity by remember { mutableStateOf(initialProfile.activityEnum()) }
    var goal by remember { mutableStateOf(initialProfile.goalEnum()) }
    var geminiKey by remember { mutableStateOf(initialProfile.geminiApiKey) }
    var highContrastChoice by remember { mutableStateOf(initialProfile.highContrast) }
    var simpleLanguageChoice by remember { mutableStateOf(initialProfile.simpleLanguage) }

    Scaffold { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(modifier = Modifier.semantics(mergeDescendants = true) { heading() }) {
                    Text(
                        text = "Willkommen bei NutriCheck!",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Richte kurz dein persönliches Profil ein, damit Kalorien, Ballaststoffe, Vitamine und Wasser genau auf dich berechnet werden. Alles bleibt 100 % lokal auf deinem Handy.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Körperdaten
            item {
                Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "1. Deine Körperdaten",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                        OutlinedTextField(
                            value = ageText,
                            onValueChange = { ageText = it },
                            label = { Text("Alter (Jahre)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { heightText = it },
                            label = { Text("Größe (cm)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            label = { Text("Gewicht (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }
            }

            // Geschlecht, Bewegung & Ziel
            item {
                Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "2. Geschlecht, Bewegung & Ziel",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )

                        Text("Geschlecht", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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

                        Text("Bewegung im Alltag", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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

                        Text("Ernährungsziel", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
                }
            }

            // KI-API-Key direkt beim ersten Start (optional)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
                    border = cardBorder
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "3. KI-Fotoerkennung (optional)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Wenn du einen kostenlosen Gemini-Key (AQ.... oder AIza...) hast, kannst du ihn hier direkt eintragen – du kannst das aber auch jederzeit später im Profil tun.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = geminiKey,
                            onValueChange = { geminiKey = it },
                            label = { Text("KI-API-Key (AQ.... oder AIza...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Barrierefreiheit
            item {
                Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "4. Barrierefreiheit",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .semantics(mergeDescendants = true) {
                                    stateDescription = if (highContrastChoice) "Eingeschaltet" else "Ausgeschaltet"
                                    contentDescription = "Extra hoher Kontrast"
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Extra hoher Kontrast", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = highContrastChoice, onCheckedChange = { highContrastChoice = it })
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .semantics(mergeDescendants = true) {
                                    stateDescription = if (simpleLanguageChoice) "Eingeschaltet" else "Ausgeschaltet"
                                    contentDescription = "Einfache Sprache und kurze Ansagen"
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Einfache Sprache / Kurze Ansagen", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = simpleLanguageChoice, onCheckedChange = { simpleLanguageChoice = it })
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        onComplete(
                            initialProfile.copy(
                                age = ageText.toIntOrNull()?.coerceIn(10, 110) ?: initialProfile.age,
                                heightCm = heightText.toIntOrNull()?.coerceIn(100, 230) ?: initialProfile.heightCm,
                                weightKg = weightText.replace(",", ".").toDoubleOrNull()?.coerceIn(30.0, 250.0) ?: initialProfile.weightKg,
                                gender = gender.name,
                                activityLevel = activity.name,
                                goal = goal.name,
                                geminiApiKey = geminiKey.trim(),
                                highContrast = highContrastChoice,
                                simpleLanguage = simpleLanguageChoice
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                ) {
                    Text("Speichern & NutriCheck starten")
                }
            }

            item {
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Später im Profil ausfüllen")
                }
            }
        }
    }
}
