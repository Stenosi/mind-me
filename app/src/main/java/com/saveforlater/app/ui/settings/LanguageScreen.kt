package com.saveforlater.app.ui.settings

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saveforlater.app.data.AppLanguage
import com.saveforlater.app.ui.components.Flag
import com.saveforlater.app.ui.components.NeoCard
import com.saveforlater.app.ui.components.NeoIconButton
import com.saveforlater.app.ui.theme.Neo

/** List of app languages: flag(s), name, and a check on the one in use. */
@Composable
fun LanguageScreen(selected: String, onSelect: (String) -> Unit, onBack: () -> Unit) {
    val c = Neo.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NeoIconButton(Icons.AutoMirrored.Filled.ArrowBack, s(R.string.back), onClick = onBack)
            Text(
                s(R.string.language),
                style = MaterialTheme.typography.titleLarge,
                color = c.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.size(48.dp))
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppLanguage.all.forEach { language ->
                NeoCard(Modifier.fillMaxWidth(), onClick = { onSelect(language.code) }) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            language.flags.forEach { Flag(it, width = 44.dp) }
                        }
                        Text(
                            language.name,
                            style = if (language.code == selected) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                            color = c.ink,
                            modifier = Modifier.weight(1f),
                        )
                        if (language.code == selected) Icon(Icons.Filled.Check, s(R.string.selected), tint = c.ink)
                    }
                }
            }
            Text(
                s(R.string.more_languages_are_coming),
                style = MaterialTheme.typography.bodyMedium,
                color = c.inkMuted,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
