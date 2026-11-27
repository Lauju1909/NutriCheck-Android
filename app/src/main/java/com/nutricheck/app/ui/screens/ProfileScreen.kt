package com.nutricheck.app.ui.screens

import android.content.Intent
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nutricheck.app.data.local.UserProfileEntity
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.model.ActivityLevel
import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.Gender
import com.nutricheck.app.model.NutritionGoal
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profile: UserProfileEntity,
    targets: DailyTargets,
    onSaveProfile: (UserProfileEntity) -> Unit,
    onExportBackup: ((String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var ageText by remember(profile) { mutableStateOf(profile.age.toString()) }
    var heightText by remember(profile) { mutableStateOf(profile.heightCm.toString()) }
    var weightText by remember(profile) { mutableStateOf(profile.weightKg.toString()) }
    var gender by remember(profile) { mutableStateOf(profile.genderEnum()) }
    var activity by remember(profile) { mutableStateOf(profile.activityEnum()) }
    var goal by remember(profile) { mutableStateOf(profile.goalEnum()) }
    var customFiberText by remember(profile) { mutableStateOf(profile.customFiber?.roundToInt()?.toString().orEmpty()) }
    var customKcalText by remember(profile) { mutableStateOf(profile.customCalories?.roundToInt()?.toString().orEmpty()) }
    var geminiKey by remember(profile) { mutableStateOf(profile.geminiApiKey) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Profil & Persönliche Ziele",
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

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Aktuelle Tagesziele (DGE-orientiert)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Kalorien: ${targets.nutrients.calories.roundToInt()} kcal · Ballaststoffe: mind. ${OptimalCheckEngine.formatVal(targets.nutrients.fiber)} g")
                    Text("Eiweiß: ${OptimalCheckEngine.formatVal(targets.nutrients.protein)} g · Wasser: ${targets.waterMl} ml · Salz: max. 6 g")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = ageText, onValueChange = { ageText = it },
                    label = { Text("Alter") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f), singleLine = true
                )
                OutlinedTextField(
                    value = heightText, onValueChange = { heightText = it },
                    label = { Text("Größe (cm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f), singleLine = true
                )
                OutlinedTextField(
                    value = weightText, onValueChange = { weightText = it },
                    label = { Text("Gewicht (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f), singleLine = true
                )
            }
        }

        item {
            Text("Geschlecht", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Gender.entries.forEach { g ->
                    FilterChip(
                        selected = gender == g,
                        onClick = { gender = g },
                        label = { Text(g.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        item {
            Text("Bewegung im Alltag", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActivityLevel.entries.forEach { a ->
                    FilterChip(
                        selected = activity == a,
                        onClick = { activity = a },
                        label = { Text(a.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        item {
            Text("Ernährungsziel", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NutritionGoal.entries.forEach { g ->
                    FilterChip(
                        selected = goal == g,
                        onClick = { goal = g },
                        label = { Text(g.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        item {
            Text("Optionale eigene Zielwerte (leer = automatisch)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customKcalText, onValueChange = { customKcalText = it },
                    label = { Text("Kalorien-Ziel") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f), singleLine = true
                )
                OutlinedTextField(
                    value = customFiberText, onValueChange = { customFiberText = it },
                    label = { Text("Ballaststoffe (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f), singleLine = true
                )
            }
        }

        item {
            OutlinedTextField(
                value = geminiKey,
                onValueChange = { geminiKey = it },
                label = { Text("Optionaler kostenloser Gemini-API-Key (freiwillig)") },
                supportingText = { Text("Die App funktioniert auch komplett ohne Key zu 100 % kostenlos offline.") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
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

        item {
            OutlinedButton(
                onClick = {
                    onExportBackup { json ->
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_SUBJECT, "NutriCheck Backup")
                            putExtra(Intent.EXTRA_TEXT, json)
                        }
                        context.startActivity(Intent.createChooser(intent, "Backup speichern oder teilen"))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Text("Lokales Backup (JSON) exportieren")
            }
        }
    }
}
