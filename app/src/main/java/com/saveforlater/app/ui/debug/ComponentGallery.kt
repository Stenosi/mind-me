package com.saveforlater.app.ui.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saveforlater.app.ui.components.CollectionTile
import com.saveforlater.app.ui.components.NeoButton
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoChip
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.components.NeoProgressBar
import com.saveforlater.app.ui.components.NeoTextField
import com.saveforlater.app.ui.components.NeoToggle
import com.saveforlater.app.ui.components.SectionLabel
import com.saveforlater.app.ui.theme.Neo
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.ui.theme.SaveForLaterTheme


/** Phase 0 screen: shows every design-system component so both themes can be checked on a device. */
@Composable
fun ComponentGallery(isDark: Boolean, onToggleDark: (Boolean) -> Unit) {
    val c = Neo.colors
    var link by rememberSaveable { mutableStateOf("") }
    var toggle by rememberSaveable { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            NeoIconButton(Icons.Outlined.Settings, "Settings", onClick = {})
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NeoIconButton(Icons.Outlined.Folder, "New collection", onClick = {})
                NeoIconButton(Icons.Outlined.Search, "Search", onClick = {})
            }
        }

        Column {
            Text("Save now.", style = MaterialTheme.typography.displayLarge, color = c.ink)
            Text("Find anytime.", style = MaterialTheme.typography.displayLarge, color = c.ink)
        }

        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NeoTextField(
                value = link,
                onValueChange = { link = it },
                placeholder = "Paste link to quick save",
                modifier = Modifier.weight(1f).padding(end = c.shadowOffset),
                leading = { Text("#", style = MaterialTheme.typography.titleLarge, color = c.ink) },
                trailing = { Icon(Icons.Outlined.ContentPaste, null, tint = c.ink) },
            )
            NeoButton(onClick = {}, contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
                Icon(Icons.Filled.Add, "Save")
            }
        }

        Text("My Collections", style = MaterialTheme.typography.titleLarge, color = c.ink)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            CollectionTile(
                "Design Inspiration", "3 saves", NeoPalette.Pink, Icons.Outlined.Folder,
                modifier = Modifier.weight(1f), isNew = true,
            )
            CollectionTile(
                "Recipes", "12 saves", NeoPalette.Green, Icons.Outlined.Folder,
                modifier = Modifier.weight(1f),
            )
        }

        SectionLabel("Usage")
        NeoCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Saves", style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Text("42", style = MaterialTheme.typography.titleMedium, color = c.ink)
                }
                NeoProgressBar(0.6f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeoChip("NEW")
                    NeoChip("PINNED", fill = NeoPalette.Green)
                    NeoChip("VIDEO", fill = NeoPalette.Blue, contentColor = androidx.compose.ui.graphics.Color.White)
                }
            }
        }

        NeoCard(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Dark Mode", style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Text("Preview the flat theme", style = MaterialTheme.typography.bodyMedium, color = c.inkMuted)
                }
                NeoToggle(checked = isDark, onCheckedChange = onToggleDark)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Haptic", style = MaterialTheme.typography.titleMedium, color = c.ink)
            NeoToggle(checked = toggle, onCheckedChange = { toggle = it })
        }

        NeoButton(onClick = {}, modifier = Modifier.fillMaxWidth()) {
            Text("Create collection", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(24.dp))
    }
}
