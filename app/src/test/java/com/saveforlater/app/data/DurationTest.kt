package com.saveforlater.app.data

import com.saveforlater.app.ui.item.waveHeights
import org.jsoup.Jsoup
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How the length of a save is read, and how the drawing of a sound is worked out. */
class DurationTest {
    @Test fun writtenLikeYouTubeDoes() {
        assertEquals(635_000L, isoDurationMs("PT10M35S"))
        assertEquals(3_723_000L, isoDurationMs("PT1H2M3S"))
        assertEquals(90_061_000L, isoDurationMs("P1DT1H1M1S"))
        assertNull(isoDurationMs("PT0S"))
        assertNull(isoDurationMs("ten minutes"))
        assertNull(isoDurationMs(null))
    }

    @Test fun writtenAsSeconds() {
        assertEquals(215_000L, secondsDurationMs("215"))
        assertEquals(12_500L, secondsDurationMs(" 12.5 "))
        assertNull(secondsDurationMs("0"))
        assertNull(secondsDurationMs(""))
        assertNull(secondsDurationMs("99999999"))
    }

    @Test fun readFromAPage() {
        fun length(head: String) = MetadataFetcher().parse(Jsoup.parse("<html><head><title>x</title>$head</head></html>", "https://example.com")).durationMs
        assertEquals(201_000L, length("""<meta property="music:duration" content="201">"""))
        assertEquals(95_000L, length("""<meta itemprop="duration" content="PT1M35S">"""))
        assertNull(length(""))
    }

    @Test fun onlyTheSitesThatSayItAreAsked() {
        assertTrue(siteTellsDuration("https://www.youtube.com/watch?v=1"))
        assertTrue(siteTellsDuration("https://open.spotify.com/track/1"))
        assertFalse(siteTellsDuration("https://www.instagram.com/reel/1"))
        assertFalse(siteTellsDuration("https://notyoutube.com/x"))
    }

    @Test fun theLoudestSliceIsFullAndSilenceIsFlat() {
        // Three slices: loud, half as loud, silent (with samples), and one never reached.
        val heights = waveHeights(doubleArrayOf(4.0, 1.0, 0.0, 0.0), longArrayOf(4, 4, 4, 0))
        assertArrayEquals(floatArrayOf(1f, 0.5f, 0f, 0f), heights, 0.001f)
        assertArrayEquals(floatArrayOf(0f, 0f), waveHeights(doubleArrayOf(0.0, 0.0), longArrayOf(1, 1)), 0f)
    }
}
