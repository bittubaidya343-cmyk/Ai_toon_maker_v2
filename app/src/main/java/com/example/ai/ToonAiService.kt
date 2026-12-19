package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.ACTION_PRESETS
import com.example.data.RigDefaults
import com.example.data.RigKeyframe
import com.example.data.StudioCharacter
import com.example.data.StudioScene
import com.example.data.VISEME_CODES
import com.example.data.VisemeEvent
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private const val TAG = "ToonAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class ToonAiService {

    private val primaryTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val storyboardSchema = Schema.obj(
        properties = mapOf(
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short shot title"),
                        "prompt" to Schema.string(description = "Detailed 2D animation visual generation prompt"),
                        "dialogue" to Schema.string(description = "Character dialogue in the requested language (Bengali, Hindi, or English)"),
                        "cameraDirection" to Schema.string(description = "Camera framing and movement"),
                        "characterAction" to Schema.string(description = "What the character does"),
                        "actionPreset" to Schema.enumeration(ACTION_PRESETS),
                        "durationSec" to Schema.double(description = "Shot duration in seconds (2.0 to 10.0)"),
                        "transition" to Schema.string(description = "Cut, Crossfade, Slide Left, Zoom In, or Dip Black")
                    )
                )
            )
        )
    )

    private val characterSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Original character name"),
            "appearanceNotes" to Schema.string(description = "Consistent visual design sheet covering hair, outfit, silhouette, palette, front/side/back consistency rules"),
            "expressions" to Schema.array(items = Schema.string(), description = "6-8 facial expressions"),
            "views" to Schema.array(items = Schema.string(), description = "Front, Side, Back, 3/4 turnaround descriptions"),
            "bodyParts" to Schema.array(items = Schema.string(), description = "Separable body parts for rigging"),
            "colorHex" to Schema.string(description = "Primary accent hex color like #8B5CF6")
        )
    )

    private val rigMotionSchema = Schema.obj(
        properties = mapOf(
            "motionName" to Schema.string(),
            "keyframes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timeNorm" to Schema.double(description = "Normalized time 0.0 to 1.0"),
                        "label" to Schema.string(),
                        "rootOffsetY" to Schema.double(description = "Vertical bounce -65 to 30"),
                        "spine" to Schema.double(),
                        "head" to Schema.double(),
                        "l_arm" to Schema.double(),
                        "l_forearm" to Schema.double(),
                        "r_arm" to Schema.double(),
                        "r_forearm" to Schema.double(),
                        "l_thigh" to Schema.double(),
                        "l_shin" to Schema.double(),
                        "r_thigh" to Schema.double(),
                        "r_shin" to Schema.double(),
                        "mouthViseme" to Schema.enumeration(VISEME_CODES)
                    )
                )
            )
        )
    )

    private val visemeSchema = Schema.obj(
        properties = mapOf(
            "events" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timeSec" to Schema.double(description = "Timestamp in seconds"),
                        "viseme" to Schema.enumeration(VISEME_CODES),
                        "phoneme" to Schema.string(description = "Short syllable/phoneme snippet"),
                        "expression" to Schema.string(description = "Facial expression such as Happy, Focused, Surprised, Neutral")
                    )
                )
            )
        )
    )

    private fun structuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int = 6144
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamText(
        model: GenerativeModel,
        prompt: String,
        onChunk: (String) -> Unit
    ): String {
        val sb = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                sb.append(delta)
                onChunk(sb.toString())
            }
        }
        return sb.toString()
    }

    suspend fun testConnection(): Result<String> = try {
        val reply = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            streamText(model, "Reply with the exact words: ToonMaker Gemini Ready.") {}
        }
        if (reply.isBlank()) Result.failure(IllegalStateException("Empty response from Gemini"))
        else Result.success(reply.trim())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Connection test failed", e)
        Result.failure(e)
    }

    suspend fun generateStoryboard(
        prompt: String,
        negativePrompt: String,
        style: String,
        language: String,
        sceneCount: Int,
        aspectRatio: String,
        projectId: String,
        existingOrderOffset: Int,
        onStream: (String) -> Unit
    ): Result<List<StudioScene>> = try {
        val primary = structuredModel("gemini-4-hydrogen", ThinkingLevel.LOW, storyboardSchema, 8192)
        val fallback = structuredModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, storyboardSchema, 8192)
        val instruction = """
            You are a senior 2D animation director. Convert the user's story prompt into exactly $sceneCount cohesive storyboard shots.
            Style: $style. Aspect ratio: $aspectRatio. Output dialogue in: $language.
            Keep character identities, outfits, and environment palette consistent across every shot.
            Avoid: $negativePrompt.
            User Prompt: $prompt
        """.trimIndent()

        val rawJson = runWithFallback(primary, fallback) { model ->
            streamText(model, instruction, onStream)
        }
        if (rawJson.isBlank()) return Result.failure(IllegalStateException("Gemini returned empty storyboard JSON."))

        val root = JSONObject(rawJson)
        val arr = root.getJSONArray("scenes")
        val scenes = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    StudioScene(
                        projectId = projectId,
                        orderIndex = existingOrderOffset + i,
                        title = o.optString("title", "Shot ${i + 1}").take(120),
                        prompt = o.optString("prompt", prompt).take(1500),
                        dialogue = o.optString("dialogue", "").take(2000),
                        cameraDirection = o.optString("cameraDirection", "Medium Shot").take(500),
                        characterAction = o.optString("characterAction", "").take(500),
                        actionPreset = o.optString("actionPreset", "IDLE").take(60),
                        durationSec = o.optDouble("durationSec", 4.0).coerceIn(1.0, 30.0),
                        transition = o.optString("transition", "Cut").take(40)
                    )
                )
            }
        }
        Result.success(scenes)
    } catch (e: TimeoutCancellationException) {
        Result.failure(Exception("Storyboard generation timed out. Please retry."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Storyboard generation failed", e)
        Result.failure(e)
    }

    suspend fun generateCharacterBlueprint(
        prompt: String,
        style: String,
        language: String,
        projectId: String,
        onStream: (String) -> Unit
    ): Result<StudioCharacter> = try {
        val primary = structuredModel("gemini-4-hydrogen", ThinkingLevel.LOW, characterSchema, 4096)
        val fallback = structuredModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, characterSchema, 4096)
        val instruction = """
            Design an original 2D cartoon character ready for skeletal rigging and animation across multiple scenes.
            Style: $style. Prompt language: $language.
            Include consistent front/side/back turnaround notes, separable body parts for rigging, and facial expressions.
            Character idea: $prompt
        """.trimIndent()

        val rawJson = runWithFallback(primary, fallback) { model ->
            streamText(model, instruction, onStream)
        }
        if (rawJson.isBlank()) return Result.failure(IllegalStateException("Gemini returned empty character JSON."))

        val o = JSONObject(rawJson)
        val expressions = o.optJSONArray("expressions")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: listOf("Happy", "Neutral", "Surprised", "Angry", "Sad")
        val views = o.optJSONArray("views")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: listOf("Front", "Side", "Back")
        val parts = o.optJSONArray("bodyParts")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: listOf("Head", "Torso", "Arms", "Hands", "Legs", "Feet")
        val colorHex = o.optString("colorHex", "#8B5CF6").takeIf { it.startsWith("#") && it.length in 7..9 } ?: "#8B5CF6"

        Result.success(
            StudioCharacter(
                projectId = projectId,
                name = o.optString("name", "Hero").take(80),
                prompt = prompt.take(1000),
                style = style.take(60),
                language = language,
                appearanceNotes = o.optString("appearanceNotes", "").take(2000),
                expressions = expressions.take(12),
                views = views.take(6),
                bodyParts = parts.take(16),
                rigBonesJson = RigDefaults.rigToJson(RigDefaults.createHumanoidRig()),
                colorHex = colorHex
            )
        )
    } catch (e: TimeoutCancellationException) {
        Result.failure(Exception("Character blueprint timed out. Please retry."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Character blueprint failed", e)
        Result.failure(e)
    }

    suspend fun generateRigMotion(
        actionPrompt: String,
        onStream: (String) -> Unit
    ): Result<Pair<String, List<RigKeyframe>>> = try {
        val primary = structuredModel("gemini-4-hydrogen", ThinkingLevel.LOW, rigMotionSchema, 4096)
        val fallback = structuredModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, rigMotionSchema, 4096)
        val instruction = """
            Generate 5 sequential 2D skeletal animation keyframes from timeNorm 0.0 to 1.0 for this action: "$actionPrompt".
            Use local bone rotation degrees suitable for a humanoid 2D rig:
            spine (-25..25), head (-20..20), l_arm (-180..-20), l_forearm (-90..40), r_arm (20..180), r_forearm (-40..90),
            l_thigh (-180..180), l_shin (-60..60), r_thigh (-180..180), r_shin (-60..60), rootOffsetY (-60..28).
            Ensure timeNorm 0.0 and 1.0 loop cleanly when appropriate.
        """.trimIndent()

        val rawJson = runWithFallback(primary, fallback) { model ->
            streamText(model, instruction, onStream)
        }
        val root = JSONObject(rawJson)
        val arr = root.getJSONArray("keyframes")
        val frames = buildList {
            for (i in 0 until arr.length()) {
                val k = arr.getJSONObject(i)
                add(
                    RigKeyframe(
                        timeNorm = k.optDouble("timeNorm", i / (arr.length().coerceAtLeast(2) - 1.0)).toFloat().coerceIn(0f, 1f),
                        label = k.optString("label", "Key ${i + 1}"),
                        rootOffsetY = k.optDouble("rootOffsetY", 0.0).toFloat().coerceIn(-70f, 35f),
                        boneAngles = mapOf(
                            "spine" to k.optDouble("spine", 0.0).toFloat(),
                            "head" to k.optDouble("head", 0.0).toFloat(),
                            "l_arm" to k.optDouble("l_arm", -135.0).toFloat(),
                            "l_forearm" to k.optDouble("l_forearm", -20.0).toFloat(),
                            "r_arm" to k.optDouble("r_arm", 135.0).toFloat(),
                            "r_forearm" to k.optDouble("r_forearm", 20.0).toFloat(),
                            "l_thigh" to k.optDouble("l_thigh", -160.0).toFloat(),
                            "l_shin" to k.optDouble("l_shin", 10.0).toFloat(),
                            "r_thigh" to k.optDouble("r_thigh", 160.0).toFloat(),
                            "r_shin" to k.optDouble("r_shin", -10.0).toFloat()
                        ),
                        mouthViseme = k.optString("mouthViseme", "REST")
                    )
                )
            }
        }
        Result.success(root.optString("motionName", actionPrompt.take(30)) to frames)
    } catch (e: TimeoutCancellationException) {
        Result.failure(Exception("Auto-animation generation timed out."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Auto-animation failed", e)
        Result.failure(e)
    }

    suspend fun analyzeLipSync(
        dialogue: String,
        language: String,
        durationSec: Double,
        onStream: (String) -> Unit
    ): Result<List<VisemeEvent>> = try {
        val primary = structuredModel("gemini-4-hydrogen", ThinkingLevel.LOW, visemeSchema, 4096)
        val fallback = structuredModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, visemeSchema, 4096)
        val instruction = """
            Analyze the following spoken dialogue in $language and map its phonemes across 0.0 to ${"%.1f".format(durationSec)} seconds into 2D cartoon lip-sync viseme codes.
            Use ONLY these viseme codes: REST, A, E, O, U, FV, L, MBP, TH, WQ.
            Include natural pauses (REST) and subtle facial expressions.
            Dialogue: "$dialogue"
        """.trimIndent()

        val rawJson = runWithFallback(primary, fallback) { model ->
            streamText(model, instruction, onStream)
        }
        val arr = JSONObject(rawJson).getJSONArray("events")
        val events = buildList {
            for (i in 0 until arr.length()) {
                val e = arr.getJSONObject(i)
                val code = e.optString("viseme", "REST").takeIf { it in VISEME_CODES } ?: "REST"
                add(
                    VisemeEvent(
                        timeSec = e.optDouble("timeSec", 0.0).coerceIn(0.0, durationSec),
                        viseme = code,
                        phoneme = e.optString("phoneme", "").take(24),
                        expression = e.optString("expression", "Neutral").take(30)
                    )
                )
            }
        }.sortedBy { it.timeSec }
        Result.success(events)
    } catch (e: TimeoutCancellationException) {
        Result.failure(Exception("Lip-sync analysis timed out. Please retry."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Lip-sync analysis failed", e)
        Result.failure(e)
    }

    suspend fun generateInBetweenGuidance(
        frameIndex: Int,
        strokeCountCurrent: Int,
        strokeCountNext: Int,
        note: String
    ): Result<String> = try {
        val text = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            streamText(
                model,
                "In 3 concise bullet points for a 2D animator working between frame $frameIndex ($strokeCountCurrent strokes) and frame ${frameIndex + 1} ($strokeCountNext strokes), advise exact breakdown/in-between spacing, arc motion, and squash-and-stretch. Note: $note"
            ) {}
        }
        Result.success(text.trim())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun generateVideoSpec(
        prompt: String,
        style: String,
        aspectRatio: String,
        durationSec: Double,
        language: String,
        onStream: (String) -> Unit
    ): Result<String> = try {
        val instruction = """
            Produce a concise production-ready video generation prompt pack for a 2D animation clip ($durationSec s, $aspectRatio, style: $style, dialogue language: $language).
            Include: Subject Consistency Anchor, Shot Prompt, Camera Motion Keyframes, Lighting & Palette, Negative Prompt, and Recommended Frame Rate.
            Idea: $prompt
        """.trimIndent()
        val text = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            streamText(model, instruction, onStream)
        }
        Result.success(text.trim())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Generates a real 2D image using Firebase AI Logic (gemini-nano-banana-2.1).
     * Never falls back to procedural drawings or bundled placeholder images.
     */
    suspend fun generateAssetImage(
        context: Context,
        prompt: String,
        negativePrompt: String,
        style: String,
        aspectRatioStr: String,
        resolutionStr: String,
        transparentBgHint: Boolean,
        filePrefix: String
    ): Result<Pair<Bitmap, String>> = try {
        val aspectRatio = when (aspectRatioStr) {
            "16:9" -> AspectRatio.LANDSCAPE_16x9
            "9:16" -> AspectRatio.PORTRAIT_9x16
            "4:3" -> AspectRatio.LANDSCAPE_4x3
            else -> AspectRatio.SQUARE_1x1
        }
        val imageSize = when (resolutionStr) {
            "4K" -> ImageSize.SIZE_4K
            "1080p" -> ImageSize.SIZE_2K
            else -> ImageSize.SIZE_1K
        }
        val model = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(aspectRatio)
                    .setImageSize(imageSize)
                    .build()
            }
        )
        val bgClause = if (transparentBgHint) {
            "Isolated single character on a clean flat solid neutral white background with crisp outlines suitable for cutout."
        } else ""
        val fullPrompt = "$style 2D animation artwork. $prompt. $bgClause Avoid: $negativePrompt.".trim()

        val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
            val response = model.generateContent(content { text(fullPrompt) })
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
        } ?: return Result.failure(IllegalStateException("Image model returned no image bytes. Ensure Firebase Blaze billing is active if using image models."))

        val studioDir = File(context.filesDir, "studio").apply { mkdirs() }
        val file = File(studioDir, "${filePrefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        Result.success(bitmap to file.absolutePath)
    } catch (e: TimeoutCancellationException) {
        Result.failure(Exception("Image generation timed out after 60 seconds."))
    } catch (e: QuotaExceededException) {
        Result.failure(Exception("Image generation quota exceeded. Check your Firebase Blaze plan or try again later."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Image generation failed", e)
        Result.failure(e)
    }
}
