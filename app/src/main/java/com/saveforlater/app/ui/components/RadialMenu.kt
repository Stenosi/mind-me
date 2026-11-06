package com.saveforlater.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.util.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saveforlater.app.ui.theme.LocalHapticsEnabled
import com.saveforlater.app.ui.theme.Neo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** One round button of the quick menu. [onSelect] runs after the menu has closed its choice animation. */
class RadialAction(
    val icon: ImageVector,
    val label: String,
    val danger: Boolean = false,
    val onSelect: () -> Unit,
)

@Stable
private class RadialSession {
    var active by mutableStateOf(false)
    var closing by mutableStateOf(false)
    /** The finger, in window coordinates, while it is still down. */
    var finger by mutableStateOf<Offset?>(null)
    var hovered by mutableIntStateOf(-1)
    var chosen by mutableIntStateOf(-1)
}

private val BUBBLE = 56.dp
private val ARC_RADIUS = 112.dp
private val HIT_RADIUS = 46.dp
private val SCREEN_MARGIN = 10.dp
private const val ARC_STEP_DEGREES = 44.0
/** How long the finger must rest on a card before the menu opens (the system default of 400 ms feels slow). */
private const val LONG_PRESS_MS = 260L
/** Time the closing animation needs before the menu is removed. */
private const val CLOSE_MS = 330L

/**
 * Quick menu opened by a long press on a card: the screen dims, the card lifts, and round buttons burst out of its
 * centre and settle around its corner with a small recoil. Keep the finger down and slide onto a button, then lift to
 * pick it; lifting anywhere else closes the menu. [labelBeside] writes the name of the button under the finger next
 * to it (on the side the buttons fan out to) instead of in big letters near the top.
 *
 * [content] receives two modifiers to hand to the card: [card] goes on the card's outermost element (it measures
 * the card and hides it while its lifted copy is shown) and [gesture] goes on its inner content (it detects the
 * long press and must sit inside any click handler so that the release is not taken for a tap).
 * [preview] draws the lifted copy, at the card's size, and must not react to touches.
 */
@Composable
fun RadialMenu(
    actions: List<RadialAction>,
    enabled: Boolean,
    labelBeside: Boolean = false,
    preview: @Composable () -> Unit,
    content: @Composable (card: Modifier, gesture: Modifier) -> Unit,
) {
    val session = remember { RadialSession() }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val haptics = LocalHapticFeedback.current
    val hapticsOn = LocalHapticsEnabled.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenW = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenH = with(density) { configuration.screenHeightDp.dp.toPx() }
    val scope = rememberCoroutineScope()
    val latestActions by rememberUpdatedStateOf(actions)

    fun centers() = bubbleCenters(bounds, latestActions.size, screenW, screenH, density.density)

    fun finish(index: Int) {
        if (session.chosen >= 0 || session.closing) return
        session.chosen = index
        session.finger = null
        scope.launch {
            delay(130)
            session.closing = true
            delay(CLOSE_MS)
            session.active = false
            session.closing = false
            session.chosen = -1
            session.hovered = -1
            latestActions[index].onSelect()
        }
    }

    fun cancel() {
        if (session.closing) return
        session.finger = null
        session.closing = true
        scope.launch {
            delay(CLOSE_MS)
            session.active = false
            session.closing = false
            session.hovered = -1
        }
    }

    val gesture = Modifier
        .onGloballyPositioned { origin = it.positionInWindow() }
        .pointerInput(enabled, actions.size) {
            if (!enabled || actions.isEmpty()) return@pointerInput
            val hitRadius = HIT_RADIUS.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                // Wait for the finger to rest; lifting or sliding away first means it was a tap or a scroll.
                val abandoned = withTimeoutOrNull<Boolean>(LONG_PRESS_MS) {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                        if (change.changedToUpIgnoreConsumed() || change.isConsumed) return@withTimeoutOrNull true
                        val drift = change.position - down.position
                        if (hypot(drift.x, drift.y) > viewConfiguration.touchSlop) return@withTimeoutOrNull true
                    }
                    @Suppress("UNREACHABLE_CODE")
                    true
                }
                if (abandoned != null) return@awaitEachGesture
                if (hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                session.hovered = -1
                session.chosen = -1
                session.closing = false
                session.active = true
                session.finger = origin + down.position
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val released = change.changedToUpIgnoreConsumed()
                    change.consume()
                    val position = origin + change.position
                    if (!released) {
                        session.finger = position
                        val spots = centers()
                        val near = spots.indices.minByOrNull { hypot(spots[it].x - position.x, spots[it].y - position.y) }
                        val hit = near?.takeIf { hypot(spots[it].x - position.x, spots[it].y - position.y) <= hitRadius } ?: -1
                        if (hit != session.hovered) {
                            session.hovered = hit
                            if (hit >= 0 && hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    } else {
                        // Where the finger is when it lifts decides, not where it was a moment before.
                        val spots = centers()
                        val near = spots.indices.minByOrNull { hypot(spots[it].x - position.x, spots[it].y - position.y) }
                        val hit = near?.takeIf { hypot(spots[it].x - position.x, spots[it].y - position.y) <= hitRadius } ?: -1
                        if (hit >= 0) finish(hit) else cancel()
                        break
                    }
                }
            }
        }

    val cardModifier = Modifier
        .onGloballyPositioned { bounds = it.boundsInWindow() }
        .alpha(if (session.active) 0f else 1f)

    content(cardModifier, gesture)

    if (session.active) {
        Overlay {
            RadialLayer(
                session = session,
                actions = latestActions,
                bounds = bounds,
                spots = centers(),
                labelBeside = labelBeside,
                preview = preview,
                onCancel = ::cancel,
            )
        }
    }
}

@Composable
private fun <T> rememberUpdatedStateOf(value: T) = androidx.compose.runtime.rememberUpdatedState(value)

/** Where the buttons go: on a circle at the side of the card, or in a row above it / below it when it is too near the bottom / top of the screen. */
private enum class Fan { SIDE, ABOVE, BELOW }

private fun fanOf(bounds: Rect, screenH: Float, density: Float): Fan {
    // Room a side fan needs above and below the middle of the card (its arc plus half a button), and the status bar.
    val need = (ARC_RADIUS.value + BUBBLE.value / 2f + SCREEN_MARGIN.value) * density
    // Above this line sits the top bar of the screen, which the buttons should not cover.
    val top = 130f * density
    val tooLow = bounds.center.y + need > screenH
    val tooHigh = bounds.center.y - need < top
    return when {
        tooLow && !tooHigh -> Fan.ABOVE
        tooHigh && !tooLow -> Fan.BELOW
        tooLow && tooHigh -> if (bounds.center.y > screenH / 2f) Fan.ABOVE else Fan.BELOW
        else -> Fan.SIDE
    }
}

/**
 * Centres (window coordinates) of the buttons. Normally spread evenly on a circle around the middle of the card, on the
 * side facing the rest of the screen (right for the left column, left for the right column). A card near the bottom
 * of the screen gets them in a gentle arc above it, one near the top in an arc below it.
 */
private fun bubbleCenters(bounds: Rect, count: Int, screenW: Float, screenH: Float, density: Float): List<Offset> {
    if (count == 0) return emptyList()
    val radius = ARC_RADIUS.value * density
    val half = BUBBLE.value * density / 2f
    val margin = SCREEN_MARGIN.value * density
    val fan = fanOf(bounds, screenH, density)
    if (fan != Fan.SIDE) {
        val room = screenW - 2 * margin - 2 * half
        val spacing = minOf(68f * density, if (count > 1) room / (count - 1) else 0f)
        val rise = 34f * density
        val gap = 14f * density
        val span = spacing * (count - 1)
        val left = (bounds.center.x - span / 2f).coerceIn(margin + half, screenW - margin - half - span)
        return List(count) { i ->
            val t = if (count > 1) (i - (count - 1) / 2f) / ((count - 1) / 2f) else 0f // -1 .. 1 across the row
            val bulge = (1f - t * t) * rise
            val y = if (fan == Fan.ABOVE) bounds.top - half - gap - bulge else bounds.bottom + half + gap + bulge
            Offset(left + spacing * i, y.coerceIn(margin + half + 40f * density, screenH - margin - half))
        }
    }
    val fanLeft = bounds.center.x > screenW / 2f
    val side = if (fanLeft) -1f else 1f
    return List(count) { i ->
        // Angle below the horizontal: the first button is the highest, the last the lowest.
        val phi = Math.toRadians((i - (count - 1) / 2.0) * ARC_STEP_DEGREES)
        val x = bounds.center.x + side * (cos(phi) * radius).toFloat()
        val y = bounds.center.y + (sin(phi) * radius).toFloat()
        Offset(
            x.coerceIn(margin + half, screenW - margin - half),
            y.coerceIn(margin + half + 40f * density, screenH - margin - half),
        )
    }
}

@Composable
private fun RadialLayer(
    session: RadialSession,
    actions: List<RadialAction>,
    bounds: Rect,
    spots: List<Offset>,
    labelBeside: Boolean,
    preview: @Composable () -> Unit,
    onCancel: () -> Unit,
) {
    val c = Neo.colors
    val density = LocalDensity.current
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootWidth by remember { mutableStateOf(0f) }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(190, easing = FastOutSlowInEasing)) }
    // The card lifts with a small spring so it settles with the same recoil as the buttons.
    val liftSpring = remember { Animatable(0f) }
    LaunchedEffect(Unit) { liftSpring.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)) }
    val fanLeft = bounds.center.x > with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() } / 2f
    val presence by animateFloatAsState(if (session.closing) 0f else 1f, tween(260), label = "radialPresence")
    BackHandler { onCancel() }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                rootOrigin = it.positionInWindow()
                rootWidth = it.size.width.toFloat()
            },
    ) {
        // Dimmed screen.
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.62f * appear.value * presence)))

        // The card, lifted and slightly tilted; it springs up and settles with a little recoil.
        val lift = liftSpring.value * presence
        Box(
            Modifier
                .offset { IntOffset((bounds.left - rootOrigin.x).roundToInt(), (bounds.top - rootOrigin.y).roundToInt()) }
                .size(with(density) { bounds.width.toDp() }, with(density) { bounds.height.toDp() })
                .graphicsLayer {
                    scaleX = 1f + 0.05f * lift
                    scaleY = 1f + 0.05f * lift
                    rotationZ = 2.5f * lift
                },
        ) { preview() }

        // Name of the button under the finger.
        val hovered = session.hovered
        if (hovered in actions.indices) {
            val action = actions[hovered]
            val labelColor = if (action.danger) c.danger else Color.White
            val labelStyle = MaterialTheme.typography.displayLarge.copy(
                fontSize = if (labelBeside) 38.sp else 52.sp,
                shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 4f), 10f),
            )
            val screenH = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
            val fan = fanOf(bounds, screenH, density.density)
            if (labelBeside && fan != Fan.SIDE) {
                // The buttons are in a row: the name goes centred above the row (or below it).
                val above = fan == Fan.ABOVE
                val edge = if (above) (spots.minOfOrNull { it.y } ?: bounds.top) else (spots.maxOfOrNull { it.y } ?: bounds.bottom)
                val half = with(density) { (BUBBLE / 2).toPx() }
                val fontPx = with(density) { 38.sp.toPx() }
                val top = (if (above) edge - half - fontPx * 1.5f - with(density) { 10.dp.toPx() } else edge + half + with(density) { 10.dp.toPx() }) - rootOrigin.y
                Text(
                    action.label.uppercase(),
                    style = labelStyle.copy(fontSize = 38.sp),
                    color = labelColor,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().offset { IntOffset(0, top.roundToInt()) }.alpha(presence),
                )
            } else if (labelBeside) {
                // Beside the button, on the side the buttons fan out to: a card on the left gets its text on the right.
                val spot = spots[hovered]
                val gap = with(density) { (BUBBLE / 2 + 10.dp).toPx() }
                // Shrink the text when the room beside the button is short, so it never runs off the screen.
                val room = if (fanLeft) spot.x - rootOrigin.x - gap else rootWidth - (spot.x - rootOrigin.x) - gap
                val fitted = (room / density.density - 12f) / (action.label.length * 0.66f)
                val labelStyle = labelStyle.copy(fontSize = fitted.coerceIn(22f, 38f).sp)
                // The text must never cover another button: work out where it would sit (beside the hovered button)
                // and, if it would touch a neighbour, slide it up or down until it clears it.
                val fontPx = with(density) { fitted.coerceIn(22f, 38f).sp.toPx() }
                val textW = action.label.length * fontPx * 0.68f
                val textH = fontPx * 1.35f
                val textLeft = if (fanLeft) spot.x - gap - textW else spot.x + gap
                var centerY = spot.y
                val clearance = with(density) { (BUBBLE / 2).toPx() } + textH / 2f + with(density) { 4.dp.toPx() }
                repeat(2) {
                    spots.forEachIndexed { other, o ->
                        if (other == hovered) return@forEachIndexed
                        val overlapsX = textLeft < o.x + with(density) { (BUBBLE / 2).toPx() } && textLeft + textW > o.x - with(density) { (BUBBLE / 2).toPx() }
                        if (overlapsX && kotlin.math.abs(centerY - o.y) < clearance) {
                            centerY = if (spot.y >= o.y) o.y + clearance else o.y - clearance
                        }
                    }
                }
                val top = centerY - rootOrigin.y - textH / 2f
                Box(Modifier.fillMaxWidth().offset { IntOffset(0, top.roundToInt()) }.alpha(presence)) {
                    if (fanLeft) {
                        Text(
                            action.label.uppercase(), style = labelStyle, color = labelColor, maxLines = 1,
                            modifier = Modifier.align(Alignment.TopEnd).padding(end = with(density) { (rootWidth - (spot.x - rootOrigin.x) + gap).toDp() }),
                        )
                    } else {
                        Text(
                            action.label.uppercase(), style = labelStyle, color = labelColor, maxLines = 1,
                            modifier = Modifier.align(Alignment.TopStart).padding(start = with(density) { ((spot.x - rootOrigin.x) + gap).toDp() }),
                        )
                    }
                }
            } else {
                val labelTop = (spots.minOfOrNull { it.y } ?: bounds.top) - rootOrigin.y - with(density) { 120.dp.toPx() }
                Text(
                    action.label.uppercase(),
                    style = labelStyle,
                    color = labelColor,
                    modifier = Modifier
                        .offset { IntOffset(with(density) { 24.dp.roundToPx() }, labelTop.coerceAtLeast(with(density) { 72.dp.toPx() }).roundToInt()) }
                        .alpha(presence),
                )
            }
        }

        // The buttons burst out of the card's centre, overshoot their place and settle back.
        actions.forEachIndexed { index, action ->
            val spot = spots.getOrNull(index) ?: return@forEachIndexed
            val burst = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                delay(index * 35L)
                burst.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 420f))
            }
            // Closing plays the burst backwards: the last button goes first, each pulls out a little, then
            // shrinks back into the middle of the card.
            LaunchedEffect(session.closing) {
                if (session.closing) {
                    delay((actions.size - 1 - index) * 30L)
                    burst.animateTo(0f, tween(190, easing = CubicBezierEasing(0.36f, 0f, 0.66f, -0.56f)))
                }
            }
            val isHovered = hovered == index
            val isChosen = session.chosen == index
            val scale by animateFloatAsState(
                when {
                    isChosen -> 1.35f
                    isHovered -> 1.25f
                    else -> 1f
                },
                spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
                label = "bubbleScale",
            )
            val fill = when {
                (isHovered || isChosen) && action.danger -> c.danger
                isHovered || isChosen -> c.accent
                else -> Color.White
            }
            val centerX = lerp(bounds.center.x, spot.x, burst.value)
            val centerY = lerp(bounds.center.y, spot.y, burst.value)
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            (centerX - rootOrigin.x - BUBBLE.toPx() / 2f).roundToInt(),
                            (centerY - rootOrigin.y - BUBBLE.toPx() / 2f).roundToInt(),
                        )
                    }
                    .size(BUBBLE)
                    .graphicsLayer {
                        val s = scale * burst.value.coerceAtLeast(0f)
                        scaleX = s
                        scaleY = s
                        alpha = if (session.chosen >= 0 && !isChosen) 0.4f else 1f
                    }
                    .neoSurface(fill = fill, shape = CircleShape, shadowOffset = minOf(c.shadowOffset, 3.dp), borderWidth = 2.dp, borderColor = Color(0xFF111111)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    action.icon,
                    action.label,
                    tint = if ((isHovered || isChosen) && action.danger) Color.White else Color(0xFF111111),
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}
