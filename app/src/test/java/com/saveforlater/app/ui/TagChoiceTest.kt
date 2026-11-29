package com.saveforlater.app.ui

import com.saveforlater.app.ui.collection.TagMark
import com.saveforlater.app.ui.collection.nextTagChoice
import com.saveforlater.app.ui.collection.tagMark
import org.junit.Assert.assertEquals
import org.junit.Test

/** The taps on a tag while several saves are selected. */
class TagChoiceTest {
    private fun taps(having: Int, times: Int): List<Pair<Boolean?, TagMark>> {
        var choice: Boolean? = null
        return List(times) {
            choice = nextTagChoice(having, 3, choice)
            choice to tagMark(having, 3, choice)
        }
    }

    @Test fun anUntouchedTagShowsHowThingsAre() {
        assertEquals(TagMark.ALL, tagMark(3, 3, null))
        assertEquals(TagMark.SOME, tagMark(2, 3, null))
        assertEquals(TagMark.NONE, tagMark(0, 3, null))
    }

    @Test fun aTagOnSomeGoesToAllThenNoneThenBack() {
        assertEquals(listOf(true to TagMark.ALL, false to TagMark.NONE, null to TagMark.SOME), taps(having = 2, times = 3))
    }

    @Test fun aTagOnAllIsTakenAwayAndComesBack() {
        assertEquals(listOf(false to TagMark.NONE, null to TagMark.ALL), taps(having = 3, times = 2))
    }

    @Test fun aTagOnNoneIsGivenAndTakenBack() {
        assertEquals(listOf(true to TagMark.ALL, null to TagMark.NONE), taps(having = 0, times = 2))
    }
}
