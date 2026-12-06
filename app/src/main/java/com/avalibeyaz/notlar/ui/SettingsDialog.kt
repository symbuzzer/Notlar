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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.avalibeyaz.notlar.R
import com.avalibeyaz.notlar.adapter.NotesAdapter

@Composable
fun SettingsDialog(
    initialAlignment: String,
    initialTheme: Int,
    initialLanguageTag: String,
    initialDisableVoice: Boolean,
    initialDisableCamera: Boolean,
    onDismiss: () -> Unit,
    onSave: (alignment: String, theme: Int, langTag: String, disableVoice: Boolean, disableCamera: Boolean) -> Unit
) {
    var alignment by rememberSaveable { mutableStateOf(initialAlignment) }
    var theme by rememberSaveable { mutableStateOf(initialTheme) }
    var languageTag by rememberSaveable { mutableStateOf(initialLanguageTag) }
    var disableVoice by rememberSaveable { mutableStateOf(initialDisableVoice) }
    var disableCamera by rememberSaveable { mutableStateOf(initialDisableCamera) }

    val scrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .heightIn(max = 650.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.settings),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(scrollState)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                selected = theme == ThemeMode.SYSTEM.value,
                                onClick = { theme = ThemeMode.SYSTEM.value }
                            )
                            SettingsRadioButtonRow(
                                text = stringResource(id = R.string.theme_light),
                                selected = theme == ThemeMode.LIGHT.value,
                                onClick = { theme = ThemeMode.LIGHT.value }
                            )
                            SettingsRadioButtonRow(
                                text = stringResource(id = R.string.theme_dark),
                                selected = theme == ThemeMode.DARK.value,
                                onClick = { theme = ThemeMode.DARK.value }
                            )
                            SettingsRadioButtonRow(
                                text = stringResource(id = R.string.theme_oled),
                                selected = theme == ThemeMode.OLED.value,
                                onClick = { theme = ThemeMode.OLED.value }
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

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(text = stringResource(id = R.string.cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(alignment, theme, languageTag, disableVoice, disableCamera)
                        }
                    ) {
                        Text(text = stringResource(id = R.string.save_button))
                    }
                }
            }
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
