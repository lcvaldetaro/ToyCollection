package com.gepetto.toydb.utils

import club.gepetto.composeutils.PlatformBitmap
import okio.FileSystem
import platform.Foundation.NSHomeDirectory

actual val systemFileSystem: FileSystem = FileSystem.SYSTEM

// The app sandbox root. Only used as a desktop-style fallback in SyncImage.resolveImagesDir();
// on iOS ImageResolverConfig.imagesPath is always set in Main.kt, so this is not reached.
actual fun userHomeDirectory(): String? = NSHomeDirectory()

actual fun isWebPlatform(): Boolean = false

actual fun getDefaultBaseUrl(): String = "https://gepetto.club/database/"

actual fun createToyHttpClient(block: io.ktor.client.HttpClientConfig<*>.() -> Unit): io.ktor.client.HttpClient {
    return club.gepetto.composeutils.createPlatformHttpClient(block)
}

actual fun renderTextBitmap(text: String, textSize: Float, textColor: Int): PlatformBitmap =
    club.gepetto.composeutils.textAsBitmap(text, textSize, textColor)
