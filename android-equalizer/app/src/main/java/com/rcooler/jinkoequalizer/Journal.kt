package com.rcooler.jinkoequalizer

import java.time.Instant
import java.time.ZoneId
import java.util.UUID

enum class Phase { BASELINE, CHARGING, FULL, DISCHARGING, LOW, OBSERVATION }

data class Measurement(
    val id: String = UUID.randomUUID().toString(),
    val recordedAt: Instant = Instant.now(),
    val timeZone: String = ZoneId.systemDefault().id,
    val modules: Set<Int>,
    val soc: Double,
    val phase: Phase = Phase.BASELINE,
    val voltageV: Double? = null,
    val currentA: Double? = null,
    val powerW: Double? = null,
    val temperatureC: Double? = null,
    val chargeEnergyKwh: Double? = null,
    val dischargeEnergyKwh: Double? = null,
    val socJump: Boolean = false,
    val notes: String = "",
    val stepId: String? = null,
    val bridge: BridgeReading? = null,
) {
    fun validate() {
        require(id.isNotBlank()) { "Missing record ID" }
        require(modules.size in 2..6 && modules.all { it in 1..6 }) { "Select 2 to 6 modules" }
        require(soc.isFinite() && soc in 0.0..100.0) { "SOC must be between 0 and 100%" }
        require(listOf(voltageV, currentA, powerW, temperatureC, chargeEnergyKwh, dischargeEnergyKwh)
            .all { it == null || it.isFinite() }) { "Measurements must be finite numbers" }
        require(voltageV == null || voltageV >= 0) { "Voltage cannot be negative" }
        require(listOf(chargeEnergyKwh, dischargeEnergyKwh).all { it == null || it >= 0 }) { "Energy counters cannot be negative" }
        require(notes.length <= 10_000) { "Notes are too long" }
        require(stepId == null || stepId in TestSteps.ids) { "Unknown test step" }
        val zone = ZoneId.of(timeZone)
        require(recordedAt.atZone(zone).year in 1..9999) { "Date is outside the supported range" }
        bridge?.let { sample ->
            require(sample.fetchedAt.atZone(zone).year in 1..9999 &&
                (sample.collectedAt == null || sample.collectedAt.atZone(zone).year in 1..9999)) { "Invalid bridge date" }
            require(listOf(sample.ageSeconds, sample.soc, sample.voltageV, sample.currentA, sample.powerW,
                sample.temperatureC, sample.chargeEnergyKwh, sample.dischargeEnergyKwh).all { it == null || it.isFinite() }) { "Invalid bridge value" }
        }
    }
}

data class Journal(
    val measurements: List<Measurement> = emptyList(),
    val oldModules: Set<Int> = setOf(1, 2, 3),
    val bridgeUrl: String = "",
    val preparationConfirmed: Boolean = false,
) {
    val newModules: Set<Int> get() = (1..6).toSet() - oldModules
    fun validate() {
        require(oldModules.size == 3 && oldModules.all { it in 1..6 }) { "Choose exactly three original modules" }
        require(measurements.size <= 20_000) { "Journal has too many records" }
        require(measurements.map { it.id }.distinct().size == measurements.size) { "Duplicate record IDs" }
        measurements.forEach { it.validate() }
    }
}

data class TestStep(val id: String, val group: String, val phase: Phase, val targetSoc: Double) {
    fun modules(journal: Journal): Set<Int> = when (group) {
        "old" -> journal.oldModules
        "new" -> journal.newModules
        else -> (1..6).toSet()
    }
    fun matches(record: Measurement, journal: Journal): Boolean = record.stepId == id &&
        record.modules == modules(journal) && record.phase == phase &&
        if (targetSoc == 100.0) record.soc >= 99.5 else record.soc <= 10.5
}

object TestSteps {
    val all = listOf(
        TestStep("old-full-1", "old", Phase.FULL, 100.0),
        TestStep("old-low", "old", Phase.LOW, 10.0),
        TestStep("old-full-2", "old", Phase.FULL, 100.0),
        TestStep("new-full-1", "new", Phase.FULL, 100.0),
        TestStep("new-low", "new", Phase.LOW, 10.0),
        TestStep("new-full-2", "new", Phase.FULL, 100.0),
    )
    val ids = all.map { it.id }.toSet()

    // Each group has its own chronological cycle. Never complete a cycle from an older reading.
    fun completed(journal: Journal): Set<String> = buildSet {
        for (group in listOf("old", "new")) {
            var previous: Instant? = null
            for (step in all.filter { it.group == group }) {
                val record = journal.measurements.filter { step.matches(it, journal) &&
                    (previous == null || it.recordedAt.isAfter(previous)) }
                    .minByOrNull { it.recordedAt } ?: break
                add(step.id)
                previous = record.recordedAt
            }
        }
    }
}

fun moduleLabel(modules: Set<Int>): String {
    val sorted = modules.sorted()
    return if (sorted.size > 2 && sorted.last() - sorted.first() + 1 == sorted.size)
        "${sorted.first()}–${sorted.last()}" else sorted.joinToString(", ")
}
