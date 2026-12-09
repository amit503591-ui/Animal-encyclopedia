package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiIdentificationResult
import com.example.data.model.SightseeingAreaSuggestion
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "WildlifeAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class WildlifeAiRepository {

    private val identificationSchema = Schema.obj(
        properties = mapOf(
            "commonName" to Schema.string(description = "Primary common name of the animal or bird"),
            "scientificName" to Schema.string(description = "Latin binomial scientific name"),
            "localNames" to Schema.array(
                items = Schema.string(),
                description = "3 to 4 local or regional names in different languages"
            ),
            "category" to Schema.enumeration(
                values = listOf("Mammal", "Bird", "Reptile", "Amphibian", "Marine", "Other"),
                description = "Broad wildlife taxonomic category"
            ),
            "confidencePercent" to Schema.integer(description = "Identification confidence 0 to 100"),
            "habitat" to Schema.string(description = "Typical natural habitat and elevation"),
            "diet" to Schema.string(description = "Primary diet and foraging behavior"),
            "lifespan" to Schema.string(description = "Typical wild lifespan"),
            "conservationStatus" to Schema.enumeration(
                values = listOf("LC", "NT", "VU", "EN", "CR"),
                description = "IUCN Red List code"
            ),
            "identificationTips" to Schema.string(description = "Key visual field marks to confirm the species"),
            "fieldFact" to Schema.string(description = "One memorable scientific field research fact"),
            "sightseeingAreas" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 best national parks or wildlife reserves to observe this species"
            )
        )
    )

    private val sightseeingSchema = Schema.obj(
        properties = mapOf(
            "areas" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "parkName" to Schema.string(description = "Name of wildlife reserve, sanctuary, or park"),
                        "countryRegion" to Schema.string(description = "Country and region"),
                        "bestSeason" to Schema.string(description = "Optimal months/season for sightings"),
                        "targetWildlife" to Schema.array(
                            items = Schema.string(),
                            description = "3 to 4 notable animals or birds found here"
                        ),
                        "latitude" to Schema.double(description = "Approximate decimal latitude"),
                        "longitude" to Schema.double(description = "Approximate decimal longitude"),
                        "visitorTip" to Schema.string(description = "Practical sightseeing and ethical wildlife viewing tip")
                    )
                ),
                description = "List of 4 recommended wildlife sightseeing areas"
            )
        )
    )

    private fun identificationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = identificationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun sightseeingConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = sightseeingSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryIdModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = identificationConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackIdModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = identificationConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primarySightseeingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = sightseeingConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackSightseeingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = sightseeingConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(AI_TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun identifySpeciesFromPhoto(
        bitmap: Bitmap,
        languageCode: String
    ): AiIdentificationResult {
        val languageName = resolveLanguageName(languageCode)
        val scaledBitmap = scaleBitmapForAi(bitmap, maxDim = 1024)
        val prompt = content {
            image(scaledBitmap)
            text(
                "You are an expert wildlife biologist and ornithologist. Identify the animal or bird in this photo. " +
                    "Write descriptive fields (commonName, habitat, diet, lifespan, identificationTips, fieldFact, sightseeingAreas) in $languageName, " +
                    "keep scientificName in Latin binomial form, and keep category and conservationStatus to the exact schema enum values. " +
                    "If no animal or bird is visible, set commonName to 'No Wildlife Detected' and confidencePercent to 0."
            )
        }
        return runIdentificationPrompt(prompt)
    }

    suspend fun identifyTrackOrSignFromPhoto(
        bitmap: Bitmap,
        signType: String,
        measuredCm: Float,
        languageCode: String
    ): AiIdentificationResult {
        val languageName = resolveLanguageName(languageCode)
        val scaledBitmap = scaleBitmapForAi(bitmap, maxDim = 1024)
        val prompt = content {
            image(scaledBitmap)
            text(
                "You are a master wildlife tracker and field zoologist. Analyze this wildlife field sign photo.\n" +
                    "Sign Type: $signType\n" +
                    "Researcher-measured size using field ruler: ${String.format(java.util.Locale.US, "%.1f", measuredCm)} cm.\n" +
                    "Identify the most likely species that left this $signType (analyzing toe count, claw marks, stride symmetry, scat composition/diameter, feather barbs/barring, or nest materials). " +
                    "Write descriptive fields in $languageName, include diagnostic track/sign measurements in identificationTips, keep scientificName in Latin binomial form, and keep category and conservationStatus to the exact schema enum values. " +
                    "If no wildlife track, scat, feather, or sign is visible, set commonName to 'No Track or Sign Detected' and confidencePercent to 0."
            )
        }
        return runIdentificationPrompt(prompt)
    }

    suspend fun identifyWildlifeFromAudio(
        audioBytes: ByteArray,
        mimeType: String,
        languageCode: String
    ): AiIdentificationResult {
        val languageName = resolveLanguageName(languageCode)
        if (audioBytes.isEmpty()) {
            throw IllegalArgumentException("Recorded audio clip is empty.")
        }
        val prompt = content {
            inlineData(audioBytes, mimeType)
            text(
                "You are an expert bioacoustics ornithologist and wildlife researcher. Listen carefully to this field audio recording and identify the bird song, frog call, insect stridulation, or mammal vocalization heard. " +
                    "Write descriptive fields (commonName, habitat, diet, lifespan, identificationTips, fieldFact, sightseeingAreas) in $languageName. " +
                    "In identificationTips, describe the acoustic signature (pitch kHz, cadence, phrasing, call vs song). " +
                    "Keep scientificName in Latin binomial form and category/conservationStatus to exact schema enums. " +
                    "If only silence or human noise is heard, set commonName to 'No Wildlife Call Detected' and confidencePercent to 0."
            )
        }
        return runIdentificationPrompt(prompt)
    }

    private suspend fun runIdentificationPrompt(prompt: com.google.firebase.ai.type.Content): AiIdentificationResult {
        val jsonText = runWithFallback(primaryIdModel, fallbackIdModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty identification response.")
        }

        val json = JSONObject(jsonText)
        val localNamesArray = json.optJSONArray("localNames")
        val localNames = buildList {
            if (localNamesArray != null) {
                for (i in 0 until localNamesArray.length()) {
                    add(localNamesArray.optString(i))
                }
            }
        }.filter { it.isNotBlank() }

        val areasArray = json.optJSONArray("sightseeingAreas")
        val areas = buildList {
            if (areasArray != null) {
                for (i in 0 until areasArray.length()) {
                    add(areasArray.optString(i))
                }
            }
        }.filter { it.isNotBlank() }

        return AiIdentificationResult(
            commonName = json.optString("commonName", "Unknown Species"),
            scientificName = json.optString("scientificName", ""),
            localNames = localNames,
            category = json.optString("category", "Other"),
            confidencePercent = json.optInt("confidencePercent", 0).coerceIn(0, 100),
            habitat = json.optString("habitat", ""),
            diet = json.optString("diet", ""),
            lifespan = json.optString("lifespan", ""),
            conservationStatus = json.optString("conservationStatus", "LC"),
            identificationTips = json.optString("identificationTips", ""),
            fieldFact = json.optString("fieldFact", ""),
            sightseeingAreas = areas
        )
    }

    private fun resolveLanguageName(languageCode: String): String = when (languageCode) {
        "es" -> "Spanish"
        "fr" -> "French"
        "hi" -> "Hindi"
        "sw" -> "Swahili"
        else -> "English"
    }

    suspend fun suggestSightseeingAreas(
        query: String,
        languageCode: String
    ): List<SightseeingAreaSuggestion> {
        val languageName = when (languageCode) {
            "es" -> "Spanish"
            "fr" -> "French"
            "hi" -> "Hindi"
            "sw" -> "Swahili"
            else -> "English"
        }
        val prompt = "Recommend 4 outstanding real-world wildlife sightseeing reserves, national parks, or birding sanctuaries " +
            "for: \"$query\". Respond in $languageName with accurate approximate coordinates (latitude, longitude), best season, " +
            "notable target wildlife species, and ethical visitor tips."

        val jsonText = runWithFallback(primarySightseeingModel, fallbackSightseeingModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty sightseeing recommendation response.")
        }

        val root = JSONObject(jsonText)
        val arr = root.optJSONArray("areas") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val speciesArr = obj.optJSONArray("targetWildlife")
                val wildlife = buildList {
                    if (speciesArr != null) {
                        for (j in 0 until speciesArr.length()) {
                            add(speciesArr.optString(j))
                        }
                    }
                }.filter { it.isNotBlank() }
                add(
                    SightseeingAreaSuggestion(
                        parkName = obj.optString("parkName", "Wildlife Sanctuary"),
                        countryRegion = obj.optString("countryRegion", ""),
                        bestSeason = obj.optString("bestSeason", "Year-round"),
                        targetWildlife = wildlife,
                        latitude = obj.optDouble("latitude", 0.0).coerceIn(-90.0, 90.0),
                        longitude = obj.optDouble("longitude", 0.0).coerceIn(-180.0, 180.0),
                        visitorTip = obj.optString("visitorTip", "")
                    )
                )
            }
        }
    }

    private fun scaleBitmapForAi(source: Bitmap, maxDim: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDim && height <= maxDim) return source
        val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}
