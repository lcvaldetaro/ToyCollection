package com.gepetto.toydb.utils

// Kept in its own file: common PlatformSupport.kt has only expect declarations. A top-level
// property there would create a JVM class PlatformSupportKt that clashes with the platform
// PlatformSupport.kt files of the same package.

/** Default remote base URL for downloading the toy collection (JSON files and photos). Single source of truth. */
const val DEFAULT_REMOTE_BASE_URL = "http://valdetaro.com/database/"
