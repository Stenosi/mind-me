package com.saveforlater.app.ui.components

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntOffset

/** How fast a card glides to its new place when the order changes (a little quicker than the default, stiffness 400). */
val ReorderSpec: FiniteAnimationSpec<IntOffset> = spring(stiffness = 800f, visibilityThreshold = androidx.compose.ui.unit.IntOffset(1, 1))

/**
 * Keeps the two cards of a grid row at the same height (the taller one's) while each card can still glide to a new place.
 * The natural heights are cached per card content and width, so measuring happens only for new or changed cards.
 */
class PairedHeights {
    private val cache = HashMap<String, Triple<Any, Int, Int>>()
    private var version by androidx.compose.runtime.mutableIntStateOf(0)

    /** [content] is the card's data (a change of it means a new measurement); [partnerId] is the other card of the row, if any. */
    fun modifier(id: String, content: Any, partnerId: String?): androidx.compose.ui.Modifier =
        androidx.compose.ui.Modifier.layout { measurable, constraints ->
            version // read, so a card lays out again when its partner's height becomes known
            val width = constraints.maxWidth
            val cached = cache[id]
            val natural = if (cached != null && cached.first == content && cached.second == width) {
                cached.third
            } else {
                val value = measurable.maxIntrinsicHeight(width)
                cache[id] = Triple(content, width, value)
                if (cached?.third != value) androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation { version += 1 }
                value
            }
            val h = maxOf(natural, partnerId?.let { cache[it]?.third } ?: 0)
            val placeable = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
}

@androidx.compose.runtime.Composable
fun rememberPairedHeights(): PairedHeights = androidx.compose.runtime.remember { PairedHeights() }
