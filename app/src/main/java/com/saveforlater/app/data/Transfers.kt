package com.saveforlater.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** One file on its way to Drive ([up]) or from it. */
data class FileTransfer(val up: Boolean, val total: Long, val done: Long = 0L, val state: State = State.WAITING) {
    enum class State { WAITING, RUNNING, DONE }

    val fraction: Float get() = if (total > 0L) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
    val percent: Int get() = (fraction * 100).toInt()
}

/** All the files of the synchronisation that is running, taken together. */
data class TransferTotals(val up: Int, val down: Int, val finished: Int, val done: Long, val total: Long) {
    val count: Int get() = up + down
    val fraction: Float get() = if (total > 0L) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
}

/** Null when nothing is moving right now. */
fun totalsOf(transfers: Collection<FileTransfer>): TransferTotals? {
    if (transfers.none { it.state == FileTransfer.State.RUNNING }) return null
    return TransferTotals(
        up = transfers.count { it.up },
        down = transfers.count { !it.up },
        finished = transfers.count { it.state == FileTransfer.State.DONE },
        done = transfers.sumOf { it.done },
        total = transfers.sumOf { it.total },
    )
}

/**
 * What the screens know about the files of saves: which are moving or waiting (by save id), and which Drive already
 * holds. The second is remembered between starts, so it is also known without a connection.
 */
class Transfers(saved: Set<String> = emptySet(), private val remember: (Set<String>) -> Unit = {}) {
    private val _current = MutableStateFlow<Map<String, FileTransfer>>(emptyMap())
    val current: StateFlow<Map<String, FileTransfer>> = _current.asStateFlow()

    private val _onDrive = MutableStateFlow(saved)
    val onDrive: StateFlow<Set<String>> = _onDrive.asStateFlow()

    /** What Drive holds, as just listed. */
    fun seen(ids: Set<String>) = keep { ids.toSet() }

    /** The files this synchronisation is going to move, replacing what was left from the one before. */
    fun plan(planned: Map<String, FileTransfer>) {
        _current.value = planned
    }

    /** [done] bytes of the file have gone through. The screens are only told when the percentage changes. */
    fun progress(id: String, done: Long) = change(id) { before ->
        val after = before.copy(done = done.coerceAtMost(before.total), state = FileTransfer.State.RUNNING)
        if (before.state == after.state && before.percent == after.percent) before else after
    }

    fun finished(id: String) {
        change(id) { it.copy(done = it.total, state = FileTransfer.State.DONE) }
        keep { it + id }
    }

    /** It did not go through this time: it waits for the next synchronisation. */
    fun failed(id: String) = change(id) { it.copy(done = 0L, state = FileTransfer.State.WAITING) }

    /** The synchronisation is over, however it ended: nothing is moving any more. */
    fun settle() = _current.update { all ->
        all.filterValues { it.state != FileTransfer.State.DONE }
            .mapValues { it.value.copy(done = 0L, state = FileTransfer.State.WAITING) }
    }

    private fun change(id: String, with: (FileTransfer) -> FileTransfer) = _current.update { all ->
        val before = all[id] ?: return@update all
        val after = with(before)
        if (after === before) all else all + (id to after)
    }

    private fun keep(with: (Set<String>) -> Set<String>) {
        val before = _onDrive.value
        _onDrive.update(with)
        if (_onDrive.value != before) remember(_onDrive.value)
    }
}
