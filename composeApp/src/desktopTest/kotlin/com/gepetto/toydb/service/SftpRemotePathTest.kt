package com.gepetto.toydb.service

import kotlin.test.Test
import kotlin.test.assertEquals

class SftpRemotePathTest {

    @Test
    fun testBlankRemoteDirUsesHomeFolder() {
        assertEquals("carmaker.json", sftpRemotePath("", "carmaker.json"))
        assertEquals("carmaker.json", sftpRemotePath("   ", "carmaker.json"))
        assertEquals(".", sftpRemoteListDir(""))
        assertEquals(".", sftpRemoteListDir("  "))
    }

    @Test
    fun testRemoteDirWithoutTrailingSlash() {
        assertEquals("toys/car101.jpg", sftpRemotePath("toys", "car101.jpg"))
        assertEquals("/var/www/database/car101.jpg", sftpRemotePath("/var/www/database", "car101.jpg"))
        assertEquals("toys", sftpRemoteListDir("toys"))
    }

    @Test
    fun testRemoteDirWithTrailingSlash() {
        assertEquals("toys/car101.jpg", sftpRemotePath("toys/", "car101.jpg"))
        assertEquals("/car101.jpg", sftpRemotePath("/", "car101.jpg"))
        assertEquals("/", sftpRemoteListDir("/"))
    }

    @Test
    fun testRemoteDirIsTrimmed() {
        assertEquals("toys/car101.jpg", sftpRemotePath(" toys ", "car101.jpg"))
        assertEquals("toys", sftpRemoteListDir(" toys "))
    }
}
