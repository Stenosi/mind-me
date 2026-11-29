package com.saveforlater.app.ui.item

import android.net.Uri
import android.view.LayoutInflater
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import com.saveforlater.app.R
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.PlayBadge
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.util.s

/**
 * The video itself, inside the media box: tap to play, tap again to pause. At the bottom the bar, which can be
 * tapped or dragged, with the times and the speed; in the top right corner the sound, when the video has one.
 */
@Composable
internal fun VideoPlayer(uri: Uri) {
    val playback = rememberPlayback(uri)
    val c = Neo.colors
    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = playback::toggle),
    ) {
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.video_player_view, null) as PlayerView).also { it.player = playback.player }
            },
            modifier = Modifier.matchParentSize(),
        )
        if (!playback.playing && playback.dragged == null) PlayBadge(Modifier.align(Alignment.Center), size = 72.dp)
        if (playback.hasSound) {
            // The app's own button, which sinks when pressed.
            NeoIconButton(
                if (playback.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                s(if (playback.muted) R.string.unmute else R.string.mute),
                onClick = playback::toggleMute,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            )
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                // Darkens the bottom of the picture, so the times stay readable on light videos.
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xB3000000))))
                // Touches here are for the bar and the speed: they must not pause the video.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(start = 18.dp, end = 18.dp, top = 28.dp, bottom = 14.dp),
        ) {
            Scrubber(playback, height = 32) {
                val shape = RoundedCornerShape(50)
                Box(Modifier.fillMaxWidth().height(10.dp).clip(shape).background(Color.White)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(playback.fraction).background(c.accent))
                }
            }
            TimeRow(playback, color = Color.White, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
