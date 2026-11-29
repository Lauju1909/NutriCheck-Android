package com.nutricheck.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.domain.CookingAccuracyHelper
import com.nutricheck.app.domain.NaturalLanguageMealParser
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.domain.ParsedMealInput
import com.nutricheck.app.domain.PlausibilityChecker
import com.nutricheck.app.domain.PreparationOrigin
import com.nutricheck.app.domain.SmartFollowUpOption
import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.ui.theme.LocalHighContrast
import com.nutricheck.app.util.VoiceAudioRecorder
import java.io.File
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Einfache Sprache & Spracheingabe:
 * Nutzer sprechen oder schreiben einfach in Alltagssprache, was sie gegessen haben.
 * Die App erkennt Zutaten, Mengen und Tageszeit selbst und fragt bei Unklarheiten
 * kurz, freundlich und barrierefrei mit großen 1-Tipp-Buttons nach.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceMealInputScreen(
    defaultMealType: MealType,
    catalog: List<FoodCatalogEntity>,
    simpleLanguage: Boolean,
    isSpeaking: Boolean,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onParseSmart: (String, (ParsedMealInput, String?) -> Unit) -> Unit,
    onParseVoiceAudio: (File, (ParsedMealInput?, String?, String?) -> Unit) -> Unit,
    onRefineVoiceAudio: (File, String, String, (ParsedMealInput?, String?, String?) -> Unit) -> Unit,
    onRefineVoiceText: (String, String, String, (ParsedMealInput?, String?, String?) -> Unit) -> Unit,
    onBack: () -> Unit,
    onSaveDirectly: (String, MealType, List<DraftIngredient>) -> Unit,
    onOpenInEditor: (String, MealType, List<DraftIngredient>) -> Unit,
    onOpenDishWizard: () -> Unit
) {
    val context = LocalContext.current
    val highContrast = LocalHighContrast.current
    val cardBorder = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null

    val audioRecorder = remember(context) { VoiceAudioRecorder(context) }
    var isRecording by remember { mutableStateOf(false) }
    var isRecordingCorrection by remember { mutableStateOf(false) }
    var pendingCorrectionRecord by remember { mutableStateOf(false) }
    var correctionText by remember { mutableStateOf("") }
    var recordingSeconds by remember { mutableIntStateOf(0) }

    DisposableEffect(audioRecorder) {
        onDispose {
            audioRecorder.cancel()
        }
    }

    LaunchedEffect(isRecording, isRecordingCorrection) {
        if (isRecording || isRecordingCorrection) {
            recordingSeconds = 0
            while (isRecording || isRecordingCorrection) {
                delay(1000L)
                recordingSeconds += 1
            }
        }
    }

    var inputText by remember { mutableStateOf("") }
    var parsed by remember { mutableStateOf<ParsedMealInput?>(null) }
    var chosenMealType by remember { mutableStateOf(defaultMealType) }
    var preparationOrigin by remember { mutableStateOf(PreparationOrigin.HOMEMADE) }
    var selectedIngredientNames by remember { mutableStateOf<Set<String>>(emptySet()) }
    val questionAnswers = remember { mutableStateMapOf<String, List<SmartFollowUpOption>>() }
    var voiceError by remember { mutableStateOf<String?>(null) }
    var isAnalyzingVoice by remember { mutableStateOf(false) }
    var voiceEngineNote by remember { mutableStateOf<String?>(null) }

    fun startAudioRecording(forCorrection: Boolean = false) {
        onStopSpeaking()
        voiceError = null
        audioRecorder.start()
            .onSuccess {
                if (forCorrection) {
                    isRecordingCorrection = true
                    isRecording = false
                } else {
                    isRecording = true
                    isRecordingCorrection = false
                }
            }
            .onFailure {
                isRecording = false
                isRecordingCorrection = false
                voiceError = "Mikrofon-Aufnahme konnte nicht gestartet werden. Bitte prüfe die Mikrofon-Berechtigung."
            }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val forCorrection = pendingCorrectionRecord
        pendingCorrectionRecord = false
        if (granted) {
            startAudioRecording(forCorrection = forCorrection)
        } else {
            voiceError = "Für die Sprachaufnahme braucht NutriCheck die Mikrofon-Berechtigung."
        }
    }

    fun stopAndSendAudio() {
        isRecording = false
        val audioFile = audioRecorder.stopAndGetFile()
        if (audioFile == null) {
            voiceError = "Die Aufnahme war zu kurz – bitte kurz sprechen und danach auf Stoppen & senden drücken."
            return
        }
        voiceError = null
        isAnalyzingVoice = true
        onParseVoiceAudio(audioFile) { result, usedModel, err ->
            isAnalyzingVoice = false
            if (result != null) {
                parsed = result
                if (result.rawText.isNotBlank()) {
                    inputText = result.rawText
                    preparationOrigin = CookingAccuracyHelper.detectPreparationOrigin(result.rawText)
                }
                voiceEngineNote = usedModel?.let { "KI hat deine Aufnahme gehört ($it)" } ?: "KI-Audio-Auswertung"
                result.detectedMealType?.let { chosenMealType = it }
                selectedIngredientNames = result.recognizedIngredients.map { it.name }.toSet()
                questionAnswers.clear()
                onSpeakText(result.spokenSummary)
            } else {
                voiceError = err ?: "Die Sprachaufnahme konnte nicht ausgewertet werden."
            }
        }
    }

    fun applyRefinedResult(result: ParsedMealInput?, usedModel: String?, err: String?) {
        isAnalyzingVoice = false
        if (result != null) {
            parsed = result
            if (result.rawText.isNotBlank()) {
                preparationOrigin = CookingAccuracyHelper.detectPreparationOrigin(result.rawText)
            }
            voiceEngineNote = usedModel?.let { "Per Sprache angepasst ($it)" } ?: "Korrektur übernommen"
            result.detectedMealType?.let { chosenMealType = it }
            selectedIngredientNames = result.recognizedIngredients.map { it.name }.toSet()
            questionAnswers.clear()
            correctionText = ""
            onSpeakText("Aktualisiert. ${result.spokenSummary}")
        } else {
            voiceError = err ?: "Die Korrektur konnte nicht angewendet werden."
        }
    }

    fun stopAndSendCorrectionAudio(currentTitle: String, ingredientsSummary: String) {
        isRecordingCorrection = false
        val audioFile = audioRecorder.stopAndGetFile()
        if (audioFile == null) {
            voiceError = "Die Korrektur-Aufnahme war zu kurz – bitte kurz sprechen und dann auf Stoppen & korrigieren drücken."
            return
        }
        voiceError = null
        isAnalyzingVoice = true
        onRefineVoiceAudio(audioFile, currentTitle, ingredientsSummary) { result, usedModel, err ->
            applyRefinedResult(result, usedModel, err)
        }
    }

    fun analyzeInput(text: String, speakAfter: Boolean) {
        val cleaned = text.trim()
        if (cleaned.isBlank()) return
        voiceError = null
        isAnalyzingVoice = true
        preparationOrigin = CookingAccuracyHelper.detectPreparationOrigin(cleaned)
        onParseSmart(cleaned) { result, usedModel ->
            isAnalyzingVoice = false
            parsed = result
            voiceEngineNote = usedModel?.let { "KI-Erkennung aktiv ($it)" } ?: "Offline-Spracherkennung"
            result.detectedMealType?.let { chosenMealType = it }
            selectedIngredientNames = result.recognizedIngredients.map { it.name }.toSet()
            questionAnswers.clear()
            if (speakAfter) {
                onSpeakText(result.spokenSummary)
            }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val matches = activityResult.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotBlank()) {
                inputText = spoken
                analyzeInput(spoken, speakAfter = true)
            }
        }
    }

    val combinedIngredients: List<DraftIngredient> = remember(parsed, selectedIngredientNames, questionAnswers.toMap(), preparationOrigin, catalog) {
        val current = parsed ?: return@remember emptyList()
        val base = NaturalLanguageMealParser.combineWithAnswers(
            parsed = current,
            selectedIngredientNames = selectedIngredientNames,
            answers = questionAnswers.toMap(),
            catalog = catalog
        )
        val originExtras = CookingAccuracyHelper.toOriginIngredients(
            origin = preparationOrigin,
            hasMainIngredients = base.isNotEmpty()
        )
        base + originExtras
    }

    val previewTotals = combinedIngredients.fold(NutrientProfile()) { acc, ing -> acc + ing.totalNutrients }
    val portionWarnings = remember(combinedIngredients) {
        PlausibilityChecker.checkDraftIngredients(combinedIngredients)
    }
    val openRequiredQuestions = parsed?.followUpQuestions.orEmpty().filter { q ->
        q.required && questionAnswers[q.id].isNullOrEmpty()
    }

    val examples = listOf(
        "1 Teller Nudelsuppe mit Karotten",
        "Zum Frühstück 2 Scheiben Brot mit Käse",
        "Haferflocken mit Milch und einer Banane",
        "Nudeln mit Tomatensoße"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Essen sagen oder schreiben") },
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
            // Erklärung in einfacher Sprache
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Ganz einfach: Sag oder schreib, was du gegessen hast.",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Ich erkenne deine Zutaten und Mengen automatisch. Wenn etwas unklar ist (z. B. Brotsorte oder Nudelsorte), frage ich kurz mit großen Buttons nach.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Echte Sprachaufnahme (Aufnehmen -> Stoppen & direkt an KI senden) + Offline-System-Diktat
            item {
                if (isRecording) {
                    val mins = recordingSeconds / 60
                    val secs = recordingSeconds % 60
                    val timeLabel = "%d:%02d".format(mins, secs)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        border = cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "● Aufnahme läuft ($timeLabel) – sprich einfach frei drauflos!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Kein Zeitlimit: Du kannst in Ruhe Pausen machen. Drücke danach einfach auf „Stoppen & an KI senden“.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Button(
                                onClick = { stopAndSendAudio() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp)
                                    .semantics {
                                        contentDescription = "Aufnahme stoppen und direkt an die KI senden"
                                    }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Stoppen & an KI senden",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    isRecording = false
                                    audioRecorder.cancel()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Aufnahme abbrechen")
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    startAudioRecording()
                                } else {
                                    recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            enabled = !isAnalyzingVoice,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .semantics {
                                    contentDescription = "Sprachaufnahme starten. Sprich frei, was du gegessen hast, und drücke danach auf Stoppen und an KI senden."
                                }
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Sprachaufnahme starten (KI hört zu)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                onStopSpeaking()
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "de-DE")
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Sag einfach, was du gegessen hast…")
                                }
                                runCatching {
                                    speechLauncher.launch(intent)
                                }.onFailure {
                                    voiceError = "Auf diesem Gerät ist keine Sprach-App aktiv. Du kannst die Sprachaufnahme oben nutzen oder unten eintippen."
                                }
                            },
                            enabled = !isAnalyzingVoice,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Oder Offline-System-Diktat (ohne KI-Key)")
                        }
                    }
                }
            }

            if (isAnalyzingVoice) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        border = cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Text(
                                text = "KI hört deine Sprachaufnahme an und erkennt alle Zutaten…",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (voiceError != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        Text(
                            text = voiceError!!,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Textfeld in einfacher Sprache + Erkennen-Button
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        label = { Text("Was hast du gegessen? (einfache Sprache)") },
                        placeholder = { Text("z. B. 2 Scheiben Brot mit Käse und ein Apfel") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FilledTonalButton(
                        onClick = { analyzeInput(inputText, speakAfter = false) },
                        enabled = inputText.trim().length >= 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .semantics {
                                contentDescription = "Eingegebenes Essen automatisch erkennen und prüfen"
                            }
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Automatisch erkennen & prüfen", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Beispiele zum schnellen Ausprobieren (solange noch nichts ausgewertet)
            if (parsed == null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Beispiele zum Antippen:",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            examples.forEach { ex ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        inputText = ex
                                        analyzeInput(ex, speakAfter = false)
                                    },
                                    label = { Text(ex) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Auswertungs-Ergebnis
            val currentParsed = parsed
            if (currentParsed != null) {
                // Zusammenfassung + Vorlesen-Button
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        border = cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = currentParsed.spokenSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            OutlinedButton(
                                onClick = {
                                    if (isSpeaking) onStopSpeaking() else onSpeakText(currentParsed.spokenSummary)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (isSpeaking) "Vorlesen stoppen" else "Ergebnis & Fragen vorlesen")
                            }
                        }
                    }
                }

                // Tageszeit (automatisch erkannt, anpassbar)
                item {
                    Text(
                        text = "Tageszeit",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MealType.entries.forEach { type ->
                            val isSelected = chosenMealType == type
                            FilterChip(
                                selected = isSelected,
                                onClick = { chosenMealType = type },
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

                // Direkt erkannte Zutaten (antippbar zum Ein-/Ausschalten)
                if (currentParsed.recognizedIngredients.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Automatisch erkannt (antippen zum Ändern)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                currentParsed.recognizedIngredients.forEach { ing ->
                                    val isSelected = ing.name in selectedIngredientNames
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedIngredientNames = if (isSelected) {
                                                selectedIngredientNames - ing.name
                                            } else {
                                                selectedIngredientNames + ing.name
                                            }
                                        },
                                        label = { Text("${ing.name} (${ing.grams.roundToInt()} g)") },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .semantics {
                                                stateDescription = if (isSelected) "Ausgewählt" else "Abgewählt"
                                            }
                                    )
                                }
                            }
                        }
                    }
                }

                // Gezielte einfache Rückfragen der App
                if (currentParsed.followUpQuestions.isNotEmpty()) {
                    item {
                        Text(
                            text = "Kurze Rückfragen, damit alles ehrlich stimmt",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                    }

                    currentParsed.followUpQuestions.forEachIndexed { idx, q ->
                        item(key = q.id) {
                            val chosen = questionAnswers[q.id].orEmpty()
                            Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "${idx + 1}. ${q.question}" + if (q.required) " (wichtig)" else " (freiwillig)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                    Text(
                                        text = q.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        q.options.forEach { opt ->
                                            val isSelected = chosen.any { it.label == opt.label }
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    questionAnswers[q.id] = if (q.multiSelect) {
                                                        if (opt.catalogName == null) {
                                                            listOf(opt)
                                                        } else if (isSelected) {
                                                            chosen.filterNot { it.label == opt.label }
                                                        } else {
                                                            chosen.filterNot { it.catalogName == null } + opt
                                                        }
                                                    } else {
                                                        if (isSelected) emptyList() else listOf(opt)
                                                    }
                                                },
                                                label = { Text(opt.label) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .semantics {
                                                        stateDescription = if (isSelected) "Ausgewählt" else "Nicht ausgewählt"
                                                    }
                                            )
                                        }
                                    }
                                    if (q.options.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = {
                                                val fallbackOpt = q.options.firstOrNull { it.catalogName != null } ?: q.options.first()
                                                questionAnswers[q.id] = listOf(fallbackOpt)
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text("Weiß nicht (Normal annehmen)")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Selber gemacht vs. Gekauft / Restaurant (ohne Nachschauen per 1 Tipp)
                item {
                    Card(modifier = Modifier.fillMaxWidth(), border = cardBorder) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "War das selber gemacht oder gekauft?",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                text = preparationOrigin.shortHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PreparationOrigin.entries.forEach { origin ->
                                    val isSelected = preparationOrigin == origin
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { preparationOrigin = origin },
                                        label = { Text(origin.label) },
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
                }

                // Plausibilitäts-Hinweise (Anti-Austricks-Schutz gilt auch bei Spracheingabe!)
                if (portionWarnings.isNotEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            border = cardBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                portionWarnings.forEach { warn ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(warn, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }

                // Per Sprachaufnahme oder Text direkt korrigieren / ergänzen
                item {
                    val currentSummary = combinedIngredients.joinToString(", ") {
                        "${it.name} (${it.grams.roundToInt()} g)"
                    }.ifBlank { currentParsed.suggestedTitle }

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isRecordingCorrection) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (highContrast) 1f else 0.55f)
                        ),
                        border = cardBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Mit Sprache bearbeiten / korrigieren",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                text = "Passt etwas noch nicht? Sag einfach z. B. „Mach daraus Vollkornnudeln, nimm den Käse weg und tu noch einen Apfel dazu“.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (isRecordingCorrection) {
                                val mins = recordingSeconds / 60
                                val secs = recordingSeconds % 60
                                val timeLabel = "%d:%02d".format(mins, secs)
                                Text(
                                    text = "● Korrektur-Aufnahme läuft ($timeLabel)…",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                                )
                                Button(
                                    onClick = {
                                        stopAndSendCorrectionAudio(currentParsed.suggestedTitle, currentSummary)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Stoppen & Korrektur senden", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        isRecordingCorrection = false
                                        audioRecorder.cancel()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Korrektur-Aufnahme abbrechen")
                                }
                            } else {
                                Button(
                                    onClick = {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) {
                                            startAudioRecording(forCorrection = true)
                                        } else {
                                            pendingCorrectionRecord = true
                                            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    enabled = !isAnalyzingVoice && !isRecording,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 54.dp)
                                ) {
                                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Korrektur einsprechen (Aufnahme)", fontWeight = FontWeight.Bold)
                                }
                                OutlinedTextField(
                                    value = correctionText,
                                    onValueChange = { correctionText = it },
                                    label = { Text("Oder Korrektur eintippen") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = {
                                        if (correctionText.isNotBlank()) {
                                            voiceError = null
                                            isAnalyzingVoice = true
                                            onRefineVoiceText(
                                                currentParsed.suggestedTitle,
                                                currentSummary,
                                                correctionText.trim()
                                            ) { result, usedModel, err ->
                                                applyRefinedResult(result, usedModel, err)
                                            }
                                        }
                                    },
                                    enabled = correctionText.isNotBlank() && !isAnalyzingVoice && !isRecording,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Text-Korrektur anwenden")
                                }
                            }
                        }
                    }
                }

                // Live-Nährwerte aus echten Zutaten
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        border = cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                liveRegion = LiveRegionMode.Polite
                                contentDescription = "Berechnet aus ${combinedIngredients.size} echten Zutaten: ${previewTotals.calories.roundToInt()} Kilokalorien, ${OptimalCheckEngine.formatVal(previewTotals.fiber)} Gramm Ballaststoffe, ${OptimalCheckEngine.formatVal(previewTotals.protein)} Gramm Eiweiß."
                            }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Exakt aus ${combinedIngredients.size} Zutaten berechnet:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${previewTotals.calories.roundToInt()} kcal · ${OptimalCheckEngine.formatVal(previewTotals.fiber)} g Ballaststoffe · ${OptimalCheckEngine.formatVal(previewTotals.protein)} g Eiweiß",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            if (openRequiredQuestions.isNotEmpty()) {
                                Text(
                                    text = "Bitte beantworte noch ${openRequiredQuestions.size} kurze Rückfrage(n) oben.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                // Speichern oder im Editor verfeinern
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onStopSpeaking()
                                onSaveDirectly(currentParsed.suggestedTitle, chosenMealType, combinedIngredients)
                            },
                            enabled = combinedIngredients.isNotEmpty() && openRequiredQuestions.isEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Direkt speichern (${chosenMealType.label})", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                onStopSpeaking()
                                onOpenInEditor(currentParsed.suggestedTitle, chosenMealType, combinedIngredients)
                            },
                            enabled = combinedIngredients.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Mengen & Zutaten im Editor anpassen")
                        }

                        if (combinedIngredients.isEmpty() && currentParsed.followUpQuestions.isEmpty()) {
                            OutlinedButton(
                                onClick = onOpenDishWizard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Stattdessen 1-Tipp-Gerichts-Assistent öffnen")
                            }
                        }
                    }
                }
            }
        }
    }
}
