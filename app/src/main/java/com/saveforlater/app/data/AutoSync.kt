package com.saveforlater.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Keeps the library in step with Google Drive without the user pressing anything: when the app comes to the front,
 * a few seconds after a change, every few minutes while the app stays open, and on demand (pull down to refresh).
 *
 * It never asks anything and never uses mobile data for big files: those wait for the Cloud Sync screen's question.
 * Errors are kept quiet here; the Cloud Sync screen shows them when the user presses "Sync now".
 */
class AutoSync(
    private val scope: CoroutineScope,
    private val auth: DriveAuth,
    private val engine: SyncEngine,
) {
    private val _syncing = MutableStateFlow(false)

    /** True while a synchronisation started from here is running. */
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private var foreground = false
    private var pending: Job? = null
    private var ticker: Job? = null
    private var lastRunAt = 0L

    /** A change was made on this device: send it soon (several changes in a row become one sync). */
    fun changed() {
        if (!auth.connected) return
        pending?.cancel()
        pending = scope.launch {
            delay(CHANGE_DELAY_MS)
            // On its own: the next change cancels the waiting, never a run (a big file may be on its way).
            start()
        }
    }

    /** The app came to the front. */
    fun enteredForeground() {
        foreground = true
        if (!auth.connected) return
        if (System.currentTimeMillis() - lastRunAt > OPEN_MIN_GAP_MS) scope.launch { run() }
        ticker?.cancel()
        ticker = scope.launch {
            while (true) {
                delay(PERIOD_MS)
                start().join()
            }
        }
    }

    /** The app left the screen: nothing runs on a timer any more. */
    fun leftForeground() {
        foreground = false
        ticker?.cancel()
        ticker = null
    }

    /** Pull-to-refresh: runs now and returns when it is over. */
    suspend fun refresh() {
        if (auth.connected) start().join()
    }

    private fun start(): Job = scope.launch { run() }

    private suspend fun run() {
        _syncing.value = true
        try {
            val result = engine.sync(allowMetered = false)
            if (result is SyncOutcome.Done) {
                lastRunAt = System.currentTimeMillis()
                auth.lastSyncAt = lastRunAt
            }
        } finally {
            _syncing.value = false
        }
    }

    private companion object {
        /** After a change, wait this long for more changes before syncing. */
        const val CHANGE_DELAY_MS = 4_000L

        /** While the app is open, sync this often. */
        const val PERIOD_MS = 5L * 60 * 1000

        /** Opening the app again within this time does not start another sync. */
        const val OPEN_MIN_GAP_MS = 30_000L
    }
}
