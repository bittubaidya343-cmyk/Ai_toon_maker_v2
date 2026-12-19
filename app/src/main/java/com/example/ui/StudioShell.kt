package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Api
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.ViewTimeline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.StudioScreen
import com.example.ui.auth.signOutFromStudio
import com.example.ui.screens.AiGeneratorScreen
import com.example.ui.screens.AudioStudioScreen
import com.example.ui.screens.CharacterStudioScreen
import com.example.ui.screens.FrameEditorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LipSyncStudioScreen
import com.example.ui.screens.ProjectsExportScreen
import com.example.ui.screens.RiggingStudioScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TimelineScreen
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioWarning

private data class NavEntry(val label: String, val icon: ImageVector, val screen: StudioScreen)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioShell(
    viewModel: StudioViewModel,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val screen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val saveIndicator by viewModel.saveIndicator.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val storageError by viewModel.storageError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showMenu by remember { mutableStateOf(false) }

    // Return to Home on system back from any secondary studio screen
    BackHandler(enabled = screen != StudioScreen.Home) {
        viewModel.navigateBack()
    }

    LaunchedEffect(banner, storageError) {
        val msg = banner ?: storageError
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val primaryNav = remember {
        listOf(
            NavEntry("Home", Icons.Rounded.Home, StudioScreen.Home),
            NavEntry("AI Lab", Icons.Rounded.AutoAwesome, StudioScreen.AiGenerator),
            NavEntry("Rig", Icons.Rounded.AccessibilityNew, StudioScreen.Rigging),
            NavEntry("Draw", Icons.Rounded.Brush, StudioScreen.FrameEditor),
            NavEntry("Timeline", Icons.Rounded.ViewTimeline, StudioScreen.Timeline)
        )
    }

    val allMenuEntries = remember {
        listOf(
            NavEntry("Characters", Icons.Rounded.PersonAdd, StudioScreen.Characters),
            NavEntry("Lip Sync", Icons.Rounded.RecordVoiceOver, StudioScreen.LipSync),
            NavEntry("Audio Studio", Icons.Rounded.GraphicEq, StudioScreen.AudioStudio),
            NavEntry("Projects & Export", Icons.Rounded.FolderCopy, StudioScreen.ProjectsExport),
            NavEntry("API & Settings", Icons.Rounded.Api, StudioScreen.Settings)
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    title = {
                        Column {
                            Text(
                                text = "ToonMaker AI Studio",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (saveIndicator == "Synced") StudioSuccess else StudioWarning)
                                )
                                Text(
                                    text = "${activeProject?.title ?: "No Active Project"} • $saveIndicator",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.navigate(StudioScreen.Settings) }) {
                            Icon(Icons.Rounded.Api, contentDescription = "API Connections", tint = StudioCyan)
                        }
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(Icons.Rounded.Menu, contentDescription = "All Studio Tools")
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                allMenuEntries.forEach { entry ->
                                    DropdownMenuItem(
                                        text = { Text(entry.label) },
                                        leadingIcon = { Icon(entry.icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showMenu = false
                                            viewModel.navigate(entry.screen)
                                        }
                                    )
                                }
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!isWide) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        primaryNav.forEach { item ->
                            val selected = screen == item.screen
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.navigate(item.screen) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWide) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        (primaryNav + allMenuEntries.take(4)).forEach { item ->
                            NavigationRailItem(
                                selected = screen == item.screen,
                                onClick = { viewModel.navigate(item.screen) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (screen) {
                        StudioScreen.Home -> HomeScreen(viewModel)
                        StudioScreen.AiGenerator -> AiGeneratorScreen(viewModel)
                        StudioScreen.Characters -> CharacterStudioScreen(viewModel)
                        StudioScreen.Rigging -> RiggingStudioScreen(viewModel)
                        StudioScreen.FrameEditor -> FrameEditorScreen(viewModel)
                        StudioScreen.LipSync -> LipSyncStudioScreen(viewModel)
                        StudioScreen.Timeline -> TimelineScreen(viewModel)
                        StudioScreen.AudioStudio -> AudioStudioScreen(viewModel)
                        StudioScreen.ProjectsExport -> ProjectsExportScreen(viewModel)
                        StudioScreen.Settings -> SettingsScreen(
                            viewModel = viewModel,
                            userEmail = userEmail,
                            onSignOut = { signOutFromStudio(credentialManager, scope) }
                        )
                    }
                }
            }
        }
    }
}
