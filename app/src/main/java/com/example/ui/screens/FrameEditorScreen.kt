package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DrawingFrame
import com.example.data.RigDefaults
import com.example.data.StrokePoint
import com.example.data.VectorStroke
import com.example.ui.StudioViewModel
import com.example.ui.components.AiTaskBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.components.parseComposeColor
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioViolet
import kotlinx.coroutines.delay
import java.util.UUID

private val DRAW_PALETTE = listOf("#FFFFFF", "#8B5CF6", "#38BDF8", "#E879F9", "#34D399", "#FBBF24", "#F87171", "#0F172A")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FrameEditorScreen(viewModel: StudioViewModel) {
    val persistedFrames by viewModel.projectFrames.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val inBetweenTip by viewModel.lastInBetweenTip.collectAsStateWithLifecycle()

    var currentFrameIdx by remember { mutableIntStateOf(0) }
    var activeColorHex by remember { mutableStateOf("#38BDF8") }
    var brushWidth by remember { mutableFloatStateOf(6f) }
    var isEraser by remember { mutableStateOf(false) }
    var showOnionSkin by remember { mutableStateOf(true) }
    var onionOpacity by remember { mutableFloatStateOf(prefs.onionSkinOpacity) }
    var fps by remember { mutableFloatStateOf(prefs.defaultFps.coerceIn(6, 30).toFloat()) }
    var isPlaying by remember { mutableStateOf(false) }

    val layers = remember { mutableStateListOf(*RigDefaults.defaultLayers().toTypedArray()) }
    var activeLayerId by remember { mutableStateOf("char") }

    val currentPersisted = persistedFrames.getOrNull(currentFrameIdx)
    val prevPersisted = if (currentFrameIdx > 0) persistedFrames.getOrNull(currentFrameIdx - 1) else null
    val nextPersisted = persistedFrames.getOrNull(currentFrameIdx + 1)

    val strokes = remember { mutableStateListOf<VectorStroke>() }
    val redoStack = remember { mutableStateListOf<VectorStroke>() }
    var activePoints by remember { mutableStateOf<List<StrokePoint>>(emptyList()) }

    LaunchedEffect(currentPersisted?.id, currentFrameIdx) {
        strokes.clear()
        redoStack.clear()
        currentPersisted?.let {
            strokes.addAll(RigDefaults.strokesFromJson(it.strokesJson))
        }
    }

    LaunchedEffect(isPlaying, fps, persistedFrames.size) {
        while (isPlaying && persistedFrames.isNotEmpty()) {
            delay((1000f / fps.coerceIn(6f, 30f)).toLong())
            currentFrameIdx = (currentFrameIdx + 1) % persistedFrames.size
        }
    }

    fun persistCurrentFrame() {
        viewModel.ensureProjectAndRun { proj ->
            val target = currentPersisted
            val updated = (target ?: DrawingFrame(projectId = proj.id, frameIndex = currentFrameIdx)).copy(
                strokesJson = RigDefaults.strokesToJson(strokes.toList()),
                keyframe = target?.keyframe ?: true
            )
            viewModel.saveFrame(updated)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Frame-by-Frame Editor",
                subtitle = "Frame ${currentFrameIdx + 1} / ${persistedFrames.size.coerceAtLeast(1)} • ${fps.toInt()} FPS",
                icon = Icons.Rounded.Brush,
                action = {
                    Button(
                        onClick = ::persistCurrentFrame,
                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                        modifier = Modifier.testTag("save_frame_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                }
            )
        }

        item {
            AiTaskBanner(aiState, viewModel::cancelAiJob, viewModel::clearAiState)
        }

        // Drawing Canvas
        item {
            val prevStrokes = remember(prevPersisted?.strokesJson) {
                prevPersisted?.let { RigDefaults.strokesFromJson(it.strokesJson) } ?: emptyList()
            }
            val nextStrokes = remember(nextPersisted?.strokesJson) {
                nextPersisted?.let { RigDefaults.strokesFromJson(it.strokesJson) } ?: emptyList()
            }
            val visibleLayers = layers.filter { it.visible }.associateBy { it.id }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(ObsidianVoid)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(activeColorHex, brushWidth, isEraser, activeLayerId) {
                            detectDragGestures(
                                onDragStart = { p ->
                                    isPlaying = false
                                    activePoints = listOf(StrokePoint((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f)))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val p = change.position
                                    activePoints = activePoints + StrokePoint((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
                                },
                                onDragEnd = {
                                    if (activePoints.size >= 2) {
                                        strokes.add(
                                            VectorStroke(
                                                id = UUID.randomUUID().toString(),
                                                layerId = activeLayerId,
                                                colorHex = activeColorHex,
                                                width = brushWidth,
                                                isEraser = isEraser,
                                                points = activePoints
                                            )
                                        )
                                        redoStack.clear()
                                    }
                                    activePoints = emptyList()
                                }
                            )
                        }
                ) {
                    // Onion skin: previous (violet) & next (cyan)
                    if (showOnionSkin && !isPlaying) {
                        prevStrokes.filter { !it.isEraser }.forEach { s ->
                            drawVectorStroke(s, size.width, size.height, StudioViolet.copy(alpha = onionOpacity))
                        }
                        nextStrokes.filter { !it.isEraser }.forEach { s ->
                            drawVectorStroke(s, size.width, size.height, StudioCyan.copy(alpha = onionOpacity))
                        }
                    }

                    // Active frame strokes ordered by layer
                    for (layer in layers) {
                        if (!layer.visible) continue
                        strokes.filter { it.layerId == layer.id }.forEach { s ->
                            val col = if (s.isEraser) ObsidianVoid else parseComposeColor(s.colorHex).copy(alpha = layer.opacity)
                            drawVectorStroke(s, size.width, size.height, col)
                        }
                    }

                    // Live drawing preview
                    if (activePoints.size >= 2) {
                        val live = VectorStroke("live", activeLayerId, activeColorHex, brushWidth, isEraser, activePoints)
                        val col = if (isEraser) ObsidianVoid else parseComposeColor(activeColorHex)
                        drawVectorStroke(live, size.width, size.height, col)
                    }
                }
            }
        }

        // Drawing Toolbar
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = !isEraser, onClick = { isEraser = false }, label = { Text("Brush") })
                            FilterChip(selected = isEraser, onClick = { isEraser = true }, label = { Text("Eraser") })
                            FilterChip(selected = showOnionSkin, onClick = { showOnionSkin = !showOnionSkin }, label = { Text("Onion") })
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    if (strokes.isNotEmpty()) {
                                        redoStack.add(strokes.removeAt(strokes.lastIndex))
                                    }
                                },
                                enabled = strokes.isNotEmpty()
                            ) {
                                Icon(Icons.Rounded.Undo, contentDescription = "Undo")
                            }
                            IconButton(
                                onClick = {
                                    if (redoStack.isNotEmpty()) {
                                        strokes.add(redoStack.removeAt(redoStack.lastIndex))
                                    }
                                },
                                enabled = redoStack.isNotEmpty()
                            ) {
                                Icon(Icons.Rounded.Redo, contentDescription = "Redo")
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        DRAW_PALETTE.forEach { hex ->
                            val c = parseComposeColor(hex)
                            val sel = hex == activeColorHex && !isEraser
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(if (sel) 2.5.dp else 1.dp, if (sel) Color.White else MaterialTheme.colorScheme.outline, CircleShape)
                                    .clickable {
                                        activeColorHex = hex
                                        isEraser = false
                                    }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Width ${brushWidth.toInt()}", style = MaterialTheme.typography.labelMedium)
                        Slider(value = brushWidth, onValueChange = { brushWidth = it }, valueRange = 2f..28f, modifier = Modifier.weight(1f))
                    }
                    if (showOnionSkin) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Onion ${(onionOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                            Slider(value = onionOpacity, onValueChange = { onionOpacity = it }, valueRange = 0.1f..0.75f, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Frame Timeline Strip
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = {
                                    persistCurrentFrame()
                                    isPlaying = !isPlaying
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet)
                            ) {
                                Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPlaying) "Stop" else "Play")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.ensureProjectAndRun { proj ->
                                        val nextIdx = persistedFrames.size
                                        viewModel.saveFrame(DrawingFrame(projectId = proj.id, frameIndex = nextIdx, strokesJson = "[]", keyframe = true))
                                        currentFrameIdx = nextIdx
                                    }
                                },
                                modifier = Modifier.testTag("add_frame_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("Add")
                            }
                            IconButton(
                                onClick = {
                                    viewModel.ensureProjectAndRun { proj ->
                                        val nextIdx = persistedFrames.size
                                        viewModel.saveFrame(DrawingFrame(projectId = proj.id, frameIndex = nextIdx, strokesJson = RigDefaults.strokesToJson(strokes.toList()), keyframe = false))
                                        currentFrameIdx = nextIdx
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate Frame")
                            }
                            if (currentPersisted != null) {
                                IconButton(
                                    onClick = {
                                        viewModel.deleteFrame(currentPersisted.id)
                                        currentFrameIdx = (currentFrameIdx - 1).coerceAtLeast(0)
                                    }
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Frame", tint = StudioError)
                                }
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val count = persistedFrames.size.coerceAtLeast(1)
                        itemsIndexed(List(count) { it }) { idx, _ ->
                            val isSelected = idx == currentFrameIdx
                            val isKey = persistedFrames.getOrNull(idx)?.keyframe ?: true
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .size(width = 58.dp, height = 48.dp)
                                    .border(if (isSelected) 2.dp else 1.dp, if (isSelected) StudioCyan else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                    .clickable {
                                        persistCurrentFrame()
                                        currentFrameIdx = idx
                                    }
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Text("${idx + 1}", style = MaterialTheme.typography.labelLarge)
                                    Text(if (isKey) "KEY" else "TWN", style = MaterialTheme.typography.labelSmall, color = if (isKey) StudioCyan else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("FPS: ${fps.toInt()}", style = MaterialTheme.typography.labelMedium)
                        Slider(value = fps, onValueChange = { fps = it }, valueRange = 6f..30f, modifier = Modifier.weight(1f))
                    }

                    OutlinedButton(
                        onClick = {
                            val nextCount = nextPersisted?.let { RigDefaults.strokesFromJson(it.strokesJson).size } ?: 0
                            viewModel.requestInBetweenTip(currentFrameIdx + 1, strokes.size, nextCount, "2D frame-by-frame motion")
                        }
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("AI In-Between Guidance")
                    }
                    if (inBetweenTip.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = RoundedCornerShape(10.dp)) {
                            Text(inBetweenTip, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                        }
                    }
                }
            }
        }

        // Layers Panel
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Layers, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(18.dp))
                        Text("Cel Layers", style = MaterialTheme.typography.titleMedium)
                    }
                    layers.forEachIndexed { idx, layer ->
                        val active = layer.id == activeLayerId
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth().clickable { activeLayerId = layer.id }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(layer.name, style = MaterialTheme.typography.bodyMedium)
                                IconButton(onClick = { layers[idx] = layer.copy(visible = !layer.visible) }) {
                                    Icon(if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, contentDescription = "Toggle ${layer.name}")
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

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawVectorStroke(
    stroke: VectorStroke,
    w: Float,
    h: Float,
    color: Color
) {
    if (stroke.points.size < 2) return
    val path = Path().apply {
        moveTo(stroke.points.first().x * w, stroke.points.first().y * h)
        for (i in 1 until stroke.points.size) {
            val pt = stroke.points[i]
            lineTo(pt.x * w, pt.y * h)
        }
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = stroke.width * 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}
