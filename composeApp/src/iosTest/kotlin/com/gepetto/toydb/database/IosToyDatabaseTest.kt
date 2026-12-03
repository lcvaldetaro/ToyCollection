@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.gepetto.toydb.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IosToyDatabaseTest {

    private fun newDbPath(): String =
        NSTemporaryDirectory().trimEnd('/') + "/toydb_test_${NSUUID().UUIDString}.db"

    private fun deleteDb(path: String) {
        val fm = NSFileManager.defaultManager
        for (suffix in listOf("", "-journal", "-wal", "-shm")) {
            fm.removeItemAtPath(path + suffix, error = null)
        }
    }

    private fun withDb(block: (ToyDatabase) -> Unit) {
        val path = newDbPath()
        val db = createDatabase(null, path)
        try {
            block(db)
        } finally {
            db.close()
            deleteDb(path)
        }
    }

    private fun count(db: ToyDatabase, table: String): Int {
        val c = db.query("SELECT COUNT(*) FROM $table")
        try {
            c.next()
            return c.getInt("COUNT(*)") ?: -1
        } finally {
            c.close()
        }
    }

    @Test
    fun testCheckUpgradeSetsUserVersion() = withDb { db ->
        val c = db.query("PRAGMA user_version")
        assertTrue(c.next())
        assertEquals(DATABASE_VERSION, c.getInt("user_version"))
        c.close()
    }

    @Test
    fun testValueTypesRoundTrip() = withDb { db ->
        db.execute("CREATE TABLE t (id INTEGER, i INTEGER, l INTEGER, d REAL, b INTEGER, s TEXT, n TEXT)")
        db.execute(
            "INSERT INTO t VALUES (?, ?, ?, ?, ?, ?, ?)",
            listOf(1, 42, 5_000_000_000L, 5.0, true, "Märklin – 1:87", null)
        )
        val c = db.query("SELECT * FROM t WHERE id = ?", listOf("1"))
        assertTrue(c.next())
        assertEquals(42, c.getInt("i"))
        assertEquals("5000000000", c.getString("l"))
        assertEquals(5.0, c.getDouble("d"))
        assertEquals("5.0", c.getString("d"))
        assertEquals(1, c.getInt("b"))
        assertEquals("Märklin – 1:87", c.getString("s"))
        assertEquals("Märklin – 1:87", c.getString("S")) // case-insensitive column name
        assertNull(c.getString("n"))
        c.close()

        val max = db.query("SELECT MAX(i) FROM t")
        assertTrue(max.next())
        assertEquals(42, max.getInt("max(i)"))
        max.close()
        assertEquals(1, count(db, "t"))
    }

    @Test
    fun testTransactionCommitAndRollback() = withDb { db ->
        db.execute("CREATE TABLE t (v INTEGER)")
        db.transaction { db.execute("INSERT INTO t VALUES (1)") }
        assertEquals(1, count(db, "t"))

        assertFailsWith<IllegalStateException> {
            db.transaction {
                db.execute("INSERT INTO t VALUES (2)")
                throw IllegalStateException("boom")
            }
        }
        assertEquals(1, count(db, "t"))
    }

    @Test
    fun testNestedTransactionSavepoints() = withDb { db ->
        db.execute("CREATE TABLE t (v INTEGER)")
        db.transaction {
            db.execute("INSERT INTO t VALUES (1)")
            db.transaction { db.execute("INSERT INTO t VALUES (2)") }
            try {
                db.transaction {
                    db.execute("INSERT INTO t VALUES (3)")
                    throw IllegalStateException("inner")
                }
            } catch (_: IllegalStateException) {
                // Inner rollback only; the outer transaction goes on.
            }
            db.execute("INSERT INTO t VALUES (4)")
        }
        val c = db.query("SELECT v FROM t ORDER BY v")
        val values = mutableListOf<Int>()
        while (c.next()) values.add(c.getInt("v")!!)
        c.close()
        assertEquals(listOf(1, 2, 4), values)
    }

    @Test
    fun testConcurrentAccess() = withDb { db ->
        db.execute("CREATE TABLE t (worker INTEGER, v INTEGER)")
        runBlocking {
            (0 until 4).map { worker ->
                async(Dispatchers.Default) {
                    repeat(100) { i ->
                        db.execute("INSERT INTO t VALUES (?, ?)", listOf(worker, i))
                        val c = db.query("SELECT COUNT(*) FROM t WHERE worker = ?", listOf(worker.toString()))
                        c.next()
                        c.close()
                    }
                }
            }.awaitAll()
        }
        assertEquals(400, count(db, "t"))
    }
}
