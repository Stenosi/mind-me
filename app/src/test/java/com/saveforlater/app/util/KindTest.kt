package com.saveforlater.app.util

import com.saveforlater.app.data.ItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KindTest {
    @Test fun kindFor_followsTheMimeType() {
        assertEquals(ItemKind.IMAGE, kindFor("image/png", null))
        assertEquals(ItemKind.IMAGE, kindFor("image/gif", null))
        assertEquals(ItemKind.VIDEO, kindFor("video/mp4", null))
        assertEquals(ItemKind.AUDIO, kindFor("audio/mpeg", null))
        assertEquals(ItemKind.PDF, kindFor("application/pdf", null))
        assertEquals(ItemKind.DOCUMENT, kindFor("text/plain", null))
        assertEquals(ItemKind.DOCUMENT, kindFor("application/msword", null))
        assertEquals(ItemKind.FILE, kindFor("application/zip", null))
    }

    @Test fun kindFor_isNotCaseSensitive() {
        assertEquals(ItemKind.IMAGE, kindFor("IMAGE/JPEG", null))
    }

    @Test fun formatSize_isReadable() {
        assertEquals("512 B", formatSize(512))
        assertNull(formatSize(null))
        assertNull(formatSize(-1))
        // The decimal separator follows the language of the phone.
        assertTrue(formatSize(1536)!!.let { it == "1.5 KB" || it == "1,5 KB" })
    }
}
