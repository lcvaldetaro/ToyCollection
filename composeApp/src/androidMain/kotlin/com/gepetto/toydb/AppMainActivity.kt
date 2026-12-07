package com.gepetto.toydb

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import club.gepetto.GcLog
import com.gepetto.toydb.database.ToyRepository
import com.gepetto.toydb.database.createDatabase
import com.gepetto.toydb.service.AndroidSftpService
import com.gepetto.toydb.ui.ToyDbNavigation
import com.gepetto.toydb.utils.ImageResolverConfig
import kotlinx.coroutines.runBlocking
import toydb.composeapp.generated.resources.Res
import org.bouncycastle.jce.provider.BouncyCastleProvider
import java.security.Security
import java.io.File

class AppMainActivity : ComponentActivity() {
    companion object {
        init {
            Security.removeProvider("BC")
            Security.insertProviderAt(BouncyCastleProvider(), 1)
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        GcLog.plant(GcLog.DebugTree())
        try {
            club.gepetto.utils.GcAppInfo.initialize(application)
        } catch (e: Throwable) {
            GcLog.e("AppMainActivity", "Failed to initialize GcAppInfo: ${e.message}", e)
            club.gepetto.utils.GcAppInfo.application_Context = application
        }
        if (club.gepetto.utils.GcAppInfo.versionCode == null || club.gepetto.utils.GcAppInfo.versionCode == 0L) {
            club.gepetto.utils.GcAppInfo.versionCode = CommonConfig.androidVersionCode
        }
        if (club.gepetto.utils.GcAppInfo.versionName.isNullOrEmpty()) {
            club.gepetto.utils.GcAppInfo.versionName = CommonConfig.versionName
        }
        try {
            com.gepetto.toydb.platform.SettingsStorage.initContext(applicationContext)
        } catch (e: Throwable) {
            GcLog.e("AppMainActivity", "Failed to initialize SettingsStorage: ${e.message}", e)
        }
        try {
            club.gepetto.gcadslib.initAnalytics(applicationContext, "toy_collection_mobile_new_installation")
            com.gepetto.toydb.platform.SettingsStorage.putBoolean(com.gepetto.toydb.analytics.ToyCollectionAnalytics.KEY_FIRST_RUN_LOGGED, true)
        } catch (e: Throwable) {
            GcLog.e("AppMainActivity", "Failed to initialize Analytics: ${e.message}", e)
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val dbFile = getDatabasePath("toydb.db")
        val isInitialInstall = !dbFile.exists() || dbFile.length() < 50000L

        if (isInitialInstall) {
            try {
                dbFile.parentFile?.mkdirs()
                runBlocking {
                    val bytes = Res.readBytes("files/default_toydb.db")
                    dbFile.writeBytes(bytes)
                }
                android.util.Log.d("AppMainActivity", "Database successfully initialized from packaged resources.")
            } catch (e: Exception) {
                android.util.Log.e("AppMainActivity", "Failed to initialize database from resources: ${e.message}", e)
            }
        }

        val database = createDatabase(this, dbFile.absolutePath)

        if (isInitialInstall) {
            try {
                database.execute("DELETE FROM toys")
                database.execute("DELETE FROM app_settings WHERE key LIKE 'html_sync_imported_%'")
                android.util.Log.d("AppMainActivity", "Initial install detected. Cleared toys table and sync metadata, keeping pre-populated makers and settings.")
            } catch (e: Exception) {
                android.util.Log.e("AppMainActivity", "Failed to clear toys table and sync metadata on initial install: ${e.message}", e)
            }
        }

        // Ensure data directory exists
        val dataDir = File(filesDir, "data")
        if (!dataDir.exists()) {
            dataDir.mkdirs()
        }

        // Initialize settings with fixed paths
        val repository = ToyRepository(database)
        val savedLang = repository.getLanguageSetting()
        com.gepetto.toydb.platform.LocaleHelper.setAppLocale(savedLang)
        if (repository.getDataPathSetting().isNullOrEmpty()) {
            repository.setDataPathSetting(dataDir.absolutePath)
        }
        ImageResolverConfig.imagesPath = repository.getDataPathSetting()

        val sftpService = AndroidSftpService(this)

        setContent {
            ToyDbNavigation(
                db = database,
                sftpService = sftpService
            )
        }
    }
}
