package com.gepetto.toydb.platform

import platform.Foundation.NSGlobalDomain
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

actual object LocaleHelper {
    private fun toLanguageCode(tag: String?): String =
        tag?.split('-', '_')?.firstOrNull()?.lowercase()?.ifEmpty { null } ?: "en"

    actual fun getSystemLanguageCode(): String {
        // The device language list, not the app's AppleLanguages override (BUG-008).
        val global = NSUserDefaults.standardUserDefaults.persistentDomainForName(NSGlobalDomain)
        val deviceFirst = (global?.get("AppleLanguages") as? List<*>)?.firstOrNull() as? String
        return toLanguageCode(deviceFirst ?: (NSLocale.preferredLanguages.firstOrNull() as? String))
    }

    actual fun setAppLocale(languageCode: String) {
        val defaults = NSUserDefaults.standardUserDefaults
        if (languageCode.isNotEmpty()) {
            defaults.setObject(listOf(languageCode), forKey = "AppleLanguages")
        } else {
            defaults.removeObjectForKey("AppleLanguages")
        }
        defaults.synchronize()
    }
}
