package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.model.AiIdentificationResult
import com.example.data.model.UiState
import com.example.ui.components.ConservationBadge
import com.example.util.AppStrings
import com.example.util.Localization
import com.example.util.VoiceMemoRecorder
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

@Composable
fun IdentifyScreen(
    aiState: UiState<AiIdentificationResult>,
    isOnline: Boolean,
    strings: AppStrings,
    onIdentifyBitmap: (Bitmap) -> Unit,
    onIdentifyTrackOrSign: (Bitmap, String, Float) -> Unit,
    onIdentifyAudioCall: (File) -> Unit,
    onSaveToOfflineGuide: (AiIdentificationResult) -> Unit,
    onLogResultToExpedition: (AiIdentificationResult, String?, String?, Long) -> Unit
) {
    val context = LocalContext.current
    // 0 = Species Photo, 1 = Tracks & Signs (with Ruler), 2 = Acoustic Call ID
    var activeMode by rememberSaveable { mutableIntStateOf(0) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var capturedPhotoPath by remember { mutableStateOf<String?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    // Tracks & Signs mode state
    var selectedSignType by rememberSaveable { mutableStateOf("Footprint / Track") }
    var measuredScaleCm by rememberSaveable { mutableFloatStateOf(7.5f) }

    // Acoustic Call mode state
    val audioRecorder = remember(context) { VoiceMemoRecorder(context) }
    var isRecordingAudio by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var recordedCallFile by remember { mutableStateOf<File?>(null) }
    var recordedDurationSec by remember { mutableIntStateOf(0) }
    var isPlayingCall by remember { mutableStateOf(false) }
    val waveformBars = remember { mutableStateListOf<Float>() }

    DisposableEffect(audioRecorder) {
        onDispose { audioRecorder.release() }
    }

    LaunchedEffect(isRecordingAudio) {
        if (isRecordingAudio) {
            waveformBars.clear()
            recordingSeconds = 0
            var tick = 0
            while (isRecordingAudio) {
                delay(120L)
                tick++
                if (tick % 8 == 0) recordingSeconds++
                val amp = audioRecorder.getMaxAmplitudeNormalized()
                waveformBars.add(amp)
                if (waveformBars.size > 44) waveformBars.removeAt(0)
            }
        }
    }

    fun runImageAnalysis(bmp: Bitmap) {
        if (activeMode == 1) {
            onIdentifyTrackOrSign(bmp, selectedSignType, measuredScaleCm)
        } else {
            onIdentifyBitmap(bmp)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null && file.exists()) {
            val bmp = BitmapFactory.decodeFile(file.absolutePath)
            if (bmp != null) {
                previewBitmap = bmp
                capturedPhotoPath = file.absolutePath
                runImageAnalysis(bmp)
            }
        }
    }

    fun launchCameraCapture() {
        val dir = File(context.filesDir, "expedition_media").apply { mkdirs() }
        val photoFile = File(dir, "id_${System.currentTimeMillis()}.jpg")
        pendingCameraFile = photoFile
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionMessage = null
            launchCameraCapture()
        } else {
            permissionMessage = "Camera permission is needed to capture wildlife photos directly. You can still pick a photo from your gallery."
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionMessage = null
            val res = audioRecorder.startRecording()
            if (res.isSuccess) {
                isRecordingAudio = true
            } else {
                permissionMessage = res.exceptionOrNull()?.localizedMessage ?: "Unable to start microphone recording."
            }
        } else {
            permissionMessage = "Microphone permission is required to record bird songs and wildlife calls."
        }
    }

    // Zero-permission Android Photo Picker (Google Play policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedFile = copyUriToLocalFile(context, uri)
            val bmp = savedFile?.let { BitmapFactory.decodeFile(it.absolutePath) }
                ?: decodeBitmapFromUri(context, uri)
            if (bmp != null) {
                previewBitmap = bmp
                capturedPhotoPath = savedFile?.absolutePath
                runImageAnalysis(bmp)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "AI Wildlife Field Identifier",
                    style = MaterialTheme.typography.headlineSmall
                )
            }
            Text(
                text = "Identify animals & birds from photos, analyze tracks/scat/feathers with a scale ruler, or record live bird songs and calls.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 3-Mode Switcher: Photo | Tracks & Signs | Acoustic Call
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = activeMode == 0,
                onClick = { activeMode = 0 },
                leadingIcon = { Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Species Photo") },
                modifier = Modifier.testTag("id_mode_photo")
            )
            FilterChip(
                selected = activeMode == 1,
                onClick = { activeMode = 1 },
                leadingIcon = { Icon(Icons.Default.Pets, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Tracks & Signs") },
                modifier = Modifier.testTag("id_mode_tracks")
            )
            FilterChip(
                selected = activeMode == 2,
                onClick = { activeMode = 2 },
                leadingIcon = { Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Acoustic Call") },
                modifier = Modifier.testTag("id_mode_audio")
            )
        }

        if (permissionMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = permissionMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (activeMode == 2) {
            // --- ACOUSTIC BIRD & WILDLIFE CALL IDENTIFIER ---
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
                            Text("Bioacoustic Call Recorder", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (isRecordingAudio) {
                                    "Recording ambient wildlife audio... ${recordingSeconds}s"
                                } else if (recordedCallFile != null) {
                                    "Clip ready (${recordedDurationSec}s) · Saved offline"
                                } else {
                                    "Record 5–15s of bird song, frog chorus, or mammal call"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isRecordingAudio) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Live Waveform Spectrogram Canvas
                    val primaryCol = MaterialTheme.colorScheme.primary
                    val secondaryCol = MaterialTheme.colorScheme.secondary
                    val bgCol = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawRect(color = bgCol)
                            val midY = size.height / 2f
                            drawLine(
                                color = primaryCol.copy(alpha = 0.2f),
                                start = Offset(0f, midY),
                                end = Offset(size.width, midY),
                                strokeWidth = 1.5f
                            )
                            val bars = if (waveformBars.isEmpty()) List(32) { 0.12f } else waveformBars
                            val barCount = bars.size.coerceAtLeast(1)
                            val slotW = size.width / barCount.toFloat()
                            val barW = (slotW * 0.62f).coerceAtLeast(3f)
                            bars.forEachIndexed { idx, amp ->
                                val barH = (size.height * 0.84f * amp).coerceAtLeast(8f)
                                val x = idx * slotW + (slotW - barW) / 2f
                                val y = midY - barH / 2f
                                drawRoundRect(
                                    color = if (amp > 0.55f) secondaryCol else primaryCol,
                                    topLeft = Offset(x, y),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                if (isRecordingAudio) {
                                    isRecordingAudio = false
                                    val (file, dur) = audioRecorder.stopRecording()
                                    if (file != null) {
                                        recordedCallFile = file
                                        recordedDurationSec = dur.toInt()
                                        if (isOnline) {
                                            onIdentifyAudioCall(file)
                                        }
                                    }
                                } else {
                                    val hasMic = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasMic) {
                                        val res = audioRecorder.startRecording()
                                        if (res.isSuccess) {
                                            isRecordingAudio = true
                                        } else {
                                            permissionMessage = res.exceptionOrNull()?.localizedMessage
                                        }
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            colors = if (isRecordingAudio) {
                                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            } else {
                                ButtonDefaults.buttonColors()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("record_wildlife_call_button")
                        ) {
                            Icon(if (isRecordingAudio) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (isRecordingAudio) "Stop & Identify" else "Record Call")
                        }

                        if (recordedCallFile != null && !isRecordingAudio) {
                            OutlinedButton(
                                onClick = {
                                    if (isPlayingCall) {
                                        audioRecorder.stopPlayback()
                                        isPlayingCall = false
                                    } else {
                                        val res = audioRecorder.playFile(recordedCallFile!!.absolutePath) {
                                            isPlayingCall = false
                                        }
                                        if (res.isSuccess) isPlayingCall = true
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("play_recorded_call_button")
                            ) {
                                Icon(if (isPlayingCall) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPlayingCall) "Stop" else "Play")
                            }
                        }
                    }

                    if (recordedCallFile != null && !isRecordingAudio) {
                        OutlinedButton(
                            onClick = { onIdentifyAudioCall(recordedCallFile!!) },
                            enabled = isOnline && aiState !is UiState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("analyze_audio_call_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Analyze Recording with Gemini Bioacoustics")
                        }
                    }
                }
            }
        } else {
            // --- PHOTO MODE (0) & TRACKS/SIGNS MODE (1) ---
            if (activeMode == 1) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Straighten, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Track, Scat & Feather Scale Calibrator", style = MaterialTheme.typography.titleSmall)
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            listOf("Footprint / Track", "Scat / Droppings", "Feather", "Nest / Burrow").forEach { sign ->
                                FilterChip(
                                    selected = selectedSignType == sign,
                                    onClick = { selectedSignType = sign },
                                    label = { Text(sign) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Estimated Length / Width", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = String.format(Locale.US, "%.1f cm", measuredScaleCm),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = measuredScaleCm,
                            onValueChange = { measuredScaleCm = it },
                            valueRange = 1f..30f,
                            modifier = Modifier.testTag("track_scale_slider")
                        )
                    }
                }
            }

            // Capture & Photo Picker Buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        val hasCam = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasCam) {
                            launchCameraCapture()
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("capture_species_photo_button")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.capturePhoto)
                }

                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("pick_species_photo_button")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.uploadPhoto)
                }
            }

            // Selected Photo Preview (with Field Scale Ruler Overlay in Tracks & Signs mode)
            val currentBmp = previewBitmap
            if (currentBmp != null) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            bitmap = currentBmp.asImageBitmap(),
                            contentDescription = "Selected wildlife specimen photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (activeMode == 1) {
                            // Translucent cm caliper scale ruler along bottom edge
                            Canvas(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                drawRect(color = Color(0xFF0E1B14).copy(alpha = 0.78f))
                                val ticks = 20
                                val step = size.width / ticks.toFloat()
                                for (i in 0..ticks) {
                                    val x = i * step
                                    val tickH = if (i % 5 == 0) 24f else 12f
                                    drawLine(
                                        color = Color(0xFFEBC16B),
                                        start = Offset(x, size.height),
                                        end = Offset(x, size.height - tickH),
                                        strokeWidth = if (i % 5 == 0) 3f else 1.5f
                                    )
                                }
                            }
                            Surface(
                                color = Color(0xFF0E1B14).copy(alpha = 0.85f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "$selectedSignType · ${String.format(Locale.US, "%.1f cm", measuredScaleCm)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFEBC16B),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                if (activeMode == 1) {
                    OutlinedButton(
                        onClick = { onIdentifyTrackOrSign(currentBmp, selectedSignType, measuredScaleCm) },
                        enabled = isOnline && aiState !is UiState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reanalyze_track_button")
                    ) {
                        Text("Analyze $selectedSignType at ${String.format(Locale.US, "%.1f", measuredScaleCm)} cm")
                    }
                }
            } else {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(165.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(20.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (activeMode == 1) Icons.Default.Pets else Icons.Default.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(40.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = when {
                                    !isOnline -> "Offline Mode — reconnect to run Gemini AI"
                                    activeMode == 1 -> "Ready for footprint, scat, feather, or nest analysis"
                                    else -> "Ready for wildlife photo identification"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (activeMode == 1) {
                                    "Adjust the scale slider above to match the measured sign size."
                                } else {
                                    "Supports mammals, birds, reptiles, amphibians, and marine fauna."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // AI Result State (Shared across Photo, Tracks/Signs, and Acoustic Call modes)
        when (aiState) {
            UiState.Idle -> Unit
            UiState.Loading -> {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = when (activeMode) {
                                1 -> "Analyzing wildlife track / field sign..."
                                2 -> "Analyzing bird song / acoustic call..."
                                else -> strings.identifyingSpecies
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
            is UiState.Error -> {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Identification Error",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = aiState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        val retryBmp = previewBitmap
                        if (activeMode != 2 && retryBmp != null) {
                            OutlinedButton(onClick = { runImageAnalysis(retryBmp) }) {
                                Text("Retry Analysis")
                            }
                        } else if (activeMode == 2 && recordedCallFile != null) {
                            OutlinedButton(onClick = { onIdentifyAudioCall(recordedCallFile!!) }) {
                                Text("Retry Audio Analysis")
                            }
                        }
                    }
                }
            }
            is UiState.Success -> {
                val res = aiState.data
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(res.commonName, style = MaterialTheme.typography.headlineMedium)
                                if (res.scientificName.isNotBlank()) {
                                    Text(
                                        res.scientificName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontStyle = FontStyle.Italic),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            ConservationBadge(statusCode = res.conservationStatus)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${res.category} · ${Localization.conservationLabel(res.conservationStatus)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = "${res.confidencePercent}% confidence",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (res.confidencePercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }

                        HorizontalDivider()

                        if (res.localNames.isNotEmpty()) {
                            AiDetailRow(strings.localNamesLabel, res.localNames.joinToString(" · "))
                        }
                        AiDetailRow(strings.habitatLabel, res.habitat)
                        AiDetailRow(strings.dietLabel, res.diet)
                        AiDetailRow(strings.lifespanLabel, res.lifespan)
                        AiDetailRow(strings.fieldTipsLabel, res.identificationTips)
                        if (res.fieldFact.isNotBlank()) {
                            AiDetailRow("Field Research Fact", res.fieldFact)
                        }
                        if (res.sightseeingAreas.isNotEmpty()) {
                            AiDetailRow(strings.sightseeingLabel, res.sightseeingAreas.joinToString(", "))
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    onLogResultToExpedition(
                                        res,
                                        if (activeMode != 2) capturedPhotoPath else null,
                                        if (activeMode == 2) recordedCallFile?.absolutePath else null,
                                        if (activeMode == 2) recordedDurationSec.toLong() else 0L
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_log_expedition_button")
                            ) {
                                Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Log Sighting")
                            }
                            OutlinedButton(
                                onClick = { onSaveToOfflineGuide(res) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_save_guide_button")
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Guide")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiDetailRow(label: String, value: String) {
    if (value.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    } catch (_: Exception) {
        null
    }
}

private fun copyUriToLocalFile(context: Context, uri: Uri): File? {
    return try {
        val dir = File(context.filesDir, "expedition_media").apply { mkdirs() }
        val outFile = File(dir, "picked_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            outFile.outputStream().use { output -> input.copyTo(output) }
        }
        if (outFile.exists() && outFile.length() > 0L) outFile else null
    } catch (_: Exception) {
        null
    }
}
