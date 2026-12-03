package com.gepetto.toydb.service

import club.gepetto.GcLog
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.gepetto.toydb.database.ToyDatabase
import com.gepetto.toydb.database.ToyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath
import org.jetbrains.compose.resources.getString
import platform.UIKit.UIApplication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import toydb.composeapp.generated.resources.*

data class IosRemoteFileInfo(
    val name: String,
    val isRegularFile: Boolean,
    val size: Long,
    val mtimeSec: Long
)

data class IosDownloadItem(
    val remotePath: String,
    val localPath: String,
    val mtimeSec: Long
)

/**
 * Callback object passed from Swift into Kotlin's `verifyHostKey` closure so Objective-C/Swift
 * interop exports `decide(accepted: Bool)` with `Void` return type instead of `KotlinUnit` (BUG-016).
 */
interface IosHostKeyDecision {
    fun decide(accepted: Boolean)
}

/**
 * Implemented in Swift (iosApp/iosApp/IosSftpBridgeImpl.swift) using Citadel (SwiftNIO SSH + SFTP)
 * and registered at app launch via [registerIosSftpBridge].
 */
interface IosSftpBridge {
    /**
     * Connects to the SFTP server, verifies host key via [verifyHostKey] (calls [IosHostKeyDecision.decide]),
     * opens and closes an SFTP session, and calls [onComplete] with null on success or an error message on failure.
     */
    fun testConnection(
        host: String,
        port: Int,
        username: String,
        password: String,
        approvedFingerprints: List<String>,
        verifyHostKey: (hostname: String, port: Int, fingerprint: String, decision: IosHostKeyDecision) -> Unit,
        onComplete: (errorMessage: String?) -> Unit
    )

    /**
     * Connects to the SFTP server and lists all entries in [remoteDir].
     * If [remoteDir] does not exist yet and [treatMissingDirAsEmpty] is true, returns an empty list.
     */
    fun listRemoteFiles(
        host: String,
        port: Int,
        username: String,
        password: String,
        remoteDir: String,
        treatMissingDirAsEmpty: Boolean,
        approvedFingerprints: List<String>,
        verifyHostKey: (hostname: String, port: Int, fingerprint: String, decision: IosHostKeyDecision) -> Unit,
        onComplete: (files: List<IosRemoteFileInfo>?, errorMessage: String?) -> Unit
    )

    /**
     * Ensures [remoteDir] exists (mkdirs), then uploads each `(localPath, remotePath)` pair in [filePairs]
     * over a single SFTP session, invoking [onFileUploaded] after each file.
     */
    fun uploadFiles(
        host: String,
        port: Int,
        username: String,
        password: String,
        remoteDir: String,
        filePairs: List<Pair<String, String>>,
        approvedFingerprints: List<String>,
        verifyHostKey: (hostname: String, port: Int, fingerprint: String, decision: IosHostKeyDecision) -> Unit,
        onFileUploaded: (index: Int, total: Int) -> Unit,
        onComplete: (errorMessage: String?) -> Unit
    )

    /**
     * Downloads each [IosDownloadItem] in [items] over a single SFTP session, setting the local
     * modification time from `item.mtimeSec` without extra `STAT` round-trips (BUG-031), and invoking
     * [onFileDownloaded] after each file.
     */
    fun downloadFiles(
        host: String,
        port: Int,
        username: String,
        password: String,
        items: List<IosDownloadItem>,
        approvedFingerprints: List<String>,
        verifyHostKey: (hostname: String, port: Int, fingerprint: String, decision: IosHostKeyDecision) -> Unit,
        onFileDownloaded: (index: Int, total: Int) -> Unit,
        onComplete: (errorMessage: String?) -> Unit
    )
}

private var registeredSftpBridge: IosSftpBridge? = null

fun registerIosSftpBridge(bridge: IosSftpBridge) {
    registeredSftpBridge = bridge
}

class IosSftpService : SftpService {
    override val isSupported: Boolean = true

    private val ALLOWED_SYNC_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "bmp",
        "wav", "mp3", "ogg", "m4a", "flac"
    )

    private fun isAllowedFile(fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ALLOWED_SYNC_EXTENSIONS.contains(ext)
    }

    private fun readApprovedFingerprints(repository: ToyRepository): List<String> =
        repository.getSftpApprovedFingerprintsSetting()
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

    private fun setIdleTimerDisabled(disabled: Boolean) {
        dispatch_async(dispatch_get_main_queue()) {
            UIApplication.sharedApplication.idleTimerDisabled = disabled
        }
    }

    /**
     * Runs an SFTP bridge call with non-blocking host-key verification (BUG-016).
     * Citadel 0.12.1 enforces a 10-second SSH handshake timeout (`ClientSession.swift:170`); if the user
     * takes >10s to accept a new host key in the UI dialog, the first connection times out while
     * [onHostKeyUnverified] is still suspended. We join [promptJob] before inspecting [newlyApproved]
     * so we wait for the user's decision and then automatically retry once with the approved fingerprint (BUG-019 & BUG-024).
     */
    private suspend fun <T> withHostKeyRetry(
        config: SftpConfig,
        onHostKeyUnverified: suspend (hostname: String, port: Int, fingerprint: String) -> Boolean,
        block: suspend (effectiveConfig: SftpConfig, verifyCb: (String, Int, String, IosHostKeyDecision) -> Unit) -> T
    ): T {
        var newlyApproved: String? = null
        var promptJob: Job? = null
        fun makeCb(cfg: SftpConfig): (String, Int, String, IosHostKeyDecision) -> Unit =
            { hostname, port, fingerprint, decision ->
                if (cfg.approvedFingerprints.contains(fingerprint)) {
                    decision.decide(true)
                } else {
                    GcLog.d("IosSftpService: Host key unverified for $hostname ($fingerprint). Prompting user...")
                    promptJob = CoroutineScope(Dispatchers.Main).launch {
                        val accepted = try {
                            onHostKeyUnverified(hostname, port, fingerprint)
                        } catch (_: Throwable) {
                            false
                        }
                        if (accepted) {
                            newlyApproved = fingerprint
                        }
                        decision.decide(accepted)
                    }
                }
            }
        return try {
            block(config, makeCb(config))
        } catch (firstError: Exception) {
            if (firstError is CancellationException) {
                promptJob?.cancel()
                throw firstError
            }
            // Wait if the host-key prompt dialog is still on screen when Citadel's 10s handshake timer fires (BUG-024).
            promptJob?.join()
            val approved = newlyApproved ?: throw firstError
            GcLog.d("IosSftpService: Retrying SFTP connection after user approved host key $approved (${firstError.message})")
            val updatedConfig = config.copy(
                approvedFingerprints = (config.approvedFingerprints + approved).distinct()
            )
            newlyApproved = null
            promptJob = null
            block(updatedConfig, makeCb(updatedConfig))
        }
    }

    private suspend fun awaitListRemoteFiles(
        bridge: IosSftpBridge,
        config: SftpConfig,
        treatMissingDirAsEmpty: Boolean,
        onHostKeyUnverified: suspend (String, Int, String) -> Boolean
    ): List<IosRemoteFileInfo> = withHostKeyRetry(config, onHostKeyUnverified) { effectiveConfig, verifyCb ->
        val deferred = CompletableDeferred<Result<List<IosRemoteFileInfo>>>()
        bridge.listRemoteFiles(
            host = effectiveConfig.host,
            port = effectiveConfig.port,
            username = effectiveConfig.username,
            password = effectiveConfig.password,
            remoteDir = sftpRemoteListDir(effectiveConfig.remoteDir),
            treatMissingDirAsEmpty = treatMissingDirAsEmpty,
            approvedFingerprints = effectiveConfig.approvedFingerprints,
            verifyHostKey = verifyCb
        ) { files, errorMessage ->
            if (errorMessage != null) {
                deferred.complete(Result.failure(Exception(errorMessage)))
            } else {
                deferred.complete(Result.success(files ?: emptyList()))
            }
        }
        deferred.await().getOrThrow()
    }

    override suspend fun testConnection(
        config: SftpConfig,
        onHostKeyUnverified: suspend (hostname: String, port: Int, fingerprint: String) -> Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val bridge = registeredSftpBridge
            ?: return@withContext Result.failure(IllegalStateException("iOS SFTP bridge is not registered"))
        try {
            GcLog.d("IosSftpService: Testing connection to ${config.host}:${config.port}...")
            withHostKeyRetry(config, onHostKeyUnverified) { effectiveConfig, verifyCb ->
                val deferred = CompletableDeferred<Result<Unit>>()
                bridge.testConnection(
                    host = effectiveConfig.host,
                    port = effectiveConfig.port,
                    username = effectiveConfig.username,
                    password = effectiveConfig.password,
                    approvedFingerprints = effectiveConfig.approvedFingerprints,
                    verifyHostKey = verifyCb
                ) { errorMessage ->
                    if (errorMessage != null) {
                        deferred.complete(Result.failure(Exception(errorMessage)))
                    } else {
                        deferred.complete(Result.success(Unit))
                    }
                }
                deferred.await().getOrThrow()
            }
            Result.success(Unit)
        } catch (c: CancellationException) {
            throw c
        } catch (e: Exception) {
            GcLog.e(e, "IosSftpService: Connection test failed: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun calculateUploadPlan(
        config: SftpConfig,
        db: ToyDatabase,
        onHostKeyUnverified: suspend (hostname: String, port: Int, fingerprint: String) -> Boolean
    ): Result<List<SyncAction>> = withContext(Dispatchers.IO) {
        val bridge = registeredSftpBridge
            ?: return@withContext Result.failure(IllegalStateException("iOS SFTP bridge is not registered"))
        try {
            val plan = mutableListOf<SyncAction>()
            val repository = ToyRepository(db)
            val localDataDir = repository.getDataPathSetting()
                ?: return@withContext Result.failure(Exception("Data directory is not configured."))

            plan.add(SyncAction("carmaker.json", "Upload", "Overwrite (JSON)"))
            plan.add(SyncAction("category_settings.json", "Upload", "Overwrite (JSON)"))
            val categories = repository.getCategorySettings()
            categories.forEach { cat ->
                plan.add(SyncAction("${cat.imagePrefix}list.json", "Upload", "Overwrite (JSON)"))
            }

            val allLocalFiles = mutableListOf<okio.Path>()
            val localDataPath = localDataDir.toPath()
            if (FileSystem.SYSTEM.exists(localDataPath)) {
                allLocalFiles.addAll(
                    FileSystem.SYSTEM.list(localDataPath).filter {
                        val isRegular = FileSystem.SYSTEM.metadataOrNull(it)?.isRegularFile == true
                        isRegular && (isAllowedFile(it.name) || it.name.lowercase().endsWith(".html"))
                    }
                )
            }

            val remoteFiles = awaitListRemoteFiles(bridge, config, treatMissingDirAsEmpty = true, onHostKeyUnverified)
            val remoteFileMap = remoteFiles.associateBy { it.name }

            allLocalFiles.forEach { localFilePath ->
                val fileName = localFilePath.name
                if (fileName.endsWith(".json", ignoreCase = true)) return@forEach

                val localMeta = FileSystem.SYSTEM.metadata(localFilePath)
                val localSize = localMeta.size ?: 0L
                val localMtimeSec = (localMeta.lastModifiedAtMillis ?: 0L) / 1000L

                val remoteInfo = remoteFileMap[fileName]
                if (remoteInfo == null) {
                    plan.add(SyncAction(fileName, "Upload", "New File"))
                } else {
                    if (localSize != remoteInfo.size) {
                        plan.add(SyncAction(fileName, "Upload", "Size Changed"))
                    } else if (localMtimeSec > remoteInfo.mtimeSec) {
                        plan.add(SyncAction(fileName, "Upload", "Newer Timestamp"))
                    }
                }
            }
            Result.success(plan)
        } catch (c: CancellationException) {
            throw c
        } catch (e: Exception) {
            GcLog.e(e, "IosSftpService: calculateUploadPlan failed: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun calculateDownloadPlan(
        config: SftpConfig,
        db: ToyDatabase,
        onHostKeyUnverified: suspend (hostname: String, port: Int, fingerprint: String) -> Boolean
    ): Result<List<SyncAction>> = withContext(Dispatchers.IO) {
        val bridge = registeredSftpBridge
            ?: return@withContext Result.failure(IllegalStateException("iOS SFTP bridge is not registered"))
        try {
            val plan = mutableListOf<SyncAction>()
            val repository = ToyRepository(db)
            val localDataDir = repository.getDataPathSetting()
                ?: return@withContext Result.failure(Exception("Data directory is not configured."))

            val remoteFiles = awaitListRemoteFiles(bridge, config, treatMissingDirAsEmpty = false, onHostKeyUnverified)
            val localDataPath = localDataDir.toPath()

            remoteFiles.forEach { remoteFile ->
                if (!remoteFile.isRegularFile) return@forEach
                val fileName = remoteFile.name
                val localFilePath = localDataPath.div(fileName)

                if (fileName.endsWith(".json", ignoreCase = true)) {
                    plan.add(SyncAction(fileName, "Download", "Overwrite (JSON)"))
                } else if (isAllowedFile(fileName) || fileName.lowercase().endsWith(".html")) {
                    if (!FileSystem.SYSTEM.exists(localFilePath)) {
                        plan.add(SyncAction(fileName, "Download", "New File"))
                    } else {
                        val localMeta = FileSystem.SYSTEM.metadata(localFilePath)
                        val localSize = localMeta.size ?: 0L
                        val localMtimeSec = (localMeta.lastModifiedAtMillis ?: 0L) / 1000L
                        if (localSize != remoteFile.size) {
                            plan.add(SyncAction(fileName, "Download", "Size Changed"))
                        } else if (remoteFile.mtimeSec > localMtimeSec) {
                            plan.add(SyncAction(fileName, "Download", "Newer Timestamp"))
                        }
                    }
                }
            }
            Result.success(plan)
        } catch (c: CancellationException) {
            throw c
        } catch (e: Exception) {
            GcLog.e(e, "IosSftpService: calculateDownloadPlan failed: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun uploadData(
        config: SftpConfig,
        db: ToyDatabase,
        onHostKeyUnverified: suspend (hostname: String, port: Int, fingerprint: String) -> Boolean,
        selectedFiles: Set<String>?,
        onProgress: (status: String, progress: Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val bridge = registeredSftpBridge
            ?: return@withContext Result.failure(IllegalStateException("iOS SFTP bridge is not registered"))
        setIdleTimerDisabled(true)
        try {
            val repository = ToyRepository(db)
            val localDataDir = repository.getDataPathSetting()
                ?: return@withContext Result.failure(Exception("Data directory is not configured."))

            onProgress("Exporting database to local files...", 0.1f)
            val filesToWrite = mutableListOf<Pair<String, String>>()
            if (selectedFiles == null || selectedFiles.contains("carmaker.json")) {
                filesToWrite.add("carmaker.json" to ImportExportService.exportMakers(db))
            }
            if (selectedFiles == null || selectedFiles.contains("category_settings.json")) {
                filesToWrite.add("category_settings.json" to ImportExportService.exportCategorySettings(db))
            }
            val categories = repository.getCategorySettings()
            categories.forEach { cat ->
                val fileName = "${cat.imagePrefix}list.json"
                if (selectedFiles == null || selectedFiles.contains(fileName)) {
                    filesToWrite.add(fileName to ImportExportService.exportToys(db, cat.category))
                }
            }

            val localDataPath = localDataDir.toPath()
            if (!FileSystem.SYSTEM.exists(localDataPath)) {
                FileSystem.SYSTEM.createDirectories(localDataPath)
            }
            for ((fileName, jsonContent) in filesToWrite) {
                val path = localDataPath.div(fileName)
                FileSystem.SYSTEM.write(path) { writeUtf8(jsonContent) }
            }

            onProgress("Connecting to SFTP server...", 0.3f)
            val remoteFiles = awaitListRemoteFiles(bridge, config, treatMissingDirAsEmpty = true, onHostKeyUnverified)
            val remoteFileMap = remoteFiles.associateBy { it.name }

            val uploadPairs = mutableListOf<Pair<String, String>>()
            for ((fileName, _) in filesToWrite) {
                uploadPairs.add(localDataPath.div(fileName).toString() to sftpRemotePath(config.remoteDir, fileName))
            }

            val allLocalFiles = if (FileSystem.SYSTEM.exists(localDataPath)) {
                FileSystem.SYSTEM.list(localDataPath).filter {
                    val name = it.name
                    val isRegular = FileSystem.SYSTEM.metadataOrNull(it)?.isRegularFile == true
                    isRegular && !name.endsWith(".json", ignoreCase = true) && (isAllowedFile(name) || name.lowercase().endsWith(".html"))
                }
            } else emptyList()

            val candidateMedia = if (selectedFiles != null) {
                allLocalFiles.filter { selectedFiles.contains(it.name) }
            } else {
                allLocalFiles
            }

            for (localFilePath in candidateMedia) {
                val fileName = localFilePath.name
                val localMeta = FileSystem.SYSTEM.metadata(localFilePath)
                val localSize = localMeta.size ?: 0L
                val localMtimeSec = (localMeta.lastModifiedAtMillis ?: 0L) / 1000L
                val remoteInfo = remoteFileMap[fileName]
                val shouldUpload = if (remoteInfo == null) {
                    true
                } else if (localSize != remoteInfo.size) {
                    true
                } else {
                    localMtimeSec > remoteInfo.mtimeSec
                }
                if (shouldUpload) {
                    uploadPairs.add(localFilePath.toString() to sftpRemotePath(config.remoteDir, fileName))
                }
            }

            // Resolve Compose resource strings on the main thread (UIScreen access in ResourceEnvironment.ios.kt)
            // and avoid blocking Swift's cooperative pool with runBlocking per file (BUG-024).
            val (uploadingMsg, uploadingProgressTemplate) = withContext(Dispatchers.Main) {
                getString(Res.string.sftp_status_uploading_files) to
                    getString(Res.string.sftp_status_uploading_files_progress, -111111, -222222)
            }
            onProgress(uploadingMsg, 0.5f)
            if (uploadPairs.isNotEmpty()) {
                // Include any host key approved during awaitListRemoteFiles so we don't prompt twice.
                val uploadConfig = config.copy(
                    approvedFingerprints = (config.approvedFingerprints + readApprovedFingerprints(repository)).distinct()
                )
                withHostKeyRetry(uploadConfig, onHostKeyUnverified) { effectiveConfig, verifyCb ->
                    val deferred = CompletableDeferred<Result<Unit>>()
                    bridge.uploadFiles(
                        host = effectiveConfig.host,
                        port = effectiveConfig.port,
                        username = effectiveConfig.username,
                        password = effectiveConfig.password,
                        remoteDir = effectiveConfig.remoteDir,
                        filePairs = uploadPairs,
                        approvedFingerprints = effectiveConfig.approvedFingerprints,
                        verifyHostKey = verifyCb,
                        onFileUploaded = { index, total ->
                            val progressVal = 0.5f + (0.5f * index / total.coerceAtLeast(1))
                            val msg = uploadingProgressTemplate
                                .replace("-111111", index.toString())
                                .replace("-222222", total.toString())
                            onProgress(msg, progressVal)
                        }
                    ) { errorMessage ->
                        if (errorMessage != null) {
                            deferred.complete(Result.failure(Exception(errorMessage)))
                        } else {
                            deferred.complete(Result.success(Unit))
                        }
                    }
                    deferred.await().getOrThrow()
                }
            }

            onProgress("Upload Complete!", 1.0f)
            Result.success(Unit)
        } catch (c: CancellationException) {
            throw c
        } catch (e: Exception) {
            GcLog.e(e, "IosSftpService: Upload failed: ${e.message}")
            Result.failure(e)
        } finally {
            setIdleTimerDisabled(false)
        }
    }

    override suspend fun downloadData(
        config: SftpConfig,
        db: ToyDatabase,
        onHostKeyUnverified: suspend (hostname: String, port: Int, fingerprint: String) -> Boolean,
        selectedFiles: Set<String>?,
        onProgress: (status: String, progress: Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val bridge = registeredSftpBridge
            ?: return@withContext Result.failure(IllegalStateException("iOS SFTP bridge is not registered"))
        setIdleTimerDisabled(true)
        try {
            val repository = ToyRepository(db)
            val localDataDir = repository.getDataPathSetting()
                ?: return@withContext Result.failure(Exception("Data directory is not configured."))

            val localDataPath = localDataDir.toPath()
            if (!FileSystem.SYSTEM.exists(localDataPath)) {
                FileSystem.SYSTEM.createDirectories(localDataPath)
            }

            onProgress("Connecting to SFTP server...", 0.1f)
            val remoteFiles = awaitListRemoteFiles(bridge, config, treatMissingDirAsEmpty = false, onHostKeyUnverified)

            val downloadItems = mutableListOf<IosDownloadItem>()

            // 1. JSON files
            remoteFiles.filter { it.isRegularFile && it.name.endsWith(".json", ignoreCase = true) }.forEach { rf ->
                if (selectedFiles == null || selectedFiles.contains(rf.name)) {
                    downloadItems.add(
                        IosDownloadItem(
                            remotePath = sftpRemotePath(config.remoteDir, rf.name),
                            localPath = localDataPath.div(rf.name).toString(),
                            mtimeSec = rf.mtimeSec
                        )
                    )
                }
            }

            // 2. Media & HTML files
            val allowedRemoteImages = remoteFiles.filter {
                it.isRegularFile && (isAllowedFile(it.name) || it.name.lowercase().endsWith(".html"))
            }
            val imagesToDownload = if (selectedFiles != null) {
                allowedRemoteImages.filter { selectedFiles.contains(it.name) }
            } else {
                allowedRemoteImages
            }

            imagesToDownload.forEach { remoteImg ->
                val fileName = remoteImg.name
                val localFilePath = localDataPath.div(fileName)
                val shouldDownload = if (!FileSystem.SYSTEM.exists(localFilePath)) {
                    true
                } else {
                    val localMeta = FileSystem.SYSTEM.metadata(localFilePath)
                    val localSize = localMeta.size ?: 0L
                    val localMtimeSec = (localMeta.lastModifiedAtMillis ?: 0L) / 1000L
                    if (localSize != remoteImg.size) {
                        true
                    } else {
                        remoteImg.mtimeSec > localMtimeSec
                    }
                }
                if (shouldDownload) {
                    downloadItems.add(
                        IosDownloadItem(
                            remotePath = sftpRemotePath(config.remoteDir, fileName),
                            localPath = localFilePath.toString(),
                            mtimeSec = remoteImg.mtimeSec
                        )
                    )
                }
            }

            val (downloadingMsg, downloadingProgressTemplate) = withContext(Dispatchers.Main) {
                getString(Res.string.sftp_status_downloading_files) to
                    getString(Res.string.sftp_status_downloading_files_progress, -111111, -222222)
            }
            onProgress(downloadingMsg, 0.3f)
            if (downloadItems.isNotEmpty()) {
                val downloadConfig = config.copy(
                    approvedFingerprints = (config.approvedFingerprints + readApprovedFingerprints(repository)).distinct()
                )
                withHostKeyRetry(downloadConfig, onHostKeyUnverified) { effectiveConfig, verifyCb ->
                    val deferred = CompletableDeferred<Result<Unit>>()
                    bridge.downloadFiles(
                        host = effectiveConfig.host,
                        port = effectiveConfig.port,
                        username = effectiveConfig.username,
                        password = effectiveConfig.password,
                        items = downloadItems,
                        approvedFingerprints = effectiveConfig.approvedFingerprints,
                        verifyHostKey = verifyCb,
                        onFileDownloaded = { index, total ->
                            val progressVal = 0.3f + (0.5f * index / total.coerceAtLeast(1))
                            val msg = downloadingProgressTemplate
                                .replace("-111111", index.toString())
                                .replace("-222222", total.toString())
                            onProgress(msg, progressVal)
                        }
                    ) { errorMessage ->
                        if (errorMessage != null) {
                            deferred.complete(Result.failure(Exception(errorMessage)))
                        } else {
                            deferred.complete(Result.success(Unit))
                        }
                    }
                    deferred.await().getOrThrow()
                }

                // Evict Coil memory and disk caches so updated photos display immediately (BUG-019).
                runCatching {
                    val loader = SingletonImageLoader.get(PlatformContext.INSTANCE)
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                }
            }

            onProgress("Importing downloaded data to database...", 0.85f)
            fun readLocalJson(fileName: String): String? {
                val file = localDataPath.div(fileName)
                return if (FileSystem.SYSTEM.exists(file)) {
                    FileSystem.SYSTEM.read(file) { readUtf8() }
                } else null
            }

            // Serialize against BackupRestoreService / DatabaseResetService and batch into a single SQLite transaction (BUG-019).
            CollectionWriteLock.mutex.withLock {
                db.transaction {
                    if (selectedFiles == null || selectedFiles.contains("category_settings.json")) {
                        readLocalJson("category_settings.json")?.let {
                            ImportExportService.importCategorySettings(db, it)
                        }
                    }

                    if (selectedFiles == null || selectedFiles.contains("carmaker.json") || selectedFiles.contains("makers.json")) {
                        (readLocalJson("carmaker.json") ?: readLocalJson("makers.json"))?.let {
                            ImportExportService.importMakers(db, it)
                        }
                    }

                    val activeCategories = repository.getCategorySettings()
                    activeCategories.forEach { cat ->
                        val fileName = "${cat.imagePrefix}list.json"
                        if (selectedFiles == null || selectedFiles.contains(fileName) ||
                            selectedFiles.contains("${cat.category}s.json") ||
                            selectedFiles.contains("${cat.category}list.json") ||
                            selectedFiles.contains("${cat.category}.json")
                        ) {
                            val content = readLocalJson(fileName)
                                ?: readLocalJson("${cat.category}s.json")
                                ?: readLocalJson("${cat.category}list.json")
                                ?: readLocalJson("${cat.category}.json")
                            if (content != null) {
                                ImportExportService.importToys(db, cat.category, content)
                            }
                        }
                    }
                }
            }

            onProgress("Download Complete!", 1.0f)
            Result.success(Unit)
        } catch (c: CancellationException) {
            throw c
        } catch (e: Exception) {
            GcLog.e(e, "IosSftpService: Download failed: ${e.message}")
            Result.failure(e)
        } finally {
            setIdleTimerDisabled(false)
        }
    }
}
