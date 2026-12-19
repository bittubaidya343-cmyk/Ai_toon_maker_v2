package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ToonAiService
import com.example.data.AiTaskState
import com.example.data.DrawingFrame
import com.example.data.LocalProviderKeyVault
import com.example.data.ProviderCategory
import com.example.data.ProviderConnection
import com.example.data.ProviderStatus
import com.example.data.RigDefaults
import com.example.data.RigKeyframe
import com.example.data.StudioCharacter
import com.example.data.StudioPreferences
import com.example.data.StudioPreferencesStore
import com.example.data.StudioProject
import com.example.data.StudioRepository
import com.example.data.StudioScene
import com.example.data.StudioScreen
import com.example.data.TimelineClip
import com.example.data.TrackType
import com.example.data.VisemeEvent
import com.example.export.GifAndExportEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

private const val TAG = "StudioViewModel"

class StudioViewModel(
    private val repository: StudioRepository,
    private val prefsStore: StudioPreferencesStore,
    val keyVault: LocalProviderKeyVault,
    private val aiService: ToonAiService = ToonAiService(),
    val currentUserId: String
) : ViewModel() {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val _currentScreen = MutableStateFlow<StudioScreen>(StudioScreen.Home)
    val currentScreen: StateFlow<StudioScreen> = _currentScreen.asStateFlow()

    private val _activeProjectId = MutableStateFlow<String?>(null)
    val activeProjectId: StateFlow<String?> = _activeProjectId.asStateFlow()

    private val _selectedCharacterId = MutableStateFlow<String?>(null)
    val selectedCharacterId: StateFlow<String?> = _selectedCharacterId.asStateFlow()

    private val _selectedSceneId = MutableStateFlow<String?>(null)
    val selectedSceneId: StateFlow<String?> = _selectedSceneId.asStateFlow()

    private val _aiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiState: StateFlow<AiTaskState> = _aiState.asStateFlow()

    private val _lastGeneratedBitmap = MutableStateFlow<Bitmap?>(null)
    val lastGeneratedBitmap: StateFlow<Bitmap?> = _lastGeneratedBitmap.asStateFlow()

    private val _lastVideoSpec = MutableStateFlow<String>("")
    val lastVideoSpec: StateFlow<String> = _lastVideoSpec.asStateFlow()

    private val _lastInBetweenTip = MutableStateFlow<String>("")
    val lastInBetweenTip: StateFlow<String> = _lastInBetweenTip.asStateFlow()

    private val _quickPromptDraft = MutableStateFlow("")
    val quickPromptDraft: StateFlow<String> = _quickPromptDraft.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _saveIndicator = MutableStateFlow("Synced")
    val saveIndicator: StateFlow<String> = _saveIndicator.asStateFlow()

    private val _geminiConnectionStatus = MutableStateFlow("Not Tested")
    val geminiConnectionStatus: StateFlow<String> = _geminiConnectionStatus.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _rigMotionOverride = MutableStateFlow<Pair<String, List<RigKeyframe>>?>(null)
    val rigMotionOverride: StateFlow<Pair<String, List<RigKeyframe>>?> = _rigMotionOverride.asStateFlow()

    private val _storageError = MutableStateFlow<String?>(null)
    val storageError: StateFlow<String?> = _storageError.asStateFlow()

    private var activeAiJob: Job? = null

    private fun <T> safeFlow(flow: kotlinx.coroutines.flow.Flow<List<T>>, label: String): StateFlow<List<T>> =
        flow.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val msg = (fsError ?: error).message ?: "Failed to load $label"
            Log.w(TAG, "Stream error on $label: $msg", fsError ?: error)
            _storageError.value = msg
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val projects: StateFlow<List<StudioProject>> = safeFlow(repository.observeProjects(), "projects")
    val allCharacters: StateFlow<List<StudioCharacter>> = safeFlow(repository.observeCharacters(), "characters")
    val allScenes: StateFlow<List<StudioScene>> = safeFlow(repository.observeScenes(), "scenes")
    val allFrames: StateFlow<List<DrawingFrame>> = safeFlow(repository.observeFrames(), "frames")
    val allClips: StateFlow<List<TimelineClip>> = safeFlow(repository.observeClips(), "clips")
    val providers: StateFlow<List<ProviderConnection>> = safeFlow(repository.observeProviders(), "providers")

    val preferences: StateFlow<StudioPreferences> = prefsStore.preferences
        .catch { emit(StudioPreferences()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StudioPreferences())

    val activeProject: StateFlow<StudioProject?> = combine(projects, activeProjectId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.maxByOrNull { it.updatedAt?.seconds ?: 0L }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val projectCharacters: StateFlow<List<StudioCharacter>> = combine(allCharacters, activeProject) { chars, proj ->
        val pid = proj?.id ?: return@combine emptyList()
        chars.filter { it.projectId == pid }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val projectScenes: StateFlow<List<StudioScene>> = combine(allScenes, activeProject) { scenes, proj ->
        val pid = proj?.id ?: return@combine emptyList()
        scenes.filter { it.projectId == pid }.sortedBy { it.orderIndex }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val projectFrames: StateFlow<List<DrawingFrame>> = combine(allFrames, activeProject) { frames, proj ->
        val pid = proj?.id ?: return@combine emptyList()
        frames.filter { it.projectId == pid }.sortedBy { it.frameIndex }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val projectClips: StateFlow<List<TimelineClip>> = combine(allClips, activeProject) { clips, proj ->
        val pid = proj?.id ?: return@combine emptyList()
        clips.filter { it.projectId == pid }.sortedBy { it.startSec }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun navigate(screen: StudioScreen) {
        _currentScreen.value = screen
    }

    fun navigateBack() {
        _currentScreen.value = StudioScreen.Home
    }

    fun selectProject(projectId: String) {
        _activeProjectId.value = projectId
        _selectedCharacterId.value = null
        _selectedSceneId.value = null
    }

    fun selectCharacter(characterId: String?) {
        _selectedCharacterId.value = characterId
    }

    fun selectScene(sceneId: String?) {
        _selectedSceneId.value = sceneId
    }

    fun setQuickPrompt(text: String) {
        _quickPromptDraft.value = text
    }

    fun clearBanner() {
        _statusBanner.value = null
        _storageError.value = null
    }

    fun clearAiState() {
        _aiState.value = AiTaskState.Idle
    }

    fun cancelAiJob() {
        activeAiJob?.cancel()
        activeAiJob = null
        _aiState.value = AiTaskState.Idle
        _statusBanner.value = "Generation cancelled."
    }

    fun ensureProjectAndRun(onReady: (StudioProject) -> Unit) {
        val current = activeProject.value
        if (current != null) {
            onReady(current)
            return
        }
        viewModelScope.launch {
            val prefs = preferences.value
            val created = StudioProject(
                title = "My First Animation",
                description = "Created in ToonMaker AI Studio",
                fps = prefs.defaultFps,
                language = prefs.defaultLanguage
            )
            repository.createProject(created)
                .onSuccess { id ->
                    _activeProjectId.value = id
                    onReady(created.copy(id = id))
                }
                .onFailure { _statusBanner.value = "Failed to create project: ${it.message}" }
        }
    }

    fun createProject(
        title: String,
        description: String = "",
        aspectRatio: String = "16:9",
        resolution: String = "1080p",
        fps: Int = 24,
        style: String = "2D Cel",
        language: String = "English",
        durationSec: Double = 30.0
    ) {
        viewModelScope.launch {
            _saveIndicator.value = "Saving..."
            val project = StudioProject(
                title = title,
                description = description,
                aspectRatio = aspectRatio,
                resolution = resolution,
                fps = fps,
                style = style,
                language = language,
                durationSec = durationSec
            )
            repository.createProject(project)
                .onSuccess { id ->
                    _activeProjectId.value = id
                    _saveIndicator.value = "Synced"
                    _statusBanner.value = "Created \"$title\""
                }
                .onFailure {
                    _saveIndicator.value = "Error"
                    _statusBanner.value = it.message ?: "Failed to create project"
                }
        }
    }

    fun updateProject(project: StudioProject) {
        viewModelScope.launch {
            _saveIndicator.value = "Saving..."
            repository.updateProject(project)
                .onSuccess { _saveIndicator.value = "Synced" }
                .onFailure {
                    _saveIndicator.value = "Error"
                    _statusBanner.value = it.message ?: "Failed to update project"
                }
        }
    }

    fun duplicateProject(source: StudioProject) {
        viewModelScope.launch {
            val copy = source.copy(id = "", title = "${source.title} (Copy)".take(120))
            repository.createProject(copy)
                .onSuccess { newId ->
                    _activeProjectId.value = newId
                    _statusBanner.value = "Duplicated project \"${source.title}\""
                }
                .onFailure { _statusBanner.value = it.message ?: "Failed to duplicate project" }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
                .onSuccess {
                    if (_activeProjectId.value == projectId) _activeProjectId.value = null
                    _statusBanner.value = "Project deleted."
                }
                .onFailure { _statusBanner.value = it.message ?: "Delete failed" }
        }
    }

    // --- AI Actions ---

    fun testGeminiConnection() {
        viewModelScope.launch {
            _geminiConnectionStatus.value = "Testing..."
            aiService.testConnection()
                .onSuccess { _geminiConnectionStatus.value = "Connected ($it)" }
                .onFailure { _geminiConnectionStatus.value = "Error: ${it.localizedMessage ?: "Failed"}" }
        }
    }

    fun generateStoryboard(
        prompt: String,
        negativePrompt: String,
        style: String,
        language: String,
        sceneCount: Int,
        aspectRatio: String
    ) {
        if (prompt.isBlank()) {
            _aiState.value = AiTaskState.Error("Please enter a story prompt first.")
            return
        }
        ensureProjectAndRun { project ->
            activeAiJob?.cancel()
            activeAiJob = viewModelScope.launch {
                _aiState.value = AiTaskState.Running("Generating $sceneCount-shot storyboard in $language...")
                val existingCount = projectScenes.value.size
                aiService.generateStoryboard(
                    prompt = prompt,
                    negativePrompt = negativePrompt,
                    style = style,
                    language = language,
                    sceneCount = sceneCount,
                    aspectRatio = aspectRatio,
                    projectId = project.id,
                    existingOrderOffset = existingCount,
                    onStream = { partial ->
                        _aiState.value = AiTaskState.Running("Streaming storyboard...", partial.takeLast(240))
                    }
                ).onSuccess { scenes ->
                    var saved = 0
                    for (scene in scenes) {
                        val res = repository.saveScene(scene)
                        if (res.isSuccess) {
                            saved++
                            // Also add matching timeline clip for immediate timeline sync
                            repository.saveClip(
                                TimelineClip(
                                    projectId = project.id,
                                    trackType = TrackType.CHARACTER.name,
                                    label = scene.title,
                                    startSec = (existingCount + saved - 1) * 4.0,
                                    durationSec = scene.durationSec,
                                    colorHex = TrackType.CHARACTER.hex
                                )
                            )
                        }
                    }
                    _aiState.value = AiTaskState.Success("Storyboard", "Created $saved scenes & synced timeline clips.")
                }.onFailure { err ->
                    _aiState.value = AiTaskState.Error(err.localizedMessage ?: "Storyboard generation failed.")
                }
            }
        }
    }

    fun generateCharacter(prompt: String, style: String, language: String) {
        if (prompt.isBlank()) {
            _aiState.value = AiTaskState.Error("Describe your character first.")
            return
        }
        ensureProjectAndRun { project ->
            activeAiJob?.cancel()
            activeAiJob = viewModelScope.launch {
                _aiState.value = AiTaskState.Running("Designing character turnaround & rig blueprint...")
                aiService.generateCharacterBlueprint(
                    prompt = prompt,
                    style = style,
                    language = language,
                    projectId = project.id,
                    onStream = { partial ->
                        _aiState.value = AiTaskState.Running("Building character sheet...", partial.takeLast(220))
                    }
                ).onSuccess { character ->
                    repository.saveCharacter(character)
                        .onSuccess { id ->
                            _selectedCharacterId.value = id
                            _aiState.value = AiTaskState.Success("Character", "Saved \"${character.name}\" with 12-bone rig.")
                        }
                        .onFailure { _aiState.value = AiTaskState.Error(it.message ?: "Failed saving character.") }
                }.onFailure {
                    _aiState.value = AiTaskState.Error(it.localizedMessage ?: "Character generation failed.")
                }
            }
        }
    }

    fun generateImageAsset(
        context: Context,
        prompt: String,
        negativePrompt: String,
        style: String,
        aspectRatio: String,
        resolution: String,
        transparentHint: Boolean,
        attachToCharacterId: String? = null,
        attachToSceneId: String? = null
    ) {
        if (prompt.isBlank()) {
            _aiState.value = AiTaskState.Error("Enter an image prompt first.")
            return
        }
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _aiState.value = AiTaskState.Running("Generating image with gemini-nano-banana-2.1 (30–60s)...")
            aiService.generateAssetImage(
                context = context,
                prompt = prompt,
                negativePrompt = negativePrompt,
                style = style,
                aspectRatioStr = aspectRatio,
                resolutionStr = resolution,
                transparentBgHint = transparentHint,
                filePrefix = if (attachToCharacterId != null) "char" else "scene"
            ).onSuccess { (bmp, path) ->
                _lastGeneratedBitmap.value = bmp
                if (attachToCharacterId != null) {
                    projectCharacters.value.firstOrNull { it.id == attachToCharacterId }?.let { c ->
                        repository.saveCharacter(c.copy(localImagePath = path))
                    }
                }
                if (attachToSceneId != null) {
                    projectScenes.value.firstOrNull { it.id == attachToSceneId }?.let { s ->
                        repository.saveScene(s.copy(localImagePath = path))
                    }
                }
                _aiState.value = AiTaskState.Success("AI Image", "Generated & saved locally at $resolution.")
            }.onFailure {
                _aiState.value = AiTaskState.Error(it.localizedMessage ?: "Image generation failed.")
            }
        }
    }

    fun generateVideoShotSpec(
        prompt: String,
        style: String,
        aspectRatio: String,
        durationSec: Double,
        language: String
    ) {
        if (prompt.isBlank()) {
            _aiState.value = AiTaskState.Error("Enter a video shot prompt first.")
            return
        }
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _aiState.value = AiTaskState.Running("Building video generation spec & camera plan...")
            aiService.generateVideoSpec(
                prompt = prompt,
                style = style,
                aspectRatio = aspectRatio,
                durationSec = durationSec,
                language = language,
                onStream = { partial ->
                    _lastVideoSpec.value = partial
                    _aiState.value = AiTaskState.Running("Drafting video spec...", partial.takeLast(160))
                }
            ).onSuccess { spec ->
                _lastVideoSpec.value = spec
                _aiState.value = AiTaskState.Success("Video Spec", "Ready for connected external Video API.")
            }.onFailure {
                _aiState.value = AiTaskState.Error(it.localizedMessage ?: "Video spec failed.")
            }
        }
    }

    fun generateRigMotion(prompt: String) {
        if (prompt.isBlank()) {
            _aiState.value = AiTaskState.Error("Enter an action prompt (e.g., happy wave and hop).")
            return
        }
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _aiState.value = AiTaskState.Running("Generating skeletal keyframes...")
            aiService.generateRigMotion(prompt) { partial ->
                _aiState.value = AiTaskState.Running("Solving motion curve...", partial.takeLast(140))
            }.onSuccess { (name, keyframes) ->
                _rigMotionOverride.value = name to keyframes
                _aiState.value = AiTaskState.Success("Auto Animation", "Applied \"$name\" (${keyframes.size} keyframes).")
            }.onFailure {
                _aiState.value = AiTaskState.Error(it.localizedMessage ?: "Auto animation failed.")
            }
        }
    }

    fun analyzeLipSync(
        dialogue: String,
        language: String,
        durationSec: Double,
        onResult: (List<VisemeEvent>) -> Unit
    ) {
        if (dialogue.isBlank()) {
            _aiState.value = AiTaskState.Error("Enter dialogue text to analyze.")
            return
        }
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _aiState.value = AiTaskState.Running("Mapping $language phonemes to visemes...")
            aiService.analyzeLipSync(dialogue, language, durationSec) { partial ->
                _aiState.value = AiTaskState.Running("Analyzing speech timing...", partial.takeLast(140))
            }.onSuccess { events ->
                onResult(events)
                _aiState.value = AiTaskState.Success("Lip Sync", "Mapped ${events.size} viseme cues.")
            }.onFailure {
                _aiState.value = AiTaskState.Error(it.localizedMessage ?: "Lip-sync analysis failed.")
            }
        }
    }

    fun requestInBetweenTip(frameIndex: Int, currentStrokes: Int, nextStrokes: Int, note: String) {
        viewModelScope.launch {
            _aiState.value = AiTaskState.Running("Analyzing motion arcs for in-between...")
            aiService.generateInBetweenGuidance(frameIndex, currentStrokes, nextStrokes, note)
                .onSuccess { tip ->
                    _lastInBetweenTip.value = tip
                    _aiState.value = AiTaskState.Success("In-Between", "Guidance ready.")
                }
                .onFailure { _aiState.value = AiTaskState.Error(it.localizedMessage ?: "Failed.") }
        }
    }

    // --- CRUD Mutations ---

    fun saveCharacter(character: StudioCharacter) {
        viewModelScope.launch {
            _saveIndicator.value = "Saving..."
            repository.saveCharacter(character)
                .onSuccess { id ->
                    _selectedCharacterId.value = id
                    _saveIndicator.value = "Synced"
                }
                .onFailure { _statusBanner.value = it.message ?: "Failed to save character" }
        }
    }

    fun deleteCharacter(id: String) {
        viewModelScope.launch { repository.deleteCharacter(id) }
    }

    fun saveScene(scene: StudioScene) {
        viewModelScope.launch {
            _saveIndicator.value = "Saving..."
            repository.saveScene(scene)
                .onSuccess { _saveIndicator.value = "Synced" }
                .onFailure { _statusBanner.value = it.message ?: "Failed to save scene" }
        }
    }

    fun deleteScene(id: String) {
        viewModelScope.launch { repository.deleteScene(id) }
    }

    fun saveFrame(frame: DrawingFrame) {
        viewModelScope.launch {
            _saveIndicator.value = "Saving..."
            repository.saveFrame(frame)
                .onSuccess { _saveIndicator.value = "Synced" }
                .onFailure { _statusBanner.value = it.message ?: "Failed to save frame" }
        }
    }

    fun deleteFrame(id: String) {
        viewModelScope.launch { repository.deleteFrame(id) }
    }

    fun saveClip(clip: TimelineClip) {
        viewModelScope.launch {
            _saveIndicator.value = "Saving..."
            repository.saveClip(clip)
                .onSuccess { _saveIndicator.value = "Synced" }
                .onFailure { _statusBanner.value = it.message ?: "Failed to save clip" }
        }
    }

    fun deleteClip(id: String) {
        viewModelScope.launch { repository.deleteClip(id) }
    }

    fun updatePreferences(prefs: StudioPreferences) {
        viewModelScope.launch { prefsStore.update(prefs) }
    }

    fun saveProviderConfig(
        category: ProviderCategory,
        providerName: String,
        endpointUrl: String,
        modelName: String,
        apiKey: String
    ) {
        viewModelScope.launch {
            val id = "${category.name.lowercase()}_${providerName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(40)}"
            keyVault.saveApiKey(id, apiKey)
            val status = when {
                endpointUrl.isBlank() -> ProviderStatus.NOT_CONFIGURED
                apiKey.isBlank() -> ProviderStatus.REQUIRES_KEY
                else -> ProviderStatus.NOT_CONFIGURED
            }
            val meta = ProviderConnection(
                id = id,
                category = category.name,
                providerName = providerName,
                endpointUrl = endpointUrl,
                modelName = modelName,
                status = status.name,
                lastCheckedNote = if (status == ProviderStatus.REQUIRES_KEY) "Saved URL. Add API key to test." else "Saved locally; tap Test to verify endpoint."
            )
            repository.saveProviderMeta(meta)
                .onSuccess { _statusBanner.value = "Saved provider \"$providerName\" (key stored strictly on-device)." }
                .onFailure { _statusBanner.value = it.message ?: "Failed saving provider metadata." }
        }
    }

    fun testExternalProvider(provider: ProviderConnection) {
        viewModelScope.launch {
            val key = keyVault.getApiKey(provider.id)
            if (provider.endpointUrl.isBlank() || !provider.endpointUrl.startsWith("https://")) {
                repository.saveProviderMeta(
                    provider.copy(
                        status = ProviderStatus.ERROR.name,
                        lastCheckedNote = "Provide a valid https:// endpoint URL."
                    )
                )
                return@launch
            }
            if (key.isBlank()) {
                repository.saveProviderMeta(
                    provider.copy(
                        status = ProviderStatus.REQUIRES_KEY.name,
                        lastCheckedNote = "No API key saved in device vault."
                    )
                )
                return@launch
            }
            val resultNote = withContext(Dispatchers.IO) {
                try {
                    val req = Request.Builder()
                        .url(provider.endpointUrl)
                        .header("Authorization", "Bearer $key")
                        .get()
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            ProviderStatus.CONNECTED to "HTTP ${resp.code} reachable"
                        } else {
                            ProviderStatus.ERROR to "HTTP ${resp.code}: ${resp.message.take(100)}"
                        }
                    }
                } catch (e: Exception) {
                    ProviderStatus.ERROR to (e.localizedMessage ?: "Network check failed").take(140)
                }
            }
            repository.saveProviderMeta(
                provider.copy(
                    status = resultNote.first.name,
                    lastCheckedNote = resultNote.second
                )
            )
        }
    }

    fun deleteProvider(providerId: String) {
        viewModelScope.launch {
            keyVault.removeApiKey(providerId)
            repository.deleteProvider(providerId)
        }
    }

    // --- Export & Import ---

    fun exportGif(context: Context, fps: Int, width: Int, height: Int) {
        val project = activeProject.value ?: run {
            _statusBanner.value = "Create or select a project first."
            return
        }
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val file = withContext(Dispatchers.IO) {
                    GifAndExportEngine.exportAnimatedGif(context, project.title, projectFrames.value, fps, width, height)
                }
                GifAndExportEngine.shareFile(context, file, "image/gif")
                _statusBanner.value = "Exported animated GIF (${file.length() / 1024} KB)."
            } catch (e: Exception) {
                _statusBanner.value = "GIF export failed: ${e.localizedMessage}"
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun exportPngZip(context: Context, width: Int, height: Int) {
        val project = activeProject.value ?: run {
            _statusBanner.value = "Create or select a project first."
            return
        }
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val file = withContext(Dispatchers.IO) {
                    GifAndExportEngine.exportPngSequenceZip(context, project.title, projectFrames.value, width, height)
                }
                GifAndExportEngine.shareFile(context, file, "application/zip")
                _statusBanner.value = "Exported PNG sequence ZIP (${file.length() / 1024} KB)."
            } catch (e: Exception) {
                _statusBanner.value = "ZIP export failed: ${e.localizedMessage}"
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun exportProjectJsonFile(context: Context) {
        val project = activeProject.value ?: run {
            _statusBanner.value = "Create or select a project first."
            return
        }
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val file: File = withContext(Dispatchers.IO) {
                    GifAndExportEngine.exportProjectJson(
                        context,
                        project,
                        projectCharacters.value,
                        projectScenes.value,
                        projectFrames.value,
                        projectClips.value
                    )
                }
                GifAndExportEngine.shareFile(context, file, "application/json")
                _statusBanner.value = "Exported project JSON (${file.length() / 1024} KB)."
            } catch (e: Exception) {
                _statusBanner.value = "Project export failed: ${e.localizedMessage}"
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun importProjectJson(jsonText: String) {
        viewModelScope.launch {
            try {
                val root = JSONObject(jsonText)
                val pObj = root.getJSONObject("project")
                val proj = StudioProject(
                    title = pObj.optString("title", "Imported Project"),
                    description = pObj.optString("description", ""),
                    aspectRatio = pObj.optString("aspectRatio", "16:9"),
                    resolution = pObj.optString("resolution", "1080p"),
                    fps = pObj.optInt("fps", 24),
                    style = pObj.optString("style", "2D Cel"),
                    language = pObj.optString("language", "English"),
                    durationSec = pObj.optDouble("durationSec", 30.0),
                    negativePrompt = pObj.optString("negativePrompt", "")
                )
                val newId = repository.createProject(proj).getOrThrow()
                root.optJSONArray("characters")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val c = arr.getJSONObject(i)
                        repository.saveCharacter(
                            StudioCharacter(
                                projectId = newId,
                                name = c.optString("name", "Char ${i + 1}"),
                                prompt = c.optString("prompt", ""),
                                style = c.optString("style", proj.style),
                                appearanceNotes = c.optString("appearanceNotes", ""),
                                colorHex = c.optString("colorHex", "#8B5CF6"),
                                rigBonesJson = c.optString("rigBonesJson", "")
                            )
                        )
                    }
                }
                root.optJSONArray("scenes")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val s = arr.getJSONObject(i)
                        repository.saveScene(
                            StudioScene(
                                projectId = newId,
                                orderIndex = s.optInt("orderIndex", i),
                                title = s.optString("title", "Scene ${i + 1}"),
                                prompt = s.optString("prompt", ""),
                                dialogue = s.optString("dialogue", ""),
                                cameraDirection = s.optString("cameraDirection", "Medium Shot"),
                                characterAction = s.optString("characterAction", ""),
                                actionPreset = s.optString("actionPreset", "IDLE"),
                                durationSec = s.optDouble("durationSec", 4.0),
                                transition = s.optString("transition", "Cut"),
                                blendMode = s.optString("blendMode", "Normal"),
                                parallaxDepth = s.optDouble("parallaxDepth", 0.5),
                                filterPreset = s.optString("filterPreset", "None"),
                                keyframesJson = s.optString("keyframesJson", "[]"),
                                visemesJson = s.optString("visemesJson", "[]")
                            )
                        )
                    }
                }
                root.optJSONArray("frames")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val f = arr.getJSONObject(i)
                        repository.saveFrame(
                            DrawingFrame(
                                projectId = newId,
                                frameIndex = f.optInt("frameIndex", i),
                                strokesJson = f.optString("strokesJson", "[]"),
                                layerMetaJson = f.optString("layerMetaJson", "[]"),
                                keyframe = f.optBoolean("keyframe", true)
                            )
                        )
                    }
                }
                root.optJSONArray("clips")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val cl = arr.getJSONObject(i)
                        repository.saveClip(
                            TimelineClip(
                                projectId = newId,
                                trackType = cl.optString("trackType", "CHARACTER"),
                                label = cl.optString("label", "Clip ${i + 1}"),
                                startSec = cl.optDouble("startSec", 0.0),
                                durationSec = cl.optDouble("durationSec", 3.0),
                                locked = cl.optBoolean("locked", false),
                                muted = cl.optBoolean("muted", false),
                                volume = cl.optDouble("volume", 1.0),
                                colorHex = cl.optString("colorHex", "#8B5CF6"),
                                transcript = cl.optString("transcript", ""),
                                voiceLanguage = cl.optString("voiceLanguage", "English"),
                                effectPreset = cl.optString("effectPreset", "None")
                            )
                        )
                    }
                }
                _activeProjectId.value = newId
                _statusBanner.value = "Imported project \"${proj.title}\"!"
            } catch (e: Exception) {
                _statusBanner.value = "Invalid project file: ${e.localizedMessage}"
            }
        }
    }
}
