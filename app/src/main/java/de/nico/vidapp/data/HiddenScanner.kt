package de.nico.vidapp.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Ein Ordner auf dem Handy, dessen Videos nicht in der Galerie erscheinen. */
data class HiddenFolder(val dir: File, val videos: List<VideoItem>) {
    val shortPath: String
        get() = dir.absolutePath.removePrefix(Vault.storage.absolutePath).ifEmpty { "/" }
}

/**
 * Durchsucht den Speicher nach Ordnern mit .nomedia-Datei oder versteckten Ordnern (Name beginnt mit Punkt)
 * und sammelt alle Videos darin – auch versteckte Einzeldateien.
 */
object HiddenScanner {
    suspend fun scan(): List<HiddenFolder> = withContext(Dispatchers.IO) {
        val base = Vault.storage
        val vault = Vault.root.absolutePath
        val result = mutableListOf<HiddenFolder>()

        fun walk(dir: File, parentHidden: Boolean, depth: Int) {
            if (depth > 12) return
            val children = dir.listFiles() ?: return
            val hidden = parentHidden || (depth > 0 && dir.name.startsWith(".")) ||
                children.any { it.name == ".nomedia" }
            val vids = children.filter { f ->
                f.isFile && (hidden || f.name.startsWith(".")) && VideoFiles.isVideo(f)
            }
            if (vids.isNotEmpty()) {
                result += HiddenFolder(dir, vids.map { VideoItem.of(it) }.sortedByDescending { it.modified })
            }
            children.forEach { c ->
                if (!c.isDirectory) return@forEach
                if (depth == 0 && c.name == "Android") return@forEach
                if (c.absolutePath == vault) return@forEach
                walk(c, hidden, depth + 1)
            }
        }

        walk(base, false, 0)
        result.sortedByDescending { it.videos.size }
    }
}
