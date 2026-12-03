package com.gepetto.toydb.platform

import platform.Foundation.NSUserDefaults

actual object SettingsStorage {
    private val defaults: NSUserDefaults
        get() = NSUserDefaults.standardUserDefaults

    actual fun initContext(context: Any?) {
        // No-op on iOS
    }

    actual fun getString(key: String, defaultValue: String): String {
        val obj = defaults.objectForKey(key) ?: return defaultValue
        return defaults.stringForKey(key) ?: defaultValue
    }

    actual fun putString(key: String, value: String) {
        defaults.setObject(value, forKey = key)
    }

    actual fun getInt(key: String, defaultValue: Int): Int {
        val obj = defaults.objectForKey(key) ?: return defaultValue
        return defaults.integerForKey(key).toInt()
    }

    actual fun putInt(key: String, value: Int) {
        defaults.setInteger(value.toLong(), forKey = key)
    }

    actual fun getBoolean(key: String, defaultValue: Boolean): Boolean {
        val obj = defaults.objectForKey(key) ?: return defaultValue
        return defaults.boolForKey(key)
    }

    actual fun putBoolean(key: String, value: Boolean) {
        defaults.setBool(value, forKey = key)
    }

    actual fun remove(key: String) {
        defaults.removeObjectForKey(key)
    }
}
