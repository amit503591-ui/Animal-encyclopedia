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
    val bestSeason: String,
    val mapStyle: String = "terrain", // terrain (OpenTopoMap), standard (OSM)
    val minElevationM: Int = 0,
    val maxElevationM: Int = 0,
    val terrainProfileCsv: String = "" // 9-point elevation relief samples in meters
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

@Entity(tableName = "cached_weather_forecasts")
data class CachedWeatherForecastEntity(
    @PrimaryKey val regionId: String,
    val regionName: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val elevationMeters: Double,
    val fetchedAtMillis: Long,
    val currentTempC: Double,
    val apparentTempC: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val windGustsKmh: Double,
    val windDirectionDeg: Int,
    val surfacePressureHpa: Double,
    val pressureTrend: String, // Rising, Steady, Falling
    val cloudCoverPercent: Int,
    val visibilityMeters: Double,
    val uvIndexMax: Double,
    val weatherCode: Int,
    val fieldSafetyLevel: String, // OPTIMAL, CAUTION, HAZARD
    val fieldAdvisory: String,
    val wildlifeWindowNote: String,
    val sunriseTime: String,
    val sunsetTime: String,
    val hourlyJson: String,
    val dailyJson: String,
    val radarZoom: Int,
    val radarFrameTimestampsCsv: String,
    val radarFrameLabelsCsv: String,
    val radarTileCount: Int,
    val radarCacheSizeKb: Long
)

data class HourlyWeatherPoint(
    val timeLabel: String,
    val tempC: Double,
    val precipProbPercent: Int,
    val precipMm: Double,
    val windKmh: Double,
    val pressureHpa: Double,
    val weatherCode: Int
)

data class DailyWeatherPoint(
    val dateLabel: String,
    val weatherCode: Int,
    val tempMaxC: Double,
    val tempMinC: Double,
    val precipProbMax: Int,
    val precipSumMm: Double,
    val windMaxKmh: Double,
    val uvMax: Double,
    val sunrise: String,
    val sunset: String
)

@Entity(tableName = "expedition_gear_items")
data class ExpeditionGearItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String, // Survival, Navigation, Optics & Field, First Aid, Shelter & Clothing, Water & Food, Power & Audio
    val quantity: Int = 1,
    val weightGrams: Int = 0,
    val isEssential: Boolean = false,
    val isPacked: Boolean = false,
    val notes: String = "",
    val biomeTag: String = "Core",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "expedition_tracks")
data class ExpeditionTrackEntity(
    @PrimaryKey val id: String,
    val name: String,
    val regionName: String,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val distanceMeters: Double,
    val elevationGainMeters: Double,
    val pointCount: Int,
    val pointsJson: String, // JSON array of {lat, lng, alt, ts}
    val notes: String = ""
)

data class TrackBreadcrumbPoint(
    val lat: Double,
    val lng: Double,
    val altitudeM: Double,
    val timestampMillis: Long
)



