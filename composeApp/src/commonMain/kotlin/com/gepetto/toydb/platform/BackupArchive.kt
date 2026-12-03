package com.gepetto.toydb.platform

import okio.Path
import okio.Sink

/** True when [name] is a plain file name that is safe to write into the photo folder (no path parts or control characters). */
internal fun isValidPhotoName(name: String): Boolean {
    if (name.isEmpty() || name == "." || name == "..") return false
    if (name.contains('/') || name.contains('\\') || name.contains(':') || name.contains("..")) return false
    for (ch in name) {
        val code = ch.code
        if (code < 32 || code == 127) return false
    }
    return true
}

data class BackupPhoto(val entryName: String, val source: Path, val modified: Long)

expect object BackupArchive {
    /** Streams [textEntries] (UTF-8) then [photos] into [sink]. Sets ZipEntry.time = photo.modified. Calls [onPhoto] after each photo. Closes [sink]. */
    fun write(sink: Sink, textEntries: Map<String, String>, photos: List<BackupPhoto>, onPhoto: (done: Int, total: Int) -> Unit)

    /** Returns the text of "manifest.json", "photos.json" and every "data/<name>.json" entry (direct children of data/ only). Does not read photos. */
    fun readTextEntries(archive: Path): Map<String, String>

    /**
     * Streams every valid "images/" entry (name check, Section 5.5) into [targetDir]. Sets the modified time to [modifiedTimes][name]
     * (name without "images/"); falls back to entry.time when the name is missing and entry.time > 0.
     * [onPhoto] total = number of valid "images/" entries. Returns the count written.
     */
    fun extractPhotos(archive: Path, targetDir: Path, modifiedTimes: Map<String, Long>, onPhoto: (done: Int, total: Int) -> Unit): Int
}
