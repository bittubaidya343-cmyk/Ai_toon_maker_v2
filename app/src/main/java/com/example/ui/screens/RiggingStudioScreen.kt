package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ACTION_PRESETS
import com.example.data.RigDefaults
import com.example.data.RigState
import com.example.data.StudioCharacter
import com.example.data.VISEME_CODES
import com.example.ui.StudioViewModel
import com.example.ui.components.AiTaskBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioMagenta
import com.example.ui.theme.StudioViolet
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.hypot

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RiggingStudioScreen(viewModel: StudioViewModel) {
    val characters by viewModel.projectCharacters.collectAsStateWithLifecycle()
    val selectedCharId by viewModel.selectedCharacterId.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val motionOverride by viewModel.rigMotionOverride.collectAsStateWithLifecycle()

    val activeChar = remember(characters, selectedCharId) {
        characters.firstOrNull { it.id == selectedCharId } ?: characters.firstOrNull()
    }

    var rig by remember(activeChar?.id) {
        mutableStateOf(
            if (activeChar != null && activeChar.rigBonesJson.isNotBlank()) {
                RigDefaults.rigFromJson(activeChar.rigBonesJson)
            } else {
                RigDefaults.createHumanoidRig()
            }
        )
    }

    var selectedBoneId by remember { mutableStateOf("r_forearm") }
    var showWeights by remember { mutableStateOf(false) }
    var showOnionSkin by remember { mutableStateOf(true) }
    var activePreset by remember { mutableStateOf("WALK") }
    var isPlaying by remember { mutableStateOf(false) }
    var playTime by remember { mutableFloatStateOf(0f) }
    var motionPrompt by remember { mutableStateOf("") }
    var canvasOrigin by remember { mutableStateOf(Offset.Zero) }
    var canvasScale by remember { mutableFloatStateOf(1f) }

    val keyframes = remember(activePreset, motionOverride) {
        motionOverride?.second?.takeIf { it.isNotEmpty() && activePreset == "AI" }
            ?: RigDefaults.getPresetKeyframes(activePreset)
    }

    LaunchedEffect(motionOverride) {
        if (motionOverride != null) {
            activePreset = "AI"
            isPlaying = true
        }
    }

    LaunchedEffect(isPlaying, keyframes) {
        while (isPlaying) {
            delay(33L)
            playTime = (playTime + 0.025f) % 1f
        }
    }

    val displayRig = remember(rig, playTime, isPlaying, keyframes) {
        if (isPlaying) RigDefaults.interpolateRig(rig, keyframes, playTime) else rig
    }
    val prevGhostRig = remember(rig, playTime, keyframes) {
        RigDefaults.interpolateRig(rig, keyframes, (playTime - 0.12f + 1f) % 1f)
    }
    val nextGhostRig = remember(rig, playTime, keyframes) {
        RigDefaults.interpolateRig(rig, keyframes, (playTime + 0.12f) % 1f)
    }

    val selectedBone = rig.bones.firstOrNull { it.id == selectedBoneId } ?: rig.bones.first()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Rigging Studio",
                subtitle = activeChar?.name?.let { "Editing rig: $it" } ?: "Humanoid 12-bone FK/IK rig",
                icon = Icons.Rounded.AccessibilityNew,
                action = {
                    Button(
                        onClick = {
                            val json = RigDefaults.rigToJson(rig)
                            val target = activeChar
                            if (target != null) {
                                viewModel.saveCharacter(target.copy(rigBonesJson = json))
                            } else {
                                viewModel.ensureProjectAndRun { proj ->
                                    viewModel.saveCharacter(
                                        StudioCharacter(
                                            projectId = proj.id,
                                            name = "Rigged Hero",
                                            prompt = "2D rigged starter character",
                                            rigBonesJson = json
                                        )
                                    )
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                        modifier = Modifier.testTag("save_rig_button")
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
                onRetry = { viewModel.generateRigMotion(motionPrompt) }
            )
        }

        // Interactive Rig Canvas
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(ObsidianVoid)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(rig.ikMode, selectedBoneId, isPlaying) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    isPlaying = false
                                    val segs = RigDefaults.solveForwardKinematics(rig, canvasOrigin.x, canvasOrigin.y, canvasScale)
                                    val nearest = segs.minByOrNull { hypot(it.endX - start.x, it.endY - start.y) }
                                    if (nearest != null && hypot(nearest.endX - start.x, nearest.endY - start.y) < 64f) {
                                        selectedBoneId = nearest.bone.id
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val pos = change.position
                                    rig = if (rig.ikMode) {
                                        RigDefaults.applyTwoBoneIk(rig, selectedBoneId, pos.x, pos.y, canvasOrigin.x, canvasOrigin.y, canvasScale)
                                    } else {
                                        val segs = RigDefaults.solveForwardKinematics(rig, canvasOrigin.x, canvasOrigin.y, canvasScale).associateBy { it.bone.id }
                                        val cur = segs[selectedBoneId] ?: return@detectDragGestures
                                        val parentWorld = cur.bone.parentId?.let { segs[it]?.worldAngleDeg } ?: 0f
                                        val desiredWorld = Math.toDegrees(atan2(pos.y - cur.startY, pos.x - cur.startX).toDouble()).toFloat()
                                        rig.copy(
                                            bones = rig.bones.map { b ->
                                                if (b.id == selectedBoneId) b.copy(localAngleDeg = desiredWorld - parentWorld) else b
                                            }
                                        )
                                    }
                                }
                            )
                        }
                ) {
                    val ox = size.width / 2f
                    val oy = size.height * 0.56f
                    val scale = (size.height / 320f).coerceIn(0.8f, 1.8f)
                    canvasOrigin = Offset(ox, oy)
                    canvasScale = scale

                    drawRigGrid()

                    if (showOnionSkin && isPlaying) {
                        drawSkeleton(prevGhostRig, ox, oy, scale, StudioViolet.copy(alpha = 0.25f), null, false)
                        drawSkeleton(nextGhostRig, ox, oy, scale, StudioCyan.copy(alpha = 0.25f), null, false)
                    }

                    drawSkeleton(displayRig, ox, oy, scale, Color.White, selectedBoneId, showWeights)
                }

                // Mode Overlay Chip
                Row(
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = rig.ikMode,
                        onClick = { rig = rig.copy(ikMode = !rig.ikMode) },
                        label = { Text(if (rig.ikMode) "IK Solver ON" else "FK Mode", style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = showWeights,
                        onClick = { showWeights = !showWeights },
                        label = { Text("Weights", style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = showOnionSkin,
                        onClick = { showOnionSkin = !showOnionSkin },
                        label = { Text("Onion", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        // Playback & Action Presets
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { isPlaying = !isPlaying },
                            colors = ButtonDefaults.buttonColors(containerColor = if (isPlaying) StudioMagenta else StudioViolet),
                            modifier = Modifier.testTag("rig_play_toggle")
                        ) {
                            Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isPlaying) "Pause" else "Play")
                        }
                        OutlinedButton(onClick = { isPlaying = false; rig = RigDefaults.createHumanoidRig(); playTime = 0f }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                        Text("${(playTime * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = StudioCyan)
                    }
                    Slider(value = playTime, onValueChange = { isPlaying = false; playTime = it })
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val presets = buildList {
                            addAll(ACTION_PRESETS)
                            if (motionOverride != null) add("AI")
                        }
                        presets.forEach { preset ->
                            FilterChip(
                                selected = activePreset == preset,
                                onClick = { activePreset = preset; isPlaying = true },
                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        // AI Auto-Animation Prompt
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AI Auto-Animate Prompt", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = motionPrompt,
                            onValueChange = { motionPrompt = it },
                            placeholder = { Text("Excited victory jump with both hands up") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("rig_motion_prompt_input")
                        )
                        Button(
                            onClick = { viewModel.generateRigMotion(motionPrompt) },
                            modifier = Modifier.height(52.dp).testTag("rig_generate_motion_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = "Generate motion", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Selected Bone Inspector & Weight Painting
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bone Hierarchy • Selected: ${selectedBone.name}", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rig.bones.forEach { bone ->
                            FilterChip(
                                selected = bone.id == selectedBoneId,
                                onClick = { selectedBoneId = bone.id },
                                label = { Text(bone.name, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Text("Angle: ${selectedBone.localAngleDeg.toInt()}°", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = selectedBone.localAngleDeg.coerceIn(-180f, 180f),
                        onValueChange = { deg ->
                            isPlaying = false
                            rig = rig.copy(bones = rig.bones.map { if (it.id == selectedBoneId) it.copy(localAngleDeg = deg) else it })
                        },
                        valueRange = -180f..180f
                    )
                    Text("Mesh Weight Radius: ${selectedBone.weightRadius.toInt()}px", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = selectedBone.weightRadius.coerceIn(10f, 60f),
                        onValueChange = { rad ->
                            rig = rig.copy(bones = rig.bones.map { if (it.id == selectedBoneId) it.copy(weightRadius = rad) else it })
                        },
                        valueRange = 10f..60f
                    )
                }
            }
        }

        // Face Rigging Controls
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Face Rig Controls (Eyes, Brows, Mouth)", style = MaterialTheme.typography.titleMedium)
                    Text("Eye Open: ${(rig.face.eyeOpen * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(value = rig.face.eyeOpen, onValueChange = { rig = rig.copy(face = rig.face.copy(eyeOpen = it)) })
                    Text("Eyebrow Tilt: ${(rig.face.eyebrowTilt * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(value = rig.face.eyebrowTilt, onValueChange = { rig = rig.copy(face = rig.face.copy(eyebrowTilt = it)) }, valueRange = -1f..1f)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("IK Solver Mode", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = rig.ikMode, onCheckedChange = { rig = rig.copy(ikMode = it) })
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VISEME_CODES.forEach { code ->
                            FilterChip(
                                selected = rig.face.mouthViseme == code,
                                onClick = { rig = rig.copy(face = rig.face.copy(mouthViseme = code)) },
                                label = { Text(code, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

private fun DrawScope.drawRigGrid() {
    val step = 36f
    val gridColor = Color(0xFF1E2438)
    var x = 0f
    while (x <= size.width) {
        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
    // Ground baseline
    drawLine(StudioCyan.copy(alpha = 0.25f), Offset(0f, size.height * 0.88f), Offset(size.width, size.height * 0.88f), strokeWidth = 2f)
}

private fun DrawScope.drawSkeleton(
    rig: RigState,
    ox: Float,
    oy: Float,
    scale: Float,
    tint: Color,
    selectedBoneId: String?,
    showWeights: Boolean
) {
    val segs = RigDefaults.solveForwardKinematics(rig, ox, oy, scale)
    for (seg in segs) {
        val isSel = seg.bone.id == selectedBoneId
        if (showWeights) {
            drawCircle(
                color = if (isSel) StudioMagenta.copy(alpha = 0.22f) else StudioViolet.copy(alpha = 0.12f),
                radius = seg.bone.weightRadius * scale,
                center = Offset(seg.endX, seg.endY)
            )
            drawCircle(
                color = if (isSel) StudioMagenta.copy(alpha = 0.6f) else StudioViolet.copy(alpha = 0.35f),
                radius = seg.bone.weightRadius * scale,
                center = Offset(seg.endX, seg.endY),
                style = Stroke(width = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            )
        }
        if (seg.bone.length > 0f) {
            val boneColor = when {
                isSel -> StudioCyan
                tint != Color.White -> tint
                seg.bone.id.startsWith("l_") -> Color(0xFFA78BFA)
                seg.bone.id.startsWith("r_") -> StudioCyan.copy(alpha = 0.85f)
                else -> Color.White
            }
            drawLine(
                color = boneColor,
                start = Offset(seg.startX, seg.startY),
                end = Offset(seg.endX, seg.endY),
                strokeWidth = if (isSel) 10f else 7f,
                cap = StrokeCap.Round
            )
        }
        // Character stylized head on "head" bone
        if (seg.bone.id == "head") {
            val r = 24f * scale
            drawCircle(color = if (tint == Color.White) Color(0xFF281D45) else tint, radius = r, center = Offset(seg.endX, seg.endY))
            drawCircle(color = if (isSel) StudioCyan else tint, radius = r, center = Offset(seg.endX, seg.endY), style = Stroke(3f))
            if (tint == Color.White) {
                val eyeH = (6f * scale * rig.face.eyeOpen.coerceAtLeast(0.15f))
                drawOval(StudioCyan, topLeft = Offset(seg.endX - 9f * scale, seg.endY - 6f * scale), size = Size(6f * scale, eyeH))
                drawOval(StudioCyan, topLeft = Offset(seg.endX + 3f * scale, seg.endY - 6f * scale), size = Size(6f * scale, eyeH))
                val tilt = rig.face.eyebrowTilt * 4f * scale
                drawLine(Color.White, Offset(seg.endX - 11f * scale, seg.endY - 10f * scale - tilt), Offset(seg.endX - 2f * scale, seg.endY - 10f * scale + tilt), 2.5f)
                drawLine(Color.White, Offset(seg.endX + 2f * scale, seg.endY - 10f * scale + tilt), Offset(seg.endX + 11f * scale, seg.endY - 10f * scale - tilt), 2.5f)
                // Simple mouth viseme
                val mouthH = when (rig.face.mouthViseme) {
                    "A", "O" -> 8f * scale
                    "E", "U", "WQ" -> 5f * scale
                    else -> 2f * scale
                }
                drawOval(StudioMagenta, topLeft = Offset(seg.endX - 6f * scale, seg.endY + 7f * scale), size = Size(12f * scale, mouthH))
            }
        }
        drawCircle(color = if (isSel) StudioMagenta else tint, radius = if (isSel) 9f else 6f, center = Offset(seg.endX, seg.endY))
    }
}
