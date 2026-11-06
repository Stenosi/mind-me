package com.saveforlater.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saveforlater.app.ui.theme.Neo

/** Sort sheet shared by the home screen (collections) and the collection screen (saves). */
@Composable
fun <T> SortSheet(
    title: String,
    options: List<T>,
    selected: T,
    optionTitle: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    subtitle: androidx.compose.ui.text.AnnotatedString? = null,
) {
    val c = Neo.colors
    NeoBottomSheet(onDismiss = onDismiss) { close ->
        Column(Modifier.navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                color = c.ink,
                modifier = Modifier.padding(top = 8.dp, bottom = if (subtitle == null) 12.dp else 2.dp),
            )
            if (subtitle != null) {
                NameText(subtitle, MaterialTheme.typography.bodyMedium, c.inkMuted, Modifier.padding(bottom = 10.dp))
            }
            options.forEachIndexed { index, option ->
                val on = option == selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelect(option)
                            close()
                        }
                        .padding(vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        optionTitle(option),
                        style = if (on) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                        color = c.ink,
                        modifier = Modifier.weight(1f),
                    )
                    if (on) Icon(Icons.Filled.Check, null, tint = c.ink)
                }
                if (index < options.lastIndex) {
                    Box(Modifier.fillMaxWidth().height(if (c.isDark) 1.dp else 2.dp).background(c.border))
                }
            }
        }
    }
}
