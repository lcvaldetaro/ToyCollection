package com.gepetto.toydb.utils

import club.gepetto.composeutils.toImageBitmap
import kotlin.test.Test
import kotlin.test.assertEquals

class RenderTextBitmapDesktopTest {

    @Test
    fun testRenderTextBitmapDarkAndLightText() {
        val darkTextBitmap = renderTextBitmap(text = "59", textColor = 0xFF000000.toInt()).toImageBitmap()
        assertEquals(300, darkTextBitmap.width)
        assertEquals(200, darkTextBitmap.height)

        val lightTextBitmap = renderTextBitmap(
            text = "Parma / Russkit Long Maker Name",
            textColor = 0xFFFFFFFF.toInt()
        ).toImageBitmap()
        assertEquals(300, lightTextBitmap.width)
        assertEquals(200, lightTextBitmap.height)
    }

    @Test
    fun testRenderTextBitmapEmptyString() {
        val emptyBitmap = renderTextBitmap(text = "", textColor = 0xFF000000.toInt()).toImageBitmap()
        assertEquals(300, emptyBitmap.width)
        assertEquals(200, emptyBitmap.height)
    }
}
