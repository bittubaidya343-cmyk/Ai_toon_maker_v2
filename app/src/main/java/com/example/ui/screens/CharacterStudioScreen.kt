package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SUPPORTED_LANGUAGES
import com.example.data.SUPPORTED_STYLES
import com.example.data.StudioCharacter
import com.example.data.StudioScreen
import com.example.ui.StudioViewModel
import com.example.ui.components.AiTaskBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SelectableChipRow
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.parseComposeColor
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioViolet
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterStudioScreen(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val characters by viewModel.projectCharacters.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()

    var prompt by remember { mutableStateOf("") }
    var style by remember { mutableStateOf(activeProject?.style ?: "2D Cel") }
    var language by remember { mutableStateOf(activeProject?.language ?: "English") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Character Studio",
                subtitle = "Turnaround sheets, expressions, body parts & rigs",
                icon = Icons.Rounded.PersonAdd
            )
        }

        item {
            AiTaskBanner(
                aiState = aiState,
                onCancel = viewModel::cancelAiJob,
                onDismiss = viewModel::clearAiState,
                onRetry = { viewModel.generateCharacter(prompt, style, language) }
            )
        }

        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("AI Character Generator", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Describe your character (EN / বাংলা / हिन्दी)") },
                        placeholder = { Text("Young Bengali adventurer with blue scarf, curly hair, bright sneakers, expressive eyes") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("character_prompt_input")
                    )
                    SelectableChipRow("Language", SUPPORTED_LANGUAGES, language) { language = it }
                    SelectableChipRow("Style", SUPPORTED_STYLES.take(4), style) { style = it }
                    Button(
                        onClick = { viewModel.generateCharacter(prompt, style, language) },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_character_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Generate Character & 12-Bone Rig", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (characters.isEmpty()) {
            item {
                StudioEmptyState(
                    title = "No characters in this project",
                    subtitle = "Generate an AI character above to unlock turnaround specs, cutout art, rigging, and lip sync.",
                    ctaLabel = "Quick Starter Hero",
                    onCta = {
                        viewModel.ensureProjectAndRun { proj ->
                            viewModel.saveCharacter(
                                StudioCharacter(
                                    projectId = proj.id,
                                    name = "Aarav the Explorer",
                                    prompt = "Cheerful 2D cartoon explorer with cyan jacket and expressive eyes",
                                    style = style,
                                    language = language,
                                    appearanceNotes = "Consistent round head silhouette, electric violet backpack, cyan hoodie, sneakers.",
                                    expressions = listOf("Happy", "Neutral", "Excited", "Thinking", "Surprised", "Angry"),
                                    views = listOf("Front", "3/4 View", "Side", "Back"),
                                    bodyParts = listOf("Head", "Hair", "Eyes", "Mouth", "Torso", "Arms", "Hands", "Legs", "Shoes"),
                                    colorHex = "#38BDF8"
                                )
                            )
                        }
                    }
                )
            }
        } else {
            items(characters, key = { it.id }) { character ->
                CharacterCard(
                    character = character,
                    onGeneratePortrait = {
                        viewModel.generateImageAsset(
                            context = context,
                            prompt = "${character.name}: ${character.prompt}. ${character.appearanceNotes}. Character turnaround model sheet, front view full body.",
                            negativePrompt = "blurry, cropped, watermark, text",
                            style = character.style,
                            aspectRatio = "1:1",
                            resolution = "1080p",
                            transparentHint = true,
                            attachToCharacterId = character.id
                        )
                    },
                    onOpenRig = {
                        viewModel.selectCharacter(character.id)
                        viewModel.navigate(StudioScreen.Rigging)
                    },
                    onOpenLipSync = {
                        viewModel.selectCharacter(character.id)
                        viewModel.navigate(StudioScreen.LipSync)
                    },
                    onDelete = { viewModel.deleteCharacter(character.id) }
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CharacterCard(
    character: StudioCharacter,
    onGeneratePortrait: () -> Unit,
    onOpenRig: () -> Unit,
    onOpenLipSync: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = remember(character.colorHex) { parseComposeColor(character.colorHex) }
    val localBitmap = remember(character.localImagePath) {
        val path = character.localImagePath
        if (!path.isNullOrBlank() && File(path).exists()) BitmapFactory.decodeFile(path) else null
    }

    StudioCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.5.dp, accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(character.name.take(2).uppercase(), style = MaterialTheme.typography.titleSmall, color = accent)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(character.name, style = MaterialTheme.typography.titleMedium)
                    Text("${character.style} • ${character.views.size} views • ${character.bodyParts.size} parts", style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete character", tint = StudioError, modifier = Modifier.size(20.dp))
                }
            }

            if (localBitmap != null) {
                Image(
                    bitmap = localBitmap.asImageBitmap(),
                    contentDescription = "${character.name} generated artwork",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                )
            }

            if (character.appearanceNotes.isNotBlank()) {
                Text(character.appearanceNotes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                character.expressions.take(6).forEach { expr ->
                    AssistChip(onClick = {}, label = { Text(expr, style = MaterialTheme.typography.labelSmall) })
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onGeneratePortrait) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AI Portrait")
                }
                Button(
                    onClick = onOpenRig,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioViolet)
                ) {
                    Icon(Icons.Rounded.AccessibilityNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Rig")
                }
                OutlinedButton(onClick = onOpenLipSync) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Lip Sync")
                }
            }
        }
    }
}
