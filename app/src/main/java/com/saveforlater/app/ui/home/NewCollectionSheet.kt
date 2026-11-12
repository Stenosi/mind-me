package com.saveforlater.app.ui.home

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.saveforlater.app.data.Repository
import com.saveforlater.app.ui.IconCatalog
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.NeoBottomSheet
import com.saveforlater.app.ui.components.NeoTextField
import com.saveforlater.app.ui.components.SectionLabel
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.ui.theme.onCollectionColor

@Composable
fun NewCollectionSheet(
    onDismiss: () -> Unit,
    onCreate: (name: String, color: Int, icon: String) -> Unit,
    /** When given, the sheet edits this collection instead of creating a new one. */
    initial: com.saveforlater.app.data.CollectionEntity? = null,
) {
    val c = Neo.colors
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    val defaultColorIndex = NeoPalette.Collection.indexOf(NeoPalette.CollectionDefault).coerceAtLeast(0)
    var colorIndex by rememberSaveable {
        mutableIntStateOf(
            initial?.let { start -> NeoPalette.Collection.indexOfFirst { it.toArgb() == start.color }.takeIf { it >= 0 } }
                ?: defaultColorIndex,
        )
    }
    var iconKey by rememberSaveable { mutableStateOf(initial?.icon ?: IconCatalog.DEFAULT_KEY) }
    var iconsExpanded by rememberSaveable { mutableStateOf(false) }

    NeoBottomSheet(onDismiss = onDismiss) { close ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (initial == null) s(R.string.add_new_collection) else s(R.string.edit_collection), style = MaterialTheme.typography.headlineMedium, color = c.ink)
                NeoIconButton(Icons.Filled.Close, s(R.string.close), onClick = close)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SectionLabel(s(R.string.name))
                SectionLabel("${name.length}/${Repository.NAME_MAX}")
            }
            NeoTextField(
                value = name,
                onValueChange = { name = it.take(Repository.NAME_MAX) },
                placeholder = s(R.string.e_g_travel_design_inspiration),
            )

            SectionLabel(s(R.string.color))
            // All three rows are shown, 9 colours each.
            NeoPalette.Collection.chunked(NeoPalette.COLLECTION_COLUMNS).forEachIndexed { row, colors ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    colors.forEachIndexed { i, color ->
                        val index = row * NeoPalette.COLLECTION_COLUMNS + i
                        Swatch(
                            fill = color,
                            selected = index == colorIndex,
                            modifier = Modifier.weight(1f),
                            onClick = { colorIndex = index },
                        ) {
                            if (index == colorIndex) {
                                Icon(Icons.Filled.Check, null, tint = onCollectionColor(color), modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            SectionLabel(s(R.string.icon))
            val accent = NeoPalette.Collection[colorIndex]
            // Collapsed: the first 23 icons plus a "..." tile that reveals the other two rows.
            val showAll = iconsExpanded || IconCatalog.isHiddenWhenCollapsed(iconKey)
            val shown: List<Pair<String, ImageVector>?> =
                if (showAll) IconCatalog.all else IconCatalog.all.take(IconCatalog.COLLAPSED_COUNT) + listOf(null)
            shown.chunked(8).forEach { rowIcons ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowIcons.forEach { entry ->
                        if (entry == null) {
                            Swatch(
                                fill = c.surface,
                                selected = false,
                                modifier = Modifier.weight(1f),
                                onClick = { iconsExpanded = true },
                            ) {
                                Icon(Icons.Outlined.MoreHoriz, s(R.string.more_icons), tint = c.ink, modifier = Modifier.size(22.dp))
                            }
                        } else {
                            val (key, icon) = entry
                            val selected = key == iconKey
                            Swatch(
                                fill = if (selected) accent else c.surface,
                                selected = selected,
                                modifier = Modifier.weight(1f),
                                onClick = { iconKey = key },
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = key,
                                    tint = if (selected) onCollectionColor(accent) else c.ink,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }

            NeoButton(
                onClick = {
                    onCreate(name.trim(), accent.toArgb(), iconKey)
                    close()
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (initial == null) s(R.string.create_collection) else s(R.string.save_changes), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Square selectable tile used for both the colour and icon pickers. */
@Composable
private fun Swatch(
    fill: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val c = Neo.colors
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(fill)
            .border(if (selected) c.borderWidth + 1.dp else 1.dp, if (selected) c.ink else c.border, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}
