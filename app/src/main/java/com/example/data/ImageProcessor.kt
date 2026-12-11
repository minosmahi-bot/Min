package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ImageProcessor {
    private const val MAX_DIMENSION_PX = 800
    private const val MAX_BASE64_LENGTH = 350_000

    fun createTempCameraUri(context: Context): Uri {
        val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
        val tempFile = File.createTempFile("drawing_", ".jpg", cameraDir)
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
    }

    suspend fun compressUriToBase64(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val boundsOptions = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOptions)
                } ?: return@withContext Result.failure(IllegalStateException("تعذر قراءة الصورة المختارة"))

                val rawWidth = boundsOptions.outWidth
                val rawHeight = boundsOptions.outHeight
                if (rawWidth <= 0 || rawHeight <= 0) {
                    return@withContext Result.failure(IllegalArgumentException("ملف الصورة غير صالح"))
                }

                var sampleSize = 1
                while (rawWidth / sampleSize > MAX_DIMENSION_PX * 2 || rawHeight / sampleSize > MAX_DIMENSION_PX * 2) {
                    sampleSize *= 2
                }

                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                }
                val decoded = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                } ?: return@withContext Result.failure(IllegalStateException("تعذر فك تشفير الصورة"))

                val rotation = readExifRotation(resolver.openInputStream(uri))
                val rotated = if (rotation != 0f) {
                    val matrix = Matrix().apply { postRotate(rotation) }
                    Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                        .also { if (it !== decoded) decoded.recycle() }
                } else {
                    decoded
                }

                val longestEdge = max(rotated.width, rotated.height)
                val scaled = if (longestEdge > MAX_DIMENSION_PX) {
                    val scale = MAX_DIMENSION_PX.toFloat() / longestEdge.toFloat()
                    val targetW = (rotated.width * scale).roundToInt().coerceAtLeast(1)
                    val targetH = (rotated.height * scale).roundToInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(rotated, targetW, targetH, true)
                        .also { if (it !== rotated) rotated.recycle() }
                } else {
                    rotated
                }

                var quality = 78
                var base64Result = ""
                val outputStream = ByteArrayOutputStream()
                while (quality >= 35) {
                    outputStream.reset()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
                    val candidate = Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
                    base64Result = candidate
                    if (candidate.length <= MAX_BASE64_LENGTH) {
                        break
                    }
                    quality -= 12
                }
                scaled.recycle()

                if (base64Result.length !in 10..450_000) {
                    return@withContext Result.failure(
                        IllegalArgumentException("حجم الصورة كبير جداً بعد الضغط، يرجى اختيار صورة أخرى")
                    )
                }
                Result.success(base64Result)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun decodeBase64ToBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val clean = base64.substringAfter("base64,", base64)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun readExifRotation(stream: InputStream?): Float {
        if (stream == null) return 0f
        return try {
            stream.use { input ->
                val exif = ExifInterface(input)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }
        } catch (_: Exception) {
            0f
        }
    }
}
