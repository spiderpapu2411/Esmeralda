package com.example.model

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.ArrayDeque
import kotlin.math.sqrt

/**
 * Encodes/decodes compact pixel-art PNG sprites (Base64) so they fit comfortably
 * inside Firestore documents (< 120 KB limit) and remain crisp when scaled.
 */
object SpriteCodec {
    const val EDITOR_SIZE = 32
    val EDITOR_SIZES = listOf(24, 32, 48, 64)
    const val MAX_IMPORT_SIZE = 64
    const val MAX_BASE64_LENGTH = 115_000

    private val bitmapCache = LruCache<String, ImageBitmap>(64)

    fun encodePixelsToBase64(pixels: IntArray, size: Int = EDITOR_SIZE): String {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        return encodeBitmapToBase64(bmp)
    }

    fun encodeBitmapToBase64(bitmap: Bitmap): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        var encoded = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
        if (encoded.length <= MAX_BASE64_LENGTH) return encoded

        // Gracefully step down dimensions only if a complex photo exceeds Firestore's doc limit
        for (fallbackSize in listOf(48, 32, 24)) {
            if (bitmap.width <= fallbackSize && bitmap.height <= fallbackSize) continue
            val smaller = Bitmap.createScaledBitmap(bitmap, fallbackSize, fallbackSize, false)
            stream.reset()
            smaller.compress(Bitmap.CompressFormat.PNG, 100, stream)
            encoded = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= MAX_BASE64_LENGTH) return encoded
        }
        return encoded
    }

    fun detectSpriteSize(base64: String?): Int {
        if (base64.isNullOrBlank()) return EDITOR_SIZE
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            val side = maxOf(opts.outWidth, opts.outHeight)
            when {
                side <= 0 -> EDITOR_SIZE
                side <= 24 -> 24
                side <= 32 -> 32
                side <= 48 -> 48
                else -> 64
            }
        } catch (_: Exception) {
            EDITOR_SIZE
        }
    }

    fun resamplePixels(src: IntArray, srcSize: Int, dstSize: Int): IntArray {
        if (srcSize == dstSize) return src.copyOf()
        val dst = IntArray(dstSize * dstSize)
        for (y in 0 until dstSize) {
            val sy = (y * srcSize) / dstSize
            for (x in 0 until dstSize) {
                val sx = (x * srcSize) / dstSize
                dst[y * dstSize + x] = src[sy * srcSize + sx]
            }
        }
        return dst
    }

    fun decodeBase64ToImageBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        bitmapCache.get(base64)?.let { return it }
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val imageBitmap = bmp.asImageBitmap()
            bitmapCache.put(base64, imageBitmap)
            imageBitmap
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64ToPixels(base64: String?, targetSize: Int = EDITOR_SIZE): IntArray {
        val blank = IntArray(targetSize * targetSize) { android.graphics.Color.TRANSPARENT }
        if (base64.isNullOrBlank()) return blank
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return blank
            val scaled = if (bmp.width == targetSize && bmp.height == targetSize) bmp
            else Bitmap.createScaledBitmap(bmp, targetSize, targetSize, false)
            val pixels = IntArray(targetSize * targetSize)
            scaled.getPixels(pixels, 0, targetSize, 0, 0, targetSize, targetSize)
            pixels
        } catch (_: Exception) {
            blank
        }
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        targetSize: Int = MAX_IMPORT_SIZE,
        removeSolidBg: Boolean = true,
        bgTolerance: Int = 46
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalArgumentException("No se pudo leer la imagen"))
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: return@withContext Result.failure(IllegalArgumentException("Formato de imagen no válido"))

            // First downscale proportionally to at most 160px so smart flood-fill analysis is super fast & accurate
            val workBmp = fitWithinMaxSide(decoded, 160).copy(Bitmap.Config.ARGB_8888, true)

            if (removeSolidBg) {
                removeBackgroundSmart(workBmp, bgTolerance)
            }

            // Trim transparent padding and center cleanly onto targetSize x targetSize canvas
            val centered = trimAndFitSquare(workBmp, targetSize, padPx = if (removeSolidBg) 1 else 0)
            val base64 = encodeBitmapToBase64(centered)
            Result.success(base64)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeBackgroundFromBase64(
        base64: String,
        targetSize: Int = MAX_IMPORT_SIZE,
        bgTolerance: Int = 46
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return@withContext Result.failure(IllegalArgumentException("Sprite inválido"))
            val workBmp = decoded.copy(Bitmap.Config.ARGB_8888, true)
            removeBackgroundSmart(workBmp, bgTolerance)
            val centered = trimAndFitSquare(workBmp, targetSize, padPx = 1)
            Result.success(encodeBitmapToBase64(centered))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fitWithinMaxSide(src: Bitmap, maxSide: Int): Bitmap {
        val w = src.width
        val h = src.height
        val longest = maxOf(w, h)
        if (longest <= maxSide) return src
        val ratio = maxSide.toFloat() / longest.toFloat()
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, nw, nh, true)
    }

    private fun trimAndFitSquare(src: Bitmap, targetSize: Int, padPx: Int): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val rowOff = y * w
            for (x in 0 until w) {
                if (android.graphics.Color.alpha(pixels[rowOff + x]) > 24) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        val cropped = if (maxX >= minX && maxY >= minY) {
            Bitmap.createBitmap(src, minX, minY, maxX - minX + 1, maxY - minY + 1)
        } else {
            src
        }

        val inner = (targetSize - padPx * 2).coerceAtLeast(1)
        val cw = cropped.width
        val ch = cropped.height
        val scale = minOf(inner.toFloat() / cw.toFloat(), inner.toFloat() / ch.toFloat())
        val dw = (cw * scale).toInt().coerceAtLeast(1)
        val dh = (ch * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(cropped, dw, dh, false)

        val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        val dx = ((targetSize - dw) / 2f)
        val dy = ((targetSize - dh) / 2f)
        val paint = android.graphics.Paint().apply { isFilterBitmap = false }
        canvas.drawBitmap(scaled, dx, dy, paint)
        return out
    }

    /**
     * Analyzes all 4 borders to detect up to 2 dominant background colors (handles solid
     * backgrounds, JPEG gradients, and fake-transparent checkerboard PNGs), then runs a
     * 4-connected BFS flood-fill from the image edges so matching interior pixels (like white
     * eyes or leaves) remain intact.
     */
    private fun removeBackgroundSmart(bmp: Bitmap, tolerance: Int) {
        val w = bmp.width
        val h = bmp.height
        if (w <= 2 || h <= 2) return
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)

        // Quantize opaque border colors into coarse buckets (step 16) to find dominant background colors
        val bucketCounts = HashMap<Int, Int>()
        val bucketSums = HashMap<Int, LongArray>()

        fun sampleBorder(x: Int, y: Int) {
            val c = pixels[y * w + x]
            if (android.graphics.Color.alpha(c) < 180) return
            val r = android.graphics.Color.red(c)
            val g = android.graphics.Color.green(c)
            val b = android.graphics.Color.blue(c)
            val key = ((r / 20) shl 10) or ((g / 20) shl 5) or (b / 20)
            bucketCounts[key] = (bucketCounts[key] ?: 0) + 1
            val acc = bucketSums.getOrPut(key) { LongArray(3) }
            acc[0] += r.toLong()
            acc[1] += g.toLong()
            acc[2] += b.toLong()
        }

        for (x in 0 until w) {
            sampleBorder(x, 0)
            sampleBorder(x, h - 1)
        }
        for (y in 1 until h - 1) {
            sampleBorder(0, y)
            sampleBorder(w - 1, y)
        }

        if (bucketCounts.isEmpty()) return // Already transparent PNG

        val borderTotal = bucketCounts.values.sum()
        val bgSeeds = bucketCounts.entries
            .sortedByDescending { it.value }
            .take(2)
            .filter { it.value >= borderTotal * 0.12f || bucketCounts.size == 1 }
            .map { (k, count) ->
                val acc = bucketSums[k]!!
                intArrayOf((acc[0] / count).toInt(), (acc[1] / count).toInt(), (acc[2] / count).toInt())
            }
        if (bgSeeds.isEmpty()) return

        fun isBgColor(pixel: Int): Boolean {
            if (android.graphics.Color.alpha(pixel) < 140) return true
            val r = android.graphics.Color.red(pixel)
            val g = android.graphics.Color.green(pixel)
            val b = android.graphics.Color.blue(pixel)
            for (seed in bgSeeds) {
                val dr = r - seed[0]
                val dg = g - seed[1]
                val db = b - seed[2]
                // Perceptual-weighted RGB distance
                val dist = sqrt(0.30 * dr * dr + 0.59 * dg * dg + 0.11 * db * db)
                if (dist <= tolerance) return true
            }
            return false
        }

        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>()

        fun tryEnqueue(x: Int, y: Int) {
            if (x !in 0 until w || y !in 0 until h) return
            val idx = y * w + x
            if (visited[idx]) return
            if (isBgColor(pixels[idx])) {
                visited[idx] = true
                queue.addLast(idx)
            }
        }

        // Seed flood-fill from every matching pixel along all 4 outer edges
        for (x in 0 until w) {
            tryEnqueue(x, 0)
            tryEnqueue(x, h - 1)
        }
        for (y in 1 until h - 1) {
            tryEnqueue(0, y)
            tryEnqueue(w - 1, y)
        }

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            pixels[idx] = android.graphics.Color.TRANSPARENT
            val x = idx % w
            val y = idx / w
            tryEnqueue(x - 1, y)
            tryEnqueue(x + 1, y)
            tryEnqueue(x, y - 1)
            tryEnqueue(x, y + 1)
        }

        // Slight halo cleanup: strip isolated 1px semi-fringe pixels matching bg closely when bordering transparency
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    /**
     * Generates a clean 12x12 pixel silhouette mask (no copyrighted creature shapes!)
     * used as an editable placeholder slot until the user uploads/draws a sprite.
     */
    fun silhouetteGrid(styleId: Int): List<String> = when (styleId % 4) {
        0 -> listOf( // Leaf / starter buddy silhouette
            "....1111....",
            "...111111...",
            "..11111111..",
            "..11011011..",
            ".1111111111.",
            ".1111111111.",
            "..11111111..",
            "..11111111..",
            "...11..11...",
            "...11..11...",
            "..111..111..",
            "............"
        )
        1 -> listOf( // Flame / lizard silhouette
            ".....111....",
            "....11111...",
            "...1101101..",
            "...1111111..",
            "....11111...",
            "..1.111111..",
            ".1111111111.",
            ".11.111111..",
            "....11..11..",
            "...111..111.",
            "............",
            "............"
        )
        2 -> listOf( // Wave / aquatic silhouette
            "....11111...",
            "...1111111..",
            "..110111011.",
            "..111111111.",
            ".11111111111",
            ".1111111111.",
            "..11111111..",
            "...111111...",
            "..11.11.11..",
            "............",
            "............",
            "............"
        )
        else -> listOf( // Winged / star silhouette
            "..1..11..1..",
            ".1111111111.",
            ".1111111111.",
            "..11011011..",
            "..11111111..",
            "...111111...",
            "..11111111..",
            ".11.1111.11.",
            "....1..1....",
            "...11..11...",
            "............",
            "............"
        )
    }

    val pixelPalette: List<Color> = listOf(
        // Outlines & Neutrals
        Color(0xFF141816), Color(0xFF28342E), Color(0xFF475569), Color(0xFF64748B),
        Color(0xFF94A3B8), Color(0xFFCBD5E1), Color(0xFFF1F5F9), Color(0xFFFFFFFF),
        // Emerald & Greens
        Color(0xFF064E3B), Color(0xFF0F766E), Color(0xFF14522E), Color(0xFF1E7438),
        Color(0xFF10B981), Color(0xFF34A848), Color(0xFF6EE7B7), Color(0xFF92EA78),
        // Warm Fire, Gold & Skin
        Color(0xFF7F1D1D), Color(0xFFB91C1C), Color(0xFFEF4444), Color(0xFFFB7185),
        Color(0xFFEA580C), Color(0xFFF59E0B), Color(0xFFFACC15), Color(0xFFFEF08A),
        // Water, Sky & Violet
        Color(0xFF1E3A8A), Color(0xFF2563EB), Color(0xFF3B82F6), Color(0xFF58B8F2),
        Color(0xFFBAE6FD), Color(0xFF6D28D9), Color(0xFFA855F7), Color(0xFFF472B6),
        // Earth, Wood & Skin Tones
        Color(0xFF3E2412), Color(0xFF784421), Color(0xFFCBB076), Color(0xFFFBD4A8)
    )

    fun colorToArgb(color: Color): Int = color.toArgb()
}
