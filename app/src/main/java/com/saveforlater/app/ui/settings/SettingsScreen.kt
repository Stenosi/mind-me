package com.saveforlater.app.ui.settings

import com.saveforlater.app.ui.components.driveConnected
import com.saveforlater.app.ui.components.FLAT_PRESS_SHIFT
import com.saveforlater.app.ui.components.rememberTapPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.offset
import com.saveforlater.app.R
import com.saveforlater.app.util.s

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fingerprint
import com.saveforlater.app.data.AppLanguage
import com.saveforlater.app.ui.components.NeoDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saveforlater.app.BuildConfig
import com.saveforlater.app.data.UpdateCheck
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.saveforlater.app.data.ThemeMode
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.NeoShapeSheet
import com.saveforlater.app.ui.components.NeoTextField
import com.saveforlater.app.ui.components.NeoToggle
import com.saveforlater.app.ui.components.SectionLabel
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.theme.Neo

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenHowTo: () -> Unit,
    onCheckUpdates: suspend () -> UpdateCheck,
    onOpenLanguage: () -> Unit,
    onOpenCloud: () -> Unit,
    /** True when the phone has a fingerprint or screen lock that the app lock can use. */
    canUseAppLock: () -> Boolean,
    /** Asks the phone to confirm the user, then turns the app lock on or off. */
    onAppLockChange: (Boolean) -> Unit,
) {
    val c = Neo.colors
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showDeleteAll by remember { mutableStateOf(false) }
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri -> if (uri != null) viewModel.exportBackup(context.contentResolver, uri, BuildConfig.VERSION_NAME) }
    val restoreLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.restoreBackup(context.contentResolver, uri) }
    var showNoLock by remember { mutableStateOf(false) }
    var checkingUpdates by remember { mutableStateOf(false) }
    var updateAnswer by remember { mutableStateOf<UpdateCheck?>(null) }
    val scope = rememberCoroutineScope()

    fun checkUpdates() {
        if (checkingUpdates) return
        checkingUpdates = true
        scope.launch {
            // A new version is offered by UpdatePrompt; only the other two answers are said here.
            updateAnswer = onCheckUpdates().takeIf { it != UpdateCheck.AVAILABLE }
            checkingUpdates = false
        }
    }

    fun toggleAppLock() {
        val enable = !state.appLock
        if (enable && !canUseAppLock()) showNoLock = true else onAppLockChange(enable)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, s(R.string.back), onClick = onBack)
            Text(
                s(R.string.settings),
                style = MaterialTheme.typography.titleLarge,
                color = c.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.size(48.dp))
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LibraryCard(state)

            SectionLabel(s(R.string.preferences), Modifier.padding(top = 16.dp))
            SettingsGroup {
                SettingsRow(
                    Icons.Outlined.Vibration, s(R.string.haptic_feedback), s(R.string.vibrate_for_actions_and_selections),
                    trailing = { NeoToggle(state.haptics, viewModel::setHaptics) },
                    onClick = { viewModel.setHaptics(!state.haptics) },
                )
                Divider()
                ThemeRow(state.themeMode, viewModel::setTheme)
                Divider()
                SettingsRow(
                    Icons.Outlined.Public, s(R.string.language), AppLanguage.byCode(state.language).name,
                    trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.inkMuted) },
                    onClick = onOpenLanguage,
                )
                Divider()
                SettingsRow(
                    Icons.Outlined.Notifications, s(R.string.new_save_reminders), s(R.string.gentle_reminders_to_review_unseen_save),
                    trailing = { NeoToggle(state.reminders, viewModel::setReminders) },
                    onClick = { viewModel.setReminders(!state.reminders) },
                )
            }

            SectionLabel(s(R.string.security), Modifier.padding(top = 16.dp))
            SettingsGroup {
                SettingsRow(
                    Icons.Outlined.Fingerprint, s(R.string.app_lock),
                    s(R.string.ask_for_your_fingerprint_or_screen_loc),
                    trailing = { NeoToggle(state.appLock, { toggleAppLock() }) },
                    onClick = ::toggleAppLock,
                )
            }

            SectionLabel(s(R.string.data_and_storage), Modifier.padding(top = 16.dp))
            SettingsGroup {
                SettingsRow(
                    Icons.Outlined.Cloud, s(R.string.cloud_sync), s(R.string.keep_your_library_in_your_google_drive),
                    trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.inkMuted) },
                    onClick = onOpenCloud,
                )
                Divider()
                SettingsRow(
                    Icons.Outlined.FileUpload, s(R.string.export_backup), s(R.string.save_everything_to_a_file_you_can_keep),
                    trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.inkMuted) },
                    onClick = {
                        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                        exportLauncher.launch("MindMe-backup-$stamp.zip")
                    },
                )
                Divider()
                SettingsRow(
                    Icons.Outlined.FileDownload, s(R.string.restore_backup), s(R.string.add_what_a_backup_file_holds_nothing_is),
                    trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.inkMuted) },
                    onClick = { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                )
            }

            SectionLabel(s(R.string.support), Modifier.padding(top = 16.dp))
            SettingsGroup {
                SettingsRow(
                    Icons.Outlined.MenuBook, s(R.string.how_to), s(R.string.quick_guides_for_getting_more_from_the),
                    trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.inkMuted) },
                    onClick = onOpenHowTo,
                )
                Divider()
                SettingsRow(
                    Icons.Outlined.SystemUpdate, s(R.string.check_for_updates),
                    s(if (checkingUpdates) R.string.checking_for_updates else R.string.see_if_there_is_a_new_version),
                    onClick = ::checkUpdates,
                )
            }

            SectionLabel(s(R.string.account), Modifier.padding(top = 16.dp))
            SettingsGroup {
                SettingsRow(
                    Icons.Outlined.DeleteForever, s(R.string.delete_all_data),
                    s(R.string.permanently_erase_all_saves_collection),
                    danger = true,
                    onClick = { showDeleteAll = true },
                )
            }

            Text(
                s(R.string.version_format, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                style = MaterialTheme.typography.bodyMedium,
                color = c.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
        }
    }

    when (val b = backupState) {
        SettingsViewModel.BackupState.Idle -> Unit
        SettingsViewModel.BackupState.Working -> NeoDialog(
            title = s(R.string.working),
            message = s(R.string.this_can_take_a_moment),
            onDismiss = {},
        )
        is SettingsViewModel.BackupState.Exported -> NeoDialog(
            title = s(R.string.backup_saved),
            icon = Icons.Outlined.CheckCircle,
            iconTint = com.saveforlater.app.ui.theme.NeoPalette.Green,
            message = s(R.string.backup_counts, b.summary.collections, b.summary.saves, b.summary.files),
            onDismiss = viewModel::dismissBackup,
        )
        is SettingsViewModel.BackupState.Restored -> NeoDialog(
            title = s(R.string.backup_restored),
            icon = Icons.Outlined.CheckCircle,
            iconTint = com.saveforlater.app.ui.theme.NeoPalette.Green,
            message = s(R.string.restore_counts, b.summary.collections, b.summary.saves, b.summary.updated),
            onDismiss = viewModel::dismissBackup,
        )
        is SettingsViewModel.BackupState.Failed -> NeoDialog(
            title = s(R.string.something_went_wrong),
            message = if (b.restoring) s(R.string.not_a_backup_file) else s(R.string.backup_not_saved),
            onDismiss = viewModel::dismissBackup,
        )
    }

    when (updateAnswer) {
        UpdateCheck.UP_TO_DATE -> NeoDialog(
            title = s(R.string.up_to_date_title),
            message = s(R.string.up_to_date_message, BuildConfig.VERSION_NAME),
            icon = Icons.Outlined.CheckCircle,
            iconTint = com.saveforlater.app.ui.theme.NeoPalette.Green,
            onDismiss = { updateAnswer = null },
        )
        UpdateCheck.UNREACHABLE -> NeoDialog(
            title = s(R.string.update_check_failed_title),
            message = s(R.string.update_check_failed_message),
            onDismiss = { updateAnswer = null },
        )
        else -> Unit
    }

    if (showNoLock) {
        NeoDialog(
            title = s(R.string.no_screen_lock_set),
            message = s(R.string.to_lock_the_app_first_set_a_fingerprin),
            onDismiss = { showNoLock = false },
        )
    }

    if (showDeleteAll) {
        NeoDialog(
            title = s(R.string.delete_all_data_2),
            message = s(if (driveConnected()) R.string.every_save_collection_drive_stays else R.string.every_save_collection_tag_and_copied_f),
            icon = Icons.Outlined.DeleteOutline,
            iconTint = c.danger,
            confirmLabel = s(R.string.delete_everything),
            confirmFill = c.danger,
            confirmContentColor = Color.White,
            dismissLabel = s(R.string.cancel),
            onConfirm = {
                viewModel.deleteAllData(onDone = {})
                true
            },
            onDismiss = { showDeleteAll = false },
        )
    }
}

@Composable
private fun LibraryCard(state: SettingsUiState) {
    val c = Neo.colors
    NeoCard(Modifier.fillMaxWidth(), fill = if (c.isDark) c.surface else c.accent) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SectionLabel(s(R.string.your_library))
            Text(s(R.string.everything_is_free), style = MaterialTheme.typography.headlineMedium, color = c.ink)
            Text(s(R.string.no_limits_no_ads_no_account_needed), style = MaterialTheme.typography.bodyLarge, color = c.inkMuted)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(s(R.string.collections), state.collections, Modifier.weight(1f))
                StatTile(s(R.string.saves), state.saves, Modifier.weight(1f))
                StatTile(s(R.string.tags), state.tags, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: Int, modifier: Modifier) {
    val c = Neo.colors
    Column(
        modifier
            .neoSurface(fill = c.surface, shape = RoundedCornerShape(14.dp), shadowOffset = androidx.compose.ui.unit.Dp.Hairline, borderWidth = 1.5.dp)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value.toString(), style = MaterialTheme.typography.headlineMedium, color = c.ink)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.inkMuted)
    }
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    NeoCard(Modifier.fillMaxWidth()) { Column(Modifier.fillMaxWidth()) { content() } }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().padding(start = 76.dp).height(1.dp).background(Neo.colors.border.copy(alpha = 0.25f)))
}

@Composable
internal fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    danger: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = Neo.colors
    // Pressed, the row greys and its content sinks a little, alone or inside a group (no Android ripple).
    val interaction = remember { MutableInteractionSource() }
    val tap = rememberTapPress(interaction)
    val shift = if (tap.pressed) FLAT_PRESS_SHIFT else 0.dp
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (tap.pressed) c.surfaceMuted else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = { tap.tap(onClick) })
            .offset(shift, shift)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconBox(icon, tint = if (danger) c.danger else c.ink)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (danger) c.danger else c.ink)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = c.inkMuted)
        }
        trailing?.invoke()
    }
}

@Composable
private fun IconBox(icon: ImageVector, tint: Color) {
    val c = Neo.colors
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(c.surfaceMuted),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint) }
}

@Composable
private fun ThemeRow(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val c = Neo.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBox(Icons.Outlined.DarkMode, c.ink)
            Column {
                Text(s(R.string.theme), style = MaterialTheme.typography.titleMedium, color = c.ink)
                Text(s(R.string.follow_the_system_or_force_a_look), style = MaterialTheme.typography.bodyMedium, color = c.inkMuted)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                val on = mode == selected
                Text(
                    mode.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) c.onAccent else c.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (on) c.accent else Color.Transparent)
                        .border(if (on) c.borderWidth else 1.5.dp, if (on) c.border else c.inkMuted, RoundedCornerShape(12.dp))
                        .clickable { onSelect(mode) }
                        .padding(vertical = 10.dp),
                )
            }
        }
    }
}
