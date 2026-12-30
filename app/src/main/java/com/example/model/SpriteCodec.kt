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
import kotlin.math.abs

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
        removeSolidBg: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalArgumentException("No se pudo leer la imagen"))
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: return@withContext Result.failure(IllegalArgumentException("Formato de imagen no válido"))

            // Center-crop square
            val edge = minOf(decoded.width, decoded.height)
            val offsetX = (decoded.width - edge) / 2
            val offsetY = (decoded.height - edge) / 2
            val square = Bitmap.createBitmap(decoded, offsetX, offsetY, edge, edge)

            // Crisp nearest-neighbor downscale to pixel art dimensions
            val pixelBmp = Bitmap.createScaledBitmap(square, targetSize, targetSize, false)
                .copy(Bitmap.Config.ARGB_8888, true)

            if (removeSolidBg) {
                stripCornerBackground(pixelBmp)
            }

            val base64 = encodeBitmapToBase64(pixelBmp)
            Result.success(base64)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun stripCornerBackground(bmp: Bitmap) {
        val w = bmp.width
        val h = bmp.height
        val corner = bmp.getPixel(0, 0)
        if (android.graphics.Color.alpha(corner) < 200) return
        val cr = android.graphics.Color.red(corner)
        val cg = android.graphics.Color.green(corner)
        val cb = android.graphics.Color.blue(corner)
        val tolerance = 32

        for (y in 0 until h) {
            for (x in 0 until w) {
                val p = bmp.getPixel(x, y)
                if (abs(android.graphics.Color.red(p) - cr) <= tolerance &&
                    abs(android.graphics.Color.green(p) - cg) <= tolerance &&
                    abs(android.graphics.Color.blue(p) - cb) <= tolerance
                ) {
                    bmp.setPixel(x, y, android.graphics.Color.TRANSPARENT)
                }
            }
        }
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
