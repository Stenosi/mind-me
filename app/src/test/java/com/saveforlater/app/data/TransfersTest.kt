package com.saveforlater.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransfersTest {
    private var remembered: Set<String> = emptySet()
    private val transfers = Transfers(setOf("old")) { remembered = it }

    private fun state(id: String) = transfers.current.value[id]?.state

    @Test
    fun `a file goes from waiting to running to on Drive`() {
        transfers.plan(mapOf("a" to FileTransfer(up = true, total = 200)))
        assertEquals(FileTransfer.State.WAITING, state("a"))
        assertNull(totalsOf(transfers.current.value.values))

        transfers.progress("a", 50)
        assertEquals(25, transfers.current.value.getValue("a").percent)

        transfers.finished("a")
        assertEquals(setOf("old", "a"), transfers.onDrive.value)
        assertEquals(setOf("old", "a"), remembered)

        transfers.settle()
        assertNull(transfers.current.value["a"])
    }

    @Test
    fun `what does not finish waits for the next time`() {
        transfers.plan(mapOf("a" to FileTransfer(up = true, total = 100), "b" to FileTransfer(up = false, total = 100)))
        transfers.progress("a", 60)
        transfers.progress("b", 10)
        transfers.failed("a")
        assertEquals(FileTransfer.State.WAITING, state("a"))
        // The run is stopped while b is still moving.
        transfers.settle()
        assertEquals(FileTransfer.State.WAITING, state("b"))
        assertEquals(setOf("old"), transfers.onDrive.value)
    }

    @Test
    fun `the total counts all the files of the run`() {
        transfers.plan(mapOf("a" to FileTransfer(up = true, total = 100), "b" to FileTransfer(up = true, total = 300)))
        transfers.progress("a", 0)
        transfers.finished("a")
        transfers.progress("b", 100)
        val totals = totalsOf(transfers.current.value.values)!!
        assertEquals(2, totals.count)
        assertEquals(1, totals.finished)
        assertEquals(200L, totals.done)
        assertEquals(400L, totals.total)
    }

    @Test
    fun `listing Drive replaces what was remembered`() {
        transfers.seen(setOf("x"))
        assertEquals(setOf("x"), remembered)
    }
}
