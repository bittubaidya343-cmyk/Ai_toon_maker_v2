package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Gif
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SUPPORTED_ASPECT_RATIOS
import com.example.data.SUPPORTED_RESOLUTIONS
import com.example.data.StudioProject
import com.example.ui.StudioViewModel
import com.example.ui.components.NewProjectDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.SelectableChipRow
import com.example.ui.components.StudioCard
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.StudioWarning

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectsExportScreen(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val frames by viewModel.projectFrames.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    var showNewDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<StudioProject?>(null) }
    var renameText by remember { mutableStateOf("") }
    var exportRatio by remember { mutableStateOf(activeProject?.aspectRatio ?: "16:9") }
    var exportRes by remember { mutableStateOf(activeProject?.resolution ?: "1080p") }
    var exportFps by remember { mutableFloatStateOf((activeProject?.fps ?: 12).coerceIn(6, 30).toFloat()) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { json ->
                viewModel.importProjectJson(json)
            }
        }
    }

    val (gifW, gifH) = when (exportRatio) {
        "9:16" -> 216 to 384
        "1:1" -> 320 to 320
        "4:3" -> 360 to 270
        else -> 384 to 216
    }

    val (pngW, pngH) = when (exportRes) {
        "4K" -> 1920 to 1080
        "1080p" -> 1280 to 720
        else -> 854 to 480
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Projects & Export",
                subtitle = "Cloud sync, JSON backup, GIF & PNG sequence",
                icon = Icons.Rounded.FolderCopy,
                action = {
                    Button(
                        onClick = { showNewDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                        modifier = Modifier.testTag("projects_new_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            )
        }

        // Export Studio Card
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Export Active Animation", style = MaterialTheme.typography.titleMedium)
                    Text("Frames ready to render: ${frames.size.coerceAtLeast(1)} • Project: ${activeProject?.title ?: "None"}", style = MaterialTheme.typography.bodySmall, color = StudioCyan)
                    SelectableChipRow("Aspect Ratio", SUPPORTED_ASPECT_RATIOS, exportRatio) { exportRatio = it }
                    SelectableChipRow("PNG Resolution", SUPPORTED_RESOLUTIONS, exportRes) { exportRes = it }
                    Text("GIF Frame Rate: ${exportFps.toInt()} FPS", style = MaterialTheme.typography.labelMedium)
                    androidx.compose.material3.Slider(value = exportFps, onValueChange = { exportFps = it }, valueRange = 6f..30f)

                    if (isExporting) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Rendering export package...", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.exportGif(context, exportFps.toInt(), gifW, gifH) },
                            enabled = !isExporting && activeProject != null,
                            modifier = Modifier.testTag("export_gif_button")
                        ) {
                            Icon(Icons.Rounded.Gif, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export GIF")
                        }
                        OutlinedButton(
                            onClick = { viewModel.exportPngZip(context, pngW, pngH) },
                            enabled = !isExporting && activeProject != null,
                            modifier = Modifier.testTag("export_png_zip_button")
                        ) {
                            Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PNG ZIP")
                        }
                        OutlinedButton(
                            onClick = { viewModel.exportProjectJsonFile(context) },
                            enabled = !isExporting && activeProject != null
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export JSON")
                        }
                        OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import JSON")
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Format support: Animated GIF89a, PNG Image Sequence (.zip), and complete Project JSON render locally on-device with zero external fees. Direct cloud MP4 video encoding requires connecting an external Video API / render server in API Connections.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioWarning,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        item {
            Text("My Projects (${projects.size})", style = MaterialTheme.typography.titleMedium)
        }

        items(projects, key = { it.id }) { proj ->
            val isActive = proj.id == activeProject?.id
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(if (isActive) 1.5.dp else 1.dp, if (isActive) StudioViolet else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    .clickable { viewModel.selectProject(proj.id) }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(proj.title, style = MaterialTheme.typography.titleMedium)
                            if (isActive) {
                                Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = StudioSuccess)
                            }
                        }
                        Text("${proj.aspectRatio} • ${proj.resolution} • ${proj.fps} FPS • ${proj.style} • ${proj.language}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row {
                        IconButton(onClick = { renameTarget = proj; renameText = proj.title }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Rename", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { viewModel.duplicateProject(proj) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { viewModel.deleteProject(proj.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = StudioError, modifier = Modifier.size(18.dp))
                        }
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

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("New Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    renameTarget?.let { viewModel.updateProject(it.copy(title = renameText)) }
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }
}
