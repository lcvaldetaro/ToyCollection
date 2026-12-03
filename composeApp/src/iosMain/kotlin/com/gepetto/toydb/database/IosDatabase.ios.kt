@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
package com.gepetto.toydb.database

import club.gepetto.GcLog
import cnames.structs.sqlite3
import cnames.structs.sqlite3_stmt
import com.gepetto.toydb.sqlite3.*
import kotlinx.cinterop.*
import platform.Foundation.NSRecursiveLock

private const val SQLITE_TRANSIENT_DESTRUCTOR = -1L

class IosSqlCursor(
    private val columns: List<String>,
    private val rows: List<List<Any?>>
) : SqlCursor {
    private var index = -1

    override fun next(): Boolean = ++index < rows.size

    private fun cell(columnName: String): Any? {
        if (index !in rows.indices) return null
        val row = rows[index]
        val colIdx = columns.indexOfFirst { it.equals(columnName, ignoreCase = true) }
        return if (colIdx >= 0) {
            row[colIdx]
        } else if (columns.size == 1 && row.isNotEmpty()) {
            row[0]
        } else {
            null
        }
    }

    // Same as Android/Desktop: a REAL 5.0 reads as "5.0". (WasmSqlCursor drops ".0" only because
    // sql.js returns every number as a JS Double; SQLite on iOS keeps INTEGER and REAL apart.)
    override fun getString(columnName: String): String? = cell(columnName)?.toString()

    override fun getInt(columnName: String): Int? = when (val v = cell(columnName)) {
        null -> null
        is Long -> v.toInt()
        is Int -> v
        is Double -> v.toInt()
        else -> v.toString().toIntOrNull()
    }

    override fun getDouble(columnName: String): Double? = when (val v = cell(columnName)) {
        null -> null
        is Double -> v
        is Long -> v.toDouble()
        is Int -> v.toDouble()
        else -> v.toString().toDoubleOrNull()
    }

    override fun close() {
        // Statement already finalized eagerly in query()
    }
}

class IosToyDatabase(dbPath: String) : ToyDatabase {
    private var db: CPointer<sqlite3>? = null
    private val lock = NSRecursiveLock()
    private var transactionDepth = 0

    init {
        memScoped {
            val dbPtr = alloc<CPointerVar<sqlite3>>()
            val flags = SQLITE_OPEN_READWRITE or SQLITE_OPEN_CREATE or SQLITE_OPEN_FULLMUTEX
            val rc = sqlite3_open_v2(dbPath, dbPtr.ptr, flags, null)
            if (rc != SQLITE_OK) {
                val msg = dbPtr.value?.let { sqlite3_errmsg(it)?.toKString() } ?: "rc=$rc"
                sqlite3_close(dbPtr.value)
                throw IllegalStateException("Failed to open SQLite database at $dbPath: $msg")
            }
            db = dbPtr.value
        }
        // Busy timeout 5 seconds
        db?.let { sqlite3_busy_timeout(it, 5000) }
        checkUpgrade(this)
    }

    private inline fun <T> withDbLock(block: (CPointer<sqlite3>) -> T): T {
        lock.lock()
        try {
            val handle = db ?: throw IllegalStateException("Database is closed")
            return block(handle)
        } finally {
            lock.unlock()
        }
    }

    private fun bindValue(stmt: CPointer<sqlite3_stmt>, index: Int, value: Any?) {
        val transient = SQLITE_TRANSIENT_DESTRUCTOR.toCPointer<CFunction<(COpaquePointer?) -> Unit>>()
        when (value) {
            null -> sqlite3_bind_null(stmt, index)
            is Int -> sqlite3_bind_int(stmt, index, value)
            is Long -> sqlite3_bind_int64(stmt, index, value)
            is Double -> sqlite3_bind_double(stmt, index, value)
            is Float -> sqlite3_bind_double(stmt, index, value.toDouble())
            is Boolean -> sqlite3_bind_int(stmt, index, if (value) 1 else 0)
            else -> sqlite3_bind_text(stmt, index, value.toString(), -1, transient)
        }
    }

    override fun execute(sql: String, bindArgs: List<Any?>) = withDbLock { handle ->
        memScoped {
            val stmtPtr = alloc<CPointerVar<sqlite3_stmt>>()
            val rc = sqlite3_prepare_v2(handle, sql, -1, stmtPtr.ptr, null)
            if (rc != SQLITE_OK) {
                val err = sqlite3_errmsg(handle)?.toKString() ?: "rc=$rc"
                throw IllegalStateException("SQLite prepare failed ($err) for SQL: ${sql.take(120)}")
            }
            val stmt = stmtPtr.value ?: return@memScoped
            try {
                bindArgs.forEachIndexed { idx, arg ->
                    bindValue(stmt, idx + 1, arg)
                }
                val stepRc = sqlite3_step(stmt)
                if (stepRc != SQLITE_DONE && stepRc != SQLITE_ROW) {
                    val err = sqlite3_errmsg(handle)?.toKString() ?: "rc=$stepRc"
                    throw IllegalStateException("SQLite step failed ($err) for SQL: ${sql.take(120)}")
                }
            } finally {
                sqlite3_finalize(stmt)
            }
        }
    }

    override fun query(sql: String, bindArgs: List<String>): SqlCursor = withDbLock { handle ->
        memScoped {
            val stmtPtr = alloc<CPointerVar<sqlite3_stmt>>()
            val rc = sqlite3_prepare_v2(handle, sql, -1, stmtPtr.ptr, null)
            if (rc != SQLITE_OK) {
                val err = sqlite3_errmsg(handle)?.toKString() ?: "rc=$rc"
                throw IllegalStateException("SQLite query prepare failed ($err) for SQL: ${sql.take(120)}")
            }
            val stmt = stmtPtr.value ?: return@memScoped IosSqlCursor(emptyList(), emptyList())
            try {
                bindArgs.forEachIndexed { idx, arg ->
                    bindValue(stmt, idx + 1, arg)
                }
                val colCount = sqlite3_column_count(stmt)
                val columns = List(colCount) { col ->
                    sqlite3_column_name(stmt, col)?.toKString() ?: "col_$col"
                }
                val rows = mutableListOf<List<Any?>>()
                while (true) {
                    when (val stepRc = sqlite3_step(stmt)) {
                        SQLITE_ROW -> {
                            val row = List<Any?>(colCount) { col ->
                                when (sqlite3_column_type(stmt, col)) {
                                    SQLITE_NULL -> null
                                    SQLITE_INTEGER -> sqlite3_column_int64(stmt, col)
                                    SQLITE_FLOAT -> sqlite3_column_double(stmt, col)
                                    else -> sqlite3_column_text(stmt, col)?.reinterpret<ByteVar>()?.toKString()
                                }
                            }
                            rows.add(row)
                        }
                        SQLITE_DONE -> break
                        else -> {
                            val err = sqlite3_errmsg(handle)?.toKString() ?: "rc=$stepRc"
                            throw IllegalStateException("SQLite query step failed ($err) for SQL: ${sql.take(120)}")
                        }
                    }
                }
                IosSqlCursor(columns, rows)
            } finally {
                sqlite3_finalize(stmt)
            }
        }
    }

    // Supports nested transactions via SQLite SAVEPOINTs (matching Android's SQLiteDatabase.beginTransaction()),
    // because lock is reentrant (NSRecursiveLock) and a second BEGIN IMMEDIATE would fail (`BUG-032`).
    override fun <T> transaction(block: () -> T): T = withDbLock {
        val depth = transactionDepth
        val savepoint = "sp_$depth"
        if (depth == 0) {
            execute("BEGIN IMMEDIATE")
        } else {
            execute("SAVEPOINT $savepoint")
        }
        transactionDepth = depth + 1
        return@withDbLock try {
            val result = block()
            transactionDepth = depth
            if (depth == 0) {
                execute("COMMIT")
            } else {
                execute("RELEASE SAVEPOINT $savepoint")
            }
            result
        } catch (e: Throwable) {
            transactionDepth = depth
            try {
                if (depth == 0) {
                    execute("ROLLBACK")
                } else {
                    execute("ROLLBACK TO SAVEPOINT $savepoint")
                    execute("RELEASE SAVEPOINT $savepoint")
                }
            } catch (rbEx: Throwable) {
                GcLog.w("IosToyDatabase: Rollback failed: ${rbEx.message}")
            }
            throw e
        }
    }

    override fun close() {
        lock.lock()
        try {
            db?.let { sqlite3_close(it) }
            db = null
        } finally {
            lock.unlock()
        }
    }
}

actual fun createDatabase(platformContext: Any?, dbName: String): ToyDatabase {
    return IosToyDatabase(dbName)
}
