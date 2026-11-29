package com.saveforlater.app.ui.item

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import com.saveforlater.app.util.formatPlayTime

/** What the audio and video players of the item page share: the player itself, the bar's gestures and the time row. */

private val SPEEDS = listOf(1f, 1.5f, 2f)
internal val PlayerInk = Color(0xFF111111)

/** One saved sound or video being played: what the screen needs to know about it, kept up to date. */
@Stable
internal class Playback(val player: ExoPlayer) {
    var playing by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    var hasSound by mutableStateOf(false)
    var muted by mutableStateOf(false)
        private set
    var speed by mutableFloatStateOf(1f)
        private set

    /** While a finger is on the bar it shows where the finger is; the player jumps there when it is lifted. */
    var dragged by mutableStateOf<Float?>(null)

    /** Where the bar stands, from 0 to 1. */
    val fraction: Float get() = dragged ?: if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f

    /** The time to write: under the finger while dragging. */
    val shownPosition: Long get() = dragged?.let { (it * duration).toLong() } ?: position

    fun toggle() {
        when {
            player.isPlaying -> player.pause()
            player.playbackState == Player.STATE_ENDED -> {
                player.seekTo(0)
                player.play()
            }
            else -> player.play()
        }
    }

    fun seek(fraction: Float) {
        if (duration <= 0) return
        position = (fraction * duration).toLong()
        player.seekTo(position)
    }

    fun nextSpeed() {
        speed = SPEEDS[(SPEEDS.indexOf(speed) + 1) % SPEEDS.size]
        player.setPlaybackSpeed(speed)
    }

    fun toggleMute() {
        muted = !muted
        player.volume = if (muted) 0f else 1f
    }
}

/**
 * The player of [uri]: created when the page opens and released when it closes, paused whenever the app leaves the
 * screen. While playing, the position follows it on every screen frame, so the bar glides.
 */
@Composable
internal fun rememberPlayback(uri: Uri): Playback {
    val context = LocalContext.current
    val playback = remember(uri) {
        Playback(
            ExoPlayer.Builder(context).build().apply {
                setAudioAttributes(AudioAttributes.DEFAULT, true)
                setMediaItem(MediaItem.fromUri(uri))
                prepare()
            },
        )
    }
    DisposableEffect(playback) {
        val player = playback.player
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playback.playing = isPlaying
                playback.position = player.currentPosition
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (player.duration != C.TIME_UNSET) playback.duration = player.duration.coerceAtLeast(0)
                playback.position = player.currentPosition
            }

            override fun onTracksChanged(tracks: Tracks) {
                playback.hasSound = tracks.groups.any { it.type == C.TRACK_TYPE_AUDIO }
            }

            override fun onPlayerError(error: PlaybackException) {
                playback.failed = true
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { playback.player.pause() }
    LaunchedEffect(playback, playback.playing) {
        while (playback.playing) {
            withFrameNanos { }
            playback.position = playback.player.currentPosition
        }
    }
    return playback
}

/** A tall touch area that moves [playback] where it is tapped or dragged; [bar] draws what is seen. */
@Composable
internal fun Scrubber(playback: Playback, height: Int, modifier: Modifier = Modifier, bar: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height.dp)
            .pointerInput(playback) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    fun at(x: Float) = (x / size.width).coerceIn(0f, 1f)
                    playback.dragged = at(down.position.x)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        playback.dragged = at(change.position.x)
                    }
                    playback.dragged?.let(playback::seek)
                    playback.dragged = null
                }
            },
        contentAlignment = Alignment.CenterStart,
        content = bar,
    )
}

/** Time reached on the left, the speed in the middle, the whole length on the right. */
@Composable
internal fun TimeRow(playback: Playback, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth()) {
        val style = MaterialTheme.typography.labelLarge
        Text(formatPlayTime(playback.shownPosition), style = style, color = color, modifier = Modifier.align(Alignment.CenterStart))
        val shape = RoundedCornerShape(8.dp)
        val speed = playback.speed
        Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.Center) {
            Text(
                (if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()) + "×",
                style = style,
                color = PlayerInk,
                modifier = Modifier
                    .clip(shape)
                    .background(Color.White)
                    .border(2.dp, PlayerInk, shape)
                    .clickable(onClick = playback::nextSpeed)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        Text(formatPlayTime(playback.duration), style = style, color = color, modifier = Modifier.align(Alignment.CenterEnd))
    }
}
