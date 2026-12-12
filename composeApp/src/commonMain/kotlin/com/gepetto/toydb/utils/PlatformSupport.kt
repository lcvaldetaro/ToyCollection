package com.gepetto.toydb.utils

import okio.FileSystem

/** File system used for local images and exports. On the web target it is an empty stub. */
expect val systemFileSystem: FileSystem

/** User home directory, or null when the platform has none (web). */
expect fun userHomeDirectory(): String?

/** True only on the browser (wasmJs) target. */
expect fun isWebPlatform(): Boolean

/** Default base URL for database synchronization. Returns DEFAULT_REMOTE_BASE_URL, except on Web, where it resolves to origin + /database/. */
expect fun getDefaultBaseUrl(): String

/** Platform HTTP client configured to support server cipher suites on desktop, android, and web. */
expect fun createToyHttpClient(block: io.ktor.client.HttpClientConfig<*>.() -> Unit = {}): io.ktor.client.HttpClient

/**
 * Fallback badge image with [text] (toy reference number or maker name) for toys and makers without a photo.
 * Delegates to club.gepetto.composeutils.textAsBitmap across all platforms (gepetto-utils 2.1.5+).
 */
expect fun renderTextBitmap(
    text: String,
    textSize: Float = 120f,
    textColor: Int = 0xFF000000.toInt()
): club.gepetto.composeutils.PlatformBitmap
