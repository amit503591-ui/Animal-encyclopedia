package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.model.CachedMapRegionEntity
import com.example.data.model.CachedWeatherForecastEntity
import com.example.data.model.SightseeingAreaSuggestion
import com.example.data.model.UiState
import com.example.ui.components.wildernessWeatherRadarSection
import com.example.util.AppStrings
import com.example.util.OfflineMapTileManager
import com.example.util.WildernessRegionPreset
import com.example.util.WildernessWeatherManager
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreMapsScreen(
    cachedRegions: List<CachedMapRegionEntity>,
    cachedWeatherForecasts: List<CachedWeatherForecastEntity>,
    presets: List<WildernessRegionPreset>,
    cachingRegionId: String?,
    cachingWeatherRegionId: String?,
    isOnline: Boolean,
    sightseeingState: UiState<List<SightseeingAreaSuggestion>>,
    tileManager: OfflineMapTileManager,
    weatherManager: WildernessWeatherManager,
    initialSightseeingQuery: String?,
    strings: AppStrings,
    onClearInitialQuery: () -> Unit,
    onCachePreset: (WildernessRegionPreset) -> Unit,
    onDeleteCachedRegion: (String) -> Unit,
    onCachePresetWeather: (WildernessRegionPreset) -> Unit,
    onCacheCoordinatesWeather: (regionId: String, name: String, country: String, lat: Double, lng: Double) -> Unit,
    onDeleteCachedWeather: (String) -> Unit,
    onSuggestAreas: (String) -> Unit
) {
    // 0 = Weather & Radar, 1 = Offline Maps, 2 = Sightseeing AI
    var activeSection by rememberSaveable { mutableIntStateOf(0) }
    var selectedRegion by remember(cachedRegions) {
        mutableStateOf(cachedRegions.firstOrNull())
    }
    var selectedWeatherId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedForecast = remember(cachedWeatherForecasts, selectedWeatherId) {
        cachedWeatherForecasts.firstOrNull { it.regionId == selectedWeatherId }
            ?: cachedWeatherForecasts.firstOrNull()
    }
    var sightseeingQuery by remember { mutableStateOf(initialSightseeingQuery ?: "") }

    LaunchedEffect(initialSightseeingQuery) {
        if (!initialSightseeingQuery.isNullOrBlank()) {
            activeSection = 2
            sightseeingQuery = initialSightseeingQuery
            onSuggestAreas(initialSightseeingQuery)
            onClearInitialQuery()
        }
    }

    val cachedIds = remember(cachedRegions) { cachedRegions.map { it.id }.toSet() }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Mode Switcher Bar: Weather & Radar | Offline Maps | Sightseeing
        item(key = "explore_mode_switcher") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = activeSection == 0,
                    onClick = { activeSection = 0 },
                    leadingIcon = { Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Weather & Radar", maxLines = 1) },
                    modifier = Modifier.testTag("explore_tab_weather")
                )
                FilterChip(
                    selected = activeSection == 1,
                    onClick = { activeSection = 1 },
                    leadingIcon = { Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Maps", maxLines = 1) },
                    modifier = Modifier.testTag("explore_tab_maps")
                )
                FilterChip(
                    selected = activeSection == 2,
                    onClick = { activeSection = 2 },
                    leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Places", maxLines = 1) },
                    modifier = Modifier.testTag("explore_tab_sightseeing")
                )
            }
        }

        if (activeSection == 0) {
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
        } else if (activeSection == 1) {
            // Section 1: Offline Wilderness Map Viewer
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.offlineMapsTitle, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Cache remote wilderness OpenStreetMap tiles to device storage for zero-signal backcountry navigation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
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
                    isCached = activeRegion != null,
                    tileManager = tileManager
                )
            }

            // Cached regions summary
            if (cachedRegions.isNotEmpty()) {
                item {
                    Text(
                        text = "Downloaded Offline Maps (${cachedRegions.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(cachedRegions, key = { "cached_${it.id}" }) { reg ->
                    Card(
                        onClick = { selectedRegion = reg },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selectedRegion?.id == reg.id) {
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
                                Text(reg.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${reg.country} · ${reg.tileCount} tiles (${reg.cacheSizeKb} KB) · Best: ${reg.bestSeason}",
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
            item {
                Text(
                    text = "Remote Wilderness Reserves to Cache",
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
                                onClick = { onCachePreset(preset) },
                                modifier = Modifier.testTag("cache_region_${preset.id}")
                            ) {
                                Icon(
                                    imageVector = if (alreadyCached) Icons.Default.CheckCircle else Icons.Default.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (alreadyCached) "Cached" else strings.cacheRegionOffline)
                            }
                        }
                    }
                }
            }
        } else {
            // Section 2: AI Wildlife Sightseeing Advisor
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
                        text = "Enter a species, biome, or country to discover top wildlife sightseeing sanctuaries and cache their maps or weather offline.",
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
                                                )
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Cache Map")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            selectedWeatherId = slug
                                            activeSection = 0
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

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun OfflineWildernessMapCanvas(
    title: String,
    centerLat: Double,
    centerLng: Double,
    zoom: Int,
    isCached: Boolean,
    tileManager: OfflineMapTileManager
) {
    val gridBitmaps = remember(centerLat, centerLng, zoom, isCached) {
        tileManager.loadCachedGridBitmaps(centerLat, centerLng, zoom)
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Topographic field map base
                drawRect(color = Color(0xFF1A3327))

                // Draw cached 3x3 OSM tiles if available on disk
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

                // If offline tiles haven't been downloaded yet, draw vector contour lines
                if (!hasAnyTile) {
                    val contourColor = Color(0xFF81CFA3).copy(alpha = 0.25f)
                    for (r in 1..6) {
                        drawCircle(
                            color = contourColor,
                            radius = r * 48f,
                            center = Offset(size.width * 0.55f, size.height * 0.45f),
                            style = Stroke(width = 2f)
                        )
                    }
                    // Grid lines
                    for (i in 1..4) {
                        val x = size.width * i / 5f
                        val y = size.height * i / 5f
                        drawLine(contourColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        drawLine(contourColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    }
                }

                // Center sanctuary pin & reticle
                val cx = size.width / 2f
                val cy = size.height / 2f
                drawCircle(color = Color(0xFFEBC16B).copy(alpha = 0.28f), radius = 26f, center = Offset(cx, cy))
                drawCircle(color = Color(0xFFB55D30), radius = 9f, center = Offset(cx, cy))
                drawCircle(color = Color.White, radius = 9f, center = Offset(cx, cy), style = Stroke(width = 3f))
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
