@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
package com.gepetto.toydb.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import club.gepetto.GcLog
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.*
import platform.PhotosUI.*
import platform.UIKit.*
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

actual fun resolveImageUri(prefix: String, refNum: Int, picture: String?): String? {
    val customPath = ImageResolverConfig.imagesPath ?: return null
    val dir = customPath.toPath()
    val fs = FileSystem.SYSTEM
    if (fs.metadataOrNull(dir)?.isDirectory != true) return null

    // Same lookup as ImageResolver.android.kt. No folder listing (BUG-022).
    val extensions = listOf("jpg", "jpeg", "png", "gif", "webp", "JPG", "PNG", "GIF")
    val trimmedPic = picture?.trim()
    if (!trimmedPic.isNullOrEmpty()) {
        val exactFile = dir.div(trimmedPic)
        if (fs.exists(exactFile)) return exactFile.toString()
    }
    for (ext in extensions) {
        val candidate = dir.div("$prefix$refNum.$ext")
        if (fs.exists(candidate)) return candidate.toString()
    }
    return null
}

actual fun resolveBitmapUri(filename: String): String? {
    val customPath = ImageResolverConfig.imagesPath ?: return null
    val dir = customPath.toPath()
    val fs = FileSystem.SYSTEM
    if (fs.metadataOrNull(dir)?.isDirectory != true) return null

    val clean = filename.trim()
    if (clean.isEmpty()) return null
    val exact = dir.div(clean)
    // Same as ImageResolver.android.kt: exact name only (BUG-022).
    return if (fs.exists(exact)) exact.toString() else null
}

actual fun selectDirectoryDialog(title: String): String? = null

actual fun selectFileDialog(title: String, allowedExtensions: List<String>): String? = null

actual fun isDesktopPlatform(): Boolean = false

// Strong reference holder so the delegate is not garbage-collected while PHPickerViewController is presented
private var activeImagePickerDelegate: NSObject? = null

internal fun topViewController(): UIViewController? {
    val scenes = UIApplication.sharedApplication.connectedScenes
    val windowScene = scenes.firstOrNull { it is UIWindowScene } as? UIWindowScene
    val keyWindow = windowScene?.windows?.firstOrNull { (it as? UIWindow)?.isKeyWindow() == true } as? UIWindow
        ?: (windowScene?.windows?.firstOrNull() as? UIWindow)
        ?: UIApplication.sharedApplication.keyWindow
    var top = keyWindow?.rootViewController
    while (top?.presentedViewController != null) {
        top = top.presentedViewController
    }
    return top
}

@Composable
actual fun rememberImagePicker(onImagePicked: (String) -> Unit): () -> Unit {
    val currentOnImagePicked by rememberUpdatedState(onImagePicked)
    return remember {
        {
            val presenter = topViewController()
            if (presenter != null) {
                val config = PHPickerConfiguration().apply {
                    selectionLimit = 1
                    filter = PHPickerFilter.imagesFilter
                }
                val picker = PHPickerViewController(configuration = config)
                val delegate = object : NSObject(), PHPickerViewControllerDelegateProtocol {
                    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
                        picker.dismissViewControllerAnimated(true, completion = null)
                        activeImagePickerDelegate = null
                        val result = didFinishPicking.firstOrNull() as? PHPickerResult ?: return
                        val provider = result.itemProvider

                        fun savePickedData(nsData: NSData, ext: String) {
                            val tempDir = NSTemporaryDirectory().trimEnd('/') + "/picker"
                            val fm = NSFileManager.defaultManager
                            // Remove files from earlier picks; ToyForm/ToyDetailScreen/MakerDetailScreen copy into data/.
                            fm.removeItemAtPath(tempDir, error = null)
                            fm.createDirectoryAtPath(
                                tempDir,
                                withIntermediateDirectories = true,
                                attributes = null,
                                error = null
                            )
                            val fileName = "picked_${(NSDate().timeIntervalSince1970 * 1000).toLong()}.$ext"
                            val targetPath = "$tempDir/$fileName"
                            if (nsData.writeToFile(targetPath, atomically = true)) {
                                dispatch_async(dispatch_get_main_queue()) {
                                    currentOnImagePicked(targetPath)
                                }
                            } else {
                                GcLog.e("IosImagePicker: Failed to write picked image to $targetPath")
                            }
                        }

                        fun loadTranscodedJpegFallback() {
                            if (!provider.hasItemConformingToTypeIdentifier("public.image")) return
                            provider.loadDataRepresentationForTypeIdentifier("public.image") { rawData, error ->
                                if (rawData != null && rawData.length > 0uL) {
                                    val uiImage = UIImage.imageWithData(rawData)
                                    val jpegData = uiImage?.let { UIImageJPEGRepresentation(it, 0.92) }
                                    if (jpegData != null && jpegData.length > 0uL) {
                                        savePickedData(jpegData, "jpg")
                                    } else {
                                        GcLog.e("IosImagePicker: Failed to transcode image data to JPEG")
                                    }
                                } else if (error != null) {
                                    GcLog.e("IosImagePicker: Fallback image load failed: ${error.localizedDescription}")
                                }
                            }
                        }

                        // Preserve PNGs/GIFs directly; convert HEIC camera photos via "public.jpeg" (BUG-009 & BUG-018).
                        val preferred: Pair<String, String>? = when {
                            provider.hasItemConformingToTypeIdentifier("public.png") -> "public.png" to "png"
                            provider.hasItemConformingToTypeIdentifier("public.jpeg") -> "public.jpeg" to "jpg"
                            provider.hasItemConformingToTypeIdentifier("com.compuserve.gif") -> "com.compuserve.gif" to "gif"
                            else -> null
                        }

                        if (preferred != null) {
                            val (typeId, ext) = preferred
                            provider.loadDataRepresentationForTypeIdentifier(typeId) { data, error ->
                                if (data != null && data.length > 0uL) {
                                    savePickedData(data, ext)
                                } else {
                                    if (error != null) {
                                        GcLog.w("IosImagePicker: Preferred type $typeId failed (${error.localizedDescription}), trying JPEG transcode fallback")
                                    }
                                    loadTranscodedJpegFallback()
                                }
                            }
                        } else {
                            loadTranscodedJpegFallback()
                        }
                    }
                }
                activeImagePickerDelegate = delegate
                picker.delegate = delegate
                presenter.presentViewController(picker, animated = true, completion = null)
            }
        }
    }
}

actual fun formatTimestamp(timestamp: Long): String {
    val date = NSDate.dateWithTimeIntervalSince1970(timestamp / 1000.0)
    val formatter = NSDateFormatter().apply {
        dateFormat = "yyyy-MM-dd HH:mm:ss"
    }
    return formatter.stringFromDate(date)
}
