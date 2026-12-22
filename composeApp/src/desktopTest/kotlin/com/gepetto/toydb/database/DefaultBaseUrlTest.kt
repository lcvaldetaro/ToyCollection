package com.gepetto.toydb.database

import com.gepetto.toydb.updater.DesktopUpdater
import com.gepetto.toydb.utils.DEFAULT_REMOTE_BASE_URL
import com.gepetto.toydb.utils.getDefaultBaseUrl
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Covers the default base URL change (see .agents/BASE_URL_CHANGE_PLAN.md):
 * new databases get [DEFAULT_REMOTE_BASE_URL], stored values are never migrated (D2),
 * and the desktop updater URL does not change (D3).
 */
class DefaultBaseUrlTest {

    private val oldUrl = "https://gepetto.club/database/"

    private fun withTempDir(block: (tempDir: File) -> Unit) {
        val tempDir = Files.createTempDirectory("toydb_base_url_test_").toFile()
        try {
            block(tempDir)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun readRawBaseUrl(db: ToyDatabase): String? {
        val cursor = db.query("SELECT value FROM app_settings WHERE key = 'base_url'")
        try {
            return if (cursor.next()) cursor.getString("value") else null
        } finally {
            cursor.close()
        }
    }

    private fun readUserVersion(db: ToyDatabase): Int? {
        val cursor = db.query("PRAGMA user_version")
        try {
            return if (cursor.next()) cursor.getInt("user_version") else null
        } finally {
            cursor.close()
        }
    }

    private fun countRows(db: ToyDatabase, from: String): Int {
        val cursor = db.query("SELECT COUNT(*) AS total FROM $from")
        try {
            return if (cursor.next()) cursor.getInt("total") ?: 0 else 0
        } finally {
            cursor.close()
        }
    }

    /**
     * Creates a database, stores [storedValue] as base_url, sets user_version to 8, and reopens it,
     * so migration 9 really runs against the stored value. Then asserts that the value did not change.
     */
    private fun assertStoredValueSurvivesMigration9(storedValue: String) = withTempDir { tempDir ->
        val path = File(tempDir, "test_toydb.db").absolutePath
        val first = DesktopToyDatabase(path)
        try {
            ToyRepository(first).setBaseUrlSetting(storedValue)
            first.execute("PRAGMA user_version = 8")
        } finally {
            first.close()
        }

        val reopened = DesktopToyDatabase(path)
        try {
            assertEquals(DATABASE_VERSION, readUserVersion(reopened), "Reopening must run migration 9")
            assertEquals(storedValue, readRawBaseUrl(reopened))
            assertEquals(storedValue, ToyRepository(reopened).getBaseUrlSetting())
        } finally {
            reopened.close()
        }
    }

    @Test
    fun testDefaultRemoteBaseUrlValue() {
        assertEquals("http://valdetaro.com/database/", DEFAULT_REMOTE_BASE_URL)
        assertEquals(DEFAULT_REMOTE_BASE_URL, getDefaultBaseUrl())
    }

    @Test
    fun testDesktopUpdaterDefaultUrlUnchanged() {
        assertEquals("https://gepetto.club/database/version.json", DesktopUpdater.DEFAULT_UPDATE_JSON_URL)
    }

    @Test
    fun testFreshDatabaseSeedsNewUrl() = withTempDir { tempDir ->
        val db = DesktopToyDatabase(File(tempDir, "test_toydb.db").absolutePath)
        try {
            assertEquals(DEFAULT_REMOTE_BASE_URL, readRawBaseUrl(db))
            assertEquals(DEFAULT_REMOTE_BASE_URL, ToyRepository(db).getBaseUrlSetting())
        } finally {
            db.close()
        }
    }

    @Test
    fun testBundledDatabaseUpgradeSeedsNewUrl() = withTempDir { tempDir ->
        val bundledDb = listOf(
            File("src/commonMain/composeResources/files/default_toydb.db"),
            File("composeApp/src/commonMain/composeResources/files/default_toydb.db")
        ).firstOrNull { it.exists() }
        assertNotNull(bundledDb, "default_toydb.db not found from user.dir=${System.getProperty("user.dir")}")

        val copy = File(tempDir, "test_toydb.db")
        bundledDb.copyTo(copy)

        val db = DesktopToyDatabase(copy.absolutePath)
        try {
            assertEquals(DATABASE_VERSION, readUserVersion(db))
            assertEquals(DEFAULT_REMOTE_BASE_URL, readRawBaseUrl(db))
            assertEquals(DEFAULT_REMOTE_BASE_URL, ToyRepository(db).getBaseUrlSetting())
        } finally {
            db.close()
        }
    }

    /**
     * iOS keeps the bundled toys at first launch (.agents/APP_STORE_PLAN.md, T5): the upgrade must not lose them,
     * and there must be no sync metadata, so that the first web sync replaces them with the server catalog.
     */
    @Test
    fun testBundledCatalogIsReadyForFirstLaunch() = withTempDir { tempDir ->
        val bundledDb = listOf(
            File("src/commonMain/composeResources/files/default_toydb.db"),
            File("composeApp/src/commonMain/composeResources/files/default_toydb.db")
        ).firstOrNull { it.exists() }
        assertNotNull(bundledDb, "default_toydb.db not found from user.dir=${System.getProperty("user.dir")}")

        val copy = File(tempDir, "test_toydb.db")
        bundledDb.copyTo(copy)

        val db = DesktopToyDatabase(copy.absolutePath)
        try {
            assertTrue(countRows(db, "toys") > 1000, "The bundled catalog must keep its toys")
            assertEquals(0, countRows(db, "app_settings WHERE key LIKE 'html_sync_imported_%'"))
        } finally {
            db.close()
        }
    }

    @Test
    fun testExistingOldUrlIsNotMigrated() = assertStoredValueSurvivesMigration9(oldUrl)

    @Test
    fun testCustomUrlIsNotChanged() = assertStoredValueSurvivesMigration9("https://example.com/toys/")

    @Test
    fun testEmptyBaseUrlIsNotChangedOnReopen() = assertStoredValueSurvivesMigration9("")
}
