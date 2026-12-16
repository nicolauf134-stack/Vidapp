package de.nico.vidapp.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** Ein Video – entweder im VidApp-Tresor oder irgendwo versteckt auf dem Handy. */
data class VideoItem(
    val path: String,
    val name: String,
    /** Ordner im Tresor, null = "Unsortiert" bzw. außerhalb des Tresors */
    val folder: String?,
    val size: Long,
    val modified: Long,
    /** Schlüssel für Favoriten (relativ im Tresor, sonst absoluter Pfad) */
    val key: String,
) {
    val file: File get() = File(path)
    val displayName: String
        get() = if (name.contains('.') && !name.startsWith(".")) name.substringBeforeLast('.') else name

    companion object {
        fun of(f: File, folder: String? = null) =
            VideoItem(f.absolutePath, f.name, folder, f.length(), f.lastModified(), Vault.key(f))
    }
}

/**
 * Der Tresor: /Interner Speicher/VidApp
 * Jeder Ordner darin bekommt eine .nomedia-Datei, damit die Galerie die Videos nicht anzeigt.
 * Favoriten liegen in VidApp/.vidapp/favoriten.txt – bleiben also auch nach einer Neuinstallation erhalten.
 */
object Vault {
    @Suppress("DEPRECATION")
    val storage: File get() = Environment.getExternalStorageDirectory()
    val root: File get() = File(storage, "VidApp")
    private val metaDir: File get() = File(root, ".vidapp")
    private val favFile: File get() = File(metaDir, "favoriten.txt")

    fun ensure() {
        root.mkdirs()
        metaDir.mkdirs()
        ensureNomedia(root)
        folderDirs().forEach { ensureNomedia(it) }
    }

    fun ensureNomedia(dir: File) {
        val f = File(dir, ".nomedia")
        if (!f.exists()) runCatching { f.createNewFile() }
    }

    fun key(f: File): String {
        val r = root.absolutePath + "/"
        val p = f.absolutePath
        return if (p.startsWith(r)) p.removePrefix(r) else p
    }

    fun folderDirs(): List<File> =
        root.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()

    fun loadVideos(): List<VideoItem> {
        val list = mutableListOf<VideoItem>()
        root.listFiles()?.forEach { f ->
            if (f.isFile && VideoFiles.isVideo(f)) list += VideoItem.of(f, null)
        }
        folderDirs().forEach { d ->
            d.listFiles()?.forEach { f ->
                if (f.isFile && VideoFiles.isVideo(f)) list += VideoItem.of(f, d.name)
            }
        }
        return list.sortedByDescending { it.modified }
    }

    // ---------- Favoriten ----------

    fun loadFavorites(): Set<String> = runCatching {
        if (!favFile.exists()) emptySet()
        else favFile.readLines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }.getOrDefault(emptySet())

    fun saveFavorites(set: Set<String>) {
        metaDir.mkdirs()
        favFile.writeText(set.sorted().joinToString("\n"))
    }

    // ---------- Ordner ----------

    fun cleanName(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().trimStart('.').trim()

    fun dirOf(folder: String?): File {
        val dir = if (folder == null) root else File(root, cleanName(folder))
        dir.mkdirs()
        ensureNomedia(dir)
        return dir
    }

    fun createFolder(name: String): String {
        val n = cleanName(name)
        if (n.isEmpty()) throw IOException("Ungültiger Name")
        val d = File(root, n)
        if (d.exists()) throw IOException("Ordner „$n“ gibt es schon")
        if (!d.mkdirs()) throw IOException("Ordner konnte nicht angelegt werden")
        ensureNomedia(d)
        return n
    }

    fun renameFolder(old: String, newName: String): String {
        val n = cleanName(newName)
        if (n.isEmpty()) throw IOException("Ungültiger Name")
        if (n == old) return n
        val src = File(root, old)
        val dst = File(root, n)
        if (dst.exists()) throw IOException("Ordner „$n“ gibt es schon")
        if (!src.renameTo(dst)) throw IOException("Umbenennen fehlgeschlagen")
        val favs = loadFavorites().map { if (it.startsWith("$old/")) "$n/" + it.removePrefix("$old/") else it }
        saveFavorites(favs.toSet())
        return n
    }

    /** Löscht den Ordner – die Videos darin wandern nach "Unsortiert". */
    fun deleteFolder(name: String) {
        val dir = File(root, name)
        val favs = loadFavorites().toMutableSet()
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.name != ".nomedia") {
                val oldKey = key(f)
                val dest = moveFile(f, root)
                if (favs.remove(oldKey)) favs += key(dest)
            }
        }
        saveFavorites(favs)
        File(dir, ".nomedia").delete()
        if (!dir.deleteRecursively()) throw IOException("Ordner konnte nicht gelöscht werden")
    }

    // ---------- Videos ----------

    fun uniqueFile(dir: File, name: String): File {
        var f = File(dir, name)
        if (!f.exists()) return f
        val base = name.substringBeforeLast('.', name)
        val ext = if (name.contains('.') && !name.startsWith(".")) "." + name.substringAfterLast('.') else ""
        var i = 2
        while (true) {
            f = File(dir, "$base ($i)$ext")
            if (!f.exists()) return f
            i++
        }
    }

    private fun moveFile(src: File, dir: File): File {
        val dest = uniqueFile(dir, src.name)
        if (!src.renameTo(dest)) {
            src.copyTo(dest)
            src.delete()
        }
        return dest
    }

    fun move(items: List<VideoItem>, folder: String?) {
        val dir = dirOf(folder)
        val favs = loadFavorites().toMutableSet()
        items.forEach { item ->
            if (item.file.parentFile?.absolutePath == dir.absolutePath) return@forEach
            val dest = moveFile(item.file, dir)
            if (favs.remove(item.key)) favs += key(dest)
        }
        saveFavorites(favs)
    }

    fun delete(items: List<VideoItem>): Int {
        val favs = loadFavorites().toMutableSet()
        var n = 0
        items.forEach { item ->
            if (item.file.delete()) {
                n++
                favs.remove(item.key)
            }
        }
        saveFavorites(favs)
        return n
    }

    /** Kopiert Videos (z. B. aus versteckten Ordnern) in den Tresor. */
    fun copyIn(items: List<VideoItem>, folder: String?, progress: (Int) -> Unit): Int {
        val dir = dirOf(folder)
        var n = 0
        items.forEachIndexed { i, item ->
            progress(i)
            val dest = uniqueFile(dir, item.name)
            val tmp = File(dir, ".${dest.name}.part")
            try {
                item.file.copyTo(tmp, overwrite = true)
                if (!tmp.renameTo(dest)) throw IOException("Speichern fehlgeschlagen")
                n++
            } catch (e: Exception) {
                tmp.delete()
            }
        }
        return n
    }

    /** Speichert ein Video aus der Galerie / Dateiauswahl im Tresor. */
    fun importUri(ctx: Context, uri: Uri, folder: String?): File {
        val dir = dirOf(folder)
        val name = cleanName(queryName(ctx, uri) ?: "Video_${System.currentTimeMillis()}.mp4")
            .ifEmpty { "Video_${System.currentTimeMillis()}.mp4" }
        val dest = uniqueFile(dir, name)
        val tmp = File(dir, ".${dest.name}.part")
        try {
            val input = ctx.contentResolver.openInputStream(uri) ?: throw IOException("Datei nicht lesbar")
            input.use { inp -> FileOutputStream(tmp).use { out -> inp.copyTo(out, 1 shl 20) } }
            if (!tmp.renameTo(dest)) throw IOException("Speichern fehlgeschlagen")
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
        return dest
    }

    private fun queryName(ctx: Context, uri: Uri): String? {
        var name: String? = runCatching {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
            }
        }.getOrNull()
        if (name == null) name = uri.lastPathSegment?.substringAfterLast('/')
        if (name != null && !name.contains('.')) {
            val ext = ctx.contentResolver.getType(uri)?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            if (ext != null) name = "$name.$ext"
        }
        return name
    }
}
