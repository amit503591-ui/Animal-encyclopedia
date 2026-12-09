package com.example.data.model

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Entity(tableName = "wildlife_species")
data class WildlifeSpeciesEntity(
    @PrimaryKey val id: String,
    val commonName: String,
    val scientificName: String,
    val localNames: String,
    val category: String, // Mammal, Bird, Reptile, Amphibian, Marine
    val conservationStatus: String, // LC, NT, VU, EN, CR
    val habitat: String,
    val diet: String,
    val lifespan: String,
    val region: String,
    val activityPattern: String,
    val sizeWeight: String,
    val identificationTips: String,
    val sightseeingAreas: String,
    val latitude: Double,
    val longitude: Double,
    val imageKey: String, // "mammal", "bird", "wilderness", "hero"
    val rareSpecies: Boolean = false
)

@Entity(tableName = "local_expedition_logs")
data class LocalExpeditionLogEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val speciesName: String,
    val scientificName: String,
    val category: String,
    val conservationStatus: String,
    val notes: String,
    val latitude: Double,
    val longitude: Double,
    val locationName: String,
    val hasPhoto: Boolean,
    val hasVoiceMemo: Boolean,
    val voiceDurationSec: Long,
    val localPhotoPath: String?,
    val localAudioPath: String?,
    val capturedAtMillis: Long,
    val syncStatus: String = "PENDING" // PENDING, SYNCED, ERROR
)

@Entity(tableName = "cached_map_regions")
data class CachedMapRegionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val country: String,
    val centerLat: Double,
    val centerLng: Double,
    val zoomLevel: Int,
    val tileCount: Int,
    val cacheSizeKb: Long,
    val cachedAtMillis: Long,
    val highlights: String,
    val bestSeason: String
)

@Keep
@IgnoreExtraProperties
data class ResearcherProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val preferredLanguage: String = "en",
    val rareAlertsEnabled: Boolean = true,
    val darkMode: String = "system",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteExpeditionLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val speciesName: String = "",
    val scientificName: String = "",
    val category: String = "Mammal",
    val conservationStatus: String = "LC",
    val notes: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationName: String = "",
    val hasPhoto: Boolean = false,
    val hasVoiceMemo: Boolean = false,
    val voiceDurationSec: Long = 0L,
    val localPhotoPath: String? = null,
    val localAudioPath: String? = null,
    val capturedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunitySighting(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val speciesName: String = "",
    val scientificName: String = "",
    val region: String = "",
    val category: String = "Bird",
    val conservationStatus: String = "LC",
    val rareAlert: Boolean = false,
    val description: String = "",
    val expertTip: String = "",
    val visibility: String = "public",
    val verificationsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IdentificationTip(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val tipText: String = "",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class AiIdentificationResult(
    val commonName: String,
    val scientificName: String,
    val localNames: List<String>,
    val category: String,
    val confidencePercent: Int,
    val habitat: String,
    val diet: String,
    val lifespan: String,
    val conservationStatus: String,
    val identificationTips: String,
    val fieldFact: String,
    val sightseeingAreas: List<String>
)

data class SightseeingAreaSuggestion(
    val parkName: String,
    val countryRegion: String,
    val bestSeason: String,
    val targetWildlife: List<String>,
    val latitude: Double,
    val longitude: Double,
    val visitorTip: String
)

data class AppPreferencesState(
    val darkMode: String = "system", // system, light, dark
    val language: String = "en", // en, es, fr, hi, sw
    val offlineMode: Boolean = false,
    val rareAlertsEnabled: Boolean = true
)
