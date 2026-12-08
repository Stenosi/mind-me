package com.saveforlater.app.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** The outcome of asking Google for access to the app's hidden Drive folder. */
sealed interface DriveAccess {
    /** Access is granted; [token] works for roughly an hour. */
    data class Granted(val token: String) : DriveAccess

    /** The user has to approve first: launch [intent] and pass what comes back to [DriveAuth.finish]. */
    data class NeedsConsent(val intent: PendingIntent) : DriveAccess

    data class Failed(val reason: String) : DriveAccess
}

/**
 * Sign-in for Google Drive. The only permission asked is `drive.appdata`: a hidden folder that belongs to this app
 * in the user's own Drive; nothing else in Drive can be seen. No Google client library is needed beyond Play services,
 * which hands out the access token.
 */
class DriveAuth(private val context: Context) {

    private val prefs = context.getSharedPreferences("cloud", Context.MODE_PRIVATE)

    /** True once the user has connected an account (and until they disconnect). */
    var connected: Boolean
        get() = prefs.getBoolean(KEY_CONNECTED, false)
        private set(value) {
            prefs.edit().putBoolean(KEY_CONNECTED, value).apply()
            _connectedState.value = value
        }

    private val _connectedState = kotlinx.coroutines.flow.MutableStateFlow(prefs.getBoolean(KEY_CONNECTED, false))

    /** Same as [connected], but screens can watch it. */
    val connectedState: kotlinx.coroutines.flow.StateFlow<Boolean> = _connectedState

    /** When the last synchronisation finished (milliseconds), or 0. */
    var lastSyncAt: Long
        get() = prefs.getLong(KEY_LAST_SYNC, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SYNC, value).apply()

    private var token: String? = null
    private var tokenUntil = 0L

    private val request: AuthorizationRequest
        get() = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE_APPDATA))).build()

    /** Asks for access: silently when the user already agreed, otherwise with [DriveAccess.NeedsConsent]. */
    suspend fun authorize(): DriveAccess {
        // No token is kept here: Play services hands out a valid one each time (and renews it when it has run out).
        return try {
            val result = Identity.getAuthorizationClient(context).authorize(request).await()
            handle(result)
        } catch (e: Exception) {
            DriveAccess.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    /** Called with the data returned by the consent screen. */
    suspend fun finish(data: Intent?): DriveAccess = try {
        handle(Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data))
    } catch (e: Exception) {
        DriveAccess.Failed(e.message ?: e.javaClass.simpleName)
    }

    private fun handle(result: AuthorizationResult): DriveAccess {
        val pending = result.pendingIntent
        if (result.hasResolution() && pending != null) return DriveAccess.NeedsConsent(pending)
        val granted = result.accessToken ?: return DriveAccess.Failed("No access token")
        token = granted
        tokenUntil = System.currentTimeMillis() + TOKEN_LIFETIME_MS
        connected = true
        return DriveAccess.Granted(granted)
    }

    /** Tells Play services this token was refused (it had expired or been revoked), so the next request gets a fresh one. */
    suspend fun invalidate(token: String) {
        token.let { t ->
            withContext(Dispatchers.IO) { runCatching { com.google.android.gms.auth.GoogleAuthUtil.clearToken(context, t) } }
        }
    }

    /** Forgets the account on this device. The user can also remove the permission in their Google account. */
    fun disconnect() {
        token = null
        tokenUntil = 0L
        connected = false
    }

    companion object {
        const val SCOPE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
        private const val KEY_CONNECTED = "connected"
        private const val KEY_LAST_SYNC = "last_sync"
        private const val TOKEN_LIFETIME_MS = 50 * 60 * 1000L
    }
}

/** A file in the app's hidden Drive folder. */
data class DriveFile(
    val id: String,
    val name: String,
    val size: Long,
    val modifiedTime: String,
    val md5: String?,
    /** Small labels stored with the file, readable without downloading it (the sync keeps a record's revision here). */
    val props: Map<String, String> = emptyMap(),
)

/** The space of the whole Google account, in bytes (Drive, Gmail and Photos together). [limit] is null when there is none. */
data class DriveSpace(val used: Long, val limit: Long?) {
    val free: Long? get() = limit?.let { (it - used).coerceAtLeast(0) }

    /** How full it is, from 0 to 1, or null without a limit. */
    val full: Float? get() = limit?.takeIf { it > 0 }?.let { (used.toDouble() / it).coerceIn(0.0, 1.0).toFloat() }

    companion object {
        /** From the answer of Drive's "about" call; null when it does not say how much is used. */
        fun parse(answer: JSONObject): DriveSpace? {
            val quota = answer.optJSONObject("storageQuota") ?: return null
            val used = quota.optString("usage").toLongOrNull() ?: return null
            return DriveSpace(used, quota.optString("limit").toLongOrNull())
        }
    }
}

class DriveException(val code: Int, message: String) : Exception(message)

/** Where the uploads left halfway are remembered, so that a big file goes on from where it was. */
interface UploadSessions {
    operator fun get(key: String): String?
    operator fun set(key: String, address: String?)
}

class SavedUploadSessions(context: Context) : UploadSessions {
    private val store = context.getSharedPreferences("uploads", Context.MODE_PRIVATE)
    override fun get(key: String): String? = store.getString(key, null)
    override fun set(key: String, address: String?) = store.edit().putString(key, address).apply()
}

/** The few Drive calls the sync needs, straight over HTTPS. All of them act only on the app's hidden folder. */
class DriveApi(
    private val sessions: UploadSessions? = null,
    private val uploadBase: String = UPLOAD,
    private val pieceSize: Long = PIECE,
) {

    /** Name and e-mail of the signed-in account, for showing "Connected as ...". */
    suspend fun account(token: String): String? = withContext(Dispatchers.IO) {
        val json = JSONObject(String(call("GET", "$API/about?fields=user(emailAddress,displayName)", token)))
        val user = json.optJSONObject("user")
        user?.optString("emailAddress")?.takeIf { it.isNotBlank() } ?: user?.optString("displayName")
    }

    suspend fun space(token: String): DriveSpace? = withContext(Dispatchers.IO) {
        DriveSpace.parse(JSONObject(String(call("GET", "$API/about?fields=storageQuota", token))))
    }

    suspend fun list(token: String): List<DriveFile> = withContext(Dispatchers.IO) {
        val out = ArrayList<DriveFile>()
        var page: String? = null
        do {
            val url = "$API/files?spaces=appDataFolder&pageSize=1000" +
                "&fields=nextPageToken,files(id,name,size,modifiedTime,md5Checksum,appProperties)" +
                (page?.let { "&pageToken=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: "")
            val json = JSONObject(String(call("GET", url, token)))
            val files: JSONArray = json.optJSONArray("files") ?: JSONArray()
            for (i in 0 until files.length()) {
                val f = files.getJSONObject(i)
                val props = f.optJSONObject("appProperties")?.let { o -> o.keys().asSequence().associateWith { k -> o.optString(k) } } ?: emptyMap()
                out += DriveFile(f.getString("id"), f.getString("name"), f.optString("size", "0").toLongOrNull() ?: 0L, f.optString("modifiedTime"), f.optString("md5Checksum").ifBlank { null }, props)
            }
            page = json.optString("nextPageToken").ifBlank { null }
        } while (page != null)
        out
    }

    suspend fun download(token: String, id: String): ByteArray = withContext(Dispatchers.IO) {
        call("GET", "$API/files/$id?alt=media", token)
    }

    /**
     * Creates the file, or replaces its content when [existingId] is given. [props] are stored with the file.
     * Returns the file's id.
     */
    suspend fun upload(
        token: String,
        name: String,
        content: ByteArray,
        existingId: String? = null,
        mime: String = "application/octet-stream",
        props: Map<String, String> = emptyMap(),
    ): String = withContext(Dispatchers.IO) {
        val meta = JSONObject().put("name", name)
        if (props.isNotEmpty()) meta.put("appProperties", JSONObject(props))
        if (existingId == null) meta.put("parents", JSONArray().put("appDataFolder"))
        val boundary = "mindme" + System.nanoTime()
        val body = ByteArrayOutputStream().apply {
            write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$boundary\r\nContent-Type: $mime\r\n\r\n".toByteArray())
            write(content)
            write("\r\n--$boundary--".toByteArray())
        }.toByteArray()
        val url = if (existingId != null) "$UPLOAD/files/$existingId?uploadType=multipart&fields=id" else "$UPLOAD/files?uploadType=multipart&fields=id"
        val json = JSONObject(String(call(if (existingId != null) "PATCH" else "POST", url, token, body, "multipart/related; boundary=$boundary")))
        json.getString("id")
    }

    /** Like [upload], but the content is streamed from [file], so a big file is never held in memory. */
    suspend fun uploadFile(
        token: String,
        name: String,
        file: java.io.File,
        existingId: String? = null,
        mime: String = "application/octet-stream",
        props: Map<String, String> = emptyMap(),
        /** Told how many bytes of the file have gone, as they go. */
        onProgress: (Long) -> Unit = {},
    ): String = withContext(Dispatchers.IO) {
        val meta = JSONObject().put("name", name)
        if (props.isNotEmpty()) meta.put("appProperties", JSONObject(props))
        if (existingId == null) meta.put("parents", JSONArray().put("appDataFolder"))
        // A big file goes in pieces, so that a lost connection or a closed app does not send it all again.
        if (existingId == null && file.length() > pieceSize) return@withContext uploadInPieces(token, name, file, mime, meta, onProgress)
        val boundary = "mindme" + System.nanoTime()
        val head = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$boundary\r\nContent-Type: $mime\r\n\r\n".toByteArray()
        val tail = "\r\n--$boundary--".toByteArray()
        val url = if (existingId != null) "$UPLOAD/files/$existingId?uploadType=multipart&fields=id" else "$UPLOAD/files?uploadType=multipart&fields=id"
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            if (existingId != null) connection.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            connection.connectTimeout = 15_000
            connection.readTimeout = 120_000
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(head.size + file.length() + tail.size)
            connection.outputStream.use { out ->
                out.write(head)
                file.inputStream().use { copyCounting(it, out, onProgress) }
                out.write(tail)
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                throw DriveException(code, connection.errorStream?.use { String(it.readBytes()) }.orEmpty().take(300).ifBlank { "HTTP $code" })
            }
            JSONObject(String(connection.inputStream.use { it.readBytes() })).getString("id")
        } finally {
            connection.errorStream?.close()
        }
    }

    private class Answer(val code: Int, val range: String?, val location: String?, val body: String)

    /** One request of a resumable upload. The content is [length] bytes of [file] from [from], or none. */
    private fun send(method: String, url: String, token: String, headers: Map<String, String>, content: ByteArray? = null, file: java.io.File? = null, from: Long = 0, length: Long = 0, onSent: (Long) -> Unit = {}): Answer {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            // 308 here means "go on", not "look elsewhere".
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            headers.forEach(connection::setRequestProperty)
            connection.connectTimeout = 15_000
            connection.readTimeout = 120_000
            connection.doOutput = true
            if (file != null) {
                connection.setFixedLengthStreamingMode(length)
                connection.outputStream.use { out ->
                    java.io.RandomAccessFile(file, "r").use { source ->
                        source.seek(from)
                        val buffer = ByteArray(64 * 1024)
                        var left = length
                        while (left > 0) {
                            val read = source.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
                            if (read < 0) throw java.io.IOException("The file became shorter while it was being sent")
                            out.write(buffer, 0, read)
                            left -= read
                            onSent(from + length - left)
                        }
                    }
                }
            } else {
                val bytes = content ?: ByteArray(0)
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
            }
            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)?.use { String(it.readBytes()) }.orEmpty()
            return Answer(code, connection.getHeaderField("Range"), connection.getHeaderField("Location"), body)
        } finally {
            connection.errorStream?.close()
        }
    }

    private fun failure(answer: Answer) = DriveException(answer.code, answer.body.take(600).ifBlank { "HTTP ${answer.code}" })

    /** Drive's resumable upload: first an address for this file is asked, then the pieces are sent to it in order. */
    private fun uploadInPieces(token: String, name: String, file: java.io.File, mime: String, meta: JSONObject, onProgress: (Long) -> Unit): String {
        val total = file.length()
        val key = "$name|$total|${file.lastModified()}"
        var address = sessions?.get(key)
        var offset = 0L
        if (address != null) {
            // How far did it get the last time? An address Drive no longer knows is thrown away.
            val state = send("PUT", address, token, mapOf("Content-Range" to "bytes */$total"))
            when (state.code) {
                200, 201 -> return JSONObject(state.body).getString("id").also { sessions?.set(key, null) }
                308 -> offset = nextByte(state.range)
                else -> address = null
            }
        }
        if (address == null) {
            val start = send(
                "POST", "$uploadBase/files?uploadType=resumable&fields=id", token,
                mapOf("Content-Type" to "application/json; charset=UTF-8", "X-Upload-Content-Type" to mime, "X-Upload-Content-Length" to total.toString()),
                content = meta.toString().toByteArray(),
            )
            if (start.code !in 200..299) throw failure(start)
            address = start.location ?: throw DriveException(start.code, "No upload address")
            sessions?.set(key, address)
        }
        onProgress(offset)
        while (offset < total) {
            val length = minOf(pieceSize, total - offset)
            val answer = send("PUT", address, token, mapOf("Content-Range" to "bytes $offset-${offset + length - 1}/$total"), file = file, from = offset, length = length, onSent = onProgress)
            when (answer.code) {
                200, 201 -> return JSONObject(answer.body).getString("id").also { sessions?.set(key, null) }
                308 -> {
                    val next = nextByte(answer.range)
                    if (next <= offset) throw DriveException(308, "The upload did not move on")
                    offset = next
                }
                else -> throw failure(answer)
            }
        }
        throw DriveException(308, "The upload did not finish")
    }

    /** Streams a Drive file into [target]. */
    suspend fun downloadTo(token: String, id: String, target: java.io.File, onProgress: (Long) -> Unit = {}) = withContext(Dispatchers.IO) {
        val connection = URL("$API/files/$id?alt=media").openConnection() as HttpURLConnection
        try {
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.connectTimeout = 15_000
            connection.readTimeout = 120_000
            val code = connection.responseCode
            if (code !in 200..299) throw DriveException(code, "HTTP $code")
            target.parentFile?.mkdirs()
            val partial = java.io.File(target.path + ".part")
            try {
                connection.inputStream.use { input -> partial.outputStream().use { copyCounting(input, it, onProgress) } }
            } catch (e: Exception) {
                partial.delete()
                throw e
            }
            if (!partial.renameTo(target)) {
                partial.copyTo(target, overwrite = true)
                partial.delete()
            }
        } finally {
            connection.errorStream?.close()
        }
    }

    private fun copyCounting(input: java.io.InputStream, output: java.io.OutputStream, onProgress: (Long) -> Unit) {
        val buffer = ByteArray(64 * 1024)
        var done = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return
            output.write(buffer, 0, read)
            done += read
            onProgress(done)
        }
    }

    suspend fun delete(token: String, id: String) {
        withContext(Dispatchers.IO) { call("DELETE", "$API/files/$id", token) }
    }

    private fun call(method: String, url: String, token: String, body: ByteArray? = null, contentType: String? = null): ByteArray {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") connection.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.connectTimeout = 15_000
            connection.readTimeout = 60_000
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", contentType ?: "application/octet-stream")
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                val message = connection.errorStream?.use { String(it.readBytes()) }.orEmpty().take(300)
                throw DriveException(code, message.ifBlank { "HTTP $code" })
            }
            return connection.inputStream.use { it.readBytes() }
        } finally {
            // The connection is not closed here, so the next request can reuse it (much faster for many small files).
            connection.errorStream?.close()
        }
    }

    internal companion object {
        /** Pieces of a resumable upload; Drive wants multiples of 256 KB. */
        const val PIECE = 8L * 1024 * 1024

        /** From Drive's "Range: bytes=0-N" to the first byte it still needs. */
        fun nextByte(range: String?): Long = range?.substringAfterLast('-')?.toLongOrNull()?.plus(1) ?: 0L

        const val API = "https://www.googleapis.com/drive/v3"
        const val UPLOAD = "https://www.googleapis.com/upload/drive/v3"
    }
}

/** Waits for a Play services task without pulling in another library. */
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}
