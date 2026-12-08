package com.saveforlater.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saveforlater.app.R
import com.saveforlater.app.SaveForLaterApp
import com.saveforlater.app.data.FileLimit
import com.saveforlater.app.data.FileTransfer
import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.data.totalsOf
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.util.formatSize
import com.saveforlater.app.util.s
import java.io.File
import kotlinx.coroutines.flow.map

private val Ink = Color(0xFF111111)

@Composable
private fun container() = (LocalContext.current.applicationContext as SaveForLaterApp).container

/** The file of this save on its way (or waiting to go), while Drive is connected. */
@Composable
fun transferOf(itemId: String): FileTransfer? {
    val transfers = container().transfers
    val flow = remember(itemId) { transfers.current.map { it[itemId] } }
    val transfer by flow.collectAsStateWithLifecycle(transfers.current.value[itemId])
    return transfer?.takeIf { driveConnected() && it.state != FileTransfer.State.DONE }
}

@Composable
private fun ProgressLine(fraction: Float, fill: Color, height: Int) {
    val shape = RoundedCornerShape(50)
    Box(Modifier.fillMaxWidth().height(height.dp).clip(shape).background(Color.White).border(1.5.dp, Ink, shape)) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(fill))
    }
}

/** Over a card's picture, only while there is something to say. */
@Composable
fun TransferBadge(transfer: FileTransfer, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(8.dp)
    val running = transfer.state == FileTransfer.State.RUNNING
    Column(
        modifier.clip(shape).background(Color.White).border(2.dp, Ink, shape).padding(horizontal = 8.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val icon = if (!running) Icons.Outlined.Schedule else if (transfer.up) Icons.Outlined.Upload else Icons.Outlined.Download
            Icon(icon, null, tint = Ink, modifier = Modifier.size(14.dp))
            Text(if (running) "${transfer.percent}%" else s(R.string.transfer_waiting), style = MaterialTheme.typography.labelSmall, color = Ink)
        }
        if (running) ProgressLine(transfer.fraction, Ink, height = 6)
    }
}

/** A line of text with its icon, and a bar under it while something moves. */
@Composable
private fun StatusBox(icon: ImageVector, text: String, fraction: Float? = null, safe: Boolean = false) {
    val c = Neo.colors
    val shape = RoundedCornerShape(14.dp)
    val content = if (safe) Ink else c.ink
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (safe) NeoPalette.Green else c.surface)
            .border(2.dp, if (safe) Ink else c.border, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = content, modifier = Modifier.size(22.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = content)
        }
        if (fraction != null) ProgressLine(fraction, NeoPalette.Yellow, height = 12)
    }
}

/** On a save's page: where its file is as far as Drive goes. Nothing without Drive or without a file. */
@Composable
fun ItemDriveStatus(item: ItemEntity) {
    if (!driveConnected()) return
    val transfer = transferOf(item.id)
    val onDrive by container().transfers.onDrive.collectAsStateWithLifecycle()
    val limit by container().preferences.fileLimitMb.collectAsStateWithLifecycle()
    when {
        transfer?.state == FileTransfer.State.RUNNING -> StatusBox(
            if (transfer.up) Icons.Outlined.Upload else Icons.Outlined.Download,
            s(
                if (transfer.up) R.string.transfer_uploading else R.string.transfer_downloading,
                formatSize(transfer.done).orEmpty(), formatSize(transfer.total).orEmpty(),
            ),
            fraction = transfer.fraction,
        )
        transfer != null -> StatusBox(
            Icons.Outlined.Schedule,
            s(if (transfer.up) R.string.transfer_waiting_up else R.string.transfer_waiting_down),
        )
        item.filePath == null -> Unit
        item.id in onDrive -> StatusBox(Icons.Outlined.CloudDone, s(R.string.transfer_on_drive), safe = true)
        !FileLimit.allows(File(item.filePath).length(), limit) -> StatusBox(Icons.Outlined.CloudOff, s(R.string.transfer_over_limit))
        else -> StatusBox(Icons.Outlined.CloudQueue, s(R.string.transfer_not_yet))
    }
}

/** In Cloud Sync: the whole of what is moving. Nothing when nothing is. */
@Composable
fun TransferTotalsBox() {
    val current by container().transfers.current.collectAsStateWithLifecycle()
    val totals = totalsOf(current.values) ?: return
    val text = when {
        totals.down == 0 -> R.string.transfer_total_up
        totals.up == 0 -> R.string.transfer_total_down
        else -> R.string.transfer_total_both
    }
    StatusBox(
        if (totals.down == 0) Icons.Outlined.Upload else Icons.Outlined.Download,
        s(text, totals.finished, totals.count, formatSize(totals.done).orEmpty(), formatSize(totals.total).orEmpty()),
        fraction = totals.fraction,
    )
}
