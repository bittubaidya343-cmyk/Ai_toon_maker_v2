package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.StudioAudioManager
import com.example.data.RigDefaults
import com.example.data.SUPPORTED_LANGUAGES
import com.example.data.StudioScene
import com.example.data.TimelineClip
import com.example.data.TrackType
import com.example.data.VISEME_CODES
import com.example.data.VisemeEvent
import com.example.ui.StudioViewModel
import com.example.ui.components.AiTaskBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SelectableChipRow
import com.example.ui.components.StudioCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioMagenta
import com.example.ui.theme.StudioViolet
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LipSyncStudioScreen(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val scenes by viewModel.projectScenes.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()

    val audioManager = remember(context) { StudioAudioManager(context) }
    DisposableEffect(Unit) {
        audioManager.initTts()
        onDispose { audioManager.release() }
    }

    val activeScene = scenes.firstOrNull()
    var dialogue by remember(activeScene?.id) { mutableStateOf(activeScene?.dialogue.orEmpty()) }
    var language by remember { mutableStateOf(activeProject?.language ?: "English") }
    var durationSec by remember { mutableFloatStateOf((activeScene?.durationSec ?: 4.0).toFloat()) }
    var isPlaying by remember { mutableStateOf(false) }
    var playTimeSec by remember { mutableDoubleStateOf(0.0) }
    var selectedCueIndex by remember { mutableIntStateOf(0) }
    var ttsNote by remember { mutableStateOf<String?>(null) }
    var isRecording by remember { mutableStateOf(false) }

    val visemes = remember(activeScene?.id) {
        mutableStateListOf<VisemeEvent>().apply {
            activeScene?.let { addAll(RigDefaults.visemesFromJson(it.visemesJson)) }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            audioManager.startRecording()
                .onSuccess { isRecording = true; ttsNote = "Recording dialogue audio..." }
                .onFailure { ttsNote = "Mic error: ${it.localizedMessage}" }
        } else {
            ttsNote = "Microphone permission denied. Use TTS preview or text analysis."
        }
    }

    LaunchedEffect(isPlaying, durationSec) {
        while (isPlaying) {
            delay(40L)
            playTimeSec += 0.04
            if (playTimeSec >= durationSec) {
                playTimeSec = 0.0
                isPlaying = false
            }
        }
    }

    val activeCue = visemes.lastOrNull { it.timeSec <= playTimeSec } ?: visemes.firstOrNull()
    val activeVisemeCode = activeCue?.viseme ?: "REST"
    val activeExpr = activeCue?.expression ?: "Neutral"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Auto Lip Sync Studio",
                subtitle = "Phoneme-to-viseme • EN / বাংলা / हिन्दी",
                icon = Icons.Rounded.RecordVoiceOver,
                action = {
                    Button(
                        onClick = {
                            viewModel.ensureProjectAndRun { proj ->
                                val json = RigDefaults.visemesToJson(visemes.toList())
                                val target = activeScene ?: StudioScene(projectId = proj.id, orderIndex = 0, title = "Lip Sync Scene", prompt = "Close-up character dialogue")
                                viewModel.saveScene(target.copy(dialogue = dialogue, visemesJson = json, durationSec = durationSec.toDouble()))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                        modifier = Modifier.testTag("save_lipsync_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                }
            )
        }

        item {
            AiTaskBanner(
                aiState = aiState,
                onCancel = viewModel::cancelAiJob,
                onDismiss = viewModel::clearAiState,
                onRetry = {
                    viewModel.analyzeLipSync(dialogue, language, durationSec.toDouble()) { mapped ->
                        visemes.clear(); visemes.addAll(mapped)
                    }
                }
            )
        }

        // Animated Face Preview
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(ObsidianVoid)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val headR = minOf(size.width, size.height) * 0.34f
                    // Face silhouette
                    drawCircle(color = Color(0xFF231942), radius = headR, center = Offset(cx, cy))
                    drawCircle(color = StudioViolet, radius = headR, center = Offset(cx, cy), style = Stroke(4f))

                    // Eyes
                    val eyeOffset = headR * 0.35f
                    val eyeY = cy - headR * 0.16f
                    val eyeH = if (activeExpr.contains("Surpris", true)) 18f else 13f
                    drawOval(StudioCyan, Offset(cx - eyeOffset - 10f, eyeY - eyeH / 2f), Size(20f, eyeH))
                    drawOval(StudioCyan, Offset(cx + eyeOffset - 10f, eyeY - eyeH / 2f), Size(20f, eyeH))

                    // Eyebrows
                    val browLift = if (activeExpr.contains("Surpris", true) || activeExpr.contains("Happy", true)) -10f else 0f
                    drawLine(Color.White, Offset(cx - eyeOffset - 16f, eyeY - 22f + browLift), Offset(cx - eyeOffset + 14f, eyeY - 20f + browLift), 4f)
                    drawLine(Color.White, Offset(cx + eyeOffset - 14f, eyeY - 20f + browLift), Offset(cx + eyeOffset + 16f, eyeY - 22f + browLift), 4f)

                    // Mouth Viseme Shapes
                    val mouthY = cy + headR * 0.32f
                    when (activeVisemeCode) {
                        "A" -> {
                            drawRoundRect(StudioMagenta, Offset(cx - 28f, mouthY - 12f), Size(56f, 28f), CornerRadius(20f, 20f))
                            drawRect(Color.White.copy(alpha = 0.8f), Offset(cx - 18f, mouthY - 9f), Size(36f, 6f))
                        }
                        "E" -> {
                            drawRoundRect(StudioMagenta, Offset(cx - 34f, mouthY - 8f), Size(68f, 16f), CornerRadius(14f, 14f))
                            drawRect(Color.White.copy(alpha = 0.85f), Offset(cx - 24f, mouthY - 5f), Size(48f, 5f))
                        }
                        "O" -> {
                            drawOval(StudioMagenta, Offset(cx - 18f, mouthY - 18f), Size(36f, 36f))
                            drawOval(ObsidianVoid, Offset(cx - 11f, mouthY - 11f), Size(22f, 22f))
                        }
                        "U", "WQ" -> {
                            drawOval(StudioMagenta, Offset(cx - 13f, mouthY - 11f), Size(26f, 22f))
                        }
                        "FV" -> {
                            drawRoundRect(Color.White, Offset(cx - 20f, mouthY - 6f), Size(40f, 7f), CornerRadius(6f, 6f))
                            drawLine(StudioMagenta, Offset(cx - 22f, mouthY + 4f), Offset(cx + 22f, mouthY + 4f), 6f)
                        }
                        "L", "TH" -> {
                            drawRoundRect(StudioMagenta, Offset(cx - 24f, mouthY - 7f), Size(48f, 15f), CornerRadius(10f, 10f))
                            drawOval(Color(0xFFFFB4C8), Offset(cx - 10f, mouthY - 2f), Size(20f, 8f))
                        }
                        "MBP" -> {
                            drawLine(StudioMagenta, Offset(cx - 24f, mouthY), Offset(cx + 24f, mouthY), 6f)
                        }
                        else -> { // REST
                            drawLine(StudioCyan.copy(alpha = 0.9f), Offset(cx - 22f, mouthY), Offset(cx + 22f, mouthY), 4f)
                        }
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                ) {
                    Text(
                        text = "Viseme: $activeVisemeCode • $activeExpr",
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Script + Voice Controls
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SelectableChipRow("Speech Language", SUPPORTED_LANGUAGES, language) { language = it }
                    OutlinedTextField(
                        value = dialogue,
                        onValueChange = { dialogue = it },
                        label = { Text("Dialogue script") },
                        placeholder = {
                            Text(
                                when (language) {
                                    "Bengali" -> "হ্যালো বন্ধুরা, আজ আমরা নতুন গল্প শুরু করব!"
                                    "Hindi" -> "नमस्ते दोस्तों, आज हम एक नई कहानी शुरू करेंगे!"
                                    else -> "Hello friends, welcome to our brand new animated adventure!"
                                }
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("lipsync_dialogue_input")
                    )
                    Text("Dialogue Duration: ${"%.1f".format(durationSec)}s", style = MaterialTheme.typography.labelMedium)
                    Slider(value = durationSec, onValueChange = { durationSec = it }, valueRange = 1.5f..15f)

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                viewModel.analyzeLipSync(dialogue, language, durationSec.toDouble()) { mapped ->
                                    visemes.clear(); visemes.addAll(mapped); selectedCueIndex = 0
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                            modifier = Modifier.testTag("lipsync_analyze_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Analyze → Visemes")
                        }
                        OutlinedButton(
                            onClick = {
                                audioManager.speak(dialogue, language)
                                    .onSuccess { ttsNote = it }
                                    .onFailure { ttsNote = it.localizedMessage }
                                playTimeSec = 0.0
                                isPlaying = true
                            }
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("TTS Preview")
                        }
                        OutlinedButton(
                            onClick = {
                                if (isRecording) {
                                    val savedFile = audioManager.stopRecording()
                                    isRecording = false
                                    if (savedFile != null) {
                                        viewModel.ensureProjectAndRun { proj ->
                                            viewModel.saveClip(
                                                TimelineClip(
                                                    projectId = proj.id,
                                                    trackType = TrackType.DIALOGUE.name,
                                                    label = "LipSync Voice",
                                                    startSec = 0.0,
                                                    durationSec = durationSec.toDouble(),
                                                    localAudioPath = savedFile.absolutePath,
                                                    transcript = dialogue,
                                                    voiceLanguage = language,
                                                    colorHex = TrackType.DIALOGUE.hex
                                                )
                                            )
                                        }
                                        ttsNote = "Saved recorded dialogue clip to Timeline & Audio Studio."
                                    }
                                } else {
                                    val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) {
                                        audioManager.startRecording()
                                            .onSuccess { isRecording = true; ttsNote = "Recording..." }
                                            .onFailure { ttsNote = it.localizedMessage }
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            }
                        ) {
                            Icon(if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic, contentDescription = null, tint = if (isRecording) StudioError else StudioCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isRecording) "Stop Rec" else "Record Mic")
                        }
                    }

                    if (!ttsNote.isNullOrBlank()) {
                        Text(ttsNote.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StudioCyan)
                    }
                }
            }
        }

        // Playback & Manual Viseme Correction
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = { isPlaying = !isPlaying }) {
                            Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isPlaying) "Pause" else "Play Sync")
                        }
                        Text("${"%.2f".format(playTimeSec)}s / ${"%.1f".format(durationSec)}s", style = MaterialTheme.typography.labelMedium, color = StudioCyan)
                    }
                    Slider(value = playTimeSec.toFloat().coerceIn(0f, durationSec), onValueChange = { isPlaying = false; playTimeSec = it.toDouble() }, valueRange = 0f..durationSec)

                    if (visemes.isEmpty()) {
                        Text("Tap Analyze → Visemes to generate phoneme cues, then override any cue manually below.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(visemes) { idx, cue ->
                                val isSel = idx == selectedCueIndex
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .border(if (isSel) 1.5.dp else 1.dp, if (isSel) StudioCyan else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedCueIndex = idx
                                            playTimeSec = cue.timeSec
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(cue.viseme, style = MaterialTheme.typography.labelLarge, color = StudioMagenta)
                                        Text("${"%.1f".format(cue.timeSec)}s", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        if (selectedCueIndex in visemes.indices) {
                            Text("Override Cue #${selectedCueIndex + 1} (${visemes[selectedCueIndex].phoneme}):", style = MaterialTheme.typography.labelMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                VISEME_CODES.forEach { code ->
                                    FilterChip(
                                        selected = visemes[selectedCueIndex].viseme == code,
                                        onClick = { visemes[selectedCueIndex] = visemes[selectedCueIndex].copy(viseme = code) },
                                        label = { Text(code, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
