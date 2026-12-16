package de.nico.vidapp.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.nico.vidapp.data.ExportProgress
import de.nico.vidapp.data.Exporter
import de.nico.vidapp.data.HiddenFolder
import de.nico.vidapp.data.HiddenScanner
import de.nico.vidapp.data.Vault
import de.nico.vidapp.data.VideoItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

data class FolderInfo(val name: String, val count: Int, val cover: VideoItem?)

sealed interface Filter {
    data object All : Filter
    data object Favorites : Filter
    data object Unsorted : Filter
    data class Folder(val name: String) : Filter
}

data class LibraryState(
    val loaded: Boolean = false,
    val videos: List<VideoItem> = emptyList(),
    val folders: List<FolderInfo> = emptyList(),
    val favorites: Set<String> = emptySet(),
    /** Favoriten, die nicht im Tresor liegen (z. B. aus versteckten Ordnern) */
    val externalFavorites: List<VideoItem> = emptyList(),
) {
    val unsorted: List<VideoItem> get() = videos.filter { it.folder == null }
    fun favoriteItems(): List<VideoItem> = videos.filter { it.key in favorites } + externalFavorites
    fun itemsFor(f: Filter): List<VideoItem> = when (f) {
        Filter.All -> videos
        Filter.Favorites -> favoriteItems()
        Filter.Unsorted -> unsorted
        is Filter.Folder -> videos.filter { it.folder == f.name }
    }
}

object Perms {
    fun has(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
}

private const val KEY_TARGET = "export_target"

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Application get() = getApplication()
    private val prefs = app.getSharedPreferences("vidapp", Context.MODE_PRIVATE)
    private val lock = Mutex()

    val hasPermission = MutableStateFlow(Perms.has(app))
    val state = MutableStateFlow(LibraryState())
    val busy = MutableStateFlow<String?>(null)
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val pendingOriginals = MutableStateFlow<List<Uri>>(emptyList())

    val hiddenScanning = MutableStateFlow(false)
    val hiddenFolders = MutableStateFlow<List<HiddenFolder>?>(null)

    val exportTarget = MutableStateFlow(prefs.getString(KEY_TARGET, null)?.let { Uri.parse(it) })
    val exportProgress = MutableStateFlow(ExportProgress())
    private var exportJob: Job? = null
    private var pendingShare: List<Uri> = emptyList()

    fun say(text: String) {
        messages.tryEmit(text)
    }

    // ---------- Start / Berechtigung ----------

    fun checkPermission() {
        val has = Perms.has(ctx)
        hasPermission.value = has
        if (has) {
            refresh()
            if (pendingShare.isNotEmpty()) {
                val u = pendingShare
                pendingShare = emptyList()
                importUris(u, null)
            }
        }
    }

    fun onShared(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (Perms.has(ctx)) importUris(uris, null) else pendingShare = uris
    }

    // ---------- Laden ----------

    private fun reload() {
        Vault.ensure()
        val videos = Vault.loadVideos()
        val favs = Vault.loadFavorites()
        val folders = Vault.folderDirs().map { d ->
            val inFolder = videos.filter { it.folder == d.name }
            FolderInfo(d.name, inFolder.size, inFolder.firstOrNull())
        }
        val external = favs.filter { it.startsWith("/") }
            .map { File(it) }
            .filter { it.isFile }
            .map { VideoItem.of(it) }
        state.value = LibraryState(true, videos, folders, favs, external)
    }

    /** Führt Datei-Arbeit nacheinander im Hintergrund aus und lädt danach neu. */
    private fun work(block: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            lock.withLock {
                try {
                    block()
                } catch (e: Exception) {
                    say("Fehler: ${e.message ?: e.javaClass.simpleName}")
                } finally {
                    busy.value = null
                    runCatching { reload() }
                }
            }
        }
    }

    fun refresh() {
        work { }
    }

    // ---------- Favoriten ----------

    fun toggleFavorites(items: List<VideoItem>) = work {
        val favs = Vault.loadFavorites().toMutableSet()
        val allFav = items.all { it.key in favs }
        if (allFav) items.forEach { favs.remove(it.key) } else items.forEach { favs.add(it.key) }
        Vault.saveFavorites(favs)
        say(if (allFav) "Aus Favoriten entfernt" else "Zu Favoriten hinzugefügt")
    }

    // ---------- Importieren ----------

    fun importUris(uris: List<Uri>, folder: String?) = work {
        val ok = mutableListOf<Uri>()
        uris.forEachIndexed { i, u ->
            busy.value = "Speichere Video ${i + 1} von ${uris.size} …"
            try {
                Vault.importUri(ctx, u, folder)
                ok += u
            } catch (e: Exception) {
                // nächstes Video
            }
        }
        val where = if (folder == null) "„Unsortiert“" else "„$folder“"
        val failed = uris.size - ok.size
        say(
            if (failed == 0) "${videoCount(ok.size)} in $where gespeichert"
            else "${ok.size} gespeichert, $failed fehlgeschlagen"
        )
        if (ok.isNotEmpty()) pendingOriginals.value = ok
    }

    fun keepOriginals() {
        pendingOriginals.value = emptyList()
    }

    /** Löscht die Originale aus der Galerie. Gibt ggf. eine System-Abfrage zurück, die bestätigt werden muss. */
    fun deleteOriginals(): IntentSender? {
        val uris = pendingOriginals.value
        pendingOriginals.value = emptyList()
        if (uris.isEmpty()) return null
        val media = uris.mapNotNull { toMediaUri(it) }
        if (Build.VERSION.SDK_INT >= 30 && media.isNotEmpty()) {
            try {
                return MediaStore.createDeleteRequest(ctx.contentResolver, media).intentSender
            } catch (e: Exception) {
                // weiter mit dem direkten Löschen
            }
        }
        var n = 0
        uris.forEach { u ->
            val deleted = runCatching { DocumentsContract.deleteDocument(ctx.contentResolver, u) }.getOrDefault(false) ||
                runCatching { ctx.contentResolver.delete(u, null, null) > 0 }.getOrDefault(false)
            if (deleted) n++
        }
        say(
            if (n == uris.size) "Originale gelöscht – sie sind nicht mehr in der Galerie"
            else "$n von ${uris.size} Originalen gelöscht – den Rest bitte in der Galerie löschen"
        )
        return null
    }

    fun onDeleteResult(ok: Boolean) {
        say(if (ok) "Originale gelöscht – sie sind nicht mehr in der Galerie" else "Originale wurden behalten")
    }

    private fun toMediaUri(u: Uri): Uri? = when {
        u.authority == MediaStore.AUTHORITY && !(u.path ?: "").contains("picker") -> u
        Build.VERSION.SDK_INT >= 29 && runCatching { DocumentsContract.isDocumentUri(ctx, u) }.getOrDefault(false) ->
            runCatching { MediaStore.getMediaUri(ctx, u) }.getOrNull()
        else -> null
    }

    // ---------- Ordner ----------

    fun createFolder(name: String) = work {
        val n = Vault.createFolder(name)
        say("Ordner „$n“ erstellt")
    }

    fun renameFolder(old: String, newName: String) = work {
        val n = Vault.renameFolder(old, newName)
        say("Umbenannt in „$n“")
    }

    fun deleteFolder(name: String) = work {
        Vault.deleteFolder(name)
        say("Ordner gelöscht – die Videos liegen jetzt in „Unsortiert“")
    }

    // ---------- Videos ----------

    fun move(items: List<VideoItem>, folder: String?) = work {
        busy.value = "Verschiebe …"
        Vault.move(items, folder)
        say("${videoCount(items.size)} nach ${if (folder == null) "„Unsortiert“" else "„${Vault.cleanName(folder)}“"} verschoben")
    }

    fun deleteVideos(items: List<VideoItem>) = work {
        val n = Vault.delete(items)
        say("${videoCount(n)} gelöscht")
    }

    fun copyIntoVault(items: List<VideoItem>, folder: String?) = work {
        val n = Vault.copyIn(items, folder) { i -> busy.value = "Kopiere ${i + 1} von ${items.size} …" }
        say("${videoCount(n)} in VidApp kopiert")
    }

    // ---------- Versteckte Videos ----------

    fun scanHidden() {
        if (hiddenScanning.value) return
        hiddenScanning.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                hiddenFolders.value = HiddenScanner.scan()
            } catch (e: Exception) {
                say("Suche fehlgeschlagen: ${e.message}")
            } finally {
                hiddenScanning.value = false
            }
        }
    }

    // ---------- USB-Sicherung ----------

    fun setExportTarget(uri: Uri) {
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        prefs.edit().putString(KEY_TARGET, uri.toString()).apply()
        exportTarget.value = uri
        exportProgress.value = ExportProgress()
    }

    /** Name des Ziels und ob es gerade erreichbar ist. */
    fun targetInfo(uri: Uri): Pair<String?, Boolean> = runCatching {
        val d = DocumentFile.fromTreeUri(ctx, uri)
        val ok = d != null && d.exists() && d.canWrite()
        Pair(d?.name, ok)
    }.getOrDefault(Pair(null, false))

    fun export(items: List<VideoItem>) {
        val t = exportTarget.value
        if (t == null) {
            say("Bitte zuerst den USB-Stick als Ziel wählen")
            return
        }
        if (exportProgress.value.running) {
            say("Sicherung läuft bereits")
            return
        }
        if (items.isEmpty()) {
            say("Keine Videos zum Sichern")
            return
        }
        exportJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                Exporter.run(ctx, t, items) { exportProgress.value = it }
            } catch (e: CancellationException) {
                exportProgress.value = exportProgress.value.copy(running = false, finished = true, error = "Sicherung abgebrochen")
                throw e
            } catch (e: Exception) {
                exportProgress.value = exportProgress.value.copy(running = false, finished = true, error = "Fehler: ${e.message}")
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
    }
}
