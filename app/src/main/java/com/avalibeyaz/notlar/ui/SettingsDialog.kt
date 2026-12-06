package com.avalibeyaz.notlar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.appcompat.app.AppCompatDelegate
import com.avalibeyaz.notlar.R
import com.avalibeyaz.notlar.adapter.NotesAdapter

@Composable
fun SettingsDialog(
    initialAlignment: String,
    initialTheme: Int,
    initialLanguageTag: String,
    initialDisableVoice: Boolean,
    initialDisableCamera: Boolean,
    onValuesChanged: (alignment: String, theme: Int, langTag: String, disableVoice: Boolean, disableCamera: Boolean) -> Unit
) {
    var alignment by rememberSaveable { mutableStateOf(initialAlignment) }
    var theme by rememberSaveable { mutableStateOf(initialTheme) }
    var languageTag by rememberSaveable { mutableStateOf(initialLanguageTag) }
    var disableVoice by rememberSaveable { mutableStateOf(initialDisableVoice) }
    var disableCamera by rememberSaveable { mutableStateOf(initialDisableCamera) }

    LaunchedEffect(alignment, theme, languageTag, disableVoice, disableCamera) {
        onValuesChanged(alignment, theme, languageTag, disableVoice, disableCamera)
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(id = R.string.permissions),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 0.dp)
            )
            SettingsOptionRow(
                text = stringResource(id = R.string.disable_voice_recording),
                checked = disableVoice,
                onCheckedChange = { disableVoice = it }
            )
            SettingsOptionRow(
                text = stringResource(id = R.string.disable_camera_recording),
                checked = disableCamera,
                onCheckedChange = { disableCamera = it }
            )
        }

        HorizontalDivider()

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(id = R.string.alignment),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 0.dp)
            )
            SettingsRadioButtonRow(
                text = stringResource(id = R.string.align_right),
                selected = alignment == NotesAdapter.ALIGN_RIGHT,
                onClick = { alignment = NotesAdapter.ALIGN_RIGHT }
            )
            SettingsRadioButtonRow(
                text = stringResource(id = R.string.align_left),
                selected = alignment == NotesAdapter.ALIGN_LEFT,
                onClick = { alignment = NotesAdapter.ALIGN_LEFT }
            )
            SettingsRadioButtonRow(
                text = stringResource(id = R.string.align_full),
                selected = alignment == NotesAdapter.ALIGN_FULL,
                onClick = { alignment = NotesAdapter.ALIGN_FULL }
            )
        }

        HorizontalDivider()

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(id = R.string.theme),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 0.dp)
            )
            SettingsRadioButtonRow(
                text = stringResource(id = R.string.theme_auto),
                selected = theme == AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
                onClick = { theme = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM }
            )
            SettingsRadioButtonRow(
                text = stringResource(id = R.string.theme_light),
                selected = theme == AppCompatDelegate.MODE_NIGHT_NO,
                onClick = { theme = AppCompatDelegate.MODE_NIGHT_NO }
            )
            SettingsRadioButtonRow(
                text = stringResource(id = R.string.theme_dark),
                selected = theme == AppCompatDelegate.MODE_NIGHT_YES,
                onClick = { theme = AppCompatDelegate.MODE_NIGHT_YES }
            )
            SettingsRadioButtonRow(
                text = stringResource(id = R.string.theme_oled),
                selected = theme == 4,
                onClick = { theme = 4 }
            )
        }

        HorizontalDivider()

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(id = R.string.language),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 0.dp)
            )
            SettingsRadioButtonRow(
                text = stringResource(id = R.string.lang_auto),
                selected = languageTag.isEmpty(),
                onClick = { languageTag = "" }
            )
            SettingsRadioButtonRow(
                text = stringResource(id = R.string.lang_en),
                selected = languageTag.startsWith("en"),
                onClick = { languageTag = "en" }
            )
            SettingsRadioButtonRow(
                text = stringResource(id = R.string.lang_tr),
                selected = languageTag.startsWith("tr"),
                onClick = { languageTag = "tr" }
            )
        }
    }
}

@Composable
private fun SettingsOptionRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.size(32.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SettingsRadioButtonRow(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(modifier = Modifier.width(16.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
