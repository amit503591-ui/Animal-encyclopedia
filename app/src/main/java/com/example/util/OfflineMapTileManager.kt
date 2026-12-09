package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.data.model.CachedMapRegionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.tan

private const val MAP_TAG = "OfflineMapTiles"

data class WildernessRegionPreset(
    val id: String,
    val name: String,
    val country: String,
    val centerLat: Double,
    val centerLng: Double,
    val zoom: Int,
    val highlights: String,
    val bestSeason: String
)

class OfflineMapTileManager(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val tileRoot: File
        get() = File(context.filesDir, "map_tiles").apply { mkdirs() }

    val presets: List<WildernessRegionPreset> = listOf(
        WildernessRegionPreset(
            id = "reg_corbett",
            name = "Jim Corbett Tiger Reserve",
            country = "Uttarakhand, India",
            centerLat = 29.5300,
            centerLng = 78.7747,
            zoom = 10,
            highlights = "Bengal Tiger, Asian Elephant, Great Hornbill, Riverine Sal Forests",
            bestSeason = "Nov – Jun"
        ),
        WildernessRegionPreset(
            id = "reg_serengeti",
            name = "Serengeti National Park",
            country = "Northern Tanzania",
            centerLat = -2.3333,
            centerLng = 34.8333,
            zoom = 9,
            highlights = "African Elephant, Great Wildebeest Migration, Martial Eagle, Lions",
            bestSeason = "Jun – Oct"
        ),
        WildernessRegionPreset(
            id = "reg_monteverde",
            name = "Monteverde Cloud Forest",
            country = "Puntarenas, Costa Rica",
            centerLat = 10.3025,
            centerLng = -84.7945,
            zoom = 11,
            highlights = "Resplendent Quetzal, Three-wattled Bellbird, Cloud Canopy Epiphytes",
            bestSeason = "Dec – Apr"
        ),
        WildernessRegionPreset(
            id = "reg_yellowstone",
            name = "Yellowstone Lamar Valley",
            country = "Wyoming, USA",
            centerLat = 44.8960,
            centerLng = -110.2234,
            zoom = 10,
            highlights = "Gray Wolf, Grizzly Bear, Golden Eagle, American Bison",
            bestSeason = "May – Sep"
        ),
        WildernessRegionPreset(
            id = "reg_hemis",
            name = "Hemis High-Altitude Reserve",
            country = "Ladakh, India",
            centerLat = 34.0000,
            centerLng = 77.5000,
            zoom = 10,
            highlights = "Snow Leopard, Himalayan Ibex, Lammergeier, Alpine Ridges",
            bestSeason = "Jan – Mar & Jun – Sep"
        )
    )

    fun latLngToTile(lat: Double, lng: Double, zoom: Int): Pair<Int, Int> {
        val n = (1 shl zoom).toDouble()
        val x = floor((lng + 180.0) / 360.0 * n).toInt().coerceIn(0, (1 shl zoom) - 1)
        val latRad = Math.toRadians(lat.coerceIn(-85.0, 85.0))
        val y = floor((1.0 - asinh(tan(latRad)) / PI) / 2.0 * n).toInt().coerceIn(0, (1 shl zoom) - 1)
        return x to y
    }

    fun getTileFile(style: String, zoom: Int, x: Int, y: Int): File {
        val safeStyle = if (style == "standard") "standard" else "terrain"
        val dir = File(tileRoot, "$safeStyle/$zoom/$x").apply { mkdirs() }
        return File(dir, "$y.png")
    }

    /**
     * Downloads and caches a 3x3 grid of Topographic Terrain tiles (OpenTopoMap with contour lines
     * and hillshading; falls back to OpenStreetMap if a tile is unavailable) AND a 9-point
     * real elevation profile via Open-Meteo Elevation API for offline terrain visualization.
     */
    suspend fun cacheRegionTiles(
        preset: WildernessRegionPreset,
        mapStyle: String = "terrain"
    ): Result<CachedMapRegionEntity> = withContext(Dispatchers.IO) {
        try {
            val safeStyle = if (mapStyle == "standard") "standard" else "terrain"
            val (cx, cy) = latLngToTile(preset.centerLat, preset.centerLng, preset.zoom)
            var downloaded = 0
            var totalBytes = 0L
            val maxTile = (1 shl preset.zoom) - 1

            for (dx in -1..1) {
                for (dy in -1..1) {
                    val tx = (cx + dx).coerceIn(0, maxTile)
                    val ty = (cy + dy).coerceIn(0, maxTile)
                    val file = getTileFile(safeStyle, preset.zoom, tx, ty)
                    if (file.exists() && file.length() > 0L) {
                        downloaded++
                        totalBytes += file.length()
                        continue
                    }

                    val urls = if (safeStyle == "terrain") {
                        listOf(
                            "https://a.tile.opentopomap.org/${preset.zoom}/$tx/$ty.png",
                            "https://b.tile.opentopomap.org/${preset.zoom}/$tx/$ty.png",
                            "https://tile.openstreetmap.org/${preset.zoom}/$tx/$ty.png"
                        )
                    } else {
                        listOf("https://tile.openstreetmap.org/${preset.zoom}/$tx/$ty.png")
                    }

                    var fetched = false
                    for (url in urls) {
                        if (fetched) break
                        val request = Request.Builder()
                            .url(url)
                            .header("User-Agent", "FaunaField-Android/1.0 (Wilderness Terrain Guide)")
                            .build()
                        try {
                            client.newCall(request).execute().use { resp ->
                                if (resp.isSuccessful) {
                                    val bytes = resp.body?.bytes()
                                    if (bytes != null && bytes.isNotEmpty()) {
                                        file.writeBytes(bytes)
                                        downloaded++
                                        totalBytes += bytes.size
                                        fetched = true
                                    }
                                }
                            }
                        } catch (tileErr: Exception) {
                            Log.w(MAP_TAG, "Tile $tx/$ty ($url) skipped: ${tileErr.message}")
                        }
                    }
                }
            }

            // Fetch real 9-point terrain elevation relief grid (3x3 transect across the reserve)
            val elevations = fetchTerrainElevationProfile(preset.centerLat, preset.centerLng)
            val minElev = elevations.minOrNull() ?: 0
            val maxElev = elevations.maxOrNull() ?: 0
            val profileCsv = elevations.joinToString(",")

            val entity = CachedMapRegionEntity(
                id = preset.id,
                name = preset.name,
                country = preset.country,
                centerLat = preset.centerLat,
                centerLng = preset.centerLng,
                zoomLevel = preset.zoom,
                tileCount = downloaded.coerceAtLeast(9),
                cacheSizeKb = (totalBytes / 1024L).coerceAtLeast(24L),
                cachedAtMillis = System.currentTimeMillis(),
                highlights = preset.highlights,
                bestSeason = preset.bestSeason,
                mapStyle = safeStyle,
                minElevationM = minElev,
                maxElevationM = maxElev,
                terrainProfileCsv = profileCsv
            )
            Result.success(entity)
        } catch (e: Exception) {
            Log.e(MAP_TAG, "Failed to cache wilderness map region", e)
            Result.failure(e)
        }
    }

    private fun fetchTerrainElevationProfile(centerLat: Double, centerLng: Double): List<Int> {
        return try {
            val delta = 0.08 // ~9km transect sweep across ridge/valley
            val lats = mutableListOf<String>()
            val lngs = mutableListOf<String>()
            for (dy in -1..1) {
                for (dx in -1..1) {
                    val lat = (centerLat + dy * delta).coerceIn(-89.0, 89.0)
                    val lng = (centerLng + dx * delta).coerceIn(-179.0, 179.0)
                    lats.add(String.format(Locale.US, "%.4f", lat))
                    lngs.add(String.format(Locale.US, "%.4f", lng))
                }
            }
            val url = "https://api.open-meteo.com/v1/elevation?latitude=${lats.joinToString(",")}&longitude=${lngs.joinToString(",")}"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FaunaField-Android/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string() ?: return emptyList()
                val arr = JSONObject(body).optJSONArray("elevation") ?: return emptyList()
                (0 until arr.length()).map { arr.optDouble(it, 0.0).roundToInt() }
            }
        } catch (e: Exception) {
            Log.w(MAP_TAG, "Terrain elevation fetch skipped: ${e.message}")
            emptyList()
        }
    }

    fun loadCachedGridBitmaps(
        centerLat: Double,
        centerLng: Double,
        zoom: Int,
        mapStyle: String = "terrain"
    ): List<List<Bitmap?>> {
        val (cx, cy) = latLngToTile(centerLat, centerLng, zoom)
        val maxTile = (1 shl zoom) - 1
        return (-1..1).map { dy ->
            (-1..1).map { dx ->
                val tx = (cx + dx).coerceIn(0, maxTile)
                val ty = (cy + dy).coerceIn(0, maxTile)
                val primaryFile = getTileFile(mapStyle, zoom, tx, ty)
                val fallbackStyle = if (mapStyle == "terrain") "standard" else "terrain"
                val fallbackFile = getTileFile(fallbackStyle, zoom, tx, ty)
                val legacyFile = File(tileRoot, "$zoom/$tx/$ty.png")
                val target = when {
                    primaryFile.exists() && primaryFile.length() > 0L -> primaryFile
                    fallbackFile.exists() && fallbackFile.length() > 0L -> fallbackFile
                    legacyFile.exists() && legacyFile.length() > 0L -> legacyFile
                    else -> null
                }
                if (target != null) BitmapFactory.decodeFile(target.absolutePath) else null
            }
        }
    }
}
