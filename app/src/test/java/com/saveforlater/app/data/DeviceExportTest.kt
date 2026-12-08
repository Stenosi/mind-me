package com.saveforlater.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceExportTest {
    @Test
    fun `only pictures and videos go to the gallery`() {
        assertTrue(goesToGallery(ItemKind.IMAGE, "image/png"))
        assertTrue(goesToGallery(ItemKind.VIDEO, "video/mp4"))
        assertFalse(goesToGallery(ItemKind.PDF, "application/pdf"))
        assertFalse(goesToGallery(ItemKind.AUDIO, "audio/mpeg"))
        assertFalse(goesToGallery(ItemKind.FILE, "application/octet-stream"))
        // A picture of a type nothing recognises would be refused by the gallery.
        assertFalse(goesToGallery(ItemKind.IMAGE, "application/octet-stream"))
    }

    @Test
    fun `the declared type follows the extension`() {
        assertEquals("text/markdown", exportMime("text/markdown", "text/plain"))
        assertEquals("application/octet-stream", exportMime(null, "text/plain"))
        assertEquals("image/heic", exportMime(null, "image/heic"))
        assertEquals("application/octet-stream", exportMime(null, null))
    }

    @Test
    fun `a taken name gets a number before the extension`() {
        val here = setOf("photo.jpg", "photo (1).jpg", "notes", ".hidden")
        assertEquals("new.jpg", freeName("new.jpg") { it in here })
        assertEquals("photo (2).jpg", freeName("photo.jpg") { it in here })
        assertEquals("notes (1)", freeName("notes") { it in here })
        assertEquals(".hidden (1)", freeName(".hidden") { it in here })
    }
}
