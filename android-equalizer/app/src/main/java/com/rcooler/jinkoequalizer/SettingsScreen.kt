package com.rcooler.jinkoequalizer

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

@Composable
fun SettingsScreen(model: EqualizerViewModel, onJson: () -> Unit, onCsv: () -> Unit, onImport: () -> Unit) {
    var old by rememberSaveable(model.journal.oldModules) { mutableStateOf(model.journal.oldModules.toList()) }
    var url by rememberSaveable(model.journal.bridgeUrl) { mutableStateOf(model.journal.bridgeUrl) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    val locked = model.journal.measurements.any { it.stepId != null }
    ScreenColumn {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
        Panel(stringResource(R.string.old_selection)) {
            ModuleSelector(old.toSet(), !locked) { old = it.toList() }
            if (locked) Muted(stringResource(R.string.groups_locked))
            Text(stringResource(R.string.added) + ": " + moduleLabel((1..6).toSet() - old.toSet()))
        }
        OutlinedTextField(value = url, onValueChange = { url = it }, singleLine = true,
            label = { Text(stringResource(R.string.bridge_url)) }, modifier = Modifier.fillMaxWidth())
        Muted(stringResource(R.string.url_hint))
        if (invalid) Text(stringResource(R.string.settings_invalid), color = MaterialTheme.colorScheme.error)
        Button(enabled = !model.busy, onClick = {
            invalid = old.size != 3 || (url.isNotBlank() && runCatching { BridgeClient.validateUrl(url) }.isFailure)
            if (!invalid) model.update(model.journal.copy(oldModules = old.toSet(), bridgeUrl = url.trim(),
                preparationConfirmed = model.journal.preparationConfirmed && old.toSet() == model.journal.oldModules))
        }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.save_settings)) }
        Panel(stringResource(R.string.backup)) {
            OutlinedButton(onClick = onJson, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.export_json)) }
            OutlinedButton(onClick = onCsv, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.export_csv)) }
            TextButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.import_json)) }
        }
        Muted(stringResource(R.string.privacy))
    }
}
