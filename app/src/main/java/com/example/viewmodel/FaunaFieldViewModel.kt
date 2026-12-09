package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.BiomeGearKit
import com.example.data.local.FaunaDatabase
import com.example.data.local.GearKitPresets
import com.example.data.local.WildlifeSeedData
import com.example.data.model.AiIdentificationResult
import com.example.data.model.AppPreferencesState
import com.example.data.model.CachedMapRegionEntity
import com.example.data.model.CachedWeatherForecastEntity
import com.example.data.model.CommunitySighting
import com.example.data.model.ExpeditionGearItemEntity
import com.example.data.model.ExpeditionTrackEntity
import com.example.data.model.IdentificationTip
import com.example.data.model.LocalExpeditionLogEntity
import com.example.data.model.SightseeingAreaSuggestion
import com.example.data.model.TrackBreadcrumbPoint
import com.example.data.model.UiState
import com.example.data.model.WildlifeSpeciesEntity
import com.example.data.remote.FaunaFirestoreRepository
import com.example.data.remote.WildlifeAiRepository
import com.example.ui.components.serializeTrackPoints
import com.example.util.ConnectivityMonitor
import com.example.util.OfflineMapTileManager
import com.example.util.WildernessRegionPreset
import com.example.util.WildernessWeatherManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private const val VM_TAG = "FaunaFieldVM"

class FaunaFieldViewModel(
    private val currentUserId: String,
    val isGuest: Boolean,
    private val database: FaunaDatabase,
    private val firestoreRepository: FaunaFirestoreRepository,
    private val aiRepository: WildlifeAiRepository,
    private val preferences: AppPreferences,
    private val connectivityMonitor: ConnectivityMonitor,
    private val mapTileManager: OfflineMapTileManager,
    private val weatherManager: WildernessWeatherManager,
    private val onRareAlertReceived: (speciesName: String, region: String, status: String) -> Unit
) : ViewModel() {

    val prefsState: StateFlow<AppPreferencesState> = preferences.state.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = AppPreferencesState()
    )

    val deviceOnline: StateFlow<Boolean> = connectivityMonitor.observeOnline().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = connectivityMonitor.isCurrentlyOnline()
    )

    val isEffectiveOnline: StateFlow<Boolean> = combine(deviceOnline, prefsState) { online, prefs ->
        online && !prefs.offlineMode
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = connectivityMonitor.isCurrentlyOnline()
    )

    // --- Encyclopedia Search & Filters ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedStatus = MutableStateFlow("All")
    val selectedStatus: StateFlow<String> = _selectedStatus.asStateFlow()

    val allSpecies: StateFlow<List<WildlifeSpeciesEntity>> = database.speciesDao()
        .observeAllSpecies()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val filteredSpecies: StateFlow<List<WildlifeSpeciesEntity>> = combine(
        allSpecies,
        _searchQuery,
        _selectedCategory,
        _selectedStatus
    ) { species, query, category, status ->
        val q = query.trim().lowercase()
        species.filter { item ->
            val matchesCategory = category == "All" || item.category.equals(category, ignoreCase = true)
            val matchesStatus = status == "All" || item.conservationStatus.equals(status, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                item.commonName.lowercase().contains(q) ||
                item.scientificName.lowercase().contains(q) ||
                item.localNames.lowercase().contains(q) ||
                item.habitat.lowercase().contains(q) ||
                item.region.lowercase().contains(q)
            matchesCategory && matchesStatus && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    // --- Expedition Logs & Offline Sync Queue ---
    val expeditionLogs: StateFlow<List<LocalExpeditionLogEntity>> = database.expeditionDao()
        .observeLogsForUser(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val pendingSyncCount: StateFlow<Int> = database.expeditionDao()
        .observePendingCount(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = 0
        )

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    // --- AI Species Identification ---
    private val _aiIdState = MutableStateFlow<UiState<AiIdentificationResult>>(UiState.Idle)
    val aiIdState: StateFlow<UiState<AiIdentificationResult>> = _aiIdState.asStateFlow()

    // --- AI Sightseeing Suggestions ---
    private val _sightseeingState = MutableStateFlow<UiState<List<SightseeingAreaSuggestion>>>(UiState.Idle)
    val sightseeingState: StateFlow<UiState<List<SightseeingAreaSuggestion>>> = _sightseeingState.asStateFlow()

    // --- Offline Cached Maps ---
    val cachedMapRegions: StateFlow<List<CachedMapRegionEntity>> = database.cachedMapDao()
        .observeCachedRegions()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val mapPresets: List<WildernessRegionPreset> = mapTileManager.presets

    private val _cachingRegionId = MutableStateFlow<String?>(null)
    val cachingRegionId: StateFlow<String?> = _cachingRegionId.asStateFlow()

    // --- Offline Cached Wilderness Weather & Precipitation Radar ---
    val cachedWeatherForecasts: StateFlow<List<CachedWeatherForecastEntity>> = database.cachedWeatherDao()
        .observeCachedWeather()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _cachingWeatherRegionId = MutableStateFlow<String?>(null)
    val cachingWeatherRegionId: StateFlow<String?> = _cachingWeatherRegionId.asStateFlow()

    // --- Offline Expedition Gear & Survival Checklist ---
    val gearChecklistItems: StateFlow<List<ExpeditionGearItemEntity>> = database.gearChecklistDao()
        .observeAllGear()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    // --- Offline GPS Breadcrumb Transect Tracks ---
    val savedTracks: StateFlow<List<ExpeditionTrackEntity>> = database.trackDao()
        .observeAllTracks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    // --- Community Forum (Two-Tier Flow Error Unwrapping; never attaches listener in Guest Mode) ---
    private val notifiedRareIds = mutableSetOf<String>()

    val communitySightingsState: StateFlow<UiState<List<CommunitySighting>>> =
        if (isGuest) {
            MutableStateFlow<UiState<List<CommunitySighting>>>(UiState.Idle).asStateFlow()
        } else {
            firestoreRepository.observePublicCommunitySightings()
                .map<List<CommunitySighting>, UiState<List<CommunitySighting>>> { list ->
                    if (prefsState.value.rareAlertsEnabled) {
                        list.filter { it.rareAlert && it.id.isNotBlank() && it.authorId != currentUserId }
                            .take(1)
                            .forEach { rare ->
                                if (notifiedRareIds.add(rare.id)) {
                                    onRareAlertReceived(rare.speciesName, rare.region, rare.conservationStatus)
                                }
                            }
                    }
                    UiState.Success(list)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(VM_TAG, "Error observing community sightings", rootError)
                    emit(UiState.Error(rootError.localizedMessage ?: "Failed to load community sightings"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5000L),
                    initialValue = UiState.Loading
                )
        }

    private val _selectedSightingTips = MutableStateFlow<UiState<List<IdentificationTip>>>(UiState.Idle)
    val selectedSightingTips: StateFlow<UiState<List<IdentificationTip>>> = _selectedSightingTips.asStateFlow()
    private var tipsJob: Job? = null

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    companion object {
        const val GUEST_USER_ID = "guest_local"
    }

    init {
        seedOfflineEncyclopediaIfNeeded()
        seedGearChecklistIfNeeded()
        if (!isGuest) {
            viewModelScope.launch {
                migrateGuestLogsIfPresent()
                observeCloudExpeditionMerge()
                autoSyncWhenConnectionRestored()
            }
        }
    }

    private fun seedGearChecklistIfNeeded() {
        viewModelScope.launch {
            try {
                if (database.gearChecklistDao().getCount() == 0) {
                    database.gearChecklistDao().insertAllIgnoreExisting(GearKitPresets.coreStarterKit())
                }
            } catch (e: Exception) {
                Log.e(VM_TAG, "Failed to seed offline gear checklist", e)
            }
        }
    }

    private suspend fun migrateGuestLogsIfPresent() {
        try {
            database.expeditionDao().migrateGuestLogsToUser(GUEST_USER_ID, currentUserId)
        } catch (e: Exception) {
            Log.w(VM_TAG, "Guest log migration skipped", e)
        }
    }

    private fun seedOfflineEncyclopediaIfNeeded() {
        viewModelScope.launch {
            try {
                if (database.speciesDao().getCount() == 0) {
                    database.speciesDao().insertAll(WildlifeSeedData.initialSpecies)
                }
            } catch (e: Exception) {
                Log.e(VM_TAG, "Failed to seed offline species catalog", e)
            }
        }
    }

    private fun observeCloudExpeditionMerge() {
        viewModelScope.launch {
            firestoreRepository.observeUserExpeditionLogs(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(VM_TAG, "Cloud expedition sync listener paused/errored", firestoreError ?: error)
                }
                .collect { remoteLogs ->
                    val mapped = remoteLogs.map { remote ->
                        LocalExpeditionLogEntity(
                            id = remote.id,
                            userId = remote.userId.ifBlank { currentUserId },
                            speciesName = remote.speciesName,
                            scientificName = remote.scientificName,
                            category = remote.category,
                            conservationStatus = remote.conservationStatus,
                            notes = remote.notes,
                            latitude = remote.latitude,
                            longitude = remote.longitude,
                            locationName = remote.locationName,
                            hasPhoto = remote.hasPhoto,
                            hasVoiceMemo = remote.hasVoiceMemo,
                            voiceDurationSec = remote.voiceDurationSec,
                            localPhotoPath = remote.localPhotoPath,
                            localAudioPath = remote.localAudioPath,
                            capturedAtMillis = remote.capturedAtMillis,
                            syncStatus = "SYNCED"
                        )
                    }
                    if (mapped.isNotEmpty()) {
                        database.expeditionDao().upsertAll(mapped)
                    }
                }
        }
    }

    private fun autoSyncWhenConnectionRestored() {
        viewModelScope.launch {
            isEffectiveOnline.collect { online ->
                if (online) {
                    syncPendingLogsNow(silent = true)
                }
            }
        }
    }

    fun updateSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun selectCategory(cat: String) {
        _selectedCategory.value = cat
    }

    fun selectStatus(status: String) {
        _selectedStatus.value = status
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun setDarkMode(mode: String) {
        viewModelScope.launch { preferences.setDarkMode(mode) }
    }

    fun setLanguage(langCode: String) {
        viewModelScope.launch { preferences.setLanguage(langCode) }
    }

    fun setOfflineMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setOfflineMode(enabled)
            if (!enabled && deviceOnline.value && !isGuest) {
                syncPendingLogsNow(silent = false)
            }
        }
    }

    fun setRareAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setRareAlertsEnabled(enabled) }
    }

    // --- AI Photo, Track/Sign & Acoustic Call Identification ---
    fun identifyPhoto(bitmap: Bitmap) {
        if (!isEffectiveOnline.value) {
            _aiIdState.value = UiState.Error("Offline Mode is active or no internet connection. Switch online to run Gemini photo identification, or browse the Offline Field Guide.")
            return
        }
        viewModelScope.launch {
            _aiIdState.value = UiState.Loading
            try {
                val result = aiRepository.identifySpeciesFromPhoto(bitmap, prefsState.value.language)
                _aiIdState.value = UiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "AI species identification timed out", e)
                _aiIdState.value = UiState.Error("Identification timed out. Please retry with a clearer photo.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "AI species identification failed", e)
                _aiIdState.value = UiState.Error(e.localizedMessage ?: "Identification failed.")
            }
        }
    }

    fun identifyTrackOrSign(bitmap: Bitmap, signType: String, measuredCm: Float) {
        if (!isEffectiveOnline.value) {
            _aiIdState.value = UiState.Error("Offline Mode is active or no internet connection. Go online to run Gemini track & sign analysis.")
            return
        }
        viewModelScope.launch {
            _aiIdState.value = UiState.Loading
            try {
                val result = aiRepository.identifyTrackOrSignFromPhoto(
                    bitmap = bitmap,
                    signType = signType,
                    measuredCm = measuredCm,
                    languageCode = prefsState.value.language
                )
                _aiIdState.value = UiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Track identification timed out", e)
                _aiIdState.value = UiState.Error("Track identification timed out. Please retry with a closer photo.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Track identification failed", e)
                _aiIdState.value = UiState.Error(e.localizedMessage ?: "Track & sign identification failed.")
            }
        }
    }

    fun identifyAudioCall(audioFile: File) {
        if (!isEffectiveOnline.value) {
            _aiIdState.value = UiState.Error("Offline Mode is active or no internet connection. Recording saved locally — go online to identify the call with Gemini.")
            return
        }
        viewModelScope.launch {
            _aiIdState.value = UiState.Loading
            try {
                val bytes = withContext(Dispatchers.IO) {
                    if (!audioFile.exists() || audioFile.length() == 0L) null else audioFile.readBytes()
                }
                if (bytes == null) {
                    _aiIdState.value = UiState.Error("Audio recording file is empty. Please record a 4–15 second clip.")
                    return@launch
                }
                if (bytes.size > 18 * 1024 * 1024) {
                    _aiIdState.value = UiState.Error("Audio clip is too large (>18 MB). Please record a shorter clip.")
                    return@launch
                }
                val result = aiRepository.identifyWildlifeFromAudio(
                    audioBytes = bytes,
                    mimeType = "audio/mp4",
                    languageCode = prefsState.value.language
                )
                _aiIdState.value = UiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Acoustic call identification timed out", e)
                _aiIdState.value = UiState.Error("Acoustic analysis timed out. Please retry with a clearer recording.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Acoustic call identification failed", e)
                _aiIdState.value = UiState.Error(e.localizedMessage ?: "Acoustic call identification failed.")
            }
        }
    }

    fun resetAiIdentification() {
        _aiIdState.value = UiState.Idle
    }

    fun saveAiResultToOfflineGuide(result: AiIdentificationResult) {
        viewModelScope.launch {
            val slug = result.commonName.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(32)
            val entity = WildlifeSpeciesEntity(
                id = "ai_${slug}_${System.currentTimeMillis() % 10000}",
                commonName = result.commonName,
                scientificName = result.scientificName.ifBlank { "Species incertae sedis" },
                localNames = result.localNames.joinToString(", ").ifBlank { result.commonName },
                category = result.category,
                conservationStatus = result.conservationStatus,
                habitat = result.habitat.ifBlank { "Field observation" },
                diet = result.diet.ifBlank { "Varied" },
                lifespan = result.lifespan.ifBlank { "Unknown" },
                region = result.sightseeingAreas.firstOrNull() ?: "Global",
                activityPattern = "Field Identified",
                sizeWeight = "AI Confidence: ${result.confidencePercent}%",
                identificationTips = result.identificationTips.ifBlank { result.fieldFact },
                sightseeingAreas = result.sightseeingAreas.joinToString(", "),
                latitude = 0.0,
                longitude = 0.0,
                imageKey = when (result.category) {
                    "Bird" -> "bird"
                    "Mammal" -> "mammal"
                    else -> "wilderness"
                },
                rareSpecies = result.conservationStatus in setOf("CR", "EN", "VU")
            )
            database.speciesDao().insertOne(entity)
            _statusBanner.value = "Saved ${result.commonName} to your Offline Field Guide."
        }
    }

    // --- Expedition Logging & Offline Sync ---
    fun addExpeditionLog(
        speciesName: String,
        scientificName: String,
        category: String,
        conservationStatus: String,
        notes: String,
        latitude: Double,
        longitude: Double,
        locationName: String,
        localPhotoPath: String?,
        localAudioPath: String?,
        voiceDurationSec: Long
    ) {
        viewModelScope.launch {
            val cleanId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val log = LocalExpeditionLogEntity(
                id = cleanId,
                userId = currentUserId,
                speciesName = speciesName.trim().take(120),
                scientificName = scientificName.trim().take(120),
                category = category,
                conservationStatus = conservationStatus,
                notes = notes.trim().take(2000),
                latitude = latitude,
                longitude = longitude,
                locationName = locationName.trim().ifBlank { "Field Coordinates" }.take(160),
                hasPhoto = !localPhotoPath.isNullOrBlank(),
                hasVoiceMemo = !localAudioPath.isNullOrBlank(),
                voiceDurationSec = voiceDurationSec.coerceAtLeast(0L),
                localPhotoPath = localPhotoPath,
                localAudioPath = localAudioPath,
                capturedAtMillis = System.currentTimeMillis(),
                syncStatus = "PENDING"
            )
            database.expeditionDao().upsertLog(log)
            if (isGuest) {
                _statusBanner.value = "Saved locally in Guest Mode. Sign in with Google to sync to cloud."
            } else if (isEffectiveOnline.value) {
                val res = firestoreRepository.upsertExpeditionLog(log)
                if (res.isSuccess) {
                    database.expeditionDao().updateSyncStatus(log.id, "SYNCED")
                    _statusBanner.value = "Expedition log saved and synced to cloud."
                } else {
                    database.expeditionDao().updateSyncStatus(log.id, "PENDING")
                    _statusBanner.value = "Saved locally — queued for cloud sync."
                }
            } else {
                _statusBanner.value = "Saved offline! Will auto-sync when connection returns."
            }
        }
    }

    fun deleteExpeditionLog(logId: String) {
        viewModelScope.launch {
            database.expeditionDao().deleteById(logId)
            if (!isGuest && isEffectiveOnline.value) {
                firestoreRepository.deleteExpeditionLog(logId)
            }
            _statusBanner.value = "Expedition log deleted."
        }
    }

    fun syncPendingLogsNow(silent: Boolean = false) {
        if (isGuest) {
            if (!silent) {
                _syncMessage.value = "Guest Mode stores logs locally. Sign in with Google to sync to cloud."
            }
            return
        }
        if (!isEffectiveOnline.value) {
            if (!silent) _syncMessage.value = "Offline — connect to internet and disable Offline Mode to sync."
            return
        }
        viewModelScope.launch {
            val pending = database.expeditionDao().getPendingLogs(currentUserId)
            if (pending.isEmpty()) {
                if (!silent) _syncMessage.value = "All expedition records are up to date."
                return@launch
            }
            _isSyncing.value = true
            var syncedCount = 0
            pending.forEach { log ->
                val result = firestoreRepository.upsertExpeditionLog(log)
                if (result.isSuccess) {
                    database.expeditionDao().updateSyncStatus(log.id, "SYNCED")
                    syncedCount++
                }
            }
            _isSyncing.value = false
            if (syncedCount > 0 || !silent) {
                _syncMessage.value = "Synced $syncedCount of ${pending.size} expedition records to cloud."
            }
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    // --- Community Forum ---
    fun createCommunitySighting(
        speciesName: String,
        scientificName: String,
        region: String,
        category: String,
        conservationStatus: String,
        rareAlert: Boolean,
        description: String,
        expertTip: String
    ) {
        if (isGuest) {
            _statusBanner.value = "Sign in with Google to post sightings in the Community Forum."
            return
        }
        if (!isEffectiveOnline.value) {
            _statusBanner.value = "Community posting requires an active online connection."
            return
        }
        viewModelScope.launch {
            val res = firestoreRepository.createCommunitySighting(
                speciesName = speciesName,
                scientificName = scientificName,
                region = region,
                category = category,
                conservationStatus = conservationStatus,
                rareAlert = rareAlert,
                description = description,
                expertTip = expertTip
            )
            if (res.isSuccess) {
                _statusBanner.value = if (rareAlert) {
                    "Rare Species Alert published to Community Forum!"
                } else {
                    "Sighting published to Community Forum."
                }
                if (rareAlert && prefsState.value.rareAlertsEnabled) {
                    onRareAlertReceived(speciesName, region, conservationStatus)
                }
            } else {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to post sighting."
            }
        }
    }

    fun verifySighting(postId: String) {
        if (isGuest) {
            _statusBanner.value = "Sign in with Google to verify community sightings."
            return
        }
        viewModelScope.launch {
            val res = firestoreRepository.verifyCommunitySighting(postId)
            if (res.isSuccess) {
                _statusBanner.value = "Sighting peer-verified (+1)."
            } else {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Verification failed."
            }
        }
    }

    fun observeTips(postId: String) {
        tipsJob?.cancel()
        if (isGuest) {
            _selectedSightingTips.value = UiState.Idle
            return
        }
        tipsJob = viewModelScope.launch {
            _selectedSightingTips.value = UiState.Loading
            firestoreRepository.observeTipsForSighting(postId)
                .map<List<IdentificationTip>, UiState<List<IdentificationTip>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Unable to load tips"))
                }
                .collect { _selectedSightingTips.value = it }
        }
    }

    fun postExpertTip(postId: String, tipText: String) {
        if (isGuest) {
            _statusBanner.value = "Sign in with Google to post expert tips."
            return
        }
        viewModelScope.launch {
            val res = firestoreRepository.addExpertTip(postId, tipText)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to add tip."
            }
        }
    }

    // --- Offline Map Caching (Topographic Terrain + Standard) & AI Sightseeing Suggestions ---
    fun cacheWildernessRegion(preset: WildernessRegionPreset, mapStyle: String = "terrain") {
        viewModelScope.launch {
            _cachingRegionId.value = preset.id
            val result = mapTileManager.cacheRegionTiles(preset, mapStyle)
            _cachingRegionId.value = null
            result.onSuccess { entity ->
                database.cachedMapDao().upsertRegion(entity)
                val styleLabel = if (entity.mapStyle == "terrain") "Topo Terrain" else "Standard"
                val elevNote = if (entity.maxElevationM > 0 || entity.minElevationM != 0) {
                    " · Elev ${entity.minElevationM}–${entity.maxElevationM}m"
                } else ""
                _statusBanner.value = "Cached ${entity.name} [$styleLabel] (${entity.tileCount} tiles, ${entity.cacheSizeKb} KB$elevNote)."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Map caching failed."
            }
        }
    }

    fun deleteCachedRegion(id: String) {
        viewModelScope.launch {
            database.cachedMapDao().deleteRegion(id)
            _statusBanner.value = "Removed offline map cache."
        }
    }

    // --- Offline GPS Breadcrumb Transect Tracks ---
    fun saveExpeditionTrack(
        name: String,
        regionName: String,
        startedAtMillis: Long,
        endedAtMillis: Long,
        distanceMeters: Double,
        elevationGainMeters: Double,
        points: List<TrackBreadcrumbPoint>,
        notes: String
    ) {
        viewModelScope.launch {
            val cleanId = "trk_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val entity = ExpeditionTrackEntity(
                id = cleanId,
                name = name.trim().ifBlank { "Field Transect" }.take(120),
                regionName = regionName.trim().ifBlank { "Backcountry Sector" }.take(120),
                startedAtMillis = startedAtMillis,
                endedAtMillis = endedAtMillis,
                distanceMeters = distanceMeters.coerceAtLeast(0.0),
                elevationGainMeters = elevationGainMeters.coerceAtLeast(0.0),
                pointCount = points.size,
                pointsJson = serializeTrackPoints(points),
                notes = notes.trim().take(600)
            )
            database.trackDao().upsertTrack(entity)
            _statusBanner.value = "Saved offline GPS transect \"${entity.name}\" (${entity.pointCount} points)."
        }
    }

    fun deleteExpeditionTrack(trackId: String) {
        viewModelScope.launch {
            database.trackDao().deleteTrack(trackId)
            _statusBanner.value = "Removed GPS transect track."
        }
    }

    fun cacheWildernessWeather(
        regionId: String,
        regionName: String,
        country: String,
        latitude: Double,
        longitude: Double
    ) {
        if (!isEffectiveOnline.value) {
            _statusBanner.value = "Go online to download a fresh 7-day wilderness weather & radar pack."
            return
        }
        viewModelScope.launch {
            _cachingWeatherRegionId.value = regionId
            val result = weatherManager.fetchAndCacheWildernessWeather(
                regionId = regionId,
                regionName = regionName,
                country = country,
                latitude = latitude,
                longitude = longitude
            )
            _cachingWeatherRegionId.value = null
            result.onSuccess { entity ->
                database.cachedWeatherDao().upsertWeather(entity)
                _statusBanner.value = "Cached offline weather & radar for ${entity.regionName} (${entity.radarCacheSizeKb} KB)."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Weather & radar caching failed."
            }
        }
    }

    fun cachePresetWeather(preset: WildernessRegionPreset) {
        cacheWildernessWeather(
            regionId = preset.id,
            regionName = preset.name,
            country = preset.country,
            latitude = preset.centerLat,
            longitude = preset.centerLng
        )
    }

    fun deleteCachedWeather(regionId: String) {
        viewModelScope.launch {
            database.cachedWeatherDao().deleteWeather(regionId)
            weatherManager.deleteCachedRadarFiles(regionId)
            _statusBanner.value = "Removed offline weather & radar pack."
        }
    }

    // --- Offline Gear & Survival Equipment Checklist ---
    fun toggleGearPacked(itemId: String, packed: Boolean) {
        viewModelScope.launch {
            database.gearChecklistDao().setPacked(itemId, packed)
        }
    }

    fun updateGearQuantity(itemId: String, quantity: Int) {
        viewModelScope.launch {
            database.gearChecklistDao().setQuantity(itemId, quantity.coerceIn(1, 99))
        }
    }

    fun saveGearItem(
        existingId: String?,
        name: String,
        category: String,
        quantity: Int,
        weightGrams: Int,
        isEssential: Boolean,
        notes: String,
        biomeTag: String = "Custom",
        isPacked: Boolean = false
    ) {
        val trimmedName = name.trim().take(100)
        if (trimmedName.isBlank()) return
        viewModelScope.launch {
            val id = existingId ?: "gear_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            database.gearChecklistDao().upsertItem(
                ExpeditionGearItemEntity(
                    id = id,
                    name = trimmedName,
                    category = category,
                    quantity = quantity.coerceIn(1, 99),
                    weightGrams = weightGrams.coerceIn(0, 50000),
                    isEssential = isEssential,
                    isPacked = isPacked,
                    notes = notes.trim().take(400),
                    biomeTag = biomeTag
                )
            )
            _statusBanner.value = if (existingId == null) {
                "Added \"$trimmedName\" to offline gear checklist."
            } else {
                "Updated \"$trimmedName\"."
            }
        }
    }

    fun deleteGearItem(itemId: String) {
        viewModelScope.launch {
            database.gearChecklistDao().deleteById(itemId)
            _statusBanner.value = "Removed gear item from checklist."
        }
    }

    fun loadBiomeGearKit(kit: BiomeGearKit) {
        viewModelScope.launch {
            database.gearChecklistDao().insertAllIgnoreExisting(kit.items)
            _statusBanner.value = "Added ${kit.name} survival kit (${kit.items.size} items) to offline checklist."
        }
    }

    fun resetGearChecklist() {
        viewModelScope.launch {
            database.gearChecklistDao().resetAllPacked()
            _statusBanner.value = "All gear items marked unpacked for your next expedition."
        }
    }

    fun suggestSightseeingAreas(query: String) {
        if (query.isBlank()) return
        if (!isEffectiveOnline.value) {
            _sightseeingState.value = UiState.Error("Go online to fetch live AI wildlife sightseeing recommendations.")
            return
        }
        viewModelScope.launch {
            _sightseeingState.value = UiState.Loading
            try {
                val results = aiRepository.suggestSightseeingAreas(query.trim(), prefsState.value.language)
                _sightseeingState.value = UiState.Success(results)
            } catch (e: TimeoutCancellationException) {
                _sightseeingState.value = UiState.Error("Sightseeing search timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Sightseeing AI failed", e)
                _sightseeingState.value = UiState.Error(e.localizedMessage ?: "Failed to suggest areas.")
            }
        }
    }
}
