package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class StudioProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Untitled Animation",
    val description: String = "",
    val aspectRatio: String = "16:9",
    val resolution: String = "1080p",
    val fps: Int = 24,
    val style: String = "2D Cel",
    val language: String = "English",
    val durationSec: Double = 30.0,
    val negativePrompt: String = "blurry, deformed, watermark, text artifacts",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioCharacter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val name: String = "",
    val prompt: String = "",
    val style: String = "2D Cel",
    val language: String = "English",
    val appearanceNotes: String = "",
    val expressions: List<String> = emptyList(),
    val views: List<String> = listOf("Front", "Side", "Back"),
    val bodyParts: List<String> = listOf("Head", "Torso", "Arms", "Hands", "Legs", "Feet"),
    val rigBonesJson: String = "",
    val localImagePath: String? = null,
    val colorHex: String = "#8B5CF6",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioScene(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val orderIndex: Int = 0,
    val title: String = "",
    val prompt: String = "",
    val dialogue: String = "",
    val cameraDirection: String = "Static Medium Shot",
    val characterAction: String = "",
    val actionPreset: String = "IDLE",
    val durationSec: Double = 4.0,
    val transition: String = "Cut",
    val blendMode: String = "Normal",
    val parallaxDepth: Double = 0.5,
    val filterPreset: String = "None",
    val localImagePath: String? = null,
    val keyframesJson: String = "[]",
    val visemesJson: String = "[]",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DrawingFrame(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val frameIndex: Int = 0,
    val strokesJson: String = "[]",
    val layerMetaJson: String = "[]",
    val keyframe: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TimelineClip(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val trackType: String = "CHARACTER",
    val label: String = "",
    val startSec: Double = 0.0,
    val durationSec: Double = 3.0,
    val locked: Boolean = false,
    val muted: Boolean = false,
    val volume: Double = 1.0,
    val colorHex: String = "#8B5CF6",
    val localAudioPath: String? = null,
    val transcript: String = "",
    val voiceLanguage: String = "English",
    val effectPreset: String = "None",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProviderConnection(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "IMAGE",
    val providerName: String = "",
    val endpointUrl: String = "",
    val modelName: String = "",
    val status: String = "NOT_CONFIGURED",
    val lastCheckedNote: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class TrackType(val label: String, val hex: String) {
    CHARACTER("Character", "#8B5CF6"),
    BACKGROUND("Background", "#38BDF8"),
    FOREGROUND("Foreground", "#2DD4BF"),
    DIALOGUE("Dialogue", "#F472B6"),
    MUSIC("Music", "#34D399"),
    SFX("SFX", "#FBBF24"),
    EFFECTS("Effects", "#A855F7"),
    CAMERA("Camera", "#60A5FA");

    companion object {
        fun fromRaw(raw: String): TrackType =
            entries.firstOrNull { it.name == raw } ?: CHARACTER
    }
}

enum class ProviderCategory(val label: String) {
    TEXT("Text / Story"),
    IMAGE("Image Gen"),
    VIDEO("Video Gen"),
    SPEECH("Speech / TTS"),
    AUDIO("Music / SFX");

    companion object {
        fun fromRaw(raw: String): ProviderCategory =
            entries.firstOrNull { it.name == raw } ?: IMAGE
    }
}

enum class ProviderStatus(val label: String) {
    CONNECTED("Connected"),
    NOT_CONFIGURED("Not Configured"),
    REQUIRES_KEY("Requires API Key"),
    ERROR("Error");

    companion object {
        fun fromRaw(raw: String): ProviderStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_CONFIGURED
    }
}

sealed interface StudioScreen {
    data object Home : StudioScreen
    data object AiGenerator : StudioScreen
    data object Characters : StudioScreen
    data object Rigging : StudioScreen
    data object FrameEditor : StudioScreen
    data object LipSync : StudioScreen
    data object Timeline : StudioScreen
    data object AudioStudio : StudioScreen
    data object ProjectsExport : StudioScreen
    data object Settings : StudioScreen
}

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data class Running(val label: String, val streamPreview: String = "") : AiTaskState
    data class Success(val label: String, val message: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

data class StrokePoint(val x: Float, val y: Float)

data class VectorStroke(
    val id: String,
    val layerId: String,
    val colorHex: String,
    val width: Float,
    val isEraser: Boolean,
    val points: List<StrokePoint>
)

data class DrawLayer(
    val id: String,
    val name: String,
    val visible: Boolean = true,
    val opacity: Float = 1f
)

data class VisemeEvent(
    val timeSec: Double,
    val viseme: String, // REST, A, E, O, U, FV, L, MBP, TH, WQ
    val phoneme: String,
    val expression: String = "Neutral"
)

data class BoneNode(
    val id: String,
    val name: String,
    val parentId: String?,
    val localAngleDeg: Float,
    val length: Float,
    val weightRadius: Float = 26f
)

data class FaceRigState(
    val eyeOpen: Float = 1f,
    val eyeGazeX: Float = 0f,
    val eyeGazeY: Float = 0f,
    val eyebrowTilt: Float = 0f,
    val eyebrowLift: Float = 0f,
    val mouthViseme: String = "REST"
)

data class RigState(
    val bones: List<BoneNode>,
    val rootOffsetX: Float = 0f,
    val rootOffsetY: Float = 0f,
    val face: FaceRigState = FaceRigState(),
    val ikMode: Boolean = false
)

data class RigKeyframe(
    val timeNorm: Float, // 0..1
    val label: String,
    val rootOffsetY: Float = 0f,
    val boneAngles: Map<String, Float> = emptyMap(),
    val mouthViseme: String = "REST"
)

data class StudioPreferences(
    val defaultFps: Int = 24,
    val autoSave: Boolean = true,
    val onionSkinOpacity: Float = 0.35f,
    val snapToGrid: Boolean = true,
    val defaultLanguage: String = "English"
)

val SUPPORTED_LANGUAGES = listOf("English", "Bengali", "Hindi")
val SUPPORTED_STYLES = listOf("2D Cel", "Anime", "Flat Vector", "Storybook", "Chibi", "Comic Ink")
val SUPPORTED_ASPECT_RATIOS = listOf("16:9", "9:16", "1:1", "4:3")
val SUPPORTED_RESOLUTIONS = listOf("720p", "1080p", "4K")
val VISEME_CODES = listOf("REST", "A", "E", "O", "U", "FV", "L", "MBP", "TH", "WQ")
val ACTION_PRESETS = listOf("IDLE", "WALK", "RUN", "JUMP", "WAVE", "TALK", "DANCE")
val TRANSITION_PRESETS = listOf("Cut", "Crossfade", "Slide Left", "Zoom In", "Dip Black")
val BLEND_MODES = listOf("Normal", "Multiply", "Screen", "Overlay", "Soft Light")
val FILTER_PRESETS = listOf("None", "Warm Sunset", "Cyber Neon", "Noir", "Pastel", "Vintage Cel")
