package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Api
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ProviderCategory
import com.example.data.ProviderStatus
import com.example.data.SUPPORTED_LANGUAGES
import com.example.ui.StudioViewModel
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
fun SettingsScreen(
    viewModel: StudioViewModel,
    userEmail: String,
    onSignOut: () -> Unit
) {
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val geminiStatus by viewModel.geminiConnectionStatus.collectAsStateWithLifecycle()

    var selectedCategory by remember { mutableStateOf(ProviderCategory.VIDEO) }
    var providerName by remember { mutableStateOf("") }
    var endpointUrl by remember { mutableStateOf("") }
    var modelName by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "API Connections & Settings",
                subtitle = "Keys stay private on-device • Never synced to cloud",
                icon = Icons.Rounded.Api
            )
        }

        // Built-in Firebase AI Logic (Gemini) Card
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StudioSuccess, modifier = Modifier.size(20.dp))
                            Text("Firebase AI Logic (Gemini)", style = MaterialTheme.typography.titleMedium)
                        }
                        Text("NO KEY NEEDED", style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                    }
                    Text("Text/Story: gemini-4-hydrogen (+ gemini-3.5-flash-lite failover)\nImage Assets: gemini-nano-banana-2.1 (Blaze plan for images)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Status: $geminiStatus", style = MaterialTheme.typography.labelMedium, color = if (geminiStatus.startsWith("Connected")) StudioSuccess else if (geminiStatus.startsWith("Error")) StudioError else StudioWarning)
                    Button(
                        onClick = viewModel::testGeminiConnection,
                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                        modifier = Modifier.testTag("test_gemini_button")
                    ) {
                        Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Test Gemini Connection")
                    }
                }
            }
        }

        // Add External Provider Form
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(18.dp))
                        Text("Add External Provider", style = MaterialTheme.typography.titleMedium)
                    }
                    Text("Optional endpoints for external Image, Video (Veo/Runway/Kling), Speech, or Audio APIs. Secret keys are saved ONLY in Android MODE_PRIVATE storage on this device.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    SelectableChipRow("Category", ProviderCategory.entries.map { it.name }, selectedCategory.name) {
                        selectedCategory = ProviderCategory.fromRaw(it)
                    }
                    OutlinedTextField(
                        value = providerName,
                        onValueChange = { providerName = it },
                        label = { Text("Provider Name") },
                        placeholder = { Text("e.g., Runway Video API") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = endpointUrl,
                        onValueChange = { endpointUrl = it },
                        label = { Text("HTTPS Endpoint URL") },
                        placeholder = { Text("https://api.example.com/v1/health") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = modelName,
                        onValueChange = { modelName = it },
                        label = { Text("Model ID (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key (stored on-device only)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (providerName.isNotBlank()) {
                                viewModel.saveProviderConfig(selectedCategory, providerName, endpointUrl, modelName, apiKey)
                                providerName = ""; endpointUrl = ""; modelName = ""; apiKey = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_provider_button")
                    ) {
                        Text("Save Provider Configuration")
                    }
                }
            }
        }

        // Configured Providers List
        if (providers.isNotEmpty()) {
            item { Text("Configured External Providers (${providers.size})", style = MaterialTheme.typography.titleMedium) }
            items(providers, key = { it.id }) { p ->
                val statusEnum = ProviderStatus.fromRaw(p.status)
                val statusColor = when (statusEnum) {
                    ProviderStatus.CONNECTED -> StudioSuccess
                    ProviderStatus.ERROR -> StudioError
                    else -> StudioWarning
                }
                val hasLocalKey = viewModel.keyVault.hasApiKey(p.id)
                StudioCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${p.providerName} (${p.category})", style = MaterialTheme.typography.titleSmall)
                                Text(p.endpointUrl.ifBlank { "No endpoint URL set" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { viewModel.deleteProvider(p.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove provider", tint = StudioError)
                            }
                        }
                        Text("${statusEnum.label} • Key on device: ${if (hasLocalKey) "Yes" else "No"}", style = MaterialTheme.typography.labelSmall, color = statusColor)
                        if (p.lastCheckedNote.isNotBlank()) {
                            Text(p.lastCheckedNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { viewModel.testExternalProvider(p) }) {
                            Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Test Endpoint")
                        }
                    }
                }
            }
        }

        // Studio Preferences (DataStore)
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(18.dp))
                        Text("Studio Preferences", style = MaterialTheme.typography.titleMedium)
                    }
                    SelectableChipRow("Default Language", SUPPORTED_LANGUAGES, prefs.defaultLanguage) {
                        viewModel.updatePreferences(prefs.copy(defaultLanguage = it))
                    }
                    Text("Default FPS: ${prefs.defaultFps}", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = prefs.defaultFps.toFloat(),
                        onValueChange = { viewModel.updatePreferences(prefs.copy(defaultFps = it.toInt())) },
                        valueRange = 6f..60f
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Auto-Save Projects", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = prefs.autoSave, onCheckedChange = { viewModel.updatePreferences(prefs.copy(autoSave = it)) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Snap Timeline to Grid", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = prefs.snapToGrid, onCheckedChange = { viewModel.updatePreferences(prefs.copy(snapToGrid = it)) })
                    }
                }
            }
        }

        // Account Sign Out
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Signed in account", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(userEmail.ifBlank { "Google Account" }, style = MaterialTheme.typography.titleSmall)
                    }
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
                        Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
