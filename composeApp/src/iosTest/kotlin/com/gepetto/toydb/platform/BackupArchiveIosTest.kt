package com.gepetto.toydb.platform

import com.gepetto.toydb.platform.testfiles.JVM_BACKUP_FIXTURE_BASE64
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.io.encoding.Base64
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackupArchiveIosTest {
    private val fs = FileSystem.SYSTEM

    private fun withTempDir(block: (Path) -> Unit) {
        val dir = (NSTemporaryDirectory().trimEnd('/') + "/backup_test_${NSUUID().UUIDString}").toPath()
        fs.createDirectories(dir)
        try {
            block(dir)
        } finally {
            fs.deleteRecursively(dir, mustExist = false)
        }
    }

    private fun modifiedSeconds(path: Path): Long = (fs.metadata(path).lastModifiedAtMillis ?: 0L) / 1000L

    @Test
    fun testRoundTrip() = withTempDir { dir ->
        val src = dir / "src"
        fs.createDirectories(src)
        val empty = src / "empty.jpg"
        val big = src / "big.jpg"
        val small = src / "small.png"
        val bigBytes = Random(7).nextBytes(200 * 1024)
        fs.write(empty) { }
        fs.write(big) { write(bigBytes) }
        fs.write(small) { writeUtf8("small Märklin") }

        val texts = linkedMapOf(
            "manifest.json" to "{\"version\":1}",
            "photos.json" to "[]",
            "data/makers.json" to "[{\"name\":\"Märklin – 1:87\"}]"
        )
        val times = mapOf("empty.jpg" to 1_600_000_000_000L, "big.jpg" to 1_650_000_000_000L, "small.png" to 1_700_000_000_000L)
        val photos = listOf(
            BackupPhoto("images/empty.jpg", empty, times.getValue("empty.jpg")),
            BackupPhoto("images/big.jpg", big, times.getValue("big.jpg")),
            BackupPhoto("images/small.png", small, times.getValue("small.png"))
        )
        val zip = dir / "backup.zip"
        var lastDone = 0
        BackupArchive.write(fs.sink(zip), texts, photos) { done, total ->
            lastDone = done
            assertEquals(3, total)
        }
        assertEquals(3, lastDone)

        assertEquals(texts, BackupArchive.readTextEntries(zip))

        val out = dir / "out"
        val written = BackupArchive.extractPhotos(zip, out, times) { _, total -> assertEquals(3, total) }
        assertEquals(3, written)
        assertEquals(0L, fs.metadata(out / "empty.jpg").size)
        assertContentEquals(bigBytes, fs.read(out / "big.jpg") { readByteArray() })
        assertEquals("small Märklin", fs.read(out / "small.png") { readUtf8() })
        for ((name, millis) in times) {
            assertEquals(millis / 1000L, modifiedSeconds(out / name), "modified time of $name")
        }
    }

    @Test
    fun testReadsJvmWrittenArchive() = withTempDir { dir ->
        val zip = dir / "jvm.zip"
        fs.write(zip) { write(Base64.decode(JVM_BACKUP_FIXTURE_BASE64)) }

        val texts = BackupArchive.readTextEntries(zip)
        assertEquals("{\"version\":1,\"name\":\"Märklin – 1:87\"}", texts["manifest.json"])
        assertEquals("[{\"id\":1}]", texts["data/makers.json"])

        val out = dir / "out"
        val times = mapOf("a.jpg" to 1_600_000_000_000L, "b.png" to 1_700_000_000_000L)
        assertEquals(2, BackupArchive.extractPhotos(zip, out, times) { _, _ -> })
        assertContentEquals(ByteArray(300) { (it * 7).toByte() }, fs.read(out / "a.jpg") { readByteArray() })
        assertEquals("PNGDATA-Märklin", fs.read(out / "b.png") { readUtf8() })
        assertEquals(1_600_000_000L, modifiedSeconds(out / "a.jpg"))
    }

    @Test
    fun testRejectsUnsafePhotoNames() = withTempDir { dir ->
        val good = dir / "good.jpg"
        fs.write(good) { writeUtf8("ok") }
        val zip = dir / "evil.zip"
        BackupArchive.write(
            fs.sink(zip),
            mapOf("manifest.json" to "{}"),
            listOf(
                BackupPhoto("images/../evil.jpg", good, 1_600_000_000_000L),
                BackupPhoto("images/good.jpg", good, 1_600_000_000_000L)
            )
        ) { _, _ -> }
        val out = dir / "out"
        assertEquals(1, BackupArchive.extractPhotos(zip, out, emptyMap()) { _, total -> assertEquals(1, total) })
        assertTrue(fs.exists(out / "good.jpg"))
        assertFalse(fs.exists(dir / "evil.jpg"))
        assertFalse(isValidPhotoName("../evil.jpg"))
    }
}
