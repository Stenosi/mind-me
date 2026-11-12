package com.saveforlater.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.saveforlater.app.data.CollectionEntity
import com.saveforlater.app.ui.IconCatalog
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.onCollectionColor

/** Swallows what a scrolling list could not use, so a bottom sheet around it never gets dragged by that list. */
private val KeepScrollInside = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

/**
 * Collections in two columns (long names end with "..."), in a list of at most [maxHeight] that scrolls by itself.
 * Dragging up or down on the list never closes the sheet it is in; dragging anywhere else on the sheet still does.
 * [selectedId] is highlighted when given.
 */
@Composable
fun CollectionPicker(
    collections: List<CollectionEntity>,
    onPick: (CollectionEntity) -> Unit,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
    maxHeight: Dp = 280.dp,
    /** Told when a finger is on the list, so the sheet around it can switch its own drag off for that time. */
    onTouching: (Boolean) -> Unit = {},
) {
    Box(
        modifier
            .nestedScroll(KeepScrollInside)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    onTouching(true)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                    } while (event.changes.any { it.pressed })
                    onTouching(false)
                }
            },
    ) {
        Column(
            Modifier.heightIn(max = maxHeight).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            collections.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pair.forEach { collection ->
                        PickerTile(collection, collection.id == selectedId, { onPick(collection) }, Modifier.weight(1f))
                    }
                    if (pair.size == 1) Box(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PickerTile(collection: CollectionEntity, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = Neo.colors
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .clip(shape)
            .background(if (selected) c.accent.copy(alpha = 0.22f) else Color.Transparent)
            .border(if (selected) 2.dp else 1.5.dp, if (selected) c.accent else c.border.copy(alpha = 0.18f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(collection.color))
                .border(1.5.dp, c.border, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(IconCatalog.get(collection.icon), null, tint = onCollectionColor(Color(collection.color)), modifier = Modifier.size(18.dp))
        }
        Text(
            collection.name,
            style = MaterialTheme.typography.titleSmall,
            color = c.ink,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) Icon(Icons.Filled.Check, null, tint = c.accent, modifier = Modifier.size(18.dp))
    }
}
