package com.gepetto.toydb.ui

import club.gepetto.utils.GcAppInfo
import com.gepetto.toydb.CommonConfig
import kotlin.test.Test
import kotlin.test.assertEquals

class VersionDisplayTest {

    @Test
    fun testPlatformVersionCodeSuffixes() {
        val base = CommonConfig.versionCode
        assertEquals(base * 10 + 1, CommonConfig.androidVersionCode)
        assertEquals(base * 10 + 4, CommonConfig.desktopVersionCodeMac)
        assertEquals(base * 10 + 5, CommonConfig.desktopVersionCodeWindows)
        assertEquals(base * 10 + 6, CommonConfig.webVersionCode)
        assertEquals(base * 10 + 7, CommonConfig.iosVersionCode)

        assertEquals(1L, CommonConfig.androidVersionCode % 10)
        assertEquals(4L, CommonConfig.desktopVersionCodeMac % 10)
        assertEquals(5L, CommonConfig.desktopVersionCodeWindows % 10)
        assertEquals(6L, CommonConfig.webVersionCode % 10)
        assertEquals(7L, CommonConfig.iosVersionCode % 10)
    }

    @Test
    fun testResolveDisplayVersionReadsGcAppInfo() {
        val prevCode = GcAppInfo.versionCode
        val prevName = GcAppInfo.versionName
        try {
            val platformCodes = listOf(
                CommonConfig.androidVersionCode,
                CommonConfig.desktopVersionCodeMac,
                CommonConfig.desktopVersionCodeWindows,
                CommonConfig.webVersionCode,
                CommonConfig.iosVersionCode
            )
            for (code in platformCodes) {
                GcAppInfo.versionCode = code
                GcAppInfo.versionName = "3.9.99"
                assertEquals(code, resolveDisplayVersionCode())
                assertEquals("3.9.99", resolveDisplayVersionName())
            }
        } finally {
            GcAppInfo.versionCode = prevCode
            GcAppInfo.versionName = prevName
        }
    }

    @Test
    fun testResolveDisplayVersionFallbackWhenUninitialized() {
        val prevCode = GcAppInfo.versionCode
        val prevName = GcAppInfo.versionName
        try {
            GcAppInfo.versionCode = 1L
            GcAppInfo.versionName = "1.0"
            assertEquals(CommonConfig.versionName, resolveDisplayVersionName())
            // Fallback must always carry a platform suffix (1, 4, 5, 6, or 7), never raw base versionCode
            val resolved = resolveDisplayVersionCode()
            assertEquals(CommonConfig.versionCode, resolved / 10)
        } finally {
            GcAppInfo.versionCode = prevCode
            GcAppInfo.versionName = prevName
        }
    }
}
