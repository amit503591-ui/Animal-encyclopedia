package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CommunitySighting
import com.example.data.model.IdentificationTip
import com.example.data.model.UiState
import com.example.ui.components.ConservationBadge
import com.example.ui.theme.StatusCritical
import com.example.util.AppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityForumScreen(
    isGuest: Boolean,
    sightingsState: UiState<List<CommunitySighting>>,
    selectedTipsState: UiState<List<IdentificationTip>>,
    strings: AppStrings,
    onSignInWithGoogle: () -> Unit,
    onCreateSighting: (
        speciesName: String,
        scientificName: String,
        region: String,
        category: String,
        conservationStatus: String,
        rareAlert: Boolean,
        description: String,
        expertTip: String
    ) -> Unit,
    onVerifySighting: (String) -> Unit,
    onOpenTips: (CommunitySighting) -> Unit,
    onPostTip: (postId: String, tipText: String) -> Unit
) {
    if (isGuest) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Forum,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = strings.communityForumTitle,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "You are currently in Guest Mode. Sign in with Google to view live wildlife sightings, receive rare species alerts, post field tips, and sync your local expedition logs to the cloud.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onSignInWithGoogle,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("forum_guest_signin_button")
                    ) {
                        Text("Sign in with Google")
                    }
                }
            }
        }
        return
    }

    var rareOnly by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var activeTipsSighting by remember { mutableStateOf<CommunitySighting?>(null) }
    var newTipText by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.communityForumTitle, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Share live sightings, peer-verify species, and exchange expert ID tips.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("share_sighting_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Post")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !rareOnly,
                    onClick = { rareOnly = false },
                    label = { Text("All Sightings") }
                )
                FilterChip(
                    selected = rareOnly,
                    onClick = { rareOnly = true },
                    leadingIcon = {
                        Icon(
                            Icons.Default.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Rare Species Alerts") },
                    modifier = Modifier.testTag("rare_alerts_filter_chip")
                )
            }
        }

        when (sightingsState) {
            UiState.Idle, UiState.Loading -> {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp)
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = sightingsState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                val filtered = if (rareOnly) {
                    sightingsState.data.filter { it.rareAlert }
                } else {
                    sightingsState.data
                }
                if (filtered.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(28.dp)
                            ) {
                                Icon(Icons.Default.Forum, contentDescription = null, modifier = Modifier.size(38.dp), tint = MaterialTheme.colorScheme.primary)
                                Text("No community sightings yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Be the first researcher to share a wildlife sighting or broadcast a rare species alert!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(onClick = { showCreateDialog = true }) {
                                    Text(strings.shareSighting)
                                }
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { sighting ->
                        SightingCard(
                            sighting = sighting,
                            strings = strings,
                            onVerify = { onVerifySighting(sighting.id) },
                            onOpenTips = {
                                activeTipsSighting = sighting
                                onOpenTips(sighting)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateSightingDialog(
            onDismiss = { showCreateDialog = false },
            onSubmit = { sp, sci, reg, cat, status, rare, desc, tip ->
                onCreateSighting(sp, sci, reg, cat, status, rare, desc, tip)
                showCreateDialog = false
            }
        )
    }

    val activePost = activeTipsSighting
    if (activePost != null) {
        ModalBottomSheet(onDismissRequest = { activeTipsSighting = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Expert ID Tips · ${activePost.speciesName}", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Observed in ${activePost.region} by ${activePost.authorName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider()

                when (selectedTipsState) {
                    UiState.Idle, UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        }
                    }
                    is UiState.Error -> {
                        Text(selectedTipsState.message, color = MaterialTheme.colorScheme.error)
                    }
                    is UiState.Success -> {
                        if (selectedTipsState.data.isEmpty()) {
                            Text(
                                "No expert tips added yet. Share plumage, track, or vocalization tips below!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            selectedTipsState.data.forEach { tip ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(tip.authorName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Text(tip.tipText, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = newTipText,
                        onValueChange = { newTipText = it },
                        placeholder = { Text("Add expert identification tip...") },
                        modifier = Modifier.weight(1f).testTag("new_tip_input")
                    )
                    IconButton(
                        onClick = {
                            if (newTipText.isNotBlank()) {
                                onPostTip(activePost.id, newTipText)
                                newTipText = ""
                            }
                        },
                        enabled = newTipText.isNotBlank(),
                        modifier = Modifier.testTag("send_tip_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send expert tip")
                    }
                }
            }
        }
    }
}

@Composable
private fun SightingCard(
    sighting: CommunitySighting,
    strings: AppStrings,
    onVerify: () -> Unit,
    onOpenTips: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (sighting.rareAlert) {
                Surface(
                    color = StatusCritical.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = StatusCritical,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = strings.rareSpeciesAlert,
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusCritical,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(sighting.speciesName, style = MaterialTheme.typography.titleLarge)
                    if (sighting.scientificName.isNotBlank()) {
                        Text(
                            sighting.scientificName,
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "${sighting.authorName} · ${sighting.region} · ${sighting.category}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ConservationBadge(statusCode = sighting.conservationStatus)
            }

            Text(sighting.description, style = MaterialTheme.typography.bodyMedium)

            if (sighting.expertTip.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Icon(
                            Icons.Default.TipsAndUpdates,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ID Tip: ${sighting.expertTip}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onVerify,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.ThumbUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Verify (${sighting.verificationsCount})")
                }
                OutlinedButton(
                    onClick = onOpenTips,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Expert Tips")
                }
            }
        }
    }
}

@Composable
private fun CreateSightingDialog(
    onDismiss: () -> Unit,
    onSubmit: (
        speciesName: String,
        scientificName: String,
        region: String,
        category: String,
        conservationStatus: String,
        rareAlert: Boolean,
        description: String,
        expertTip: String
    ) -> Unit
) {
    var speciesName by remember { mutableStateOf("") }
    var scientificName by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Bird") }
    var status by remember { mutableStateOf("LC") }
    var rareAlert by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf("") }
    var expertTip by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share Wildlife Sighting") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = speciesName,
                    onValueChange = { speciesName = it },
                    label = { Text("Species Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("forum_species_input")
                )
                OutlinedTextField(
                    value = scientificName,
                    onValueChange = { scientificName = it },
                    label = { Text("Scientific Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = region,
                    onValueChange = { region = it },
                    label = { Text("Region / Sanctuary *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("forum_region_input")
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf("Mammal", "Bird", "Reptile", "Amphibian", "Marine").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf("LC", "NT", "VU", "EN", "CR").forEach { s ->
                        FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s) })
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Broadcast Rare Species Alert", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Alerts subscribed researchers about rare/endangered sightings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = rareAlert, onCheckedChange = { rareAlert = it })
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Sighting Details *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("forum_desc_input")
                )
                OutlinedTextField(
                    value = expertTip,
                    onValueChange = { expertTip = it },
                    label = { Text("Expert Identification Tip") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(speciesName, scientificName, region, category, status, rareAlert, description, expertTip)
                },
                enabled = speciesName.isNotBlank() && region.isNotBlank() && description.isNotBlank(),
                modifier = Modifier.testTag("submit_sighting_button")
            ) {
                Text("Publish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
