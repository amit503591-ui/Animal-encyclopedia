package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.model.CachedMapRegionEntity
import com.example.data.model.CachedWeatherForecastEntity
import com.example.data.model.ExpeditionTrackEntity
import com.example.data.model.LocalExpeditionLogEntity
import com.example.data.model.SightseeingAreaSuggestion
import com.example.data.model.UiState
import com.example.ui.components.fieldInstrumentsAndSosSection
import com.example.ui.components.parseTrackPoints
import com.example.ui.components.wildernessWeatherRadarSection
import com.example.util.AppStrings
import com.example.util.OfflineMapTileManager
import com.example.util.WildernessRegionPreset
import com.example.util.WildernessWeatherManager
import java.util.Locale
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.tan

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreMapsScreen(
    cachedRegions: List<CachedMapRegionEntity>,
    cachedWeatherForecasts: List<CachedWeatherForecastEntity>,
    savedTracks: List<ExpeditionTrackEntity>,
    expeditionLogs: List<LocalExpeditionLogEntity>,
    presets: List<WildernessRegionPreset>,
    cachingRegionId: String?,
    cachingWeatherRegionId: String?,
    isOnline: Boolean,
    sightseeingState: UiState<List<SightseeingAreaSuggestion>>,
    tileManager: OfflineMapTileManager,
    weatherManager: WildernessWeatherManager,
    initialSightseeingQuery: String?,
    openSosRequest: Boolean,
    strings: AppStrings,
    onClearInitialQuery: () -> Unit,
    onClearOpenSosRequest: () -> Unit,
    onCachePreset: (WildernessRegionPreset, String) -> Unit,
    onDeleteCachedRegion: (String) -> Unit,
    onCachePresetWeather: (WildernessRegionPreset) -> Unit,
    onCacheCoordinatesWeather: (regionId: String, name: String, country: String, lat: Double, lng: Double) -> Unit,
    onDeleteCachedWeather: (String) -> Unit,
    onSuggestAreas: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    // 0 = Terrain Maps, 1 = Weather & Radar, 2 = Compass & SOS, 3 = Places
    var activeSection by rememberSaveable { mutableIntStateOf(0) }
    var selectedMapStyle by rememberSaveable { mutableStateOf("terrain") }
    var showContoursOverlay by rememberSaveable { mutableStateOf(true) }
    var showTrailOverlays by rememberSaveable { mutableStateOf(true) }

    var selectedRegionId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedRegion = remember(cachedRegions, selectedRegionId) {
        cachedRegions.firstOrNull { it.id == selectedRegionId } ?: cachedRegions.firstOrNull()
    }

    var selectedWeatherId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedForecast = remember(cachedWeatherForecasts, selectedWeatherId) {
        cachedWeatherForecasts.firstOrNull { it.regionId == selectedWeatherId }
            ?: cachedWeatherForecasts.firstOrNull()
    }
    var sightseeingQuery by remember { mutableStateOf(initialSightseeingQuery ?: "") }

    LaunchedEffect(initialSightseeingQuery) {
        if (!initialSightseeingQuery.isNullOrBlank()) {
            activeSection = 3
            sightseeingQuery = initialSightseeingQuery
            onSuggestAreas(initialSightseeingQuery)
            onClearInitialQuery()
        }
    }

    LaunchedEffect(openSosRequest) {
        if (openSosRequest) {
            activeSection = 2
            onClearOpenSosRequest()
        }
    }

    val cachedIds = remember(cachedRegions) { cachedRegions.map { it.id }.toSet() }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 4-Mode Switcher Bar: Terrain Maps | Weather & Radar | Compass & SOS | Places
        item(key = "explore_mode_switcher") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = activeSection == 0,
                    onClick = { activeSection = 0 },
                    leadingIcon = { Icon(Icons.Default.Terrain, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Terrain Maps", maxLines = 1) },
                    modifier = Modifier.testTag("explore_tab_maps")
                )
                FilterChip(
                    selected = activeSection == 1,
                    onClick = { activeSection = 1 },
                    leadingIcon = { Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Weather & Radar", maxLines = 1) },
                    modifier = Modifier.testTag("explore_tab_weather")
                )
                FilterChip(
                    selected = activeSection == 2,
                    onClick = { activeSection = 2 },
                    leadingIcon = { Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Compass & SOS", maxLines = 1) },
                    modifier = Modifier.testTag("explore_tab_compass_sos")
                )
                FilterChip(
                    selected = activeSection == 3,
                    onClick = { activeSection = 3 },
                    leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Places", maxLines = 1) },
                    modifier = Modifier.testTag("explore_tab_sightseeing")
                )
            }
        }

        when (activeSection) {
            0 -> {
                // Section 0: Offline Topographic Terrain Map Viewer
                item(key = "terrain_map_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.offlineMapsTitle, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Cache offline topographic terrain maps (OpenTopoMap contours & hillshading + 9-point elevation relief profiles) for zero-signal backcountry navigation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // Layer & Overlay Controls
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            FilterChip(
                                selected = selectedMapStyle == "terrain",
                                onClick = { selectedMapStyle = "terrain" },
                                leadingIcon = { Icon(Icons.Default.Terrain, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text("Topo Terrain") },
                                modifier = Modifier.testTag("map_style_terrain")
                            )
                            FilterChip(
                                selected = selectedMapStyle == "standard",
                                onClick = { selectedMapStyle = "standard" },
                                leadingIcon = { Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text("Standard OSM") },
                                modifier = Modifier.testTag("map_style_standard")
                            )
                            FilterChip(
                                selected = showContoursOverlay,
                                onClick = { showContoursOverlay = !showContoursOverlay },
                                leadingIcon = { Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text("Contours") },
                                modifier = Modifier.testTag("map_toggle_contours")
                            )
                            FilterChip(
                                selected = showTrailOverlays,
                                onClick = { showTrailOverlays = !showTrailOverlays },
                                leadingIcon = { Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text("Trails & Pins") },
                                modifier = Modifier.testTag("map_toggle_trails")
                            )
                        }
                    }
                }

                item(key = "terrain_map_canvas") {
                    val activeRegion = selectedRegion
                    val previewLat = activeRegion?.centerLat ?: 29.5300
                    val previewLng = activeRegion?.centerLng ?: 78.7747
                    val previewZoom = activeRegion?.zoomLevel ?: 10
                    val title = activeRegion?.name ?: "Jim Corbett Reserve (Select & cache below)"

                    OfflineWildernessMapCanvas(
                        title = title,
                        centerLat = previewLat,
                        centerLng = previewLng,
                        zoom = previewZoom,
                        mapStyle = selectedMapStyle,
                        showContours = showContoursOverlay,
                        showTrailOverlays = showTrailOverlays,
                        isCached = activeRegion != null,
                        tracks = savedTracks,
                        sightings = expeditionLogs,
                        tileManager = tileManager
                    )
                }

                // Terrain Elevation Relief Profile Card
                selectedRegion?.let { region ->
                    val elevations = region.terrainProfileCsv
                        .split(",")
                        .mapNotNull { it.trim().toIntOrNull() }
                    if (elevations.isNotEmpty() || region.maxElevationM > 0) {
                        item(key = "terrain_elevation_card") {
                            TerrainElevationProfileCard(
                                regionName = region.name,
                                mapStyle = region.mapStyle,
                                minElevM = region.minElevationM,
                                maxElevM = region.maxElevationM,
                                elevationSamples = elevations
                            )
                        }
                    }
                }

                // Cached regions summary
                if (cachedRegions.isNotEmpty()) {
                    item(key = "downloaded_maps_header") {
                        Text(
                            text = "Downloaded Offline Terrain Maps (${cachedRegions.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    items(cachedRegions, key = { "cached_${it.id}" }) { reg ->
                        val isSelected = selectedRegion?.id == reg.id
                        val styleBadge = if (reg.mapStyle == "terrain") "TOPO TERRAIN" else "STANDARD"
                        val elevRange = if (reg.maxElevationM > 0 || reg.minElevationM != 0) {
                            " · ${reg.minElevationM}–${reg.maxElevationM}m"
                        } else ""

                        Card(
                            onClick = {
                                selectedRegionId = reg.id
                                selectedMapStyle = reg.mapStyle
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.OfflinePin,
                                    contentDescription = "Offline map cached",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(reg.name, style = MaterialTheme.typography.titleSmall)
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = styleBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        "${reg.country} · ${reg.tileCount} tiles (${reg.cacheSizeKb} KB)$elevRange · Best: ${reg.bestSeason}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteCachedRegion(reg.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove cached map")
                                }
                            }
                        }
                    }
                }

                // Wilderness Reserve Presets to Cache Offline
                item(key = "presets_header") {
                    Text(
                        text = "Remote Wilderness Reserves to Cache (${if (selectedMapStyle == "terrain") "Topo Terrain" else "Standard"})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(presets, key = { it.id }) { preset ->
                    val alreadyCached = preset.id in cachedIds
                    val isDownloading = cachingRegionId == preset.id
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(preset.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${preset.country} · Best: ${preset.bestSeason}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    preset.highlights,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            if (isDownloading) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        selectedRegionId = preset.id
                                        onCachePreset(preset, selectedMapStyle)
                                    },
                                    modifier = Modifier.testTag("cache_region_${preset.id}")
                                ) {
                                    Icon(
                                        imageVector = if (alreadyCached) Icons.Default.CheckCircle else Icons.Default.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (alreadyCached) "Update" else strings.cacheRegionOffline)
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                wildernessWeatherRadarSection(
                    cachedForecasts = cachedWeatherForecasts,
                    selectedForecast = selectedForecast,
                    presets = presets,
                    cachingWeatherRegionId = cachingWeatherRegionId,
                    isOnline = isOnline,
                    weatherManager = weatherManager,
                    onSelectForecast = { selectedWeatherId = it.regionId },
                    onCachePresetWeather = { preset ->
                        selectedWeatherId = preset.id
                        onCachePresetWeather(preset)
                    },
                    onCacheCoordinatesWeather = { id, name, country, lat, lng ->
                        selectedWeatherId = id
                        onCacheCoordinatesWeather(id, name, country, lat, lng)
                    },
                    onDeleteCachedWeather = onDeleteCachedWeather
                )
            }

            2 -> {
                fieldInstrumentsAndSosSection(
                    latestCachedWeather = cachedWeatherForecasts.firstOrNull(),
                    onShowMessage = onShowMessage
                )
            }

            else -> {
                // Section 3: AI Wildlife Sightseeing Advisor
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(strings.aiSightseeingTitle, style = MaterialTheme.typography.headlineSmall)
                        }
                        Text(
                            text = "Enter a species, biome, or country to discover top wildlife sightseeing sanctuaries and cache their topo terrain maps or weather offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = sightseeingQuery,
                                onValueChange = { sightseeingQuery = it },
                                placeholder = { Text("e.g. Snow Leopard, Costa Rica birds...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sightseeing_query_input")
                            )
                            Button(
                                onClick = { onSuggestAreas(sightseeingQuery) },
                                enabled = sightseeingQuery.isNotBlank() && sightseeingState !is UiState.Loading,
                                modifier = Modifier.testTag("suggest_sightseeing_button")
                            ) {
                                Text("Go")
                            }
                        }

                        // Quick topic chips
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Bengal Tiger India", "Cloud Forest Birds", "East Africa Safari", "Arctic Owls").forEach { topic ->
                                AssistChip(
                                    onClick = {
                                        sightseeingQuery = topic
                                        onSuggestAreas(topic)
                                    },
                                    label = { Text(topic) }
                                )
                            }
                        }
                    }
                }

                when (sightseeingState) {
                    UiState.Idle -> Unit
                    UiState.Loading -> {
                        item {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxWidth().padding(24.dp)
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = sightseeingState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                    is UiState.Success -> {
                        items(sightseeingState.data) { area ->
                            val slug = "ai_${area.parkName.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(20)}"
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(area.parkName, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        "${area.countryRegion} · Best: ${area.bestSeason}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (area.targetWildlife.isNotEmpty()) {
                                        Text(
                                            text = "Target wildlife: ${area.targetWildlife.joinToString(" · ")}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    if (area.visitorTip.isNotBlank()) {
                                        Text(
                                            text = area.visitorTip,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = String.format(Locale.US, "%.4f, %.4f", area.latitude, area.longitude),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                selectedRegionId = slug
                                                activeSection = 0
                                                onCachePreset(
                                                    WildernessRegionPreset(
                                                        id = slug,
                                                        name = area.parkName,
                                                        country = area.countryRegion,
                                                        centerLat = area.latitude,
                                                        centerLng = area.longitude,
                                                        zoom = 10,
                                                        highlights = area.targetWildlife.joinToString(", "),
                                                        bestSeason = area.bestSeason
                                                    ),
                                                    "terrain"
                                                )
                                            }
                                        ) {
                                            Icon(Icons.Default.Terrain, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Cache Topo Map")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                selectedWeatherId = slug
                                                activeSection = 1
                                                onCacheCoordinatesWeather(
                                                    slug,
                                                    area.parkName,
                                                    area.countryRegion,
                                                    area.latitude,
                                                    area.longitude
                                                )
                                            }
                                        ) {
                                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Weather & Radar")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun TerrainElevationProfileCard(
    regionName: String,
    mapStyle: String,
    minElevM: Int,
    maxElevM: Int,
    elevationSamples: List<Int>
) {
    val reliefM = (maxElevM - minElevM).coerceAtLeast(0)
    val lineColor = MaterialTheme.colorScheme.primary
    val fillTop = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val fillBottom = MaterialTheme.colorScheme.primary.copy(alpha = 0.04f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Terrain,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Offline Terrain Relief Profile", style = MaterialTheme.typography.titleSmall)
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (mapStyle == "terrain") "CONTOUR + DEM" else "DEM CACHED",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Valley Floor", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${minElevM} m", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Vertical Relief", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("+${reliefM} m", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("High Ridge", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${maxElevM} m", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            if (elevationSamples.size >= 2) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                ) {
                    val minV = elevationSamples.min().toFloat()
                    val maxV = elevationSamples.max().toFloat()
                    val span = (maxV - minV).coerceAtLeast(25f)
                    val padX = 12f
                    val padY = 10f
                    val plotW = size.width - padX * 2
                    val plotH = size.height - padY * 2

                    // Horizontal elevation reference lines
                    for (i in 0..2) {
                        val y = padY + plotH * (i / 2f)
                        drawLine(gridColor, Offset(padX, y), Offset(size.width - padX, y), strokeWidth = 1f)
                    }

                    val pts = elevationSamples.mapIndexed { idx, elev ->
                        val x = padX + plotW * (idx.toFloat() / (elevationSamples.size - 1))
                        val normY = ((elev - minV) / span).coerceIn(0f, 1f)
                        val y = size.height - padY - normY * plotH
                        Offset(x, y)
                    }

                    val fillPath = Path().apply {
                        moveTo(pts.first().x, size.height - padY)
                        pts.forEach { lineTo(it.x, it.y) }
                        lineTo(pts.last().x, size.height - padY)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(listOf(fillTop, fillBottom))
                    )

                    val ridgePath = Path().apply {
                        pts.forEachIndexed { idx, p ->
                            if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                        }
                    }
                    drawPath(
                        path = ridgePath,
                        color = lineColor,
                        style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    pts.forEach { p ->
                        drawCircle(color = lineColor, radius = 4f, center = p)
                    }
                }
            }

            Text(
                text = "Sampled 3×3 terrain elevation grid around $regionName — works 100% offline.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun projectLatLngToGridOffset(
    lat: Double,
    lng: Double,
    centerTileX: Int,
    centerTileY: Int,
    zoom: Int,
    canvasWidth: Float,
    canvasHeight: Float
): Offset? {
    val n = (1 shl zoom).toDouble()
    val exactX = (lng + 180.0) / 360.0 * n
    val latRad = Math.toRadians(lat.coerceIn(-85.0, 85.0))
    val exactY = (1.0 - asinh(tan(latRad)) / PI) / 2.0 * n

    val minTileX = (centerTileX - 1).toDouble()
    val minTileY = (centerTileY - 1).toDouble()
    val relX = (exactX - minTileX) / 3.0
    val relY = (exactY - minTileY) / 3.0

    if (relX < -0.1 || relX > 1.1 || relY < -0.1 || relY > 1.1) return null
    return Offset((relX * canvasWidth).toFloat(), (relY * canvasHeight).toFloat())
}

@Composable
private fun OfflineWildernessMapCanvas(
    title: String,
    centerLat: Double,
    centerLng: Double,
    zoom: Int,
    mapStyle: String,
    showContours: Boolean,
    showTrailOverlays: Boolean,
    isCached: Boolean,
    tracks: List<ExpeditionTrackEntity>,
    sightings: List<LocalExpeditionLogEntity>,
    tileManager: OfflineMapTileManager
) {
    val gridBitmaps = remember(centerLat, centerLng, zoom, mapStyle, isCached) {
        tileManager.loadCachedGridBitmaps(centerLat, centerLng, zoom, mapStyle)
    }
    val (centerTileX, centerTileY) = remember(centerLat, centerLng, zoom) {
        tileManager.latLngToTile(centerLat, centerLng, zoom)
    }
    val parsedTracks = remember(tracks) {
        tracks.map { parseTrackPoints(it.pointsJson) }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Topographic field map base
                drawRect(color = Color(0xFF1A3327))

                // Draw cached 3x3 Terrain (OpenTopoMap) or Standard (OSM) tiles
                val tileW = (size.width / 3f).toInt().coerceAtLeast(1)
                val tileH = (size.height / 3f).toInt().coerceAtLeast(1)
                var hasAnyTile = false
                gridBitmaps.forEachIndexed { rowIdx, row ->
                    row.forEachIndexed { colIdx, bmp ->
                        if (bmp != null) {
                            hasAnyTile = true
                            drawImage(
                                image = bmp.asImageBitmap(),
                                dstOffset = IntOffset(colIdx * tileW, rowIdx * tileH),
                                dstSize = IntSize(tileW + 2, tileH + 2)
                            )
                        }
                    }
                }

                // Vector contour & coordinate grid overlay (always shown in preview or when Contours enabled)
                if (!hasAnyTile || showContours) {
                    val contourAlpha = if (hasAnyTile) 0.18f else 0.30f
                    val contourColor = Color(0xFF9CD9B4).copy(alpha = contourAlpha)
                    for (r in 1..6) {
                        drawCircle(
                            color = contourColor,
                            radius = r * 48f,
                            center = Offset(size.width * 0.54f, size.height * 0.46f),
                            style = Stroke(width = if (r % 2 == 0) 2.2f else 1.2f)
                        )
                    }
                    for (i in 1..4) {
                        val x = size.width * i / 5f
                        val y = size.height * i / 5f
                        drawLine(contourColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        drawLine(contourColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    }
                }

                // Overlay recorded GPS tracks and geo-tagged sighting pins within this viewport
                if (showTrailOverlays) {
                    parsedTracks.forEach { points ->
                        val projected = points.mapNotNull { pt ->
                            projectLatLngToGridOffset(pt.lat, pt.lng, centerTileX, centerTileY, zoom, size.width, size.height)
                        }
                        if (projected.size >= 2) {
                            val trailPath = Path().apply {
                                projected.forEachIndexed { idx, offset ->
                                    if (idx == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                                }
                            }
                            drawPath(
                                path = trailPath,
                                color = Color(0xFFFFB74D),
                                style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }

                    sightings.forEach { log ->
                        if (log.latitude != 0.0 || log.longitude != 0.0) {
                            val pt = projectLatLngToGridOffset(log.latitude, log.longitude, centerTileX, centerTileY, zoom, size.width, size.height)
                            if (pt != null) {
                                drawCircle(color = Color(0xFF4CAF50), radius = 7f, center = pt)
                                drawCircle(color = Color.White, radius = 7f, center = pt, style = Stroke(width = 2.5f))
                            }
                        }
                    }
                }

                // Center sanctuary pin & reticle
                val cx = size.width / 2f
                val cy = size.height / 2f
                drawCircle(color = Color(0xFFEBC16B).copy(alpha = 0.28f), radius = 26f, center = Offset(cx, cy))
                drawCircle(color = Color(0xFFB55D30), radius = 9f, center = Offset(cx, cy))
                drawCircle(color = Color.White, radius = 9f, center = Offset(cx, cy), style = Stroke(width = 3f))
            }

            // Layer badge top-right
            Surface(
                color = Color(0xFF0E1C15).copy(alpha = 0.85f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Text(
                    text = if (mapStyle == "terrain") "TOPO TERRAIN" else "STANDARD OSM",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFEBC16B),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // Coordinate overlay pill
            Surface(
                color = Color(0xFF0E1C15).copy(alpha = 0.85f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Default.Explore,
                        contentDescription = null,
                        tint = Color(0xFFEBC16B),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(title, style = MaterialTheme.typography.labelLarge, color = Color.White)
                        Text(
                            text = "${String.format(Locale.US, "%.4f°, %.4f°", centerLat, centerLng)} · Z$zoom · ${if (isCached) "OFFLINE READY" else "PREVIEW"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCDE8D5)
                        )
                    }
                }
            }
        }
    }
}
