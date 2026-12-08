package com.saveforlater.app.data

import com.saveforlater.app.util.spaceText
import java.util.Locale
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DriveSpaceTest {
    private val gb = 1024L * 1024 * 1024

    private fun parse(text: String) = DriveSpace.parse(JSONObject(text))

    @Test
    fun readsWhatDriveSays() {
        val space = parse("""{"storageQuota":{"limit":"${15 * gb}","usage":"${3 * gb}"}}""")!!
        assertEquals(12 * gb, space.free)
        assertEquals(0.2f, space.full!!, 0.001f)
    }

    @Test
    fun anAccountWithoutLimitOrOverIt() {
        val open = parse("""{"storageQuota":{"usage":"$gb"}}""")!!
        assertNull(open.free)
        assertNull(open.full)
        val over = DriveSpace(used = 16 * gb, limit = 15 * gb)
        assertEquals(0L, over.free)
        assertEquals(1f, over.full!!, 0f)
        assertNull(parse("{}"))
    }

    @Test
    fun sizesAsGoogleWritesThem() {
        assertEquals("15 GB", spaceText(15 * gb, Locale.US))
        assertEquals("9,3 GB", spaceText((9.3 * gb).toLong(), Locale.ITALY))
        assertEquals("200 MB", spaceText(200L * 1024 * 1024, Locale.US))
        assertEquals("2 TB", spaceText(2048 * gb, Locale.US))
    }
}
