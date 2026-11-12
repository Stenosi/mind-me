package com.saveforlater.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

enum class FlightPhase {
    /** On its way to the dialog, then waiting there with a small wiggle. */
    Flying,

    /** The dialog was dismissed: back to where it started. */
    Returning,

    /** Deletion confirmed: shrinks away. */
    Poof,
}

/**
 * One tag label travelling from its place on the page into a dialog. The dialog reserves a spot with
 * [LandingSlot]; whoever closes the dialog sets [phase] to say how the label leaves.
 */
@Stable
class TagFlight(
    val tagId: String,
    val name: String,
    val color: Color,
    val count: Int,
    /** The label's bounds in the window when the long press happened. */
    val origin: Rect,
) {
    var phase by mutableStateOf(FlightPhase.Flying)
    internal var slot: LayoutCoordinates? = null
}

/** Empty space inside the dialog, sized like the label, where the flying label lands. */
@Composable
fun LandingSlot(flight: TagFlight, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    Box(
        modifier
            .size(
                width = with(density) { flight.origin.width.toDp() },
                height = with(density) { flight.origin.height.toDp() } + 20.dp,
            )
            .onGloballyPositioned { flight.slot = it },
    )
}

/**
 * Draws the travelling label above everything, including the dialog. Add it to the composition after the dialog
 * so it ends up on top. [onFinished] runs once the label has returned or vanished.
 */
@Composable
fun TagFlightLayer(flight: TagFlight, onFinished: () -> Unit) {
    Overlay { Flight(flight, onFinished) }
}

private const val FLY_MS = 420
private const val RETURN_MS = 320
private const val POOF_MS = 200
private const val WIGGLE_MS = 700
private const val WIGGLE_DEGREES = 2.5f
private const val LIFT = 0.12f
private const val START_TILT = -2f

@Composable
private fun Flight(flight: TagFlight, onFinished: () -> Unit) {
    val density = LocalDensity.current
    // 0 = at its place on the page, 1 = inside the dialog.
    val travel = remember { Animatable(0f) }
    val poof = remember { Animatable(0f) }
    var windowOrigin by remember { mutableStateOf(Offset.Zero) }
    var slotCenter by remember { mutableStateOf(flight.origin.center) }
    val wiggle by rememberInfiniteTransition(label = "wiggle").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(WIGGLE_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "wigglePhase",
    )

    LaunchedEffect(Unit) { travel.animateTo(1f, tween(FLY_MS, easing = FastOutSlowInEasing)) }

    // The dialog scales in while the label flies; follow the real position of its landing spot every frame.
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { }
            flight.slot?.takeIf { it.isAttached }?.let { slotCenter = it.boundsInWindow().center }
        }
    }

    LaunchedEffect(flight.phase) {
        when (flight.phase) {
            FlightPhase.Returning -> {
                travel.animateTo(0f, tween(RETURN_MS, easing = FastOutSlowInEasing))
                onFinished()
            }
            FlightPhase.Poof -> {
                poof.animateTo(1f, tween(POOF_MS, easing = LinearEasing))
                onFinished()
            }
            FlightPhase.Flying -> Unit
        }
    }

    val t = travel.value
    val arc = with(density) { 36.dp.toPx() } * sin(PI.toFloat() * t)
    val position = lerp(flight.origin.center, slotCenter, t) - Offset(0f, arc)
    val scale = (1f + LIFT * sin(PI.toFloat() * t)) * (1f - 0.8f * poof.value)
    // Tilt eases to level on the way in; the wiggle fades in as the label arrives.
    val tilt = lerp(START_TILT, 0f, t) + WIGGLE_DEGREES * t * sin(2f * PI.toFloat() * wiggle)

    Box(Modifier.fillMaxSize().onGloballyPositioned { windowOrigin = it.positionInWindow() }) {
        TagLabel(
            name = flight.name,
            color = flight.color,
            count = flight.count,
            tilt = tilt,
            modifier = Modifier
                .offset {
                    IntOffset(
                        (position.x - windowOrigin.x - flight.origin.width / 2f).roundToInt(),
                        (position.y - windowOrigin.y - flight.origin.height / 2f).roundToInt(),
                    )
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - poof.value
                },
        )
    }
}

/**
 * State of the "delete this tag everywhere" flow, shared by every screen that shows tag labels: a long press on a
 * label calls [begin], and [TagDeleteLayer] shows the flying label and the confirmation dialog.
 */
@Stable
class TagDeleteState {
    var flight by mutableStateOf<TagFlight?>(null)
    var dialogOpen by mutableStateOf(false)

    /** True for the label that is currently flying, so the screen can hide the original. */
    fun isFlying(tagId: String) = flight?.tagId == tagId

    fun begin(tagId: String, name: String, color: Color, count: Int, bounds: Rect) {
        if (flight != null) return
        flight = TagFlight(tagId, name, color, count, bounds)
        dialogOpen = true
    }
}

@Composable
fun rememberTagDeleteState() = androidx.compose.runtime.remember { TagDeleteState() }

/** Draws the confirmation dialog and the flying label. Put it after the screen's content. [onConfirm] gets the tag id. */
@Composable
fun TagDeleteLayer(state: TagDeleteState, onConfirm: (String) -> Unit) {
    val f = state.flight ?: return
    // The dialog first, then the label layer, so the label is drawn above the dialog card.
    if (state.dialogOpen) {
        TagDeleteDialog(flight = f, onConfirm = { onConfirm(f.tagId) }, onDismiss = { state.dialogOpen = false })
    }
    TagFlightLayer(f, onFinished = { state.flight = null })
}

/** Asks whether to delete a tag everywhere; the tag's label lands in the dialog and leaves according to the answer. */
@Composable
private fun TagDeleteDialog(flight: TagFlight, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val c = com.saveforlater.app.ui.theme.Neo.colors
    var confirmed by androidx.compose.runtime.remember { mutableStateOf(false) }
    val saves = com.saveforlater.app.util.plural(com.saveforlater.app.R.plurals.saves_count, flight.count)
    NeoDialog(
        title = "",
        titleText = withNameFmt(com.saveforlater.app.R.string.delete_named, "#${flight.name}", flight.color),
        message = com.saveforlater.app.util.s(com.saveforlater.app.R.string.used_by, saves),
        icon = null,
        confirmLabel = com.saveforlater.app.util.s(com.saveforlater.app.R.string.delete),
        confirmFill = c.danger,
        confirmContentColor = Color.White,
        dismissLabel = com.saveforlater.app.util.s(com.saveforlater.app.R.string.cancel),
        onConfirm = {
            confirmed = true
            onConfirm()
            true
        },
        // The label reacts as soon as the dialog starts to close: it shrinks away after "Delete", flies back otherwise.
        onClosing = { flight.phase = if (confirmed) FlightPhase.Poof else FlightPhase.Returning },
        onDismiss = onDismiss,
    ) {
        LandingSlot(flight)
    }
}

// ---------------------------------------------------------------- a tapped tag settling into place

/**
 * A tag label travelling between its place in the tag cloud and its place as the open tag (next to the back arrow):
 * forward when a tag is tapped, backward when the open tag is closed. The screen keeps [target] up to date with the
 * place the label is heading for and hides the real labels until the flight ends.
 */
@Stable
class TagSettle(
    val tagId: String,
    val name: String,
    val color: Color,
    val count: Int,
    /** The label's bounds in the window when the flight starts. */
    val origin: Rect,
    /** Tilt of the label at the start and at the end (the cloud tilts its labels a little, the open tag is level). */
    val startTilt: Float,
    val endTilt: Float,
) {
    var target by mutableStateOf<Rect?>(null)
}

/** The tag that is settling, if any. Shared by the places of a screen that show a tag cloud and an open tag. */
@Stable
class TagSettleState {
    var settle by mutableStateOf<TagSettle?>(null)

    /** True for the label that is on its way, so the screen can hide the real one. */
    fun isSettling(tagId: String) = settle?.tagId == tagId

    /** Where the open tag's label is now, kept up to date by the screen, so closing the tag can fly from there. */
    var headBounds: Rect? = null

    /** A tag was tapped in the cloud: it flies to the open tag's place. */
    fun begin(tagId: String, name: String, color: Color, count: Int, bounds: Rect) {
        if (settle != null) return
        settle = TagSettle(tagId, name, color, count, bounds, startTilt = START_TILT, endTilt = 0f)
    }

    /** The open tag is being closed: it flies back to its place in the cloud. Does nothing if its place is not known. */
    fun beginReturn(tagId: String, name: String, color: Color, count: Int) {
        val from = headBounds ?: return
        if (settle != null) return
        settle = TagSettle(tagId, name, color, count, from, startTilt = 0f, endTilt = START_TILT)
    }

    /** A real label (in the cloud, or the open tag) reports where it is; it only matters for the label that is flying. */
    fun updateTarget(tagId: String, bounds: Rect) {
        settle?.takeIf { it.tagId == tagId }?.target = bounds
    }
}

@Composable
fun rememberTagSettleState() = remember { TagSettleState() }

/** Draws the settling label above the screen. Put it after the screen's content. */
@Composable
fun TagSettleLayer(state: TagSettleState) {
    val settle = state.settle ?: return
    Overlay { SettleFlight(settle, onFinished = { state.settle = null }) }
}

private const val SETTLE_MS = 380
private const val SETTLE_ARC_DP = 28
private const val SETTLE_LIFT = 0.1f

@Composable
private fun SettleFlight(settle: TagSettle, onFinished: () -> Unit) {
    val density = LocalDensity.current
    // 0 = where it was tapped, 1 = in its place.
    val travel = remember { Animatable(0f) }
    var windowOrigin by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(Unit) {
        travel.animateTo(1f, tween(SETTLE_MS, easing = FastOutSlowInEasing))
        onFinished()
    }

    val t = travel.value
    // The place is only known once the open tag has been laid out; until then the label stays where it was.
    val end = settle.target?.center ?: settle.origin.center
    val arc = with(density) { SETTLE_ARC_DP.dp.toPx() } * sin(PI.toFloat() * t)
    val position = lerp(settle.origin.center, end, t) - Offset(0f, arc)
    val scale = 1f + SETTLE_LIFT * sin(PI.toFloat() * t)
    val tilt = lerp(settle.startTilt, settle.endTilt, t)

    Box(Modifier.fillMaxSize().onGloballyPositioned { windowOrigin = it.positionInWindow() }) {
        TagLabel(
            name = settle.name,
            color = settle.color,
            count = settle.count,
            tilt = tilt,
            modifier = Modifier
                .offset {
                    IntOffset(
                        (position.x - windowOrigin.x - settle.origin.width / 2f).roundToInt(),
                        (position.y - windowOrigin.y - settle.origin.height / 2f).roundToInt(),
                    )
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        )
    }
}
