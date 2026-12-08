package com.saveforlater.app.data

import java.io.ByteArrayOutputStream
import java.io.File
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The upload in pieces, against a stand-in for Drive on this computer. */
class UploadTest {

    private val received = ByteArrayOutputStream()
    private var sessionsOpened = 0
    private var breakAt = -1L
    private val server = ServerSocket(0)
    private val base get() = "http://127.0.0.1:${server.localPort}"

    init {
        thread(isDaemon = true) {
            while (!server.isClosed) {
                runCatching { server.accept().use(::answer) }
            }
        }
    }

    /** Just enough of a web server: one request per connection. */
    private fun answer(socket: Socket) {
        val input = socket.getInputStream().buffered()
        fun line(): String {
            val text = StringBuilder()
            while (true) {
                val c = input.read()
                if (c < 0 || c == '\n'.code) return text.toString().trimEnd('\r')
                text.append(c.toChar())
            }
        }
        val request = line()
        val headers = HashMap<String, String>()
        while (true) {
            val header = line()
            if (header.isEmpty()) break
            headers[header.substringBefore(':').lowercase()] = header.substringAfter(':').trim()
        }
        val sent = ByteArray(headers["content-length"]?.toInt() ?: 0)
        var read = 0
        while (read < sent.size) read += input.read(sent, read, sent.size - read).also { check(it >= 0) }

        fun reply(code: Int, extra: String = "", body: String = "") {
            socket.getOutputStream().write("HTTP/1.1 $code X\r\n${extra}Content-Length: ${body.length}\r\nConnection: close\r\n\r\n$body".toByteArray())
        }

        if ("uploadType=resumable" in request) {
            sessionsOpened++
            received.reset()
            return reply(200, "Location: $base/session\r\n")
        }
        val range = headers.getValue("content-range")
        val total = range.substringAfter('/').toLong()
        val from = range.substringAfter("bytes ").substringBefore('-').toLongOrNull()
        if (from != null && from == breakAt) return reply(500)
        if (from != null) received.write(sent)
        if (received.size().toLong() == total) return reply(200, body = """{"id":"done"}""")
        reply(308, if (received.size() > 0) "Range: bytes=0-${received.size() - 1}\r\n" else "")
    }

    private val memory = HashMap<String, String>()
    private val sessions = object : UploadSessions {
        override fun get(key: String) = memory[key]
        override fun set(key: String, address: String?) {
            if (address == null) memory.remove(key) else memory[key] = address
        }
    }

    private val file = File.createTempFile("upload", ".bin").apply { writeBytes(ByteArray(2500) { (it % 251).toByte() }) }

    @After
    fun end() {
        server.close()
        file.delete()
    }

    private fun send() = runBlocking { DriveApi(sessions, base, pieceSize = 1000).uploadFile("token", "f_x", file) }

    @Test
    fun sendsAllThePiecesInOrder() {
        assertEquals("done", send())
        assertArrayEquals(file.readBytes(), received.toByteArray())
        assertTrue(memory.isEmpty())
    }

    @Test
    fun saysHowFarItIs() {
        val told = mutableListOf<Long>()
        runBlocking { DriveApi(sessions, base, pieceSize = 1000).uploadFile("token", "f_x", file, onProgress = { told += it }) }
        assertEquals(told.sorted(), told)
        assertEquals(2500L, told.last())
    }

    @Test
    fun goesOnFromWhereItStopped() {
        breakAt = 1000
        assertTrue(runCatching { send() }.isFailure)
        assertFalse(memory.isEmpty())
        breakAt = -1
        assertEquals("done", send())
        assertEquals("one address asked for the whole file", 1, sessionsOpened)
        assertArrayEquals(file.readBytes(), received.toByteArray())
    }

    @Test
    fun readsHowFarDriveGot() {
        assertEquals(0L, DriveApi.nextByte(null))
        assertEquals(1000L, DriveApi.nextByte("bytes=0-999"))
    }

    @Test
    fun theChosenLimit() {
        val mb = 1024L * 1024
        assertTrue(FileLimit.allows(25 * mb, 25))
        assertFalse(FileLimit.allows(25 * mb + 1, 25))
        assertTrue(FileLimit.allows(5000 * mb, FileLimit.NONE))
    }
}
