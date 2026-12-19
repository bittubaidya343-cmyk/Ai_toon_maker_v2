package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ViewTimeline
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BLEND_MODES
import com.example.data.FILTER_PRESETS
import com.example.data.StudioScene
import com.example.data.StudioScreen
import com.example.data.TRANSITION_PRESETS
import com.example.data.TimelineClip
import com.example.data.TrackType
import com.example.ui.StudioViewModel
import com.example.ui.components.SectionHeader
import com.example.ui.components.SelectableChipRow
import com.example.ui.components.StudioCard
import com.example.ui.components.parseComposeColor
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioViolet
import kotlinx.coroutines.delay
import kotlin.math.round

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimelineScreen(viewModel: StudioViewModel) {
    val clips by viewModel.projectClips.collectAsStateWithLifecycle()
    val scenes by viewModel.projectScenes.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    var tabIndex by remember { mutableIntStateOf(0) }
    var playheadSec by remember { mutableFloatStateOf(0f) }
    var isPlaying by remember { mutableStateOf(false) }
    var zoomPxPerSec by remember { mutableFloatStateOf(46f) }
    var snapEnabled by remember { mutableStateOf(prefs.snapToGrid) }
    var selectedClipId by remember { mutableStateOf<String?>(null) }

    val totalDuration = maxOf(
        activeProject?.durationSec?.toFloat() ?: 30f,
        clips.maxOfOrNull { (it.startSec + it.durationSec).toFloat() } ?: 20f
    )
    val selectedClip = clips.firstOrNull { it.id == selectedClipId }

    LaunchedEffect(isPlaying, totalDuration) {
        while (isPlaying) {
            delay(50L)
            playheadSec += 0.05f
            if (playheadSec >= totalDuration) {
                playheadSec = 0f
                isPlaying = false
            }
        }
    }

    fun snapValue(raw: Double): Double = if (snapEnabled) round(raw * 2.0) / 2.0 else raw

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Timeline & Scenes",
                subtitle = "8-track editor, transitions, parallax & grading",
                icon = Icons.Rounded.ViewTimeline
            )
        }

        item {
            PrimaryTabRow(selectedTabIndex = tabIndex) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Timeline Tracks") })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Scene Manager (${scenes.size})") })
            }
        }

        if (tabIndex == 0) {
            // Transport Controls
            item {
                StudioCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Button(
                                    onClick = { isPlaying = !isPlaying },
                                    colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                                    modifier = Modifier.testTag("timeline_play_button")
                                ) {
                                    Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isPlaying) "Pause" else "Play")
                                }
                                FilterChip(selected = snapEnabled, onClick = { snapEnabled = !snapEnabled }, label = { Text("Snap") })
                            }
                            Text("${"%.2f".format(playheadSec)}s / ${"%.0f".format(totalDuration)}s", style = MaterialTheme.typography.labelMedium, color = StudioCyan)
                        }
                        Slider(value = playheadSec, onValueChange = { isPlaying = false; playheadSec = it }, valueRange = 0f..totalDuration)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Zoom", style = MaterialTheme.typography.labelMedium)
                            Slider(value = zoomPxPerSec, onValueChange = { zoomPxPerSec = it }, valueRange = 24f..90f, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // 8-Track Visual Timeline
            item {
                val hScroll = rememberScrollState()
                val timelineWidthDp = (totalDuration * zoomPxPerSec).dp.coerceAtLeast(360.dp)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianVoid,
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            // Track Headers Column
                            Column(modifier = Modifier.width(102.dp)) {
                                Box(modifier = Modifier.height(24.dp)) {
                                    Text("TRACKS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TrackType.entries.forEach { track ->
                                    Row(
                                        modifier = Modifier.height(44.dp).fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            track.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = parseComposeColor(track.hex),
                                            maxLines = 1,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                viewModel.ensureProjectAndRun { proj ->
                                                    viewModel.saveClip(
                                                        TimelineClip(
                                                            projectId = proj.id,
                                                            trackType = track.name,
                                                            label = "${track.label} Clip",
                                                            startSec = snapValue(playheadSec.toDouble()),
                                                            durationSec = 3.0,
                                                            colorHex = track.hex
                                                        )
                                                    )
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Add ${track.label} clip", tint = StudioCyan, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            // Scrollable Clips Lane
                            Box(modifier = Modifier.weight(1f).horizontalScroll(hScroll)) {
                                Column(modifier = Modifier.width(timelineWidthDp)) {
                                    // Ruler
                                    Box(modifier = Modifier.height(24.dp).fillMaxWidth()) {
                                        val step = 2
                                        var sec = 0
                                        while (sec <= totalDuration.toInt()) {
                                            Text(
                                                text = "${sec}s",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.offset(x = (sec * zoomPxPerSec).dp)
                                            )
                                            sec += step
                                        }
                                    }
                                    TrackType.entries.forEach { track ->
                                        val laneClips = clips.filter { it.trackType == track.name }
                                        Box(
                                            modifier = Modifier
                                                .height(44.dp)
                                                .fillMaxWidth()
                                                .padding(vertical = 3.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                        ) {
                                            laneClips.forEach { clip ->
                                                val clipColor = parseComposeColor(clip.colorHex, parseComposeColor(track.hex))
                                                val isSel = clip.id == selectedClipId
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = clipColor.copy(alpha = if (clip.muted) 0.2f else 0.42f),
                                                    modifier = Modifier
                                                        .offset(x = (clip.startSec.toFloat() * zoomPxPerSec).dp)
                                                        .width((clip.durationSec.toFloat() * zoomPxPerSec).dp.coerceAtLeast(38.dp))
                                                        .height(36.dp)
                                                        .align(Alignment.CenterStart)
                                                        .border(
                                                            width = if (isSel) 2.dp else 1.dp,
                                                            color = if (isSel) Color.White else clipColor,
                                                            shape = RoundedCornerShape(8.dp)
                                                        )
                                                        .clickable { selectedClipId = clip.id }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            clip.label,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color.White,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                // Playhead vertical line
                                Box(
                                    modifier = Modifier
                                        .offset(x = (playheadSec * zoomPxPerSec).dp)
                                        .width(2.dp)
                                        .height((24 + TrackType.entries.size * 44).dp)
                                        .background(StudioCyan)
                                )
                            }
                        }
                    }
                }
            }

            // Selected Clip Inspector
            if (selectedClip != null) {
                item {
                    StudioCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Clip: ${selectedClip.label}", style = MaterialTheme.typography.titleMedium)
                                Row {
                                    IconButton(onClick = { viewModel.saveClip(selectedClip.copy(locked = !selectedClip.locked)) }) {
                                        Icon(if (selectedClip.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, contentDescription = "Toggle Lock")
                                    }
                                    IconButton(onClick = { viewModel.saveClip(selectedClip.copy(muted = !selectedClip.muted)) }) {
                                        Icon(if (selectedClip.muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, contentDescription = "Toggle Mute")
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.saveClip(
                                                selectedClip.copy(id = "", startSec = snapValue(selectedClip.startSec + selectedClip.durationSec))
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate Clip")
                                    }
                                    IconButton(
                                        onClick = {
                                            val cutPoint = playheadSec.toDouble()
                                            if (cutPoint > selectedClip.startSec + 0.2 && cutPoint < selectedClip.startSec + selectedClip.durationSec - 0.2) {
                                                val firstDur = cutPoint - selectedClip.startSec
                                                val secondDur = selectedClip.durationSec - firstDur
                                                viewModel.saveClip(selectedClip.copy(durationSec = firstDur))
                                                viewModel.saveClip(selectedClip.copy(id = "", label = "${selectedClip.label} (B)", startSec = cutPoint, durationSec = secondDur))
                                            }
                                        },
                                        enabled = !selectedClip.locked
                                    ) {
                                        Icon(Icons.Rounded.ContentCut, contentDescription = "Split at playhead")
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.deleteClip(selectedClip.id)
                                            selectedClipId = null
                                        },
                                        enabled = !selectedClip.locked
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Clip", tint = StudioError)
                                    }
                                }
                            }
                            Text("Start: ${"%.1f".format(selectedClip.startSec)}s", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = selectedClip.startSec.toFloat(),
                                enabled = !selectedClip.locked,
                                onValueChange = { viewModel.saveClip(selectedClip.copy(startSec = snapValue(it.toDouble()))) },
                                valueRange = 0f..totalDuration
                            )
                            Text("Duration: ${"%.1f".format(selectedClip.durationSec)}s", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = selectedClip.durationSec.toFloat(),
                                enabled = !selectedClip.locked,
                                onValueChange = { viewModel.saveClip(selectedClip.copy(durationSec = snapValue(it.toDouble()).coerceAtLeast(0.5))) },
                                valueRange = 0.5f..30f
                            )
                        }
                    }
                }
            }
        } else {
            // Scene Manager + Advanced Compositing (Transitions, Blend Modes, Parallax, Filters)
            if (scenes.isEmpty()) {
                item {
                    StudioCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("No scenes yet", style = MaterialTheme.typography.titleMedium)
                            Text("Use AI Storyboard to generate multi-shot scenes or add one manually.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { viewModel.navigate(StudioScreen.AiGenerator) }) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("AI Storyboard")
                                }
                                OutlinedButton(onClick = {
                                    viewModel.ensureProjectAndRun { proj ->
                                        viewModel.saveScene(StudioScene(projectId = proj.id, orderIndex = 0, title = "Scene 1", prompt = "Wide establishing shot"))
                                    }
                                }) {
                                    Text("Add Scene")
                                }
                            }
                        }
                    }
                }
            } else {
                items(scenes, key = { it.id }) { scene ->
                    StudioCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${scene.orderIndex + 1}. ${scene.title}", style = MaterialTheme.typography.titleMedium, color = StudioCyan)
                                    Text("${scene.durationSec}s • ${scene.cameraDirection}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            if (scene.orderIndex > 0) viewModel.saveScene(scene.copy(orderIndex = scene.orderIndex - 1))
                                        }
                                    ) { Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(18.dp)) }
                                    IconButton(
                                        onClick = { viewModel.saveScene(scene.copy(orderIndex = scene.orderIndex + 1)) }
                                    ) { Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(18.dp)) }
                                    IconButton(onClick = { viewModel.deleteScene(scene.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Scene", tint = StudioError, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Text(scene.prompt, style = MaterialTheme.typography.bodySmall)
                            SelectableChipRow("Transition", TRANSITION_PRESETS, scene.transition) {
                                viewModel.saveScene(scene.copy(transition = it))
                            }
                            SelectableChipRow("Blend Mode", BLEND_MODES, scene.blendMode) {
                                viewModel.saveScene(scene.copy(blendMode = it))
                            }
                            SelectableChipRow("Color Filter", FILTER_PRESETS, scene.filterPreset) {
                                viewModel.saveScene(scene.copy(filterPreset = it))
                            }
                            Text("Parallax Depth: ${"%.2f".format(scene.parallaxDepth)}", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = scene.parallaxDepth.toFloat(),
                                onValueChange = { viewModel.saveScene(scene.copy(parallaxDepth = it.toDouble())) },
                                valueRange = 0f..2f
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
