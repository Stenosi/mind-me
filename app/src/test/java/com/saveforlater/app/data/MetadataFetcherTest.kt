package com.saveforlater.app.data

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What is read from a page, tried on made-up pages (no network). */
class MetadataFetcherTest {
    private val fetcher = MetadataFetcher()

    private fun read(head: String, url: String = "https://shop.example/items/42") =
        fetcher.parse(Jsoup.parse("<html><head>$head</head><body></body></html>", url))

    @Test fun openGraphTagsWinOverThePlainTitle() {
        val found = read(
            """
            <title>Plain title</title>
            <meta property="og:title" content="Shared title">
            <meta property="og:description" content="About it">
            <meta property="og:site_name" content="Example Shop">
            <meta property="og:image" content="https://cdn.example/p.jpg">
            <meta name="author" content="Sam">
            """,
        )
        assertEquals("Shared title", found.title)
        assertEquals("About it", found.description)
        assertEquals("Example Shop", found.siteName)
        assertEquals("https://cdn.example/p.jpg", found.imageUrl)
        assertEquals("Sam", found.author)
        assertFalse(found.isVideo)
    }

    @Test fun withoutTagsThePageTitleAndDescriptionAreUsed() {
        val found = read("""<title>  Plain title </title><meta name="description" content="Short">""")
        assertEquals("Plain title", found.title)
        assertEquals("Short", found.description)
        assertNull(found.imageUrl)
        assertNull(found.siteName)
    }

    @Test fun relativePictureAndIconBecomeFullAddresses() {
        val found = read("""<meta property="og:image" content="/img/p.jpg"><link rel="icon" href="static/i.png">""")
        assertEquals("https://shop.example/img/p.jpg", found.imageUrl)
        assertEquals("https://shop.example/items/static/i.png", found.faviconUrl)
    }

    @Test fun aPageWithoutAnIconFallsBackToTheUsualAddress() {
        assertEquals("https://shop.example/favicon.ico", read("<title>x</title>").faviconUrl)
    }

    @Test fun emptyTagsAreIgnored() {
        val found = read("""<title>Real</title><meta property="og:title" content="   ">""")
        assertEquals("Real", found.title)
    }

    @Test fun videosAreRecognised() {
        assertTrue(read("""<meta property="og:type" content="video.other">""").isVideo)
        assertTrue(read("""<meta property="og:video" content="https://cdn.example/v.mp4">""").isVideo)
        assertTrue(read("<title>x</title>", "https://www.twitch.tv/videos/1").isVideo)
        assertTrue(read("<title>x</title>", "https://www.instagram.com/reel/abc/").isVideo)
        assertFalse(read("<title>x</title>", "https://www.instagram.com/p/abc/").isVideo)
    }

    @Test fun titlesThatOnlyNameTheSiteAreGeneric() {
        assertTrue(MetadataFetcher.isGenericTitle("  Instagram "))
        assertTrue(MetadataFetcher.isGenericTitle("Before you continue to YouTube"))
        assertFalse(MetadataFetcher.isGenericTitle("Instagram tips for beginners"))
    }

    @Test fun theAppAlwaysSaysWhoItIs() {
        // Never pass as another program to get past a block.
        assertTrue("SaveForLaterPreview" in MetadataFetcher.USER_AGENT)
        assertFalse(Regex("(?i)bot|facebookexternalhit|crawler").containsMatchIn(MetadataFetcher.USER_AGENT))
    }
}
