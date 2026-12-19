package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access studio storage.")
    }

    private fun <T> observeCollection(
        collectionName: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$collectionName"
        emitAll(
            db.collection("users").document(uid).collection(collectionName)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProjects(): Flow<List<StudioProject>> = observeCollection("projects", StudioProject::class.java)
    fun observeCharacters(): Flow<List<StudioCharacter>> = observeCollection("characters", StudioCharacter::class.java)
    fun observeScenes(): Flow<List<StudioScene>> = observeCollection("scenes", StudioScene::class.java)
    fun observeFrames(): Flow<List<DrawingFrame>> = observeCollection("frames", DrawingFrame::class.java)
    fun observeClips(): Flow<List<TimelineClip>> = observeCollection("clips", TimelineClip::class.java)
    fun observeProviders(): Flow<List<ProviderConnection>> = observeCollection("providers", ProviderConnection::class.java)

    suspend fun createProject(project: StudioProject): Result<String> {
        var path = "users/unauthenticated/projects"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("projects").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "title" to project.title.trim().ifBlank { "Untitled Animation" }.take(120),
                "description" to project.description.take(600),
                "aspectRatio" to project.aspectRatio.takeIf { it in SUPPORTED_ASPECT_RATIOS }.orEmpty().ifBlank { "16:9" },
                "resolution" to project.resolution.takeIf { it in SUPPORTED_RESOLUTIONS }.orEmpty().ifBlank { "1080p" },
                "fps" to project.fps.coerceIn(6, 60),
                "style" to project.style.take(60).ifBlank { "2D Cel" },
                "language" to project.language.takeIf { it in SUPPORTED_LANGUAGES }.orEmpty().ifBlank { "English" },
                "durationSec" to project.durationSec.coerceIn(1.0, 600.0),
                "negativePrompt" to project.negativePrompt.take(400),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProject(project: StudioProject): Result<Unit> {
        var path = "users/unauthenticated/projects/${project.id}"
        return try {
            val uid = requireUserId()
            require(project.id.isNotBlank()) { "Project ID is required" }
            val ref = db.collection("users").document(uid).collection("projects").document(project.id)
            path = ref.path
            val updates = mapOf(
                "title" to project.title.trim().ifBlank { "Untitled Animation" }.take(120),
                "description" to project.description.take(600),
                "aspectRatio" to project.aspectRatio.takeIf { it in SUPPORTED_ASPECT_RATIOS }.orEmpty().ifBlank { "16:9" },
                "resolution" to project.resolution.takeIf { it in SUPPORTED_RESOLUTIONS }.orEmpty().ifBlank { "1080p" },
                "fps" to project.fps.coerceIn(6, 60),
                "style" to project.style.take(60).ifBlank { "2D Cel" },
                "language" to project.language.takeIf { it in SUPPORTED_LANGUAGES }.orEmpty().ifBlank { "English" },
                "durationSec" to project.durationSec.coerceIn(1.0, 600.0),
                "negativePrompt" to project.negativePrompt.take(400),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> =
        deleteDocument("projects", projectId)

    suspend fun saveCharacter(character: StudioCharacter): Result<String> {
        var path = "users/unauthenticated/characters"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("characters")
            val isNew = character.id.isBlank()
            val ref = if (isNew) col.document() else col.document(character.id)
            path = ref.path
            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "projectId" to character.projectId,
                    "name" to character.name.trim().ifBlank { "New Character" }.take(80),
                    "prompt" to character.prompt.take(1000),
                    "style" to character.style.take(60).ifBlank { "2D Cel" },
                    "language" to character.language.take(30),
                    "appearanceNotes" to character.appearanceNotes.take(2000),
                    "expressions" to character.expressions.take(20),
                    "views" to character.views.take(10),
                    "bodyParts" to character.bodyParts.take(30),
                    "rigBonesJson" to character.rigBonesJson.ifBlank { RigDefaults.rigToJson(RigDefaults.createHumanoidRig()) }.take(20000),
                    "localImagePath" to character.localImagePath?.take(500),
                    "colorHex" to character.colorHex.take(16),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "name" to character.name.trim().ifBlank { "New Character" }.take(80),
                    "prompt" to character.prompt.take(1000),
                    "style" to character.style.take(60).ifBlank { "2D Cel" },
                    "language" to character.language.take(30),
                    "appearanceNotes" to character.appearanceNotes.take(2000),
                    "expressions" to character.expressions.take(20),
                    "views" to character.views.take(10),
                    "bodyParts" to character.bodyParts.take(30),
                    "rigBonesJson" to character.rigBonesJson.take(20000),
                    "localImagePath" to character.localImagePath?.take(500),
                    "colorHex" to character.colorHex.take(16),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.update(updates).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (character.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCharacter(characterId: String): Result<Unit> =
        deleteDocument("characters", characterId)

    suspend fun saveScene(scene: StudioScene): Result<String> {
        var path = "users/unauthenticated/scenes"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("scenes")
            val isNew = scene.id.isBlank()
            val ref = if (isNew) col.document() else col.document(scene.id)
            path = ref.path
            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "projectId" to scene.projectId,
                    "orderIndex" to scene.orderIndex.coerceIn(0, 500),
                    "title" to scene.title.trim().ifBlank { "Scene ${scene.orderIndex + 1}" }.take(120),
                    "prompt" to scene.prompt.take(1500),
                    "dialogue" to scene.dialogue.take(2000),
                    "cameraDirection" to scene.cameraDirection.take(500),
                    "characterAction" to scene.characterAction.take(500),
                    "actionPreset" to scene.actionPreset.take(60),
                    "durationSec" to scene.durationSec.coerceIn(0.5, 120.0),
                    "transition" to scene.transition.take(40),
                    "blendMode" to scene.blendMode.take(30),
                    "parallaxDepth" to scene.parallaxDepth.coerceIn(0.0, 2.0),
                    "filterPreset" to scene.filterPreset.take(40),
                    "localImagePath" to scene.localImagePath?.take(500),
                    "keyframesJson" to scene.keyframesJson.take(25000),
                    "visemesJson" to scene.visemesJson.take(20000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "orderIndex" to scene.orderIndex.coerceIn(0, 500),
                    "title" to scene.title.trim().ifBlank { "Scene" }.take(120),
                    "prompt" to scene.prompt.take(1500),
                    "dialogue" to scene.dialogue.take(2000),
                    "cameraDirection" to scene.cameraDirection.take(500),
                    "characterAction" to scene.characterAction.take(500),
                    "actionPreset" to scene.actionPreset.take(60),
                    "durationSec" to scene.durationSec.coerceIn(0.5, 120.0),
                    "transition" to scene.transition.take(40),
                    "blendMode" to scene.blendMode.take(30),
                    "parallaxDepth" to scene.parallaxDepth.coerceIn(0.0, 2.0),
                    "filterPreset" to scene.filterPreset.take(40),
                    "localImagePath" to scene.localImagePath?.take(500),
                    "keyframesJson" to scene.keyframesJson.take(25000),
                    "visemesJson" to scene.visemesJson.take(20000),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.update(updates).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (scene.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteScene(sceneId: String): Result<Unit> =
        deleteDocument("scenes", sceneId)

    suspend fun saveFrame(frame: DrawingFrame): Result<String> {
        var path = "users/unauthenticated/frames"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("frames")
            val isNew = frame.id.isBlank()
            val ref = if (isNew) col.document() else col.document(frame.id)
            path = ref.path
            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "projectId" to frame.projectId,
                    "frameIndex" to frame.frameIndex.coerceIn(0, 1000),
                    "strokesJson" to frame.strokesJson.take(60000),
                    "layerMetaJson" to frame.layerMetaJson.take(5000),
                    "keyframe" to frame.keyframe,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "frameIndex" to frame.frameIndex.coerceIn(0, 1000),
                    "strokesJson" to frame.strokesJson.take(60000),
                    "layerMetaJson" to frame.layerMetaJson.take(5000),
                    "keyframe" to frame.keyframe,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (frame.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFrame(frameId: String): Result<Unit> =
        deleteDocument("frames", frameId)

    suspend fun saveClip(clip: TimelineClip): Result<String> {
        var path = "users/unauthenticated/clips"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("clips")
            val isNew = clip.id.isBlank()
            val ref = if (isNew) col.document() else col.document(clip.id)
            path = ref.path
            val safeTrack = TrackType.fromRaw(clip.trackType).name
            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "projectId" to clip.projectId,
                    "trackType" to safeTrack,
                    "label" to clip.label.trim().ifBlank { "Clip" }.take(100),
                    "startSec" to clip.startSec.coerceIn(0.0, 600.0),
                    "durationSec" to clip.durationSec.coerceIn(0.1, 300.0),
                    "locked" to clip.locked,
                    "muted" to clip.muted,
                    "volume" to clip.volume.coerceIn(0.0, 2.0),
                    "colorHex" to clip.colorHex.take(16),
                    "localAudioPath" to clip.localAudioPath?.take(500),
                    "transcript" to clip.transcript.take(2000),
                    "voiceLanguage" to clip.voiceLanguage.take(30),
                    "effectPreset" to clip.effectPreset.take(60),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "trackType" to safeTrack,
                    "label" to clip.label.trim().ifBlank { "Clip" }.take(100),
                    "startSec" to clip.startSec.coerceIn(0.0, 600.0),
                    "durationSec" to clip.durationSec.coerceIn(0.1, 300.0),
                    "locked" to clip.locked,
                    "muted" to clip.muted,
                    "volume" to clip.volume.coerceIn(0.0, 2.0),
                    "colorHex" to clip.colorHex.take(16),
                    "localAudioPath" to clip.localAudioPath?.take(500),
                    "transcript" to clip.transcript.take(2000),
                    "voiceLanguage" to clip.voiceLanguage.take(30),
                    "effectPreset" to clip.effectPreset.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.update(updates).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (clip.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteClip(clipId: String): Result<Unit> =
        deleteDocument("clips", clipId)

    suspend fun saveProviderMeta(provider: ProviderConnection): Result<String> {
        var path = "users/unauthenticated/providers"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("providers")
            val docId = provider.id.ifBlank { "${provider.category.lowercase()}_${provider.providerName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(40)}" }
            val ref = col.document(docId.ifBlank { "custom_provider" })
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "category" to ProviderCategory.fromRaw(provider.category).name,
                "providerName" to provider.providerName.trim().ifBlank { "Custom Provider" }.take(80),
                "endpointUrl" to provider.endpointUrl.trim().take(300),
                "modelName" to provider.modelName.trim().take(100),
                "status" to ProviderStatus.fromRaw(provider.status).name,
                "lastCheckedNote" to provider.lastCheckedNote.take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProvider(providerId: String): Result<Unit> =
        deleteDocument("providers", providerId)

    private suspend fun deleteDocument(collectionName: String, docId: String): Result<Unit> {
        var path = "users/unauthenticated/$collectionName/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val ref = db.collection("users").document(uid).collection(collectionName).document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
