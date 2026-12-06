package com.saveforlater.app.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.saveforlater.app.R
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.item.ModelPreviewBackground
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.util.s
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * "3D models": open a model, turn it, straighten it, and keep the view you like as its preview. The screens are the
 * app's own (the item page and the viewer, with the same buttons); the model is drawn with a small 3D projection.
 * Same rules as the other guides (docs/GUIDE-ANIMAZIONI.md): 411 x 490, and the view follows the finger: the viewer is
 * as tall as a phone's screen without the status bar, so it moves up and down in the picture. Notes: docs/GUIDE-3D.md.
 */

private const val M_W = 411f
private const val M_H = 490f
private const val M_LOOP = 17000f

/** When each step starts (the last number is the end of the loop). */
private val M_PARTS = floatArrayOf(0f, 7000f, 9450f, M_LOOP)

// Sizes of the viewer's screen: where the clear square begins and ends, and the middle of it.
private const val VIEW_H = 862f
private const val SQUARE_TOP = 199.5f
private const val SQUARE_BOTTOM = 610.5f
private val SQUARE_MIDDLE = Offset(M_W / 2f, 405f)

/** The page of a save: the side of the square picture. */
private const val CARD = 375f

/** How far the viewer is moved up: pairs of time and distance. */
private val M_CAMERA = listOf(
    0f to 0f, 1800f to 0f, 2500f to 150f, 6950f to 150f, 7700f to 332f, 8350f to 332f, 8950f to 150f,
    9450f to 150f, 10150f to 332f, 11550f to 332f, 12450f to 0f, M_LOOP to 0f,
)

private fun cameraAt(t: Float): Float {
    val next = M_CAMERA.indexOfFirst { t <= it.first }
    if (next <= 0) return 0f
    val (fromTime, from) = M_CAMERA[next - 1]
    val (toTime, to) = M_CAMERA[next]
    return from + (to - from) * Ease.transform(seg(t, fromTime, toTime - fromTime))
}

private class Gesture(val from: Offset, val to: Offset, val start: Float, val end: Float)

/** What the finger does. The two buttons at the bottom move with the length of the text, so their places are given. */
private fun gestures(turnX: Float, useX: Float): List<Gesture> {
    val enlarge = Offset(351f, 411f)
    val turn = Offset(turnX, 456f)
    val use = Offset(useX, 456f)
    val close = Offset(44f, 44f)
    return listOf(
        Gesture(enlarge, enlarge, 1300f, 1550f),
        Gesture(Offset(140f, 262f), Offset(290f, 250f), 3000f, 4300f),
        Gesture(turn, turn, 8000f, 8250f),
        Gesture(use, use, 10400f, 10650f),
        Gesture(close, close, 12800f, 13050f),
    )
}

// The two-finger zoom is shown by two contact circles only.
private const val ZOOM_AT = 5700f
private const val ZOOM_FOR = 1000f

private const val VIEWER_IN = 1450f
private const val VIEWER_OUT = 13000f
private const val SAVED_AT = 10500f
private const val SAVED_UNTIL = 12500f
private const val ROLL_AT = 8550f
private const val DRAG_AT = 3000f
private const val DRAG_FOR = 1300f
private const val NEW_PICTURE_AT = 13150f

// How the model is seen: before anything is done, and in the picture the user keeps.
private const val START_YAW = 25f
private const val KEPT_YAW = 55f
private const val LYING = 90f
private const val KEPT_ZOOM = 1.15f
private const val PITCH = 20f

private fun yawAt(t: Float) = START_YAW + (KEPT_YAW - START_YAW) * Ease.transform(seg(t, DRAG_AT, DRAG_FOR))
private fun rollAt(t: Float) = LYING * (1f - Ease.transform(seg(t, ROLL_AT, 500f)))
private fun zoomAt(t: Float) = 1f + (KEPT_ZOOM - 1f) * Ease.transform(seg(t, ZOOM_AT, ZOOM_FOR))

private fun gestureFinger(gestures: List<Gesture>, t: Float): Triple<Offset, Float, Boolean> {
    val g = gestures.firstOrNull { t > it.start - 700f && t < it.end + 550f } ?: return Triple(Offset(M_W, M_H + 200f), 0f, false)
    val away = Offset(110f, 230f)
    return when {
        t < g.start -> {
            val near = Ease.transform(seg(t, g.start - 700f, 580f))
            Triple(lerp(g.from + away, g.from, near), (near * 2f).coerceIn(0f, 1f), false)
        }
        t < g.end -> Triple(lerp(g.from, g.to, Ease.transform(seg(t, g.start, g.end - g.start))), 1f, true)
        else -> {
            val near = 1f - Ease.transform(seg(t, g.end + 30f, 270f))
            Triple(lerp(g.to + away, g.to, near), (near * 2f).coerceIn(0f, 1f), false)
        }
    }
}

private val M_NAMES = listOf(R.string.models_guide_open_name, R.string.models_guide_turn_name, R.string.models_guide_preview_name)
private val M_LINES = listOf(R.string.models_guide_open, R.string.models_guide_turn, R.string.models_guide_preview)

@Composable
fun Models3dAnimation(modifier: Modifier = Modifier) {
    val c = Neo.colors
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = withFrameMillis { it }
        while (true) {
            withFrameMillis { now ->
                clock.floatValue = (clock.floatValue + (now - last).coerceIn(0L, 100L)) % M_LOOP
                last = now
            }
        }
    }
    val part by remember { derivedStateOf { M_PARTS.indexOfLast { clock.floatValue >= it }.coerceIn(0, 2) } }
    val frame = RoundedCornerShape(20.dp)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val sc = maxWidth.value / M_W
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(Dp(M_H * sc))
                    .neoSurface(fill = c.background, shape = frame, shadowOffset = Dp.Hairline, borderWidth = 2.dp)
                    .clip(frame),
            ) {
                // The picture keeps its proportions whatever text size the phone uses.
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, 1f)) {
                    Box(
                        Modifier
                            .wrapContentSize(Alignment.TopStart, unbounded = true)
                            .size(M_W.dp, M_H.dp)
                            .graphicsLayer {
                                scaleX = sc
                                scaleY = sc
                                transformOrigin = TransformOrigin(0f, 0f)
                                // A short dip to nothing where the loop starts again.
                                val t = clock.floatValue
                                alpha = min(seg(t, 0f, 300f), 1f - seg(t, M_LOOP - 300f, 300f))
                            }
                            .background(c.background),
                    ) {
                        // The same widths the app's own buttons take: they stand together in the middle.
                        val textWidth = rememberTextMeasurer()
                            .measure(s(R.string.model_use_preview), MaterialTheme.typography.labelLarge).size.width / density
                        val left = (M_W - (52f + 14f + 76f + textWidth)) / 2f
                        val gestures = remember(left) { gestures(turnX = left + 24f, useX = left + 66f + (72f + textWidth) / 2f) }
                        ItemScene(clock)
                        ViewerScene(clock)
                        ZoomTouches(clock)
                        TouchingFinger3d(gestures, clock)
                        // The picture is not a control: swallow taps so the buttons in it do not react.
                        Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                    }
                }
            }
        }
        // Numbered blocks like the other guides'; they are also buttons, and the one being shown is yellow.
        M_LINES.forEachIndexed { i, line ->
            val chosen = i == part
            val ink = if (chosen) c.onAccent else c.ink
            NeoCard(
                modifier = Modifier.fillMaxWidth(),
                fill = if (chosen) c.accent else c.surface,
                shape = RoundedCornerShape(14.dp),
                borderWidth = 1.5.dp,
                onClick = { clock.floatValue = M_PARTS[i] },
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("${i + 1}", style = MaterialTheme.typography.headlineMedium, color = ink)
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(s(M_NAMES[i])) }
                            append(": ")
                            append(s(line))
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = ink,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- the save's page

@Composable
private fun ItemScene(clock: FloatState) {
    // The preview picture: first as the app made it, then the view the user kept.
    Box(Modifier.offset(16.dp, 76.dp)) {
        NeoCard(Modifier.size((CARD + 4f).dp), shape = RoundedCornerShape(24.dp)) {
            Box(Modifier.fillMaxSize().background(ModelPreviewBackground)) {
                Canvas(
                    Modifier.fillMaxSize().graphicsLayer { alpha = 1f - Ease.transform(seg(clock.floatValue, NEW_PICTURE_AT, 500f)) },
                ) { drawModel(START_YAW, LYING, 1f, center, size.width) }
                Canvas(
                    Modifier.fillMaxSize().graphicsLayer { alpha = Ease.transform(seg(clock.floatValue, NEW_PICTURE_AT, 500f)) },
                ) { drawModel(KEPT_YAW, 0f, KEPT_ZOOM, center, size.width) }
                NeoIconButton(
                    Icons.Outlined.Fullscreen,
                    null,
                    onClick = {},
                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                )
            }
        }
    }
    // The card with the details starts under the picture.
    Box(Modifier.offset(16.dp, 475.dp)) { NeoCard(Modifier.size((CARD + 4f).dp, 200.dp), shape = RoundedCornerShape(28.dp)) {} }
    Box(Modifier.offset(20.dp, 12.dp)) { NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, null, onClick = {}) }
    Box(Modifier.offset(339.dp, 12.dp)) { NeoIconButton(Icons.Outlined.PushPin, null, onClick = {}) }
}

// ---------------------------------------------------------------- the viewer

@Composable
private fun ViewerScene(clock: FloatState) {
    val c = Neo.colors
    val shown by remember { derivedStateOf { viewerAmount(clock.floatValue) > 0f } }
    if (!shown) return
    Box(
        Modifier
            .offset { IntOffset(0, (-cameraAt(clock.floatValue) * density).roundToInt()) }
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .size(M_W.dp, VIEW_H.dp)
            .graphicsLayer { alpha = viewerAmount(clock.floatValue) }
            .background(c.background),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val t = clock.floatValue
            drawModel(yawAt(t), rollAt(t), zoomAt(t), SQUARE_MIDDLE * density, M_W * density)
            // What stays out of the preview picture is shaded, between two lines.
            val top = SQUARE_TOP * density
            val bottom = SQUARE_BOTTOM * density
            val shade = c.ink.copy(alpha = 0.10f)
            drawRect(shade, size = Size(size.width, top))
            drawRect(shade, topLeft = Offset(0f, bottom), size = Size(size.width, size.height - bottom))
            drawLine(c.ink, Offset(0f, top), Offset(size.width, top), 2.dp.toPx())
            drawLine(c.ink, Offset(0f, bottom), Offset(size.width, bottom), 2.dp.toPx())
        }
        Box(Modifier.offset(20.dp, 20.dp)) { NeoIconButton(Icons.Filled.Close, null, onClick = {}) }
        Box(Modifier.offset(339.dp, 20.dp)) { NeoIconButton(Icons.Outlined.CenterFocusStrong, null, onClick = {}) }
        Row(
            // As in the app: 20 from the sides and the bottom, above the phone's navigation bar.
            Modifier.align(Alignment.BottomCenter).padding(bottom = 44.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NeoIconButton(Icons.Outlined.Rotate90DegreesCw, null, onClick = {})
            val saved by remember { derivedStateOf { clock.floatValue >= SAVED_AT && clock.floatValue < SAVED_UNTIL } }
            NeoButton(onClick = {}) {
                Icon(if (saved) Icons.Filled.Check else Icons.Outlined.PhotoCamera, null)
                Spacer(Modifier.width(8.dp))
                Text(s(if (saved) R.string.model_preview_saved else R.string.model_use_preview), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private fun viewerAmount(t: Float) = min(seg(t, VIEWER_IN, 300f), 1f - seg(t, VIEWER_OUT, 300f))

/** The two fingers that bring the model closer: shown as two contact circles. */
@Composable
private fun ZoomTouches(clock: FloatState) {
    for (side in listOf(-1f, 1f)) {
        Box(
            Modifier
                .offset {
                    val spread = 28f + 52f * Ease.transform(seg(clock.floatValue, ZOOM_AT, ZOOM_FOR))
                    IntOffset(((205.5f + side * spread - 26f) * density).roundToInt(), ((SQUARE_MIDDLE.y - 150f - side * spread * 0.45f - 26f) * density).roundToInt())
                }
                .size(52.dp)
                .graphicsLayer {
                    val t = clock.floatValue
                    alpha = min(seg(t, ZOOM_AT - 200f, 200f), 1f - seg(t, ZOOM_AT + ZOOM_FOR + 100f, 250f))
                }
                .background(Color.White.copy(alpha = 0.4f), CircleShape)
                .border(2.dp, Color(0xFF111111).copy(alpha = 0.55f), CircleShape),
        )
    }
}

@Composable
private fun TouchingFinger3d(gestures: List<Gesture>, clock: FloatState) {
    // Order from the top: finger, contact circle, page.
    Box(
        Modifier
            .offset {
                val p = gestureFinger(gestures, clock.floatValue).first
                IntOffset(((p.x - 26f) * density).roundToInt(), ((p.y - 26f) * density).roundToInt())
            }
            .size(52.dp)
            .graphicsLayer { val (_, shown, pressed) = gestureFinger(gestures, clock.floatValue); alpha = if (pressed) shown else 0f }
            .background(Color.White.copy(alpha = 0.4f), CircleShape)
            .border(2.dp, Color(0xFF111111).copy(alpha = 0.55f), CircleShape),
    )
    Finger(
        Modifier
            .offset {
                val p = gestureFinger(gestures, clock.floatValue).first
                IntOffset(((p.x - 39f) * density).roundToInt(), ((p.y - 12f) * density).roundToInt())
            }
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .size(78.dp, 170.dp)
            .graphicsLayer {
                val (_, shown, pressed) = gestureFinger(gestures, clock.floatValue)
                transformOrigin = TransformOrigin(39f / 78f, 12f / 170f)
                rotationZ = -20f
                scaleX = if (pressed) 0.93f else 1f
                scaleY = if (pressed) 0.93f else 1f
                alpha = shown
            },
    )
}

// ---------------------------------------------------------------- the model

private class Vec(val x: Float, val y: Float, val z: Float)

/** One flat face with the direction it looks to, its colour and the marks drawn on it (eyes, mouth). */
private class Face(val normal: Vec, val corners: List<Vec>, val color: Color, val marks: List<Pair<List<Vec>, Color>> = emptyList())

private fun quad(x0: Float, x1: Float, y0: Float, y1: Float, z: Float) = listOf(Vec(x0, y0, z), Vec(x1, y0, z), Vec(x1, y1, z), Vec(x0, y1, z))

private fun box(x0: Float, x1: Float, y0: Float, y1: Float, z0: Float, z1: Float, color: Color, marks: List<Pair<List<Vec>, Color>> = emptyList()): List<Face> = listOf(
    Face(Vec(0f, 0f, 1f), quad(x0, x1, y0, y1, z1), color, marks),
    Face(Vec(0f, 0f, -1f), quad(x0, x1, y0, y1, z0), color),
    Face(Vec(1f, 0f, 0f), listOf(Vec(x1, y0, z0), Vec(x1, y0, z1), Vec(x1, y1, z1), Vec(x1, y1, z0)), color),
    Face(Vec(-1f, 0f, 0f), listOf(Vec(x0, y0, z0), Vec(x0, y0, z1), Vec(x0, y1, z1), Vec(x0, y1, z0)), color),
    Face(Vec(0f, 1f, 0f), listOf(Vec(x0, y1, z0), Vec(x1, y1, z0), Vec(x1, y1, z1), Vec(x0, y1, z1)), color),
    Face(Vec(0f, -1f, 0f), listOf(Vec(x0, y0, z0), Vec(x1, y0, z0), Vec(x1, y0, z1), Vec(x0, y0, z1)), color),
)

/** A little figure of blocks: a body, an arm, a head with a face, and a pointed hat. */
private val FIGURE: List<Face> = run {
    val blue = Color(0xFF4A86D8)
    val skin = Color(0xFFF3BC80)
    val gold = Color(0xFFFFD166)
    val dark = Color(0xFF1E1E1E)
    val face = listOf(
        quad(-0.30f, -0.14f, 0.85f, 1.00f, 0.551f) to dark,
        quad(0.14f, 0.30f, 0.85f, 1.00f, 0.551f) to dark,
        quad(-0.25f, 0.25f, 0.50f, 0.62f, 0.551f) to Color(0xFFC62828),
    )
    val apex = Vec(0f, 2.2f, 0f)
    fun roof(normal: Vec, a: Vec, b: Vec) = Face(normal, listOf(a, b, apex), gold)
    box(-0.35f, 0.35f, -1.2f, 0.3f, -0.35f, 0.35f, blue) +
        box(0.35f, 1.3f, -0.05f, 0.25f, -0.18f, 0.18f, blue) +
        box(-0.55f, 0.55f, 0.3f, 1.4f, -0.55f, 0.55f, skin, face) +
        listOf(
            roof(Vec(0f, 0.62f, 0.8f), Vec(-0.62f, 1.4f, 0.62f), Vec(0.62f, 1.4f, 0.62f)),
            roof(Vec(0f, 0.62f, -0.8f), Vec(-0.62f, 1.4f, -0.62f), Vec(0.62f, 1.4f, -0.62f)),
            roof(Vec(0.8f, 0.62f, 0f), Vec(0.62f, 1.4f, -0.62f), Vec(0.62f, 1.4f, 0.62f)),
            roof(Vec(-0.8f, 0.62f, 0f), Vec(-0.62f, 1.4f, -0.62f), Vec(-0.62f, 1.4f, 0.62f)),
        )
}

private val LIGHT = run {
    val n = kotlin.math.sqrt(0.4f * 0.4f + 0.8f * 0.8f + 1f)
    Vec(0.4f / n, 0.8f / n, 1f / n)
}

/**
 * The figure seen from the side given by [yaw], with the camera [PITCH] degrees above it, after being turned by [roll]
 * on the screen's axis, around [middle]. Its size goes with [side], the side of the square it is seen in, and [zoom].
 */
private fun DrawScope.drawModel(yaw: Float, roll: Float, zoom: Float, middle: Offset, side: Float) {
    val k = side * 0.165f * zoom
    val r = Math.toRadians(roll.toDouble()).let { cos(it).toFloat() to sin(it).toFloat() }
    val a = Math.toRadians(yaw.toDouble()).let { cos(it).toFloat() to sin(it).toFloat() }
    val p = Math.toRadians(PITCH.toDouble()).let { cos(it).toFloat() to sin(it).toFloat() }

    fun turn(v: Vec): Vec {
        val rx = v.x * r.first - v.y * r.second
        val ry = v.x * r.second + v.y * r.first
        val ax = rx * a.first + v.z * a.second
        val az = -rx * a.second + v.z * a.first
        return Vec(ax, ry * p.first - az * p.second, ry * p.second + az * p.first)
    }

    fun turnPoint(v: Vec) = turn(Vec(v.x, v.y - 0.5f, v.z))
    fun screen(v: Vec) = Offset(middle.x + v.x * k, middle.y - v.y * k)

    FIGURE
        .map { face -> face to face.corners.map(::turnPoint) }
        .filter { (face, _) -> turn(face.normal).z > 0.01f }
        .sortedBy { (_, corners) -> corners.sumOf { it.z.toDouble() } }
        .forEach { (face, corners) ->
            val n = turn(face.normal)
            val shade = 0.55f + 0.45f * (n.x * LIGHT.x + n.y * LIGHT.y + n.z * LIGHT.z).coerceAtLeast(0f)
            fun lit(c: Color) = Color(c.red * shade, c.green * shade, c.blue * shade)
            fun path(points: List<Vec>) = Path().apply {
                points.forEachIndexed { i, v -> screen(v).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
                close()
            }
            val outline = path(corners)
            drawPath(outline, lit(face.color))
            drawPath(outline, lit(face.color), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f))
            face.marks.forEach { (points, color) -> drawPath(path(points.map(::turnPoint)), lit(color)) }
        }
}
