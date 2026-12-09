package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.local.BiomeGearKit
import com.example.data.local.GearKitPresets
import com.example.data.model.ExpeditionGearItemEntity
import com.example.ui.theme.StatusLeastConcern
import com.example.ui.theme.StatusVulnerable
import java.util.Locale

fun LazyListScope.gearChecklistSection(
    allGear: List<ExpeditionGearItemEntity>,
    selectedFilter: String,
    showBiomeKits: Boolean,
    onSelectFilter: (String) -> Unit,
    onToggleShowBiomeKits: () -> Unit,
    onOpenAddDialog: () -> Unit,
    onEditItem: (ExpeditionGearItemEntity) -> Unit,
    onTogglePacked: (id: String, packed: Boolean) -> Unit,
    onUpdateQuantity: (id: String, quantity: Int) -> Unit,
    onDeleteItem: (id: String) -> Unit,
    onLoadBiomeKit: (BiomeGearKit) -> Unit,
    onResetAllPacked: () -> Unit
) {
    val totalCount = allGear.size
    val packedCount = allGear.count { it.isPacked }
    val unpackedEssentials = allGear.count { it.isEssential && !it.isPacked }
    val totalWeightGrams = allGear.sumOf { it.weightGrams * it.quantity }
    val packedWeightGrams = allGear.filter { it.isPacked }.sumOf { it.weightGrams * it.quantity }
    val progress = if (totalCount > 0) packedCount.toFloat() / totalCount.toFloat() else 0f

    val filteredGear = when (selectedFilter) {
        "All" -> allGear
        "Unpacked" -> allGear.filter { !it.isPacked }
        "Essential" -> allGear.filter { it.isEssential }
        else -> allGear.filter { it.category.equals(selectedFilter, ignoreCase = true) }
    }

    // 1. Pack Readiness & Weight Dashboard
    item(key = "gear_dashboard") {
        GearReadinessDashboardCard(
            totalCount = totalCount,
            packedCount = packedCount,
            unpackedEssentials = unpackedEssentials,
            packedWeightGrams = packedWeightGrams,
            totalWeightGrams = totalWeightGrams,
            progress = progress,
            onOpenAddDialog = onOpenAddDialog,
            onToggleBiomeKits = onToggleShowBiomeKits,
            onResetAllPacked = onResetAllPacked
        )
    }

    // 2. Optional Biome Survival Kit Quick-Loader
    if (showBiomeKits) {
        item(key = "gear_biome_kits") {
            BiomeKitSelectorCard(
                onLoadBiomeKit = onLoadBiomeKit
            )
        }
    }

    // 3. Category & Status Filter Row
    item(key = "gear_filter_strip") {
        val filters = listOf("All", "Unpacked", "Essential") + GearKitPresets.categories
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            filters.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(filter) },
                    modifier = Modifier.testTag("gear_filter_${filter.lowercase().replace(" ", "_")}")
                )
            }
        }
    }

    // 4. Filtered Gear Items
    if (filteredGear.isEmpty()) {
        item(key = "gear_empty_filter") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Backpack,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = if (selectedFilter == "Unpacked") "Everything is packed!" else "No equipment in \"$selectedFilter\"",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Tap + Add Gear to add custom survival or research equipment stored 100% offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        items(filteredGear, key = { "gear_${it.id}" }) { item ->
            GearItemCard(
                item = item,
                onTogglePacked = { onTogglePacked(item.id, it) },
                onDecrementQty = { if (item.quantity > 1) onUpdateQuantity(item.id, item.quantity - 1) },
                onIncrementQty = { onUpdateQuantity(item.id, item.quantity + 1) },
                onEdit = { onEditItem(item) },
                onDelete = { onDeleteItem(item.id) }
            )
        }
    }
}

@Composable
private fun GearReadinessDashboardCard(
    totalCount: Int,
    packedCount: Int,
    unpackedEssentials: Int,
    packedWeightGrams: Int,
    totalWeightGrams: Int,
    progress: Float,
    onOpenAddDialog: () -> Unit,
    onToggleBiomeKits: () -> Unit,
    onResetAllPacked: () -> Unit
) {
    val essentialsReady = unpackedEssentials == 0 && totalCount > 0
    val statusColor = if (essentialsReady) StatusLeastConcern else StatusVulnerable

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Field Gear & Survival Kit", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Stored 100% offline · $packedCount / $totalCount items packed",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onOpenAddDialog,
                    modifier = Modifier.testTag("add_gear_item_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Gear")
                }
            }

            // Pack Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (essentialsReady) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (essentialsReady) {
                                "All survival essentials packed"
                            } else {
                                "$unpackedEssentials critical survival item${if (unpackedEssentials == 1) "" else "s"} unpacked"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Scale,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${formatWeight(packedWeightGrams)} / ${formatWeight(totalWeightGrams)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Quick Actions: Biome Survival Kits + Reset Pack
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                OutlinedButton(
                    onClick = onToggleBiomeKits,
                    modifier = Modifier.testTag("toggle_biome_kits_button")
                ) {
                    Icon(Icons.Default.Terrain, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Biome Survival Kits")
                }
                OutlinedButton(
                    onClick = onResetAllPacked,
                    enabled = packedCount > 0,
                    modifier = Modifier.testTag("reset_gear_checklist_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Unpack All")
                }
            }
        }
    }
}

@Composable
private fun BiomeKitSelectorCard(
    onLoadBiomeKit: (BiomeGearKit) -> Unit
) {
    val kits = remember { GearKitPresets.biomeKits() }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Append Biome-Specific Survival Loadout",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Adds specialized items without erasing your custom gear.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            kits.forEach { kit ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(kit.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = kit.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        AssistChip(
                            onClick = { onLoadBiomeKit(kit) },
                            label = { Text("+${kit.items.size}") },
                            modifier = Modifier.testTag("load_biome_kit_${kit.id}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GearItemCard(
    item: ExpeditionGearItemEntity,
    onTogglePacked: (Boolean) -> Unit,
    onDecrementQty: () -> Unit,
    onIncrementQty: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val totalItemWeight = item.weightGrams * item.quantity
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isPacked) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (item.isPacked) 0.dp else 1.5.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Checkbox(
                    checked = item.isPacked,
                    onCheckedChange = onTogglePacked,
                    modifier = Modifier.testTag("gear_checkbox_${item.id}")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleSmall,
                            textDecoration = if (item.isPacked) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (item.isPacked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        if (item.isEssential) {
                            Surface(
                                color = StatusVulnerable.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(StatusVulnerable)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "ESSENTIAL",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusVulnerable,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${item.category} · ${formatWeight(totalItemWeight)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (item.biomeTag != "Core") {
                            Text(
                                text = "· ${item.biomeTag}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_gear_${item.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit gear item", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_gear_${item.id}")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete gear item", modifier = Modifier.size(18.dp))
                }
            }

            if (item.notes.isNotBlank()) {
                Text(
                    text = item.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 48.dp, end = 12.dp)
                )
            }

            // Quantity stepper
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                Text(
                    text = "Qty:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(
                    onClick = onDecrementQty,
                    enabled = item.quantity > 1,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease quantity", modifier = Modifier.size(16.dp))
                }
                Text(
                    text = item.quantity.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                IconButton(
                    onClick = onIncrementQty,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Increase quantity", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GearItemEditorDialog(
    editingItem: ExpeditionGearItemEntity?,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        category: String,
        quantity: Int,
        weightGrams: Int,
        isEssential: Boolean,
        notes: String,
        biomeTag: String,
        isPacked: Boolean
    ) -> Unit
) {
    var name by remember(editingItem) { mutableStateOf(editingItem?.name ?: "") }
    var category by remember(editingItem) { mutableStateOf(editingItem?.category ?: "Survival") }
    var quantityText by remember(editingItem) { mutableStateOf((editingItem?.quantity ?: 1).toString()) }
    var weightText by remember(editingItem) { mutableStateOf((editingItem?.weightGrams ?: 150).toString()) }
    var isEssential by remember(editingItem) { mutableStateOf(editingItem?.isEssential ?: true) }
    var notes by remember(editingItem) { mutableStateOf(editingItem?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.HealthAndSafety, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(if (editingItem == null) "Add Expedition Gear" else "Edit Gear Item")
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Equipment Name *") },
                    placeholder = { Text("e.g. Bear Spray, Satellite Messenger") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gear_name_input")
                )

                Text("Category", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GearKitPresets.categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Qty") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gear_qty_input")
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("Weight (g)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gear_weight_input")
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Critical Survival Essential", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Flags readiness warning if left unpacked",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isEssential,
                        onCheckedChange = { isEssential = it },
                        modifier = Modifier.testTag("gear_essential_switch")
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Inspection & Packing Notes") },
                    placeholder = { Text("Battery check, waterproofing, expiration date...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gear_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = quantityText.toIntOrNull()?.coerceIn(1, 99) ?: 1
                    val wt = weightText.toIntOrNull()?.coerceIn(0, 50000) ?: 0
                    onSave(
                        editingItem?.id,
                        name,
                        category,
                        qty,
                        wt,
                        isEssential,
                        notes,
                        editingItem?.biomeTag ?: "Custom",
                        editingItem?.isPacked ?: false
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_gear_item_button")
            ) {
                Text(if (editingItem == null) "Save Offline" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun formatWeight(grams: Int): String {
    return if (grams >= 1000) {
        String.format(Locale.US, "%.2f kg", grams / 1000.0)
    } else {
        "${grams} g"
    }
}
