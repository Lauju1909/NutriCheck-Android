package com.nutricheck.app

import com.nutricheck.app.data.FoodCatalogSeed
import com.nutricheck.app.data.remote.GeminiEndpointResolver
import com.nutricheck.app.domain.SmartPhotoClarifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartPhotoClarifierTest {

    @Test
    fun unambiguousAppleProducesZeroFollowUpQuestions() {
        val plan = SmartPhotoClarifier.buildPlan(
            rawLabels = listOf("Apple", "Fruit", "Plate"),
            germanLabels = listOf("Apfel", "Obst"),
            structuredAiResult = null,
            catalog = FoodCatalogSeed.items
        )
        assertTrue(plan.hasSpecificRecognition)
        assertEquals(1, plan.recognizedItems.size)
        assertEquals("Apfel", plan.recognizedItems.first().displayName)
        assertTrue(plan.recognizedItems.first().isCertain)
        assertTrue("Ein eindeutiger Apfel darf keine unnötigen Rückfragen erzeugen", plan.questions.isEmpty())
    }

    @Test
    fun noodleSoupAsksOnlyRelevantSoupQuestionsWithRealisticOptions() {
        val plan = SmartPhotoClarifier.buildPlan(
            rawLabels = listOf("Noodle soup", "Carrot", "Bowl"),
            germanLabels = listOf("Nudelsuppe", "Karotten"),
            structuredAiResult = null,
            catalog = FoodCatalogSeed.items
        )
        assertTrue(plan.hasSpecificRecognition)
        // Karotten sind sicher erkannt
        assertTrue(plan.recognizedItems.any { it.displayName == "Karotten" && it.isCertain })
        // Nur Nudelsorte + Brühe werden gefragt
        assertEquals(listOf("soup_noodles", "soup_broth"), plan.questions.map { it.id })
        // Alle Katalog-Verweise in den Optionen existieren wirklich in FoodCatalogSeed
        val catalogNames = FoodCatalogSeed.items.map { it.name }.toSet()
        plan.questions.flatMap { it.options }.forEach { opt ->
            if (opt.catalogName != null) {
                assertTrue("Option ${opt.catalogName} muss im Katalog existieren", opt.catalogName in catalogNames)
            }
        }
    }

    @Test
    fun toastNarrowsBreadQuestionToOnlyToastVariants() {
        val plan = SmartPhotoClarifier.buildPlan(
            rawLabels = listOf("Toast", "Food"),
            germanLabels = listOf("Toastbrot"),
            structuredAiResult = null,
            catalog = FoodCatalogSeed.items
        )
        val toastQ = plan.questions.first { it.id == "toast_type" }
        assertEquals(2, toastQ.options.size)
        assertTrue(toastQ.options.all { it.label.contains("toast", ignoreCase = true) })
        assertFalse("Bei Toast darf keine allgemeine Brot-Frage doppelt kommen", plan.questions.any { it.id == "bread_type" })
    }

    @Test
    fun unknownPhotoSetsHasSpecificRecognitionFalse() {
        val plan = SmartPhotoClarifier.buildPlan(
            rawLabels = listOf("Tableware", "Furniture"),
            germanLabels = emptyList(),
            structuredAiResult = null,
            catalog = FoodCatalogSeed.items
        )
        assertFalse(plan.hasSpecificRecognition)
        assertTrue(plan.questions.isEmpty())
    }

    @Test
    fun endpointResolverRoutesAqKeysToVertexAiExpressAndAizaToAiStudio() {
        val aqUrls = GeminiEndpointResolver.resolveEndpoints("AQ.test_key_123")
        assertTrue(aqUrls.size >= 6)
        assertEquals("gemini-3.8-flash", aqUrls[0].modelName)
        assertEquals("gemini-3.5-flash-lite", aqUrls[1].modelName)
        assertTrue(aqUrls[0].url.startsWith("https://aiplatform.googleapis.com/v1/publishers/google/models/gemini-3.8-flash"))
        assertTrue(aqUrls.any { it.url.startsWith("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash") })

        val aizaUrls = GeminiEndpointResolver.resolveEndpoints("AIzaTestKey123")
        assertTrue(aizaUrls.size >= 5)
        assertTrue(aizaUrls[0].url.startsWith("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash"))
        assertTrue(GeminiEndpointResolver.resolveEndpoints("   ").isEmpty())
    }
}
