package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ExpeditionTrackEntity
import com.example.data.model.LocalExpeditionLogEntity
import com.example.data.model.WildlifeSpeciesEntity
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusEndangered
import com.example.ui.theme.StatusLeastConcern
import com.example.ui.theme.StatusNearThreatened
import com.example.ui.theme.StatusVulnerable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class LifeListEntry(
    val speciesName: String,
    val scientificName: String,
    val category: String,
    val conservationStatus: String,
    val sightingCount: Int,
    val firstSeenMillis: Long,
    val primaryLocation: String
)

fun LazyListScope.biodiversityAnalyticsSection(
    logs: List<LocalExpeditionLogEntity>,
    tracks: List<ExpeditionTrackEntity>,
    allSpecies: List<WildlifeSpeciesEntity>
) {
    val lifeList = logs
        .groupBy { it.speciesName.trim().lowercase() }
        .map { (_, group) ->
            val first = group.minBy { it.capturedAtMillis }
            val latest = group.maxBy { it.capturedAtMillis }
            LifeListEntry(
                speciesName = latest.speciesName,
                scientificName = latest.scientificName,
                category = latest.category,
                conservationStatus = latest.conservationStatus,
                sightingCount = group.size,
                firstSeenMillis = first.capturedAtMillis,
                primaryLocation = latest.locationName
            )
        }
        .sortedByDescending { it.sightingCount }

    val totalKm = tracks.sumOf { it.distanceMeters } / 1000.0
    val photoCount = logs.count { it.hasPhoto }
    val audioCount = logs.count { it.hasVoiceMemo }

    // 1. Expedition KPI Overview
    item(key = "analytics_kpi_card") {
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Biodiversity & Expedition Analytics", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Personal Life List, IUCN distribution & field telemetry",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatBox("Life List", "${lifeList.size}", "unique species", Modifier.weight(1f))
                    StatBox("Sightings", "${logs.size}", "field records", Modifier.weight(1f))
                    StatBox("Transects", String.format(Locale.US, "%.1f km", totalKm), "${tracks.size} tracks", Modifier.weight(1f))
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(4.dp))
                        Text("$photoCount geo-photos", style = MaterialTheme.typography.labelMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(4.dp))
                        Text("$audioCount voice memos", style = MaterialTheme.typography.labelMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(4.dp))
                        Text("${allSpecies.size} guide species", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }

    // 2. Taxonomic Category Donut Chart
    item(key = "analytics_category_donut") {
        val sourceCategories = if (logs.isNotEmpty()) logs.map { it.category } else allSpecies.map { it.category }
        val counts = sourceCategories.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
        val palette = listOf(
            Color(0xFF2E7D32),
            Color(0xFFB55D30),
            Color(0xFF0284C7),
            Color(0xFFD97706),
            Color(0xFF7C3AED),
            Color(0xFF64748B)
        )
        val total = counts.sumOf { it.value }.coerceAtLeast(1)

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (logs.isNotEmpty()) "Observed Taxonomic Breakdown" else "Field Guide Taxonomic Catalog",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Canvas(modifier = Modifier.size(116.dp)) {
                        val stroke = 24f
                        var startAngle = -90f
                        val inset = stroke / 2f
                        counts.forEachIndexed { idx, entry ->
                            val sweep = (entry.value.toFloat() / total.toFloat()) * 360f
                            drawArc(
                                color = palette[idx % palette.size],
                                startAngle = startAngle,
                                sweepAngle = (sweep - 2f).coerceAtLeast(2f),
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - stroke, size.height - stroke),
                                style = Stroke(width = stroke, cap = StrokeCap.Butt)
                            )
                            startAngle += sweep
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        counts.forEachIndexed { idx, (cat, count) ->
                            val pct = (count * 100) / total
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(palette[idx % palette.size])
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(cat, style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    text = "$count ($pct%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 3. IUCN Conservation Status Breakdown
    item(key = "analytics_iucn_bars") {
        val statuses = if (logs.isNotEmpty()) logs.map { it.conservationStatus } else allSpecies.map { it.conservationStatus }
        val total = statuses.size.coerceAtLeast(1)
        val tiers = listOf(
            Triple("CR", "Critically Endangered", StatusCritical),
            Triple("EN", "Endangered", StatusEndangered),
            Triple("VU", "Vulnerable", StatusVulnerable),
            Triple("NT", "Near Threatened", StatusNearThreatened),
            Triple("LC", "Least Concern", StatusLeastConcern)
        )

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (logs.isNotEmpty()) "Conservation Status of Your Sightings" else "Conservation Status in Offline Catalog",
                    style = MaterialTheme.typography.titleMedium
                )
                tiers.forEach { (code, label, accent) ->
                    val count = statuses.count { it.equals(code, ignoreCase = true) }
                    val frac = count.toFloat() / total.toFloat()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("$code · $label", style = MaterialTheme.typography.labelMedium)
                            Text("$count", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accent)
                        }
                        LinearProgressIndicator(
                            progress = { frac },
                            color = accent,
                            trackColor = accent.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }
    }

    // 4. Personal Species Life List
    item(key = "analytics_lifelist_header") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Personal Species Life List (${lifeList.size})", style = MaterialTheme.typography.titleMedium)
        }
    }

    if (lifeList.isEmpty()) {
        item(key = "analytics_lifelist_empty") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Your Life List starts with your first sighting", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Every unique animal or bird you log in Field Logs automatically builds your lifetime species checklist with first-seen date and sighting counts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        items(lifeList, key = { "life_${it.speciesName}" }) { entry ->
            val firstDate = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(entry.firstSeenMillis))
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(entry.speciesName, style = MaterialTheme.typography.titleSmall)
                        if (entry.scientificName.isNotBlank()) {
                            Text(
                                text = entry.scientificName,
                                style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "First seen $firstDate · ${entry.primaryLocation}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ConservationBadge(statusCode = entry.conservationStatus)
                        Text(
                            text = "${entry.sightingCount}x logged",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBox(title: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
