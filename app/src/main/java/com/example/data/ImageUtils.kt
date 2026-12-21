package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Zero-permission helper for compressing images selected via Android Photo Picker
 * into compact JPEG Base64 strings safe to persist in Firestore documents (well under 1MB).
 */
object ImageUtils {
    suspend fun compressUriToBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int = 640,
        quality: Int = 62,
        maxBase64Length: Int = 175_000,
    ): String? = withContext(Dispatchers.IO) {
        try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            var sample = 1
            while (max(bounds.outWidth / sample, bounds.outHeight / sample) > maxDimension) {
                sample *= 2
            }
            val decoded = BitmapFactory.decodeByteArray(
                rawBytes, 0, rawBytes.size,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return@withContext null

            val ratio = maxDimension.toFloat() / max(decoded.width, decoded.height).coerceAtLeast(1)
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).toInt().coerceAtLeast(1),
                    (decoded.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else decoded

            var q = quality
            var encoded = ""
            while (q >= 30) {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, q, out)
                encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                if (encoded.length <= maxBase64Length) break
                q -= 10
            }
            if (encoded.length <= maxBase64Length) encoded else null
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
}
