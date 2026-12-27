package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageCompressor {

    private const val MAX_DIMENSION = 640
    private const val MAX_BASE64_CHARS = 220_000

    private val decodedCache = LruCache<String, ImageBitmap>(30)

    suspend fun compressUriToBase64(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val contentResolver = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                } ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected image."))

                val maxSide = max(bounds.outWidth, bounds.outHeight)
                if (maxSide <= 0) {
                    return@withContext Result.failure(IllegalArgumentException("Invalid image dimensions."))
                }

                var sampleSize = 1
                while (maxSide / sampleSize > MAX_DIMENSION * 2) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val rawBitmap = contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext Result.failure(IllegalArgumentException("Could not decode image."))

                val scaled = scaleDownIfNeeded(rawBitmap, MAX_DIMENSION)
                if (scaled !== rawBitmap) rawBitmap.recycle()

                var quality = 78
                var encoded = ""
                var working = scaled
                try {
                    while (quality >= 30) {
                        val out = ByteArrayOutputStream()
                        working.compress(Bitmap.CompressFormat.JPEG, quality, out)
                        val bytes = out.toByteArray()
                        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                        if (b64.length <= MAX_BASE64_CHARS) {
                            encoded = b64
                            break
                        }
                        quality -= 12
                    }
                    if (encoded.isEmpty()) {
                        val smaller = scaleDownIfNeeded(working, 380)
                        if (smaller !== working) {
                            working.recycle()
                            working = smaller
                        }
                        val out = ByteArrayOutputStream()
                        working.compress(Bitmap.CompressFormat.JPEG, 42, out)
                        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                        if (b64.length <= MAX_BASE64_CHARS) {
                            encoded = b64
                        }
                    }
                } finally {
                    working.recycle()
                }

                if (encoded.isEmpty()) {
                    Result.failure(IllegalStateException("Image is too large to send. Please pick another photo."))
                } else {
                    Result.success(encoded)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun peekDecodedBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        val key = base64.hashCode().toString() + "_" + base64.length
        return decodedCache.get(key)
    }

    fun decodeBase64ToImageBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        val key = base64.hashCode().toString() + "_" + base64.length
        decodedCache.get(key)?.let { return it }
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val imageBitmap = bmp.asImageBitmap()
            decodedCache.put(key, imageBitmap)
            imageBitmap
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
