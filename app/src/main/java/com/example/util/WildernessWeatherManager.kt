package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.data.model.CachedWeatherForecastEntity
import com.example.data.model.DailyWeatherPoint
import com.example.data.model.HourlyWeatherPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.tan

private const val WEATHER_TAG = "WildernessWeather"
private const val RADAR_ZOOM = 7

data class RadarFrameSpec(
    val timestampSec: Long,
    val path: String,
    val label: String
)

class WildernessWeatherManager(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val weatherRadarRoot: File
        get() = File(context.filesDir, "weather_radar").apply { mkdirs() }

    private fun latLngToTile(lat: Double, lng: Double, zoom: Int): Pair<Int, Int> {
        val n = (1 shl zoom).toDouble()
        val x = floor((lng + 180.0) / 360.0 * n).toInt().coerceIn(0, (1 shl zoom) - 1)
        val latRad = Math.toRadians(lat.coerceIn(-85.0, 85.0))
        val y = floor((1.0 - asinh(tan(latRad)) / PI) / 2.0 * n).toInt().coerceIn(0, (1 shl zoom) - 1)
        return x to y
    }

    private fun baseTileFile(regionId: String, tx: Int, ty: Int): File {
        val dir = File(weatherRadarRoot, "$regionId/base").apply { mkdirs() }
        return File(dir, "${tx}_${ty}.png")
    }

    private fun radarTileFile(regionId: String, frameTimestampSec: Long, tx: Int, ty: Int): File {
        val dir = File(weatherRadarRoot, "$regionId/frames/$frameTimestampSec").apply { mkdirs() }
        return File(dir, "${tx}_${ty}.png")
    }

    fun deleteCachedRadarFiles(regionId: String) {
        val dir = File(weatherRadarRoot, regionId)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    suspend fun fetchAndCacheWildernessWeather(
        regionId: String,
        regionName: String,
        country: String,
        latitude: Double,
        longitude: Double
    ): Result<CachedWeatherForecastEntity> = withContext(Dispatchers.IO) {
        try {
            // 1. Fetch real 7-day + 24h wilderness meteorology from Open-Meteo (no API key required)
            val openMeteoUrl = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=%.4f&longitude=%.4f" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,cloud_cover,surface_pressure,wind_speed_10m,wind_direction_10m,wind_gusts_10m" +
                    "&hourly=temperature_2m,precipitation_probability,precipitation,weather_code,surface_pressure,visibility,wind_speed_10m" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_sum,precipitation_probability_max,wind_speed_10m_max,wind_gusts_10m_max" +
                    "&timezone=auto&forecast_days=7",
                latitude,
                longitude
            )

            val weatherReq = Request.Builder()
                .url(openMeteoUrl)
                .header("User-Agent", "FaunaField-Android/1.0 (Wilderness Research Weather)")
                .build()

            val weatherBody = client.newCall(weatherReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Weather server returned HTTP ${resp.code}")
                    )
                }
                resp.body?.string() ?: return@withContext Result.failure(
                    IllegalStateException("Empty weather response")
                )
            }

            val root = JSONObject(weatherBody)
            val elevation = root.optDouble("elevation", 0.0)
            val current = root.getJSONObject("current")
            val currentTemp = current.optDouble("temperature_2m", 0.0)
            val apparentTemp = current.optDouble("apparent_temperature", currentTemp)
            val humidity = current.optInt("relative_humidity_2m", 0)
            val windSpeed = current.optDouble("wind_speed_10m", 0.0)
            val windGusts = current.optDouble("wind_gusts_10m", windSpeed)
            val windDir = current.optInt("wind_direction_10m", 0)
            val pressure = current.optDouble("surface_pressure", 1013.2)
            val cloudCover = current.optInt("cloud_cover", 0)
            val weatherCode = current.optInt("weather_code", 0)

            // Parse next 24 hours
            val hourlyObj = root.getJSONObject("hourly")
            val hTimes = hourlyObj.getJSONArray("time")
            val hTemps = hourlyObj.getJSONArray("temperature_2m")
            val hPrecipProb = hourlyObj.getJSONArray("precipitation_probability")
            val hPrecip = hourlyObj.getJSONArray("precipitation")
            val hWind = hourlyObj.getJSONArray("wind_speed_10m")
            val hPressures = hourlyObj.getJSONArray("surface_pressure")
            val hVis = hourlyObj.getJSONArray("visibility")
            val hCodes = hourlyObj.getJSONArray("weather_code")

            val currentTimeStr = current.optString("time", "")
            val startIdx = findClosestHourlyIndex(hTimes, currentTimeStr)
            val currentVisibility = if (startIdx < hVis.length()) hVis.optDouble(startIdx, 15000.0) else 15000.0

            val hourlyArrayOut = JSONArray()
            var pressure6hAhead = pressure
            val count24 = minOf(24, hTimes.length() - startIdx)
            for (offset in 0 until count24) {
                val i = startIdx + offset
                val rawTime = hTimes.optString(i, "")
                val hourLabel = rawTime.substringAfter("T", rawTime).take(5)
                val pHpa = hPressures.optDouble(i, pressure)
                if (offset == minOf(6, count24 - 1)) {
                    pressure6hAhead = pHpa
                }
                val item = JSONObject().apply {
                    put("timeLabel", hourLabel)
                    put("tempC", hTemps.optDouble(i, currentTemp))
                    put("precipProbPercent", hPrecipProb.optInt(i, 0))
                    put("precipMm", hPrecip.optDouble(i, 0.0))
                    put("windKmh", hWind.optDouble(i, windSpeed))
                    put("pressureHpa", pHpa)
                    put("weatherCode", hCodes.optInt(i, weatherCode))
                }
                hourlyArrayOut.put(item)
            }

            val pressureDelta = pressure6hAhead - pressure
            val pressureTrend = when {
                pressureDelta <= -2.0 -> "Falling"
                pressureDelta >= 2.0 -> "Rising"
                else -> "Steady"
            }

            // Parse 7-day daily forecast
            val dailyObj = root.getJSONObject("daily")
            val dTimes = dailyObj.getJSONArray("time")
            val dCodes = dailyObj.getJSONArray("weather_code")
            val dMax = dailyObj.getJSONArray("temperature_2m_max")
            val dMin = dailyObj.getJSONArray("temperature_2m_min")
            val dSunrise = dailyObj.getJSONArray("sunrise")
            val dSunset = dailyObj.getJSONArray("sunset")
            val dUv = dailyObj.getJSONArray("uv_index_max")
            val dPrecipSum = dailyObj.getJSONArray("precipitation_sum")
            val dPrecipProb = dailyObj.getJSONArray("precipitation_probability_max")
            val dWindMax = dailyObj.getJSONArray("wind_speed_10m_max")

            val dailyArrayOut = JSONArray()
            val todaySunrise = if (dSunrise.length() > 0) dSunrise.optString(0).substringAfter("T", "06:00") else "06:00"
            val todaySunset = if (dSunset.length() > 0) dSunset.optString(0).substringAfter("T", "18:00") else "18:00"
            val todayUvMax = if (dUv.length() > 0) dUv.optDouble(0, 0.0) else 0.0

            for (i in 0 until dTimes.length()) {
                val item = JSONObject().apply {
                    put("dateLabel", dTimes.optString(i, ""))
                    put("weatherCode", dCodes.optInt(i, 0))
                    put("tempMaxC", dMax.optDouble(i, 0.0))
                    put("tempMinC", dMin.optDouble(i, 0.0))
                    put("precipProbMax", dPrecipProb.optInt(i, 0))
                    put("precipSumMm", dPrecipSum.optDouble(i, 0.0))
                    put("windMaxKmh", dWindMax.optDouble(i, 0.0))
                    put("uvMax", dUv.optDouble(i, 0.0))
                    put("sunrise", dSunrise.optString(i, "").substringAfter("T", ""))
                    put("sunset", dSunset.optString(i, "").substringAfter("T", ""))
                }
                dailyArrayOut.put(item)
            }

            // Compute Wilderness Field Research Safety & Observation Windows
            val safetyLevel = computeFieldSafetyLevel(
                weatherCode = weatherCode,
                windGustsKmh = windGusts,
                visibilityMeters = currentVisibility,
                tempC = currentTemp,
                pressureTrend = pressureTrend
            )
            val advisory = buildExpeditionAdvisory(
                safetyLevel = safetyLevel,
                weatherCode = weatherCode,
                windGustsKmh = windGusts,
                visibilityMeters = currentVisibility,
                pressureTrend = pressureTrend,
                uvMax = todayUvMax,
                elevationMeters = elevation
            )
            val wildlifeWindow = buildWildlifeObservationWindow(
                sunrise = todaySunrise,
                sunset = todaySunset,
                windSpeedKmh = windSpeed,
                cloudCover = cloudCover
            )

            // 2. Download & cache regional OSM base tiles + multi-frame RainViewer precipitation radar
            val (cx, cy) = latLngToTile(latitude, longitude, RADAR_ZOOM)
            val maxTile = (1 shl RADAR_ZOOM) - 1
            var cachedTiles = 0
            var totalBytes = 0L

            // Cache 3x3 OSM base map tiles at RADAR_ZOOM for pixel-aligned radar overlay
            for (dx in -1..1) {
                for (dy in -1..1) {
                    val tx = (cx + dx).coerceIn(0, maxTile)
                    val ty = (cy + dy).coerceIn(0, maxTile)
                    val file = baseTileFile(regionId, tx, ty)
                    if (file.exists() && file.length() > 0L) {
                        cachedTiles++
                        totalBytes += file.length()
                        continue
                    }
                    val osmUrl = "https://tile.openstreetmap.org/$RADAR_ZOOM/$tx/$ty.png"
                    val req = Request.Builder()
                        .url(osmUrl)
                        .header("User-Agent", "FaunaField-Android/1.0 (Wilderness Radar Base)")
                        .build()
                    try {
                        client.newCall(req).execute().use { r ->
                            if (r.isSuccessful) {
                                val bytes = r.body?.bytes()
                                if (bytes != null && bytes.isNotEmpty()) {
                                    file.writeBytes(bytes)
                                    cachedTiles++
                                    totalBytes += bytes.size
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(WEATHER_TAG, "Base map tile $tx/$ty skipped: ${e.message}")
                    }
                }
            }

            // Fetch RainViewer manifest & cache up to 5 radar frames (past + nowcast)
            val cachedFrameSpecs = mutableListOf<RadarFrameSpec>()
            val framesDir = File(weatherRadarRoot, "$regionId/frames")
            if (framesDir.exists()) {
                framesDir.deleteRecursively()
            }

            try {
                val manifestReq = Request.Builder()
                    .url("https://api.rainviewer.com/public/weather-maps.json")
                    .header("User-Agent", "FaunaField-Android/1.0")
                    .build()
                val manifestBody = client.newCall(manifestReq).execute().use { resp ->
                    if (resp.isSuccessful) resp.body?.string() else null
                }
                if (!manifestBody.isNullOrBlank()) {
                    val manifest = JSONObject(manifestBody)
                    val host = manifest.optString("host", "https://tilecache.rainviewer.com")
                    val radarObj = manifest.optJSONObject("radar")
                    val pastArr = radarObj?.optJSONArray("past")
                    val nowcastArr = radarObj?.optJSONArray("nowcast")

                    val selectedFrames = mutableListOf<RadarFrameSpec>()
                    val nowEpoch = System.currentTimeMillis() / 1000L

                    // Take last 3 past frames (e.g., -30m, -20m, NOW)
                    if (pastArr != null && pastArr.length() > 0) {
                        val start = (pastArr.length() - 3).coerceAtLeast(0)
                        for (i in start until pastArr.length()) {
                            val f = pastArr.getJSONObject(i)
                            val ts = f.optLong("time", 0L)
                            val path = f.optString("path", "")
                            if (ts > 0L && path.isNotBlank()) {
                                val diffMin = ((ts - nowEpoch) / 60L).toInt()
                                val lbl = if (i == pastArr.length() - 1) "NOW" else "${diffMin}m"
                                selectedFrames.add(RadarFrameSpec(ts, path, lbl))
                            }
                        }
                    }
                    // Take up to 2 nowcast forecast frames (+10m, +20m)
                    if (nowcastArr != null && nowcastArr.length() > 0) {
                        val takeCount = minOf(2, nowcastArr.length())
                        for (i in 0 until takeCount) {
                            val f = nowcastArr.getJSONObject(i)
                            val ts = f.optLong("time", 0L)
                            val path = f.optString("path", "")
                            if (ts > 0L && path.isNotBlank()) {
                                val diffMin = (((ts - nowEpoch) / 60L).toInt()).coerceAtLeast(10 * (i + 1))
                                selectedFrames.add(RadarFrameSpec(ts, path, "+${diffMin}m"))
                            }
                        }
                    }

                    // Download 3x3 precipitation tiles per frame
                    for (frame in selectedFrames) {
                        var frameOk = 0
                        for (dx in -1..1) {
                            for (dy in -1..1) {
                                val tx = (cx + dx).coerceIn(0, maxTile)
                                val ty = (cy + dy).coerceIn(0, maxTile)
                                val tileUrl = "$host${frame.path}/256/$RADAR_ZOOM/$tx/$ty/2/1_1.png"
                                val tileReq = Request.Builder()
                                    .url(tileUrl)
                                    .header("User-Agent", "FaunaField-Android/1.0")
                                    .build()
                                try {
                                    client.newCall(tileReq).execute().use { r ->
                                        if (r.isSuccessful) {
                                            val bytes = r.body?.bytes()
                                            if (bytes != null && bytes.isNotEmpty()) {
                                                val out = radarTileFile(regionId, frame.timestampSec, tx, ty)
                                                out.writeBytes(bytes)
                                                frameOk++
                                                cachedTiles++
                                                totalBytes += bytes.size
                                            }
                                        }
                                    }
                                } catch (e: Exception) {
                                    Log.w(WEATHER_TAG, "Radar tile skipped: ${e.message}")
                                }
                            }
                        }
                        if (frameOk > 0) {
                            cachedFrameSpecs.add(frame)
                        }
                    }
                }
            } catch (radarErr: Exception) {
                Log.w(WEATHER_TAG, "RainViewer radar caching partial/skipped: ${radarErr.message}")
            }

            val entity = CachedWeatherForecastEntity(
                regionId = regionId,
                regionName = regionName,
                country = country,
                latitude = latitude,
                longitude = longitude,
                elevationMeters = elevation,
                fetchedAtMillis = System.currentTimeMillis(),
                currentTempC = currentTemp,
                apparentTempC = apparentTemp,
                humidityPercent = humidity,
                windSpeedKmh = windSpeed,
                windGustsKmh = windGusts,
                windDirectionDeg = windDir,
                surfacePressureHpa = pressure,
                pressureTrend = pressureTrend,
                cloudCoverPercent = cloudCover,
                visibilityMeters = currentVisibility,
                uvIndexMax = todayUvMax,
                weatherCode = weatherCode,
                fieldSafetyLevel = safetyLevel,
                fieldAdvisory = advisory,
                wildlifeWindowNote = wildlifeWindow,
                sunriseTime = todaySunrise,
                sunsetTime = todaySunset,
                hourlyJson = hourlyArrayOut.toString(),
                dailyJson = dailyArrayOut.toString(),
                radarZoom = RADAR_ZOOM,
                radarFrameTimestampsCsv = cachedFrameSpecs.joinToString(",") { it.timestampSec.toString() },
                radarFrameLabelsCsv = cachedFrameSpecs.joinToString(",") { it.label },
                radarTileCount = cachedTiles,
                radarCacheSizeKb = (totalBytes / 1024L).coerceAtLeast(12L)
            )
            Result.success(entity)
        } catch (e: Exception) {
            Log.e(WEATHER_TAG, "Failed to fetch/cache wilderness weather", e)
            Result.failure(e)
        }
    }

    fun loadCachedBaseGrid(regionId: String, lat: Double, lng: Double, zoom: Int = RADAR_ZOOM): List<List<Bitmap?>> {
        val (cx, cy) = latLngToTile(lat, lng, zoom)
        val maxTile = (1 shl zoom) - 1
        return (-1..1).map { dy ->
            (-1..1).map { dx ->
                val tx = (cx + dx).coerceIn(0, maxTile)
                val ty = (cy + dy).coerceIn(0, maxTile)
                val file = baseTileFile(regionId, tx, ty)
                if (file.exists() && file.length() > 0L) {
                    BitmapFactory.decodeFile(file.absolutePath)
                } else {
                    null
                }
            }
        }
    }

    fun loadCachedRadarFrameGrid(
        regionId: String,
        frameTimestampSec: Long,
        lat: Double,
        lng: Double,
        zoom: Int = RADAR_ZOOM
    ): List<List<Bitmap?>> {
        val (cx, cy) = latLngToTile(lat, lng, zoom)
        val maxTile = (1 shl zoom) - 1
        return (-1..1).map { dy ->
            (-1..1).map { dx ->
                val tx = (cx + dx).coerceIn(0, maxTile)
                val ty = (cy + dy).coerceIn(0, maxTile)
                val file = radarTileFile(regionId, frameTimestampSec, tx, ty)
                if (file.exists() && file.length() > 0L) {
                    BitmapFactory.decodeFile(file.absolutePath)
                } else {
                    null
                }
            }
        }
    }

    private fun findClosestHourlyIndex(times: JSONArray, currentTime: String): Int {
        if (currentTime.length < 13) return 0
        val prefix = currentTime.take(13) // yyyy-MM-ddTHH
        for (i in 0 until times.length()) {
            if (times.optString(i, "").startsWith(prefix)) {
                return i
            }
        }
        return 0
    }

    private fun computeFieldSafetyLevel(
        weatherCode: Int,
        windGustsKmh: Double,
        visibilityMeters: Double,
        tempC: Double,
        pressureTrend: String
    ): String {
        val isStorm = weatherCode in setOf(65, 67, 75, 82, 86, 95, 96, 99)
        if (isStorm || windGustsKmh >= 50.0 || visibilityMeters < 1000.0 || tempC <= -12.0 || tempC >= 41.0) {
            return "HAZARD"
        }
        val isModerate = weatherCode in setOf(45, 48, 55, 61, 63, 71, 73, 80, 81)
        if (isModerate || windGustsKmh >= 30.0 || visibilityMeters < 4000.0 || pressureTrend == "Falling") {
            return "CAUTION"
        }
        return "OPTIMAL"
    }

    private fun buildExpeditionAdvisory(
        safetyLevel: String,
        weatherCode: Int,
        windGustsKmh: Double,
        visibilityMeters: Double,
        pressureTrend: String,
        uvMax: Double,
        elevationMeters: Double
    ): String {
        val parts = mutableListOf<String>()
        when (safetyLevel) {
            "HAZARD" -> parts.add("High wilderness risk (${wmoDescription(weatherCode)}). Delay exposed ridges & secure optical gear.")
            "CAUTION" -> parts.add("Variable backcountry conditions (${wmoDescription(weatherCode)}). Pack rain shell & monitor sky.")
            else -> parts.add("Stable expedition weather (${wmoDescription(weatherCode)}). Ideal visibility for transect surveys.")
        }
        if (pressureTrend == "Falling") {
            parts.add("Barometer falling — approaching front possible within 6–12h.")
        }
        if (windGustsKmh >= 35.0) {
            parts.add("Strong gusts (${windGustsKmh.roundToInt()} km/h) reduce bird-call audio clarity.")
        }
        if (visibilityMeters < 3000.0) {
            parts.add("Low visibility (${String.format(Locale.US, "%.1f", visibilityMeters / 1000.0)} km) — keep GPS tracks active.")
        }
        if (uvMax >= 8.0) {
            parts.add("Very high UV (${String.format(Locale.US, "%.1f", uvMax)}) at ${elevationMeters.roundToInt()}m elevation.")
        }
        return parts.joinToString(" ")
    }

    private fun buildWildlifeObservationWindow(
        sunrise: String,
        sunset: String,
        windSpeedKmh: Double,
        cloudCover: Int
    ): String {
        val acoustics = if (windSpeedKmh < 14.0) {
            "Calm winds (${windSpeedKmh.roundToInt()} km/h) — optimal for bird song & voice memos."
        } else {
            "Breezy (${windSpeedKmh.roundToInt()} km/h) — shelter mic from wind noise."
        }
        val lighting = if (cloudCover in 25..70) {
            "Soft diffused canopy light for wildlife photography."
        } else if (cloudCover < 25) {
            "Clear skies — best golden-hour mammal tracking near $sunrise & $sunset."
        } else {
            "Overcast — birds remain active longer past dawn ($sunrise)."
        }
        return "$lighting $acoustics"
    }

    companion object {
        fun parseHourlyPoints(json: String): List<HourlyWeatherPoint> {
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    HourlyWeatherPoint(
                        timeLabel = o.optString("timeLabel", ""),
                        tempC = o.optDouble("tempC", 0.0),
                        precipProbPercent = o.optInt("precipProbPercent", 0),
                        precipMm = o.optDouble("precipMm", 0.0),
                        windKmh = o.optDouble("windKmh", 0.0),
                        pressureHpa = o.optDouble("pressureHpa", 1013.0),
                        weatherCode = o.optInt("weatherCode", 0)
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun parseDailyPoints(json: String): List<DailyWeatherPoint> {
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    DailyWeatherPoint(
                        dateLabel = o.optString("dateLabel", ""),
                        weatherCode = o.optInt("weatherCode", 0),
                        tempMaxC = o.optDouble("tempMaxC", 0.0),
                        tempMinC = o.optDouble("tempMinC", 0.0),
                        precipProbMax = o.optInt("precipProbMax", 0),
                        precipSumMm = o.optDouble("precipSumMm", 0.0),
                        windMaxKmh = o.optDouble("windMaxKmh", 0.0),
                        uvMax = o.optDouble("uvMax", 0.0),
                        sunrise = o.optString("sunrise", ""),
                        sunset = o.optString("sunset", "")
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun wmoDescription(code: Int): String = when (code) {
            0 -> "Clear Sky"
            1 -> "Mainly Clear"
            2 -> "Partly Cloudy"
            3 -> "Overcast"
            45, 48 -> "Fog & Ridge Mist"
            51, 53, 55 -> "Light Drizzle"
            56, 57 -> "Freezing Drizzle"
            61 -> "Light Rain"
            63 -> "Moderate Rain"
            65 -> "Heavy Rain"
            66, 67 -> "Freezing Rain"
            71, 73 -> "Snowfall"
            75, 77 -> "Heavy Snow"
            80, 81 -> "Rain Showers"
            82 -> "Violent Showers"
            85, 86 -> "Snow Showers"
            95 -> "Thunderstorm"
            96, 99 -> "Severe Hailstorm"
            else -> "Mixed Conditions"
        }

        fun compassDirection(deg: Int): String {
            val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
            val idx = (((deg % 360) + 360) % 360 / 45.0).roundToInt() % 8
            return dirs[idx]
        }
    }
}
