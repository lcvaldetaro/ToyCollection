@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlin.experimental.ExperimentalNativeApi::class)
package com.gepetto.toydb

import club.gepetto.gcadslib.initAnalytics
import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import club.gepetto.GcLog
import club.gepetto.utils.GcAppInfo
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.addLastModifiedToFileCacheKey
import com.gepetto.toydb.database.ToyRepository
import com.gepetto.toydb.database.createDatabase
import com.gepetto.toydb.platform.LocaleHelper
import com.gepetto.toydb.platform.SettingsStorage
import com.gepetto.toydb.service.IosSftpService
import com.gepetto.toydb.ui.ToyDbNavigation
import com.gepetto.toydb.utils.ImageResolverConfig
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.*
import platform.UIKit.UIViewController
import toydb.composeapp.generated.resources.Res

private var cachedDatabase: com.gepetto.toydb.database.ToyDatabase? = null

// Called from Swift as MainKt.MainViewController() (iosApp/iosApp/iOSApp.swift).
fun MainViewController(): UIViewController {
    // SwiftUI can create the controller more than once: run the setup only once (FunHouse BUG-009).
    val database = cachedDatabase ?: initializeApp().also { cachedDatabase = it }
    return ComposeUIViewController {
        val sftpService = remember { IosSftpService() }
        ToyDbNavigation(
            db = database,
            sftpService = sftpService
        )
    }
}

private fun initializeApp(): com.gepetto.toydb.database.ToyDatabase {
    // Debug builds only: GcLog writes nothing when no tree is planted, so release builds do not log server names.
    if (kotlin.native.Platform.isDebugBinary) {
        GcLog.plant(GcLog.DebugTree())
    }
    SettingsStorage.initContext(null)
    // As AppMainActivity on Android: log a new installation, and keep the shared code from logging it again.
    initAnalytics(object : club.gepetto.composeutils.Context() {}, "toy_collection_mobile_new_installation")
    if (club.gepetto.gcadslib.IosAnalytics.bridge != null) {
        SettingsStorage.putBoolean(com.gepetto.toydb.analytics.ToyCollectionAnalytics.KEY_FIRST_RUN_LOGGED, true)
    }

    SingletonImageLoader.setSafe {
        ImageLoader.Builder(PlatformContext.INSTANCE)
            .addLastModifiedToFileCacheKey(true)
            .build()
    }

    // Owner decision OD-2: Library/Application Support, with data/ (photos, ~1.5 GB, re-downloadable)
    // excluded from iCloud backup per Apple's iOS Data Storage Guidelines. toydb.db stays in the backup.
    val fileManager = NSFileManager.defaultManager
    val supportUrl = fileManager.URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask).first() as NSURL
    val basePath = supportUrl.path ?: ""
    val dbPath = "$basePath/toydb.db"
    val dataPath = "$basePath/data"

    // Application Support is not created by iOS: create it (and data/) first.
    fileManager.createDirectoryAtPath(dataPath, withIntermediateDirectories = true, attributes = null, error = null)
    // Set on every launch: the flag is lost if the folder is deleted and created again.
    NSURL.fileURLWithPath(dataPath, isDirectory = true)
        .setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = null)

    GcAppInfo.appPackageFolder = "$basePath/"
    GcAppInfo.versionName = CommonConfig.versionName
    GcAppInfo.versionCode = CommonConfig.iosVersionCode
    GcAppInfo.releaseVersion = true

    val dbOkioPath = dbPath.toPath()
    val dbSize = FileSystem.SYSTEM.metadataOrNull(dbOkioPath)?.size ?: 0L
    val isInitialInstall = !FileSystem.SYSTEM.exists(dbOkioPath) || dbSize < 50000L

    if (isInitialInstall) {
        try {
            val bytes = runBlocking { Res.readBytes("files/default_toydb.db") }
            FileSystem.SYSTEM.write(dbOkioPath) {
                write(bytes)
            }
            GcLog.d("IosMain: Database successfully initialized from packaged resources.")
        } catch (e: Exception) {
            GcLog.e(e, "IosMain: Failed to initialize database from resources: ${e.message}")
        }
    }

    val database = createDatabase(null, dbPath)

    if (isInitialInstall) {
        try {
            // The bundled toys stay, so the app is not empty without a network. With no sync metadata,
            // the first HtmlSyncService run replaces them with the server catalog in one transaction.
            database.execute("DELETE FROM app_settings WHERE key LIKE 'html_sync_imported_%'")
            GcLog.d("IosMain: Initial install detected. Kept the bundled toys and cleared sync metadata.")
        } catch (e: Exception) {
            GcLog.e(e, "IosMain: Failed to clear sync metadata on initial install: ${e.message}")
        }
    }

    val repository = ToyRepository(database)
    val savedLang = repository.getLanguageSetting()
    LocaleHelper.setAppLocale(savedLang)

    // Always bind data_path to the current sandbox Application Support/data folder (BUG-003: container UUID changes across updates)
    repository.setDataPathSetting(dataPath)
    ImageResolverConfig.imagesPath = dataPath

    return database
}
