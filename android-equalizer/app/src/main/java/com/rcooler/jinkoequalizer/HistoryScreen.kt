package com.rcooler.jinkoequalizer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(journal: Journal, busy: Boolean, onEdit: (String) -> Unit, onDelete: (String) -> Unit, onNew: () -> Unit) {
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    val groups = journal.measurements.map { moduleLabel(it.modules) }.distinct().sorted()
    val records = journal.measurements.filter { filter == null || moduleLabel(it.modules) == filter }.sortedByDescending { it.recordedAt }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Text(stringResource(R.string.history), style = MaterialTheme.typography.headlineMedium)
            Muted(stringResource(R.string.history_note))
            Button(onClick = onNew, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) { Text("+ ${stringResource(R.string.new_record)}") }
        }
        if (groups.isNotEmpty()) item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(filter == null, onClick = { filter = null }, label = { Text(stringResource(R.string.all_records)) })
                groups.forEach { group -> FilterChip(filter == group, onClick = { filter = group }, label = { Text(group) }) }
            }
        }
        if (records.isEmpty()) item { Panel(stringResource(R.string.empty)) { Muted(stringResource(R.string.empty_hint)) } }
        items(records, key = { it.id }) { record ->
            Panel {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.modules_label, moduleLabel(record.modules)), fontWeight = FontWeight.Bold)
                        Muted(stringResource(record.phase.label()))
                    }
                    Text("${record.soc.plain()}%", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineMedium)
                }
                Muted(record.recordedAt.atZone(ZoneId.of(record.timeZone)).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XXX")))
                Muted(stringResource(if (record.bridge == null) R.string.manual else R.string.bridge_assisted))
                val numbers = listOfNotNull(record.voltageV?.let { "${it.plain()} V" }, record.currentA?.let { "${it.plain()} A" },
                    record.powerW?.let { "${it.plain()} W" }, record.temperatureC?.let { "${it.plain()} °C" })
                if (numbers.isNotEmpty()) Text(numbers.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                if (record.socJump) Text(stringResource(R.string.jump), color = MaterialTheme.colorScheme.error)
                if (record.notes.isNotBlank()) Text(record.notes)
                Row {
                    TextButton(onClick = { onEdit(record.id) }, enabled = !busy) { Text(stringResource(R.string.edit)) }
                    TextButton(onClick = { deletingId = record.id }, enabled = !busy) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
    deletingId?.let { id ->
        AlertDialog(onDismissRequest = { deletingId = null }, title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_body)) },
            confirmButton = { TextButton(onClick = { onDelete(id); deletingId = null }, enabled = !busy) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { deletingId = null }) { Text(stringResource(R.string.cancel)) } })
    }
}
