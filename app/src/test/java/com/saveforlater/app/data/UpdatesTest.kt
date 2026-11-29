package com.saveforlater.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which published version is offered as an update, tried on made-up answers (no network). */
class UpdatesTest {
    private val base = "https://github.com/Stenosi/mind-me/releases/download/v0.6.0"

    private fun asset(name: String, url: String = "$base/$name", size: Int = 100) =
        """{"name":"$name","browser_download_url":"$url","size":$size}"""

    private fun release(vararg assets: String) = """{"tag_name":"v0.6.0","assets":[${assets.joinToString(",")}]}"""

    @Test fun theFastApkIsTheOneOffered() {
        val found = parseRelease(release(asset("MindMe-v0.6.0-debug.apk", size = 900), asset("MindMe-v0.6.0.apk")))
        assertEquals(AppRelease("0.6.0", "$base/MindMe-v0.6.0.apk", 100), found)
    }

    @Test fun aReleaseWithoutTheApkIsIgnored() {
        assertNull(parseRelease(release()))
        assertNull(parseRelease(release(asset("MindMe-v0.6.0-debug.apk"))))
    }

    @Test fun aFileFromElsewhereIsRefused() {
        assertNull(parseRelease(release(asset("MindMe-v0.6.0.apk", url = "https://example.com/MindMe-v0.6.0.apk"))))
        assertNull(parseRelease(release(asset("MindMe-v0.6.0.apk", url = "http://github.com/Stenosi/mind-me/releases/download/x"))))
    }

    @Test fun anUnreadableAnswerIsIgnored() {
        assertNull(parseRelease("""{"message":"API rate limit exceeded"}"""))
        assertNull(parseRelease("<html>"))
    }

    @Test fun versionsAreComparedNumberByNumber() {
        assertTrue(isNewerVersion("0.5.1", "0.5.0"))
        assertTrue(isNewerVersion("0.10.0", "0.9.9"))
        assertTrue(isNewerVersion("v1.0.0", "0.9.0"))
        assertFalse(isNewerVersion("0.5.0", "0.5.0"))
        assertFalse(isNewerVersion("0.4.0", "0.5.0"))
        assertFalse(isNewerVersion("0.5", "0.5.0"))
        assertFalse(isNewerVersion("nightly", "0.5.0"))
    }
}
