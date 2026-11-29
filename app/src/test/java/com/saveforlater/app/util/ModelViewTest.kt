package com.saveforlater.app.util

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelViewTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    // Start of image, an application segment, the start of the picture data and the end of image.
    private val picture = bytes(0xFF, 0xD8, 0xFF, 0xE0, 0x00, 0x04, 0x4A, 0x46, 0xFF, 0xDA, 0x00, 0x02, 0x12, 0x34, 0xFF, 0xD9)

    @Test fun theViewIsReadBackFromThePictureItWasWrittenIn() {
        val view = """{"turn":[0,0,0,1],"from":[0,0,1]}"""
        assertEquals(view, modelViewOf(withModelView(picture, view)))
    }

    @Test fun thePictureItselfIsNotTouched() {
        val written = withModelView(picture, "x")
        assertArrayEquals(picture.copyOfRange(0, 8), written.copyOfRange(0, 8))
        assertArrayEquals(picture.copyOfRange(8, picture.size), written.copyOfRange(written.size - 8, written.size))
    }

    @Test fun picturesWithoutAViewAndOtherFilesGiveNone() {
        assertNull(modelViewOf(picture))
        assertNull(modelViewOf(bytes(1, 2, 3, 4, 5)))
        assertNull(modelViewOf(ByteArray(0)))
        assertNull(modelViewOf(bytes(0xFF, 0xD8, 0xFF, 0xFE, 0x7F, 0xFF, 0x00)))
        assertArrayEquals(bytes(1, 2, 3), withModelView(bytes(1, 2, 3), "x"))
    }
}
