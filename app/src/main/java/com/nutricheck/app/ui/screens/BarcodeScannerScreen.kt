package com.nutricheck.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.domain.PlausibilityChecker
import com.nutricheck.app.ui.theme.LocalHighContrast
import java.util.concurrent.Executors
import kotlin.math.roundToInt

@OptIn(ExperimentalGetImage::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BarcodeScannerScreen(
    onBack: () -> Unit,
    onLookupBarcode: (String, (FoodCatalogEntity?) -> Unit) -> Unit,
    onSupplementFiber: (FoodCatalogEntity, Double, (FoodCatalogEntity) -> Unit) -> Unit,
    onConfirmProduct: (FoodCatalogEntity) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val highContrast = LocalHighContrast.current
    val cardBorder = if (highContrast) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var manualBarcode by remember { mutableStateOf("") }
    var isLookingUp by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("Halte einen Barcode vor die Kamera oder gib die Nummer unten ein.") }
    var scannedProduct by remember { mutableStateOf<FoodCatalogEntity?>(null) }
    var showMissingFiberDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            statusMessage = "Kamerazugriff nicht erteilt. Du kannst die Barcode-Nummer unten manuell eintippen."
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun handleBarcodeCode(code: String) {
        if (isLookingUp) return
        isLookingUp = true
        playScanBeepAndVibrate(context)
        statusMessage = "Barcode $code erkannt – lade Nährwerte von Open Food Facts…"
        onLookupBarcode(code) { item ->
            isLookingUp = false
            if (item != null) {
                scannedProduct = item
                val kcal = item.calPer100g.roundToInt()
                val fiber = OptimalCheckEngine.formatVal(item.fiberPer100g)
                statusMessage = if (item.fiberKnown) {
                    "Produkt gefunden: ${item.name}. Pro 100 Gramm: $kcal Kilokalorien, $fiber Gramm Ballaststoffe."
                } else {
                    "Produkt gefunden: ${item.name}. Pro 100 Gramm: $kcal Kilokalorien. Hinweis: Ballaststoffe fehlen bei Open Food Facts – du kannst sie von der Packung ergänzen."
                }
                if (!item.fiberKnown) {
                    showMissingFiberDialog = true
                }
            } else {
                scannedProduct = null
                statusMessage = "Barcode $code wurde bei Open Food Facts nicht gefunden. Du kannst erneut scannen oder das Lebensmittel im Editor anlegen."
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Barcode scannen (kostenlos)") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sofortige TalkBack-LiveRegion für Produktname, Kalorien & Ballaststoffe
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Assertive
                        contentDescription = statusMessage
                    },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                border = cardBorder
            ) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(12.dp)
                )
            }

            // Gefundenes Produkt direkt barrierefrei prüfen & übernehmen
            scannedProduct?.let { product ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    border = cardBorder
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Pro 100 g: ${product.calPer100g.roundToInt()} kcal · ${OptimalCheckEngine.formatVal(product.fiberPer100g)} g Ballaststoffe · ${OptimalCheckEngine.formatVal(product.proteinPer100g)} g Eiweiß · ${OptimalCheckEngine.formatVal(product.sugarPer100g)} g Zucker",
                            style = MaterialTheme.typography.bodySmall
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onConfirmProduct(product) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Produkt übernehmen")
                            }
                            if (!product.fiberKnown) {
                                OutlinedButton(
                                    onClick = { showMissingFiberDialog = true },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Ballaststoffe ergänzen")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    scannedProduct = null
                                    statusMessage = "Bereit für den nächsten Barcode."
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Neu scannen")
                            }
                        }
                    }
                }
            }

            if (hasCameraPermission && scannedProduct == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val executor = remember { Executors.newSingleThreadExecutor() }
                    DisposableEffect(Unit) {
                        onDispose { executor.shutdown() }
                    }
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val providerFuture = ProcessCameraProvider.getInstance(ctx)
                            providerFuture.addListener({
                                val provider = providerFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                val scanner = BarcodeScanning.getClient()
                                val analysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                analysis.setAnalyzer(executor) { imageProxy ->
                                    val mediaImage = imageProxy.image
                                    if (mediaImage != null && !isLookingUp && scannedProduct == null) {
                                        val inputImage = InputImage.fromMediaImage(
                                            mediaImage,
                                            imageProxy.imageInfo.rotationDegrees
                                        )
                                        scanner.process(inputImage)
                                            .addOnSuccessListener { barcodes ->
                                                val code = barcodes.firstOrNull()?.rawValue
                                                if (!code.isNullOrBlank() && !isLookingUp && scannedProduct == null) {
                                                    previewView.post { handleBarcodeCode(code) }
                                                }
                                            }
                                            .addOnCompleteListener { imageProxy.close() }
                                    } else {
                                        imageProxy.close()
                                    }
                                }
                                runCatching {
                                    provider.unbindAll()
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        analysis
                                    )
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        }
                    )
                    if (isLookingUp) {
                        CircularProgressIndicator()
                    }
                }
            } else {
                Spacer(Modifier.height(8.dp))
            }

            // Barrierefreie manuelle Barcode-Eingabe als Alternative
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = manualBarcode,
                    onValueChange = { manualBarcode = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Barcode-Nummer (EAN)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (manualBarcode.length >= 6 && !isLookingUp) {
                            handleBarcodeCode(manualBarcode)
                        }
                    },
                    enabled = manualBarcode.length >= 6 && !isLookingUp,
                    modifier = Modifier.heightIn(min = 52.dp)
                ) {
                    Text("Suchen")
                }
            }
        }
    }

    val missingTarget = scannedProduct
    if (showMissingFiberDialog && missingTarget != null) {
        MissingFiberSupplementDialog(
            product = missingTarget,
            onDismissKeepZero = { showMissingFiberDialog = false },
            onSaveFiber = { fiberVal ->
                onSupplementFiber(missingTarget, fiberVal) { updated ->
                    scannedProduct = updated
                    statusMessage = "Ergänzt: ${updated.name}, ${updated.calPer100g.roundToInt()} kcal und ${OptimalCheckEngine.formatVal(updated.fiberPer100g)} Gramm Ballaststoffe pro 100 Gramm."
                    showMissingFiberDialog = false
                }
            }
        )
    }
}

@Composable
private fun MissingFiberSupplementDialog(
    product: FoodCatalogEntity,
    onDismissKeepZero: () -> Unit,
    onSaveFiber: (Double) -> Unit
) {
    var fiberText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismissKeepZero,
        title = { Text("Ballaststoffe von der Packung ergänzen?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Für „${product.name}“ sind bei Open Food Facts leider keine Ballaststoffe hinterlegt. Falls auf der Verpackung ein Wert pro 100 g steht, kannst du ihn hier direkt ergänzen:",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = fiberText,
                    onValueChange = {
                        fiberText = it
                        errorMsg = null
                    },
                    label = { Text("Ballaststoffe pro 100 g (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = fiberText.replace(",", ".").toDoubleOrNull()
                    if (value == null || value < 0.0 || value > 60.0) {
                        errorMsg = "Bitte einen realistischen Wert zwischen 0 und 60 g pro 100 g eingeben."
                        return@Button
                    }
                    val testProfile = product.per100gProfile().copy(fiber = value)
                    val check = PlausibilityChecker.validateCustomFoodPer100g(testProfile)
                    val massError = check.blockingErrors.firstOrNull { it.contains("Ballaststoffe") || it.contains("100 g Lebensmittel") }
                    if (massError != null) {
                        errorMsg = massError
                    } else {
                        onSaveFiber(value)
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Speichern")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismissKeepZero,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Später / 0 g behalten")
            }
        }
    )
}

private fun playScanBeepAndVibrate(context: Context) {
    // Akustischer Signalton
    runCatching {
        val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
        toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 160)
    }
    // Haptisches Vibrations-Feedback
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(90, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            vibrator?.vibrate(VibrationEffect.createOneShot(90, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }
}
