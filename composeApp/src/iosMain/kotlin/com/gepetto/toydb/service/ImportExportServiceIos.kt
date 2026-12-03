package com.gepetto.toydb.service

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale

actual fun getCurrentDateString(): String {
    val formatter = NSDateFormatter().apply {
        locale = NSLocale(localeIdentifier = "en_US_POSIX")
        dateFormat = "MMMM d, yyyy"
    }
    return formatter.stringFromDate(NSDate())
}
