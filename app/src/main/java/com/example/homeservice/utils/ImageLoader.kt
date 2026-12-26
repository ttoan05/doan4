package com.example.homeservice.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.view.View
import android.widget.ImageView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Lightweight zero-dependency image loader with memory LRU cache + disk cache
 * for Cloudinary HTTPS URLs and bundled drawable fallbacks.
 */
object ImageLoader {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val memoryCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt().coerceAtLeast(4 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun load(
        imageView: ImageView,
        url: String?,
        fallbackRes: Int? = null,
        maxSizePx: Int = 720,
        fallbackView: View? = null
    ) {
        val cleanUrl = url?.trim().orEmpty()
        imageView.tag = cleanUrl

        if (cleanUrl.isEmpty() || (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://"))) {
            if (fallbackRes != null) {
                imageView.setImageResource(fallbackRes)
                imageView.visibility = View.VISIBLE
                fallbackView?.visibility = View.GONE
            } else {
                imageView.setImageDrawable(null)
                imageView.visibility = View.GONE
                fallbackView?.visibility = View.VISIBLE
            }
            return
        }

        val cacheKey = "${cleanUrl}_$maxSizePx"
        val cached = memoryCache.get(cacheKey)
        if (cached != null) {
            imageView.setImageBitmap(cached)
            imageView.visibility = View.VISIBLE
            fallbackView?.visibility = View.GONE
            return
        }

        if (fallbackRes != null) {
            imageView.setImageResource(fallbackRes)
            imageView.visibility = View.VISIBLE
            fallbackView?.visibility = View.GONE
        } else {
            imageView.visibility = View.INVISIBLE
            fallbackView?.visibility = View.VISIBLE
        }

        val appContext = imageView.context.applicationContext
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                loadFromDiskOrNetwork(appContext, cleanUrl, maxSizePx)
            }
            if (imageView.tag != cleanUrl) return@launch
            if (bitmap != null) {
                memoryCache.put(cacheKey, bitmap)
                imageView.alpha = 0f
                imageView.setImageBitmap(bitmap)
                imageView.visibility = View.VISIBLE
                fallbackView?.visibility = View.GONE
                imageView.animate().alpha(1f).setDuration(180L).start()
            } else if (fallbackRes != null) {
                imageView.setImageResource(fallbackRes)
                imageView.visibility = View.VISIBLE
                fallbackView?.visibility = View.GONE
            } else {
                imageView.visibility = View.GONE
                fallbackView?.visibility = View.VISIBLE
            }
        }
    }

    private fun loadFromDiskOrNetwork(context: Context, url: String, maxSizePx: Int): Bitmap? {
        val diskFile = cacheFileFor(context, url)
        if (diskFile.exists() && diskFile.length() > 0L) {
            decodeSampled(diskFile.readBytes(), maxSizePx)?.let { return it }
            diskFile.delete()
        }

        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = true
            }
            if (conn.responseCode !in 200..299) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) return null
            runCatching {
                diskFile.parentFile?.mkdirs()
                diskFile.writeBytes(bytes)
            }
            decodeSampled(bytes, maxSizePx)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun decodeSampled(bytes: ByteArray, maxSizePx: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxSizePx * 2 ||
                bounds.outHeight / sampleSize > maxSizePx * 2
            ) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun cacheFileFor(context: Context, url: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        val hex = digest.joinToString("") { "%02x".format(it) }
        return File(File(context.cacheDir, "hs_img_cache"), "$hex.img")
    }
}
