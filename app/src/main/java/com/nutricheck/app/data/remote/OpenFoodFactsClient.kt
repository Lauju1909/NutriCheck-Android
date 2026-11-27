package com.nutricheck.app.data.remote

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.nutricheck.app.data.local.FoodCatalogEntity
import com.nutricheck.app.domain.DishQuestionTemplates
import com.nutricheck.app.domain.DishTemplate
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
            .header("User-Agent", "NutriCheck-Android/1.0 (free open-source nutrition tracker)")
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
        val url = "https://de.openfoodfacts.org/cgi/search.pl?search_terms=$encoded&search_simple=1&action=process&json=1&page_size=12"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "NutriCheck-Android/1.0 (free open-source nutrition tracker)")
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

    private fun parseProductJson(p: JSONObject, barcode: String?): FoodCatalogEntity? {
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
            ?: (n.optDouble("energy_100g", 0.0) / 4.184)
        val protein = n.optDouble("proteins_100g", 0.0).coerceAtLeast(0.0)
        val carbs = n.optDouble("carbohydrates_100g", 0.0).coerceAtLeast(0.0)
        val fat = n.optDouble("fat_100g", 0.0).coerceAtLeast(0.0)
        val satFat = n.optDouble("saturated-fat_100g", 0.0).coerceAtLeast(0.0)
        val fiber = n.optDouble("fiber_100g", 0.0).coerceAtLeast(0.0)
        val sugar = n.optDouble("sugars_100g", 0.0).coerceAtLeast(0.0)
        val salt = n.optDouble("salt_100g", 0.0).coerceAtLeast(0.0)
        val vitC = (n.optDouble("vitamin-c_100g", 0.0) * 1000.0).coerceAtLeast(0.0) // g -> mg
        val iron = (n.optDouble("iron_100g", 0.0) * 1000.0).coerceAtLeast(0.0)
        val calcium = (n.optDouble("calcium_100g", 0.0) * 1000.0).coerceAtLeast(0.0)
        val magnesium = (n.optDouble("magnesium_100g", 0.0) * 1000.0).coerceAtLeast(0.0)
        val potassium = (n.optDouble("potassium_100g", 0.0) * 1000.0).coerceAtLeast(0.0)

        return FoodCatalogEntity(
            name = displayName,
            category = "Gescannt / Open Food Facts",
            barcode = barcode,
            defaultPortionGrams = 100.0,
            calPer100g = kcal.coerceAtLeast(0.0),
            proteinPer100g = protein,
            carbsPer100g = carbs,
            fatPer100g = fat,
            satFatPer100g = satFat,
            fiberPer100g = fiber,
            sugarPer100g = sugar,
            saltPer100g = salt,
            vitCPer100g = vitC,
            ironPer100g = iron,
            calciumPer100g = calcium,
            magnesiumPer100g = magnesium,
            potassiumPer100g = potassium
        )
    }
}

data class PhotoAnalysisResult(
    val detectedLabels: List<String>,
    val suggestedTemplates: List<DishTemplate>,
    val aiHint: String? = null
)

/**
 * 100 % kostenlose On-Device Foto-Analyse mit Google ML Kit (offline)
 * + optionaler kostenloser Gemini Free-Tier-Modus, falls Nutzer einen Key einträgt.
 */
class PhotoFoodAnalyzer(private val context: Context) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun analyzePhoto(uri: Uri, optionalGeminiKey: String): PhotoAnalysisResult {
        val labels = runOnDeviceLabeling(uri)
        val templates = DishQuestionTemplates.matchTemplatesForLabels(labels)
        var aiHint: String? = null

        if (optionalGeminiKey.isNotBlank()) {
            aiHint = runOptionalGeminiFreeHint(uri, optionalGeminiKey)
        }

        return PhotoAnalysisResult(
            detectedLabels = labels,
            suggestedTemplates = templates,
            aiHint = aiHint
        )
    }

    private suspend fun runOnDeviceLabeling(uri: Uri): List<String> = suspendCancellableCoroutine { cont ->
        runCatching {
            val image = InputImage.fromFilePath(context, uri)
            val labeler = ImageLabeling.getClient(
                ImageLabelerOptions.Builder().setConfidenceThreshold(0.55f).build()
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

    private suspend fun runOptionalGeminiFreeHint(uri: Uri, apiKey: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val prompt = "Nenne kurz auf Deutsch das wahrscheinlichste Gericht und 2 bis 4 sichtbare Hauptzutaten in einem kurzen Satz. Rate keine versteckten Zutaten, sondern sage kurz, was man nachfragen sollte (z. B. Nudelsorte oder Soße)."
            val bodyJson = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray()
                        .put(JSONObject().put("text", prompt))
                        .put(JSONObject().put("inline_data", JSONObject()
                            .put("mime_type", "image/jpeg")
                            .put("data", b64)))
                    )
                ))
            }
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$apiKey")
                .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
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
    }
}
