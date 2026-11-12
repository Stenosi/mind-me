package com.saveforlater.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlsTest {
    @Test fun normalizeUrl_acceptsHttpAndHttps() {
        assertEquals("https://example.com/a", normalizeUrl("  https://example.com/a  "))
        assertEquals("http://example.com", normalizeUrl("http://example.com"))
    }

    @Test fun normalizeUrl_rejectsWhatIsNotALink() {
        assertNull(normalizeUrl(""))
        assertNull(normalizeUrl("hello world"))
        assertNull(normalizeUrl("ftp://example.com"))
        assertNull(normalizeUrl("https://"))
        assertNull(normalizeUrl("example.com"))
        assertNull(normalizeUrl("https://exa mple.com"))
    }

    @Test fun hostOf_dropsWww() {
        assertEquals("example.com", hostOf("https://www.example.com/x"))
        assertEquals("music.youtube.com", hostOf("https://music.youtube.com/watch?v=1"))
        assertNull(hostOf(null))
        assertNull(hostOf("not a url"))
    }

    @Test fun extractFirstUrl_findsTheLinkInSharedText() {
        assertEquals("https://youtu.be/abc", extractFirstUrl("Look at this https://youtu.be/abc."))
        assertEquals("https://a.com/x", extractFirstUrl("Title (https://a.com/x)"))
        assertNull(extractFirstUrl("no link here"))
    }

    @Test fun extractLinkList_needsAtLeastTwoLinks() {
        assertEquals(listOf("https://a.com", "https://b.com"), extractLinkList("https://a.com\nhttps://b.com"))
        // A first line with a title is allowed, as in a shared collection.
        assertEquals(listOf("https://a.com", "https://b.com"), extractLinkList("My collection\nhttps://a.com\nhttps://b.com"))
        assertNull(extractLinkList("https://a.com"))
        assertNull(extractLinkList("https://a.com\nsome other text\nhttps://b.com"))
        // Repeated links count once.
        assertNull(extractLinkList("https://a.com\nhttps://a.com"))
    }

    @Test fun placeholderInitial_usesTheTitleThenTheSite() {
        assertEquals("M", placeholderInitial("my page", "https://x.com", "x.com"))
        assertEquals("X", placeholderInitial("https://x.com", "https://x.com", "x.com"))
        assertEquals("?", placeholderInitial("", null, "..."))
    }
}
