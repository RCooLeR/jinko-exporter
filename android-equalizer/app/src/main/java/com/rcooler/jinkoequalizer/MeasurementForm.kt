package com.rcooler.jinkoequalizer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

private val InputTimeFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeasurementForm(model: EqualizerViewModel, initial: Measurement?, requestedStepId: String?, onSaved: () -> Unit, onCancel: () -> Unit) {
    val step = TestSteps.all.find { it.id == (initial?.stepId ?: requestedStepId) }
    var modulesList by rememberSaveable { mutableStateOf((initial?.modules ?: step?.modules(model.journal) ?: (1..6).toSet()).toList()) }
    val modules = modulesList.toSet()
    var soc by rememberSaveable { mutableStateOf(initial?.soc?.plain().orEmpty()) }
    var phaseName by rememberSaveable { mutableStateOf((initial?.phase ?: step?.phase ?: Phase.BASELINE).name) }
    val zone = remember { ZoneId.of(initial?.timeZone ?: ZoneId.systemDefault().id) }
    var time by rememberSaveable { mutableStateOf((initial?.recordedAt ?: Instant.now()).atZone(zone).format(InputTimeFormat)) }
    var voltage by rememberSaveable { mutableStateOf(initial?.voltageV?.plain().orEmpty()) }
    var current by rememberSaveable { mutableStateOf(initial?.currentA?.plain().orEmpty()) }
    var power by rememberSaveable { mutableStateOf(initial?.powerW?.plain().orEmpty()) }
    var temperature by rememberSaveable { mutableStateOf(initial?.temperatureC?.plain().orEmpty()) }
    var charge by rememberSaveable { mutableStateOf(initial?.chargeEnergyKwh?.plain().orEmpty()) }
    var discharge by rememberSaveable { mutableStateOf(initial?.dischargeEnergyKwh?.plain().orEmpty()) }
    var notes by rememberSaveable { mutableStateOf(initial?.notes.orEmpty()) }
    var jump by rememberSaveable { mutableStateOf(initial?.socJump ?: false) }
    var expanded by rememberSaveable { mutableStateOf(initial != null) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    // Saving the original sample separately keeps manual edits distinguishable from bridge data.
    var bridgeRecord by rememberSaveable { mutableStateOf(initial?.takeIf { it.bridge != null }?.let(JournalCodec::encodeRecord)) }
    fun applyReading(reading: BridgeReading) {
        soc = reading.soc?.plain().orEmpty()
        voltage = reading.voltageV?.plain().orEmpty()
        current = reading.currentA?.plain().orEmpty()
        power = reading.powerW?.plain().orEmpty()
        temperature = reading.temperatureC?.plain().orEmpty()
        charge = reading.chargeEnergyKwh?.plain().orEmpty()
        discharge = reading.dischargeEnergyKwh?.plain().orEmpty()
        time = requireNotNull(reading.collectedAt).atZone(zone).format(InputTimeFormat)
        bridgeRecord = JournalCodec.encodeRecord(Measurement(modules = (1..6).toSet(), soc = requireNotNull(reading.soc), bridge = reading))
        expanded = true
    }
    ScreenColumn {
        Text(stringResource(if (initial == null) R.string.new_record else R.string.edit_record), style = MaterialTheme.typography.headlineMedium)
        if (step != null) Text("${stringResource(R.string.checkpoint)} · ${moduleLabel(step.modules(model.journal))} · ${step.targetSoc.plain()}%",
            color = MaterialTheme.colorScheme.secondary)
        Panel(stringResource(R.string.choose_modules)) {
            Muted(stringResource(R.string.choose_hint))
            ModuleSelector(modules) { modulesList = it.toList() }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { modulesList = (1..6).toList() }) { Text(stringResource(R.string.all_six)) }
                TextButton(onClick = { modulesList = model.journal.oldModules.toList() }) { Text(stringResource(R.string.original)) }
                TextButton(onClick = { modulesList = model.journal.newModules.toList() }) { Text(stringResource(R.string.added)) }
            }
        }
        Panel {
            Muted(stringResource(R.string.bridge_help))
            if (model.journal.bridgeUrl.isBlank()) Muted(stringResource(R.string.bridge_unset))
            OutlinedButton(onClick = model::fetch, enabled = !model.fetching && model.journal.bridgeUrl.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (model.fetching) R.string.fetching else R.string.fetch))
            }
            model.reading?.let { reading -> BridgePreview(reading, ::applyReading) }
        }
        if (bridgeRecord != null) Muted(stringResource(R.string.bridge_attached))
        NumberField(soc, { soc = it }, R.string.soc)
        Panel(stringResource(R.string.phase)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Phase.entries.forEach { phase ->
                    FilterChip(selected = phaseName == phase.name, onClick = { phaseName = phase.name }, label = { Text(stringResource(phase.label())) })
                }
            }
        }
        OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text(stringResource(R.string.time)) },
            supportingText = { Text(stringResource(R.string.time_hint, zone.id)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        TextButton(onClick = { expanded = !expanded }) { Text("${if (expanded) "−" else "+"} ${stringResource(R.string.optional_values)}") }
        if (expanded) {
            NumberField(voltage, { voltage = it }, R.string.voltage)
            NumberField(current, { current = it }, R.string.current, signed = true)
            NumberField(power, { power = it }, R.string.power, signed = true)
            NumberField(temperature, { temperature = it }, R.string.temp, signed = true)
            NumberField(charge, { charge = it }, R.string.charge_total)
            NumberField(discharge, { discharge = it }, R.string.discharge_total)
            Muted(stringResource(R.string.power_hint))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(jump, onCheckedChange = { jump = it })
            Text(stringResource(R.string.jump))
        }
        OutlinedTextField(value = notes, onValueChange = { if (it.length <= 10_000) notes = it },
            label = { Text(stringResource(R.string.notes)) }, minLines = 3, modifier = Modifier.fillMaxWidth())
        if (invalid) Text(stringResource(R.string.invalid_record), color = MaterialTheme.colorScheme.error)
        Button(enabled = !model.busy, modifier = Modifier.fillMaxWidth(), onClick = {
            val record = runCatching {
                val local = LocalDateTime.parse(time.trim(), InputTimeFormat)
                val offsets = zone.rules.getValidOffsets(local)
                require(offsets.size == 1) { "Time must be unambiguous in this time zone" }
                Measurement(
                    id = initial?.id ?: java.util.UUID.randomUUID().toString(), recordedAt = local.toInstant(offsets.single()), timeZone = zone.id,
                    modules = modules, soc = requireNotNull(soc.number()), phase = Phase.valueOf(phaseName),
                    voltageV = voltage.number(), currentA = current.number(), powerW = power.number(), temperatureC = temperature.number(),
                    chargeEnergyKwh = charge.number(), dischargeEnergyKwh = discharge.number(), notes = notes, socJump = jump,
                    stepId = step?.id, bridge = bridgeRecord?.let { JournalCodec.decodeRecord(it).bridge },
                ).also { it.validate() }
            }.getOrNull()
            invalid = record == null
            if (record != null) model.save(record, onSaved)
        }) { Text(stringResource(R.string.save)) }
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.cancel)) }
    }
}

@Composable
private fun BridgePreview(reading: BridgeReading, onApply: (BridgeReading) -> Unit) {
    var now by remember(reading) { mutableStateOf(Instant.now()) }
    LaunchedEffect(reading) { while (true) { delay(1_000); now = Instant.now() } }
    val age = reading.collectedAt?.let { java.time.Duration.between(it, now).seconds }
    val usable = reading.isFresh && age != null && age in 0..180 && reading.soc?.let { it in 0.0..100.0 } == true
    Text(stringResource(if (usable) R.string.fresh else R.string.stale), color = if (usable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
    Text(reading.soc?.let { "${it.plain()}%" } ?: stringResource(R.string.no_soc), style = MaterialTheme.typography.headlineLarge)
    Muted(stringResource(R.string.sample_time, reading.collectedAt?.atZone(ZoneId.systemDefault())?.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XXX")) ?: "—"))
    Muted(listOfNotNull(reading.voltageV?.let { "${it.plain()} V" }, reading.currentA?.let { "${it.plain()} A" }, reading.powerW?.let { "${it.plain()} W" }, reading.temperatureC?.let { "${it.plain()} °C" }).joinToString(" · "))
    Button(onClick = { onApply(reading) }, enabled = usable) { Text(stringResource(R.string.apply_reading)) }
}

@Composable
private fun NumberField(value: String, onChange: (String) -> Unit, label: Int, signed: Boolean = false) {
    OutlinedTextField(value = value, onValueChange = onChange, label = { Text(stringResource(label)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (signed) KeyboardType.Text else KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
}

private fun String.number(): Double? = trim().takeIf { it.isNotEmpty() }?.replace(',', '.')?.toDouble()?.also { require(it.isFinite()) }
fun Double.plain(): String = java.math.BigDecimal.valueOf(this).stripTrailingZeros().toPlainString()
