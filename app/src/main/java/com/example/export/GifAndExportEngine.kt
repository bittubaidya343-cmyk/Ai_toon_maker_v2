package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.core.content.FileProvider
import com.example.data.DrawingFrame
import com.example.data.RigDefaults
import com.example.data.StudioCharacter
import com.example.data.StudioProject
import com.example.data.StudioScene
import com.example.data.TimelineClip
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object GifAndExportEngine {

    fun renderFrameToBitmap(
        frame: DrawingFrame,
        width: Int,
        height: Int,
        bgColorHex: String = "#0D101B"
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor(bgColorHex))

        val strokes = RigDefaults.strokesFromJson(frame.strokesJson)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        for (stroke in strokes) {
            if (stroke.points.size < 2) continue
            paint.color = if (stroke.isEraser) Color.parseColor(bgColorHex) else parseColorSafe(stroke.colorHex, Color.WHITE)
            paint.strokeWidth = stroke.width * (width / 400f)
            val path = Path()
            val p0 = stroke.points.first()
            path.moveTo(p0.x * width, p0.y * height)
            for (i in 1 until stroke.points.size) {
                val p = stroke.points[i]
                path.lineTo(p.x * width, p.y * height)
            }
            canvas.drawPath(path, paint)
        }
        return bmp
    }

    private fun parseColorSafe(hex: String, fallback: Int): Int =
        runCatching { Color.parseColor(hex) }.getOrDefault(fallback)

    /**
     * Exports drawn frames as a real ZIP archive of PNG images in cache/exports.
     */
    fun exportPngSequenceZip(
        context: Context,
        projectTitle: String,
        frames: List<DrawingFrame>,
        width: Int,
        height: Int
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = projectTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "toonmaker" }
        val outFile = File(dir, "${safeName}_frames.zip")
        ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zip ->
            val list = if (frames.isNotEmpty()) frames.sortedBy { it.frameIndex } else listOf(DrawingFrame(frameIndex = 0))
            list.forEachIndexed { idx, frame ->
                val bmp = renderFrameToBitmap(frame, width, height)
                zip.putNextEntry(ZipEntry("frame_${"%04d".format(idx + 1)}.png"))
                bmp.compress(Bitmap.CompressFormat.PNG, 95, zip)
                zip.closeEntry()
                bmp.recycle()
            }
        }
        return outFile
    }

    /**
     * Exports drawn frames as a real playable animated GIF89a file using an uncompressed-code-friendly
     * standard GIF89a block writer with clear-code LZW encoding (100% pure Kotlin, no external deps).
     */
    fun exportAnimatedGif(
        context: Context,
        projectTitle: String,
        frames: List<DrawingFrame>,
        fps: Int,
        width: Int = 360,
        height: Int = 240
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = projectTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "toonmaker" }
        val outFile = File(dir, "${safeName}.gif")
        val delayCs = (100 / fps.coerceIn(6, 30)).coerceAtLeast(3)

        val bitmaps = (if (frames.isNotEmpty()) frames.sortedBy { it.frameIndex } else listOf(DrawingFrame(frameIndex = 0)))
            .map { renderFrameToBitmap(it, width, height) }

        FileOutputStream(outFile).use { fos ->
            writeGif89a(BufferedOutputStream(fos), bitmaps, width, height, delayCs)
        }
        bitmaps.forEach { it.recycle() }
        return outFile
    }

    /**
     * Exports complete project JSON (NO secret API keys included).
     */
    fun exportProjectJson(
        context: Context,
        project: StudioProject,
        characters: List<StudioCharacter>,
        scenes: List<StudioScene>,
        frames: List<DrawingFrame>,
        clips: List<TimelineClip>
    ): File {
        val root = JSONObject().apply {
            put("format", "toonmaker_project_v1")
            put("project", JSONObject().apply {
                put("title", project.title)
                put("description", project.description)
                put("aspectRatio", project.aspectRatio)
                put("resolution", project.resolution)
                put("fps", project.fps)
                put("style", project.style)
                put("language", project.language)
                put("durationSec", project.durationSec)
                put("negativePrompt", project.negativePrompt)
            })
            put("characters", JSONArray().apply {
                characters.forEach { c ->
                    put(JSONObject().apply {
                        put("name", c.name)
                        put("prompt", c.prompt)
                        put("style", c.style)
                        put("appearanceNotes", c.appearanceNotes)
                        put("colorHex", c.colorHex)
                        put("rigBonesJson", c.rigBonesJson)
                        put("expressions", JSONArray(c.expressions))
                        put("views", JSONArray(c.views))
                        put("bodyParts", JSONArray(c.bodyParts))
                    })
                }
            })
            put("scenes", JSONArray().apply {
                scenes.sortedBy { it.orderIndex }.forEach { s ->
                    put(JSONObject().apply {
                        put("orderIndex", s.orderIndex)
                        put("title", s.title)
                        put("prompt", s.prompt)
                        put("dialogue", s.dialogue)
                        put("cameraDirection", s.cameraDirection)
                        put("characterAction", s.characterAction)
                        put("actionPreset", s.actionPreset)
                        put("durationSec", s.durationSec)
                        put("transition", s.transition)
                        put("blendMode", s.blendMode)
                        put("parallaxDepth", s.parallaxDepth)
                        put("filterPreset", s.filterPreset)
                        put("keyframesJson", s.keyframesJson)
                        put("visemesJson", s.visemesJson)
                    })
                }
            })
            put("frames", JSONArray().apply {
                frames.sortedBy { it.frameIndex }.forEach { f ->
                    put(JSONObject().apply {
                        put("frameIndex", f.frameIndex)
                        put("strokesJson", f.strokesJson)
                        put("layerMetaJson", f.layerMetaJson)
                        put("keyframe", f.keyframe)
                    })
                }
            })
            put("clips", JSONArray().apply {
                clips.forEach { cl ->
                    put(JSONObject().apply {
                        put("trackType", cl.trackType)
                        put("label", cl.label)
                        put("startSec", cl.startSec)
                        put("durationSec", cl.durationSec)
                        put("locked", cl.locked)
                        put("muted", cl.muted)
                        put("volume", cl.volume)
                        put("colorHex", cl.colorHex)
                        put("transcript", cl.transcript)
                        put("voiceLanguage", cl.voiceLanguage)
                        put("effectPreset", cl.effectPreset)
                    })
                }
            })
        }
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = project.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "toonmaker" }
        val outFile = File(dir, "${safeName}.toonmaker.json")
        outFile.writeText(root.toString(2))
        return outFile
    }

    fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
    }

    // Minimal valid GIF89a writer with fixed 64-color studio palette + clear-code LZW
    private fun writeGif89a(
        out: OutputStream,
        bitmaps: List<Bitmap>,
        width: Int,
        height: Int,
        delayCs: Int
    ) {
        // Header
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        // Logical Screen Descriptor
        writeShortLE(out, width)
        writeShortLE(out, height)
        out.write(0xF5) // Global Color Table flag=1, color res=7, sort=0, size=5 -> 64 colors (2^(5+1))
        out.write(0x00) // Background color index
        out.write(0x00) // Pixel aspect ratio

        // 64-color RGB palette (4x4x4 web-safe style cube + obsidian base at index 0)
        val palette = IntArray(64)
        var pi = 0
        for (r in 0..3) {
            for (g in 0..3) {
                for (b in 0..3) {
                    val rv = (r * 85).coerceAtMost(255)
                    val gv = (g * 85).coerceAtMost(255)
                    val bv = (b * 85).coerceAtMost(255)
                    palette[pi] = Color.rgb(rv, gv, bv)
                    out.write(rv); out.write(gv); out.write(bv)
                    pi++
                }
            }
        }

        // Netscape 2.0 looping extension (infinite loop)
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0x03, 0x01, 0x00, 0x00, 0x00))

        val pixels = IntArray(width * height)
        for (bmp in bitmaps) {
            // Graphic Control Extension
            out.write(byteArrayOf(0x21, 0xF9.toByte(), 0x04, 0x04))
            writeShortLE(out, delayCs)
            out.write(0x00) // no transparency
            out.write(0x00) // block terminator

            // Image Descriptor
            out.write(0x2C)
            writeShortLE(out, 0)
            writeShortLE(out, 0)
            writeShortLE(out, width)
            writeShortLE(out, height)
            out.write(0x00) // use global color table

            bmp.getPixels(pixels, 0, width, 0, 0, width, height)
            val indices = ByteArray(pixels.size)
            for (i in pixels.indices) {
                val c = pixels[i]
                val r = (Color.red(c) + 42) / 85
                val g = (Color.green(c) + 42) / 85
                val b = (Color.blue(c) + 42) / 85
                indices[i] = ((r.coerceIn(0, 3) shl 4) or (g.coerceIn(0, 3) shl 2) or b.coerceIn(0, 3)).toByte()
            }

            // LZW Minimum Code Size = 6 (64 colors -> clear=64, end=65, 7-bit codes)
            writeUncompressedLzw(out, indices, 6)
        }

        out.write(0x3B) // Trailer
        out.flush()
    }

    private fun writeShortLE(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }

    // Valid GIF LZW stream resetting with Clear code before dictionary grows past 7 bits
    private fun writeUncompressedLzw(out: OutputStream, data: ByteArray, minCodeSize: Int) {
        val clearCode = 1 shl minCodeSize
        val eoiCode = clearCode + 1
        val codeBits = minCodeSize + 1
        out.write(minCodeSize)

        var bitBuf = 0
        var bitCount = 0
        val subBlock = ByteArray(255)
        var subLen = 0

        fun flushSubBlock() {
            if (subLen > 0) {
                out.write(subLen)
                out.write(subBlock, 0, subLen)
                subLen = 0
            }
        }

        fun emitCode(code: Int) {
            bitBuf = bitBuf or (code shl bitCount)
            bitCount += codeBits
            while (bitCount >= 8) {
                subBlock[subLen++] = (bitBuf and 0xFF).toByte()
                bitBuf = bitBuf ushr 8
                bitCount -= 8
                if (subLen == 255) flushSubBlock()
            }
        }

        emitCode(clearCode)
        var emittedSinceClear = 0
        for (b in data) {
            emitCode(b.toInt() and 0xFF)
            emittedSinceClear++
            if (emittedSinceClear >= 60) {
                emitCode(clearCode)
                emittedSinceClear = 0
            }
        }
        emitCode(eoiCode)
        if (bitCount > 0) {
            subBlock[subLen++] = (bitBuf and 0xFF).toByte()
        }
        flushSubBlock()
        out.write(0x00) // block terminator
    }
}
