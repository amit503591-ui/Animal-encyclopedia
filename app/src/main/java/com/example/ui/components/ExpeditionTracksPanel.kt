package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocation
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.ExpeditionTrackEntity
import com.example.data.model.LocalExpeditionLogEntity
import com.example.data.model.TrackBreadcrumbPoint
import com.example.util.FieldSensorsManager
import com.example.util.ReportExporter
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

fun parseTrackPoints(pointsJson: String): List<TrackBreadcrumbPoint> {
    return try {
        val arr = JSONArray(pointsJson)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            TrackBreadcrumbPoint(
                lat = o.optDouble("lat", 0.0),
                lng = o.optDouble("lng", 0.0),
                altitudeM = o.optDouble("alt", 0.0),
                timestampMillis = o.optLong("ts", 0L)
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

fun serializeTrackPoints(points: List<TrackBreadcrumbPoint>): String {
    val arr = JSONArray()
    points.forEach { pt ->
        arr.put(
            JSONObject().apply {
                put("lat", pt.lat)
                put("lng", pt.lng)
                put("alt", pt.altitudeM)
                put("ts", pt.timestampMillis)
            }
        )
    }
    return arr.toString()
}

fun LazyListScope.expeditionTracksSection(
    savedTracks: List<ExpeditionTrackEntity>,
    expeditionLogs: List<LocalExpeditionLogEntity>,
    onSaveTrack: (
        name: String,
        regionName: String,
        startedAtMillis: Long,
        endedAtMillis: Long,
        distanceMeters: Double,
        elevationGainMeters: Double,
        points: List<TrackBreadcrumbPoint>,
        notes: String
    ) -> Unit,
    onDeleteTrack: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    item(key = "live_gps_recorder") {
        LiveGpsTransectRecorderCard(
            onSaveTrack = onSaveTrack,
            onShowMessage = onShowMessage
        )
    }

    item(key = "saved_tracks_header") {
        Text(
            text = "Saved Offline GPS Transects (${savedTracks.size})",
            style = MaterialTheme.typography.titleMedium
        )
    }

    if (savedTracks.isEmpty()) {
        item(key = "tracks_empty") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().padding(24.dp)
                ) {
                    Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("No recorded GPS transects yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Start a live breadcrumb recording above to track field distance, elevation gain, and export GIS-ready .gpx files.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        items(savedTracks, key = { "track_${it.id}" }) { track ->
            SavedGpsTrackCard(
                track = track,
                expeditionLogs = expeditionLogs,
                onDelete = { onDeleteTrack(track.id) },
                onShowMessage = onShowMessage
            )
        }
    }
}

@Composable
private fun LiveGpsTransectRecorderCard(
    onSaveTrack: (
        name: String,
        regionName: String,
        startedAtMillis: Long,
        endedAtMillis: Long,
        distanceMeters: Double,
        elevationGainMeters: Double,
        points: List<TrackBreadcrumbPoint>,
        notes: String
    ) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var trackName by remember { mutableStateOf("Morning Wildlife Transect") }
    var isRecording by remember { mutableStateOf(false) }
    var startMillis by remember { mutableLongStateOf(0L) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var totalDistanceM by remember { mutableDoubleStateOf(0.0) }
    var elevationGainM by remember { mutableDoubleStateOf(0.0) }
    val recordedPoints = remember { mutableStateListOf<TrackBreadcrumbPoint>() }

    fun appendLocation(loc: Location) {
        val newPt = TrackBreadcrumbPoint(
            lat = loc.latitude,
            lng = loc.longitude,
            altitudeM = if (loc.hasAltitude()) loc.altitude else 0.0,
            timestampMillis = System.currentTimeMillis()
        )
        val prev = recordedPoints.lastOrNull()
        if (prev != null) {
            val d = FieldSensorsManager.haversineMeters(prev.lat, prev.lng, newPt.lat, newPt.lng)
            if (d >= 2.0) {
                totalDistanceM += d
                val gain = newPt.altitudeM - prev.altitudeM
                if (gain > 0.5) elevationGainM += gain
                recordedPoints.add(newPt)
            }
        } else {
            recordedPoints.add(newPt)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            recordedPoints.clear()
            totalDistanceM = 0.0
            elevationGainM = 0.0
            startMillis = System.currentTimeMillis()
            elapsedSec = 0L
            isRecording = true
        } else {
            onShowMessage("Location permission is required to record GPS breadcrumb trails.")
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            while (isRecording) {
                delay(1000L)
                elapsedSec = ((System.currentTimeMillis() - startMillis) / 1000L).coerceAtLeast(0L)
            }
        }
    }

    @SuppressLint("MissingPermission")
    DisposableEffect(isRecording) {
        if (!isRecording) {
            onDispose { }
        } else {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val listener = LocationListener { loc -> appendLocation(loc) }
            if (lm != null && ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                // Seed initial fix if available
                val seed = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                if (seed != null) appendLocation(seed)
                try {
                    if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                        lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 4000L, 4f, listener, Looper.getMainLooper())
                    }
                    if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                        lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 8000L, 8f, listener, Looper.getMainLooper())
                    }
                } catch (_: Exception) {
                }
            }
            onDispose {
                try {
                    lm?.removeUpdates(listener)
                } catch (_: Exception) {
                }
            }
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Offline GPS Breadcrumb Recorder", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = if (isRecording) "Recording active GPS transect..." else "Track distance, elevation & export GPX 1.1",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isRecording) {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = "REC",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = trackName,
                onValueChange = { trackName = it },
                label = { Text("Transect / Trail Name") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Live metrics strip
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TrackMetricTile("Distance", String.format(Locale.US, "%.2f km", totalDistanceM / 1000.0), Modifier.weight(1f))
                TrackMetricTile("Elev Gain", "+${elevationGainM.roundToInt()} m", Modifier.weight(1f))
                TrackMetricTile("Points", "${recordedPoints.size} pts", Modifier.weight(1f))
                TrackMetricTile("Time", "${elapsedSec / 60}m ${elapsedSec % 60}s", Modifier.weight(1f))
            }

            if (recordedPoints.isNotEmpty()) {
                TrackPolylineCanvas(
                    points = recordedPoints,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        if (isRecording) {
                            isRecording = false
                            if (recordedPoints.isNotEmpty()) {
                                val first = recordedPoints.first()
                                onSaveTrack(
                                    trackName.ifBlank { "Field Transect" },
                                    String.format(Locale.US, "%.3f°, %.3f°", first.lat, first.lng),
                                    startMillis,
                                    System.currentTimeMillis(),
                                    totalDistanceM,
                                    elevationGainM,
                                    recordedPoints.toList(),
                                    "Offline GPS breadcrumb trail"
                                )
                                recordedPoints.clear()
                                totalDistanceM = 0.0
                                elevationGainM = 0.0
                            } else {
                                onShowMessage("No GPS points captured yet — try pinning a manual waypoint outdoors.")
                            }
                        } else {
                            val hasFine = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasFine) {
                                recordedPoints.clear()
                                totalDistanceM = 0.0
                                elevationGainM = 0.0
                                startMillis = System.currentTimeMillis()
                                elapsedSec = 0L
                                isRecording = true
                            } else {
                                permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                        }
                    },
                    colors = if (isRecording) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("start_stop_gps_track_button")
                ) {
                    Icon(if (isRecording) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRecording) "Stop & Save Track" else "Start Transect")
                }

                if (isRecording) {
                    OutlinedButton(
                        onClick = {
                            @SuppressLint("MissingPermission")
                            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                            val loc = if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                                    ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                            } else null
                            if (loc != null) {
                                val pt = TrackBreadcrumbPoint(loc.latitude, loc.longitude, if (loc.hasAltitude()) loc.altitude else 0.0, System.currentTimeMillis())
                                recordedPoints.add(pt)
                                onShowMessage("Pinned GPS breadcrumb (${recordedPoints.size} pts).")
                            } else {
                                onShowMessage("Waiting for GPS satellite fix...")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pin_breadcrumb_button")
                    ) {
                        Icon(Icons.Default.AddLocation, contentDescription = "Pin waypoint")
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedGpsTrackCard(
    track: ExpeditionTrackEntity,
    expeditionLogs: List<LocalExpeditionLogEntity>,
    onDelete: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val points = remember(track.pointsJson) { parseTrackPoints(track.pointsJson) }
    val dateStr = remember(track.startedAtMillis) {
        SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.getDefault()).format(Date(track.startedAtMillis))
    }

    Card(
        shape = RoundedCornerShape(20.dp),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "$dateStr · ${track.regionName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete GPS track")
                }
            }

            if (points.isNotEmpty()) {
                TrackPolylineCanvas(
                    points = points,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = String.format(Locale.US, "%.2f km", track.distanceMeters / 1000.0),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Terrain, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(3.dp))
                        Text("+${track.elevationGainMeters.roundToInt()}m", style = MaterialTheme.typography.labelMedium)
                    }
                    Text("${track.pointCount} pts", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                OutlinedButton(
                    onClick = {
                        try {
                            val gpxFile = ReportExporter.exportTrackToGpx(context, track, points, expeditionLogs)
                            onShowMessage("Exported GPX: ${gpxFile.name}")
                            ReportExporter.shareExportedFile(context, gpxFile, "application/gpx+xml")
                        } catch (e: Exception) {
                            onShowMessage("GPX export failed: ${e.localizedMessage}")
                        }
                    },
                    modifier = Modifier.testTag("export_gpx_${track.id}")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("GPX")
                }
            }
        }
    }
}

@Composable
private fun TrackMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun TrackPolylineCanvas(
    points: List<TrackBreadcrumbPoint>,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val pinColor = MaterialTheme.colorScheme.secondary
    val bgColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)

    Box(modifier = modifier.clip(RoundedCornerShape(14.dp))) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(color = bgColor)
            if (points.isEmpty()) return@Canvas
            val pad = 18f
            val minLat = points.minOf { it.lat }
            val maxLat = points.maxOf { it.lat }
            val minLng = points.minOf { it.lng }
            val maxLng = points.maxOf { it.lng }
            val latSpan = (maxLat - minLat).coerceAtLeast(0.0002)
            val lngSpan = (maxLng - minLng).coerceAtLeast(0.0002)

            fun toOffset(pt: TrackBreadcrumbPoint): Offset {
                val x = pad + ((pt.lng - minLng) / lngSpan).toFloat() * (size.width - pad * 2f)
                val y = size.height - pad - ((pt.lat - minLat) / latSpan).toFloat() * (size.height - pad * 2f)
                return Offset(x, y)
            }

            if (points.size > 1) {
                val path = Path()
                points.forEachIndexed { idx, pt ->
                    val o = toOffset(pt)
                    if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                }
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            val startO = toOffset(points.first())
            val endO = toOffset(points.last())
            drawCircle(color = Color(0xFF2E7D32), radius = 7f, center = startO)
            drawCircle(color = pinColor, radius = 8f, center = endO)
        }
    }
}
