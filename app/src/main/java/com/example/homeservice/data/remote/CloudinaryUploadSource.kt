package com.example.homeservice.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.homeservice.utils.Constants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Upload anh truc tiep len Cloudinary bang unsigned upload preset
 * (thay the Firebase Storage). Tu dong nen JPEG toi uu truoc khi gui.
 */
class CloudinaryUploadSource {

    suspend fun uploadImage(
        context: Context,
        imageUri: Uri,
        folder: String = Constants.CLOUDINARY_FOLDER_ROOT,
        publicId: String = UUID.randomUUID().toString(),
        maxDimensionPx: Int = 1280,
        jpegQuality: Int = 82
    ): String = withContext(Dispatchers.IO) {
        val imageBytes = readAndCompressJpeg(context, imageUri, maxDimensionPx, jpegQuality)
        val fileName = "$publicId.jpg"

        val boundary = "----HomeServiceBoundary${UUID.randomUUID()}"
        val lineEnd = "\r\n"
        val twoHyphens = "--"

        val connection = (URL(Constants.CLOUDINARY_UPLOAD_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doInput = true
            doOutput = true
            useCaches = false
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }

        try {
            DataOutputStream(connection.outputStream).use { out ->
                fun writeFormField(name: String, value: String) {
                    out.writeBytes("$twoHyphens$boundary$lineEnd")
                    out.writeBytes("Content-Disposition: form-data; name=\"$name\"$lineEnd$lineEnd")
                    out.writeBytes(value)
                    out.writeBytes(lineEnd)
                }

                writeFormField("upload_preset", Constants.CLOUDINARY_UPLOAD_PRESET)
                writeFormField("folder", folder)
                writeFormField("public_id", publicId)

                out.writeBytes("$twoHyphens$boundary$lineEnd")
                out.writeBytes(
                    "Content-Disposition: form-data; name=\"file\"; filename=\"$fileName\"$lineEnd"
                )
                out.writeBytes("Content-Type: image/jpeg$lineEnd$lineEnd")
                out.write(imageBytes)
                out.writeBytes(lineEnd)

                out.writeBytes("$twoHyphens$boundary$twoHyphens$lineEnd")
                out.flush()
            }

            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

            if (statusCode !in 200..299) {
                val message = try {
                    JSONObject(responseText).optJSONObject("error")?.optString("message")
                } catch (_: Exception) {
                    null
                }
                throw IllegalStateException(
                    message?.takeIf { it.isNotBlank() }
                        ?: "Upload ảnh lên Cloudinary thất bại (HTTP $statusCode)."
                )
            }

            val json = JSONObject(responseText)
            json.optString("secure_url").takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Cloudinary không trả về đường dẫn ảnh.")
        } finally {
            connection.disconnect()
        }
    }

    private fun readAndCompressJpeg(
        context: Context,
        imageUri: Uri,
        maxDimensionPx: Int,
        jpegQuality: Int
    ): ByteArray {
        val resolver = context.contentResolver
        val rawBytes = resolver.openInputStream(imageUri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("Không thể đọc dữ liệu ảnh đã chọn.")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return rawBytes

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDimensionPx * 2 ||
            bounds.outHeight / sampleSize > maxDimensionPx * 2
        ) {
            sampleSize *= 2
        }
        val decoded = BitmapFactory.decodeByteArray(
            rawBytes,
            0,
            rawBytes.size,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        ) ?: return rawBytes

        val maxSide = maxOf(decoded.width, decoded.height)
        val scaled = if (maxSide > maxDimensionPx) {
            val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
            val w = (decoded.width * scale).toInt().coerceAtLeast(1)
            val h = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, w, h, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        return try {
            ByteArrayOutputStream().use { bos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality, bos)
                bos.toByteArray()
            }
        } finally {
            scaled.recycle()
        }
    }
}
