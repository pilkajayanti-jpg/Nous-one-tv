package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageCompressionHelper {
    private const val MAX_DIMENSION_PX = 760
    private const val MAX_ENCODED_BYTES = 240_000

    suspend fun compressUriToDataUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }

            val origWidth = boundsOptions.outWidth
            val origHeight = boundsOptions.outHeight
            if (origWidth <= 0 || origHeight <= 0) {
                return@withContext Result.failure(IllegalArgumentException("Foto tidak dapat dibaca."))
            }

            var inSampleSize = 1
            val longest = max(origWidth, origHeight)
            while (longest / inSampleSize > MAX_DIMENSION_PX * 2) {
                inSampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext Result.failure(IllegalStateException("Gagal memuat gambar dari perangkat."))

            val scale = if (max(decoded.width, decoded.height) > MAX_DIMENSION_PX) {
                MAX_DIMENSION_PX.toFloat() / max(decoded.width, decoded.height).toFloat()
            } else 1f

            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                ).also {
                    if (it != decoded) decoded.recycle()
                }
            } else decoded

            var quality = 80
            var jpegBytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                jpegBytes = out.toByteArray()
                quality -= 12
            } while (jpegBytes.size > MAX_ENCODED_BYTES && quality >= 30)

            scaled.recycle()
            val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
            Result.success("data:image/jpeg;base64,$base64")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeDataUriBytes(dataUri: String?): ByteArray? {
        if (dataUri.isNullOrBlank()) return null
        if (!dataUri.startsWith("data:image") || !dataUri.contains("base64,")) return null
        return try {
            val base64Part = dataUri.substringAfter("base64,")
            Base64.decode(base64Part, Base64.DEFAULT)
        } catch (_: Exception) {
            null
        }
    }
}
