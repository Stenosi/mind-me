package com.saveforlater.app.ui.settings

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.PushPin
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.saveforlater.app.R
import com.saveforlater.app.data.CollectionEntity
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.NeoShapeSheet
import com.saveforlater.app.ui.components.NeoTextField
import com.saveforlater.app.ui.components.SectionLabel
import com.saveforlater.app.ui.components.TagLabel
import com.saveforlater.app.ui.components.neoSurface
import com.saveforlater.app.ui.item.ActionRow
import com.saveforlater.app.ui.item.AddTagChip
import com.saveforlater.app.ui.item.CollectionChip
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.util.s
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

/*
 * Tags and notes guide: on a save's page, add a tag that exists, create a new one, then write a note. Every element has
 * a fixed place (widths of the tags are measured from their text), so the finger touches exactly what changes.
 * Same rules as the other guides (docs/GUIDE-ANIMAZIONI.md): 411 x 490, and the view follows the finger.
 */

private const val TG_LOOP_MS = 15200f
private const val TG_W = 411f
private const val TG_H = 850f
private const val TG_VIEW_H = 490f
private const val TG_TOP = 32f

private const val LEFT = 37f
private const val INNER = 333f
private const val Y_TAGS = 592f
private const val Y_NOTES = 670f
/** How much lower the notes sit when "Add" does not fit beside the two tags and wraps, as it does in the app. */
private const val WRAP_SHIFT = 42f
private const val TG_SHEET_TOP = 420f
private const val TG_SHEET_H = TG_H - TG_SHEET_TOP + 40f

private class TWay(val t: Float, val p: Offset, val a: Float)

private class TShot(val t: Float, val zoom: Float, val x: Float, val y: Float)

private val TG_CAMERA = listOf(
    TShot(0f, 1f, 205f, 277f), TShot(800f, 1f, 205f, 277f), TShot(1800f, 1f, 205f, 555f), TShot(6500f, 1f, 205f, 555f),
    TShot(7100f, 1.2f, 150f, 600f), TShot(8100f, 1.2f, 150f, 600f), TShot(8700f, 1f, 205f, 555f), TShot(10600f, 1f, 205f, 555f),
    TShot(11300f, 1.3f, 160f, 720f), TShot(13500f, 1.3f, 160f, 720f), TShot(14200f, 1f, 205f, 555f),
)

/** Taps: Add, an existing tag, Add again, the field, Create, the notes. */
private val TG_PRESSES = listOf(
    2000f to 2150f, 3500f to 3650f, 5150f to 5300f, 6450f to 6600f, 8900f to 9050f, 10600f to 10750f,
)

/** The finger's path, from the places of the things it touches. */
private fun tagWays(add1: Offset, existing: Offset, add2: Offset, shift: Float): List<TWay> {
    val start = Offset(370f, 500f)
    val field = Offset(205f, TG_SHEET_TOP + 216f)
    val create = Offset(205f, TG_SHEET_TOP + 284f)
    val notes = Offset(250f, 738f + shift)
    return listOf(
        TWay(100f, start, 0f), TWay(300f, start, 1f), TWay(800f, start, 1f), TWay(1900f, add1, 1f), TWay(2200f, add1, 1f),
        TWay(3400f, existing, 1f), TWay(4300f, existing, 1f), TWay(5100f, add2, 1f), TWay(5350f, add2, 1f),
        TWay(6350f, field, 1f), TWay(6650f, field, 1f), TWay(8100f, Offset(300f, 720f), 1f), TWay(8800f, create, 1f),
        TWay(9700f, create, 1f), TWay(10500f, notes, 1f), TWay(10800f, notes, 1f), TWay(11400f, Offset(385f, 810f), 0f),
    )
}

/** Finger position and opacity at [t]. */
private fun tagFinger(ways: List<TWay>, t: Float): Pair<Offset, Float> {
    if (t <= ways.first().t) return ways.first().p to ways.first().a
    for (k in 1 until ways.size) {
        if (t <= ways[k].t) {
            val a = ways[k - 1]
            val b = ways[k]
            val e = Ease.transform(seg(t, a.t, b.t - a.t))
            return lerp(a.p, b.p, e) to (a.a + (b.a - a.a) * e)
        }
    }
    return ways.last().p to ways.last().a
}

private fun tagPress(t: Float): Float =
    TG_PRESSES.sumOf { (seg(t, it.first, 150f) - seg(t, it.second, 150f)).toDouble() }.toFloat().coerceIn(0f, 1f)

/** Zoom and looked-at point at [t]; once the second tag is in, the view follows the notes down by [shift]. */
private fun tagShot(t: Float, shift: Float): Pair<Float, Offset> {
    val (zoom, look) = baseShot(t)
    return zoom to look + Offset(0f, shift * Ease.transform(seg(t, 9350f, 800f)))
}

private fun baseShot(t: Float): Pair<Float, Offset> {
    val next = TG_CAMERA.indexOfFirst { t <= it.t }
    if (next == 0) return TG_CAMERA[0].zoom to Offset(TG_CAMERA[0].x, TG_CAMERA[0].y)
    if (next < 0) return TG_CAMERA.last().zoom to Offset(TG_CAMERA.last().x, TG_CAMERA.last().y)
    val a = TG_CAMERA[next - 1]
    val b = TG_CAMERA[next]
    val e = Ease.transform(seg(t, a.t, b.t - a.t))
    return (a.zoom + (b.zoom - a.zoom) * e) to lerp(Offset(a.x, a.y), Offset(b.x, b.y), e)
}

private fun tagSheetOpen(t: Float): Float {
    val first = Ease.transform(seg(t, 2150f, 400f)) * (1f - Ease.transform(seg(t, 3700f, 400f)))
    val second = Ease.transform(seg(t, 5300f, 400f)) * (1f - Ease.transform(seg(t, 9100f, 400f)))
    return maxOf(first, second)
}

private val SUMMER = NeoPalette.Collection[5]
private val BEACH = Color(0xFFC0DD97)

@Composable
fun TagsNotesAnimation(modifier: Modifier = Modifier) {
    val c = Neo.colors
    val loop = rememberInfiniteTransition(label = "tagsGuideLoop")
    val clock: State<Float> = loop.animateFloat(
        initialValue = 0f,
        targetValue = TG_LOOP_MS,
        animationSpec = infiniteRepeatable(tween(TG_LOOP_MS.toInt(), easing = LinearEasing), RepeatMode.Restart),
        label = "tagsGuideClock",
    )
    val frame = RoundedCornerShape(20.dp)

    // Widths of the tags and of "Add", worked out from their text as the labels lay it out.
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLarge
    val density = LocalDensity.current
    fun textWidth(text: String) = with(density) { measurer.measure(text, labelStyle).size.width.toDp().value }
    val summer = s(R.string.demo_tag_summer)
    val addWidth = textWidth(s(R.string.add)) + 46f
    val summerOnPage = textWidth("#$summer") + 65f
    val summerInSheet = textWidth("#$summer") + 43f
    val beachOnPage = textWidth("#" + s(R.string.demo_tag_beach)) + 65f
    val wraps = summerOnPage + beachOnPage + addWidth + 16f > INNER
    val shift = if (wraps) WRAP_SHIFT else 0f
    val ways = remember(addWidth, summerOnPage, summerInSheet, shift) {
        tagWays(
            add1 = Offset(LEFT + addWidth / 2f, Y_TAGS + 16f),
            existing = Offset(24f + summerInSheet / 2f, TG_SHEET_TOP + 127f),
            add2 = Offset(LEFT + summerOnPage + 8f + addWidth / 2f, Y_TAGS + 16f),
            shift = shift,
        )
    }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val sc = maxWidth.value / TG_W
        Box(
            Modifier
                .fillMaxWidth()
                .height(Dp(TG_VIEW_H * sc))
                .neoSurface(fill = c.background, shape = frame, shadowOffset = Dp.Hairline, borderWidth = 2.dp)
                .clip(frame),
        ) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(TG_W.dp, TG_H.dp)
                    .graphicsLayer {
                        val t = clock.value
                        scaleX = sc
                        scaleY = sc
                        transformOrigin = TransformOrigin(0f, 0f)
                        alpha = seg(t, 0f, 300f) * (1f - seg(t, TG_LOOP_MS - 400f, 400f))
                    },
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val (z, look) = tagShot(clock.value, shift)
                            val tx = (TG_W / 2f - z * look.x).coerceIn(TG_W * (1f - z), 0f)
                            val ty = (TG_VIEW_H / 2f - z * look.y).coerceIn(TG_VIEW_H - z * TG_H, -z * TG_TOP)
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = z
                            scaleY = z
                            translationX = tx * this.density
                            translationY = ty * this.density
                        },
                ) {
                    TaggedPage(clock, summerOnPage, beachOnPage, wraps)
                    TagSheet(clock, summerInSheet, textWidth("#" + s(R.string.demo_tag_ideas)) + 43f)

                    // Order from the top: finger, contact circle, page.
                    Box(
                        Modifier
                            .offset {
                                val p = tagFinger(ways, clock.value).first
                                IntOffset(((p.x - 26f) * this.density).roundToInt(), ((p.y - 26f) * this.density).roundToInt())
                            }
                            .size(52.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val p = tagPress(t)
                                scaleX = p
                                scaleY = p
                                alpha = tagFinger(ways, t).second
                            }
                            .background(Color.White.copy(alpha = 0.4f), CircleShape)
                            .border(2.dp, Color(0xFF111111).copy(alpha = 0.55f), CircleShape),
                    )
                    Finger(
                        Modifier
                            .offset {
                                val p = tagFinger(ways, clock.value).first
                                IntOffset(((p.x - 39f) * this.density).roundToInt(), ((p.y - 12f) * this.density).roundToInt())
                            }
                            .size(78.dp, 170.dp)
                            .graphicsLayer {
                                val t = clock.value
                                val press = tagPress(t)
                                transformOrigin = TransformOrigin(39f / 78f, 12f / 170f)
                                rotationZ = -20f
                                scaleX = 1f - 0.07f * press
                                scaleY = 1f - 0.07f * press
                                alpha = tagFinger(ways, t).second
                            },
                    )

                    Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                }
            }
        }
    }
}

/** The letters of [word] written so far, one every [step] ms from [start]. */
private fun lettersAt(t: Float, start: Float, step: Float, word: String): Int =
    if (t < start) 0 else (((t - start) / step).toInt() + 1).coerceAtMost(word.length)

/** A text cursor drawn after [text], inside a field whose text starts at ([x], middle [y]). */
@Composable
private fun DrawnCaret(text: String, x: Float, y: Float) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyLarge
    val width = with(LocalDensity.current) { measurer.measure(text, style).size.width.toDp() }
    Box(Modifier.offset(x.dp + width + 1.dp, (y - 11f).dp).size(2.dp, 22.dp).background(Neo.colors.ink))
}

/** The save's page, with its tags and notes filling in. */
@Composable
private fun TaggedPage(clock: State<Float>, summerWidth: Float, beachWidth: Float, wraps: Boolean) {
    val c = Neo.colors
    val note = s(R.string.demo_note)
    val noteStep = (1900f / note.length).coerceAtMost(95f)
    val noteCount by remember(note) { derivedStateOf { lettersAt(clock.value, 11300f, noteStep, note) } }
    val noteCaret by remember { derivedStateOf { val t = clock.value; t > 10750f && (t / 450f).toInt() % 2 == 0 } }
    val first by remember { derivedStateOf { clock.value >= 3950f } }
    val second by remember { derivedStateOf { clock.value >= 9350f } }
    val beach = s(R.string.demo_tag_beach)

    Box(Modifier.fillMaxSize().background(c.background)) {
        Box(Modifier.fillMaxWidth().height(260.dp).background(c.accent))
        Box(
            Modifier
                .offset(149.dp, 83.dp)
                .size(112.dp)
                .neoSurface(fill = Color.White, shape = RoundedCornerShape(30.dp), shadowOffset = Dp.Hairline, borderWidth = 2.5.dp),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.Luggage, null, tint = Color(0xFF111111), modifier = Modifier.size(56.dp)) }
        Box(Modifier.offset(21.dp, 53.dp)) { NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, null, onClick = {}) }
        Box(Modifier.offset(338.dp, 53.dp)) { NeoIconButton(Icons.Outlined.PushPin, null, onClick = {}) }

        NeoCard(
            modifier = Modifier.offset(16.dp, 220.dp).size(379.dp, 670.dp),
            shape = RoundedCornerShape(28.dp),
        ) { Box(Modifier.fillMaxSize()) }

        Text("tripnotes.example", style = MaterialTheme.typography.labelLarge, color = c.ink, modifier = Modifier.offset(LEFT.dp, 240.dp))
        Text(
            s(R.string.demo_save_trip),
            style = MaterialTheme.typography.headlineMedium,
            color = c.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.offset(LEFT.dp, 272.dp).width(265.dp),
        )
        Box(Modifier.offset(318.dp, 274.dp)) { NeoIconButton(Icons.Filled.Edit, null, onClick = {}) }
        Box(Modifier.offset(LEFT.dp, 354.dp)) {
            CollectionChip(
                CollectionEntity(
                    id = "demo", name = s(R.string.demo_travel), color = NeoPalette.Orange.toArgb(), icon = "flight",
                    parentId = null, isPinned = false, isPrivate = false, isSystem = false, sortOrder = 0, createdAt = 0, updatedAt = 0,
                ),
            )
        }
        Text(
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(1768210200000L)),
            style = MaterialTheme.typography.bodyMedium,
            color = c.inkMuted,
            modifier = Modifier.offset(170.dp, 361.dp),
        )
        NeoButton(onClick = {}, modifier = Modifier.offset(LEFT.dp, 402.dp).width(INNER.dp)) {
            Column(Modifier.weight(1f)) {
                Text(s(R.string.open_link), style = MaterialTheme.typography.titleLarge)
                Text("www.tripnotes.example/packing-list", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF111111)), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Box(Modifier.offset(LEFT.dp, 482.dp).width(INNER.dp)) { ActionRow(onShare = {}, onMove = {}, onDelete = {}) }

        SectionLabel(s(R.string.tags), Modifier.offset(LEFT.dp, 568.dp))
        if (first) {
            TagLabel(
                name = s(R.string.demo_tag_summer),
                color = SUMMER,
                onRemove = {},
                modifier = Modifier.offset(LEFT.dp, Y_TAGS.dp).graphicsLayer {
                    val grow = 0.5f + 0.5f * Burst.transform(seg(clock.value, 3950f, 450f))
                    scaleX = grow
                    scaleY = grow
                },
            )
        }
        if (second) {
            TagLabel(
                name = beach,
                color = BEACH,
                onRemove = {},
                modifier = Modifier.offset((LEFT + summerWidth + 8f).dp, Y_TAGS.dp).graphicsLayer {
                    val grow = 0.5f + 0.5f * Burst.transform(seg(clock.value, 9350f, 450f))
                    scaleX = grow
                    scaleY = grow
                },
            )
        }
        val wrapped = second && wraps
        val addX = if (wrapped) LEFT else LEFT + (if (first) summerWidth + 8f else 0f) + (if (second) beachWidth + 8f else 0f)
        val shift = if (wrapped) WRAP_SHIFT else 0f
        Box(Modifier.offset(addX.dp, (Y_TAGS + shift).dp)) { AddTagChip(onClick = {}) }

        SectionLabel(s(R.string.notes), Modifier.offset(LEFT.dp, (646f + shift).dp))
        val written = note.take(noteCount)
        Box(Modifier.offset(LEFT.dp, (Y_NOTES + shift).dp).size(INNER.dp, 120.dp)) {
            NeoTextField(value = written, onValueChange = {}, placeholder = s(R.string.tap_to_add_notes), singleLine = false, minHeight = 120.dp)
        }
        if (noteCaret) DrawnCaret(written, LEFT + 16f, Y_NOTES + shift + 60f)
    }
}

/** The "add tag" sheet: first an existing tag is picked, then a new one is typed and created. */
@Composable
private fun TagSheet(clock: State<Float>, summerWidth: Float, ideasWidth: Float) {
    val c = Neo.colors
    val word = s(R.string.demo_tag_beach)
    val step = (1200f / word.length).coerceAtMost(180f)
    // Once picked, a tag is no longer suggested.
    val again by remember { derivedStateOf { clock.value >= 4500f } }
    val count by remember(word) { derivedStateOf { if (clock.value >= 4500f) lettersAt(clock.value, 6900f, step, word) else 0 } }
    val caret by remember { derivedStateOf { val t = clock.value; t in 6600f..9100f && (t / 450f).toInt() % 2 == 0 } }
    val typed = word.take(count)

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 0.32f * tagSheetOpen(clock.value) }
            .background(Color.Black),
    )
    Box(
        Modifier
            .offset(y = TG_SHEET_TOP.dp)
            .size(TG_W.dp, TG_SHEET_H.dp)
            .graphicsLayer {
                val open = tagSheetOpen(clock.value)
                translationY = TG_SHEET_H * (1f - open) * density
                alpha = if (open > 0f) 1f else 0f
            }
            .clip(NeoShapeSheet)
            .background(c.surface),
    ) {
        Box(Modifier.align(Alignment.TopCenter).padding(top = 12.dp).size(48.dp, 5.dp).clip(RoundedCornerShape(50)).background(c.ink))
        Text(s(R.string.add_tag), style = MaterialTheme.typography.headlineMedium, color = c.ink, modifier = Modifier.offset(24.dp, 31.dp))
        SectionLabel(s(R.string.your_tags), Modifier.offset(24.dp, 86.dp))
        var x = 24f
        if (!again) {
            TagLabel(name = s(R.string.demo_tag_summer), color = SUMMER, modifier = Modifier.offset(x.dp, 111.dp))
            x += summerWidth + 8f
        }
        TagLabel(name = s(R.string.demo_tag_ideas), color = NeoPalette.Collection[6], modifier = Modifier.offset(x.dp, 111.dp))
        TagLabel(name = s(R.string.demo_tag_hotel), color = NeoPalette.Collection[7], modifier = Modifier.offset((x + ideasWidth + 8f).dp, 111.dp))

        SectionLabel(s(R.string.create_new_tag), Modifier.offset(24.dp, 164.dp))
        Box(Modifier.offset(24.dp, 188.dp).size(363.dp, 56.dp)) {
            NeoTextField(value = typed, onValueChange = {}, placeholder = s(R.string.e_g_design_inspiration))
        }
        if (caret) DrawnCaret(typed, 40f, 216f)
        NeoButton(onClick = {}, enabled = typed.isNotEmpty(), modifier = Modifier.offset(24.dp, 260.dp).width(363.dp)) {
            Text(s(R.string.create_tag), style = MaterialTheme.typography.labelLarge)
        }
    }
}
