package com.saveforlater.app.ui.components

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.animation.core.FastOutSlowInEasing
import com.saveforlater.app.ui.theme.LocalHapticsEnabled
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.ui.theme.Neo

/** A press sinks in about one frame, like a key; letting go springs back a little slower. */
private const val PRESS_IN_MS = 16
private const val PRESS_OUT_MS = 70
/** The action of a tap runs after the press has been drawn, so the press is visible even when it navigates away. */
private const val ACTION_DELAY_MS = 40L
private const val TAP_HOLD_MS = 150L

/**
 * Press state for neo surfaces. A surface looks pressed while a finger is down, and also for a
 * short moment after every tap, so a quick tap shows the full press-and-release instead of a flicker.
 */
@Stable
internal class TapPress(private val held: State<Boolean>, private val flashing: MutableState<Boolean>, private val scope: CoroutineScope) {
    val pressed: Boolean get() = held.value || flashing.value

    /** Shows the pressed look at once, runs [action] a beat later, then releases. */
    fun tap(action: () -> Unit) {
        flashing.value = true
        scope.launch {
            delay(ACTION_DELAY_MS)
            action()
            delay(TAP_HOLD_MS - ACTION_DELAY_MS)
            flashing.value = false
        }
    }
}

@Composable
internal fun rememberTapPress(interaction: MutableInteractionSource): TapPress {
    val held = interaction.collectIsPressedAsState()
    val flashing = remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    return remember(held, flashing, scope) { TapPress(held, flashing, scope) }
}

/** How far the content of a flat row or cell moves, down and right, while it is pressed. */
internal val FLAT_PRESS_SHIFT = 2.dp

val NeoShapeSmall = RoundedCornerShape(10.dp)
val NeoShape = RoundedCornerShape(14.dp)
val NeoShapeLarge = RoundedCornerShape(18.dp)
val NeoShapeSheet = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)

/**
 * Core neo-brutalist surface: hard offset shadow (light theme only, no blur), fill and border.
 * The shadow is painted outside the layout bounds, so callers leave room on the right/bottom.
 */
@Composable
fun Modifier.neoSurface(
    fill: Color = Neo.colors.surface,
    shape: Shape = NeoShape,
    shadowOffset: Dp = Neo.colors.shadowOffset,
    borderWidth: Dp = Neo.colors.borderWidth,
    borderColor: Color = Neo.colors.border,
    shadowColor: Color = Neo.colors.shadow,
): Modifier {
    val shadowModifier = if (shadowOffset > 0.dp) {
        Modifier.drawWithCache {
            val o = shadowOffset.toPx()
            val base = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
            // The shadow is the card's shape swept from its place to its full offset, as ONE path. Separate copies
            // left thin light lines where their anti-aliased edges met, and a single shifted copy left a gap at the
            // rounded corners.
            val steps = kotlin.math.ceil(o / 1.5f).toInt().coerceAtLeast(1)
            var swept = Path().apply { addPath(base, Offset(o, o)) }
            for (i in 1 until steps) {
                val d = o * i / steps
                swept = Path.combine(PathOperation.Union, swept, Path().apply { addPath(base, Offset(d, d)) })
            }
            onDrawBehind { drawPath(swept, shadowColor) }
        }
    } else {
        Modifier
    }
    return this
        .then(shadowModifier)
        .clip(shape)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val path = Path().apply { addOutline(outline) }
            val bw = borderWidth.toPx()
            val ring = androidx.compose.ui.graphics.drawscope.Stroke(width = bw * 2)
            // The fill stops at the inside of the border. A fill that runs out to the edge and a border drawn over it
            // both anti-alias there and leave a faint light line on the shadow behind.
            val inner = (outline as? Outline.Rounded)?.roundRect?.takeIf { fill.alpha >= 1f }?.let { r ->
                fun corner(c: androidx.compose.ui.geometry.CornerRadius) =
                    androidx.compose.ui.geometry.CornerRadius((c.x - bw).coerceAtLeast(0f), (c.y - bw).coerceAtLeast(0f))
                androidx.compose.ui.geometry.RoundRect(
                    r.left + bw, r.top + bw, r.right - bw, r.bottom - bw,
                    corner(r.topLeftCornerRadius), corner(r.topRightCornerRadius),
                    corner(r.bottomRightCornerRadius), corner(r.bottomLeftCornerRadius),
                )
            }
            onDrawWithContent {
                if (inner != null) {
                    drawPath(path, borderColor)
                    drawPath(Path().apply { addRoundRect(inner) }, fill)
                } else {
                    drawPath(path, fill)
                }
                drawContent()
                // Centred on the edge; the half outside is clipped away, so the border covers the edge completely.
                drawPath(path, borderColor, style = ring)
            }
        }
}

/** Pressable neo surface: on press it slides onto its shadow, like a physical key. */
@Composable
fun NeoButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Neo.colors.accent,
    contentColor: Color = Neo.colors.onAccent,
    shape: Shape = NeoShape,
    enabled: Boolean = true,
    /** Fill and text colour while disabled; by default a muted grey, but e.g. a red button can stay a pale red. */
    disabledFill: Color? = null,
    disabledContentColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val tap = rememberTapPress(interaction)
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val restOffset = Neo.colors.shadowOffset
    val shadow by animateDpAsState(if (tap.pressed) 0.dp else restOffset, tween(if (tap.pressed) PRESS_IN_MS else PRESS_OUT_MS), label = "shadow")
    val shift = restOffset - shadow
    Box(modifier = modifier.padding(end = restOffset, bottom = restOffset), propagateMinConstraints = true) {
        Row(
            modifier = Modifier
                .offset(shift, shift)
                .neoSurface(
                    fill = if (enabled) fill else (disabledFill ?: Neo.colors.surfaceMuted),
                    shape = shape,
                    shadowOffset = shadow,
                    borderColor = if (enabled) Neo.colors.border else Neo.colors.inkMuted,
                    shadowColor = if (enabled) Neo.colors.shadow else Neo.colors.inkMuted,
                )
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    onClick = {
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        tap.tap(onClick)
                    },
                )
                .padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides (if (enabled) contentColor else (disabledContentColor ?: Neo.colors.inkMuted)),
            ) { content() }
        }
    }
}

@Composable
fun NeoIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Neo.colors.surface,
    tint: Color = Neo.colors.ink,
    enabled: Boolean = true,
) {
    NeoButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        fill = fill,
        contentColor = tint,
        contentPadding = PaddingValues(12.dp),
    ) {
        Icon(icon, contentDescription, modifier = Modifier.size(24.dp))
    }
}

/** Container with the neo look; clickable when a handler is given. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NeoCard(
    modifier: Modifier = Modifier,
    fill: Color = Neo.colors.surface,
    shape: Shape = NeoShapeLarge,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    /** Drawn behind the card at its top-start corner and never moving, so it must overlap the card by more than the press travel (e.g. a folder tab). */
    behind: (@Composable BoxScope.() -> Unit)? = null,
    /** Space reserved above the card for [behind]; the card body starts below it. */
    behindInset: Dp = 0.dp,
    /** Stretches the card to the height it is given (for cards that share a row and should be equally tall). */
    fillHeight: Boolean = false,
    /** Extra gestures on the card's content, placed inside the click handler (used by the quick menu). */
    contentModifier: Modifier = Modifier,
    borderWidth: Dp = Neo.colors.borderWidth,
    content: @Composable () -> Unit,
) {
    val offset = Neo.colors.shadowOffset
    val interaction = remember { MutableInteractionSource() }
    val tap = rememberTapPress(interaction)
    // Clickable cards sink onto their shadow like NeoButton; static cards never move.
    val shadow by animateDpAsState(if (tap.pressed && onClick != null) 0.dp else offset, tween(if (tap.pressed) PRESS_IN_MS else PRESS_OUT_MS), label = "cardShadow")
    val shift = offset - shadow
    Box(modifier = modifier.padding(end = offset, bottom = offset)) {
        behind?.invoke(this)
        // Only the body sinks; the tab behind it stays put and keeps touching because it tucks under the card.
        Box(Modifier.offset(shift, shift).then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)) {
            Box(
                modifier = Modifier
                    .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
                    .padding(top = behindInset)
                    .neoSurface(fill = fill, shape = shape, shadowOffset = shadow, borderWidth = borderWidth)
                    .let {
                        if (onClick != null) {
                            it.combinedClickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = { tap.tap(onClick) },
                                onLongClick = onLongClick,
                            )
                        } else {
                            it
                        }
                    }
                    .then(contentModifier),
            ) { content() }
        }
    }
}

/** Small label used for NEW, FREE PLAN, sort chips, etc. */
@Composable
fun NeoChip(
    text: String,
    modifier: Modifier = Modifier,
    fill: Color = Neo.colors.accent,
    contentColor: Color = Neo.colors.onAccent,
    /** Every few seconds a short flash of light sweeps across the chip; the rest of the time it is still. */
    shimmer: Boolean = false,
) {
    val sweep = if (shimmer) {
        rememberInfiniteTransition(label = "chipShimmer").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(SHIMMER_CYCLE_MS, easing = LinearEasing)),
            label = "chipShimmerPhase",
        )
    } else {
        null
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.3.sp),
        color = contentColor,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(fill)
            .drawWithContent {
                drawContent()
                val phase = sweep?.value ?: return@drawWithContent
                // The flash only lives in the first part of each cycle.
                if (phase > SHIMMER_ACTIVE) return@drawWithContent
                val t = phase / SHIMMER_ACTIVE
                val band = size.width * 0.5f
                val x = -band + (size.width + 2 * band) * t
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.75f), Color.Transparent),
                        start = Offset(x - band, 0f),
                        end = Offset(x + band * 0.2f, size.height),
                    ),
                )
            }
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

private const val SHIMMER_CYCLE_MS = 4500
/** Share of the cycle taken by the sweep itself (about half a second). */
private const val SHIMMER_ACTIVE = 0.12f

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NeoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    minHeight: Dp = 56.dp,
    /** Web addresses: no automatic capital letter and a keyboard with the URL keys. */
    isUrl: Boolean = false,
) {
    val c = Neo.colors
    // Closing the keyboard also ends editing, so the blinking caret does not stay in the field.
    val focusManager = LocalFocusManager.current
    val imeVisible = WindowInsets.isImeVisible
    var imeWasVisible by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (imeWasVisible && !imeVisible) focusManager.clearFocus()
        imeWasVisible = imeVisible
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        keyboardOptions = if (isUrl) {
            KeyboardOptions(capitalization = KeyboardCapitalization.None, keyboardType = KeyboardType.Uri, autoCorrectEnabled = false)
        } else {
            // The first letter of the text, and of each sentence, starts as a capital.
            KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
        },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.ink),
        cursorBrush = SolidColor(c.ink),
        modifier = modifier,
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(minHeight)
                    .neoSurface(fill = c.field, shape = NeoShape, shadowOffset = 0.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                leading?.invoke()
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.inkMuted)
                    }
                    inner()
                }
                trailing?.invoke()
            }
        },
    )
}

@Composable
fun NeoToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Neo.colors
    // The thumb is vertically centred, with the same gap to the border at both ends of its travel.
    val trackWidth = 52.dp
    val trackHeight = 32.dp
    val thumb = 22.dp
    val inset = c.borderWidth + 3.dp
    val thumbX by animateDpAsState(if (checked) trackWidth - thumb - inset else inset, tween(150), label = "thumb")
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = LocalHapticsEnabled.current
    Box(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .clip(RoundedCornerShape(50))
            .background(if (checked) com.saveforlater.app.ui.theme.NeoPalette.Green else c.surfaceMuted)
            .border(c.borderWidth, c.border, RoundedCornerShape(50))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = thumbX)
                .size(thumb)
                .clip(RoundedCornerShape(50))
                .background(Color.White)
                // The outline is for the light theme only: on dark, the white thumb stands on its own.
                .then(if (c.isDark) Modifier else Modifier.border(1.5.dp, c.border, RoundedCornerShape(50))),
        )
    }
}

@Composable
fun NeoProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = Neo.colors.accent,
) {
    val c = Neo.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(RoundedCornerShape(50))
            .background(c.surfaceMuted)
            .border(c.borderWidth, c.border, RoundedCornerShape(50)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(12.dp)
                .background(color),
        )
    }
}

/** Folder-shaped collection tile: coloured tab behind a bordered card. */
@Composable
fun CollectionTile(
    name: String,
    countLabel: String,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    isNew: Boolean = false,
    isPinned: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    contentModifier: Modifier = Modifier,
) {
    val c = Neo.colors
    Box(modifier = modifier) {
        NeoCard(
            onClick = onClick,
            onLongClick = onLongClick,
            contentModifier = contentModifier,
            behindInset = 20.dp,
            behind = {
                Box(
                    Modifier
                        .padding(start = 16.dp)
                        .size(width = 104.dp, height = 40.dp)
                        .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                        .background(color)
                        .then(
                            if (c.isDark) Modifier else Modifier.border(
                                c.borderWidth, c.border,
                                RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                            ),
                        ),
                )
            },
        ) {
            Box {
            Column(Modifier.fillMaxWidth().height(116.dp).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(color)
                            .border(1.5.dp, c.border, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(icon, null, tint = com.saveforlater.app.ui.theme.onCollectionColor(color)) }
                    Text(
                        countLabel,
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp, fontSize = 10.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Normal),
                        color = c.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Box(Modifier.weight(1f))
                Text(
                    name,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // The NEW badge sits in the corner so the count of saves keeps the room beside the icon.
            if (isNew || isPinned) {
                Row(
                    Modifier.align(Alignment.TopEnd).padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isNew) NeoChip(s(R.string.new_badge))
                    if (isPinned) {
                        Icon(Icons.Filled.PushPin, s(R.string.pinned), tint = c.ink, modifier = Modifier.size(16.dp))
                    }
                }
            }
            }
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = Neo.colors.inkMuted,
    )
}

/** Round "play" badge laid over thumbnails of links that point to a video. */
@Composable
fun PlayBadge(modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val c = Neo.colors
    // Opaque on purpose: light = white circle with a black play, dark = the card's text-area color with a white play.
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(if (c.isDark) c.surface else Color.White),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            androidx.compose.material.icons.Icons.Filled.PlayArrow,
            contentDescription = s(R.string.video),
            tint = if (c.isDark) Color.White else Color.Black,
            modifier = Modifier.size(size * 0.6f),
        )
    }
}

/**
 * Stand-in cover for a link with no preview picture: the site's own icon on a white tile, instead of a letter.
 * [size] is the tile's width; the icon inside is a bit smaller.
 */
@Composable
fun SiteCover(faviconUrl: String, modifier: Modifier = Modifier, size: Dp = 64.dp) {
    val c = Neo.colors
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.22f))
            .background(Color.White)
            .border(2.dp, Color(0xFF111111), RoundedCornerShape(size * 0.22f)),
        contentAlignment = Alignment.Center,
    ) {
        coil.compose.AsyncImage(
            model = faviconUrl,
            contentDescription = null,
            modifier = Modifier.size(size * 0.62f),
        )
    }
}
