@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
package com.gepetto.toydb.platform

import club.gepetto.GcLog
import com.gepetto.toydb.utils.topViewController
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.Sink
import platform.Foundation.*
import platform.UIKit.*
import platform.UniformTypeIdentifiers.UTTypeZIP
import platform.darwin.NSObject

/**
 * iOS document picker implementation for Backup & Restore.
 * Note on contract difference vs Desktop/Android: on iOS, `UIDocumentPickerViewController(forExportingURLs:)`
 * requires an existing file URL, so [saveBackup] invokes [write] to a temporary file first (which triggers
 * `BackupPhase.Saving` progress UI) and then presents the export sheet.
 */
actual object BackupFileHelper {
    // Strong reference so Kotlin/Native GC does not collect the delegate while the modal sheet is visible.
    private var activeDocumentPickerDelegate: NSObject? = null

    actual suspend fun saveBackup(
        suggestedName: String,
        dialogTitle: String,
        write: suspend (Sink) -> Unit
    ): BackupSaveResult {
        val tempDir = (NSTemporaryDirectory().trimEnd('/') + "/backup").toPath()
        val tempPath = tempDir.div(suggestedName.ifBlank { "toy_collection_backup.zip" })
        try {
            FileSystem.SYSTEM.createDirectories(tempDir)
            FileSystem.SYSTEM.delete(tempPath, mustExist = false)

            withContext(Dispatchers.Main) {
                UIApplication.sharedApplication.idleTimerDisabled = true
            }
            try {
                val sink = FileSystem.SYSTEM.sink(tempPath)
                try {
                    write(sink)
                } finally {
                    runCatching { sink.close() }
                }
            } finally {
                withContext(Dispatchers.Main) {
                    UIApplication.sharedApplication.idleTimerDisabled = false
                }
            }

            val deferred = CompletableDeferred<BackupSaveResult>()
            val presented = withContext(Dispatchers.Main) {
                val presenter = topViewController() ?: return@withContext false
                val fileUrl = NSURL.fileURLWithPath(tempPath.toString())
                val picker = UIDocumentPickerViewController(forExportingURLs = listOf(fileUrl), asCopy = true)
                val delegate = object : NSObject(), UIDocumentPickerDelegateProtocol, UIAdaptivePresentationControllerDelegateProtocol {
                    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
                        activeDocumentPickerDelegate = null
                        val name = (didPickDocumentsAtURLs.firstOrNull() as? NSURL)?.lastPathComponent ?: suggestedName
                        deferred.complete(BackupSaveResult.Saved(name))
                    }

                    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
                        activeDocumentPickerDelegate = null
                        deferred.complete(BackupSaveResult.Cancelled)
                    }

                    override fun presentationControllerDidDismiss(presentationController: UIPresentationController) {
                        activeDocumentPickerDelegate = null
                        deferred.complete(BackupSaveResult.Cancelled)
                    }
                }
                activeDocumentPickerDelegate = delegate
                picker.delegate = delegate
                picker.presentationController?.delegate = delegate
                presenter.presentViewController(picker, animated = true, completion = null)
                true
            }
            if (!presented) {
                return BackupSaveResult.Failed("Unable to present document export sheet")
            }
            return deferred.await()
        } catch (c: CancellationException) {
            throw c
        } catch (e: Throwable) {
            GcLog.e(e, "BackupFileHelper.ios: saveBackup failed: ${e.message}")
            return BackupSaveResult.Failed(e.message ?: "Failed to save backup")
        } finally {
            runCatching { FileSystem.SYSTEM.delete(tempPath, mustExist = false) }
        }
    }

    actual suspend fun openBackup(dialogTitle: String): BackupOpenResult {
        try {
            val pickedUrlDeferred = CompletableDeferred<NSURL?>()
            val presented = withContext(Dispatchers.Main) {
                val presenter = topViewController() ?: return@withContext false
                val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeZIP), asCopy = true)
                val delegate = object : NSObject(), UIDocumentPickerDelegateProtocol, UIAdaptivePresentationControllerDelegateProtocol {
                    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
                        activeDocumentPickerDelegate = null
                        pickedUrlDeferred.complete(didPickDocumentsAtURLs.firstOrNull() as? NSURL)
                    }

                    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
                        activeDocumentPickerDelegate = null
                        pickedUrlDeferred.complete(null)
                    }

                    override fun presentationControllerDidDismiss(presentationController: UIPresentationController) {
                        activeDocumentPickerDelegate = null
                        pickedUrlDeferred.complete(null)
                    }
                }
                activeDocumentPickerDelegate = delegate
                picker.delegate = delegate
                picker.presentationController?.delegate = delegate
                presenter.presentViewController(picker, animated = true, completion = null)
                true
            }
            if (!presented) {
                return BackupOpenResult.Failed("Unable to present document picker")
            }

            val pickedUrl = pickedUrlDeferred.await() ?: return BackupOpenResult.Cancelled

            val fm = NSFileManager.defaultManager
            val cachesUrl = fm.URLsForDirectory(NSCachesDirectory, NSUserDomainMask).firstOrNull() as? NSURL
                ?: return BackupOpenResult.Failed("Unable to locate Caches directory")
            val cachesPath = cachesUrl.path ?: return BackupOpenResult.Failed("Invalid Caches directory path")
            fm.createDirectoryAtPath(cachesPath, withIntermediateDirectories = true, attributes = null, error = null)

            val targetPathStr = "$cachesPath/restore_backup.zip"
            fm.removeItemAtPath(targetPathStr, error = null)
            val targetUrl = NSURL.fileURLWithPath(targetPathStr)

            memScoped {
                val errPtr = alloc<ObjCObjectVar<NSError?>>()
                val moved = fm.moveItemAtURL(pickedUrl, toURL = targetUrl, error = errPtr.ptr)
                if (!moved) {
                    val errMsg = errPtr.value?.localizedDescription ?: "Failed to stage selected backup archive"
                    return BackupOpenResult.Failed(errMsg)
                }
            }
            return BackupOpenResult.Opened(targetPathStr.toPath(), isTemporary = true)
        } catch (c: CancellationException) {
            throw c
        } catch (e: Throwable) {
            GcLog.e(e, "BackupFileHelper.ios: openBackup failed: ${e.message}")
            return BackupOpenResult.Failed(e.message ?: "Failed to open backup")
        }
    }

    actual fun release(path: Path) {
        runCatching { FileSystem.SYSTEM.delete(path, mustExist = false) }
    }
}
