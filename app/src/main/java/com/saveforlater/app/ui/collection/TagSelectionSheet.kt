package com.saveforlater.app.ui.collection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.saveforlater.app.R
import com.saveforlater.app.data.Repository
import com.saveforlater.app.data.TagEntity
import com.saveforlater.app.ui.components.NeoBottomSheet
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoTextField
import com.saveforlater.app.ui.components.SectionLabel
import com.saveforlater.app.ui.components.TagLabel
import com.saveforlater.app.ui.components.tagColor
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.util.plural
import com.saveforlater.app.util.s

/**
 * The tags of the [selected] saves. [having] says how many of them carry each tag. Nothing changes until Apply, which
 * hands back the names to give to every save and the ids of the tags to take away.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagSelectionSheet(
    selected: Int,
    tags: List<TagEntity>,
    having: Map<String, Int>,
    onDismiss: () -> Unit,
    onApply: (add: List<String>, remove: List<String>) -> Unit,
) {
    val c = Neo.colors
    val choices = remember { mutableStateMapOf<String, Boolean>() }
    var newName by remember { mutableStateOf("") }
    NeoBottomSheet(onDismiss = onDismiss, skipPartiallyExpanded = false) { close ->
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(plural(R.plurals.tags_for_saves, selected), style = MaterialTheme.typography.headlineMedium, color = c.ink, modifier = Modifier.padding(bottom = 8.dp))
            if (tags.isNotEmpty()) {
                SectionLabel(s(R.string.your_tags))
                FlowRow(
                    modifier = Modifier.padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    tags.forEach { tag ->
                        val count = having[tag.id] ?: 0
                        val mark = tagMark(count, selected, choices[tag.id])
                        // On all: a tick. On some: how many. On none: pale, with nothing.
                        TagLabel(
                            name = tag.name,
                            // The writing on a label is always dark, so the pale one is white in both themes.
                            color = if (mark == TagMark.NONE) Color.White else tagColor(tag),
                            badge = when (mark) {
                                TagMark.ALL -> "✓"
                                TagMark.SOME -> "$count/$selected"
                                TagMark.NONE -> null
                            },
                            onClick = {
                                val next = nextTagChoice(count, selected, choices[tag.id])
                                if (next == null) choices.remove(tag.id) else choices[tag.id] = next
                            },
                            modifier = Modifier.alpha(if (mark == TagMark.NONE) 0.7f else 1f),
                        )
                    }
                }
            }
            SectionLabel(s(R.string.create_new_tag))
            NeoTextField(value = newName, onValueChange = { newName = it.take(Repository.TAG_MAX) }, placeholder = s(R.string.e_g_design_inspiration))
            NeoButton(
                onClick = {
                    val add = tags.filter { choices[it.id] == true }.map { it.name } + listOf(newName).filter { it.isNotBlank() }
                    val remove = tags.filter { choices[it.id] == false }.map { it.id }
                    onApply(add, remove)
                    close()
                },
                enabled = choices.isNotEmpty() || newName.isNotBlank(),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Text(s(R.string.apply_tags), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
