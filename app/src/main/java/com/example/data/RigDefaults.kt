package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object RigDefaults {

    fun createHumanoidRig(): RigState = RigState(
        bones = listOf(
            BoneNode("root", "Pelvis", null, -90f, 0f, 32f),
            BoneNode("spine", "Spine", "root", 0f, 52f, 30f),
            BoneNode("chest", "Chest", "spine", 0f, 44f, 34f),
            BoneNode("head", "Head", "chest", 0f, 44f, 38f),
            BoneNode("l_arm", "L Upper Arm", "chest", -135f, 48f, 22f),
            BoneNode("l_forearm", "L Forearm", "l_arm", -20f, 44f, 20f),
            BoneNode("r_arm", "R Upper Arm", "chest", 135f, 48f, 22f),
            BoneNode("r_forearm", "R Forearm", "r_arm", 20f, 44f, 20f),
            BoneNode("l_thigh", "L Thigh", "root", -160f, 56f, 24f),
            BoneNode("l_shin", "L Shin", "l_thigh", 10f, 54f, 20f),
            BoneNode("r_thigh", "R Thigh", "root", 160f, 56f, 24f),
            BoneNode("r_shin", "R Shin", "r_thigh", -10f, 54f, 20f)
        ),
        rootOffsetX = 0f,
        rootOffsetY = 0f,
        face = FaceRigState()
    )

    data class BoneWorldSegment(
        val bone: BoneNode,
        val startX: Float,
        val startY: Float,
        val endX: Float,
        val endY: Float,
        val worldAngleDeg: Float
    )

    fun solveForwardKinematics(
        rig: RigState,
        originX: Float,
        originY: Float,
        scale: Float = 1f
    ): List<BoneWorldSegment> {
        val result = mutableMapOf<String, BoneWorldSegment>()
        val ordered = mutableListOf<BoneWorldSegment>()

        for (bone in rig.bones) {
            val parentSeg = bone.parentId?.let { result[it] }
            val startX = parentSeg?.endX ?: (originX + rig.rootOffsetX * scale)
            val startY = parentSeg?.endY ?: (originY + rig.rootOffsetY * scale)
            val worldAngle = (parentSeg?.worldAngleDeg ?: 0f) + bone.localAngleDeg
            val rad = Math.toRadians(worldAngle.toDouble())
            val endX = startX + cos(rad).toFloat() * bone.length * scale
            val endY = startY + sin(rad).toFloat() * bone.length * scale
            val seg = BoneWorldSegment(bone, startX, startY, endX, endY, worldAngle)
            result[bone.id] = seg
            ordered.add(seg)
        }
        return ordered
    }

    /**
     * Simple 2-bone analytical IK solver used when dragging an effector joint in IK mode.
     */
    fun applyTwoBoneIk(
        rig: RigState,
        targetBoneId: String,
        targetX: Float,
        targetY: Float,
        originX: Float,
        originY: Float,
        scale: Float
    ): RigState {
        val segments = solveForwardKinematics(rig, originX, originY, scale).associateBy { it.bone.id }
        val childSeg = segments[targetBoneId] ?: return rig
        val parentId = childSeg.bone.parentId ?: return rig
        val parentSeg = segments[parentId] ?: return rig
        val grandParentAngle = parentSeg.bone.parentId?.let { segments[it]?.worldAngleDeg } ?: 0f

        val l1 = parentSeg.bone.length * scale
        val l2 = childSeg.bone.length * scale
        if (l1 <= 1f || l2 <= 1f) return rig

        val dx = targetX - parentSeg.startX
        val dy = targetY - parentSeg.startY
        val dist = sqrt(dx * dx + dy * dy).coerceIn(10f, (l1 + l2) * 0.99f)

        val baseAngle = atan2(dy, dx)
        val cosAngle1 = ((l1 * l1 + dist * dist - l2 * l2) / (2f * l1 * dist)).coerceIn(-1f, 1f)
        val angle1 = Math.toDegrees((baseAngle - kotlin.math.acos(cosAngle1)).toDouble()).toFloat()

        val cosAngle2 = ((l1 * l1 + l2 * l2 - dist * dist) / (2f * l1 * l2)).coerceIn(-1f, 1f)
        val angle2 = 180f - Math.toDegrees(kotlin.math.acos(cosAngle2).toDouble()).toFloat()

        val updatedBones = rig.bones.map { bone ->
            when (bone.id) {
                parentId -> bone.copy(localAngleDeg = angle1 - grandParentAngle)
                targetBoneId -> bone.copy(localAngleDeg = angle2)
                else -> bone
            }
        }
        return rig.copy(bones = updatedBones)
    }

    fun getPresetKeyframes(preset: String): List<RigKeyframe> = when (preset.uppercase()) {
        "WALK" -> listOf(
            RigKeyframe(0.0f, "Contact A", 0f, mapOf("l_thigh" to -150f, "l_shin" to 12f, "r_thigh" to 150f, "r_shin" to -20f, "l_arm" to -155f, "r_arm" to 155f, "spine" to 5f)),
            RigKeyframe(0.25f, "Passing", -8f, mapOf("l_thigh" to -175f, "l_shin" to 8f, "r_thigh" to 170f, "r_shin" to -35f, "l_arm" to -135f, "r_arm" to 135f, "spine" to 0f)),
            RigKeyframe(0.5f, "Contact B", 0f, mapOf("l_thigh" to 152f, "l_shin" to -18f, "r_thigh" to -152f, "r_shin" to 14f, "l_arm" to -115f, "r_arm" to 115f, "spine" to -5f)),
            RigKeyframe(0.75f, "Up", -8f, mapOf("l_thigh" to 172f, "l_shin" to -30f, "r_thigh" to -175f, "r_shin" to 10f, "l_arm" to -135f, "r_arm" to 135f, "spine" to 0f)),
            RigKeyframe(1.0f, "Loop", 0f, mapOf("l_thigh" to -150f, "l_shin" to 12f, "r_thigh" to 150f, "r_shin" to -20f, "l_arm" to -155f, "r_arm" to 155f, "spine" to 5f))
        )
        "RUN" -> listOf(
            RigKeyframe(0.0f, "Drive A", -10f, mapOf("spine" to 14f, "l_thigh" to -125f, "l_shin" to 45f, "r_thigh" to 135f, "r_shin" to -55f, "l_arm" to -110f, "l_forearm" to -70f, "r_arm" to 170f, "r_forearm" to -50f)),
            RigKeyframe(0.5f, "Drive B", -10f, mapOf("spine" to 14f, "l_thigh" to 135f, "l_shin" to -55f, "r_thigh" to -125f, "r_shin" to 45f, "l_arm" to -170f, "l_forearm" to -50f, "r_arm" to 110f, "r_forearm" to -70f)),
            RigKeyframe(1.0f, "Loop", -10f, mapOf("spine" to 14f, "l_thigh" to -125f, "l_shin" to 45f, "r_thigh" to 135f, "r_shin" to -55f, "l_arm" to -110f, "l_forearm" to -70f, "r_arm" to 170f, "r_forearm" to -50f))
        )
        "JUMP" -> listOf(
            RigKeyframe(0.0f, "Anticipation", 22f, mapOf("spine" to 15f, "l_thigh" to -130f, "l_shin" to 45f, "r_thigh" to 130f, "r_shin" to -45f, "l_arm" to -170f, "r_arm" to 170f)),
            RigKeyframe(0.45f, "Apex", -62f, mapOf("spine" to -6f, "l_thigh" to -160f, "l_shin" to 25f, "r_thigh" to 160f, "r_shin" to -25f, "l_arm" to -55f, "r_arm" to 55f)),
            RigKeyframe(0.8f, "Land Squash", 20f, mapOf("spine" to 12f, "l_thigh" to -135f, "l_shin" to 40f, "r_thigh" to 135f, "r_shin" to -40f, "l_arm" to -150f, "r_arm" to 150f)),
            RigKeyframe(1.0f, "Recover", 0f, mapOf("spine" to 0f, "l_thigh" to -160f, "l_shin" to 10f, "r_thigh" to 160f, "r_shin" to -10f, "l_arm" to -135f, "r_arm" to 135f))
        )
        "WAVE" -> listOf(
            RigKeyframe(0.0f, "Raise", 0f, mapOf("r_arm" to 38f, "r_forearm" to -35f, "head" to -6f), mouthViseme = "A"),
            RigKeyframe(0.35f, "Wave Out", 0f, mapOf("r_arm" to 38f, "r_forearm" to 18f, "head" to 4f), mouthViseme = "E"),
            RigKeyframe(0.7f, "Wave In", 0f, mapOf("r_arm" to 38f, "r_forearm" to -45f, "head" to -5f), mouthViseme = "A"),
            RigKeyframe(1.0f, "Raise", 0f, mapOf("r_arm" to 38f, "r_forearm" to -35f, "head" to -6f), mouthViseme = "A")
        )
        "TALK" -> listOf(
            RigKeyframe(0.0f, "Speak A", 0f, mapOf("head" to -4f, "r_arm" to 110f, "r_forearm" to -55f), mouthViseme = "A"),
            RigKeyframe(0.25f, "Speak O", 0f, mapOf("head" to 5f, "l_arm" to -115f, "l_forearm" to 55f), mouthViseme = "O"),
            RigKeyframe(0.55f, "Speak E", 0f, mapOf("head" to -2f, "r_arm" to 125f, "r_forearm" to -35f), mouthViseme = "E"),
            RigKeyframe(0.8f, "Close", 0f, mapOf("head" to 2f, "l_arm" to -130f, "l_forearm" to 20f), mouthViseme = "MBP"),
            RigKeyframe(1.0f, "Speak A", 0f, mapOf("head" to -4f, "r_arm" to 110f, "r_forearm" to -55f), mouthViseme = "A")
        )
        "DANCE" -> listOf(
            RigKeyframe(0.0f, "Groove L", 8f, mapOf("spine" to -12f, "l_arm" to -48f, "l_forearm" to -40f, "r_arm" to 140f, "l_thigh" to -145f, "r_thigh" to 165f)),
            RigKeyframe(0.5f, "Groove R", -6f, mapOf("spine" to 12f, "l_arm" to -140f, "r_arm" to 48f, "r_forearm" to 40f, "l_thigh" to -165f, "r_thigh" to 145f)),
            RigKeyframe(1.0f, "Groove L", 8f, mapOf("spine" to -12f, "l_arm" to -48f, "l_forearm" to -40f, "r_arm" to 140f, "l_thigh" to -145f, "r_thigh" to 165f))
        )
        else -> listOf(
            RigKeyframe(0.0f, "Rest", 0f),
            RigKeyframe(0.5f, "Breathe", -3f, mapOf("chest" to -2f, "head" to 2f)),
            RigKeyframe(1.0f, "Rest", 0f)
        )
    }

    fun interpolateRig(base: RigState, keyframes: List<RigKeyframe>, tNorm: Float): RigState {
        if (keyframes.isEmpty()) return base
        val t = tNorm.coerceIn(0f, 1f)
        val sorted = keyframes.sortedBy { it.timeNorm }
        val prev = sorted.lastOrNull { it.timeNorm <= t } ?: sorted.first()
        val next = sorted.firstOrNull { it.timeNorm >= t } ?: sorted.last()
        val span = (next.timeNorm - prev.timeNorm).takeIf { it > 0.0001f } ?: 1f
        val localU = ((t - prev.timeNorm) / span).coerceIn(0f, 1f)
        // Smoothstep easing
        val eased = localU * localU * (3f - 2f * localU)

        val updatedBones = base.bones.map { bone ->
            val a0 = prev.boneAngles[bone.id] ?: bone.localAngleDeg
            val a1 = next.boneAngles[bone.id] ?: bone.localAngleDeg
            bone.copy(localAngleDeg = a0 + (a1 - a0) * eased)
        }
        val offsetY = prev.rootOffsetY + (next.rootOffsetY - prev.rootOffsetY) * eased
        return base.copy(
            bones = updatedBones,
            rootOffsetY = offsetY,
            face = base.face.copy(mouthViseme = if (localU < 0.5f) prev.mouthViseme else next.mouthViseme)
        )
    }

    fun rigToJson(rig: RigState): String {
        val obj = JSONObject()
        obj.put("rootOffsetX", rig.rootOffsetX.toDouble())
        obj.put("rootOffsetY", rig.rootOffsetY.toDouble())
        obj.put("ikMode", rig.ikMode)
        val face = JSONObject().apply {
            put("eyeOpen", rig.face.eyeOpen.toDouble())
            put("eyeGazeX", rig.face.eyeGazeX.toDouble())
            put("eyeGazeY", rig.face.eyeGazeY.toDouble())
            put("eyebrowTilt", rig.face.eyebrowTilt.toDouble())
            put("eyebrowLift", rig.face.eyebrowLift.toDouble())
            put("mouthViseme", rig.face.mouthViseme)
        }
        obj.put("face", face)
        val arr = JSONArray()
        for (b in rig.bones) {
            arr.put(JSONObject().apply {
                put("id", b.id)
                put("name", b.name)
                put("parentId", b.parentId ?: JSONObject.NULL)
                put("localAngleDeg", b.localAngleDeg.toDouble())
                put("length", b.length.toDouble())
                put("weightRadius", b.weightRadius.toDouble())
            })
        }
        obj.put("bones", arr)
        return obj.toString()
    }

    fun rigFromJson(raw: String): RigState {
        if (raw.isBlank()) return createHumanoidRig()
        return runCatching {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("bones") ?: return createHumanoidRig()
            val bones = buildList {
                for (i in 0 until arr.length()) {
                    val b = arr.getJSONObject(i)
                    val p = if (b.isNull("parentId")) null else b.optString("parentId", null).takeIf { !it.isNullOrBlank() }
                    add(
                        BoneNode(
                            id = b.getString("id"),
                            name = b.optString("name", b.getString("id")),
                            parentId = p,
                            localAngleDeg = b.optDouble("localAngleDeg", 0.0).toFloat(),
                            length = b.optDouble("length", 40.0).toFloat(),
                            weightRadius = b.optDouble("weightRadius", 24.0).toFloat()
                        )
                    )
                }
            }
            val faceObj = obj.optJSONObject("face")
            val face = if (faceObj != null) {
                FaceRigState(
                    eyeOpen = faceObj.optDouble("eyeOpen", 1.0).toFloat(),
                    eyeGazeX = faceObj.optDouble("eyeGazeX", 0.0).toFloat(),
                    eyeGazeY = faceObj.optDouble("eyeGazeY", 0.0).toFloat(),
                    eyebrowTilt = faceObj.optDouble("eyebrowTilt", 0.0).toFloat(),
                    eyebrowLift = faceObj.optDouble("eyebrowLift", 0.0).toFloat(),
                    mouthViseme = faceObj.optString("mouthViseme", "REST")
                )
            } else FaceRigState()
            RigState(
                bones = if (bones.isNotEmpty()) bones else createHumanoidRig().bones,
                rootOffsetX = obj.optDouble("rootOffsetX", 0.0).toFloat(),
                rootOffsetY = obj.optDouble("rootOffsetY", 0.0).toFloat(),
                face = face,
                ikMode = obj.optBoolean("ikMode", false)
            )
        }.getOrElse { createHumanoidRig() }
    }

    fun strokesToJson(strokes: List<VectorStroke>): String {
        val arr = JSONArray()
        for (s in strokes) {
            val pts = JSONArray()
            for (p in s.points) {
                pts.put(JSONArray().put(p.x.toDouble()).put(p.y.toDouble()))
            }
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("layerId", s.layerId)
                put("colorHex", s.colorHex)
                put("width", s.width.toDouble())
                put("eraser", s.isEraser)
                put("points", pts)
            })
        }
        return arr.toString()
    }

    fun strokesFromJson(raw: String): List<VectorStroke> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val ptsArr = o.optJSONArray("points") ?: JSONArray()
                    val pts = buildList {
                        for (j in 0 until ptsArr.length()) {
                            val pair = ptsArr.getJSONArray(j)
                            add(StrokePoint(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat()))
                        }
                    }
                    add(
                        VectorStroke(
                            id = o.optString("id", "s_$i"),
                            layerId = o.optString("layerId", "char"),
                            colorHex = o.optString("colorHex", "#8B5CF6"),
                            width = o.optDouble("width", 6.0).toFloat(),
                            isEraser = o.optBoolean("eraser", false),
                            points = pts
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun defaultLayers(): List<DrawLayer> = listOf(
        DrawLayer("bg", "Background", true, 1f),
        DrawLayer("mid", "Midground", true, 1f),
        DrawLayer("char", "Character", true, 1f),
        DrawLayer("fx", "Effects", true, 1f)
    )

    fun visemesToJson(items: List<VisemeEvent>): String {
        val arr = JSONArray()
        for (v in items) {
            arr.put(JSONObject().apply {
                put("timeSec", v.timeSec)
                put("viseme", v.viseme)
                put("phoneme", v.phoneme)
                put("expression", v.expression)
            })
        }
        return arr.toString()
    }

    fun visemesFromJson(raw: String): List<VisemeEvent> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        VisemeEvent(
                            timeSec = o.optDouble("timeSec", 0.0),
                            viseme = o.optString("viseme", "REST"),
                            phoneme = o.optString("phoneme", ""),
                            expression = o.optString("expression", "Neutral")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun keyframesToJson(items: List<RigKeyframe>): String {
        val arr = JSONArray()
        for (k in items) {
            val angles = JSONObject()
            k.boneAngles.forEach { (id, deg) -> angles.put(id, deg.toDouble()) }
            arr.put(JSONObject().apply {
                put("timeNorm", k.timeNorm.toDouble())
                put("label", k.label)
                put("rootOffsetY", k.rootOffsetY.toDouble())
                put("boneAngles", angles)
                put("mouthViseme", k.mouthViseme)
            })
        }
        return arr.toString()
    }

    fun keyframesFromJson(raw: String): List<RigKeyframe> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val anglesObj = o.optJSONObject("boneAngles") ?: JSONObject()
                    val angles = buildMap {
                        val keys = anglesObj.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            put(key, anglesObj.optDouble(key, 0.0).toFloat())
                        }
                    }
                    add(
                        RigKeyframe(
                            timeNorm = o.optDouble("timeNorm", 0.0).toFloat(),
                            label = o.optString("label", "Pose"),
                            rootOffsetY = o.optDouble("rootOffsetY", 0.0).toFloat(),
                            boneAngles = angles,
                            mouthViseme = o.optString("mouthViseme", "REST")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
