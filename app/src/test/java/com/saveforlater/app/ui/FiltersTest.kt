package com.saveforlater.app.ui

import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.data.ItemKind
import com.saveforlater.app.ui.search.isMusicLink
import com.saveforlater.app.ui.search.isSocialLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FiltersTest {
    @Test fun musicLinks() {
        assertTrue(isMusicLink("https://open.spotify.com/track/1"))
        assertTrue(isMusicLink("https://music.youtube.com/watch?v=1"))
        assertTrue(isMusicLink("https://soundcloud.com/a/b"))
        assertTrue(isMusicLink("https://artist.bandcamp.com/album/x"))
        assertTrue(isMusicLink("https://music.amazon.it/albums/1"))
        // Plain YouTube is a video site, not a music one.
        assertFalse(isMusicLink("https://www.youtube.com/watch?v=1"))
        assertFalse(isMusicLink("https://example.com"))
        assertFalse(isMusicLink(null))
    }

    @Test fun socialLinks() {
        assertTrue(isSocialLink("https://www.instagram.com/reel/1/"))
        assertTrue(isSocialLink("https://www.threads.net/@a/post/1"))
        assertTrue(isSocialLink("https://x.com/a/status/1"))
        assertTrue(isSocialLink("https://old.reddit.com/r/a"))
        assertFalse(isSocialLink("https://example.com/instagram.com"))
        assertFalse(isSocialLink("https://notinstagram.com"))
        assertFalse(isSocialLink(null))
    }

    private fun file(name: String, mime: String?, kind: ItemKind) = ItemEntity(
        id = name, kind = kind, url = null, filePath = "/files/$name", mime = mime, title = name,
        collectionId = "c", createdAt = 1, updatedAt = 1,
    )

    @Test fun fileGroups() {
        assertEquals(FileGroup.IMAGES, file("a.png", "image/png", ItemKind.IMAGE).fileGroup())
        assertEquals(FileGroup.VIDEO_GIF, file("a.gif", "image/gif", ItemKind.IMAGE).fileGroup())
        assertEquals(FileGroup.VIDEO_GIF, file("a.mp4", "video/mp4", ItemKind.VIDEO).fileGroup())
        assertEquals(FileGroup.AUDIO, file("a.mp3", "audio/mpeg", ItemKind.AUDIO).fileGroup())
        assertEquals(FileGroup.DOCUMENTS, file("a.pdf", "application/pdf", ItemKind.PDF).fileGroup())
        assertEquals(FileGroup.SPREADSHEETS, file("a.xlsx", null, ItemKind.FILE).fileGroup())
        assertEquals(FileGroup.PRESENTATIONS, file("a.pptx", null, ItemKind.FILE).fileGroup())
        assertEquals(FileGroup.ARCHIVES, file("a.zip", "application/zip", ItemKind.FILE).fileGroup())
        assertEquals(FileGroup.MODELS_3D, file("a.glb", null, ItemKind.FILE).fileGroup())
        assertEquals(FileGroup.OTHER, file("a.xyz", null, ItemKind.FILE).fileGroup())
    }

    @Test fun aVideoLinkCountsAsAVideo() {
        // The same mark the browser extension writes, so a reel saved there shows the Play look on the phone too.
        val reel = ItemEntity(
            id = "r", kind = ItemKind.LINK, url = "https://instagram.com/reel/1", mime = "video/link",
            collectionId = "c", createdAt = 1, updatedAt = 1,
        )
        assertTrue(reel.isVideo)
    }
}
