package com.saveforlater.app.data

import android.content.Context
import android.os.Build
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** A published version of the app: its number and the file to install. */
data class AppRelease(val version: String, val apkUrl: String, val size: Long)

private const val DOWNLOAD_PREFIX = "https://github.com/Stenosi/mind-me/releases/download/"

/**
 * Reads GitHub's description of a release. Null when it cannot be installed: no `MindMe-<tag>.apk` among its files
 * (the `-debug` one is never offered), or a file that is not served by this project's releases.
 */
internal fun parseRelease(json: String): AppRelease? = runCatching {
    val release = JSONObject(json)
    val tag = release.getString("tag_name")
    val assets = release.getJSONArray("assets")
    (0 until assets.length()).map { assets.getJSONObject(it) }
        .firstOrNull { it.getString("name") == "MindMe-$tag.apk" }
        ?.let { AppRelease(tag.removePrefix("v"), it.getString("browser_download_url"), it.getLong("size")) }
        ?.takeIf { it.apkUrl.startsWith(DOWNLOAD_PREFIX) && it.size > 0 }
}.getOrNull()

/** Whether version [candidate] comes after [current]. Numbers are compared one by one: 0.10.0 is after 0.9.1. */
internal fun isNewerVersion(candidate: String, current: String): Boolean {
    fun parts(version: String): List<Int>? =
        version.removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: return null }
    val a = parts(candidate) ?: return false
    val b = parts(current) ?: return false
    for (i in 0 until maxOf(a.size, b.size)) {
        val difference = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (difference != 0) return difference > 0
    }
    return false
}

/** What asking GitHub for the latest version led to. */
enum class UpdateCheck { AVAILABLE, UP_TO_DATE, UNREACHABLE }

private const val DAY_MS = 24 * 60 * 60 * 1000L

/** Whether the app, being opened [now], should ask again: a day has passed, or the phone's clock went back. */
internal fun isDailyCheckDue(lastAnswer: Long, now: Long): Boolean = now < lastAnswer || now - lastAnswer >= DAY_MS

/** Where the update offered to the user stands. */
sealed interface UpdateState {
    data object None : UpdateState
    data class Available(val release: AppRelease) : UpdateState
    data class Downloading(val release: AppRelease, val progress: Float) : UpdateState
    data class Ready(val release: AppRelease, val file: File) : UpdateState
    data class Failed(val release: AppRelease) : UpdateState
}

/**
 * New versions of the app come from the releases of its public repository. GitHub is asked when the app is opened, at
 * most once a day, and whenever the user pulls down to refresh or asks from Settings; nothing about the user or the
 * library is sent. Android itself asks before installing, and refuses a file signed with a different key than the
 * installed app.
 */
class Updates(
    private val context: Context,
    private val scope: CoroutineScope,
    private val installedVersion: String,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.None)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private var download: Job? = null
    private val store = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val folder get() = File(context.cacheDir, "updates")

    /** The check made by opening the app. Without an answer from GitHub, the next opening asks again. */
    suspend fun checkOnOpen() {
        if (isDailyCheckDue(store.getLong(KEY_LAST_ANSWER, 0L), System.currentTimeMillis())) check()
    }

    /** Looks for a newer version and offers it. Says nothing by itself when there is none. */
    suspend fun check(): UpdateCheck {
        if (isBusy()) return UpdateCheck.AVAILABLE
        val answer = withContext(Dispatchers.IO) {
            runCatching {
                val connection = open(LATEST_URL)
                try {
                    check(connection.responseCode == 200)
                    connection.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        } ?: return UpdateCheck.UNREACHABLE
        store.edit().putLong(KEY_LAST_ANSWER, System.currentTimeMillis()).apply()
        val release = parseRelease(answer)?.takeIf { isNewerVersion(it.version, installedVersion) }
            ?: return UpdateCheck.UP_TO_DATE
        // The download may have started while GitHub was answering.
        if (!isBusy()) _state.value = UpdateState.Available(release)
        return UpdateCheck.AVAILABLE
    }

    /** An update already on its way, or waiting to be installed, is not offered again. */
    private fun isBusy() = _state.value.let { it is UpdateState.Downloading || it is UpdateState.Ready }

    fun download(release: AppRelease) {
        download?.cancel()
        _state.value = UpdateState.Downloading(release, 0f)
        download = scope.launch(Dispatchers.IO) {
            try {
                val file = fetch(release)
                ensureActive()
                _state.value = UpdateState.Ready(release, file)
            } catch (e: Exception) {
                ensureActive()
                _state.value = UpdateState.Failed(release)
            }
        }
    }

    /** Closes whatever is being offered and stops a download. */
    fun dismiss() {
        download?.cancel()
        download = null
        _state.value = UpdateState.None
    }

    private suspend fun fetch(release: AppRelease): File {
        folder.deleteRecursively()
        check(folder.mkdirs())
        val file = File(folder, "MindMe.apk")
        val connection = open(release.apkUrl)
        try {
            check(connection.responseCode == 200)
            connection.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var done = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        // The read may have waited: a download cancelled meanwhile must not show itself again.
                        coroutineContext.ensureActive()
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        check(done <= release.size)
                        _state.value = UpdateState.Downloading(release, done.toFloat() / release.size)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
        check(file.length() == release.size)
        check(isThisApp(file))
        return file
    }

    /** The downloaded file really is Mind Me, and not older than what is installed. */
    @Suppress("DEPRECATION")
    private fun isThisApp(file: File): Boolean {
        val manager = context.packageManager
        val found = manager.getPackageArchiveInfo(file.path, 0) ?: return false
        val installed = manager.getPackageInfo(context.packageName, 0)
        fun code(info: android.content.pm.PackageInfo) = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        return found.packageName == context.packageName && code(found) >= code(installed)
    }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
        setRequestProperty("User-Agent", "MindMe-Android/$installedVersion")
    }

    private companion object {
        const val LATEST_URL = "https://api.github.com/repos/Stenosi/mind-me/releases/latest"
        const val TIMEOUT_MS = 10_000
        const val KEY_LAST_ANSWER = "last_answer"
    }
}
