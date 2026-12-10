package com.rcooler.jinkoequalizer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

private val EqualizerColors = darkColorScheme(
    primary = Color(0xFF4DE0C7), onPrimary = Color(0xFF00382E),
    secondary = Color(0xFFB8C8FF), background = Color(0xFF09141E),
    surface = Color(0xFF101E2B), surfaceVariant = Color(0xFF1A2C3A),
    onSurface = Color(0xFFE9F2F6), onSurfaceVariant = Color(0xFFA5BBC8),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme(colorScheme = EqualizerColors) { EqualizerApp() } }
    }
}

@Composable
private fun EqualizerApp(model: EqualizerViewModel = viewModel()) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var stepId by rememberSaveable { mutableStateOf<String?>(null) }
    var draftKey by rememberSaveable { mutableIntStateOf(0) }
    val draftState = rememberSaveableStateHolder()
    var handledRestore by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(model.restoreToken) {
        if (model.restoreToken != null && model.restoreToken != handledRestore) {
            handledRestore = model.restoreToken
            draftState.removeState(draftKey)
            editingId = null
            stepId = null
            draftKey++
            tab = 2
        }
    }
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        it?.let { uri -> model.export(uri, false) }
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
        it?.let { uri -> model.export(uri, true) }
    }
    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        it?.let(model::inspectImport)
    }
    fun newRecord(step: String? = null, id: String? = null) {
        draftState.removeState(draftKey)
        editingId = id
        stepId = step
        draftKey++
        model.clearReading()
        tab = 1
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp)) {
                Text("Jinko Equalizer", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.tagline), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                listOf(R.string.plan, R.string.record, R.string.history, R.string.settings).forEachIndexed { i, label ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i }, enabled = !model.busy,
                        icon = { Text(listOf("◇", "+", "≡", "⚙")[i], style = MaterialTheme.typography.headlineSmall) },
                        label = { Text(stringResource(label)) })
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (!model.ready) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(if (model.error == null) R.string.loading else R.string.load_failed))
                    OutlinedButton(onClick = { importJson.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) {
                        Text(stringResource(R.string.import_json))
                    }
                }
            } else when (tab) {
                0 -> PlanScreen(model.journal, model.busy,
                    { model.update(model.journal.copy(preparationConfirmed = it)) }, { newRecord(it) })
                1 -> draftState.SaveableStateProvider(draftKey) {
                    MeasurementForm(model, model.journal.measurements.find { it.id == editingId }, stepId,
                        onSaved = { draftState.removeState(draftKey); editingId = null; stepId = null; draftKey++; model.clearReading(); tab = 2 },
                        onCancel = { draftState.removeState(draftKey); editingId = null; stepId = null; draftKey++; model.clearReading(); tab = 2 })
                }
                2 -> HistoryScreen(model.journal, model.busy, { newRecord(id = it) },
                    { id -> model.update(model.journal.copy(measurements = model.journal.measurements.filterNot { it.id == id })) },
                    { newRecord() })
                3 -> SettingsScreen(model,
                    { exportJson.launch("jinko-equalizer-${java.time.LocalDate.now()}.json") },
                    { exportCsv.launch("jinko-equalizer-${java.time.LocalDate.now()}.csv") },
                    { importJson.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) })
            }
        }
    }
    (model.error ?: model.notice)?.let { message ->
        AlertDialog(onDismissRequest = model::dismissMessage, text = { Text(message) },
            confirmButton = { TextButton(onClick = model::dismissMessage) { Text(stringResource(R.string.ok)) } })
    }
    model.pendingImport?.let { imported ->
        AlertDialog(onDismissRequest = model::cancelImport, title = { Text(stringResource(R.string.restore_title)) },
            text = { Text(stringResource(R.string.restore_body, imported.measurements.size)) },
            confirmButton = { TextButton(enabled = !model.busy, onClick = model::restoreImport) { Text(stringResource(R.string.restore)) } },
            dismissButton = { TextButton(onClick = model::cancelImport) { Text(stringResource(R.string.cancel)) } })
    }
}

@Composable
fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 20.dp)
        .padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp), content = content)
}

@Composable
fun Panel(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
fun Muted(text: String) { Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModuleSelector(selected: Set<Int>, enabled: Boolean = true, onChange: (Set<Int>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (number in 1..6) {
            FilterChip(selected = number in selected, onClick = {
                onChange(if (number in selected) selected - number else selected + number)
            }, enabled = enabled, label = { Text(number.toString(), fontWeight = FontWeight.Bold) })
        }
    }
}

fun Phase.label(): Int = when (this) {
    Phase.BASELINE -> R.string.baseline
    Phase.CHARGING -> R.string.charging
    Phase.FULL -> R.string.full
    Phase.DISCHARGING -> R.string.discharging
    Phase.LOW -> R.string.low
    Phase.OBSERVATION -> R.string.observation
}
