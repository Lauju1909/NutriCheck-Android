package com.nutricheck.app.data.remote

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.nutricheck.app.data.FoodCatalogSeed
import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.domain.DishQuestionTemplates
import com.nutricheck.app.domain.DishTemplate
import com.nutricheck.app.domain.FoodLabelMapper
import com.nutricheck.app.domain.GeminiPhotoParser
import com.nutricheck.app.domain.SmartPhotoClarifier
import com.nutricheck.app.domain.SmartPhotoPlan
import com.nutricheck.app.domain.StructuredGeminiPhotoResult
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
        val kcal = n.optDouble("energy-kcal_100g", Double.NaN).takeIf { !it.isNaN() }
            ?: (n.optDouble("energy_100g", 0.0).takeIf { !it.isNaN() }?.div(4.184) ?: 0.0)
        val protein = n.optDouble("proteins_100g", 0.0).safeNonNegative()
        val carbs = n.optDouble("carbohydrates_100g", 0.0).safeNonNegative()
        val fat = n.optDouble("fat_100g", 0.0).safeNonNegative()
        val satFat = n.optDouble("saturated-fat_100g", 0.0).safeNonNegative()

        val hasFiberField = (n.has("fiber_100g") && !n.isNull("fiber_100g") && !n.optDouble("fiber_100g", Double.NaN).isNaN())
        val fiber = if (hasFiberField) n.optDouble("fiber_100g", 0.0).safeNonNegative() else 0.0

        val sugar = n.optDouble("sugars_100g", 0.0).safeNonNegative()
        val salt = n.optDouble("salt_100g", 0.0).safeNonNegative()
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
    val smartPlan: SmartPhotoPlan? = null
)

object GeminiEndpointResolver {
    fun resolveEndpoints(apiKey: String): List<String> {
        val trimmed = apiKey.trim()
        if (trimmed.isBlank()) return emptyList()
        val models = listOf("gemini-2.5-flash", "gemini-2.0-flash")
        return if (trimmed.startsWith("AQ.")) {
            models.map { m ->
                "https://aiplatform.googleapis.com/v1/publishers/google/models/$m:generateContent"
            }
        } else {
            models.map { m ->
                "https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent"
            }
        }
    }
}

/**
 * 100 % kostenlose On-Device Foto-Analyse mit Google ML Kit (offline) + Deutsch-Mapping
 * + optionaler kostenloser Gemini-Modus (unterstützt AIza... & AQ. Vertex AI Express Keys).
 */
class PhotoFoodAnalyzer(private val context: Context) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun analyzePhoto(
        uri: Uri,
        optionalGeminiKey: String,
        catalog: List<FoodCatalogEntity> = FoodCatalogSeed.items
    ): PhotoAnalysisResult {
        val rawLabels = runOnDeviceLabeling(uri)
        val effectiveCatalog = if (catalog.isNotEmpty()) catalog else FoodCatalogSeed.items
        val mapped = FoodLabelMapper.mapLabels(rawLabels, effectiveCatalog)

        var aiHint: String? = null
        var structuredResult: StructuredGeminiPhotoResult? = null
        var finalTemplates = mapped.suggestedTemplates

        if (optionalGeminiKey.isNotBlank()) {
            val rawGemini = runOptionalGeminiFreeStructured(uri, optionalGeminiKey)
            if (rawGemini != null) {
                structuredResult = GeminiPhotoParser.parseStructuredResponse(rawGemini, effectiveCatalog)
                aiHint = structuredResult?.confidenceNote ?: rawGemini.take(280)
                val aiTpl = DishQuestionTemplates.findById(structuredResult?.templateId)
                if (aiTpl != null) {
                    finalTemplates = (listOf(aiTpl) + finalTemplates.filterNot { it.id == aiTpl.id })
                }
            }
        }

        val smartPlan = SmartPhotoClarifier.buildPlan(
            rawLabels = rawLabels,
            germanLabels = mapped.germanLabels,
            structuredAiResult = structuredResult,
            catalog = effectiveCatalog
        )

        return PhotoAnalysisResult(
            detectedLabels = rawLabels,
            germanLabels = mapped.germanLabels,
            suggestedTemplates = finalTemplates,
            suggestedCatalogItems = mapped.suggestedCatalogItems,
            aiHint = aiHint,
            structuredAiResult = structuredResult,
            smartPlan = smartPlan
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

    private suspend fun runOptionalGeminiFreeStructured(uri: Uri, apiKey: String): String? = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        val endpoints = GeminiEndpointResolver.resolveEndpoints(trimmedKey)
        if (endpoints.isEmpty()) return@withContext null

        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return@withContext null
        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)

        val bodyJson = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray()
                        .put(JSONObject().put("text", GeminiPhotoParser.STRUCTURED_PROMPT))
                        .put(JSONObject().put("inlineData", JSONObject()
                            .put("mimeType", "image/jpeg")
                            .put("data", b64)))
                    )
                }
            ))
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
                put("temperature", 0.2)
            })
        }
        val payload = bodyJson.toString()

        for (endpoint in endpoints) {
            val result = runCatching {
                val req = Request.Builder()
                    .url(endpoint)
                    .header("x-goog-api-key", trimmedKey)
                    .post(payload.toRequestBody("application/json".toMediaType()))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val json = JSONObject(resp.body?.string() ?: return@use null)
                    json.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.optJSONObject(0)
                        ?.optString("text")
                        ?.trim()
                }
            }.getOrNull()
            if (!result.isNullOrBlank()) return@withContext result
        }
        null
    }
}
