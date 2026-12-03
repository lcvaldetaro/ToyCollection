package com.gepetto.toydb.platform

import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

actual object PlatformHostHelper {
    actual fun getPlatformName(): String = "iOS"

    actual fun getOperatingSystem(): String = "iOS"

    actual fun currentTimeMillis(): Long =
        (NSDate().timeIntervalSince1970 * 1000.0).toLong()
}
