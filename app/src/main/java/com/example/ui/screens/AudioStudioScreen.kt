package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.StudioAudioManager
import com.example.data.SUPPORTED_LANGUAGES
import com.example.data.TimelineClip
import com.example.data.TrackType
import com.example.ui.StudioViewModel
import com.example.ui.components.SectionHeader
import com.example.ui.components.SelectableChipRow
import com.example.ui.components.StudioCard
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioViolet
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioStudioScreen(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val allClips by viewModel.projectClips.collectAsStateWithLifecycle()
    val audioClips = remember(allClips) {
        allClips.filter { it.trackType in listOf(TrackType.DIALOGUE.name, TrackType.MUSIC.name, TrackType.SFX.name) }
    }

    val audioManager = remember(context) { StudioAudioManager(context) }
    DisposableEffect(Unit) {
        audioManager.initTts()
        onDispose { audioManager.release() }
    }

    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    val waveLevels = remember { mutableStateListOf<Float>().apply { repeat(20) { add(0.08f) } } }
    var ttsText by remember { mutableStateOf("") }
    var ttsLang by remember { mutableStateOf("English") }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var newLabel by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf("MUSIC") }
    var playingClipId by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            audioManager.startRecording()
                .onSuccess { isRecording = true; recordSeconds = 0; statusMsg = "Recording live voice..." }
                .onFailure { statusMsg = "Recording failed: ${it.localizedMessage}" }
        } else {
            statusMsg = "Microphone permission is required for voice recording."
        }
    }

    LaunchedEffect(isRecording) {
        var ticks = 0
        while (isRecording) {
            delay(100L)
            ticks++
            if (ticks % 10 == 0) recordSeconds++
            waveLevels.removeAt(0)
            waveLevels.add(audioManager.getMaxAmplitudeNormalized().coerceAtLeast(0.06f))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Audio Studio",
                subtitle = "Voice recording, EN/BN/HI TTS & timeline mixer",
                icon = Icons.Rounded.GraphicEq
            )
        }

        // Live Voice Recorder
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Voice Recorder", style = MaterialTheme.typography.titleMedium)
                        Text(if (isRecording) "REC ${recordSeconds}s" else "Ready", style = MaterialTheme.typography.labelMedium, color = if (isRecording) StudioError else StudioSuccess)
                    }
                    // Real microphone amplitude waveform
                    Row(
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        waveLevels.forEach { lvl ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height((lvl * 44f).coerceAtLeast(4f).dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isRecording) StudioError else StudioCyan.copy(alpha = 0.5f))
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (isRecording) {
                                val file = audioManager.stopRecording()
                                isRecording = false
                                if (file != null) {
                                    viewModel.ensureProjectAndRun { proj ->
                                        viewModel.saveClip(
                                            TimelineClip(
                                                projectId = proj.id,
                                                trackType = TrackType.DIALOGUE.name,
                                                label = "Voice Take ${audioClips.size + 1}",
                                                startSec = 0.0,
                                                durationSec = recordSeconds.coerceAtLeast(1).toDouble(),
                                                localAudioPath = file.absolutePath,
                                                voiceLanguage = ttsLang,
                                                colorHex = TrackType.DIALOGUE.hex
                                            )
                                        )
                                    }
                                    statusMsg = "Saved voice recording & synced to Timeline."
                                }
                            } else {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    audioManager.startRecording()
                                        .onSuccess { isRecording = true; recordSeconds = 0; statusMsg = "Recording..." }
                                        .onFailure { statusMsg = it.localizedMessage }
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (isRecording) StudioError else StudioViolet),
                        modifier = Modifier.fillMaxWidth().testTag("audio_record_button")
                    ) {
                        Icon(if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isRecording) "Stop & Save to Timeline" else "Record Dialogue")
                    }
                    if (!statusMsg.isNullOrBlank()) {
                        Text(statusMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StudioCyan)
                    }
                }
            }
        }

        // Multilingual TTS Voice Generator
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("On-Device Speech (TTS)", style = MaterialTheme.typography.titleMedium)
                    SelectableChipRow("Language", SUPPORTED_LANGUAGES, ttsLang) { ttsLang = it }
                    OutlinedTextField(
                        value = ttsText,
                        onValueChange = { ttsText = it },
                        label = { Text("Dialogue line to speak") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                audioManager.speak(ttsText, ttsLang)
                                    .onSuccess { statusMsg = it }
                                    .onFailure { statusMsg = it.localizedMessage }
                            }
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Speak Preview")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.ensureProjectAndRun { proj ->
                                    viewModel.saveClip(
                                        TimelineClip(
                                            projectId = proj.id,
                                            trackType = TrackType.DIALOGUE.name,
                                            label = ttsText.take(24).ifBlank { "Dialogue Cue" },
                                            startSec = 0.0,
                                            durationSec = (ttsText.length / 12.0).coerceIn(2.0, 20.0),
                                            transcript = ttsText,
                                            voiceLanguage = ttsLang,
                                            colorHex = TrackType.DIALOGUE.hex
                                        )
                                    )
                                    statusMsg = "Added TTS cue to Timeline."
                                }
                            }
                        ) {
                            Text("Add Cue")
                        }
                    }
                }
            }
        }

        // Music / SFX Cue Creator
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = StudioSuccess, modifier = Modifier.size(18.dp))
                        Text("Add Music / SFX Track", style = MaterialTheme.typography.titleMedium)
                    }
                    SelectableChipRow("Track Type", listOf("MUSIC", "SFX", "DIALOGUE"), newCategory) { newCategory = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newLabel,
                            onValueChange = { newLabel = it },
                            placeholder = { Text("e.g., Soft flute intro or Footsteps") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            val type = TrackType.fromRaw(newCategory)
                            viewModel.ensureProjectAndRun { proj ->
                                viewModel.saveClip(
                                    TimelineClip(
                                        projectId = proj.id,
                                        trackType = type.name,
                                        label = newLabel.ifBlank { "${type.label} Cue" },
                                        startSec = 0.0,
                                        durationSec = 4.0,
                                        colorHex = type.hex
                                    )
                                )
                                newLabel = ""
                            }
                        }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add cue", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Active Mixer Clips
        item {
            Text("Audio Mixer Tracks (${audioClips.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(audioClips, key = { it.id }) { clip ->
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(clip.label, style = MaterialTheme.typography.titleSmall)
                            Text("${clip.trackType} • ${"%.1f".format(clip.startSec)}s → ${"%.1f".format(clip.startSec + clip.durationSec)}s", style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                        }
                        Row {
                            if (!clip.localAudioPath.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        if (playingClipId == clip.id) {
                                            audioManager.stopPlayback()
                                            playingClipId = null
                                        } else {
                                            audioManager.playAudio(clip.localAudioPath, clip.volume.toFloat()) {
                                                playingClipId = null
                                            }.onSuccess { playingClipId = clip.id }
                                                .onFailure { statusMsg = it.localizedMessage }
                                        }
                                    }
                                ) {
                                    Icon(if (playingClipId == clip.id) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = "Play clip", tint = StudioSuccess)
                                }
                            }
                            IconButton(onClick = { viewModel.saveClip(clip.copy(muted = !clip.muted)) }) {
                                Icon(if (clip.muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, contentDescription = "Mute")
                            }
                            IconButton(onClick = { viewModel.deleteClip(clip.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = StudioError)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Vol ${(clip.volume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = clip.volume.toFloat().coerceIn(0f, 1.5f),
                            onValueChange = { viewModel.saveClip(clip.copy(volume = it.toDouble())) },
                            valueRange = 0f..1.5f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
