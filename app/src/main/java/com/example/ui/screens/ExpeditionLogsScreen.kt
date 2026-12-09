package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.local.BiomeGearKit
import com.example.data.model.ExpeditionGearItemEntity
import com.example.data.model.ExpeditionTrackEntity
import com.example.data.model.LocalExpeditionLogEntity
import com.example.data.model.TrackBreadcrumbPoint
import com.example.data.model.WildlifeSpeciesEntity
import com.example.ui.components.ConservationBadge
import com.example.ui.components.GearItemEditorDialog
import com.example.ui.components.biodiversityAnalyticsSection
import com.example.ui.components.expeditionTracksSection
import com.example.ui.components.gearChecklistSection
import com.example.util.AppStrings
import com.example.util.ReportExporter
import com.example.util.VoiceMemoRecorder
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExpeditionPrefill(
    val speciesName: String = "",
    val scientificName: String = "",
    val category: String = "Mammal",
    val conservationStatus: String = "LC",
    val locationName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val localPhotoPath: String? = null,
    val localAudioPath: String? = null,
    val voiceDurationSec: Long = 0L
)

@Composable
fun ExpeditionLogsScreen(
    logs: List<LocalExpeditionLogEntity>,
    savedTracks: List<ExpeditionTrackEntity>,
    gearItems: List<ExpeditionGearItemEntity>,
    allSpecies: List<WildlifeSpeciesEntity>,
    pendingSyncCount: Int,
    isSyncing: Boolean,
    researcherName: String,
    strings: AppStrings,
    prefill: ExpeditionPrefill?,
    onClearPrefill: () -> Unit,
    onAddLog: (
        speciesName: String,
        scientificName: String,
        category: String,
        conservationStatus: String,
        notes: String,
        latitude: Double,
        longitude: Double,
        locationName: String,
        localPhotoPath: String?,
        localAudioPath: String?,
        voiceDurationSec: Long
    ) -> Unit,
    onDeleteLog: (String) -> Unit,
    onSyncNow: () -> Unit,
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
    onToggleGearPacked: (id: String, packed: Boolean) -> Unit,
    onUpdateGearQuantity: (id: String, quantity: Int) -> Unit,
    onSaveGearItem: (
        existingId: String?,
        name: String,
        category: String,
        quantity: Int,
        weightGrams: Int,
        isEssential: Boolean,
        notes: String,
        biomeTag: String,
        isPacked: Boolean
    ) -> Unit,
    onDeleteGearItem: (String) -> Unit,
    onLoadBiomeGearKit: (BiomeGearKit) -> Unit,
    onResetGearChecklist: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val voiceRecorder = remember(context) { VoiceMemoRecorder(context) }
    var playingLogId by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(prefill != null) }

    // 0 = Field Logs, 1 = Tracks & GPX, 2 = Gear & Survival Checklist, 3 = Analytics & Life List
    var activeSubTab by rememberSaveable { mutableIntStateOf(0) }
    var gearFilter by rememberSaveable { mutableStateOf("All") }
    var showBiomeKits by rememberSaveable { mutableStateOf(false) }
    var showGearEditor by remember { mutableStateOf(false) }
    var editingGearItem by remember { mutableStateOf<ExpeditionGearItemEntity?>(null) }

    LaunchedEffect(prefill) {
        if (prefill != null) {
            activeSubTab = 0
            showCreateDialog = true
        }
    }

    DisposableEffect(voiceRecorder) {
        onDispose { voiceRecorder.release() }
    }

    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.getDefault()) }
    val packedGearCount = remember(gearItems) { gearItems.count { it.isPacked } }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 4-Way Sub-Tab Switcher: Field Logs | Tracks & GPX | Gear & Survival | Analytics
        item(key = "expedition_subtab_switcher") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = activeSubTab == 0,
                    onClick = { activeSubTab = 0 },
                    leadingIcon = { Icon(Icons.Default.TrackChanges, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Field Logs (${logs.size})", maxLines = 1) },
                    modifier = Modifier.testTag("expedition_tab_logs")
                )
                FilterChip(
                    selected = activeSubTab == 1,
                    onClick = { activeSubTab = 1 },
                    leadingIcon = { Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Tracks & GPX (${savedTracks.size})", maxLines = 1) },
                    modifier = Modifier.testTag("expedition_tab_tracks")
                )
                FilterChip(
                    selected = activeSubTab == 2,
                    onClick = { activeSubTab = 2 },
                    leadingIcon = { Icon(Icons.Default.Backpack, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Gear ($packedGearCount/${gearItems.size})", maxLines = 1) },
                    modifier = Modifier.testTag("expedition_tab_gear")
                )
                FilterChip(
                    selected = activeSubTab == 3,
                    onClick = { activeSubTab = 3 },
                    leadingIcon = { Icon(Icons.Default.Insights, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Analytics & Life List", maxLines = 1) },
                    modifier = Modifier.testTag("expedition_tab_analytics")
                )
            }
        }

        if (activeSubTab == 1) {
            expeditionTracksSection(
                savedTracks = savedTracks,
                expeditionLogs = logs,
                onSaveTrack = onSaveTrack,
                onDeleteTrack = onDeleteTrack,
                onShowMessage = onShowToast
            )
        } else if (activeSubTab == 2) {
            gearChecklistSection(
                allGear = gearItems,
                selectedFilter = gearFilter,
                showBiomeKits = showBiomeKits,
                onSelectFilter = { gearFilter = it },
                onToggleShowBiomeKits = { showBiomeKits = !showBiomeKits },
                onOpenAddDialog = {
                    editingGearItem = null
                    showGearEditor = true
                },
                onEditItem = { item ->
                    editingGearItem = item
                    showGearEditor = true
                },
                onTogglePacked = onToggleGearPacked,
                onUpdateQuantity = onUpdateGearQuantity,
                onDeleteItem = onDeleteGearItem,
                onLoadBiomeKit = onLoadBiomeGearKit,
                onResetAllPacked = onResetGearChecklist
            )
        } else if (activeSubTab == 3) {
            biodiversityAnalyticsSection(
                logs = logs,
                tracks = savedTracks,
                allSpecies = allSpecies
            )
        } else {
        // Header + Export & Sync Toolbar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Expedition Field Logs", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "${logs.size} recorded · $pendingSyncCount pending cloud sync",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("new_expedition_log_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.newExpeditionLog)
                    }
                }

                // Sync + CSV + PDF Action Strip
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    OutlinedButton(
                        onClick = onSyncNow,
                        enabled = !isSyncing,
                        modifier = Modifier.testTag("expedition_sync_button")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isSyncing) "Syncing..." else strings.syncNow)
                    }

                    OutlinedButton(
                        onClick = {
                            try {
                                val csv = ReportExporter.exportExpeditionsToCsv(context, logs, allSpecies)
                                onShowToast("Exported CSV: ${csv.name}")
                                ReportExporter.shareExportedFile(context, csv, "text/csv")
                            } catch (e: Exception) {
                                onShowToast("CSV export failed: ${e.localizedMessage}")
                            }
                        },
                        modifier = Modifier.testTag("export_csv_button")
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.exportCsv)
                    }

                    OutlinedButton(
                        onClick = {
                            try {
                                val pdf = ReportExporter.exportExpeditionsToPdf(context, researcherName, logs, allSpecies)
                                onShowToast("Exported PDF: ${pdf.name}")
                                ReportExporter.shareExportedFile(context, pdf, "application/pdf")
                            } catch (e: Exception) {
                                onShowToast("PDF export failed: ${e.localizedMessage}")
                            }
                        },
                        modifier = Modifier.testTag("export_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.exportPdf)
                    }
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp)
                    ) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text("No expedition logs yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Capture geo-tagged wildlife sightings with photos and voice memos. Records save offline immediately and sync automatically when online.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(onClick = { showCreateDialog = true }) {
                            Text("Create First Field Log")
                        }
                    }
                }
            }
        } else {
            items(logs, key = { it.id }) { log ->
                ExpeditionLogCard(
                    log = log,
                    formattedDate = dateFormatter.format(Date(log.capturedAtMillis)),
                    isPlayingAudio = playingLogId == log.id,
                    strings = strings,
                    onTogglePlayAudio = {
                        if (playingLogId == log.id) {
                            voiceRecorder.stopPlayback()
                            playingLogId = null
                        } else {
                            val path = log.localAudioPath
                            if (path.isNullOrBlank()) {
                                onShowToast("Voice memo audio file is stored on the original recording device.")
                            } else {
                                val res = voiceRecorder.playFile(path) {
                                    playingLogId = null
                                }
                                if (res.isSuccess) {
                                    playingLogId = log.id
                                } else {
                                    onShowToast(res.exceptionOrNull()?.localizedMessage ?: "Unable to play voice memo.")
                                }
                            }
                        }
                    },
                    onDelete = { onDeleteLog(log.id) }
                )
            }
        }
        }
    }

    if (showCreateDialog) {
        NewExpeditionLogDialog(
            initial = prefill ?: ExpeditionPrefill(),
            voiceRecorder = voiceRecorder,
            strings = strings,
            onDismiss = {
                voiceRecorder.stopRecording()
                showCreateDialog = false
                onClearPrefill()
            },
            onSave = { sp, sci, cat, status, notes, lat, lng, loc, photoPath, audioPath, durSec ->
                onAddLog(sp, sci, cat, status, notes, lat, lng, loc, photoPath, audioPath, durSec)
                showCreateDialog = false
                onClearPrefill()
            },
            onMessage = onShowToast
        )
    }

    if (showGearEditor) {
        GearItemEditorDialog(
            editingItem = editingGearItem,
            onDismiss = {
                showGearEditor = false
                editingGearItem = null
            },
            onSave = { id, name, category, qty, weightGrams, essential, notes, biomeTag, packed ->
                onSaveGearItem(id, name, category, qty, weightGrams, essential, notes, biomeTag, packed)
                showGearEditor = false
                editingGearItem = null
            }
        )
    }
}

@Composable
private fun ExpeditionLogCard(
    log: LocalExpeditionLogEntity,
    formattedDate: String,
    isPlayingAudio: Boolean,
    strings: AppStrings,
    onTogglePlayAudio: () -> Unit,
    onDelete: () -> Unit
) {
    val photoBitmap = remember(log.localPhotoPath) {
        log.localPhotoPath?.let { path ->
            val file = File(path)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expedition_card_${log.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(log.speciesName, style = MaterialTheme.typography.titleLarge)
                    if (log.scientificName.isNotBlank()) {
                        Text(
                            log.scientificName,
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ConservationBadge(statusCode = log.conservationStatus)
                    Surface(
                        color = if (log.syncStatus == "SYNCED") {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (log.syncStatus == "SYNCED") Icons.Default.CloudDone else Icons.Default.CloudUpload,
                                contentDescription = log.syncStatus,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(log.syncStatus, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (photoBitmap != null) {
                Image(
                    bitmap = photoBitmap.asImageBitmap(),
                    contentDescription = "Geo-tagged photo of ${log.speciesName}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${log.locationName} · ${String.format(Locale.US, "%.4f, %.4f", log.latitude, log.longitude)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (log.notes.isNotBlank()) {
                Text(log.notes, style = MaterialTheme.typography.bodyMedium)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (log.hasVoiceMemo) {
                        OutlinedButton(
                            onClick = onTogglePlayAudio,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlayingAudio) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = strings.playMemo,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (isPlayingAudio) "Stop" else "${strings.playMemo} (${log.voiceDurationSec}s)")
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete log",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun NewExpeditionLogDialog(
    initial: ExpeditionPrefill,
    voiceRecorder: VoiceMemoRecorder,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (
        speciesName: String,
        scientificName: String,
        category: String,
        conservationStatus: String,
        notes: String,
        latitude: Double,
        longitude: Double,
        locationName: String,
        localPhotoPath: String?,
        localAudioPath: String?,
        voiceDurationSec: Long
    ) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var speciesName by remember { mutableStateOf(initial.speciesName) }
    var scientificName by remember { mutableStateOf(initial.scientificName) }
    var category by remember { mutableStateOf(initial.category) }
    var status by remember { mutableStateOf(initial.conservationStatus) }
    var locationName by remember { mutableStateOf(initial.locationName) }
    var notes by remember { mutableStateOf("") }
    var lat by remember { mutableDoubleStateOf(initial.latitude) }
    var lng by remember { mutableDoubleStateOf(initial.longitude) }
    var photoPath by remember { mutableStateOf(initial.localPhotoPath) }
    var audioPath by remember { mutableStateOf(initial.localAudioPath) }
    var voiceDurationSec by remember { mutableLongStateOf(initial.voiceDurationSec) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingElapsed by remember { mutableLongStateOf(0L) }
    var pendingCamFile by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(isRecording) {
        recordingElapsed = 0L
        while (isRecording) {
            delay(1000L)
            recordingElapsed++
        }
    }

    val fusedClient = remember(context) { LocationServices.getFusedLocationProviderClient(context) }

    fun fetchLocation() {
        fusedClient.lastLocation
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    lat = loc.latitude
                    lng = loc.longitude
                    if (locationName.isBlank()) {
                        locationName = "GPS ${String.format(Locale.US, "%.3f, %.3f", loc.latitude, loc.longitude)}"
                    }
                    onMessage("GPS coordinates locked!")
                } else {
                    onMessage("GPS fix unavailable indoors — enter coordinates or sanctuary name.")
                }
            }
            .addOnFailureListener {
                onMessage("Could not acquire GPS fix.")
            }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) fetchLocation() else onMessage("Location permission denied — you can enter habitat name manually.")
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val res = voiceRecorder.startRecording()
            if (res.isSuccess) isRecording = true else onMessage("Microphone unavailable.")
        } else {
            onMessage("Microphone permission is required to record voice memos.")
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val file = pendingCamFile
        if (ok && file != null && file.exists()) {
            photoPath = file.absolutePath
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val dir = File(context.filesDir, "expedition_media").apply { mkdirs() }
            val file = File(dir, "exp_${System.currentTimeMillis()}.jpg")
            pendingCamFile = file
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            takePictureLauncher.launch(uri)
        } else {
            onMessage("Camera permission denied.")
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                val dir = File(context.filesDir, "expedition_media").apply { mkdirs() }
                val out = File(dir, "exp_pick_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    out.outputStream().use { output -> input.copyTo(output) }
                }
                if (out.exists() && out.length() > 0L) photoPath = out.absolutePath
            } catch (_: Exception) {
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Geo-Tagged Expedition Log") },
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
                    label = { Text("Species Common Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("log_species_input")
                )
                OutlinedTextField(
                    value = scientificName,
                    onValueChange = { scientificName = it },
                    label = { Text("Scientific Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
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

                // GPS Capture
                OutlinedTextField(
                    value = locationName,
                    onValueChange = { locationName = it },
                    label = { Text("Park / Habitat Location") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "GPS: ${String.format(Locale.US, "%.4f, %.4f", lat, lng)}",
                        style = MaterialTheme.typography.labelMedium
                    )
                    OutlinedButton(
                        onClick = {
                            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (fine || coarse) {
                                fetchLocation()
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    )
                                )
                            }
                        },
                        modifier = Modifier.testTag("capture_gps_button")
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.captureGps)
                    }
                }

                // Photo Attachments
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (hasCam) {
                                val dir = File(context.filesDir, "expedition_media").apply { mkdirs() }
                                val file = File(dir, "exp_${System.currentTimeMillis()}.jpg")
                                pendingCamFile = file
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                takePictureLauncher.launch(uri)
                            } else {
                                cameraPermLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Camera")
                    }
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gallery")
                    }
                }
                if (!photoPath.isNullOrBlank()) {
                    Text(
                        text = "Photo attached: ${File(photoPath!!).name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Voice Memo Recorder
                Button(
                    onClick = {
                        if (isRecording) {
                            val (file, dur) = voiceRecorder.stopRecording()
                            isRecording = false
                            if (file != null) {
                                audioPath = file.absolutePath
                                voiceDurationSec = dur
                            }
                        } else {
                            val hasAudio = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (hasAudio) {
                                val res = voiceRecorder.startRecording()
                                if (res.isSuccess) isRecording = true else onMessage("Unable to access microphone.")
                            } else {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("record_voice_memo_button")
                ) {
                    Icon(if (isRecording) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isRecording) "${strings.stopRecording} (${recordingElapsed}s)"
                        else if (audioPath != null) "Re-record Voice Memo (${voiceDurationSec}s attached)"
                        else strings.recordVoiceMemo
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Field Research Notes") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isRecording) {
                        val (file, dur) = voiceRecorder.stopRecording()
                        isRecording = false
                        if (file != null) {
                            audioPath = file.absolutePath
                            voiceDurationSec = dur
                        }
                    }
                    onSave(
                        speciesName,
                        scientificName,
                        category,
                        status,
                        notes,
                        lat,
                        lng,
                        locationName,
                        photoPath,
                        audioPath,
                        voiceDurationSec
                    )
                },
                enabled = speciesName.isNotBlank(),
                modifier = Modifier.testTag("save_expedition_log_button")
            ) {
                Text("Save Log")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
