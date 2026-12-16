package de.nico.vidapp.data

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.io.IOException

data class ExportProgress(
    val running: Boolean = false,
    val finished: Boolean = false,
    val total: Int = 0,
    val done: Int = 0,
    val current: String = "",
    val copied: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val bytesTotal: Long = 0,
    val bytesDone: Long = 0,
    val error: String? = null,
) {
    val fraction: Float
        get() = when {
            bytesTotal > 0 -> (bytesDone.toFloat() / bytesTotal).coerceIn(0f, 1f)
            total > 0 -> done.toFloat() / total
            else -> 0f
        }
}

/**
 * Kopiert Videos auf einen USB-Stick (oder jeden anderen gewählten Ordner).
 * Die VidApp-Ordner werden dort als Unterordner angelegt.
 * Videos, die schon da sind (gleicher Name + gleiche Größe), werden übersprungen.
 */
object Exporter {
    suspend fun run(
        ctx: Context,
        tree: Uri,
        items: List<VideoItem>,
        update: (ExportProgress) -> Unit,
    ): ExportProgress = withContext(Dispatchers.IO) {
        var p = ExportProgress(running = true, total = items.size, bytesTotal = items.sumOf { it.size })
        update(p)

        val maybeRoot = DocumentFile.fromTreeUri(ctx, tree)
        if (maybeRoot == null || !maybeRoot.exists() || !maybeRoot.canWrite()) {
            p = p.copy(
                running = false, finished = true,
                error = "Ziel nicht erreichbar – ist der USB-Stick angesteckt? Sonst bitte das Ziel neu wählen."
            )
            update(p)
            return@withContext p
        }
        val root: DocumentFile = maybeRoot
        val dirs = HashMap<String, DocumentFile>()
        val listings = HashMap<String, MutableMap<String, DocumentFile>>()

        fun dirFor(folder: String?): DocumentFile? {
            if (folder == null) return root
            dirs[folder]?.let { return it }
            val found = root.findFile(folder)
            val d = if (found != null && found.isDirectory) found else root.createDirectory(folder)
            if (d != null) dirs[folder] = d
            return d
        }

        var bytes = 0L
        for ((i, item) in items.withIndex()) {
            ensureActive()
            p = p.copy(done = i, current = item.name, bytesDone = bytes)
            update(p)

            val dir = dirFor(item.folder)
            if (dir == null) {
                p = p.copy(failed = p.failed + 1); bytes += item.size; continue
            }
            val listing = listings.getOrPut(item.folder ?: "") {
                dir.listFiles().filter { it.name != null }.associateBy { it.name!! }.toMutableMap()
            }
            val existing = listing[item.name]
            if (existing != null && existing.isFile && existing.length() == item.size) {
                p = p.copy(skipped = p.skipped + 1); bytes += item.size; continue
            }
            existing?.delete()
            val target = dir.createFile("application/octet-stream", item.name)
            if (target == null) {
                p = p.copy(failed = p.failed + 1); bytes += item.size; continue
            }
            val startBytes = bytes
            try {
                val out = ctx.contentResolver.openOutputStream(target.uri) ?: throw IOException("Kein Schreibzugriff")
                out.use { o ->
                    FileInputStream(item.file).use { input ->
                        val buf = ByteArray(1 shl 20)
                        var since = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            o.write(buf, 0, n)
                            bytes += n
                            since += n
                            if (since >= (8L shl 20)) {
                                since = 0
                                ensureActive()
                                p = p.copy(bytesDone = bytes)
                                update(p)
                            }
                        }
                    }
                }
                listing[item.name] = target
                p = p.copy(copied = p.copied + 1)
            } catch (e: CancellationException) {
                runCatching { target.delete() }
                throw e
            } catch (e: Exception) {
                runCatching { target.delete() }
                bytes = startBytes + item.size
                p = p.copy(failed = p.failed + 1)
            }
        }
        p = p.copy(running = false, finished = true, done = items.size, current = "", bytesDone = p.bytesTotal)
        update(p)
        p
    }
}
