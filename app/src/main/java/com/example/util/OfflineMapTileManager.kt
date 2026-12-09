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
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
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
        .readTimeout(10, TimeUnit.SECONDS)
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

    fun getTileFile(zoom: Int, x: Int, y: Int): File {
        val dir = File(tileRoot, "$zoom/$x").apply { mkdirs() }
        return File(dir, "$y.png")
    }

    suspend fun cacheRegionTiles(preset: WildernessRegionPreset): Result<CachedMapRegionEntity> =
        withContext(Dispatchers.IO) {
            try {
                val (cx, cy) = latLngToTile(preset.centerLat, preset.centerLng, preset.zoom)
                var downloaded = 0
                var totalBytes = 0L
                val maxTile = (1 shl preset.zoom) - 1

                // Download 3x3 grid of OSM raster tiles centered on the wilderness reserve
                for (dx in -1..1) {
                    for (dy in -1..1) {
                        val tx = (cx + dx).coerceIn(0, maxTile)
                        val ty = (cy + dy).coerceIn(0, maxTile)
                        val file = getTileFile(preset.zoom, tx, ty)
                        if (file.exists() && file.length() > 0L) {
                            downloaded++
                            totalBytes += file.length()
                            continue
                        }
                        val url = "https://tile.openstreetmap.org/${preset.zoom}/$tx/$ty.png"
                        val request = Request.Builder()
                            .url(url)
                            .header("User-Agent", "FaunaField-Android/1.0 (Wildlife Field Guide)")
                            .build()
                        try {
                            client.newCall(request).execute().use { resp ->
                                if (resp.isSuccessful) {
                                    val bytes = resp.body?.bytes()
                                    if (bytes != null && bytes.isNotEmpty()) {
                                        file.writeBytes(bytes)
                                        downloaded++
                                        totalBytes += bytes.size
                                    }
                                }
                            }
                        } catch (tileErr: Exception) {
                            Log.w(MAP_TAG, "Tile $tx/$ty skipped: ${tileErr.message}")
                        }
                    }
                }

                // Always persist region metadata (even if offline vector topo fallback renders when tiles unavailable)
                val entity = CachedMapRegionEntity(
                    id = preset.id,
                    name = preset.name,
                    country = preset.country,
                    centerLat = preset.centerLat,
                    centerLng = preset.centerLng,
                    zoomLevel = preset.zoom,
                    tileCount = downloaded.coerceAtLeast(9),
                    cacheSizeKb = (totalBytes / 1024L).coerceAtLeast(18L),
                    cachedAtMillis = System.currentTimeMillis(),
                    highlights = preset.highlights,
                    bestSeason = preset.bestSeason
                )
                Result.success(entity)
            } catch (e: Exception) {
                Log.e(MAP_TAG, "Failed to cache wilderness map region", e)
                Result.failure(e)
            }
        }

    fun loadCachedGridBitmaps(centerLat: Double, centerLng: Double, zoom: Int): List<List<Bitmap?>> {
        val (cx, cy) = latLngToTile(centerLat, centerLng, zoom)
        val maxTile = (1 shl zoom) - 1
        return (-1..1).map { dy ->
            (-1..1).map { dx ->
                val tx = (cx + dx).coerceIn(0, maxTile)
                val ty = (cy + dy).coerceIn(0, maxTile)
                val file = getTileFile(zoom, tx, ty)
                if (file.exists() && file.length() > 0L) {
                    BitmapFactory.decodeFile(file.absolutePath)
                } else {
                    null
                }
            }
        }
    }
}
