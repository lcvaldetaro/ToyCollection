import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.*
import club.gepetto.GcLog
import club.gepetto.composeutils.GcTheme
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.PlatformContext
import com.gepetto.toydb.database.createDatabase
import com.gepetto.toydb.database.ToyRepository
import com.gepetto.toydb.service.ImportExportService
import com.gepetto.toydb.service.DesktopSftpService
import com.gepetto.toydb.ui.ToyDbNavigation
import java.io.File
import org.jetbrains.compose.resources.painterResource
import toydb.composeapp.generated.resources.Res
import toydb.composeapp.generated.resources.icon
import okio.FileSystem
import okio.Path.Companion.toPath
import club.gepetto.utils.GcAppInfo
import com.gepetto.toydb.CommonConfig
import com.gepetto.toydb.updater.DesktopUpdater
import com.gepetto.toydb.updater.UpdateDialog
import com.gepetto.toydb.updater.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun main(args: Array<String>) {
    // Override disabled algorithms to re-enable TLS_RSA_* ciphers if they are disabled by the JVM configuration
    try {
        val disabledAlgorithms = java.security.Security.getProperty("jdk.tls.disabledAlgorithms")
        if (disabledAlgorithms != null && disabledAlgorithms.contains("TLS_RSA_*")) {
            val newDisabledAlgorithms = disabledAlgorithms
                .replace(", TLS_RSA_*", "")
                .replace("TLS_RSA_*, ", "")
                .replace("TLS_RSA_*", "")
            java.security.Security.setProperty("jdk.tls.disabledAlgorithms", newDisabledAlgorithms)
            println("Security Override: Removed TLS_RSA_* from disabled algorithms list.")
        }
    } catch (e: Exception) {
        System.err.println("Failed to override jdk.tls.disabledAlgorithms: ${e.message}")
    }

    GcLog.plant(GcLog.DebugTree())
    com.gepetto.toydb.platform.SettingsStorage.initContext(null)

    // Initialize Coil 3 Image Loader for Desktop
    SingletonImageLoader.setSafe {
        ImageLoader.Builder(PlatformContext.INSTANCE)
            .build()
    }

    // Open/Create local SQLite database
    val appDataDir = club.gepetto.utils.getAppDataDir("ToyDatabaseManager")
    val dbFile = File(appDataDir, "toydb.db")
    val isInitialInstall = !dbFile.exists() || dbFile.length() < 50000L
    
    // Auto-populate from packaged default database if empty or non-existent
    if (isInitialInstall) {
        try {
            dbFile.parentFile?.mkdirs()
            kotlinx.coroutines.runBlocking {
                val bytes = Res.readBytes("files/default_toydb.db")
                dbFile.writeBytes(bytes)
            }
            println("Database successfully initialized from packaged resources.")
        } catch (e: Exception) {
            System.err.println("Failed to initialize database from resources: ${e.message}")
        }
    }
    val database = createDatabase(null, dbFile.absolutePath)
    com.gepetto.toydb.database.checkUpgrade(database)

    if (isInitialInstall) {
        try {
            database.execute("DELETE FROM toys")
            database.execute("DELETE FROM app_settings WHERE key LIKE 'html_sync_imported_%'")
            GcLog.d("ToyDbMain", "Initial install detected. Cleared toys table and sync metadata, keeping pre-populated makers and settings.")
        } catch (e: Exception) {
            GcLog.e("ToyDbMain", "Failed to clear toys table and sync metadata on initial install: ${e.message}", e)
        }
    }

    if (args.contains("--headless-import-export")) {
        runHeadlessImportExport(database)
        database.close()
        return
    }

    if (args.contains("--headless-export-html")) {
        runHeadlessExportHtml(database)
        database.close()
        return
    }

    val startupRepo = ToyRepository(database)
    val savedLang = startupRepo.getLanguageSetting()
    com.gepetto.toydb.platform.LocaleHelper.setAppLocale(savedLang)

    val osName = System.getProperty("os.name").lowercase()
    val isWindows = osName.contains("win")
    val isMac = osName.contains("mac")

    GcAppInfo.filesDir = appDataDir
    GcAppInfo.appPackageFolder = appDataDir.absolutePath + File.separator
    GcAppInfo.versionName = CommonConfig.versionName
    GcAppInfo.versionCode = if (isWindows) CommonConfig.desktopVersionCodeWindows else CommonConfig.desktopVersionCodeMac
    GcAppInfo.releaseVersion = false

    application {
        val windowState = rememberWindowState(
            width = 1200.dp,
            height = 800.dp
        )
        val sftpService = remember { DesktopSftpService() }
        val repository = remember { ToyRepository(database) }
        var appTitle by remember { mutableStateOf(repository.getAppTitleSetting()) }

        Window(
            onCloseRequest = {
                database.close()
                exitApplication()
            },
            state = windowState,
            title = appTitle,
            icon = painterResource(Res.drawable.icon)
        ) {
            var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
            var showUpdateDialog by remember { mutableStateOf(false) }
            var isDownloadingUpdate by remember { mutableStateOf(false) }
            var downloadProgress by remember { mutableStateOf<Float?>(null) }
            val coroutineScope = rememberCoroutineScope()

            LaunchedEffect(Unit) {
                GcLog.d("ToyDbMain: Checking for desktop updates at ${DesktopUpdater.DEFAULT_UPDATE_JSON_URL}")
                val info = withContext(Dispatchers.IO) {
                    DesktopUpdater.checkForUpdates(DesktopUpdater.DEFAULT_UPDATE_JSON_URL)
                }
                val currentVersionCode = GcAppInfo.versionCode ?: 0L
                if (info != null && info.isNewerThan(currentVersionCode)) {
                    updateInfo = info
                    showUpdateDialog = true
                }
            }

            GcTheme {
                ToyDbNavigation(database, sftpService, onAppTitleChanged = { appTitle = it })

                if (showUpdateDialog && updateInfo != null) {
                    UpdateDialog(
                        newVersionName = updateInfo!!.versionName,
                        isDownloading = isDownloadingUpdate,
                        downloadProgress = downloadProgress,
                        onDismiss = {
                            if (!isDownloadingUpdate) {
                                showUpdateDialog = false
                            }
                        },
                        onConfirm = {
                            val targetUrl = updateInfo!!.downloadUrl
                            isDownloadingUpdate = true
                            downloadProgress = null
                            coroutineScope.launch {
                                withContext(Dispatchers.IO) {
                                    DesktopUpdater.downloadAndOpenUpdate(targetUrl) { progress ->
                                        downloadProgress = progress
                                    }
                                }
                                isDownloadingUpdate = false
                                showUpdateDialog = false
                            }
                        }
                    )
                }
            }
        }
    }
}

fun runHeadlessImportExport(db: com.gepetto.toydb.database.ToyDatabase) {
    println("--- Headless Import & Export Mode ---")
    val repository = ToyRepository(db)
    val dataPath = repository.getDataPathSetting()
    val homeDir = System.getProperty("user.home")
    val defaultJsonPath = if (homeDir != null) "$homeDir/valdetaro/ToyCollection/ToyDb/json" else "json"
    val jsonDir = dataPath ?: defaultJsonPath
    
    fun readJson(fileName: String): String? {
        val path = "$jsonDir/$fileName".toPath()
        return if (FileSystem.SYSTEM.exists(path)) {
            FileSystem.SYSTEM.read(path) { readUtf8() }
        } else null
    }

    fun writeJson(fileName: String, content: String) {
        val path = "$jsonDir/$fileName".toPath()
        FileSystem.SYSTEM.write(path) { writeUtf8(content) }
        println("Wrote $fileName")
    }

    // 1. Import
    println("Importing settings and data...")
    
    // Clear toys & makers first for a clean import
    db.execute("DELETE FROM toys")
    db.execute("DELETE FROM makers")
    
    // Category settings
    val catSettingsContent = readJson("category_settings.json")
    if (catSettingsContent != null) {
        val count = ImportExportService.importCategorySettings(db, catSettingsContent)
        println("Imported $count category settings.")
    } else {
        println("category_settings.json not found, using default categories.")
    }


    // Makers
    val makersContent = readJson("carmaker.json") ?: readJson("makers.json")
    if (makersContent != null) {
        val count = ImportExportService.importMakers(db, makersContent)
        println("Imported $count makers.")
    }

    // Toys for all active categories
    val categories = repository.getCategorySettings()
    categories.forEach { cat ->
        val content = readJson("${cat.imagePrefix}list.json")
            ?: readJson("${cat.category}s.json")
            ?: readJson("${cat.category}list.json")
            ?: readJson("${cat.category}.json")
        if (content != null) {
            val count = ImportExportService.importToys(db, cat.category, content)
            println("Imported $count toys for category ${cat.category} (${cat.label}).")
        } else {
            println("No JSON file found for category ${cat.category} (${cat.label}).")
        }
    }

    // 2. Export
    println("Exporting settings and data back to JSON...")
    
    // Export makers
    val makersJson = ImportExportService.exportMakers(db)
    writeJson("carmaker.json", makersJson)

    // Export category settings
    val categorySettingsJson = ImportExportService.exportCategorySettings(db)
    writeJson("category_settings.json", categorySettingsJson)


    // Export toys
    categories.forEach { cat ->
        val toysJson = ImportExportService.exportToys(db, cat.category)
        writeJson("${cat.imagePrefix}list.json", toysJson)
    }
    
    println("Headless Import & Export completed successfully.")
}

fun runHeadlessExportHtml(db: com.gepetto.toydb.database.ToyDatabase) {
    println("--- Headless HTML Export Mode ---")
    val repository = ToyRepository(db)
    val homeDir = System.getProperty("user.home")
    val defaultExportDir = if (homeDir != null) "$homeDir/slots/slots" else "slots"
    val exportDir = repository.getDataPathSetting() ?: defaultExportDir
    println("Exporting HTML pages to: $exportDir")
    val count = ImportExportService.exportHtml(db, exportDir)
    println("Headless HTML Export completed successfully. Generated $count files.")
}
