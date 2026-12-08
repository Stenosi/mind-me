package com.saveforlater.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saveforlater.app.ui.theme.LocalHapticsEnabled
import com.saveforlater.app.ui.theme.Neo
import kotlin.math.roundToInt

/**
 * A slider with a few named stops: tap or drag. [onPick] gets the stop where the finger left it, so that a choice
 * which needs a confirmation is not asked while dragging past it.
 */
@Composable
fun NeoStepSlider(
    labels: List<String>,
    selected: Int,
    onPick: (Int) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
) {
    val c = Neo.colors
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val last = labels.lastIndex
    var dragged by remember { mutableStateOf<Int?>(null) }
    val shown = dragged ?: selected
    val pick by rememberUpdatedState(onPick)
    val position by animateFloatAsState(shown.toFloat() / last, tween(150), label = "stop")
    val thumb = 28.dp

    fun tick() {
        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .semantics {
                    contentDescription = description
                    stateDescription = labels[shown]
                    progressBarRangeInfo = ProgressBarRangeInfo(shown.toFloat(), 0f..last.toFloat(), last - 1)
                    setProgress { value ->
                        pick(value.roundToInt().coerceIn(0, last))
                        true
                    }
                }
                .pointerInput(last) {
                    val half = thumb.toPx() / 2
                    fun stopAt(x: Float) = ((x - half) / (size.width - 2 * half) * last).roundToInt().coerceIn(0, last)
                    detectTapGestures { tick(); pick(stopAt(it.x)) }
                }
                .pointerInput(last) {
                    val half = thumb.toPx() / 2
                    fun stopAt(x: Float) = ((x - half) / (size.width - 2 * half) * last).roundToInt().coerceIn(0, last)
                    detectHorizontalDragGestures(
                        onDragEnd = { dragged?.let(pick); dragged = null },
                        onDragCancel = { dragged = null },
                    ) { change, _ ->
                        val stop = stopAt(change.position.x)
                        if (stop != dragged) tick()
                        dragged = stop
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            val travel = maxWidth - thumb
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(c.surfaceMuted)
                    .border(c.borderWidth, c.border, RoundedCornerShape(50)),
            ) {
                Box(Modifier.width(thumb / 2 + travel * position).height(12.dp).background(c.accent))
            }
            Box(
                Modifier
                    .offset(x = travel * position)
                    .size(thumb)
                    .clip(CircleShape)
                    .background(c.accent)
                    .border(c.borderWidth, c.border, CircleShape),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEachIndexed { index, label ->
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (index == shown) c.ink else c.inkMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}
