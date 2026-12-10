package com.rcooler.jinkoequalizer

import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class JournalTest {
    private val t = Instant.parse("2026-01-01T00:00:00Z")
    private fun record(id: String = "record", modules: Set<Int> = setOf(1, 2, 3), soc: Double = 50.0) =
        Measurement(id = id, recordedAt = t, timeZone = "UTC", modules = modules, soc = soc)

    private fun invalid(block: () -> Unit) {
        try { block(); fail("Expected invalid input") } catch (_: IllegalArgumentException) { }
    }

    @Test fun moduleLabelsAndMeasurementValidation() {
        assertEquals("1–3", moduleLabel(setOf(3, 1, 2)))
        assertEquals("1, 3, 5", moduleLabel(setOf(5, 1, 3)))
        assertEquals("1, 2", moduleLabel(setOf(2, 1)))
        record().copy(currentA = -2.0, powerW = -10.0, voltageV = 0.0).validate()
        for (r in listOf(record(modules = setOf(1)), record(modules = setOf(1, 7)), record(soc = -0.1),
            record(soc = 100.1), record(soc = Double.NaN), record().copy(voltageV = -1.0),
            record().copy(currentA = Double.POSITIVE_INFINITY), record().copy(chargeEnergyKwh = -1.0),
            record().copy(stepId = "missing"))) invalid { r.validate() }
        invalid { Journal(oldModules = setOf(1, 2)).validate() }
        invalid { Journal(measurements = listOf(record(), record())).validate() }
    }

    @Test fun jsonRoundTripPreservesAllBridgeFieldsAndNulls() {
        val bridge = BridgeReading(t, t.plusSeconds(5), 5.0, true, "fresh ✓", 0.0, 52.5, -1.5,
            12.0, 21.0, 0.0, 9.0, "джерело", "device-1")
        val first = record().copy(voltageV = 0.0, currentA = -1.0, notes = "Привіт, 世界\n\"quoted\"", bridge = bridge)
        val second = record("second").copy(bridge = bridge.copy(collectedAt = null, ageSeconds = null,
            soc = null, voltageV = null, currentA = null, powerW = null, temperatureC = null,
            chargeEnergyKwh = null, dischargeEnergyKwh = null, source = null))
        val journal = Journal(listOf(first, second), setOf(1, 3, 5), "https://example.org/metrics", true)
        assertEquals(journal, JournalCodec.decode(JournalCodec.encode(journal)))
    }

    @Test fun cyclesRequireCorrectGroupAndChronologicalOrder() {
        val journal = Journal(oldModules = setOf(1, 3, 5))
        fun step(id: String, time: Long, modules: Set<Int>, phase: Phase, soc: Double) =
            record(id, modules, soc).copy(stepId = id, recordedAt = t.plusSeconds(time), phase = phase)
        val old = journal.oldModules; val new = journal.newModules
        val records = listOf(step("old-full-1", 10, old, Phase.FULL, 100.0),
            step("old-low", 9, old, Phase.LOW, 10.0), step("old-full-2", 30, old, Phase.FULL, 100.0),
            step("new-full-1", 1, old, Phase.FULL, 100.0), step("new-full-1", 2, new, Phase.FULL, 99.5),
            step("new-low", 3, new, Phase.LOW, 10.5), step("new-full-2", 4, new, Phase.FULL, 100.0))
        assertEquals(setOf("old-full-1", "new-full-1", "new-low", "new-full-2"), TestSteps.completed(journal.copy(measurements = records)))
        assertEquals(setOf("old-full-1", "old-low", "old-full-2", "new-full-1", "new-low", "new-full-2"),
            TestSteps.completed(journal.copy(measurements = records + step("old-low", 20, old, Phase.LOW, 10.0))))
    }

    @Test fun csvEscapesQuotesAndProtectsSpreadsheetFormulas() {
        val rows = listOf(record("later").copy(recordedAt = t.plusSeconds(1), notes = "  =SUM(1,2)\n\"x\""),
            record("earlier").copy(notes = "@command"))
        val csv = JournalCodec.csv(Journal(rows))
        assertTrue(csv.contains("\"'  =SUM(1,2)\n\"\"x\"\"\""))
        assertTrue(csv.contains("\"'@command\""))
        assertTrue(csv.indexOf("'@command") < csv.indexOf("'  =SUM"))
        assertTrue(csv.endsWith("\r\n"))
    }

    @Test fun rejectsInvalidSchemaAndDuplicateModulesOrIds() {
        val json = JournalCodec.encode(Journal(listOf(record())))
        invalid { JournalCodec.decode(JSONObject(json).put("schemaVersion", 2).toString()) }
        invalid { JournalCodec.decode(JSONObject(json).put("oldModules", JSONArray(listOf(1, 1, 3))).toString()) }
        invalid { JournalCodec.encode(Journal(listOf(record(), record()))) }
    }

    @Test fun urlValidationRequiresHttpsAndNoCredentialsQueryOrFragment() {
        assertEquals("https://example.org:8443/metrics", BridgeClient.validateUrl(" https://example.org:8443/metrics ").toString())
        for (url in listOf("http://example.org/metrics", "https:///metrics", "https://user:pass@example.org/metrics",
            "https://example.org/metrics?token=secret", "https://example.org/metrics#fragment", "not a url",
            "https://example.org:99999/metrics", "https://example.org:0/metrics")) {
            invalid { BridgeClient.validateUrl(url) }
        }
    }

    @Test fun rejectsUnrenderableImportedTimestamps() {
        for (date in listOf(Instant.MAX, Instant.MIN, Instant.parse("+10000-01-01T00:00:00Z"))) {
            assertTrue(runCatching { record().copy(recordedAt = date).validate() }.isFailure)
            val bridge = BridgeReading(date, t, 0.0, true, "fresh", 50.0, null, null,
                null, null, null, null, null, "device")
            assertTrue(runCatching { record().copy(bridge = bridge).validate() }.isFailure)
        }
    }

    @Test fun boundedReadsRejectOversizeInputAndPreserveExactLimit() {
        assertArrayEquals(byteArrayOf(1, 2, 3), byteArrayOf(1, 2, 3).inputStream().readBounded(3))
        invalid { byteArrayOf(1, 2, 3, 4).inputStream().readBounded(3) }
        assertArrayEquals(byteArrayOf(), byteArrayOf().inputStream().readBounded(3))
    }
}
