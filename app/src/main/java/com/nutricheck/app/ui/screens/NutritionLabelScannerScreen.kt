package com.nutricheck.app.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.nutricheck.app.domain.NutritionLabelScanResult
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.ui.theme.LocalHighContrast
import java.io.File
import kotlin.math.roundToInt

/**
 * Barrierefreier Nährwerttabellen-Scanner:
 * Fotografiert die Rückseite einer Verpackung, liest Kalorien, Ballaststoffe, Eiweiß,
 * Kohlenhydrate, Zucker, Fett und Salz per KI ab und liest das Ergebnis direkt vor.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NutritionLabelScannerScreen(
    isSpeaking: Boolean,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onScanPhoto: (Uri, String?, (NutritionLabelScanResult?, String?) -> Unit) -> Unit,
    onUseResultInEditor: (NutritionLabelScanResult) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val highContrast = LocalHighContrast.current
    val cardBorder = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null

    var photoPath by remember { mutableStateOf<String?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var scanResult by remember { mutableStateOf<NutritionLabelScanResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var pendingFile by remember { mutableStateOf<File?>(null) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }

    fun triggerScan(uri: Uri, savedPath: String?) {
        photoPath = savedPath
        isScanning = true
        scanResult = null
        errorMsg = null
        onScanPhoto(uri, savedPath) { res, err ->
            isScanning = false
            scanResult = res
            errorMsg = err
            if (res != null) {
                onSpeakText(res.spokenSummary)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingUri
        val file = pendingFile
        if (success && uri != null && file != null) {
            triggerScan(uri, file.absolutePath)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = copyLabelPhotoInternal(context, uri)
            triggerScan(uri, savedPath)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nährwerttabelle fotografieren") },
                navigationIcon = {
                    IconButton(onClick = {
                        onStopSpeaking()
                        onBack()
                    }, modifier = Modifier.size(48.dp)) {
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
                    text = "Fotografiere die Nährwerttabelle auf der Rückseite einer Verpackung. Die KI liest alle Werte (inkl. Ballaststoffe) exakt ab und liest sie dir direkt vor.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val dir = File(context.filesDir, "meal_photos").apply { mkdirs() }
                            val file = File(dir, "label_${System.currentTimeMillis()}.jpg")
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            pendingFile = file
                            pendingUri = uri
                            cameraLauncher.launch(uri)
                        },
                        enabled = !isScanning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Nährwerttabelle jetzt fotografieren")
                    }

                    OutlinedButton(
                        onClick = {
                            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !isScanning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Foto aus Galerie wählen")
                    }
                }
            }

            if (photoPath != null) {
                item {
                    AsyncImage(
                        model = photoPath,
                        contentDescription = "Fotografierte Nährwerttabelle",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                    )
                }
            }

            if (isScanning) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Text("Nährwerttabelle wird per KI gelesen…")
                    }
                }
            }

            errorMsg?.let { err ->
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        Text(
                            text = err,
                            modifier = Modifier.padding(14.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            scanResult?.let { res ->
                item {
                    val p = res.per100g
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                liveRegion = LiveRegionMode.Polite
                                contentDescription = res.spokenSummary
                            },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        border = cardBorder
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "${res.productName} (KI: ${res.usedModel})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text("Werte pro 100 g / 100 ml:", style = MaterialTheme.typography.labelLarge)
                            Text("Kalorien: ${p.calories.roundToInt()} kcal", fontWeight = FontWeight.Bold)
                            Text("Ballaststoffe: ${OptimalCheckEngine.formatVal(p.fiber)} g", fontWeight = FontWeight.Bold)
                            Text("Eiweiß: ${OptimalCheckEngine.formatVal(p.protein)} g · Kohlenhydrate: ${OptimalCheckEngine.formatVal(p.carbs)} g (Zucker: ${OptimalCheckEngine.formatVal(p.sugar)} g)")
                            Text("Fett: ${OptimalCheckEngine.formatVal(p.fat)} g (gesättigt: ${OptimalCheckEngine.formatVal(p.saturatedFat)} g) · Salz: ${OptimalCheckEngine.formatVal(p.salt)} g")
                            if (res.plausibilityWarnings.isNotEmpty()) {
                                res.plausibilityWarnings.forEach { w ->
                                    Text("Hinweis: $w", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (isSpeaking) onStopSpeaking() else onSpeakText(res.spokenSummary)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (isSpeaking) "Vorlesen stoppen" else "Nährwerte nochmal vorlesen")
                        }

                        Button(
                            onClick = {
                                onStopSpeaking()
                                onUseResultInEditor(res)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Als Zutat übernehmen & Menge wählen")
                        }
                    }
                }
            }
        }
    }
}

private fun copyLabelPhotoInternal(context: Context, uri: Uri): String? = runCatching {
    val dir = File(context.filesDir, "meal_photos").apply { mkdirs() }
    val dest = File(dir, "label_${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(uri)?.use { input ->
        dest.outputStream().use { output -> input.copyTo(output) }
    }
    dest.absolutePath
}.getOrNull()
