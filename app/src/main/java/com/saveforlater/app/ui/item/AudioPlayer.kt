package com.saveforlater.app.ui.item

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.saveforlater.app.R
import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.data.ItemKind
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.util.s

private val AUDIO_EXTENSIONS = setOf("opus", "ogg", "oga", "mp3", "m4a", "aac", "wav", "flac", "amr", "3ga", "mid")

/** A saved sound file that is on this phone, so it can be played in the app. */
val ItemEntity.isPlayableAudio: Boolean
    get() = filePath != null && (
        kind == ItemKind.AUDIO || mime?.startsWith("audio/") == true ||
            filePath.substringAfterLast('.', "").lowercase() in AUDIO_EXTENSIONS
        )

/**
 * The player of a sound file: play or pause, the sound drawn like a voice message (loud parts tall, silence flat;
 * the part already heard dark), which is also the bar to tap or drag, then the times and the speed. It sits on the
 * coloured header, so everything on it is dark or white.
 */
@Composable
fun AudioPlayer(uri: Uri, modifier: Modifier = Modifier) {
    val playback = rememberPlayback(uri)
    val context = LocalContext.current
    // Null while the file is being read; until then, and if it cannot be read, every bar is low.
    val heights by produceState<FloatArray?>(null, uri) { value = loadWaveform(context, uri) }

    if (playback.failed) {
        Text(s(R.string.audio_cannot_play), style = MaterialTheme.typography.bodyLarge, color = PlayerInk, modifier = modifier)
        return
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        NeoButton(onClick = playback::toggle, fill = Color.White, contentColor = PlayerInk) {
            Icon(
                if (playback.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                s(if (playback.playing) R.string.pause else R.string.play),
                modifier = Modifier.size(44.dp),
            )
        }
        Scrubber(playback, height = 56) {
            Canvas(Modifier.fillMaxSize()) {
                val step = size.width / WAVE_BARS
                val width = step * 0.62f
                val radius = CornerRadius(width / 2)
                fun bars(color: Color) {
                    repeat(WAVE_BARS) { i ->
                        // Mirrored around the middle; even silence leaves a dot.
                        val h = width + (heights?.getOrNull(i) ?: 0f) * (size.height - width)
                        drawRoundRect(color, Offset(i * step + (step - width) / 2, (size.height - h) / 2), Size(width, h), radius)
                    }
                }
                bars(Color.White)
                clipRect(right = size.width * playback.fraction) { bars(PlayerInk) }
            }
        }
        TimeRow(playback, color = PlayerInk)
    }
}
