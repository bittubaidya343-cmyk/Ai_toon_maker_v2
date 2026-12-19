package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Api
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.ViewTimeline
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.StudioProject
import com.example.data.StudioScreen
import com.example.ui.StudioViewModel
import com.example.ui.components.NewProjectDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioMagenta
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.StudioVioletBright

private data class WorkspaceTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val screen: StudioScreen
)

@Composable
fun HomeScreen(viewModel: StudioViewModel) {
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val characters by viewModel.projectCharacters.collectAsStateWithLifecycle()
    val scenes by viewModel.projectScenes.collectAsStateWithLifecycle()
    val frames by viewModel.projectFrames.collectAsStateWithLifecycle()
    val clips by viewModel.projectClips.collectAsStateWithLifecycle()
    val quickPrompt by viewModel.quickPromptDraft.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    var showNewDialog by remember { mutableStateOf(false) }

    val tiles = remember {
        listOf(
            WorkspaceTile("AI Generator", "Story, art & motion", Icons.Rounded.AutoAwesome, StudioVioletBright, StudioScreen.AiGenerator),
            WorkspaceTile("Character Studio", "Sheets & parts", Icons.Rounded.PersonAdd, StudioCyan, StudioScreen.Characters),
            WorkspaceTile("Rigging Studio", "Bones, IK/FK & face", Icons.Rounded.AccessibilityNew, StudioMagenta, StudioScreen.Rigging),
            WorkspaceTile("Frame Editor", "Layers & onion skin", Icons.Rounded.Brush, Color(0xFF2DD4BF), StudioScreen.FrameEditor),
            WorkspaceTile("Lip Sync", "BN / HI / EN visemes", Icons.Rounded.RecordVoiceOver, Color(0xFFF472B6), StudioScreen.LipSync),
            WorkspaceTile("Timeline", "8-track & scenes", Icons.Rounded.ViewTimeline, Color(0xFF60A5FA), StudioScreen.Timeline),
            WorkspaceTile("Audio Studio", "Mic, TTS & mixer", Icons.Rounded.GraphicEq, StudioSuccess, StudioScreen.AudioStudio),
            WorkspaceTile("Projects & Export", "GIF, PNG ZIP, JSON", Icons.Rounded.FolderCopy, Color(0xFFFBBF24), StudioScreen.ProjectsExport),
            WorkspaceTile("API Connections", "Gemini & external", Icons.Rounded.Api, Color(0xFFA855F7), StudioScreen.Settings)
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero_1797660440096),
                    contentDescription = "ToonMaker AI Studio hero banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.45f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = StudioViolet.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(StudioSuccess))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "GEMINI AI LOGIC READY",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }

                    Column {
                        Text(
                            text = activeProject?.title ?: "Create Your Next 2D World",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (activeProject != null) {
                                "${activeProject!!.aspectRatio} • ${activeProject!!.resolution} • ${activeProject!!.fps} FPS • ${activeProject!!.style}"
                            } else {
                                "Prompt-driven storyboards, characters, rigs & frame animation."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.80f)
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showNewDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("home_new_project_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New Project", style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = { viewModel.navigate(StudioScreen.AiGenerator) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("home_open_ai_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = StudioCyan)
                                Spacer(Modifier.width(6.dp))
                                Text("AI Prompt", color = Color.White, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // Quick Prompt Bar (EN / BN / HI)
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MovieFilter, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Quick Prompt-to-Storyboard (EN / বাংলা / हिन्दी)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = quickPrompt,
                            onValueChange = viewModel::setQuickPrompt,
                            placeholder = { Text("একটি সাহসী বিড়াল মহাকাশে যাচ্ছে...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("home_quick_prompt_input")
                        )
                        Surface(
                            color = StudioViolet,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(52.dp)
                        ) {
                            IconButton(
                                onClick = { viewModel.navigate(StudioScreen.AiGenerator) },
                                modifier = Modifier.testTag("home_quick_prompt_go_button")
                            ) {
                                Icon(Icons.Rounded.Send, contentDescription = "Open in AI Generator", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Active Project Stats Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile("Characters", characters.size.toString(), StudioCyan, Modifier.weight(1f)) {
                    viewModel.navigate(StudioScreen.Characters)
                }
                MetricTile("Scenes", scenes.size.toString(), StudioVioletBright, Modifier.weight(1f)) {
                    viewModel.navigate(StudioScreen.Timeline)
                }
                MetricTile("Frames", frames.size.toString(), Color(0xFF2DD4BF), Modifier.weight(1f)) {
                    viewModel.navigate(StudioScreen.FrameEditor)
                }
                MetricTile("Clips", clips.size.toString(), Color(0xFFF472B6), Modifier.weight(1f)) {
                    viewModel.navigate(StudioScreen.Timeline)
                }
            }
        }

        // Workspace Hub Grid
        item {
            SectionHeader("Studio Workspaces", "Jump into any production module")
        }
        items(tiles.chunked(3)) { rowTiles ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowTiles.forEach { tile ->
                    WorkspaceCard(
                        tile = tile,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.navigate(tile.screen) }
                    )
                }
                repeat(3 - rowTiles.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        // Recent Projects
        item {
            SectionHeader(
                title = "My Projects (${projects.size})",
                action = {
                    OutlinedButton(onClick = { viewModel.navigate(StudioScreen.ProjectsExport) }) {
                        Text("Manage")
                    }
                }
            )
            Spacer(Modifier.height(10.dp))
            if (projects.isEmpty()) {
                StudioCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("No projects yet", style = MaterialTheme.typography.titleMedium)
                            Text("Tap New Project or generate a storyboard to begin.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = { showNewDialog = true }) { Text("Start") }
                    }
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(projects, key = { it.id }) { proj ->
                        ProjectMiniCard(
                            project = proj,
                            isActive = proj.id == activeProject?.id,
                            onClick = { viewModel.selectProject(proj.id) }
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showNewDialog) {
        NewProjectDialog(
            initialLanguage = prefs.defaultLanguage,
            onDismiss = { showNewDialog = false },
            onCreate = { title, desc, ratio, res, fps, style, lang ->
                viewModel.createProject(title, desc, ratio, res, fps, style, lang)
                showNewDialog = false
            }
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun WorkspaceCard(
    tile: WorkspaceTile,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(112.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("workspace_tile_${tile.title.lowercase().replace(" ", "_")}"),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(tile.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(tile.icon, contentDescription = tile.title, tint = tile.accent, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(
                    tile.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    tile.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProjectMiniCard(
    project: StudioProject,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(210.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) StudioViolet else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick),
        color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(project.aspectRatio, style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                if (isActive) {
                    Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = StudioSuccess, fontWeight = FontWeight.Bold)
                }
            }
            Text(project.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${project.style} • ${project.fps} FPS • ${project.language}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
