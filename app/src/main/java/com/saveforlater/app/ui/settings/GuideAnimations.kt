package com.saveforlater.app.ui.settings

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saveforlater.app.R
import com.saveforlater.app.ui.components.CollectionTile
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.util.plural
import com.saveforlater.app.util.s
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Animated how-to illustrations. They are rebuilt from the real components of the app (tiles, quick menu buttons, colours,
 * font) so that they look like a screen recording, and every number below comes from the reference prototype in
 * docs/guide-animations/menu-rapido.html (rules in docs/GUIDE-ANIMAZIONI.md). One timeline in milliseconds drives
 * everything; the loop restarts it, so nothing has to be reset by hand.
 */

private const val LOOP_MS = 9500f
private const val STAGE_W = 411f
private const val STAGE_H = 490f

internal val Ease = FastOutSlowInEasing
internal val Overshoot = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
internal val Burst = CubicBezierEasing(0.34f, 1.7f, 0.5f, 1f)
internal val LiftSpring = CubicBezierEasing(0.34f, 1.8f, 0.5f, 1f)
internal val Reorder = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f)

internal fun seg(t: Float, start: Float, dur: Float) = ((t - start) / dur).coerceIn(0f, 1f)
private fun slot(s: Int) = Offset(if (s % 2 == 0) 21f else 214f, 40f + 150f * (s / 2))

/** Moments of the story, in ms. */
private const val T_APPEAR = 100f
private const val T_MOVE = 250f
private const val T_PRESS = 1150f
private const val T_OPEN = 1410f
private const val T_SLIDE = 2500f
private const val T_HOVER = 3300f
private const val T_LIFT = 4300f
private const val T_CLOSE = 4460f
private const val T_DONE = 5000f

/** The card the finger works on (third tile) and where every tile ends up once it is pinned. */
private const val TARGET = 2
private val FINAL_SLOT = intArrayOf(1, 2, 0, 3, 4, 5)

private val CARD_CENTER = Offset(83f, 78f)
private val TARGET_CENTER = slot(TARGET) + CARD_CENTER
private val TOUCH = TARGET_CENTER + Offset(-30f, 14f)
private val FINGER_START = Offset(360f, 470f)
private val SPOTS = List(4) { i ->
    val a = Math.toRadians((i - 1.5) * 44.0)
    TARGET_CENTER + Offset((cos(a) * 112.0).toFloat(), (sin(a) * 112.0).toFloat())
}

private fun fingerAt(t: Float): Offset = when {
    t < T_MOVE -> FINGER_START
    t < T_SLIDE -> lerp(FINGER_START, TOUCH, Ease.transform(seg(t, T_MOVE, 800f)))
    t < T_LIFT -> lerp(TOUCH, SPOTS[0], Ease.transform(seg(t, T_SLIDE, 800f)))
    else -> SPOTS[0] + Offset(10f, 60f) * Ease.transform(seg(t, T_LIFT, 300f))
}

private class DemoTile(val name: Int, val color: Color, val icon: androidx.compose.ui.graphics.vector.ImageVector, val saves: Int, val isNew: Boolean)

private val DEMO = listOf(
    DemoTile(R.string.demo_books, NeoPalette.Collection[6], Icons.Outlined.MenuBook, 12, true),
    DemoTile(R.string.demo_travel, NeoPalette.Orange, Icons.Outlined.Flight, 8, false),
    DemoTile(R.string.demo_recipes, NeoPalette.Collection[2], Icons.Outlined.Restaurant, 17, true),
    DemoTile(R.string.demo_sport, NeoPalette.Collection[12], Icons.Outlined.SportsSoccer, 5, false),
    DemoTile(R.string.demo_films, NeoPalette.Collection[13], Icons.Outlined.Movie, 31, true),
    DemoTile(R.string.demo_ideas, NeoPalette.Collection[18], Icons.Outlined.Lightbulb, 22, false),
)

private val BUBBLE_ICONS = listOf(Icons.Outlined.PushPin, Icons.Outlined.Edit, Icons.Outlined.Share, Icons.Outlined.DeleteOutline)

/** The quick menu guide: a finger holds a collection, the buttons open, the finger slides to Pin and lets go. Loops. */
@Composable
fun QuickMenuAnimation(modifier: Modifier = Modifier) {
    val c = Neo.colors
    val loop = rememberInfiniteTransition(label = "guideLoop")
    val clock: State<Float> = loop.animateFloat(
        initialValue = 0f,
        targetValue = LOOP_MS,
        animationSpec = infiniteRepeatable(tween(LOOP_MS.toInt(), easing = LinearEasing), RepeatMode.Restart),
        label = "guideClock",
    )
    // Things that change what is drawn (not just where) are read as small state steps, so the frame itself
    // only moves layers and does not recompose the tiles.
    val pinned by remember { derivedStateOf { clock.value >= T_DONE } }
    val hovered by remember { derivedStateOf { clock.value in T_HOVER..(T_CLOSE + 250f) } }
    val pinLabel = s(R.string.pin).uppercase()
    val frame = RoundedCornerShape(20.dp)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val sc = maxWidth.value / STAGE_W
        Box(
            Modifier
                .fillMaxWidth()
                .height(Dp(STAGE_H * sc))
                .neoSurface(fill = c.background, shape = frame, shadowOffset = Dp.Hairline, borderWidth = 2.dp)
                .clip(frame),
        ) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(STAGE_W.dp, STAGE_H.dp)
                    .graphicsLayer {
                        val t = clock.value
                        scaleX = sc
                        scaleY = sc
                        transformOrigin = TransformOrigin(0f, 0f)
                        alpha = seg(t, 0f, 300f) * (1f - seg(t, LOOP_MS - 400f, 400f))
                    },
            ) {
                // Camera: zooms in when the finger presses, follows it, and zooms out when it lets go.
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val t = clock.value
                            val z = 1f + 0.35f * (Ease.transform(seg(t, T_PRESS, 800f)) - Ease.transform(seg(t, T_LIFT, 800f)))
                            val f = fingerAt((t - 100f).coerceIn(0f, T_LIFT))
                            val tx = (STAGE_W / 2f - z * f.x).coerceIn(STAGE_W * (1f - z), 0f)
                            val ty = (STAGE_H / 2f - z * f.y).coerceIn(STAGE_H * (1f - z), 0f)
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = z
                            scaleY = z
                            translationX = tx * density
                            translationY = ty * density
                        },
                ) {
                    Text(
                        s(R.string.my_collections),
                        style = MaterialTheme.typography.titleLarge,
                        color = c.ink,
                        modifier = Modifier.offset(21.dp, 0.dp),
                    )

                    DEMO.forEachIndexed { index, tile ->
                        CollectionTile(
                            name = s(tile.name),
                            countLabel = plural(R.plurals.saves_short, tile.saves),
                            color = tile.color,
                            icon = tile.icon,
                            isNew = tile.isNew,
                            isPinned = index == TARGET && pinned,
                            modifier = Modifier
                                .width(170.dp)
                                .offset {
                                    val t = clock.value
                                    val p = lerp(slot(index), slot(FINAL_SLOT[index]), Reorder.transform(seg(t, T_DONE, 550f)))
                                    IntOffset((p.x * density).roundToInt(), (p.y * density).roundToInt())
                                }
                                .graphicsLayer {
                                    val t = clock.value
                                    alpha = if (index == TARGET && t >= T_OPEN && t < T_DONE) 0f else 1f
                                },
                        )
                    }

                    // Dimmed screen.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val t = clock.value
                                alpha = 0.62f * seg(t, T_OPEN, 220f) * (1f - seg(t, T_CLOSE, 260f))
                            }
                            .background(Color.Black),
                    )

                    // The lifted copy of the card.
                    val target = DEMO[TARGET]
                    CollectionTile(
                        name = s(target.name),
                        countLabel = plural(R.plurals.saves_short, target.saves),
                        color = target.color,
                        icon = target.icon,
                        isNew = target.isNew,
                        modifier = Modifier
                            .width(170.dp)
                            .offset {
                                val p = slot(TARGET)
                                IntOffset((p.x * density).roundToInt(), (p.y * density).roundToInt())
                            }
                            .graphicsLayer {
                                val t = clock.value
                                val lift = LiftSpring.transform(seg(t, T_OPEN, 600f)) * (1f - Ease.transform(seg(t, T_CLOSE, 350f)))
                                alpha = if (t >= T_OPEN && t < T_DONE) 1f else 0f
                                transformOrigin = TransformOrigin(CARD_CENTER.x / 170f, CARD_CENTER.y / 140f)
                                scaleX = 1f + 0.05f * lift
                                scaleY = 1f + 0.05f * lift
                                rotationZ = 2.5f * lift
                            },
                    )

                    // The round buttons: out of the card's centre with a recoil, back in when it closes.
                    BUBBLE_ICONS.forEachIndexed { i, icon ->
                        val fill = if (i == 0 && hovered) c.accent else Color.White
                        Box(
                            Modifier
                                .offset {
                                    val t = clock.value
                                    val burst = Burst.transform(seg(t, T_OPEN + 35f * i, 500f)) * (1f - Ease.transform(seg(t, T_CLOSE + 30f * (3 - i), 250f)))
                                    val p = lerp(TARGET_CENTER, SPOTS[i], burst)
                                    IntOffset(((p.x - 28f) * density).roundToInt(), ((p.y - 28f) * density).roundToInt())
                                }
                                .size(56.dp)
                                .graphicsLayer {
                                    val t = clock.value
                                    val burst = Burst.transform(seg(t, T_OPEN + 35f * i, 500f)) * (1f - Ease.transform(seg(t, T_CLOSE + 30f * (3 - i), 250f)))
                                    val choose = seg(t, T_LIFT, 150f)
                                    val hover = if (i == 0) 1f + 0.25f * Overshoot.transform(seg(t, T_HOVER, 300f)) + 0.10f * choose else 1f
                                    val s = (burst * hover).coerceAtLeast(0f)
                                    scaleX = s
                                    scaleY = s
                                    alpha = if (i == 0) 1f else 1f - 0.6f * choose
                                }
                                .neoSurface(fill = fill, shape = CircleShape, shadowOffset = minOf(c.shadowOffset, 3.dp), borderWidth = 2.dp, borderColor = Color(0xFF111111)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, null, tint = Color(0xFF111111), modifier = Modifier.size(26.dp))
                        }
                    }

                    // Name of the button under the finger, beside it.
                    Text(
                        pinLabel,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 38.sp,
                            shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 4f), 10f),
                        ),
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier
                            .offset {
                                IntOffset(((SPOTS[0].x + 38f) * density).roundToInt(), ((SPOTS[0].y - 28f) * density).roundToInt())
                            }
                            .graphicsLayer {
                                val t = clock.value
                                alpha = seg(t, T_HOVER, 150f) * (1f - seg(t, T_CLOSE, 150f))
                            },
                    )

                    // Order from the top: finger, contact circle, page.
                    Box(
                        Modifier
                            .offset {
                                val p = fingerAt(clock.value)
                                IntOffset(((p.x - 26f) * density).roundToInt(), ((p.y - 26f) * density).roundToInt())
                            }
                            .size(52.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val p = seg(t, T_PRESS, 150f) - seg(t, T_LIFT, 150f)
                                scaleX = p
                                scaleY = p
                                alpha = 1f - seg(t, T_LIFT, 300f)
                            }
                            .background(Color.White.copy(alpha = 0.4f), CircleShape)
                            .border(2.dp, Color(0xFF111111).copy(alpha = 0.55f), CircleShape),
                    )
                    Finger(
                        Modifier
                            .offset {
                                val p = fingerAt(clock.value)
                                IntOffset(((p.x - 39f) * density).roundToInt(), ((p.y - 12f) * density).roundToInt())
                            }
                            .size(78.dp, 170.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val press = seg(t, T_PRESS, 150f) - seg(t, T_LIFT, 150f)
                                transformOrigin = TransformOrigin(39f / 78f, 12f / 170f)
                                rotationZ = -20f
                                scaleX = 1f - 0.07f * press
                                scaleY = 1f - 0.07f * press
                                alpha = seg(t, T_APPEAR, 150f) * (1f - seg(t, T_LIFT, 300f))
                            },
                    )

                    // The picture is not a control: swallow taps so the tiles do not react to them.
                    Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                }
            }
        }
    }
}

/** The fingertip seen from the user's side: white with a dark outline, a nail and a faint knuckle line, base slightly rounded. */
@Composable
internal fun Finger(modifier: Modifier) {
    Canvas(modifier) {
        val k = size.width / 78f
        scale(k, k, pivot = Offset.Zero) {
            val body = Path().apply {
                moveTo(8f, 156f)
                quadraticTo(8f, 170f, 22f, 170f)
                lineTo(56f, 170f)
                quadraticTo(70f, 170f, 70f, 156f)
                lineTo(70f, 46f)
                cubicTo(70f, 18f, 56f, 6f, 39f, 6f)
                cubicTo(22f, 6f, 8f, 18f, 8f, 46f)
                close()
            }
            val ink = Color(0xFF111111)
            // soft shadow
            drawPath(Path().apply { addPath(body, Offset(0f, 9f)) }, Color.Black.copy(alpha = 0.18f))
            drawPath(body, Color.White)
            drawPath(body, ink, style = Stroke(width = 2.5f))
            val nail = Path().apply {
                moveTo(24f, 28f)
                cubicTo(24f, 20f, 31f, 15f, 39f, 15f)
                cubicTo(47f, 15f, 54f, 20f, 54f, 28f)
                lineTo(54f, 40f)
                cubicTo(54f, 43f, 51f, 45f, 48f, 45f)
                lineTo(30f, 45f)
                cubicTo(27f, 45f, 24f, 43f, 24f, 40f)
                close()
            }
            drawPath(nail, Color(0xFFF1F1F3))
            drawPath(nail, ink, style = Stroke(width = 1.8f))
            val knuckle = Path().apply {
                moveTo(24f, 108f)
                quadraticTo(39f, 113f, 54f, 108f)
            }
            drawPath(knuckle, ink.copy(alpha = 0.35f), style = Stroke(width = 1.5f, cap = StrokeCap.Round))
        }
    }
}
