package de.nico.vidapp.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

class Thumb(val bitmap: Bitmap?, val durationMs: Long?)

/** Vorschaubilder + Videolänge, im Speicher und im App-Cache zwischengespeichert. */
object Thumbs {
    private val cache = object : LruCache<String, Thumb>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: String, value: Thumb): Int = (value.bitmap?.byteCount ?: 0) + 64
    }
    private val gate = Semaphore(3)

    private fun cacheKey(item: VideoItem) = "${item.path}|${item.modified}|${item.size}"

    fun peek(item: VideoItem): Thumb? = cache.get(cacheKey(item))

    suspend fun load(ctx: Context, item: VideoItem): Thumb = withContext(Dispatchers.IO) {
        val k = cacheKey(item)
        cache.get(k)?.let { return@withContext it }
        val dir = File(ctx.cacheDir, "thumbs").apply { mkdirs() }
        val h = md5(k)
        val img = File(dir, "$h.jpg")
        val meta = File(dir, "$h.txt")
        if (meta.exists()) {
            val d = runCatching { meta.readText().trim().toLong() }.getOrNull()?.takeIf { it > 0 }
            val bmp = if (img.exists()) BitmapFactory.decodeFile(img.path) else null
            val t = Thumb(bmp, d)
            cache.put(k, t)
            return@withContext t
        }
        val t = gate.withPermit { extract(item.file) }
        runCatching {
            t.bitmap?.let { b -> FileOutputStream(img).use { b.compress(Bitmap.CompressFormat.JPEG, 82, it) } }
            meta.writeText((t.durationMs ?: -1L).toString())
        }
        cache.put(k, t)
        t
    }

    private fun extract(f: File): Thumb {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(f.absolutePath)
            val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            val at = if (d != null && d > 3000) 1_000_000L else 0L
            val frame = r.getFrameAtTime(at, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: r.frameAtTime
            Thumb(frame?.let { scale(it, 400) }, d)
        } catch (e: Exception) {
            Thumb(null, null)
        } finally {
            runCatching { r.release() }
        }
    }

    private fun scale(b: Bitmap, w: Int): Bitmap {
        if (b.width <= w) return b
        val h = (b.height * w.toFloat() / b.width).toInt().coerceAtLeast(1)
        val s = Bitmap.createScaledBitmap(b, w, h, true)
        if (s !== b) b.recycle()
        return s
    }

    private fun md5(s: String): String =
        MessageDigest.getInstance("MD5").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
