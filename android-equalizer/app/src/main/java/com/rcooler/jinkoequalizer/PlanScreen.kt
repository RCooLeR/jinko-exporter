package com.rcooler.jinkoequalizer

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun PlanScreen(journal: Journal, busy: Boolean, onPrepared: (Boolean) -> Unit, onRecord: (String) -> Unit) {
    val completed = TestSteps.completed(journal)
    ScreenColumn {
        Text(stringResource(R.string.plan_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Muted(stringResource(R.string.plan_intro))
        LinearProgressIndicator(progress = { completed.size / 6f }, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.progress, completed.size), color = MaterialTheme.colorScheme.primary)
        Panel(stringResource(R.string.preparation)) {
            Muted(stringResource(R.string.preparation_body))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = journal.preparationConfirmed, enabled = !busy, onCheckedChange = onPrepared)
                Text(stringResource(R.string.preparation_confirm), style = MaterialTheme.typography.bodyMedium)
            }
        }
        for (group in listOf("old", "new")) {
            Panel(stringResource(if (group == "old") R.string.original else R.string.added)) {
                Text(stringResource(R.string.modules_label, moduleLabel(if (group == "old") journal.oldModules else journal.newModules)),
                    color = MaterialTheme.colorScheme.secondary)
                val steps = TestSteps.all.filter { it.group == group }
                steps.forEachIndexed { index, step ->
                    val done = step.id in completed
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(if (done) "✓" else "${index + 1}", color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleLarge)
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(listOf(R.string.first_full, R.string.low_step, R.string.second_full)[index]),
                                fontWeight = FontWeight.SemiBold)
                            if (!done) TextButton(onClick = { onRecord(step.id) },
                                enabled = journal.preparationConfirmed && !busy && (index == 0 || steps[index - 1].id in completed)) {
                                Text(stringResource(R.string.record_checkpoint))
                            }
                        }
                    }
                }
            }
        }
        Muted(stringResource(R.string.checkpoint_note))
        Panel(stringResource(R.string.after_cycles)) {
            if (journal.measurements.any { it.socJump }) Text(stringResource(R.string.jump_detected), color = MaterialTheme.colorScheme.error)
            Text(stringResource(R.string.after_body), style = MaterialTheme.typography.bodyMedium)
        }
        Muted(stringResource(R.string.custom_note))
    }
}
