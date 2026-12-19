package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.ProviderCategory
import com.example.data.ProviderStatus
import com.example.data.SUPPORTED_ASPECT_RATIOS
import com.example.data.SUPPORTED_LANGUAGES
import com.example.data.SUPPORTED_RESOLUTIONS
import com.example.data.SUPPORTED_STYLES
import com.example.data.StudioScreen
import com.example.ui.StudioViewModel
import com.example.ui.components.AiTaskBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SelectableChipRow
import com.example.ui.components.StudioCard
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.StudioWarning

@Composable
fun AiGeneratorScreen(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val quickDraft by viewModel.quickPromptDraft.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val lastBitmap by viewModel.lastGeneratedBitmap.collectAsStateWithLifecycle()
    val lastVideoSpec by viewModel.lastVideoSpec.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val scenes by viewModel.projectScenes.collectAsStateWithLifecycle()
    val characters by viewModel.projectCharacters.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var prompt by remember(quickDraft) { mutableStateOf(quickDraft) }
    var negativePrompt by remember { mutableStateOf(activeProject?.negativePrompt ?: "blurry, low contrast, watermark, extra limbs") }
    var style by remember { mutableStateOf(activeProject?.style ?: "2D Cel") }
    var language by remember { mutableStateOf(activeProject?.language ?: "English") }
    var aspectRatio by remember { mutableStateOf(activeProject?.aspectRatio ?: "16:9") }
    var resolution by remember { mutableStateOf(activeProject?.resolution ?: "1080p") }
    var sceneCount by remember { mutableFloatStateOf(4f) }
    var durationSec by remember { mutableFloatStateOf(5f) }
    var seedText by remember { mutableStateOf("42") }
    var transparentHint by remember { mutableStateOf(false) }

    val videoProviderConnected = providers.any {
        it.category == ProviderCategory.VIDEO.name && it.status == ProviderStatus.CONNECTED.name
    }

    val runCurrentTab: () -> Unit = {
        viewModel.setQuickPrompt(prompt)
        when (selectedTab) {
            0 -> viewModel.generateStoryboard(prompt, negativePrompt, style, language, sceneCount.toInt(), aspectRatio)
            1 -> viewModel.generateImageAsset(
                context = context,
                prompt = if (seedText.isNotBlank()) "$prompt [seed $seedText]" else prompt,
                negativePrompt = negativePrompt,
                style = style,
                aspectRatio = aspectRatio,
                resolution = resolution,
                transparentHint = transparentHint,
                attachToSceneId = scenes.lastOrNull()?.id,
                attachToCharacterId = if (transparentHint) characters.lastOrNull()?.id else null
            )
            2 -> viewModel.generateRigMotion(prompt)
            else -> viewModel.generateVideoShotSpec(prompt, style, aspectRatio, durationSec.toDouble(), language)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "AI Prompt Studio",
                subtitle = "Gemini powered • Bengali, Hindi & English",
                icon = Icons.Rounded.AutoAwesome
            )
        }

        item {
            val tabs = listOf("Storyboard", "AI Image", "Auto Motion", "Video API")
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1) },
                        icon = {
                            Icon(
                                when (idx) {
                                    0 -> Icons.Rounded.ViewCarousel
                                    1 -> Icons.Rounded.Image
                                    2 -> Icons.Rounded.DirectionsRun
                                    else -> Icons.Rounded.MovieCreation
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }
        }

        item {
            AiTaskBanner(
                aiState = aiState,
                onCancel = viewModel::cancelAiJob,
                onDismiss = viewModel::clearAiState,
                onRetry = runCurrentTab
            )
        }

        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = {
                            Text(
                                when (selectedTab) {
                                    0 -> "Story or script prompt"
                                    1 -> "Character, background, or prop prompt"
                                    2 -> "Character motion / action prompt"
                                    else -> "Video shot & camera direction prompt"
                                }
                            )
                        },
                        placeholder = {
                            Text(
                                when (language) {
                                    "Bengali" -> "একটি ছোট্ট রোবট আর তার বিড়াল ছানা বৃষ্টির শহরে দৌড়াচ্ছে..."
                                    "Hindi" -> "एक बहादुर लड़का जादुई जंगल में उड़ता है..."
                                    else -> "A cheerful fox courier sprinting across neon rooftops at sunrise..."
                                }
                            )
                        },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("ai_prompt_input")
                    )

                    if (selectedTab == 0 || selectedTab == 1) {
                        OutlinedTextField(
                            value = negativePrompt,
                            onValueChange = { negativePrompt = it },
                            label = { Text("Negative Prompt (avoid)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    SelectableChipRow("Language", SUPPORTED_LANGUAGES, language) { language = it }
                    SelectableChipRow("Animation Style", SUPPORTED_STYLES, style) { style = it }
                    SelectableChipRow("Aspect Ratio", SUPPORTED_ASPECT_RATIOS, aspectRatio) { aspectRatio = it }

                    if (selectedTab == 1 || selectedTab == 3) {
                        SelectableChipRow("Resolution", SUPPORTED_RESOLUTIONS, resolution) { resolution = it }
                    }

                    if (selectedTab == 0) {
                        Column {
                            Text("Shot Count: ${sceneCount.toInt()} scenes", style = MaterialTheme.typography.labelMedium)
                            Slider(value = sceneCount, onValueChange = { sceneCount = it }, valueRange = 2f..8f, steps = 5)
                        }
                    }

                    if (selectedTab == 3) {
                        Column {
                            Text("Clip Duration: ${durationSec.toInt()}s", style = MaterialTheme.typography.labelMedium)
                            Slider(value = durationSec, onValueChange = { durationSec = it }, valueRange = 3f..15f, steps = 11)
                        }
                    }

                    if (selectedTab == 1) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Checkbox(checked = transparentHint, onCheckedChange = { transparentHint = it })
                                Text("Clean cutout background hint", style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedTextField(
                                value = seedText,
                                onValueChange = { seedText = it.filter(Char::isDigit).take(8) },
                                label = { Text("Seed") },
                                singleLine = true,
                                modifier = Modifier.width(100.dp)
                            )
                        }
                    }

                    Button(
                        onClick = runCurrentTab,
                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("ai_generate_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when (selectedTab) {
                                0 -> "Generate Storyboard & Sync Timeline"
                                1 -> "Generate 2D Image Asset"
                                2 -> "Generate Skeletal Motion Keyframes"
                                else -> "Build Video Shot Spec"
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Contextual Output / Preview Card
        when (selectedTab) {
            0 -> item {
                StudioCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Generated Scenes (${scenes.size})", style = MaterialTheme.typography.titleMedium)
                        if (scenes.isEmpty()) {
                            Text("Run Storyboard generation to create scenes, dialogue, camera cues, and synced timeline clips.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            scenes.forEach { scene ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                            Text("${scene.orderIndex + 1}. ${scene.title}", style = MaterialTheme.typography.titleSmall, color = StudioCyan)
                                            Text("${scene.durationSec}s • ${scene.actionPreset}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(scene.prompt, style = MaterialTheme.typography.bodySmall)
                                        if (scene.dialogue.isNotBlank()) {
                                            Text("“${scene.dialogue}”", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                                        }
                                    }
                                }
                            }
                            OutlinedButton(onClick = { viewModel.navigate(StudioScreen.Timeline) }) {
                                Text("Open in Timeline Editor")
                            }
                        }
                    }
                }
            }

            1 -> item {
                if (lastBitmap != null) {
                    StudioCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Latest Generated Asset", style = MaterialTheme.typography.titleMedium)
                            Image(
                                bitmap = lastBitmap!!.asImageBitmap(),
                                contentDescription = "Generated AI animation asset",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            )
                            Text("Model: gemini-nano-banana-2.1 • Saved to local studio filesDir.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            2 -> item {
                StudioCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Apply Motion to Rigging Studio", style = MaterialTheme.typography.titleMedium)
                        Text("Generated skeletal keyframes are automatically pushed to the 2D Rigging editor for live playback, onion skinning, and manual tweaking.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = { viewModel.navigate(StudioScreen.Rigging) }) {
                            Text("Open Rigging Studio")
                        }
                    }
                }
            }

            else -> item {
                StudioCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, tint = if (videoProviderConnected) StudioCyan else StudioWarning, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (videoProviderConnected) "External Video API Connected" else "External Video API: Not Configured",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (videoProviderConnected) StudioCyan else StudioWarning
                            )
                        }
                        Text(
                            text = "Direct text-to-video / image-to-video rendering (e.g., Veo, Runway, Kling) requires connecting your own external video provider endpoint & API key in API Connections. Below, Gemini generates a complete structured video prompt & camera spec you can send to any compatible API.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (lastVideoSpec.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = lastVideoSpec,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        OutlinedButton(onClick = { viewModel.navigate(StudioScreen.Settings) }) {
                            Text("Configure Video API Provider")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
