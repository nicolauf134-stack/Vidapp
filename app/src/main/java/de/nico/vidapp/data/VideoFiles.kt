package de.nico.vidapp.data

import java.io.File
import java.io.FileInputStream

/** Erkennt Videos – auch Dateien ohne oder mit falscher Endung (z. B. aus Privat-Safe-Ordnern). */
object VideoFiles {
    private val VIDEO_EXT = setOf(
        "mp4", "m4v", "mkv", "webm", "mov", "3gp", "3g2", "avi", "ts", "mts", "m2ts",
        "flv", "wmv", "mpg", "mpeg", "vob", "ogv"
    )
    private val NON_VIDEO_EXT = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "avif", "dng", "raw",
        "txt", "json", "xml", "db", "db-journal", "db-wal", "db-shm", "log", "nomedia", "pdf",
        "zip", "rar", "7z", "apk", "mp3", "m4a", "aac", "wav", "ogg", "opus", "flac", "amr",
        "tmp", "part", "ini", "html", "htm", "js", "css", "thumb", "thumbnail", "srt", "vtt"
    )
    private val IMAGE_BRANDS = setOf("heic", "heix", "hevc", "mif1", "msf1", "avif", "avis", "M4A ", "M4B ")

    fun isVideo(f: File): Boolean {
        val n = f.name
        if (n == ".nomedia" || n.endsWith(".part")) return false
        val ext = if (n.contains('.')) n.substringAfterLast('.').lowercase() else ""
        if (ext in VIDEO_EXT) return true
        if (ext in NON_VIDEO_EXT) return false
        return sniff(f)
    }

    /** Schaut in die ersten Bytes der Datei, ob es ein Video ist. */
    private fun sniff(f: File): Boolean {
        if (f.length() < 32 * 1024) return false
        return try {
            val b = ByteArray(12)
            val read = FileInputStream(f).use { it.read(b) }
            if (read < 12) return false
            val ftyp = String(b, 4, 4, Charsets.ISO_8859_1)
            val brand = String(b, 8, 4, Charsets.ISO_8859_1)
            when {
                ftyp == "ftyp" -> brand !in IMAGE_BRANDS
                b[0] == 0x1A.toByte() && b[1] == 0x45.toByte() && b[2] == 0xDF.toByte() && b[3] == 0xA3.toByte() -> true
                String(b, 0, 4, Charsets.ISO_8859_1) == "RIFF" && brand == "AVI " -> true
                b[0] == 0x00.toByte() && b[1] == 0x00.toByte() && b[2] == 0x01.toByte() && b[3] == 0xBA.toByte() -> true
                String(b, 0, 3, Charsets.ISO_8859_1) == "FLV" -> true
                else -> false
            }
        } catch (e: Exception) {
            false
        }
    }
}
