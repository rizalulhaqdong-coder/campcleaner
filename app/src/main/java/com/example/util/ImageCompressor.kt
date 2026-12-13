package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min

object ImageCompressor {
    private val bitmapCache = LruCache<Int, Bitmap>(40)

    suspend fun compressUriToBase64(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }
                val rawW = boundsOpts.outWidth
                val rawH = boundsOpts.outHeight
                if (rawW <= 0 || rawH <= 0) {
                    return@withContext Result.failure(IllegalArgumentException("Gagal membaca dimensi gambar."))
                }

                var sampleSize = 1
                while (rawW / sampleSize > 720 && rawH / sampleSize > 720) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext Result.failure(IllegalArgumentException("Gagal membuka gambar."))

                val cropSize = min(decoded.width, decoded.height)
                val xOffset = (decoded.width - cropSize) / 2
                val yOffset = (decoded.height - cropSize) / 2
                val square = Bitmap.createBitmap(decoded, xOffset, yOffset, cropSize, cropSize)
                if (square != decoded) decoded.recycle()

                val targetDim = min(360, cropSize)
                val scaled = if (cropSize != targetDim) {
                    Bitmap.createScaledBitmap(square, targetDim, targetDim, true).also {
                        square.recycle()
                    }
                } else {
                    square
                }

                var quality = 82
                var bytes: ByteArray
                do {
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    bytes = out.toByteArray()
                    quality -= 12
                } while (bytes.size > 110_000 && quality >= 30)

                scaled.recycle()
                val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                Result.success("data:image/jpeg;base64,$encoded")
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun decodeBase64(data: String?): Bitmap? {
        if (data.isNullOrBlank()) return null
        val key = data.hashCode()
        bitmapCache.get(key)?.let { return it }
        return try {
            val pureBase64 = data.substringAfter("base64,", data)
            val bytes = Base64.decode(pureBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { bmp ->
                bitmapCache.put(key, bmp)
            }
        } catch (_: Exception) {
            null
        }
    }
}
