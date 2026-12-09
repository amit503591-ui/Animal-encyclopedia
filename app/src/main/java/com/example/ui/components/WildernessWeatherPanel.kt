package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.CachedWeatherForecastEntity
import com.example.data.model.DailyWeatherPoint
import com.example.data.model.HourlyWeatherPoint
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusLeastConcern
import com.example.ui.theme.StatusVulnerable
import com.example.util.WildernessRegionPreset
import com.example.util.WildernessWeatherManager
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

fun LazyListScope.wildernessWeatherRadarSection(
    cachedForecasts: List<CachedWeatherForecastEntity>,
    selectedForecast: CachedWeatherForecastEntity?,
    presets: List<WildernessRegionPreset>,
    cachingWeatherRegionId: String?,
    isOnline: Boolean,
    weatherManager: WildernessWeatherManager,
    onSelectForecast: (CachedWeatherForecastEntity) -> Unit,
    onCachePresetWeather: (WildernessRegionPreset) -> Unit,
    onCacheCoordinatesWeather: (regionId: String, name: String, country: String, lat: Double, lng: Double) -> Unit,
    onDeleteCachedWeather: (String) -> Unit
) {
    // Header & Current GPS Cache CTA
    item(key = "weather_header") {
        WeatherHeaderActions(
            isOnline = isOnline,
            isCachingGps = cachingWeatherRegionId == "gps_field_camp",
            onCacheCurrentGps = { lat, lng ->
                onCacheCoordinatesWeather(
                    "gps_field_camp",
                    "Current Field Camp (GPS)",
                    String.format(Locale.US, "%.3f°, %.3f°", lat, lng),
                    lat,
                    lng
                )
            }
        )
    }

    if (selectedForecast != null) {
        // 1. Hero Field Meteorology Card
        item(key = "weather_hero_${selectedForecast.regionId}_${selectedForecast.fetchedAtMillis}") {
            ExpeditionWeatherHeroCard(
                forecast = selectedForecast,
                isRefreshing = cachingWeatherRegionId == selectedForecast.regionId,
                isOnline = isOnline,
                onRefresh = {
                    onCacheCoordinatesWeather(
                        selectedForecast.regionId,
                        selectedForecast.regionName,
                        selectedForecast.country,
                        selectedForecast.latitude,
                        selectedForecast.longitude
                    )
                }
            )
        }

        // 2. Animated Offline Precipitation Radar Canvas
        item(key = "weather_radar_${selectedForecast.regionId}_${selectedForecast.fetchedAtMillis}") {
            OfflinePrecipitationRadarCard(
                forecast = selectedForecast,
                weatherManager = weatherManager
            )
        }

        // 3. 24-Hour Backcountry Telemetry Strip
        val hourly = WildernessWeatherManager.parseHourlyPoints(selectedForecast.hourlyJson)
        if (hourly.isNotEmpty()) {
            item(key = "weather_hourly_${selectedForecast.regionId}") {
                HourlyExpeditionStrip(hourly = hourly)
            }
        }

        // 4. 7-Day Wilderness Forecast Outlook
        val daily = WildernessWeatherManager.parseDailyPoints(selectedForecast.dailyJson)
        if (daily.isNotEmpty()) {
            item(key = "weather_daily_${selectedForecast.regionId}") {
                SevenDayWildernessOutlookCard(daily = daily)
            }
        }
    } else {
        item(key = "weather_empty_prompt") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Radar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "No Offline Weather Pack Cached Yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Download a 7-day meteorological forecast, barometric pressure trend, wildlife acoustic window, and multi-frame precipitation radar pack below before heading off-grid.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    // 5. Saved Offline Weather & Radar Packs
    if (cachedForecasts.isNotEmpty()) {
        item(key = "cached_weather_list_header") {
            Text(
                text = "Cached Offline Weather & Radar Packs (${cachedForecasts.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }
        items(cachedForecasts, key = { "cached_w_${it.regionId}" }) { item ->
            val isSelected = selectedForecast?.regionId == item.regionId
            Card(
                onClick = { onSelectForecast(item) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("select_cached_weather_${item.regionId}")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.OfflinePin,
                        contentDescription = "Offline weather pack",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.regionName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${item.currentTempC.roundToInt()}°C · ${WildernessWeatherManager.wmoDescription(item.weatherCode)} · ${item.fieldSafetyLevel} · ${item.radarCacheSizeKb} KB",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteCachedWeather(item.regionId) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove cached weather")
                    }
                }
            }
        }
    }

    // 6. Wilderness Reserve Weather Presets
    item(key = "weather_presets_header") {
        Text(
            text = "Cache Wilderness Reserve Weather & Radar",
            style = MaterialTheme.typography.titleMedium
        )
    }
    val cachedWeatherIds = cachedForecasts.map { it.regionId }.toSet()
    items(presets, key = { "w_preset_${it.id}" }) { preset ->
        val alreadyCached = preset.id in cachedWeatherIds
        val isLoading = cachingWeatherRegionId == preset.id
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
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(preset.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${preset.country} · ${String.format(Locale.US, "%.2f°, %.2f°", preset.centerLat, preset.centerLng)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "7-day forecast + 24h barometer + 5-frame precipitation radar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(10.dp))
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                } else {
                    OutlinedButton(
                        onClick = { onCachePresetWeather(preset) },
                        modifier = Modifier.testTag("cache_weather_${preset.id}")
                    ) {
                        Icon(
                            imageVector = if (alreadyCached) Icons.Default.CheckCircle else Icons.Default.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (alreadyCached) "Update" else "Cache")
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherHeaderActions(
    isOnline: Boolean,
    isCachingGps: Boolean,
    onCacheCurrentGps: (lat: Double, lng: Double) -> Unit
) {
    val context = LocalContext.current
    var gpsStatusNote by remember { mutableStateOf<String?>(null) }

    val requestLocationAndCache: () -> Unit = {
        val loc = readLastKnownLocation(context)
        if (loc != null) {
            gpsStatusNote = null
            onCacheCurrentGps(loc.first, loc.second)
        } else {
            gpsStatusNote = "No recent GPS fix found yet. Tap any wilderness reserve below or step outdoors for a GPS lock."
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            requestLocationAndCache()
        } else {
            gpsStatusNote = "Location permission denied. You can still cache any reserve below."
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Expedition Weather & Radar", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = "Pre-download 7-day backcountry forecasts, barometric storm trends, wildlife observation windows, and animated precipitation radar tiles for zero-signal field use.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = {
                val hasFine = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                if (hasFine) {
                    requestLocationAndCache()
                } else {
                    permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
            },
            enabled = isOnline && !isCachingGps,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("cache_gps_weather_button")
        ) {
            if (isCachingGps) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(8.dp))
                Text("Caching GPS Forecast & Radar...")
            } else {
                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Cache Current GPS Weather & Radar")
            }
        }
        if (gpsStatusNote != null) {
            Text(
                text = gpsStatusNote!!,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@SuppressLint("MissingPermission")
private fun readLastKnownLocation(context: Context): Pair<Double, Double>? {
    return try {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        for (p in providers) {
            if (lm.isProviderEnabled(p)) {
                val loc = lm.getLastKnownLocation(p)
                if (loc != null) {
                    return loc.latitude to loc.longitude
                }
            }
        }
        null
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun ExpeditionWeatherHeroCard(
    forecast: CachedWeatherForecastEntity,
    isRefreshing: Boolean,
    isOnline: Boolean,
    onRefresh: () -> Unit
) {
    val safetyAccent = when (forecast.fieldSafetyLevel) {
        "HAZARD" -> StatusCritical
        "CAUTION" -> StatusVulnerable
        else -> StatusLeastConcern
    }
    val updatedStr = remember(forecast.fetchedAtMillis) {
        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(forecast.fetchedAtMillis))
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar: Region + Safety Pill + Refresh
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(forecast.regionName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${forecast.country} · Elev ${forecast.elevationMeters.roundToInt()}m · Cached $updatedStr",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = isOnline && !isRefreshing,
                    modifier = Modifier.testTag("refresh_weather_pack_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh cached weather")
                    }
                }
            }

            // Temperature + WMO Condition + Field Safety Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = weatherCodeIcon(forecast.weatherCode),
                        contentDescription = WildernessWeatherManager.wmoDescription(forecast.weatherCode),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(42.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "${forecast.currentTempC.roundToInt()}°C",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${WildernessWeatherManager.wmoDescription(forecast.weatherCode)} · Feels ${forecast.apparentTempC.roundToInt()}°C",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = safetyAccent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(safetyAccent)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = forecast.fieldSafetyLevel,
                            style = MaterialTheme.typography.labelMedium,
                            color = safetyAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Telemetry Grid (Barometer, Wind/Gusts, Visibility, Daylight/UV)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryChip(
                    icon = Icons.Default.Speed,
                    label = "Barometer",
                    value = "${forecast.surfacePressureHpa.roundToInt()} hPa",
                    sub = forecast.pressureTrend,
                    modifier = Modifier.weight(1f)
                )
                TelemetryChip(
                    icon = Icons.Default.Air,
                    label = "Wind / Gust",
                    value = "${forecast.windSpeedKmh.roundToInt()} / ${forecast.windGustsKmh.roundToInt()}",
                    sub = "km/h ${WildernessWeatherManager.compassDirection(forecast.windDirectionDeg)}",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryChip(
                    icon = Icons.Default.Visibility,
                    label = "Visibility",
                    value = "${String.format(Locale.US, "%.1f", forecast.visibilityMeters / 1000.0)} km",
                    sub = "RH ${forecast.humidityPercent}% · Cloud ${forecast.cloudCoverPercent}%",
                    modifier = Modifier.weight(1f)
                )
                TelemetryChip(
                    icon = Icons.Default.WbTwilight,
                    label = "Dawn / Dusk",
                    value = "${forecast.sunriseTime} – ${forecast.sunsetTime}",
                    sub = "UV Max ${String.format(Locale.US, "%.1f", forecast.uvIndexMax)}",
                    modifier = Modifier.weight(1f)
                )
            }

            // Wilderness Safety & Wildlife Observation Advisory
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Field Research Advisory",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = forecast.fieldAdvisory,
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text(
                        text = "Wildlife & Acoustic Window",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = forecast.wildlifeWindowNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryChip(
    icon: ImageVector,
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun OfflinePrecipitationRadarCard(
    forecast: CachedWeatherForecastEntity,
    weatherManager: WildernessWeatherManager
) {
    val frameTimestamps = remember(forecast.radarFrameTimestampsCsv) {
        forecast.radarFrameTimestampsCsv
            .split(",")
            .mapNotNull { it.trim().toLongOrNull() }
    }
    val frameLabels = remember(forecast.radarFrameLabelsCsv, frameTimestamps) {
        val parsed = forecast.radarFrameLabelsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (parsed.size == frameTimestamps.size) parsed else frameTimestamps.indices.map { "F${it + 1}" }
    }

    var activeFrameIdx by remember(forecast.regionId, forecast.fetchedAtMillis) {
        mutableIntStateOf((frameTimestamps.size - 1).coerceAtLeast(0))
    }
    var isPlaying by remember(forecast.regionId) { mutableStateOf(false) }

    LaunchedEffect(isPlaying, frameTimestamps.size) {
        if (isPlaying && frameTimestamps.size > 1) {
            while (true) {
                delay(750L)
                activeFrameIdx = (activeFrameIdx + 1) % frameTimestamps.size
            }
        }
    }

    val baseBitmaps = remember(forecast.regionId, forecast.fetchedAtMillis) {
        weatherManager.loadCachedBaseGrid(
            regionId = forecast.regionId,
            lat = forecast.latitude,
            lng = forecast.longitude,
            zoom = forecast.radarZoom
        )
    }

    val activeTimestamp = frameTimestamps.getOrNull(activeFrameIdx)
    val radarBitmaps = remember(forecast.regionId, forecast.fetchedAtMillis, activeTimestamp) {
        if (activeTimestamp != null) {
            weatherManager.loadCachedRadarFrameGrid(
                regionId = forecast.regionId,
                frameTimestampSec = activeTimestamp,
                lat = forecast.latitude,
                lng = forecast.longitude,
                zoom = forecast.radarZoom
            )
        } else {
            emptyList()
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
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
                        Icons.Default.Radar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Offline Precipitation Radar", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${frameTimestamps.size} cached frames · ${forecast.radarTileCount} tiles (${forecast.radarCacheSizeKb} KB)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (frameTimestamps.size > 1) {
                    OutlinedButton(
                        onClick = { isPlaying = !isPlaying },
                        modifier = Modifier.testTag("radar_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause radar loop" else "Play radar loop",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isPlaying) "Pause" else "Loop")
                    }
                }
            }

            // Radar Map Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(color = Color(0xFF13251D))

                    val tileW = (size.width / 3f).toInt().coerceAtLeast(1)
                    val tileH = (size.height / 3f).toInt().coerceAtLeast(1)
                    var hasBase = false

                    baseBitmaps.forEachIndexed { rIdx, row ->
                        row.forEachIndexed { cIdx, bmp ->
                            if (bmp != null) {
                                hasBase = true
                                drawImage(
                                    image = bmp.asImageBitmap(),
                                    dstOffset = IntOffset(cIdx * tileW, rIdx * tileH),
                                    dstSize = IntSize(tileW + 2, tileH + 2)
                                )
                            }
                        }
                    }

                    if (!hasBase) {
                        val gridColor = Color(0xFF81CFA3).copy(alpha = 0.2f)
                        for (i in 1..4) {
                            drawLine(gridColor, Offset(size.width * i / 5f, 0f), Offset(size.width * i / 5f, size.height), 1f)
                            drawLine(gridColor, Offset(0f, size.height * i / 5f), Offset(size.width, size.height * i / 5f), 1f)
                        }
                    }

                    // Overlay cached RainViewer precipitation tiles
                    radarBitmaps.forEachIndexed { rIdx, row ->
                        row.forEachIndexed { cIdx, bmp ->
                            if (bmp != null) {
                                drawImage(
                                    image = bmp.asImageBitmap(),
                                    dstOffset = IntOffset(cIdx * tileW, rIdx * tileH),
                                    dstSize = IntSize(tileW + 2, tileH + 2),
                                    alpha = 0.78f
                                )
                            }
                        }
                    }

                    // Radar range rings & camp reticle
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val ringColor = Color(0xFFEBC16B).copy(alpha = 0.45f)
                    drawCircle(color = ringColor, radius = size.minDimension * 0.22f, center = Offset(cx, cy), style = Stroke(1.5f))
                    drawCircle(color = ringColor, radius = size.minDimension * 0.42f, center = Offset(cx, cy), style = Stroke(1.5f))
                    drawCircle(color = Color(0xFFB55D30), radius = 7f, center = Offset(cx, cy))
                    drawCircle(color = Color.White, radius = 7f, center = Offset(cx, cy), style = Stroke(2.5f))
                }

                // Frame overlay badge
                Surface(
                    color = Color(0xFF0E1C15).copy(alpha = 0.85f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = if (frameLabels.isNotEmpty()) {
                            "RADAR ${frameLabels.getOrElse(activeFrameIdx) { "NOW" }} · Z${forecast.radarZoom} · OFFLINE"
                        } else {
                            "RADAR BASE · Z${forecast.radarZoom} · OFFLINE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCDE8D5),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // Precipitation Intensity Legend
                Surface(
                    color = Color(0xFF0E1C15).copy(alpha = 0.85f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        LegendDot(Color(0xFF38BDF8), "Light")
                        LegendDot(Color(0xFF22C55E), "Mod")
                        LegendDot(Color(0xFFFACC15), "Heavy")
                        LegendDot(Color(0xFFEF4444), "Storm")
                    }
                }
            }

            // Frame Scrubber Chips
            if (frameLabels.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(frameLabels.indices.toList()) { idx ->
                        FilterChip(
                            selected = activeFrameIdx == idx,
                            onClick = {
                                isPlaying = false
                                activeFrameIdx = idx
                            },
                            label = { Text(frameLabels[idx]) },
                            modifier = Modifier.testTag("radar_frame_chip_$idx")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

@Composable
private fun HourlyExpeditionStrip(hourly: List<HourlyWeatherPoint>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("24-Hour Field Telemetry", style = MaterialTheme.typography.titleMedium)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 8.dp)
        ) {
            items(hourly.take(24)) { pt ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.width(86.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Text(pt.timeLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Icon(
                            imageVector = weatherCodeIcon(pt.weatherCode),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text("${pt.tempC.roundToInt()}°C", style = MaterialTheme.typography.titleSmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.WaterDrop, contentDescription = null, modifier = Modifier.size(11.dp), tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(2.dp))
                            Text("${pt.precipProbPercent}%", style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            text = "${pt.windKmh.roundToInt()} km/h",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${pt.pressureHpa.roundToInt()} hPa",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SevenDayWildernessOutlookCard(daily: List<DailyWeatherPoint>) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("7-Day Backcountry Forecast", style = MaterialTheme.typography.titleMedium)
            daily.forEachIndexed { idx, day ->
                if (idx > 0) HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = weatherCodeIcon(day.weatherCode),
                            contentDescription = WildernessWeatherManager.wmoDescription(day.weatherCode),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (idx == 0) "Today (${day.dateLabel.takeLast(5)})" else day.dateLabel,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${WildernessWeatherManager.wmoDescription(day.weatherCode)} · Rain ${day.precipProbMax}% (${String.format(Locale.US, "%.1f", day.precipSumMm)}mm) · Wind ${day.windMaxKmh.roundToInt()} km/h",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${day.tempMinC.roundToInt()}° / ${day.tempMaxC.roundToInt()}°",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun weatherCodeIcon(code: Int): ImageVector = when (code) {
    0, 1 -> Icons.Default.WbSunny
    2, 3, 45, 48 -> Icons.Default.Cloud
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Default.Grain
    71, 73, 75, 77, 85, 86 -> Icons.Default.WaterDrop
    95, 96, 99 -> Icons.Default.Thunderstorm
    else -> Icons.Default.Cloud
}
