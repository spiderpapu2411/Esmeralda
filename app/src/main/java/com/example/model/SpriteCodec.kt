package com.example.model

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.os.Build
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
 * Interactive, non-destructive background analysis & cutout session for a single image.
 * Keeps original pixels intact so the user can tweak sensitivity, protect/restore body
 * parts with a brush, or zap trapped background regions with a magic wand.
 */
class SmartBgSession internal constructor(
    val width: Int,
    val height: Int,
    val originalPixels: IntArray,
    val hasTransparentBorder: Boolean
) {
    val pixelCount: Int = width * height
    val protectedMask: BooleanArray = BooleanArray(pixelCount)
    val manualEraseMask: BooleanArray = BooleanArray(pixelCount)

    fun clearManualEdits() {
        protectedMask.fill(false)
        manualEraseMask.fill(false)
    }

    /**
     * Paints a circular brush onto the mask.
     * - protect = true  -> restores & locks body pixels against auto-removal
     * - protect = false -> manually erases stray background pixels
     */
    fun applyBrush(cx: Int, cy: Int, radius: Int, protect: Boolean) {
        val r2 = radius * radius
        val minY = (cy - radius).coerceAtLeast(0)
        val maxY = (cy + radius).coerceAtMost(height - 1)
        val minX = (cx - radius).coerceAtLeast(0)
        val maxX = (cx + radius).coerceAtMost(width - 1)
        for (y in minY..maxY) {
            val dy = y - cy
            val row = y * width
            for (x in minX..maxX) {
                val dx = x - cx
                if (dx * dx + dy * dy <= r2) {
                    val idx = row + x
                    if (protect) {
                        protectedMask[idx] = true
                        manualEraseMask[idx] = false
                    } else {
                        manualEraseMask[idx] = true
                        protectedMask[idx] = false
                    }
                }
            }
        }
    }

    /**
     * Magic-wand flood-fill starting at (sx, sy) to erase a trapped background region
     * (like between legs or arms) without touching protected body parts.
     */
    fun magicEraseAt(sx: Int, sy: Int, tolerance: Int) {
        if (sx !in 0 until width || sy !in 0 until height) return
        val startIdx = sy * width + sx
        val seedColor = originalPixels[startIdx]
        if (android.graphics.Color.alpha(seedColor) < 20) return
        val sr = android.graphics.Color.red(seedColor)
        val sg = android.graphics.Color.green(seedColor)
        val sb = android.graphics.Color.blue(seedColor)
        val stepLimit = maxOf(14.0, tolerance * 0.72)

        val visited = BooleanArray(pixelCount)
        val queue = ArrayDeque<Int>()
        visited[startIdx] = true
        queue.addLast(startIdx)

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            if (protectedMask[idx]) continue
            val cur = originalPixels[idx]
            manualEraseMask[idx] = true
            val x = idx % width
            val y = idx / width
            val neighbors = arrayOf(
                if (x > 0) idx - 1 else -1,
                if (x < width - 1) idx + 1 else -1,
                if (y > 0) idx - width else -1,
                if (y < height - 1) idx + width else -1
            )
            for (n in neighbors) {
                if (n < 0 || visited[n] || protectedMask[n]) continue
                val nc = originalPixels[n]
                if (android.graphics.Color.alpha(nc) < 20) continue
                val seedDist = SpriteCodec.colorDistance(nc, sr, sg, sb)
                val localDist = SpriteCodec.colorDistanceBetween(cur, nc)
                if (seedDist <= tolerance.toDouble() && localDist <= stepLimit) {
                    visited[n] = true
                    queue.addLast(n)
                }
            }
        }
    }

    /**
     * Produces preview ARGB pixels using conservative edge-aware flood-fill from borders,
     * respecting user-protected body areas and magic-wand erasures.
     */
    fun computeCutoutPixels(autoRemoveBg: Boolean, tolerance: Int, protectEdges: Boolean): IntArray {
        val out = originalPixels.copyOf()
        if (autoRemoveBg && tolerance > 0) {
            val bgSeeds = SpriteCodec.detectBorderBgSeeds(originalPixels, width, height)
            if (bgSeeds.isNotEmpty()) {
                val visited = BooleanArray(pixelCount)
                val queue = ArrayDeque<Int>()
                // Tighter neighbor jump barrier when protectEdges is on prevents leaking into white eyes/bellies/light clothes
                val stepLimit = if (protectEdges) {
                    maxOf(10.0, tolerance * 0.58)
                } else {
                    maxOf(18.0, tolerance * 0.90)
                }

                fun matchesAnySeed(pixel: Int): Boolean {
                    if (android.graphics.Color.alpha(pixel) < 120) return true
                    for (seed in bgSeeds) {
                        if (SpriteCodec.colorDistance(pixel, seed[0], seed[1], seed[2]) <= tolerance.toDouble()) {
                            return true
                        }
                    }
                    return false
                }

                fun trySeed(x: Int, y: Int) {
                    val idx = y * width + x
                    if (visited[idx] || protectedMask[idx]) return
                    if (matchesAnySeed(originalPixels[idx])) {
                        visited[idx] = true
                        queue.addLast(idx)
                    }
                }

                for (x in 0 until width) {
                    trySeed(x, 0)
                    trySeed(x, height - 1)
                }
                for (y in 1 until height - 1) {
                    trySeed(0, y)
                    trySeed(width - 1, y)
                }

                while (queue.isNotEmpty()) {
                    val idx = queue.removeFirst()
                    if (protectedMask[idx]) continue
                    val cur = originalPixels[idx]
                    out[idx] = android.graphics.Color.TRANSPARENT
                    val x = idx % width
                    val y = idx / width

                    fun tryStep(nx: Int, ny: Int) {
                        if (nx !in 0 until width || ny !in 0 until height) return
                        val nIdx = ny * width + nx
                        if (visited[nIdx] || protectedMask[nIdx]) return
                        val nextPx = originalPixels[nIdx]
                        if (android.graphics.Color.alpha(nextPx) < 120) {
                            visited[nIdx] = true
                            queue.addLast(nIdx)
                            return
                        }
                        if (!matchesAnySeed(nextPx)) return
                        // Gradient/edge barrier stops right at character outlines or subtle body shading changes
                        val jump = SpriteCodec.colorDistanceBetween(cur, nextPx)
                        if (jump <= stepLimit) {
                            visited[nIdx] = true
                            queue.addLast(nIdx)
                        }
                    }

                    tryStep(x - 1, y)
                    tryStep(x + 1, y)
                    tryStep(x, y - 1)
                    tryStep(x, y + 1)
                }
            }
        }

        // Apply manual overrides last: user's brush always wins!
        for (i in 0 until pixelCount) {
            when {
                protectedMask[i] -> out[i] = originalPixels[i]
                manualEraseMask[i] -> out[i] = android.graphics.Color.TRANSPARENT
            }
        }
        return out
    }

    fun buildPreviewBitmap(autoRemoveBg: Boolean, tolerance: Int, protectEdges: Boolean): Bitmap {
        val pixels = computeCutoutPixels(autoRemoveBg, tolerance, protectEdges)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, width, 0, 0, width, height)
        return bmp
    }

    /**
     * Finalizes the sprite at the chosen target resolution (`0` = keep original dimensions
     * up to `MAX_IMPORT_CANVAS`), optionally trimming transparent margins and centering.
     */
    fun exportBase64(
        autoRemoveBg: Boolean,
        tolerance: Int,
        protectEdges: Boolean,
        trimAndCenter: Boolean,
        targetSize: Int,
        maxBase64Length: Int
    ): Pair<String, Bitmap> {
        val cutout = buildPreviewBitmap(autoRemoveBg, tolerance, protectEdges)
        val prepared = if (trimAndCenter) {
            val side = if (targetSize > 0) targetSize else maxOf(width, height)
            SpriteCodec.trimAndFitSquare(cutout, side, padPx = if (side >= 96) 2 else 1)
        } else if (targetSize > 0) {
            SpriteCodec.fitWithinSquarePreservingAspect(cutout, targetSize)
        } else {
            cutout
        }
        val b64 = SpriteCodec.encodeBitmapToBase64(prepared, maxBase64Length)
        return b64 to prepared
    }
}

/**
 * Encodes/decodes high-resolution pixel-art & imported sprites (PNG / WebP Lossless)
 * with generous Firestore-safe limits and smart, body-safe background removal.
 */
object SpriteCodec {
    const val EDITOR_SIZE = 32
    val EDITOR_SIZES = listOf(16, 32, 64, 96, 128)
    const val MIN_CUSTOM_EDITOR_SIZE = 8
    const val MAX_CUSTOM_EDITOR_SIZE = 256
    val IMPORT_SIZES = listOf(0, 64, 96, 128, 192, 256, 384, 512) // 0 = Original
    const val MAX_IMPORT_CANVAS = 512
    const val DEFAULT_BG_TOLERANCE = 22

    // Dedicated asset documents can store larger high-res sprites cleanly (< 1 MiB doc limit)
    const val MAX_ASSET_BASE64_LENGTH = 720_000
    // Creatures carry up to 4 sprite slots in a single doc (4 * 220 KB = 880 KB < 1 MiB)
    const val MAX_CREATURE_BASE64_LENGTH = 220_000
    const val MAX_BASE64_LENGTH = MAX_ASSET_BASE64_LENGTH

    private val bitmapCache = LruCache<String, ImageBitmap>(64)

    fun encodePixelsToBase64(
        pixels: IntArray,
        size: Int = EDITOR_SIZE,
        maxBase64Length: Int = MAX_ASSET_BASE64_LENGTH
    ): String {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        return encodeBitmapToBase64(bmp, maxBase64Length)
    }

    @Suppress("DEPRECATION")
    fun encodeBitmapToBase64(
        bitmap: Bitmap,
        maxBase64Length: Int = MAX_ASSET_BASE64_LENGTH
    ): String {
        val stream = ByteArrayOutputStream()

        // 1. Crisp lossless PNG first
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        var encoded = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
        if (encoded.length <= maxBase64Length) return encoded

        // 2. Lossless WebP (much smaller than PNG for large sprites, zero quality loss)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            stream.reset()
            bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 100, stream)
            encoded = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= maxBase64Length) return encoded
        }

        // 3. High-quality WebP with alpha preservation (supports very high resolutions!)
        for (quality in listOf(94, 86, 76, 66)) {
            stream.reset()
            val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.WEBP
            }
            bitmap.compress(fmt, quality, stream)
            encoded = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= maxBase64Length) return encoded
        }

        // 4. Last resort: gently scale down proportionally preserving aspect ratio
        var cur = bitmap
        while (maxOf(cur.width, cur.height) > 64) {
            val nextMax = (maxOf(cur.width, cur.height) * 0.78f).toInt().coerceAtLeast(64)
            cur = fitWithinMaxSide(cur, nextMax, filter = true)
            stream.reset()
            val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.WEBP
            }
            cur.compress(fmt, 84, stream)
            encoded = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= maxBase64Length) return encoded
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
            if (side <= 0) EDITOR_SIZE else side.coerceIn(MIN_CUSTOM_EDITOR_SIZE, MAX_CUSTOM_EDITOR_SIZE)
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

    /**
     * Loads any image from Gallery or Files into an interactive SmartBgSession (up to 512px)
     * without cropping or destroying pixels yet.
     */
    suspend fun createBgSessionFromUri(
        context: Context,
        uri: Uri,
        maxSide: Int = MAX_IMPORT_CANVAS
    ): Result<SmartBgSession> = withContext(Dispatchers.IO) {
        try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalArgumentException("No se pudo leer el archivo."))
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: return@withContext Result.failure(IllegalArgumentException("Formato de imagen no válido."))
            Result.success(buildSessionFromBitmap(decoded, maxSide))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createBgSessionFromBase64(
        base64: String,
        maxSide: Int = MAX_IMPORT_CANVAS
    ): Result<SmartBgSession> = withContext(Dispatchers.IO) {
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return@withContext Result.failure(IllegalArgumentException("Sprite inválido."))
            Result.success(buildSessionFromBitmap(decoded, maxSide))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Wraps an already cropped Bitmap (e.g. from the Sprite Sheet Cutter) into an interactive
     * SmartBgSession so the user can fine-tune cutout/resolution before saving.
     */
    suspend fun createBgSessionFromBitmap(
        bitmap: Bitmap,
        maxSide: Int = MAX_IMPORT_CANVAS
    ): SmartBgSession = withContext(Dispatchers.Default) {
        buildSessionFromBitmap(bitmap, maxSide)
    }

    /**
     * Decodes any-size image safely using bounds checking + inSampleSize so large sprite sheets
     * never trigger OutOfMemoryError.
     */
    suspend fun decodeSampledBitmapFromUri(
        context: Context,
        uri: Uri,
        maxSide: Int = 2048
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            } ?: return@withContext Result.failure(IllegalArgumentException("No se pudo leer el archivo."))
            val outW = boundsOpts.outWidth
            val outH = boundsOpts.outHeight
            if (outW <= 0 || outH <= 0) {
                return@withContext Result.failure(IllegalArgumentException("Formato de imagen no válido."))
            }
            var sample = 1
            while (maxOf(outW / sample, outH / sample) > maxSide * 2) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext Result.failure(IllegalArgumentException("No se pudo decodificar la imagen."))
            val fitted = fitWithinMaxSide(decoded, maxSide, filter = maxOf(decoded.width, decoded.height) > 1024)
            Result.success(fitted)
        } catch (e: OutOfMemoryError) {
            Result.failure(IllegalStateException("Imagen demasiado grande para la memoria disponible."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Encodes a battle background image preserving its natural landscape aspect ratio
     * up to 1024px wide within Firestore's dedicated asset limit.
     */
    suspend fun encodeBattleBgFromUri(
        context: Context,
        uri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        val loaded = decodeSampledBitmapFromUri(context, uri, maxSide = 960)
        loaded.mapCatching { bmp ->
            encodeBitmapToBase64(bmp, MAX_ASSET_BASE64_LENGTH)
        }
    }

    private fun buildSessionFromBitmap(decoded: Bitmap, maxSide: Int): SmartBgSession {
        val longest = maxOf(decoded.width, decoded.height)
        // Use nearest-neighbor downscaling for small/pixel-art-sized sources, smooth for huge photos
        val useFilter = longest > 720
        val workBmp = fitWithinMaxSide(decoded, maxSide, filter = useFilter)
            .copy(Bitmap.Config.ARGB_8888, false)
        val w = workBmp.width
        val h = workBmp.height
        val pixels = IntArray(w * h)
        workBmp.getPixels(pixels, 0, w, 0, 0, w, h)

        var borderTotal = 0
        var borderTransparent = 0
        for (x in 0 until w) {
            borderTotal += 2
            if (android.graphics.Color.alpha(pixels[x]) < 120) borderTransparent++
            if (android.graphics.Color.alpha(pixels[(h - 1) * w + x]) < 120) borderTransparent++
        }
        for (y in 1 until h - 1) {
            borderTotal += 2
            if (android.graphics.Color.alpha(pixels[y * w]) < 120) borderTransparent++
            if (android.graphics.Color.alpha(pixels[y * w + (w - 1)]) < 120) borderTransparent++
        }
        val alreadyTransparent = borderTotal > 0 && borderTransparent >= borderTotal * 0.25f
        return SmartBgSession(w, h, pixels, alreadyTransparent)
    }

    internal fun fitWithinMaxSide(src: Bitmap, maxSide: Int, filter: Boolean = true): Bitmap {
        val w = src.width
        val h = src.height
        val longest = maxOf(w, h)
        if (longest <= maxSide) return src
        val ratio = maxSide.toFloat() / longest.toFloat()
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, nw, nh, filter)
    }

    internal fun fitWithinSquarePreservingAspect(src: Bitmap, targetSize: Int): Bitmap {
        val w = src.width
        val h = src.height
        val scale = minOf(targetSize.toFloat() / w.toFloat(), targetSize.toFloat() / h.toFloat())
        val dw = (w * scale).toInt().coerceAtLeast(1)
        val dh = (h * scale).toInt().coerceAtLeast(1)
        val isUpscale = scale >= 1f
        val scaled = Bitmap.createScaledBitmap(src, dw, dh, !isUpscale && maxOf(w, h) > 320)
        val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val dx = (targetSize - dw) / 2f
        val dy = (targetSize - dh) / 2f
        val paint = Paint().apply { isFilterBitmap = false }
        canvas.drawBitmap(scaled, dx, dy, paint)
        return out
    }

    internal fun trimAndFitSquare(src: Bitmap, targetSize: Int, padPx: Int): Bitmap {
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
                if (android.graphics.Color.alpha(pixels[rowOff + x]) > 20) {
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
        val isUpscale = scale >= 1f
        val scaled = Bitmap.createScaledBitmap(cropped, dw, dh, !isUpscale && maxOf(cw, ch) > 320)

        val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val dx = (targetSize - dw) / 2f
        val dy = (targetSize - dh) / 2f
        val paint = Paint().apply { isFilterBitmap = false }
        canvas.drawBitmap(scaled, dx, dy, paint)
        return out
    }

    internal fun colorDistance(pixel: Int, sr: Int, sg: Int, sb: Int): Double {
        val dr = android.graphics.Color.red(pixel) - sr
        val dg = android.graphics.Color.green(pixel) - sg
        val db = android.graphics.Color.blue(pixel) - sb
        return sqrt(0.30 * dr * dr + 0.59 * dg * dg + 0.11 * db * db)
    }

    internal fun colorDistanceBetween(p1: Int, p2: Int): Double {
        val dr = android.graphics.Color.red(p1) - android.graphics.Color.red(p2)
        val dg = android.graphics.Color.green(p1) - android.graphics.Color.green(p2)
        val db = android.graphics.Color.blue(p1) - android.graphics.Color.blue(p2)
        return sqrt(0.30 * dr * dr + 0.59 * dg * dg + 0.11 * db * db)
    }

    /**
     * Finds up to 2 genuine background colors along the outer border and corners.
     * Uses finer quantization (step 12) and higher consensus (18% of border pixels) so
     * a character limb touching an edge never gets mistaken for the background.
     */
    internal fun detectBorderBgSeeds(pixels: IntArray, w: Int, h: Int): List<IntArray> {
        val bucketCounts = HashMap<Int, Int>()
        val bucketSums = HashMap<Int, LongArray>()

        fun sample(x: Int, y: Int, weight: Int = 1) {
            val c = pixels[y * w + x]
            if (android.graphics.Color.alpha(c) < 180) return
            val r = android.graphics.Color.red(c)
            val g = android.graphics.Color.green(c)
            val b = android.graphics.Color.blue(c)
            val key = ((r / 12) shl 12) or ((g / 12) shl 6) or (b / 12)
            bucketCounts[key] = (bucketCounts[key] ?: 0) + weight
            val acc = bucketSums.getOrPut(key) { LongArray(4) }
            acc[0] += r.toLong() * weight
            acc[1] += g.toLong() * weight
            acc[2] += b.toLong() * weight
            acc[3] += weight.toLong()
        }

        // Corners get slightly extra weight because backgrounds almost always occupy corners
        val cw = (minOf(w, h) / 14).coerceIn(1, 6)
        for (y in 0 until cw) {
            for (x in 0 until cw) {
                sample(x, y, 2)
                sample(w - 1 - x, y, 2)
                sample(x, h - 1 - y, 2)
                sample(w - 1 - x, h - 1 - y, 2)
            }
        }
        for (x in 0 until w) {
            sample(x, 0)
            sample(x, h - 1)
        }
        for (y in 1 until h - 1) {
            sample(0, y)
            sample(w - 1, y)
        }

        if (bucketCounts.isEmpty()) return emptyList()
        val total = bucketCounts.values.sum()
        return bucketCounts.entries
            .sortedByDescending { it.value }
            .take(2)
            .filterIndexed { idx, entry ->
                idx == 0 || entry.value >= total * 0.18f
            }
            .map { (k, _) ->
                val acc = bucketSums[k]!!
                val cnt = acc[3].coerceAtLeast(1L)
                intArrayOf((acc[0] / cnt).toInt(), (acc[1] / cnt).toInt(), (acc[2] / cnt).toInt())
            }
    }

    /**
     * Generates a clean 12x12 pixel silhouette mask (no copyrighted creature shapes!)
     * used as an editable placeholder slot until the user uploads/draws a sprite.
     */
    fun silhouetteGrid(styleId: Int): List<String> = when (styleId % 4) {
        0 -> listOf(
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
        1 -> listOf(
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
        2 -> listOf(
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
        else -> listOf(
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
