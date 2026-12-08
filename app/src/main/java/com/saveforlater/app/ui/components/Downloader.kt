package com.saveforlater.app.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.saveforlater.app.R
import com.saveforlater.app.SaveForLaterApp
import com.saveforlater.app.data.DeviceExport
import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.data.SavedWhere
import com.saveforlater.app.util.plural
import com.saveforlater.app.util.s
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Above this, say that the copy has started: it takes a moment. */
private const val SLOW_COPY_BYTES = 25L * 1024 * 1024

/**
 * "Download": copies the files of the given saves to the gallery or the downloads and says where they went. Links and
 * notes have no file and are skipped.
 */
@Composable
fun rememberDownloader(): (List<ItemEntity>) -> Unit {
    val context = LocalContext.current
    var waiting by remember { mutableStateOf<List<ItemEntity>>(emptyList()) }
    // Only Android 8 and 9 ask for a permission to write there.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) download(context, waiting) else toast(context, s(R.string.download_needs_permission))
        waiting = emptyList()
    }
    return { items ->
        val permission = Manifest.permission.WRITE_EXTERNAL_STORAGE
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED
        ) {
            waiting = items
            ask.launch(permission)
        } else {
            download(context, items)
        }
    }
}

private fun toast(context: Context, text: String) {
    Toast.makeText(context.applicationContext, text, Toast.LENGTH_LONG).show()
}

private fun download(context: Context, items: List<ItemEntity>) {
    val app = context.applicationContext as SaveForLaterApp
    val files = items.filter { it.filePath != null }
    if (files.isEmpty()) return
    if (files.sumOf { it.size ?: 0L } > SLOW_COPY_BYTES) toast(app, s(R.string.download_started))
    // The app's own scope: leaving the screen must not stop a copy halfway.
    app.container.appScope.launch {
        val export = DeviceExport(app)
        val results = files.map { export.save(it) }
        val saved = results.filterNotNull()
        val failed = results.size - saved.size
        val lines = buildList {
            if (saved.isNotEmpty()) {
                val where = when {
                    saved.all { it == SavedWhere.GALLERY } -> R.plurals.saved_to_gallery
                    saved.all { it == SavedWhere.DOWNLOADS } -> R.plurals.saved_to_downloads
                    else -> R.plurals.saved_to_both
                }
                add(plural(where, saved.size))
            }
            if (failed > 0) add(plural(R.plurals.download_failed, failed))
            if (files.size < items.size) add(s(R.string.download_skipped))
        }
        // One short paragraph: Android cuts a toast after two lines.
        withContext(Dispatchers.Main) { toast(app, lines.joinToString(" ")) }
    }
}
