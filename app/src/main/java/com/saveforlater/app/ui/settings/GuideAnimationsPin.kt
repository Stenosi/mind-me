package com.saveforlater.app.ui.settings

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Train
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saveforlater.app.R
import com.saveforlater.app.data.CollectionEntity
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoChip
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.PinNotch
import com.saveforlater.app.ui.components.SectionLabel
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.item.ActionRow
import com.saveforlater.app.ui.item.AddTagChip
import com.saveforlater.app.ui.item.CollectionChip
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.util.s
import java.text.DateFormat
import java.util.Date
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Pin guide: two ways to pin a save, the quick menu and the pin on the save's own page. Built like the quick menu guide
 * (see GuideAnimations.kt) and from the same reference prototype style (docs/GUIDE-ANIMATIONS rules).
 */

private const val PIN_LOOP_MS = 14500f
private const val PIN_W = 411f
private const val PIN_H = 740f
/**
 * The picture shows only this band of the screen, with the proportions every guide has (411 x 490): the same 21 of margin
 * above the buttons and below the last cards as at the sides.
 */
private const val PIN_CROP_TOP = 32f
private const val PIN_VIEW_H = 490f

private val Over = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
private val BurstEase = CubicBezierEasing(0.34f, 1.7f, 0.5f, 1f)
private val SpringEase = CubicBezierEasing(0.34f, 1.8f, 0.5f, 1f)
private val ReorderEase = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f)

private fun ease(x: Float) = Ease.transform(x)
private fun pslot(s: Int) = Offset(if (s % 2 == 0) 21f else 214f, 117f + 194f * (s / 2))

/** Cards: 0 mountain, 1 travel (opened later), 2 food (pinned from the quick menu), 3 train. Each list says which card sits in each slot. */
private const val FOOD = 2
private const val TRAVEL = 1
private val SLOTS0 = intArrayOf(0, 1, 2, 3)
private val SLOTS1 = intArrayOf(2, 0, 1, 3) // food pinned: food first, mountain second, travel third
private val SLOTS2 = intArrayOf(1, 2, 0, 3) // travel pinned: travel first, food second, mountain third
private fun slotIn(order: IntArray, card: Int) = order.indexOf(card)

internal class DemoSave(val title: Int, val site: String, val color: Color, val icon: androidx.compose.ui.graphics.vector.ImageVector, val isNew: Boolean)

private val SAVES = listOf(
    DemoSave(R.string.demo_save_mountain, "hikingnotes.example", NeoPalette.Collection[1], Icons.Outlined.Landscape, true),
    DemoSave(R.string.demo_save_trip, "tripnotes.example", NeoPalette.Collection[5], Icons.Outlined.Luggage, true),
    DemoSave(R.string.demo_save_food, "foodguide.example", Color(0xFFC0DD97), Icons.Outlined.Restaurant, false),
    DemoSave(R.string.demo_save_train, "railhelp.example", NeoPalette.Collection[6], Icons.Outlined.Train, true),
)

private val FOOD_CENTER = pslot(slotIn(SLOTS0, FOOD)) + Offset(83f, 93f)
private val PIN_SPOTS = List(5) { i ->
    val a = Math.toRadians((i - 2) * 44.0)
    FOOD_CENTER + Offset((cos(a) * 112.0).toFloat(), (sin(a) * 112.0).toFloat())
}
private val TRAVEL_SLOT_AFTER_FIRST = pslot(slotIn(SLOTS1, TRAVEL))
private val P_START = Offset(380f, 505f)
private val P_TOUCH_FOOD = FOOD_CENTER + Offset(-30f, 14f)
private val P_TOUCH_TRAVEL = TRAVEL_SLOT_AFTER_FIRST + Offset(75f, 60f)
private val P_PIN_BUTTON = Offset(364f, 79f)
private val P_BACK = Offset(47f, 79f)

private class Way(val t: Float, val p: Offset, val a: Float)

private val WAYS = listOf(
    Way(100f, P_START, 0f), Way(250f, P_START, 1f), Way(1050f, P_TOUCH_FOOD, 1f), Way(2500f, P_TOUCH_FOOD, 1f),
    Way(3300f, PIN_SPOTS[2], 1f), Way(4300f, PIN_SPOTS[2], 1f), Way(4600f, PIN_SPOTS[2] + Offset(10f, 60f), 0f),
    Way(6100f, P_START, 0f), Way(6250f, P_START, 1f), Way(7000f, P_TOUCH_TRAVEL, 1f), Way(7300f, P_TOUCH_TRAVEL, 1f),
    Way(8100f, P_PIN_BUTTON, 1f), Way(8700f, P_PIN_BUTTON, 1f), Way(9300f, P_BACK, 1f), Way(9800f, P_BACK, 1f),
    Way(10200f, P_BACK + Offset(10f, 60f), 0f),
)

/** Finger position and opacity at [t]. */
private fun fingerNow(t: Float): Pair<Offset, Float> {
    if (t <= WAYS.first().t) return WAYS.first().p to WAYS.first().a
    for (k in 1 until WAYS.size) {
        if (t <= WAYS[k].t) {
            val a = WAYS[k - 1]
            val b = WAYS[k]
            val e = ease(seg(t, a.t, b.t - a.t))
            return lerp(a.p, b.p, e) to (a.a + (b.a - a.a) * e)
        }
    }
    return WAYS.last().p to WAYS.last().a
}

private val PRESSES = listOf(1150f to 4300f, 7050f to 7250f, 8400f to 8600f, 9500f to 9700f)
private fun pressNow(t: Float): Float = PRESSES.sumOf { (seg(t, it.first, 150f) - seg(t, it.second, 150f)).toDouble() }.toFloat().coerceIn(0f, 1f)

/** A save as shown in a collection's grid, from the app's own pieces (card, NEW chip, pin notch). */
@Composable
internal fun DemoSaveCard(
    save: DemoSave,
    isNew: Boolean,
    pinned: Boolean,
    modifier: Modifier = Modifier,
    /** A drawing that fills the top of the card, in place of the colour and the icon. */
    picture: (@Composable () -> Unit)? = null,
) {
    val c = Neo.colors
    NeoCard(modifier = modifier.width(170.dp).height(186.dp)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(100.dp).background(save.color), contentAlignment = Alignment.Center) {
                if (picture != null) picture() else Icon(save.icon, null, tint = Color(0xFF111111), modifier = Modifier.size(48.dp))
                if (isNew) {
                    NeoChip(
                        s(R.string.new_badge),
                        fill = c.ink,
                        contentColor = c.background,
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp).rotate(-8f),
                    )
                }
                if (pinned) PinNotch(Modifier.align(Alignment.TopEnd))
            }
            Column(Modifier.weight(1f).padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Text(s(save.title), style = MaterialTheme.typography.titleMedium, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(14.dp).clip(CircleShape).background(c.surfaceMuted))
                    Text(save.site, style = MaterialTheme.typography.bodyMedium, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** The page of a save, with its pin button top right. */
@Composable
private fun DemoSavePage(pinned: Boolean) {
    val c = Neo.colors
    val save = SAVES[TRAVEL]
    Column(Modifier.fillMaxSize().background(c.background)) {
        Box(Modifier.fillMaxWidth().height(260.dp).background(c.accent)) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(112.dp)
                    .neoSurface(fill = Color.White, shape = RoundedCornerShape(30.dp), shadowOffset = Dp.Hairline, borderWidth = 2.5.dp),
                contentAlignment = Alignment.Center,
            ) { Icon(save.icon, null, tint = Color(0xFF111111), modifier = Modifier.size(56.dp)) }
            Row(Modifier.fillMaxWidth().padding(start = 21.dp, end = 17.dp, top = 53.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, null, onClick = {})
                NeoIconButton(if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, null, onClick = {})
            }
        }
        NeoCard(
            modifier = Modifier.padding(horizontal = 16.dp).offset(y = (-40).dp).fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(save.site, style = MaterialTheme.typography.labelLarge, color = c.ink)
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(s(save.title), style = MaterialTheme.typography.headlineMedium, color = c.ink, modifier = Modifier.weight(1f))
                    NeoIconButton(Icons.Filled.Edit, null, onClick = {})
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CollectionChip(
                        CollectionEntity(
                            id = "demo", name = s(R.string.demo_travel), color = NeoPalette.Orange.toArgb(), icon = "flight",
                            parentId = null, isPinned = false, isPrivate = false, isSystem = false, sortOrder = 0, createdAt = 0, updatedAt = 0,
                        ),
                    )
                    Text(
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(1768210200000L)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.inkMuted,
                    )
                }
                NeoButton(onClick = {}, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(s(R.string.open_link), style = MaterialTheme.typography.titleLarge)
                        Text(
                            "www.${save.site}/packing-list",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF111111)), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                ActionRow(onShare = {}, onMove = {}, onDelete = {})
                SectionLabel(s(R.string.tags))
                AddTagChip(onClick = {})
            }
        }
    }
}

@Composable
fun PinSaveAnimation(modifier: Modifier = Modifier) {
    val c = Neo.colors
    val loop = rememberInfiniteTransition(label = "pinGuideLoop")
    val clock: State<Float> = loop.animateFloat(
        initialValue = 0f,
        targetValue = PIN_LOOP_MS,
        animationSpec = infiniteRepeatable(tween(PIN_LOOP_MS.toInt(), easing = LinearEasing), RepeatMode.Restart),
        label = "pinGuideClock",
    )
    val foodPinned by remember { derivedStateOf { clock.value >= 5000f } }
    val travelPinned by remember { derivedStateOf { clock.value >= 8650f } }
    val travelNew by remember { derivedStateOf { clock.value < 7250f } }
    val pagePinned by remember { derivedStateOf { clock.value >= 8500f } }
    val hovered by remember { derivedStateOf { clock.value in 3300f..4710f } }
    val pinLabel = s(R.string.pin).uppercase()
    val frame = RoundedCornerShape(20.dp)
    val bubbleIcons = listOf(Icons.AutoMirrored.Outlined.OpenInNew, Icons.AutoMirrored.Outlined.DriveFileMove, Icons.Outlined.PushPin, Icons.Outlined.Share, Icons.Outlined.DeleteOutline)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val sc = maxWidth.value / PIN_W
        Box(
            Modifier
                .fillMaxWidth()
                .height(Dp(PIN_VIEW_H * sc))
                .neoSurface(fill = c.background, shape = frame, shadowOffset = Dp.Hairline, borderWidth = 2.dp)
                .clip(frame),
        ) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(PIN_W.dp, PIN_H.dp)
                    .graphicsLayer {
                        val t = clock.value
                        scaleX = sc
                        scaleY = sc
                        transformOrigin = TransformOrigin(0f, 0f)
                        translationY = -PIN_CROP_TOP * sc * density
                        alpha = seg(t, 0f, 300f) * (1f - seg(t, PIN_LOOP_MS - 400f, 400f))
                    },
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val t = clock.value
                            val z = 1f + 0.35f * (ease(seg(t, 1150f, 800f)) - ease(seg(t, 4300f, 800f)))
                            val f = fingerNow((t - 100f).coerceIn(0f, 4300f)).first
                            val tx = (PIN_W / 2f - z * f.x).coerceIn(PIN_W * (1f - z), 0f)
                            // Zoomed in, the view may reach a little lower, so that the lowest button of the quick menu is whole.
                            val bottom = PIN_CROP_TOP + PIN_VIEW_H + 40f * ((z - 1f) / 0.35f)
                            val ty = (PIN_CROP_TOP + PIN_VIEW_H / 2f - z * f.y).coerceIn(PIN_CROP_TOP + PIN_VIEW_H - z * bottom, PIN_CROP_TOP * (1f - z))
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = z
                            scaleY = z
                            translationX = tx * density
                            translationY = ty * density
                        },
                ) {
                    // The collection screen: top bar, title and the grid of saves.
                    Box(Modifier.offset(21.dp, 53.dp)) { NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, null, onClick = {}) }
                    Box(Modifier.offset(338.dp, 53.dp)) { NeoIconButton(Icons.Filled.MoreVert, null, onClick = {}) }
                    Text(
                        s(R.string.demo_travel),
                        style = MaterialTheme.typography.titleLarge,
                        color = c.ink,
                        modifier = Modifier.fillMaxWidth().offset(y = 60.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    SAVES.forEachIndexed { index, save ->
                        DemoSaveCard(
                            save = save,
                            isNew = if (index == TRAVEL) travelNew else save.isNew,
                            pinned = (index == FOOD && foodPinned) || (index == TRAVEL && travelPinned),
                            modifier = Modifier
                                .offset {
                                    val t = clock.value
                                    val p0 = pslot(slotIn(SLOTS0, index))
                                    val p1 = pslot(slotIn(SLOTS1, index))
                                    val p2 = pslot(slotIn(SLOTS2, index))
                                    val r1 = ReorderEase.transform(seg(t, 5000f, 550f))
                                    val r2 = ReorderEase.transform(seg(t, 10400f, 550f))
                                    val p = lerp(lerp(p0, p1, r1), p2, r2)
                                    IntOffset((p.x * density).roundToInt(), (p.y * density).roundToInt())
                                }
                                .graphicsLayer {
                                    val t = clock.value
                                    alpha = if (index == FOOD && t >= 1410f && t < 5000f) 0f else 1f
                                },
                        )
                    }

                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val t = clock.value
                                alpha = 0.62f * seg(t, 1410f, 220f) * (1f - seg(t, 4460f, 260f))
                            }
                            .background(Color.Black),
                    )

                    // Lifted copy of the food card.
                    val lifted = SAVES[FOOD]
                    DemoSaveCard(
                        save = lifted,
                        isNew = false,
                        pinned = false,
                        modifier = Modifier
                            .offset {
                                val p = pslot(slotIn(SLOTS0, FOOD))
                                IntOffset((p.x * density).roundToInt(), (p.y * density).roundToInt())
                            }
                            .graphicsLayer {
                                val t = clock.value
                                val lift = SpringEase.transform(seg(t, 1410f, 600f)) * (1f - ease(seg(t, 4460f, 350f)))
                                alpha = if (t >= 1410f && t < 5000f) 1f else 0f
                                transformOrigin = TransformOrigin(83f / 170f, 93f / 186f)
                                scaleX = 1f + 0.05f * lift
                                scaleY = 1f + 0.05f * lift
                                rotationZ = 2.5f * lift
                            },
                    )

                    bubbleIcons.forEachIndexed { i, icon ->
                        val fill = if (i == 2 && hovered) c.accent else Color.White
                        Box(
                            Modifier
                                .offset {
                                    val t = clock.value
                                    val burst = BurstEase.transform(seg(t, 1410f + 35f * i, 500f)) * (1f - ease(seg(t, 4460f + 30f * (4 - i), 250f)))
                                    val p = lerp(FOOD_CENTER, PIN_SPOTS[i], burst)
                                    IntOffset(((p.x - 28f) * density).roundToInt(), ((p.y - 28f) * density).roundToInt())
                                }
                                .size(56.dp)
                                .graphicsLayer {
                                    val t = clock.value
                                    val burst = BurstEase.transform(seg(t, 1410f + 35f * i, 500f)) * (1f - ease(seg(t, 4460f + 30f * (4 - i), 250f)))
                                    val choose = seg(t, 4300f, 150f)
                                    val hover = if (i == 2) 1f + 0.25f * Over.transform(seg(t, 3300f, 300f)) + 0.10f * choose else 1f
                                    val s = (burst * hover).coerceAtLeast(0f)
                                    scaleX = s
                                    scaleY = s
                                    alpha = if (i == 2) 1f else 1f - 0.6f * choose
                                }
                                .neoSurface(fill = fill, shape = CircleShape, shadowOffset = minOf(c.shadowOffset, 3.dp), borderWidth = 2.dp, borderColor = Color(0xFF111111)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(icon, null, tint = Color(0xFF111111), modifier = Modifier.size(26.dp)) }
                    }

                    Text(
                        pinLabel,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 38.sp,
                            shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 4f), 10f),
                        ),
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier
                            .offset { IntOffset(((PIN_SPOTS[2].x + 38f) * density).roundToInt(), ((PIN_SPOTS[2].y - 28f) * density).roundToInt()) }
                            .graphicsLayer {
                                val t = clock.value
                                alpha = seg(t, 3300f, 150f) * (1f - seg(t, 4460f, 150f))
                            },
                    )

                    // The save's own page slides over the collection and away again.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val t = clock.value
                                val x = if (t < 9700f) PIN_W * (1f - ease(seg(t, 7250f, 350f))) else PIN_W * ease(seg(t, 9700f, 350f))
                                translationX = x * density
                            },
                    ) { DemoSavePage(pinned = pagePinned) }

                    // Order from the top: finger, contact circle, page.
                    Box(
                        Modifier
                            .offset {
                                val p = fingerNow(clock.value).first
                                IntOffset(((p.x - 26f) * density).roundToInt(), ((p.y - 26f) * density).roundToInt())
                            }
                            .size(52.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val p = pressNow(t)
                                scaleX = p
                                scaleY = p
                                alpha = fingerNow(t).second
                            }
                            .background(Color.White.copy(alpha = 0.4f), CircleShape)
                            .border(2.dp, Color(0xFF111111).copy(alpha = 0.55f), CircleShape),
                    )
                    Finger(
                        Modifier
                            .offset {
                                val p = fingerNow(clock.value).first
                                IntOffset(((p.x - 39f) * density).roundToInt(), ((p.y - 12f) * density).roundToInt())
                            }
                            .size(78.dp, 170.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val press = pressNow(t)
                                transformOrigin = TransformOrigin(39f / 78f, 12f / 170f)
                                rotationZ = -20f
                                scaleX = 1f - 0.07f * press
                                scaleY = 1f - 0.07f * press
                                alpha = fingerNow(t).second
                            },
                    )

                    Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                }
            }
        }
    }
}
