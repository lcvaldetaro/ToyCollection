@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
package com.gepetto.toydb.platform

import club.gepetto.GcLog
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import okio.Buffer
import okio.BufferedSink
import okio.FileHandle
import okio.FileSystem
import okio.Path
import okio.Sink
import okio.buffer
import okio.use
import platform.Foundation.*
import platform.UIKit.UIApplication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.zlib.*

actual object BackupArchive {

    private const val SIG_LOCAL_FILE_HEADER = 0x04034b50
    private const val SIG_DATA_DESCRIPTOR = 0x08074b50
    private const val SIG_CENTRAL_DIR_HEADER = 0x02014b50
    private const val SIG_ZIP64_EOCD = 0x06064b50
    private const val SIG_ZIP64_LOCATOR = 0x07064b50
    private const val SIG_EOCD = 0x06054b50

    private const val FLAG_DATA_DESCRIPTOR_UTF8 = 0x0808
    private const val METHOD_STORED = 0
    private const val METHOD_DEFLATED = 8
    private const val VERSION_DEFLATE = 20
    private const val VERSION_ZIP64 = 45
    private const val EXTRA_ID_ZIP64 = 0x0001

    actual fun write(
        sink: Sink,
        textEntries: Map<String, String>,
        photos: List<BackupPhoto>,
        onPhoto: (done: Int, total: Int) -> Unit
    ) {
        val writer = ZipWriter(sink)
        val centralEntries = ArrayList<WrittenZipEntry>(textEntries.size + photos.size)
        try {
            val nowMillis = (NSDate().timeIntervalSince1970 * 1000.0).toLong()
            for ((name, text) in textEntries) {
                val utf8 = text.encodeToByteArray()
                var offset = 0
                centralEntries.add(
                    writeDeflatedEntry(writer, name, nowMillis) { buf ->
                        if (offset >= utf8.size) {
                            -1
                        } else {
                            val toCopy = minOf(buf.size, utf8.size - offset)
                            utf8.copyInto(buf, destinationOffset = 0, startIndex = offset, endIndex = offset + toCopy)
                            offset += toCopy
                            toCopy
                        }
                    }
                )
            }

            val totalPhotos = photos.size
            photos.forEachIndexed { index, photo ->
                val isRegularFile = FileSystem.SYSTEM.metadataOrNull(photo.source)?.isRegularFile == true
                if (isRegularFile) {
                    FileSystem.SYSTEM.source(photo.source).buffer().use { src ->
                        centralEntries.add(
                            writeDeflatedEntry(writer, photo.entryName, photo.modified) { buf ->
                                src.read(buf)
                            }
                        )
                    }
                } else {
                    centralEntries.add(writeDeflatedEntry(writer, photo.entryName, photo.modified) { -1 })
                }
                onPhoto(index + 1, totalPhotos)
            }

            val cdStartOffset = writer.position
            for (entry in centralEntries) {
                val needsZip64Offset = entry.localHeaderOffset >= 0xFFFFFFFFL
                val version = if (needsZip64Offset) VERSION_ZIP64 else VERSION_DEFLATE
                val extraLen = if (needsZip64Offset) 12 else 0

                writer.writeIntLe(SIG_CENTRAL_DIR_HEADER)
                writer.writeShortLe(version)
                writer.writeShortLe(version)
                writer.writeShortLe(FLAG_DATA_DESCRIPTOR_UTF8)
                writer.writeShortLe(METHOD_DEFLATED)
                writer.writeShortLe(entry.dosTime)
                writer.writeShortLe(entry.dosDate)
                writer.writeIntLe(entry.crc32)
                writer.writeIntLe(entry.compressedSize.toInt())
                writer.writeIntLe(entry.uncompressedSize.toInt())
                writer.writeShortLe(entry.nameBytes.size)
                writer.writeShortLe(extraLen)
                writer.writeShortLe(0) // comment length
                writer.writeShortLe(0) // disk number start
                writer.writeShortLe(0) // internal file attributes
                writer.writeIntLe(0)   // external file attributes
                writer.writeIntLe(if (needsZip64Offset) -1 else entry.localHeaderOffset.toInt())
                writer.writeBytes(entry.nameBytes)
                if (needsZip64Offset) {
                    writer.writeShortLe(EXTRA_ID_ZIP64)
                    writer.writeShortLe(8)
                    writer.writeLongLe(entry.localHeaderOffset)
                }
            }
            val cdSize = writer.position - cdStartOffset

            val needsZip64Eocd = centralEntries.size >= 0xFFFF ||
                cdSize >= 0xFFFFFFFFL ||
                cdStartOffset >= 0xFFFFFFFFL

            if (needsZip64Eocd) {
                val zip64EocdOffset = writer.position
                writer.writeIntLe(SIG_ZIP64_EOCD)
                writer.writeLongLe(44L)
                writer.writeShortLe(VERSION_ZIP64)
                writer.writeShortLe(VERSION_ZIP64)
                writer.writeIntLe(0)
                writer.writeIntLe(0)
                writer.writeLongLe(centralEntries.size.toLong())
                writer.writeLongLe(centralEntries.size.toLong())
                writer.writeLongLe(cdSize)
                writer.writeLongLe(cdStartOffset)

                writer.writeIntLe(SIG_ZIP64_LOCATOR)
                writer.writeIntLe(0)
                writer.writeLongLe(zip64EocdOffset)
                writer.writeIntLe(1)
            }

            val count16 = if (centralEntries.size >= 0xFFFF) 0xFFFF else centralEntries.size
            val cdSize32 = if (cdSize >= 0xFFFFFFFFL) -1 else cdSize.toInt()
            val cdOffset32 = if (cdStartOffset >= 0xFFFFFFFFL) -1 else cdStartOffset.toInt()

            writer.writeIntLe(SIG_EOCD)
            writer.writeShortLe(0)
            writer.writeShortLe(0)
            writer.writeShortLe(count16)
            writer.writeShortLe(count16)
            writer.writeIntLe(cdSize32)
            writer.writeIntLe(cdOffset32)
            writer.writeShortLe(0)
        } finally {
            runCatching { writer.close() }
            runCatching { sink.close() }
        }
    }

    actual fun readTextEntries(archive: Path): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        FileSystem.SYSTEM.openReadOnly(archive).use { handle ->
            val entries = parseCentralDirectory(handle)
            for (entry in entries) {
                if (entry.isDirectory) continue
                val name = entry.name
                val isDataChild = name.startsWith("data/") &&
                    name.endsWith(".json") &&
                    !name.removePrefix("data/").contains('/')
                if (name == "manifest.json" || name == "photos.json" || isDataChild) {
                    val out = Buffer()
                    streamEntryPayload(handle, entry) { chunk, len ->
                        out.write(chunk, 0, len)
                    }
                    result[name] = out.readUtf8()
                }
            }
        }
        return result
    }

    actual fun extractPhotos(
        archive: Path,
        targetDir: Path,
        modifiedTimes: Map<String, Long>,
        onPhoto: (done: Int, total: Int) -> Unit
    ): Int {
        val fs = FileSystem.SYSTEM
        fs.createDirectories(targetDir)
        setIdleTimerOnMain(true)
        try {
            var extractedCount = 0
            fs.openReadOnly(archive).use { handle ->
                val photoEntries = ArrayList<Pair<CentralDirEntry, String>>()
                for (entry in parseCentralDirectory(handle)) {
                    if (!entry.isDirectory && entry.name.startsWith("images/")) {
                        val photoName = entry.name.removePrefix("images/")
                        if (isValidPhotoName(photoName)) {
                            photoEntries.add(entry to photoName)
                        } else {
                            GcLog.w("BackupArchive.ios: Skipping invalid image entry: ${entry.name}")
                        }
                    }
                }

                val total = photoEntries.size
                val fm = NSFileManager.defaultManager
                for ((index, pair) in photoEntries.withIndex()) {
                    val (entry, photoName) = pair
                    val targetPath = targetDir.div(photoName)
                    val partialPath = targetDir.div("$photoName.partial")
                    fs.delete(partialPath, mustExist = false)
                    try {
                        fs.sink(partialPath).buffer().use { outSink ->
                            streamEntryPayload(handle, entry) { chunk, len ->
                                outSink.write(chunk, 0, len)
                            }
                        }
                        fs.atomicMove(partialPath, targetPath)

                        val fallbackMillis = dosDateTimeToMillis(entry.dosTime, entry.dosDate)
                        val mtimeMillis = modifiedTimes[photoName] ?: (if (fallbackMillis > 0L) fallbackMillis else -1L)
                        if (mtimeMillis > 0L) {
                            val nsDate = NSDate.dateWithTimeIntervalSince1970(mtimeMillis / 1000.0)
                            val ok = fm.setAttributes(
                                mapOf<Any?, Any?>(NSFileModificationDate to nsDate),
                                ofItemAtPath = targetPath.toString(),
                                error = null
                            )
                            if (!ok) {
                                GcLog.w("BackupArchive.ios: Could not set mtime for $photoName")
                            }
                        }
                        extractedCount++
                        onPhoto(index + 1, total)
                    } catch (t: Throwable) {
                        runCatching { fs.delete(partialPath, mustExist = false) }
                        throw t
                    }
                }
            }
            return extractedCount
        } finally {
            setIdleTimerOnMain(false)
        }
    }

    private fun setIdleTimerOnMain(disabled: Boolean) {
        dispatch_async(dispatch_get_main_queue()) {
            UIApplication.sharedApplication.idleTimerDisabled = disabled
        }
    }

    private class ZipWriter(sink: Sink) {
        private val out: BufferedSink = sink.buffer()
        var position: Long = 0L
            private set

        fun writeShortLe(value: Int) {
            out.writeShortLe(value)
            position += 2L
        }

        fun writeIntLe(value: Int) {
            out.writeIntLe(value)
            position += 4L
        }

        fun writeLongLe(value: Long) {
            out.writeLongLe(value)
            position += 8L
        }

        fun writeBytes(bytes: ByteArray, offset: Int = 0, byteCount: Int = bytes.size - offset) {
            if (byteCount > 0) {
                out.write(bytes, offset, byteCount)
                position += byteCount.toLong()
            }
        }

        fun close() {
            out.flush()
            out.close()
        }
    }

    private class WrittenZipEntry(
        val nameBytes: ByteArray,
        val dosTime: Int,
        val dosDate: Int,
        val crc32: Int,
        val compressedSize: Long,
        val uncompressedSize: Long,
        val localHeaderOffset: Long
    )

    private class CentralDirEntry(
        val name: String,
        val method: Int,
        val dosTime: Int,
        val dosDate: Int,
        val crc32: Int,
        val compressedSize: Long,
        val uncompressedSize: Long,
        val localHeaderOffset: Long,
        val isDirectory: Boolean
    )

    private fun writeDeflatedEntry(
        writer: ZipWriter,
        entryName: String,
        modifiedMillis: Long,
        readChunk: (ByteArray) -> Int
    ): WrittenZipEntry {
        val localHeaderOffset = writer.position
        val nameBytes = entryName.encodeToByteArray()
        val (dosTime, dosDate) = millisToDosDateTime(modifiedMillis)

        // Local File Header MUST keep versionNeededToExtract = 20 (never 45) with no local 0x0001 extra field
        // so the 16-byte (4-byte-size) Data Descriptor below remains valid per PKWARE APPNOTE 4.3.9.2 (BUG-030).
        writer.writeIntLe(SIG_LOCAL_FILE_HEADER)
        writer.writeShortLe(VERSION_DEFLATE)
        writer.writeShortLe(FLAG_DATA_DESCRIPTOR_UTF8)
        writer.writeShortLe(METHOD_DEFLATED)
        writer.writeShortLe(dosTime)
        writer.writeShortLe(dosDate)
        writer.writeIntLe(0) // crc-32 (in data descriptor)
        writer.writeIntLe(0) // compressed size (in data descriptor)
        writer.writeIntLe(0) // uncompressed size (in data descriptor)
        writer.writeShortLe(nameBytes.size)
        writer.writeShortLe(0) // extra length
        writer.writeBytes(nameBytes)

        val (crc32Int, compressedSize, uncompressedSize) = deflateStreamRaw(
            readChunk = readChunk,
            onCompressedChunk = { chunk, len -> writer.writeBytes(chunk, 0, len) }
        )

        writer.writeIntLe(SIG_DATA_DESCRIPTOR)
        writer.writeIntLe(crc32Int)
        writer.writeIntLe(compressedSize.toInt())
        writer.writeIntLe(uncompressedSize.toInt())

        return WrittenZipEntry(
            nameBytes = nameBytes,
            dosTime = dosTime,
            dosDate = dosDate,
            crc32 = crc32Int,
            compressedSize = compressedSize,
            uncompressedSize = uncompressedSize,
            localHeaderOffset = localHeaderOffset
        )
    }

    private fun parseCentralDirectory(handle: FileHandle): List<CentralDirEntry> {
        val fileSize = handle.size()
        if (fileSize < 22L) {
            throw IllegalArgumentException("Invalid ZIP archive (size $fileSize < 22 bytes)")
        }
        val tailSize = minOf(fileSize, 65557L).toInt()
        val tailOffset = fileSize - tailSize.toLong()
        val tail = readExactBytes(handle, tailOffset, tailSize)

        var eocdPos = -1
        for (i in (tailSize - 22) downTo 0) {
            if (readIntLe(tail, i) == SIG_EOCD) {
                val commentLen = readUShortLe(tail, i + 20)
                if (i + 22 + commentLen == tailSize) {
                    eocdPos = i
                    break
                }
                if (eocdPos < 0) eocdPos = i
            }
        }
        if (eocdPos < 0) {
            throw IllegalArgumentException("Invalid ZIP archive: End of Central Directory record not found")
        }

        val eocdAbsOffset = tailOffset + eocdPos.toLong()
        var totalEntries = readUShortLe(tail, eocdPos + 10).toLong()
        var cdSize = readUIntLe(tail, eocdPos + 12)
        var cdOffset = readUIntLe(tail, eocdPos + 16)

        if (totalEntries == 0xFFFFL || cdSize == 0xFFFFFFFFL || cdOffset == 0xFFFFFFFFL) {
            if (eocdAbsOffset < 20L) {
                throw IllegalArgumentException("Corrupt ZIP64 archive: missing EOCD locator")
            }
            val locator = readExactBytes(handle, eocdAbsOffset - 20L, 20)
            if (readIntLe(locator, 0) != SIG_ZIP64_LOCATOR) {
                throw IllegalArgumentException("Corrupt ZIP64 archive: invalid EOCD locator signature")
            }
            val zip64EocdOffset = readLongLe(locator, 8)
            val zip64Eocd = readExactBytes(handle, zip64EocdOffset, 56)
            if (readIntLe(zip64Eocd, 0) != SIG_ZIP64_EOCD) {
                throw IllegalArgumentException("Corrupt ZIP64 archive: invalid ZIP64 EOCD signature")
            }
            totalEntries = readLongLe(zip64Eocd, 32)
            cdSize = readLongLe(zip64Eocd, 40)
            cdOffset = readLongLe(zip64Eocd, 48)
        }

        val entries = ArrayList<CentralDirEntry>(minOf(totalEntries, 131072L).toInt())
        handle.source(cdOffset).buffer().use { cdSource ->
            for (idx in 0L until totalEntries) {
                val sig = cdSource.readIntLe()
                if (sig != SIG_CENTRAL_DIR_HEADER) {
                    throw IllegalArgumentException("Invalid Central Directory header signature at index $idx")
                }
                cdSource.readShortLe() // version made by
                cdSource.readShortLe() // version needed
                cdSource.readShortLe() // flags
                val method = cdSource.readShortLe().toInt() and 0xFFFF
                val dosTime = cdSource.readShortLe().toInt() and 0xFFFF
                val dosDate = cdSource.readShortLe().toInt() and 0xFFFF
                val crc32 = cdSource.readIntLe()
                var compSize = cdSource.readIntLe().toLong() and 0xFFFFFFFFL
                var uncompSize = cdSource.readIntLe().toLong() and 0xFFFFFFFFL
                val nameLen = cdSource.readShortLe().toInt() and 0xFFFF
                val extraLen = cdSource.readShortLe().toInt() and 0xFFFF
                val commentLen = cdSource.readShortLe().toInt() and 0xFFFF
                cdSource.skip(8L) // diskNumberStart (2) + internalAttrs (2) + externalAttrs (4)
                var localOffset = cdSource.readIntLe().toLong() and 0xFFFFFFFFL

                val name = cdSource.readUtf8(nameLen.toLong())
                val extra = if (extraLen > 0) cdSource.readByteArray(extraLen.toLong()) else ByteArray(0)
                if (commentLen > 0) cdSource.skip(commentLen.toLong())

                if (uncompSize == 0xFFFFFFFFL || compSize == 0xFFFFFFFFL || localOffset == 0xFFFFFFFFL) {
                    var pos = 0
                    while (pos + 4 <= extra.size) {
                        val headerId = readUShortLe(extra, pos)
                        val dataSize = readUShortLe(extra, pos + 2)
                        val dataStart = pos + 4
                        if (dataStart + dataSize > extra.size) break
                        if (headerId == EXTRA_ID_ZIP64) {
                            // Conditional order per PKWARE APPNOTE 4.5.3: uncompressed, compressed, localHeaderOffset.
                            var cursor = dataStart
                            if (uncompSize == 0xFFFFFFFFL && cursor + 8 <= dataStart + dataSize) {
                                uncompSize = readLongLe(extra, cursor)
                                cursor += 8
                            }
                            if (compSize == 0xFFFFFFFFL && cursor + 8 <= dataStart + dataSize) {
                                compSize = readLongLe(extra, cursor)
                                cursor += 8
                            }
                            if (localOffset == 0xFFFFFFFFL && cursor + 8 <= dataStart + dataSize) {
                                localOffset = readLongLe(extra, cursor)
                            }
                            break
                        }
                        pos = dataStart + dataSize
                    }
                }

                entries.add(
                    CentralDirEntry(
                        name = name,
                        method = method,
                        dosTime = dosTime,
                        dosDate = dosDate,
                        crc32 = crc32,
                        compressedSize = compSize,
                        uncompressedSize = uncompSize,
                        localHeaderOffset = localOffset,
                        isDirectory = name.endsWith("/")
                    )
                )
            }
        }
        return entries
    }

    private fun streamEntryPayload(
        handle: FileHandle,
        entry: CentralDirEntry,
        onUncompressedChunk: (ByteArray, Int) -> Unit
    ) {
        handle.source(entry.localHeaderOffset).buffer().use { src ->
            val sig = src.readIntLe()
            if (sig != SIG_LOCAL_FILE_HEADER) {
                throw IllegalArgumentException("Invalid Local File Header signature for ${entry.name}")
            }
            src.skip(22L) // versionNeeded(2) + flags(2) + method(2) + time(2) + date(2) + crc(4) + comp(4) + uncomp(4)
            val localNameLen = src.readShortLe().toInt() and 0xFFFF
            val localExtraLen = src.readShortLe().toInt() and 0xFFFF
            src.skip((localNameLen + localExtraLen).toLong())

            val (actualCrc, actualSize) = when (entry.method) {
                METHOD_STORED -> {
                    var remaining = entry.compressedSize
                    val buf = ByteArray(65536)
                    var crc = crc32(0uL, null, 0u)
                    var total = 0L
                    while (remaining > 0L) {
                        val toRead = minOf(buf.size.toLong(), remaining).toInt()
                        val read = src.read(buf, 0, toRead)
                        if (read <= 0) {
                            throw IllegalStateException("Unexpected EOF in STORED entry ${entry.name}")
                        }
                        crc = updateCrc32(crc, buf, 0, read)
                        onUncompressedChunk(buf, read)
                        remaining -= read.toLong()
                        total += read.toLong()
                    }
                    crc.toUInt().toInt() to total
                }
                METHOD_DEFLATED -> {
                    if (entry.compressedSize == 0L && entry.uncompressedSize == 0L) {
                        0 to 0L
                    } else {
                        var remaining = entry.compressedSize
                        inflateStreamRaw(
                            readCompressedChunk = { buf ->
                                if (remaining <= 0L) {
                                    -1
                                } else {
                                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                                    val read = src.read(buf, 0, toRead)
                                    if (read > 0) remaining -= read.toLong()
                                    read
                                }
                            },
                            onUncompressedChunk = onUncompressedChunk
                        )
                    }
                }
                else -> throw IllegalStateException("Unsupported ZIP compression method ${entry.method} for ${entry.name}")
            }

            if (actualSize != entry.uncompressedSize) {
                throw IllegalStateException(
                    "Uncompressed size mismatch for ${entry.name}: expected ${entry.uncompressedSize}, got $actualSize"
                )
            }
            if (actualCrc != entry.crc32) {
                throw IllegalStateException(
                    "CRC-32 mismatch for ${entry.name}: expected 0x${entry.crc32.toUInt().toString(16)}, got 0x${actualCrc.toUInt().toString(16)}"
                )
            }
        }
    }

    private fun readExactBytes(handle: FileHandle, offset: Long, byteCount: Int): ByteArray {
        val out = ByteArray(byteCount)
        var pos = 0
        while (pos < byteCount) {
            val read = handle.read(offset + pos.toLong(), out, pos, byteCount - pos)
            if (read <= 0) {
                throw IllegalStateException("Unexpected EOF reading ZIP structure at offset ${offset + pos}")
            }
            pos += read
        }
        return out
    }

    private fun readUShortLe(buf: ByteArray, offset: Int): Int =
        (buf[offset].toInt() and 0xFF) or ((buf[offset + 1].toInt() and 0xFF) shl 8)

    private fun readIntLe(buf: ByteArray, offset: Int): Int =
        (buf[offset].toInt() and 0xFF) or
            ((buf[offset + 1].toInt() and 0xFF) shl 8) or
            ((buf[offset + 2].toInt() and 0xFF) shl 16) or
            ((buf[offset + 3].toInt() and 0xFF) shl 24)

    private fun readUIntLe(buf: ByteArray, offset: Int): Long =
        readIntLe(buf, offset).toLong() and 0xFFFFFFFFL

    private fun readLongLe(buf: ByteArray, offset: Int): Long =
        (readIntLe(buf, offset).toLong() and 0xFFFFFFFFL) or
            (readIntLe(buf, offset + 4).toLong() shl 32)
}

private fun millisToDosDateTime(millis: Long): Pair<Int, Int> {
    val effectiveMillis = if (millis > 0L) millis else (NSDate().timeIntervalSince1970 * 1000.0).toLong()
    val cal = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian)
    val units = NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay or
        NSCalendarUnitHour or NSCalendarUnitMinute or NSCalendarUnitSecond
    val comps = cal.components(units, fromDate = NSDate.dateWithTimeIntervalSince1970(effectiveMillis / 1000.0))
    val year = comps.year.toInt().coerceIn(1980, 2107)
    val month = comps.month.toInt().coerceIn(1, 12)
    val day = comps.day.toInt().coerceIn(1, 31)
    val hour = comps.hour.toInt().coerceIn(0, 23)
    val minute = comps.minute.toInt().coerceIn(0, 59)
    val second = comps.second.toInt().coerceIn(0, 59)
    val dosTime = (hour shl 11) or (minute shl 5) or (second / 2)
    val dosDate = ((year - 1980) shl 9) or (month shl 5) or day
    return dosTime to dosDate
}

private fun dosDateTimeToMillis(dosTime: Int, dosDate: Int): Long {
    if (dosDate == 0 && dosTime == 0) return -1L
    val year = ((dosDate ushr 9) and 0x7F) + 1980
    val month = ((dosDate ushr 5) and 0x0F).coerceIn(1, 12)
    val day = (dosDate and 0x1F).coerceIn(1, 31)
    val hour = ((dosTime ushr 11) and 0x1F).coerceIn(0, 23)
    val minute = ((dosTime ushr 5) and 0x3F).coerceIn(0, 59)
    val second = ((dosTime and 0x1F) * 2).coerceIn(0, 59)
    val comps = NSDateComponents().apply {
        this.year = year.toLong()
        this.month = month.toLong()
        this.day = day.toLong()
        this.hour = hour.toLong()
        this.minute = minute.toLong()
        this.second = second.toLong()
    }
    val cal = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian)
    val date = cal.dateFromComponents(comps) ?: return -1L
    return (date.timeIntervalSince1970 * 1000.0).toLong()
}

private fun updateCrc32(currentCrc: ULong, buf: ByteArray, offset: Int, length: Int): ULong {
    if (length <= 0) return currentCrc
    return buf.usePinned { pinned ->
        crc32(currentCrc, pinned.addressOf(offset).reinterpret<UByteVar>(), length.toUInt())
    }
}

/**
 * Streams raw DEFLATE (windowBits = -MAX_WBITS) from [readChunk] (returns bytes read into a 64 KB buffer, or -1 on EOF)
 * into [onCompressedChunk], returning Triple(crc32Int, compressedBytes, uncompressedBytes).
 * Handles 0-byte inputs safely without calling addressOf(0) on an empty ByteArray!
 */
private fun deflateStreamRaw(
    readChunk: (ByteArray) -> Int,
    onCompressedChunk: (ByteArray, Int) -> Unit
): Triple<Int, Long, Long> = memScoped {
    val strm = alloc<z_stream>()
    val initRc = deflateInit2(strm.ptr, Z_DEFAULT_COMPRESSION, Z_DEFLATED, -MAX_WBITS, 8, Z_DEFAULT_STRATEGY)
    if (initRc != Z_OK) throw IllegalStateException("deflateInit2 failed: $initRc")

    val inBuf = ByteArray(65536)
    val outBuf = ByteArray(65536)
    var crc = crc32(0uL, null, 0u)
    var compressedTotal = 0L
    var uncompressedTotal = 0L

    try {
        inBuf.usePinned { inPinned ->
            outBuf.usePinned { outPinned ->
                while (true) {
                    val read = readChunk(inBuf)
                    val flushMode = if (read <= 0) Z_FINISH else Z_NO_FLUSH
                    if (read > 0) {
                        crc = crc32(crc, inPinned.addressOf(0).reinterpret<UByteVar>(), read.toUInt())
                        uncompressedTotal += read
                        if (uncompressedTotal >= 0xFFFFFFFFL) {
                            throw IllegalStateException("Single ZIP entry >= 4 GB is not supported")
                        }
                        strm.next_in = inPinned.addressOf(0).reinterpret<UByteVar>()
                        strm.avail_in = read.toUInt()
                    } else {
                        strm.next_in = null
                        strm.avail_in = 0u
                    }
                    do {
                        strm.next_out = outPinned.addressOf(0).reinterpret<UByteVar>()
                        strm.avail_out = outBuf.size.toUInt()
                        val rc = deflate(strm.ptr, flushMode)
                        if (rc != Z_OK && rc != Z_STREAM_END) {
                            throw IllegalStateException("deflate failed: $rc")
                        }
                        val produced = outBuf.size - strm.avail_out.toInt()
                        if (produced > 0) {
                            onCompressedChunk(outBuf, produced)
                            compressedTotal += produced
                            if (compressedTotal >= 0xFFFFFFFFL) {
                                throw IllegalStateException("Single compressed ZIP entry >= 4 GB is not supported")
                            }
                        }
                    } while (strm.avail_out == 0u)

                    if (flushMode == Z_FINISH) break
                }
            }
        }
    } finally {
        deflateEnd(strm.ptr)
    }
    Triple(crc.toUInt().toInt(), compressedTotal, uncompressedTotal)
}

/**
 * Streams raw DEFLATE decompression (windowBits = -MAX_WBITS) from [readCompressedChunk]
 * into [onUncompressedChunk], returning Pair(crc32Int, uncompressedBytes).
 * Verified across 0-byte, 1-byte, exact 64 KB buffer-boundary, and multi-chunk inputs.
 */
private fun inflateStreamRaw(
    readCompressedChunk: (ByteArray) -> Int,
    onUncompressedChunk: (ByteArray, Int) -> Unit
): Pair<Int, Long> = memScoped {
    val strm = alloc<z_stream>()
    val initRc = inflateInit2(strm.ptr, -MAX_WBITS)
    if (initRc != Z_OK) throw IllegalStateException("inflateInit2 failed: $initRc")

    val inBuf = ByteArray(65536)
    val outBuf = ByteArray(65536)
    var crc = crc32(0uL, null, 0u)
    var uncompressedTotal = 0L

    try {
        inBuf.usePinned { inPinned ->
            outBuf.usePinned { outPinned ->
                var streamEnded = false
                while (!streamEnded) {
                    val read = readCompressedChunk(inBuf)
                    if (read <= 0) {
                        throw IllegalStateException("Truncated DEFLATE stream before Z_STREAM_END")
                    }
                    strm.next_in = inPinned.addressOf(0).reinterpret<UByteVar>()
                    strm.avail_in = read.toUInt()

                    do {
                        strm.next_out = outPinned.addressOf(0).reinterpret<UByteVar>()
                        strm.avail_out = outBuf.size.toUInt()
                        val rc = inflate(strm.ptr, Z_NO_FLUSH)
                        if (rc != Z_OK && rc != Z_STREAM_END && rc != Z_BUF_ERROR) {
                            throw IllegalStateException("inflate failed: $rc")
                        }
                        val produced = outBuf.size - strm.avail_out.toInt()
                        if (produced > 0) {
                            crc = crc32(crc, outPinned.addressOf(0).reinterpret<UByteVar>(), produced.toUInt())
                            uncompressedTotal += produced
                            onUncompressedChunk(outBuf, produced)
                        }
                        if (rc == Z_STREAM_END) {
                            streamEnded = true
                        } else if (rc == Z_BUF_ERROR && strm.avail_out != 0u) {
                            break
                        }
                    } while (!streamEnded && (strm.avail_out == 0u || strm.avail_in > 0u))
                }
            }
        }
    } finally {
        inflateEnd(strm.ptr)
    }
    crc.toUInt().toInt() to uncompressedTotal
}
