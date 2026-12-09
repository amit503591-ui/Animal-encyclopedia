package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CachedWeatherForecastEntity
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusLeastConcern
import com.example.ui.theme.StatusVulnerable
import com.example.util.FieldSensorSnapshot
import com.example.util.FieldSensorsManager
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class MedicalFieldProtocol(
    val id: String,
    val title: String,
    val urgency: String,
    val steps: List<String>
)

private val offlineMedicalProtocols = listOf(
    MedicalFieldProtocol(
        id = "snakebite",
        title = "Venomous Snakebite",
        urgency = "CRITICAL",
        steps = listOf(
            "Move calmly away from the snake; keep victim completely still to slow lymphatic spread.",
            "Remove rings, watches, and tight boots before swelling begins.",
            "Immobilize the bitten limb at or slightly below heart level with a light splint.",
            "DO NOT cut the wound, suck venom, apply ice, or use an arterial tourniquet.",
            "Note bite time & mark leading swelling edge with pen every 15 min; evacuate for antivenom."
        )
    ),
    MedicalFieldProtocol(
        id = "hypothermia",
        title = "Hypothermia & Exposure",
        urgency = "HIGH",
        steps = listOf(
            "Shelter from wind and rain immediately; insulate victim from frozen ground using sleeping pad/pack.",
            "Replace wet clothing with dry wool/synthetic layers and cover head & neck.",
            "Wrap in emergency thermal bivy; apply warm water bottles wrapped in cloth to armpits and groin.",
            "If fully alert, give warm sugary drinks — never alcohol or caffeine; handle severe cases gently."
        )
    ),
    MedicalFieldProtocol(
        id = "altitude",
        title = "Altitude Sickness (AMS / HAPE / HACE)",
        urgency = "HIGH",
        steps = listOf(
            "Stop ascending immediately if headache, nausea, dizziness, or insomnia develop above 2,500m.",
            "Red-flag symptoms (ataxia/stumbling, confusion, pink frothy cough, resting breathlessness): DESCEND AT LEAST 500–1,000m immediately.",
            "Keep victim upright and warm; hydrate steadily and avoid sedatives."
        )
    ),
    MedicalFieldProtocol(
        id = "heatstroke",
        title = "Heatstroke & Severe Dehydration",
        urgency = "HIGH",
        steps = listOf(
            "Move to deep shade; loosen clothing and aggressively cool neck, armpits, and groin with wet cloths and fanning.",
            "If conscious, sip oral rehydration salts (electrolytes + water) slowly.",
            "Altered mental status or collapse is a life-threatening emergency — prioritize rapid cooling and SOS evacuation."
        )
    ),
    MedicalFieldProtocol(
        id = "trauma",
        title = "Severe Bleeding & Fracture",
        urgency = "CRITICAL",
        steps = listOf(
            "Apply firm, continuous direct pressure with sterile gauze or clean cloth for at least 10 minutes.",
            "If life-threatening limb hemorrhage does not stop, apply a tourniquet 5–7 cm above the wound and record the exact time applied.",
            "Splint suspected fractures in the position found, checking pulse and warmth below the splint."
        )
    )
)

fun LazyListScope.fieldInstrumentsAndSosSection(
    latestCachedWeather: CachedWeatherForecastEntity?,
    onShowMessage: (String) -> Unit
) {
    item(key = "compass_baro_hud") {
        CompassAltimeterBarometerCard(
            latestCachedWeather = latestCachedWeather,
            onShowMessage = onShowMessage
        )
    }
    item(key = "emergency_sos_beacon") {
        EmergencySosBeaconCard(onShowMessage = onShowMessage)
    }
    item(key = "offline_medical_guide") {
        OfflineMedicalGuideCard()
    }
}

@Composable
private fun CompassAltimeterBarometerCard(
    latestCachedWeather: CachedWeatherForecastEntity?,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val sensorsManager = remember(context) { FieldSensorsManager(context) }
    val snapshot by sensorsManager.observeFieldSensors().collectAsStateWithLifecycle(
        initialValue = FieldSensorSnapshot()
    )

    var gpsAltitudeM by remember { mutableStateOf<Double?>(null) }

    val refreshGpsAlt: () -> Unit = {
        val loc = readDeviceLocationForTools(context)
        if (loc != null && loc.hasAltitude()) {
            gpsAltitudeM = loc.altitude
        }
    }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            refreshGpsAlt()
        }
    }

    val effectivePressure = snapshot.pressureHpa?.toDouble() ?: latestCachedWeather?.surfacePressureHpa
    val effectiveAltitudeM = gpsAltitudeM ?: snapshot.barometricAltitudeM?.toDouble() ?: latestCachedWeather?.elevationMeters
    val stormWarning = snapshot.stormDropAlert || latestCachedWeather?.pressureTrend == "Falling"

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Wilderness Compass & Instruments", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = if (snapshot.hasCompassSensor) "Live magnetometer & barometer HUD" else "Compass sensor unavailable on emulator/device",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "${snapshot.azimuthDegrees.roundToInt()}° ${snapshot.cardinalDirection}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Live Rotating Compass Rose Canvas
            val dialRingColor = MaterialTheme.colorScheme.outline
            val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
            val northColor = StatusCritical
            val accentColor = MaterialTheme.colorScheme.primary
            val centerBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            ) {
                Canvas(modifier = Modifier.size(176.dp)) {
                    val radius = size.minDimension / 2f - 8f
                    val center = Offset(size.width / 2f, size.height / 2f)

                    drawCircle(color = centerBg, radius = radius, center = center)
                    drawCircle(color = dialRingColor, radius = radius, center = center, style = Stroke(width = 3f))

                    // Fixed top lubber line indicator
                    drawLine(
                        color = accentColor,
                        start = Offset(center.x, center.y - radius - 8f),
                        end = Offset(center.x, center.y - radius + 12f),
                        strokeWidth = 5f
                    )

                    // Rotate dial opposite to heading so North tracks real magnetic North
                    rotate(degrees = -snapshot.azimuthDegrees, pivot = center) {
                        for (deg in 0 until 360 step 15) {
                            val rad = Math.toRadians((deg - 90).toDouble())
                            val isMajor = deg % 90 == 0
                            val innerR = radius - if (isMajor) 18f else 9f
                            val p1 = Offset(
                                center.x + (innerR * cos(rad)).toFloat(),
                                center.y + (innerR * sin(rad)).toFloat()
                            )
                            val p2 = Offset(
                                center.x + (radius * cos(rad)).toFloat(),
                                center.y + (radius * sin(rad)).toFloat()
                            )
                            drawLine(
                                color = if (deg == 0) northColor else tickColor,
                                start = p1,
                                end = p2,
                                strokeWidth = if (isMajor) 4f else 1.5f
                            )
                        }

                        // North pointer needle
                        val northPath = Path().apply {
                            moveTo(center.x, center.y - radius * 0.62f)
                            lineTo(center.x - 10f, center.y)
                            lineTo(center.x + 10f, center.y)
                            close()
                        }
                        drawPath(northPath, color = northColor)

                        // South counter-needle
                        val southPath = Path().apply {
                            moveTo(center.x, center.y + radius * 0.56f)
                            lineTo(center.x - 8f, center.y)
                            lineTo(center.x + 8f, center.y)
                            close()
                        }
                        drawPath(southPath, color = tickColor.copy(alpha = 0.55f))
                    }

                    drawCircle(color = accentColor, radius = 8f, center = center)
                }

                // Cardinal badges overlay
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("N", style = MaterialTheme.typography.labelSmall, color = StatusCritical, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(114.dp))
                    Text("S", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Altimeter + Barometric Storm Alerter Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Terrain, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text("Altimeter", style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            text = if (effectiveAltitudeM != null) "${effectiveAltitudeM.roundToInt()} m" else "—",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (effectiveAltitudeM != null) "${(effectiveAltitudeM * 3.28084).roundToInt()} ft ASL" else "Tap GPS lock",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = if (stormWarning) {
                        StatusVulnerable.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Speed,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (stormWarning) StatusVulnerable else MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Barometer", style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            text = if (effectivePressure != null) "${effectivePressure.roundToInt()} hPa" else "No sensor",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                snapshot.stormDropAlert -> "STORM DROP (${String.format(Locale.US, "%.1f", snapshot.pressureDeltaHpa)} hPa)"
                                snapshot.pressureHpa != null -> "Live Δ ${String.format(Locale.US, "%+.1f", snapshot.pressureDeltaHpa)} hPa"
                                latestCachedWeather != null -> "Cached: ${latestCachedWeather.pressureTrend}"
                                else -> "Cache weather for trend"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (stormWarning) StatusVulnerable else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (stormWarning) {
                Surface(
                    color = StatusVulnerable.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = StatusVulnerable, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Barometric Storm Alert: Falling pressure detected. Descend exposed ridges and waterproof field optics.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmergencySosBeaconCard(
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val sensorsManager = remember(context) { FieldSensorsManager(context) }

    var lat by remember { mutableDoubleStateOf(0.0) }
    var lng by remember { mutableDoubleStateOf(0.0) }
    var alt by remember { mutableDoubleStateOf(0.0) }
    var hasFix by remember { mutableStateOf(false) }

    var sosStrobeActive by remember { mutableStateOf(false) }
    var sosPulseVisualOn by remember { mutableStateOf(false) }

    fun refreshGpsFix() {
        val loc = readDeviceLocationForTools(context)
        if (loc != null) {
            lat = loc.latitude
            lng = loc.longitude
            alt = if (loc.hasAltitude()) loc.altitude else 0.0
            hasFix = true
        } else {
            onShowMessage("No cached GPS fix yet — step outdoors for satellite lock.")
        }
    }

    val locPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) refreshGpsFix() else onShowMessage("Location permission needed for SOS coordinates.")
    }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            val loc = readDeviceLocationForTools(context)
            if (loc != null) {
                lat = loc.latitude
                lng = loc.longitude
                alt = if (loc.hasAltitude()) loc.altitude else 0.0
                hasFix = true
            }
        }
    }

    LaunchedEffect(sosStrobeActive) {
        if (sosStrobeActive) {
            sensorsManager.runMorseSosLoop { pulseOn ->
                sosPulseVisualOn = pulseOn
            }
        } else {
            sensorsManager.setTorch(false)
            sosPulseVisualOn = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { sensorsManager.setTorch(false) }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (sosPulseVisualOn) StatusCritical.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface
        ),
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(StatusCritical.copy(alpha = 0.16f))
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = StatusCritical, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Offline Emergency SOS Beacon", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Zero-signal coordinates, SMS prefill & Morse strobe",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Coordinate readout card
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (hasFix) {
                            String.format(Locale.US, "%.5f°, %.5f°  (Alt: %.0f m)", lat, lng, alt)
                        } else {
                            "GPS Fix Pending — tap Refresh GPS"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (hasFix) {
                        Text(
                            text = "DMS: ${FieldSensorsManager.formatDms(lat, lng)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // SOS Action Row
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val hasFine = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasFine) refreshGpsFix() else locPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sos_refresh_gps_button")
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("GPS Lock")
                }

                OutlinedButton(
                    onClick = {
                        val text = if (hasFix) {
                            "SOS Coordinates: ${String.format(Locale.US, "%.5f, %.5f", lat, lng)} | DMS: ${FieldSensorsManager.formatDms(lat, lng)} | Alt: ${alt.roundToInt()}m"
                        } else {
                            "SOS Emergency — FaunaField Researcher (acquiring GPS)"
                        }
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cb?.setPrimaryClip(ClipData.newPlainText("SOS Coordinates", text))
                        onShowMessage("Emergency coordinates copied to clipboard.")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sos_copy_coords_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy GPS")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { sosStrobeActive = !sosStrobeActive },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (sosStrobeActive) StatusCritical else MaterialTheme.colorScheme.secondary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sos_flashlight_strobe_button")
                ) {
                    Icon(
                        imageVector = if (sosStrobeActive) Icons.Default.FlashlightOff else Icons.Default.FlashlightOn,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (sosStrobeActive) "Stop SOS" else "Morse SOS")
                }

                Button(
                    onClick = {
                        val body = if (hasFix) {
                            "SOS EMERGENCY (FaunaField): Need assistance at GPS ${String.format(Locale.US, "%.5f, %.5f", lat, lng)} (${FieldSensorsManager.formatDms(lat, lng)}), Elev ${alt.roundToInt()}m."
                        } else {
                            "SOS EMERGENCY (FaunaField): Remote field researcher requesting emergency assistance."
                        }
                        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
                            putExtra("sms_body", body)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        try {
                            context.startActivity(smsIntent)
                        } catch (_: Exception) {
                            onShowMessage("No SMS app available on this device.")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCritical),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sos_sms_compose_button")
                ) {
                    Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SOS SMS")
                }
            }
        }
    }
}

@Composable
private fun OfflineMedicalGuideCard() {
    var expandedId by remember { mutableStateOf<String?>(offlineMedicalProtocols.first().id) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocalHospital, contentDescription = null, tint = StatusCritical, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Offline Wilderness Medical Field Guide", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Always available off-grid · Emergency reference protocols",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            offlineMedicalProtocols.forEachIndexed { index, protocol ->
                if (index > 0) HorizontalDivider()
                val isOpen = expandedId == protocol.id
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedId = if (isOpen) null else protocol.id }
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Text(protocol.title, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = if (protocol.urgency == "CRITICAL") StatusCritical.copy(alpha = 0.16f) else StatusVulnerable.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = protocol.urgency,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (protocol.urgency == "CRITICAL") StatusCritical else StatusVulnerable,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Icon(
                            imageVector = if (isOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isOpen) "Collapse" else "Expand"
                        )
                    }

                    AnimatedVisibility(visible = isOpen) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            protocol.steps.forEachIndexed { idx, step ->
                                Text(
                                    text = "${idx + 1}. $step",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
private fun readDeviceLocationForTools(context: Context): android.location.Location? {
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
                if (loc != null) return loc
            }
        }
        null
    } catch (_: Exception) {
        null
    }
}
