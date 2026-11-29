package com.saveforlater.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saveforlater.app.BuildConfig
import com.saveforlater.app.R
import com.saveforlater.app.data.AppRelease
import com.saveforlater.app.data.UpdateState
import com.saveforlater.app.data.Updates
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.util.s
import java.io.File

private fun canInstall(context: Context) = Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

/** Hands the file to Android's installer, which shows its own confirmation. */
private fun install(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/** The dialogs of an app update: offer, permission (first time only), download, and a failure. */
@Composable
fun UpdatePrompt(updates: Updates) {
    val context = LocalContext.current
    val state by updates.state.collectAsStateWithLifecycle()
    // Set while the user is being asked to let Mind Me install apps; the download starts once that is allowed.
    var needsPermission by remember { mutableStateOf<AppRelease?>(null) }

    fun start(release: AppRelease) {
        if (canInstall(context)) updates.download(release) else needsPermission = release
    }

    val waiting = needsPermission
    if (waiting != null) {
        // Back from the phone's settings with the permission given: carry on by itself.
        LifecycleResumeEffect(waiting) {
            if (canInstall(context)) {
                needsPermission = null
                updates.download(waiting)
            }
            onPauseOrDispose { }
        }
        NeoDialog(
            title = s(R.string.update_permission_title),
            message = s(R.string.update_permission_message),
            icon = Icons.Outlined.SystemUpdate,
            iconTint = NeoPalette.Orange,
            confirmLabel = s(R.string.update_open_settings),
            dismissLabel = s(R.string.cancel),
            onDismiss = {
                needsPermission = null
                updates.dismiss()
            },
            onConfirm = {
                if (Build.VERSION.SDK_INT >= 26) {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")),
                        )
                    }
                }
                false
            },
        )
        return
    }

    when (val now = state) {
        UpdateState.None -> Unit

        is UpdateState.Available -> NeoDialog(
            title = s(R.string.update_available_title),
            message = s(R.string.update_available_message, now.release.version, BuildConfig.VERSION_NAME),
            icon = Icons.Outlined.SystemUpdate,
            confirmLabel = s(R.string.update_now),
            dismissLabel = s(R.string.update_later),
            onDismiss = updates::dismiss,
            onConfirm = {
                start(now.release)
                false
            },
        )

        is UpdateState.Downloading -> NeoDialog(
            title = s(R.string.update_downloading),
            icon = Icons.Outlined.SystemUpdate,
            confirmLabel = s(R.string.cancel),
            onDismiss = updates::dismiss,
        ) {
            ProgressBar(now.progress)
        }

        is UpdateState.Ready -> {
            // The installer opens by itself; this stays behind it in case the user closes it and wants it again.
            LaunchedEffect(now.file) { install(context, now.file) }
            NeoDialog(
                title = s(R.string.update_ready_title),
                message = s(R.string.update_ready_message),
                icon = Icons.Outlined.SystemUpdate,
                confirmLabel = s(R.string.update_install),
                dismissLabel = s(R.string.update_later),
                onDismiss = updates::dismiss,
                onConfirm = {
                    // The phone may have emptied the cache to free space: then the file is downloaded again.
                    if (now.file.exists()) install(context, now.file) else start(now.release)
                    false
                },
            )
        }

        is UpdateState.Failed -> NeoDialog(
            title = s(R.string.update_failed_title),
            message = s(R.string.update_failed_message),
            icon = Icons.Outlined.ErrorOutline,
            confirmLabel = s(R.string.update_retry),
            dismissLabel = s(R.string.cancel),
            onDismiss = updates::dismiss,
            onConfirm = {
                start(now.release)
                false
            },
        )
    }
}

@Composable
private fun ProgressBar(progress: Float) {
    val c = Neo.colors
    val shape = RoundedCornerShape(10.dp)
    Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(20.dp).clip(shape).background(c.surface).border(3.dp, c.border, shape)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(c.accent))
    }
}
