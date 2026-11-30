package com.nutricheck.app.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.nutricheck.app.data.FoodCatalogSeed
import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.data.local.MealWithIngredients
import com.nutricheck.app.domain.DishQuestionTemplates
import com.nutricheck.app.domain.DishTemplate
import com.nutricheck.app.domain.FoodLabelMapper
import com.nutricheck.app.domain.GeminiExtrasParser
import com.nutricheck.app.domain.GeminiPhotoParser
import com.nutricheck.app.domain.NutritionLabelScanResult
import com.nutricheck.app.domain.OptimalCheckEngine
import com.nutricheck.app.domain.ParsedMealInput
import com.nutricheck.app.domain.SmartPhotoClarifier
import com.nutricheck.app.domain.SmartPhotoPlan
import com.nutricheck.app.domain.StructuredGeminiPhotoResult
import com.nutricheck.app.model.DailyTargets
import com.nutricheck.app.model.MealType
import com.nutricheck.app.model.NutrientProfile
import com.nutricheck.app.model.OptimalReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * 100 % kostenlose Open Food Facts API (kein API-Key, kein Abo).
 * Prüft automatisch, ob wichtige Angaben wie Ballaststoffe fehlen (fiberKnown).
 */
class OpenFoodFactsClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun fetchByBarcode(barcode: String): FoodCatalogEntity? = withContext(Dispatchers.IO) {
        val url = "https://world.openfoodfacts.org/api/v2/product/$barcode.json"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "NutriCheck-Android/2.0 (free open-source nutrition tracker)")
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                val root = JSONObject(body)
                if (root.optInt("status", 0) != 1) return@use null
                val p = root.optJSONObject("product") ?: return@use null
                parseProductJson(p, barcode)
            }
        }.getOrNull()
    }

    suspend fun searchGermanProducts(query: String): List<FoodCatalogEntity> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://de.openfoodfacts.org/cgi/search.pl?search_terms=$encoded&search_simple=1&action=process&json=1&page_size=14"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "NutriCheck-Android/2.0 (free open-source nutrition tracker)")
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string() ?: return@use emptyList()
                val root = JSONObject(body)
                val products = root.optJSONArray("products") ?: return@use emptyList()
                val out = mutableListOf<FoodCatalogEntity>()
                for (i in 0 until products.length()) {
                    val p = products.optJSONObject(i) ?: continue
                    val parsed = parseProductJson(p, p.optString("code").ifBlank { null })
                    if (parsed != null) out.add(parsed)
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    internal fun parseProductJson(p: JSONObject, barcode: String?): FoodCatalogEntity? {
        val rawName = p.optString("product_name_de").ifBlank { p.optString("product_name") }.trim()
        if (rawName.isBlank()) return null
        val brand = p.optString("brands").split(",").firstOrNull()?.trim().orEmpty()
        val displayName = if (brand.isNotBlank() && !rawName.contains(brand, ignoreCase = true)) {
            "$rawName ($brand)"
        } else {
            rawName
        }
        val n = p.optJSONObject("nutriments") ?: return null
        val rawKcal = n.optDouble("energy-kcal_100g", Double.NaN).takeIf { !it.isNaN() }
            ?: (n.optDouble("energy_100g", Double.NaN).takeIf { !it.isNaN() }?.div(4.184) ?: Double.NaN)
        val protein = n.optDouble("proteins_100g", 0.0).safeNonNegative().coerceAtMost(100.0)
        val carbs = n.optDouble("carbohydrates_100g", 0.0).safeNonNegative().coerceAtMost(100.0)
        val fat = n.optDouble("fat_100g", 0.0).safeNonNegative().coerceAtMost(100.0)
        val satFat = n.optDouble("saturated-fat_100g", 0.0).safeNonNegative().coerceAtMost(fat)

        val hasFiberField = (n.has("fiber_100g") && !n.isNull("fiber_100g") && !n.optDouble("fiber_100g", Double.NaN).isNaN())
        val fiber = if (hasFiberField) n.optDouble("fiber_100g", 0.0).safeNonNegative().coerceAtMost(60.0) else 0.0
        val kcal = com.nutricheck.app.domain.PlausibilityChecker.sanitizePer100gCalories(
            rawKcal = rawKcal,
            protein = protein,
            carbs = carbs,
            fat = fat,
            fiber = fiber
        )

        val sugar = n.optDouble("sugars_100g", 0.0).safeNonNegative().coerceAtMost(carbs)
        val saltRaw = n.optDouble("salt_100g", Double.NaN)
        val salt = if (!saltRaw.isNaN()) {
            saltRaw.safeNonNegative().coerceAtMost(100.0)
        } else {
            (n.optDouble("sodium_100g", 0.0).safeNonNegative() * 2.5).coerceAtMost(100.0)
        }
        val vitC = (n.optDouble("vitamin-c_100g", 0.0).safeNonNegative() * 1000.0) // g -> mg
        val vitD = (n.optDouble("vitamin-d_100g", 0.0).safeNonNegative() * 1_000_000.0) // g -> µg
        val vitB12 = (n.optDouble("vitamin-b12_100g", 0.0).safeNonNegative() * 1_000_000.0) // g -> µg
        val folateRaw = n.optDouble("vitamin-b9_100g", Double.NaN).takeIf { !it.isNaN() }
            ?: n.optDouble("folates_100g", 0.0)
        val folate = (folateRaw.safeNonNegative() * 1_000_000.0) // g -> µg
        val iron = (n.optDouble("iron_100g", 0.0).safeNonNegative() * 1000.0)
        val calcium = (n.optDouble("calcium_100g", 0.0).safeNonNegative() * 1000.0)
        val magnesium = (n.optDouble("magnesium_100g", 0.0).safeNonNegative() * 1000.0)
        val potassium = (n.optDouble("potassium_100g", 0.0).safeNonNegative() * 1000.0)

        return FoodCatalogEntity(
            name = displayName,
            category = "Gescannt / Open Food Facts",
            barcode = barcode,
            defaultPortionGrams = 100.0,
            calPer100g = kcal.safeNonNegative(),
            proteinPer100g = protein,
            carbsPer100g = carbs,
            fatPer100g = fat,
            satFatPer100g = satFat,
            fiberPer100g = fiber,
            sugarPer100g = sugar,
            saltPer100g = salt,
            vitCPer100g = vitC,
            vitDPer100g = vitD,
            vitB12Per100g = vitB12,
            folatePer100g = folate,
            ironPer100g = iron,
            calciumPer100g = calcium,
            magnesiumPer100g = magnesium,
            potassiumPer100g = potassium,
            fiberKnown = hasFiberField
        )
    }

    private fun Double.safeNonNegative(): Double = if (this.isNaN() || this.isInfinite() || this < 0.0) 0.0 else this
}

data class PhotoAnalysisResult(
    val detectedLabels: List<String>,
    val germanLabels: List<String>,
    val suggestedTemplates: List<DishTemplate>,
    val suggestedCatalogItems: List<FoodCatalogEntity> = emptyList(),
    val aiHint: String? = null,
    val structuredAiResult: StructuredGeminiPhotoResult? = null,
    val smartPlan: SmartPhotoPlan? = null,
    val usedModel: String? = null,
    val aiFallbackNote: String? = null
)

data class GeminiEndpoint(
    val modelName: String,
    val url: String
)

object GeminiEndpointResolver {
    // Aktuelle 2026er Flash-Modelle (beste Qualität + hohe Free-Limits) zuerst
    val preferredModels: List<String> = listOf(
        "gemini-3.8-flash",
        "gemini-3.5-flash-lite",
        "gemini-3-flash-preview",
        "gemini-2.5-flash",
        "gemini-4-hydrogen",
        "gemini-2.5-flash-lite"
    )

    @Volatile
    private var cachedWorkingKeyHash: Int = 0
    @Volatile
    private var cachedWorkingEndpoint: GeminiEndpoint? = null

    fun rememberWorking(apiKey: String, endpoint: GeminiEndpoint) {
        cachedWorkingKeyHash = apiKey.trim().hashCode()
        cachedWorkingEndpoint = endpoint
    }

    fun resolveEndpoints(apiKey: String): List<GeminiEndpoint> {
        val trimmed = apiKey.trim()
        if (trimmed.isBlank()) return emptyList()
        val encodedKey = URLEncoder.encode(trimmed, "UTF-8")
        val baseList = if (trimmed.startsWith("AQ.")) {
            // AQ.-Keys: zuerst Vertex AI Express Mode, dann AI Studio als Fallback
            preferredModels.map { m ->
                GeminiEndpoint(m, "https://aiplatform.googleapis.com/v1/publishers/google/models/$m:generateContent?key=$encodedKey")
            } + preferredModels.take(4).map { m ->
                GeminiEndpoint(m, "https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent?key=$encodedKey")
            }
        } else {
            preferredModels.map { m ->
                GeminiEndpoint(
                    modelName = m,
                    url = "https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent?key=$encodedKey"
                )
            }
        }
        val cached = cachedWorkingEndpoint
        return if (cached != null && cachedWorkingKeyHash == trimmed.hashCode()) {
            listOf(cached) + baseList.filterNot { it.url == cached.url }
        } else {
            baseList
        }
    }
}

/**
 * Foto-Analyse:
 * - Wenn ein API-Key hinterlegt ist, laufen Bilderkennung UND gezielte Rückfragen direkt über
 *   das beste Gemini-Modell mit hohem Free-Limit (gemini-2.5-flash -> gemini-2.5-flash-lite -> gemini-2.0-flash).
 * - Ohne Key oder ohne Internet springt automatisch die 100 % kostenlose Offline-Erkennung (ML Kit) ein.
 */
class PhotoFoodAnalyzer(
    private val context: Context,
    private val offClient: OpenFoodFactsClient = OpenFoodFactsClient()
) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun analyzePhoto(
        uri: Uri,
        optionalGeminiKey: String,
        catalog: List<FoodCatalogEntity> = FoodCatalogSeed.items,
        localFilePath: String? = null
    ): PhotoAnalysisResult {
        val effectiveCatalog = if (catalog.isNotEmpty()) catalog else FoodCatalogSeed.items
        val trimmedKey = optionalGeminiKey.trim()

        // 1. KI-Priorität: Wenn ein Key hinterlegt ist, zuerst direkt über Gemini erkennen & nachfragen!
        if (trimmedKey.isNotBlank()) {
            val (modelUsed, rawGemini, errorMsg) = runOptionalGeminiFreeStructured(uri, localFilePath, trimmedKey)
            if (rawGemini != null) {
                val parsedRaw = GeminiPhotoParser.parseStructuredResponse(rawGemini, effectiveCatalog)
                val structuredResult = parsedRaw?.let { enrichUnknownIngredientsFromInternet(it, effectiveCatalog) }
                if (structuredResult != null) {
                    val aiTpl = DishQuestionTemplates.findById(structuredResult.templateId)
                    val orderedTemplates = if (aiTpl != null) {
                        listOf(aiTpl) + DishQuestionTemplates.allTemplates.filterNot { it.id == aiTpl.id }
                    } else {
                        DishQuestionTemplates.allTemplates
                    }
                    val smartPlan = SmartPhotoClarifier.buildPlan(
                        rawLabels = emptyList(),
                        germanLabels = listOf(structuredResult.dishName),
                        structuredAiResult = structuredResult,
                        catalog = effectiveCatalog
                    )
                    return PhotoAnalysisResult(
                        detectedLabels = emptyList(),
                        germanLabels = listOf(structuredResult.dishName),
                        suggestedTemplates = orderedTemplates,
                        suggestedCatalogItems = structuredResult.recognizedIngredients.mapNotNull { it.matchedCatalogItem },
                        aiHint = structuredResult.confidenceNote,
                        structuredAiResult = structuredResult,
                        smartPlan = smartPlan,
                        usedModel = modelUsed
                    )
                }
            }
            // Fallback auf Offline-Erkennung mit klarem Hinweis, falls KI nicht erreichbar war
            val rawLabels = runOnDeviceLabeling(uri)
            val mapped = FoodLabelMapper.mapLabels(rawLabels, effectiveCatalog)
            val smartPlan = SmartPhotoClarifier.buildPlan(rawLabels, mapped.germanLabels, null, effectiveCatalog)
            val fallbackReason = errorMsg ?: if (rawGemini != null) {
                "KI-Antwort hatte ein unerwartetes Format – Offline-Erkennung genutzt."
            } else {
                "KI war gerade nicht erreichbar – Offline-Erkennung genutzt."
            }
            return PhotoAnalysisResult(
                detectedLabels = rawLabels,
                germanLabels = mapped.germanLabels,
                suggestedTemplates = mapped.suggestedTemplates,
                suggestedCatalogItems = mapped.suggestedCatalogItems,
                smartPlan = smartPlan,
                usedModel = null,
                aiFallbackNote = fallbackReason
            )
        }

        // 2. Ohne API-Key: 100 % kostenlose Offline-Erkennung auf dem Gerät
        val rawLabels = runOnDeviceLabeling(uri)
        val mapped = FoodLabelMapper.mapLabels(rawLabels, effectiveCatalog)
        val smartPlan = SmartPhotoClarifier.buildPlan(
            rawLabels = rawLabels,
            germanLabels = mapped.germanLabels,
            structuredAiResult = null,
            catalog = effectiveCatalog
        )

        return PhotoAnalysisResult(
            detectedLabels = rawLabels,
            germanLabels = mapped.germanLabels,
            suggestedTemplates = mapped.suggestedTemplates,
            suggestedCatalogItems = mapped.suggestedCatalogItems,
            smartPlan = smartPlan,
            usedModel = null
        )
    }

    private suspend fun runOnDeviceLabeling(uri: Uri): List<String> = suspendCancellableCoroutine { cont ->
        runCatching {
            val image = InputImage.fromFilePath(context, uri)
            val labeler = ImageLabeling.getClient(
                ImageLabelerOptions.Builder().setConfidenceThreshold(0.50f).build()
            )
            labeler.process(image)
                .addOnSuccessListener { results ->
                    if (cont.isActive) cont.resume(results.map { it.text })
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(emptyList())
                }
        }.onFailure {
            if (cont.isActive) cont.resume(emptyList())
        }
    }

    private fun discoverDynamicAiStudioEndpoints(apiKey: String): List<GeminiEndpoint> = runCatching {
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models?key=$encodedKey")
            .header("x-goog-api-key", apiKey)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList()
            val arr = JSONObject(resp.body?.string() ?: return@use emptyList()).optJSONArray("models")
                ?: return@use emptyList()
            val candidates = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val methods = obj.optJSONArray("supportedGenerationMethods")?.toString().orEmpty()
                if (!methods.contains("generateContent")) continue
                val name = obj.optString("name").removePrefix("models/").trim()
                if (name.contains("gemini", ignoreCase = true) && !name.contains("embedding", ignoreCase = true)) {
                    candidates.add(name)
                }
            }
            // Flash-Modelle bevorzugen, neueste zuerst
            val sorted = candidates.sortedByDescending { n ->
                val isFlash = if (n.contains("flash", ignoreCase = true)) 1 else 0
                "$isFlash-$n"
            }.take(4)
            sorted.map { m ->
                GeminiEndpoint(m, "https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent?key=$encodedKey")
            }
        }
    }.getOrDefault(emptyList())

    suspend fun testApiKey(apiKey: String): String = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        if (trimmed.isBlank()) return@withContext "Bitte zuerst einen API-Key eintragen."
        val endpoints = GeminiEndpointResolver.resolveEndpoints(trimmed)
        val bodyJson = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().put(JSONObject().put("text", "Antworte nur mit OK")))
                }
            ))
        }.toString()

        var lastErr = "Keine Verbindung zur KI möglich."
        val allToTry = endpoints + discoverDynamicAiStudioEndpoints(trimmed).filter { dyn ->
            endpoints.none { it.url == dyn.url }
        }
        for (ep in allToTry) {
            try {
                val req = Request.Builder()
                    .url(ep.url)
                    .header("x-goog-api-key", trimmed)
                    .post(bodyJson.toRequestBody("application/json".toMediaType()))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val respText = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        GeminiEndpointResolver.rememberWorking(trimmed, ep)
                        return@withContext "✓ Verbindung erfolgreich! Aktives KI-Modell: ${ep.modelName}"
                    }
                    val detail = runCatching {
                        JSONObject(respText).optJSONObject("error")?.optString("message").orEmpty()
                    }.getOrDefault("").take(120)
                    lastErr = "Fehler HTTP ${resp.code} (${ep.modelName})${if (detail.isNotBlank()) ": $detail" else ""}"
                }
            } catch (e: Exception) {
                lastErr = "Netzwerkfehler: ${e.localizedMessage ?: "Keine Internetverbindung"}"
            }
        }
        "KI-Test fehlgeschlagen ($lastErr)"
    }

    private fun loadCompressedJpegBytes(uri: Uri, localFilePath: String?, maxDim: Int = 1024): ByteArray? = runCatching {
        val rawBytes = if (!localFilePath.isNullOrBlank() && File(localFilePath).exists()) {
            File(localFilePath).readBytes()
        } else {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } ?: return@runCatching null
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@runCatching rawBytes

        var sample = 1
        while ((boundsOpts.outWidth / sample) > maxDim * 2 || (boundsOpts.outHeight / sample) > maxDim * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return@runCatching rawBytes
        val scaled = if (bmp.width > maxDim || bmp.height > maxDim) {
            val ratio = maxDim.toFloat() / maxOf(bmp.width, bmp.height).toFloat()
            val w = (bmp.width * ratio).toInt().coerceAtLeast(1)
            val h = (bmp.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bmp, w, h, true).also {
                if (it !== bmp) bmp.recycle()
            }
        } else {
            bmp
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        scaled.recycle()
        out.toByteArray()
    }.getOrNull()

    suspend fun parseVoiceMealWithAi(
        userText: String,
        apiKey: String,
        catalog: List<FoodCatalogEntity>,
        simpleLanguage: Boolean
    ): Pair<ParsedMealInput?, String?> = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        if (trimmed.isBlank()) return@withContext null to null
        val prompt = GeminiExtrasParser.buildVoiceMealPrompt(userText, simpleLanguage)
        val (model, text, err) = callGeminiText(prompt, trimmed, expectJson = true, enableWebSearch = true)
        if (text != null) {
            val parsed = GeminiExtrasParser.parseVoiceMealResponse(text, userText, catalog, simpleLanguage)
            if (parsed != null) return@withContext parsed to model
        }
        null to err
    }

    suspend fun parseVoiceAudioWithAi(
        audioFile: File,
        apiKey: String,
        catalog: List<FoodCatalogEntity>,
        simpleLanguage: Boolean
    ): Triple<ParsedMealInput?, String?, String?> = withContext(Dispatchers.IO) {
        try {
            val trimmed = apiKey.trim()
            if (trimmed.isBlank()) {
                return@withContext Triple(
                    null,
                    null,
                    "Für die direkte KI-Sprachaufnahme bitte zuerst im Profil deinen kostenlosen KI-API-Key eintragen (oder unten System-Diktat nutzen)."
                )
            }
            val prompt = GeminiExtrasParser.buildVoiceAudioMealPrompt(simpleLanguage)
            val (model, text, err) = runGeminiWithAudio(audioFile, trimmed, prompt)
            if (text != null) {
                val parsed = GeminiExtrasParser.parseVoiceMealResponse(text, "Sprachaufnahme", catalog, simpleLanguage)
                if (parsed != null) return@withContext Triple(parsed, model, null)
                return@withContext Triple(null, model, "Die Sprachaufnahme konnte nicht sicher ausgewertet werden – bitte kurz und deutlich wiederholen.")
            }
            Triple(null, null, err ?: "KI war gerade nicht erreichbar.")
        } finally {
            runCatching { audioFile.delete() }
        }
    }

    suspend fun refineVoiceAudioWithAi(
        audioFile: File,
        previousTitle: String,
        previousIngredientsSummary: String,
        apiKey: String,
        catalog: List<FoodCatalogEntity>,
        simpleLanguage: Boolean
    ): Triple<ParsedMealInput?, String?, String?> = withContext(Dispatchers.IO) {
        try {
            val trimmed = apiKey.trim()
            if (trimmed.isBlank()) {
                return@withContext Triple(
                    null,
                    null,
                    "Für die Sprach-Korrektur per Aufnahme bitte zuerst im Profil deinen kostenlosen KI-API-Key eintragen."
                )
            }
            val prompt = GeminiExtrasParser.buildVoiceAudioRefinementPrompt(
                previousTitle = previousTitle,
                previousIngredientsSummary = previousIngredientsSummary,
                simpleLanguage = simpleLanguage
            )
            val (model, text, err) = runGeminiWithAudio(audioFile, trimmed, prompt)
            if (text != null) {
                val parsed = GeminiExtrasParser.parseVoiceMealResponse(text, previousTitle, catalog, simpleLanguage)
                if (parsed != null) return@withContext Triple(parsed, model, null)
                return@withContext Triple(null, model, "Die Sprach-Korrektur konnte nicht sicher verstanden werden – bitte kurz wiederholen.")
            }
            Triple(null, null, err ?: "KI war gerade nicht erreichbar.")
        } finally {
            runCatching { audioFile.delete() }
        }
    }

    suspend fun refineVoiceTextWithAi(
        previousTitle: String,
        previousIngredientsSummary: String,
        correctionText: String,
        apiKey: String,
        catalog: List<FoodCatalogEntity>,
        simpleLanguage: Boolean
    ): Triple<ParsedMealInput?, String?, String?> = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        if (trimmed.isBlank()) {
            return@withContext Triple(
                null,
                null,
                "Für die automatische KI-Korrektur bitte zuerst im Profil deinen kostenlosen KI-API-Key eintragen."
            )
        }
        val prompt = GeminiExtrasParser.buildVoiceTextRefinementPrompt(
            previousTitle = previousTitle,
            previousIngredientsSummary = previousIngredientsSummary,
            correctionText = correctionText,
            simpleLanguage = simpleLanguage
        )
        val (model, text, err) = callGeminiText(prompt, trimmed, expectJson = true, enableWebSearch = true)
        if (text != null) {
            val parsed = GeminiExtrasParser.parseVoiceMealResponse(text, correctionText, catalog, simpleLanguage)
            if (parsed != null) return@withContext Triple(parsed, model, null)
        }
        Triple(null, null, err ?: "KI-Korrektur war gerade nicht erreichbar.")
    }

    suspend fun scanNutritionLabelPhoto(
        uri: Uri,
        localFilePath: String?,
        apiKey: String
    ): Pair<NutritionLabelScanResult?, String?> = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        if (trimmed.isBlank()) {
            return@withContext null to "Für das Abfotografieren von Nährwerttabellen bitte zuerst oben im Profil deinen kostenlosen KI-API-Key eintragen."
        }
        val (model, text, err) = runGeminiWithImage(uri, localFilePath, trimmed, GeminiExtrasParser.NUTRITION_LABEL_PROMPT)
        if (text != null && model != null) {
            val parsed = GeminiExtrasParser.parseNutritionLabelResponse(text, model)
            if (parsed != null) return@withContext parsed to null
            return@withContext null to "Nährwerttabelle konnte nicht klar erkannt werden – bitte etwas näher und schärfer fotografieren."
        }
        null to (err ?: "KI war gerade nicht erreichbar.")
    }

    suspend fun refinePhotoWithUserCorrection(
        uri: Uri,
        localFilePath: String?,
        previousDish: String,
        previousIngredientsSummary: String,
        userCorrection: String,
        apiKey: String,
        catalog: List<FoodCatalogEntity> = FoodCatalogSeed.items
    ): PhotoAnalysisResult? = withContext(Dispatchers.IO) {
        val effectiveCatalog = if (catalog.isNotEmpty()) catalog else FoodCatalogSeed.items
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) return@withContext null
        val prompt = GeminiPhotoParser.buildRefinementPrompt(previousDish, previousIngredientsSummary, userCorrection)
        val (modelUsed, rawGemini, _) = runGeminiWithImage(uri, localFilePath, trimmedKey, prompt)
        if (rawGemini != null) {
            val parsedRaw = GeminiPhotoParser.parseStructuredResponse(rawGemini, effectiveCatalog)
            val structuredResult = parsedRaw?.let { enrichUnknownIngredientsFromInternet(it, effectiveCatalog) }
            if (structuredResult != null) {
                val aiTpl = DishQuestionTemplates.findById(structuredResult.templateId)
                val orderedTemplates = if (aiTpl != null) {
                    listOf(aiTpl) + DishQuestionTemplates.allTemplates.filterNot { it.id == aiTpl.id }
                } else {
                    DishQuestionTemplates.allTemplates
                }
                val smartPlan = SmartPhotoClarifier.buildPlan(
                    rawLabels = emptyList(),
                    germanLabels = listOf(structuredResult.dishName),
                    structuredAiResult = structuredResult,
                    catalog = effectiveCatalog
                )
                return@withContext PhotoAnalysisResult(
                    detectedLabels = emptyList(),
                    germanLabels = listOf(structuredResult.dishName),
                    suggestedTemplates = orderedTemplates,
                    suggestedCatalogItems = structuredResult.recognizedIngredients.mapNotNull { it.matchedCatalogItem },
                    aiHint = structuredResult.confidenceNote,
                    structuredAiResult = structuredResult,
                    smartPlan = smartPlan,
                    usedModel = modelUsed
                )
            }
        }
        null
    }

    suspend fun generateHonestDailyEvaluation(
        meals: List<MealWithIngredients>,
        totals: NutrientProfile,
        waterMl: Int,
        targets: DailyTargets,
        report: OptimalReport,
        catalog: List<FoodCatalogEntity>,
        simpleLanguage: Boolean,
        apiKey: String,
        dietaryPreferences: String = ""
    ): Pair<String, String?> = withContext(Dispatchers.IO) {
        val effectiveCatalog = if (catalog.isNotEmpty()) catalog else FoodCatalogSeed.items
        val verifiedSwaps = GeminiExtrasParser.findVerifiedBetterSwaps(meals, effectiveCatalog)
        val trimmed = apiKey.trim()
        if (trimmed.isNotBlank()) {
            val prompt = GeminiExtrasParser.buildHonestEvaluationPrompt(
                meals = meals,
                totals = totals,
                waterMl = waterMl,
                targets = targets,
                report = report,
                verifiedSwaps = verifiedSwaps,
                simpleLanguage = simpleLanguage,
                dietaryPreferences = dietaryPreferences
            )
            val (model, text, _) = callGeminiText(prompt, trimmed, expectJson = false, enableWebSearch = true)
            if (!text.isNullOrBlank()) {
                return@withContext text.replace("**", "").trim() to model
            }
        }
        // Faktenbasierter Offline-Fallback (erfindet ebenfalls nichts!)
        val offlineText = buildString {
            append("Dein heutiger Optimal-Score liegt bei ${report.score} Prozent. ")
            if (meals.isEmpty()) {
                append("Trage zuerst deine Mahlzeiten ein, damit ich sie ehrlich auswerten kann.")
            } else if (verifiedSwaps.isNotEmpty()) {
                append("Geprüfte Verbesserungen mit nachweislich besseren Werten: ")
                append(verifiedSwaps.take(2).joinToString(" ") {
                    "Statt ${it.eatenName} bringt ${it.betterName} bessere Werte (${it.proof})."
                })
            } else {
                append("Bei deinen heute gegessenen Zutaten gibt es keinen offensichtlich besseren Tausch – gute Auswahl! ")
                report.tips.firstOrNull()?.let { append(it) }
            }
        }
        offlineText to null
    }

    suspend fun generateHonestMealEvaluation(
        mealType: MealType,
        meals: List<MealWithIngredients>,
        targets: DailyTargets,
        catalog: List<FoodCatalogEntity>,
        simpleLanguage: Boolean,
        apiKey: String,
        dietaryPreferences: String = ""
    ): Pair<String, String?> = withContext(Dispatchers.IO) {
        val offlineEval = OptimalCheckEngine.evaluateMeal(mealType, meals, targets, simpleLanguage)
        if (meals.isEmpty()) {
            return@withContext offlineEval.spokenSummary to null
        }
        val effectiveCatalog = if (catalog.isNotEmpty()) catalog else FoodCatalogSeed.items
        val verifiedSwaps = GeminiExtrasParser.findVerifiedBetterSwaps(meals, effectiveCatalog)
        val trimmed = apiKey.trim()
        if (trimmed.isNotBlank()) {
            val prompt = GeminiExtrasParser.buildMealEvaluationPrompt(
                mealType = mealType,
                meals = meals,
                targets = targets,
                offlineEval = offlineEval,
                verifiedSwaps = verifiedSwaps,
                simpleLanguage = simpleLanguage,
                dietaryPreferences = dietaryPreferences
            )
            val (model, text, _) = callGeminiText(prompt, trimmed, expectJson = false, enableWebSearch = true)
            if (!text.isNullOrBlank()) {
                return@withContext text.replace("**", "").trim() to model
            }
        }
        val offlineText = buildString {
            append(offlineEval.spokenSummary)
            if (verifiedSwaps.isNotEmpty()) {
                append(" Geprüfter Tausch: ")
                append(verifiedSwaps.take(1).joinToString(" ") {
                    "Statt ${it.eatenName} bringt ${it.betterName} bessere Werte (${it.proof})."
                })
            }
        }
        offlineText to null
    }

    suspend fun generateDailyCoachTip(
        totals: NutrientProfile,
        waterMl: Int,
        targets: DailyTargets,
        report: OptimalReport,
        simpleLanguage: Boolean,
        apiKey: String,
        dietaryPreferences: String = ""
    ): Pair<String, String?> = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        if (trimmed.isNotBlank()) {
            val prompt = GeminiExtrasParser.buildCoachPrompt(
                totals, waterMl, targets, report, simpleLanguage, dietaryPreferences
            )
            val (model, text, _) = callGeminiText(prompt, trimmed, expectJson = false, enableWebSearch = true)
            if (!text.isNullOrBlank()) {
                return@withContext text.replace("**", "").trim() to model
            }
        }
        // Offline-Fallback aus den lokalen Datenbank-Vorschlägen
        val fallback = if (report.foodSuggestions.isNotEmpty()) {
            report.foodSuggestions.take(2).joinToString(" ") { sug ->
                val picks = sug.recommendations.take(2).joinToString(" oder ") { "${it.recommendedGrams} g ${it.foodName}" }
                "Für ${sug.nutrientLabel} eignen sich heute z. B. $picks."
            }
        } else {
            report.tips.firstOrNull() ?: "Deine heutigen Werte sehen schon richtig gut aus!"
        }
        fallback to null
    }

    /**
     * Wenn die KI ein Produkt erkennt, das nicht in der lokalen Datenbank steht, sucht NutriCheck
     * automatisch live bei Open Food Facts (Internet) nach echten Hersteller-Nährwerten!
     */
    private suspend fun enrichUnknownIngredientsFromInternet(
        result: StructuredGeminiPhotoResult,
        localCatalog: List<FoodCatalogEntity>
    ): StructuredGeminiPhotoResult {
        val localNames = localCatalog.map { it.name.lowercase() }.toSet()
        val enriched = result.recognizedIngredients.map { rec ->
            val current = rec.matchedCatalogItem
            val isFallbackOnly = current == null || current.category == "Foto-KI-Erkennung"
            if (isFallbackOnly && rec.name.length >= 3 && rec.name.lowercase() !in localNames) {
                val onlineMatch = runCatching {
                    offClient.searchGermanProducts(rec.name).firstOrNull()
                }.getOrNull()
                if (onlineMatch != null && onlineMatch.calPer100g > 0.0) {
                    rec.copy(matchedCatalogItem = onlineMatch)
                } else {
                    rec
                }
            } else {
                rec
            }
        }
        return result.copy(recognizedIngredients = enriched)
    }

    private fun callGeminiText(
        prompt: String,
        apiKey: String,
        expectJson: Boolean,
        enableWebSearch: Boolean = false
    ): Triple<String?, String?, String?> {
        val endpoints = GeminiEndpointResolver.resolveEndpoints(apiKey)
        val allToTry = endpoints + discoverDynamicAiStudioEndpoints(apiKey).filter { dyn ->
            endpoints.none { it.url == dyn.url }
        }
        fun buildPayload(withSearch: Boolean): String = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                }
            ))
            if (withSearch) {
                put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
            }
            put("generationConfig", JSONObject().apply {
                if (expectJson && !withSearch) put("responseMimeType", "application/json")
                put("temperature", if (expectJson) 0.2 else 0.5)
            })
        }.toString()

        val searchModes = if (enableWebSearch) listOf(true, false) else listOf(false)
        var lastError: String? = null
        for (withSearch in searchModes) {
            val bodyJson = buildPayload(withSearch)
            for (ep in allToTry) {
                try {
                    val req = Request.Builder()
                        .url(ep.url)
                        .header("x-goog-api-key", apiKey)
                        .post(bodyJson.toRequestBody("application/json".toMediaType()))
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            lastError = "HTTP ${resp.code} (${ep.modelName})"
                            return@use
                        }
                        val json = JSONObject(resp.body?.string() ?: return@use)
                        val text = json.optJSONArray("candidates")
                            ?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")
                            ?.optJSONObject(0)
                            ?.optString("text")
                            ?.trim()
                        if (!text.isNullOrBlank()) {
                            GeminiEndpointResolver.rememberWorking(apiKey, ep)
                            val label = if (withSearch) "${ep.modelName} + Websuche" else ep.modelName
                            return Triple(label, text, null)
                        }
                    }
                } catch (_: Exception) {
                    lastError = "Keine Internetverbindung"
                }
            }
        }
        return Triple(null, null, lastError)
    }

    private suspend fun runOptionalGeminiFreeStructured(
        uri: Uri,
        localFilePath: String?,
        apiKey: String
    ): Triple<String?, String?, String?> =
        runGeminiWithImage(uri, localFilePath, apiKey, GeminiPhotoParser.STRUCTURED_PROMPT)

    private suspend fun runGeminiWithImage(
        uri: Uri,
        localFilePath: String?,
        apiKey: String,
        promptText: String
    ): Triple<String?, String?, String?> = withContext(Dispatchers.IO) {
        val endpoints = GeminiEndpointResolver.resolveEndpoints(apiKey)
        if (endpoints.isEmpty()) return@withContext Triple(null, null, null)

        val bytes = loadCompressedJpegBytes(uri, localFilePath) ?: return@withContext Triple(
            null, null, "Foto konnte nicht gelesen werden – Offline-Erkennung genutzt."
        )
        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)

        fun buildImagePayload(withSearch: Boolean): String = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray()
                        .put(JSONObject().put("text", promptText))
                        .put(JSONObject().put("inlineData", JSONObject()
                            .put("mimeType", "image/jpeg")
                            .put("data", b64)))
                    )
                }
            ))
            if (withSearch) {
                put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
            }
            put("generationConfig", JSONObject().apply {
                if (!withSearch) put("responseMimeType", "application/json")
                put("temperature", 0.2)
            })
        }.toString()

        var lastError: String? = null
        val allToTry = endpoints + discoverDynamicAiStudioEndpoints(apiKey).filter { dyn ->
            endpoints.none { it.url == dyn.url }
        }
        for (withSearch in listOf(true, false)) {
            val payload = buildImagePayload(withSearch)
            for (ep in allToTry) {
                try {
                    val req = Request.Builder()
                        .url(ep.url)
                        .header("x-goog-api-key", apiKey)
                        .post(payload.toRequestBody("application/json".toMediaType()))
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            lastError = when (resp.code) {
                                401, 403 -> "API-Key ungültig oder ohne Berechtigung (HTTP ${resp.code}) – Offline-Erkennung genutzt."
                                429 -> "KI-Tageslimit vorübergehend erreicht (HTTP 429) – Offline-Erkennung genutzt."
                                else -> "KI-Antwort fehlgeschlagen (HTTP ${resp.code}, ${ep.modelName}) – Offline-Erkennung genutzt."
                            }
                            return@use
                        }
                        val json = JSONObject(resp.body?.string() ?: return@use)
                        val text = json.optJSONArray("candidates")
                            ?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")
                            ?.optJSONObject(0)
                            ?.optString("text")
                            ?.trim()
                        if (!text.isNullOrBlank()) {
                            GeminiEndpointResolver.rememberWorking(apiKey, ep)
                            val label = if (withSearch) "${ep.modelName} + Websuche" else ep.modelName
                            return@withContext Triple(label, text, null)
                        }
                    }
                } catch (_: Exception) {
                    lastError = "Keine Internetverbindung zur KI – Offline-Erkennung genutzt."
                }
            }
        }
        Triple(null, null, lastError)
    }

    private suspend fun runGeminiWithAudio(
        audioFile: File,
        apiKey: String,
        promptText: String
    ): Triple<String?, String?, String?> = withContext(Dispatchers.IO) {
        val endpoints = GeminiEndpointResolver.resolveEndpoints(apiKey)
        if (endpoints.isEmpty()) return@withContext Triple(null, null, "Kein KI-API-Key hinterlegt.")

        val bytes = runCatching { audioFile.readBytes() }.getOrNull()
        if (bytes == null || bytes.size < 256) {
            return@withContext Triple(null, null, "Die Sprachaufnahme war zu kurz oder leer – bitte nochmal kurz sprechen.")
        }
        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)

        fun buildAudioPayload(withSearch: Boolean): String = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray()
                        .put(JSONObject().put("text", promptText))
                        .put(JSONObject().put("inlineData", JSONObject()
                            .put("mimeType", "audio/mp4")
                            .put("data", b64)))
                    )
                }
            ))
            if (withSearch) {
                put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
            }
            put("generationConfig", JSONObject().apply {
                if (!withSearch) put("responseMimeType", "application/json")
                put("temperature", 0.2)
            })
        }.toString()

        var lastError: String? = null
        val allToTry = endpoints + discoverDynamicAiStudioEndpoints(apiKey).filter { dyn ->
            endpoints.none { it.url == dyn.url }
        }
        for (withSearch in listOf(true, false)) {
            val payload = buildAudioPayload(withSearch)
            for (ep in allToTry) {
                try {
                    val req = Request.Builder()
                        .url(ep.url)
                        .header("x-goog-api-key", apiKey)
                        .post(payload.toRequestBody("application/json".toMediaType()))
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            lastError = when (resp.code) {
                                401, 403 -> "API-Key ungültig oder ohne Berechtigung (HTTP ${resp.code})."
                                429 -> "KI-Tageslimit vorübergehend erreicht (HTTP 429)."
                                else -> "KI-Audio-Auswertung fehlgeschlagen (HTTP ${resp.code}, ${ep.modelName})."
                            }
                            return@use
                        }
                        val json = JSONObject(resp.body?.string() ?: return@use)
                        val text = json.optJSONArray("candidates")
                            ?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")
                            ?.optJSONObject(0)
                            ?.optString("text")
                            ?.trim()
                        if (!text.isNullOrBlank()) {
                            GeminiEndpointResolver.rememberWorking(apiKey, ep)
                            val label = if (withSearch) "${ep.modelName} (Audio + Websuche)" else "${ep.modelName} (Audio)"
                            return@withContext Triple(label, text, null)
                        }
                    }
                } catch (_: Exception) {
                    lastError = "Keine Internetverbindung zur KI."
                }
            }
        }
        Triple(null, null, lastError)
    }
}
