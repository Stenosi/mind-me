package com.saveforlater.app.ui.settings

import android.app.PendingIntent
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.saveforlater.app.R
import com.saveforlater.app.data.AppPreferences
import com.saveforlater.app.data.FileLimit
import com.saveforlater.app.data.DriveAccess
import com.saveforlater.app.data.DriveApi
import com.saveforlater.app.data.DriveAuth
import com.saveforlater.app.data.DriveException
import com.saveforlater.app.data.DriveSpace
import com.saveforlater.app.data.SyncEngine
import com.saveforlater.app.data.SyncOutcome
import com.saveforlater.app.data.SyncSummary
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoDialog
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.NeoProgressBar
import com.saveforlater.app.ui.components.NeoStepSlider
import com.saveforlater.app.ui.components.NeoToggle
import com.saveforlater.app.ui.components.rememberTapPress
import com.saveforlater.app.ui.components.FLAT_PRESS_SHIFT
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.util.spaceText
import com.saveforlater.app.util.s
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the last action on the Cloud Sync screen came to. */
sealed interface CloudOutcome {
    data object None : CloudOutcome
    data class TestOk(val bytes: Int) : CloudOutcome
    data class Synced(val summary: SyncSummary) : CloudOutcome
    data class Error(val detail: String) : CloudOutcome
    data object Cancelled : CloudOutcome
}

data class CloudUiState(
    val connected: Boolean = false,
    val account: String? = null,
    val busy: Boolean = false,
    /** Set when Google wants the user's approval: the screen launches it and then calls [CloudSyncViewModel.consentShown]. */
    val consent: PendingIntent? = null,
    val outcome: CloudOutcome = CloudOutcome.None,
    /** When the last synchronisation finished (milliseconds), or 0 when there has been none. */
    val lastSync: Long = 0L,
    /** Bytes of files waiting for the user's word to use mobile data, or 0. */
    val askMobileBytes: Long = 0L,
    /** How full the Google account is, once Drive has said so. */
    val space: DriveSpace? = null,
)

class CloudSyncViewModel(
    private val auth: DriveAuth,
    private val api: DriveApi,
    private val deviceId: String,
    private val engine: SyncEngine,
    private val appScope: kotlinx.coroutines.CoroutineScope,
    private val preferences: AppPreferences,
) : ViewModel() {

    val askMobileData: StateFlow<Boolean> = preferences.askMobileData
    val fileLimitMb: StateFlow<Int> = preferences.fileLimitMb

    fun setAskMobileData(enabled: Boolean) = preferences.setAskMobileData(enabled)

    fun setFileLimitMb(megabytes: Int) = preferences.setFileLimitMb(megabytes)

    private val _state = MutableStateFlow(CloudUiState(connected = auth.connected, lastSync = auth.lastSyncAt))
    val state: StateFlow<CloudUiState> = _state

    init {
        if (auth.connected) viewModelScope.launch { handle(auth.authorize(), quiet = true) }
    }

    fun connect() {
        _state.update { it.copy(busy = true, outcome = CloudOutcome.None) }
        viewModelScope.launch { handle(auth.authorize()) }
    }

    fun consentShown() = _state.update { it.copy(consent = null) }

    fun dismissMobileQuestion() = _state.update { it.copy(askMobileBytes = 0L) }

    fun continueOnMobile() {
        _state.update { it.copy(askMobileBytes = 0L) }
        syncNow(allowMetered = true)
    }

    fun consentResult(data: Intent?) {
        if (data == null) {
            _state.update { it.copy(busy = false, outcome = CloudOutcome.Cancelled) }
            return
        }
        viewModelScope.launch { handle(auth.finish(data)) }
    }

    private suspend fun handle(access: DriveAccess, quiet: Boolean = false) {
        when (access) {
            is DriveAccess.Granted -> {
                val who = runCatching { api.account(access.token) }.getOrNull()
                _state.update { it.copy(connected = true, account = who, busy = false) }
                readSpace(access.token)
                // Just connected: bring the library over at once, without waiting to be asked.
                if (!quiet) syncNow()
            }
            is DriveAccess.NeedsConsent -> _state.update { it.copy(consent = access.intent, busy = true) }
            is DriveAccess.Failed -> _state.update {
                it.copy(busy = false, outcome = if (quiet) it.outcome else CloudOutcome.Error(access.reason))
            }
        }
    }

    /** Not essential: when Drive does not answer, the bar keeps what it showed, or is not there. */
    private suspend fun readSpace(token: String) {
        val space = runCatching { api.space(token) }.getOrNull() ?: return
        _state.update { it.copy(space = space) }
    }

    /** Brings this device and the Drive folder up to date with each other. */
    fun syncNow(allowMetered: Boolean = false) {
        _state.update { it.copy(busy = true, outcome = CloudOutcome.None) }
        // On the app's own scope: it carries on if the screen is closed.
        appScope.launch {
            when (val result = engine.sync(allowMetered)) {
                is SyncOutcome.Done -> {
                    val now = System.currentTimeMillis()
                    auth.lastSyncAt = now
                    _state.update {
                        it.copy(busy = false, outcome = CloudOutcome.Synced(result.summary), lastSync = now, askMobileBytes = result.summary.waitingMobileBytes)
                    }
                    (auth.authorize() as? DriveAccess.Granted)?.let { readSpace(it.token) }
                }
                is SyncOutcome.NeedsConsent -> _state.update { it.copy(consent = result.access.intent) }
                is SyncOutcome.Failed -> _state.update { it.copy(busy = false, outcome = CloudOutcome.Error(result.reason)) }
            }
        }
    }

    /** Writes a small file to the hidden folder, reads it back, compares, and deletes it. */
    fun test() {
        _state.update { it.copy(busy = true, outcome = CloudOutcome.None) }
        viewModelScope.launch {
            val outcome = try {
                val access = auth.authorize()
                if (access !is DriveAccess.Granted) {
                    if (access is DriveAccess.NeedsConsent) _state.update { it.copy(consent = access.intent) }
                    CloudOutcome.Error((access as? DriveAccess.Failed)?.reason ?: "Approval needed")
                } else {
                    val payload = """{"test":"mind-me","device":"$deviceId","time":${System.currentTimeMillis()}}""".toByteArray()
                    val id = api.upload(access.token, "connection-test.json", payload, mime = "application/json")
                    val listed = api.list(access.token).any { it.id == id }
                    val back = api.download(access.token, id)
                    api.delete(access.token, id)
                    if (listed && back.contentEquals(payload)) CloudOutcome.TestOk(payload.size) else CloudOutcome.Error("The file read back is different")
                }
            } catch (e: DriveException) {
                CloudOutcome.Error("${e.code}: ${e.message}")
            } catch (e: Exception) {
                CloudOutcome.Error(e.message ?: e.javaClass.simpleName)
            }
            _state.update { it.copy(busy = false, outcome = outcome) }
        }
    }

    fun disconnect() {
        auth.disconnect()
        _state.value = CloudUiState()
    }
}

/** How full the Google account is: the bar turns orange from 80% and red from 95%. */
@Composable
private fun SpaceBar(space: DriveSpace) {
    val c = Neo.colors
    val full = space.full
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(s(R.string.google_space), style = MaterialTheme.typography.bodyLarge, color = c.ink)
            if (full != null) Text("${(full * 100).toInt()}%", style = MaterialTheme.typography.bodyLarge, color = c.ink)
        }
        if (full != null) {
            NeoProgressBar(full, color = if (full >= 0.95f) c.danger else if (full >= 0.8f) NeoPalette.Orange else c.accent)
        }
        Text(
            space.free?.let { s(R.string.google_space_used_free, spaceText(space.used), spaceText(it)) } ?: s(R.string.google_space_used, spaceText(space.used)),
            style = MaterialTheme.typography.bodyMedium,
            color = c.inkMuted,
        )
    }
}

/** What may go to Drive: whether mobile data is asked about, and the largest file sent. */
@Composable
private fun FileSettings(viewModel: CloudSyncViewModel, space: DriveSpace?) {
    val c = Neo.colors
    val ask by viewModel.askMobileData.collectAsStateWithLifecycle()
    val limit by viewModel.fileLimitMb.collectAsStateWithLifecycle()
    var confirmNoLimit by remember { mutableStateOf(false) }
    val labels = FileLimit.choices.map { if (it == FileLimit.NONE) s(R.string.no_limit) else s(R.string.megabytes, it) }

    NeoCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            // The whole row of the switch can be tapped, and presses down like the rows in Settings.
            val interaction = remember { MutableInteractionSource() }
            val tap = rememberTapPress(interaction)
            val shift = if (tap.pressed) FLAT_PRESS_SHIFT else 0.dp
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (tap.pressed) c.surfaceMuted else Color.Transparent)
                    .clickable(interactionSource = interaction, indication = null, onClick = { tap.tap { viewModel.setAskMobileData(!ask) } })
                    .offset(shift, shift)
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(s(R.string.ask_mobile_data), style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Text(s(if (ask) R.string.ask_mobile_data_on else R.string.ask_mobile_data_off), style = MaterialTheme.typography.bodyMedium, color = c.inkMuted)
                }
                NeoToggle(ask, viewModel::setAskMobileData)
            }
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (space != null) SpaceBar(space)
                Text(s(R.string.largest_file), style = MaterialTheme.typography.titleMedium, color = c.ink)
                NeoStepSlider(
                    labels = labels,
                    // While the question is open, the slider already shows what is being asked about.
                    selected = if (confirmNoLimit) FileLimit.choices.lastIndex else FileLimit.choices.indexOf(limit).coerceAtLeast(0),
                    onPick = { index ->
                        val chosen = FileLimit.choices[index]
                        if (chosen != FileLimit.NONE) viewModel.setFileLimitMb(chosen) else if (limit != FileLimit.NONE) confirmNoLimit = true
                    },
                    description = s(R.string.largest_file),
                )
                Text(s(if (limit == FileLimit.NONE) R.string.largest_file_hint_none else R.string.largest_file_hint), style = MaterialTheme.typography.bodyMedium, color = c.inkMuted)
            }
        }
    }

    if (confirmNoLimit) {
        NeoDialog(
            title = s(R.string.no_limit_title),
            message = s(R.string.no_limit_message),
            confirmLabel = s(R.string.no_limit_confirm),
            dismissLabel = s(R.string.cancel),
            onConfirm = {
                viewModel.setFileLimitMb(FileLimit.NONE)
                true
            },
            onDismiss = { confirmNoLimit = false },
        ) {
            Text(s(R.string.no_limit_reasons), style = MaterialTheme.typography.bodyMedium, color = c.ink)
            space?.free?.let { Text(s(R.string.google_space_free_now, spaceText(it)), style = MaterialTheme.typography.labelLarge, color = c.ink) }
        }
    }
}

@Composable
fun CloudSyncScreen(viewModel: CloudSyncViewModel, onBack: () -> Unit) {
    val c = Neo.colors
    val state by viewModel.state.collectAsStateWithLifecycle()

    val consentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        viewModel.consentResult(result.data)
    }
    LaunchedEffect(state.consent) {
        state.consent?.let {
            consentLauncher.launch(IntentSenderRequest.Builder(it.intentSender).build())
            viewModel.consentShown()
        }
    }

    if (state.askMobileBytes > 0L) {
        NeoDialog(
            title = s(R.string.use_mobile_data),
            message = s(R.string.use_mobile_data_message, android.text.format.Formatter.formatFileSize(androidx.compose.ui.platform.LocalContext.current, state.askMobileBytes)),
            confirmLabel = s(R.string.continue_label),
            dismissLabel = s(R.string.cancel),
            onConfirm = {
                viewModel.continueOnMobile()
                true
            },
            onDismiss = viewModel::dismissMobileQuestion,
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, s(R.string.back), onClick = onBack)
            Text(
                s(R.string.cloud_sync),
                style = MaterialTheme.typography.titleLarge,
                color = c.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Column(Modifier.size(48.dp)) {}
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NeoCard(Modifier.fillMaxWidth(), fill = if (state.connected) c.accent else c.surface) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(
                            if (state.connected) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                            null,
                            tint = if (state.connected) c.onAccent else c.ink,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            if (state.connected) s(R.string.google_drive_connected) else s(R.string.google_drive_not_connected),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (state.connected) c.onAccent else c.ink,
                        )
                    }
                    Text(
                        if (state.connected) {
                            state.account?.let { s(R.string.connected_as, it) } ?: s(R.string.checking_the_account)
                        } else {
                            s(R.string.cloud_sync_explained)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.connected) c.onAccent else c.inkMuted,
                    )
                }
            }

            if (!state.connected) {
                NeoButton(onClick = viewModel::connect, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                    Text(s(R.string.connect_google_drive), style = MaterialTheme.typography.labelLarge)
                }
                // Can be chosen before the first synchronisation.
                FileSettings(viewModel, null)
            } else {
                com.saveforlater.app.ui.components.TransferTotalsBox()
                NeoButton(onClick = viewModel::syncNow, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                    Text(s(R.string.sync_now), style = MaterialTheme.typography.labelLarge)
                }
                FileSettings(viewModel, state.space)
                NeoButton(
                    onClick = viewModel::test,
                    enabled = !state.busy,
                    fill = c.surface,
                    contentColor = c.ink,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(s(R.string.test_the_connection), style = MaterialTheme.typography.labelLarge)
                }
                NeoButton(
                    onClick = viewModel::disconnect,
                    enabled = !state.busy,
                    fill = c.danger,
                    contentColor = Color.White,
                    disabledFill = c.danger.copy(alpha = 0.4f).compositeOver(c.surface),
                    disabledContentColor = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(s(R.string.disconnect), style = MaterialTheme.typography.labelLarge) }
                Text(s(R.string.disconnect_hint), style = MaterialTheme.typography.bodyMedium, color = c.inkMuted)
            }

            if (state.busy) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(color = c.ink, modifier = Modifier.size(32.dp))
                }
            }

            when (val o = state.outcome) {
                CloudOutcome.None -> if (state.connected) {
                    Text(
                        if (state.lastSync > 0L) s(R.string.last_synced, java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(state.lastSync)))
                        else s(R.string.not_synced_yet),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.inkMuted,
                    )
                }
                is CloudOutcome.Synced -> Text(
                    s(R.string.sync_done, o.summary.pulled, o.summary.pushed, o.summary.removed) +
                        (if (o.summary.filesUp + o.summary.filesDown + o.summary.filesSkipped > 0) "\n" + s(R.string.sync_files_done, o.summary.filesUp, o.summary.filesDown, o.summary.filesSkipped) else "") +
                        (if (o.summary.filesFailed > 0) "\n" + s(R.string.sync_files_failed, o.summary.filesFailed) else "") +
                        (if (o.summary.driveFull) "\n" + s(R.string.sync_drive_full) else ""),
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.ink,
                )
                is CloudOutcome.TestOk -> Text(s(R.string.drive_test_ok, o.bytes), style = MaterialTheme.typography.bodyLarge, color = c.ink)
                is CloudOutcome.Error -> Text(s(R.string.drive_problem, o.detail), style = MaterialTheme.typography.bodyLarge, color = c.danger)
                CloudOutcome.Cancelled -> Text(s(R.string.drive_cancelled), style = MaterialTheme.typography.bodyLarge, color = c.inkMuted)
            }
        }
    }
}
