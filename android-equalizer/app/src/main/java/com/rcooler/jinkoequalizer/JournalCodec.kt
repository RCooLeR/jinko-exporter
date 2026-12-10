package com.rcooler.jinkoequalizer

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

object JournalCodec {
    const val MAX_BYTES = 8_000_000

    fun encodeRecord(record: Measurement): String = recordJson(record).toString()
    fun decodeRecord(text: String): Measurement = readRecord(JSONObject(text)).also { it.validate() }

    fun encode(journal: Journal): String {
        journal.validate()
        return JSONObject().put("schemaVersion", 1).put("oldModules", JSONArray(journal.oldModules.sorted()))
            .put("bridgeUrl", journal.bridgeUrl).put("preparationConfirmed", journal.preparationConfirmed)
            .put("measurements", JSONArray(journal.measurements.map(::recordJson))).toString(2)
    }

    fun decode(text: String): Journal {
        require(text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "Journal file is too large" }
        val root = JSONObject(text)
        require(root.getInt("schemaVersion") == 1) { "Unsupported journal version" }
        val records = root.getJSONArray("measurements")
        require(records.length() <= 20_000) { "Journal has too many records" }
        return Journal(
            measurements = (0 until records.length()).map { readRecord(records.getJSONObject(it)) },
            oldModules = readModules(root.getJSONArray("oldModules")),
            bridgeUrl = root.getString("bridgeUrl"),
            preparationConfirmed = root.getBoolean("preparationConfirmed"),
        ).also { it.validate() }
    }

    fun csv(journal: Journal): String {
        val header = listOf("recorded_at_utc", "time_zone", "modules", "soc_percent", "phase", "voltage_v", "current_a",
            "power_w_positive_discharge", "temperature_c", "charge_total_kwh", "discharge_total_kwh", "soc_jump",
            "test_step", "origin", "bridge_collected_at_utc", "bridge_source", "notes")
        val rows = journal.measurements.sortedBy { it.recordedAt }.map { r ->
            listOf(r.recordedAt, r.timeZone, r.modules.sorted().joinToString("+"), r.soc, r.phase,
                r.voltageV, r.currentA, r.powerW, r.temperatureC, r.chargeEnergyKwh, r.dischargeEnergyKwh,
                r.socJump, r.stepId, if (r.bridge == null) "manual" else "bridge-assisted",
                r.bridge?.collectedAt, r.bridge?.source, r.notes)
        }
        return (listOf(header) + rows).joinToString("\r\n", postfix = "\r\n") { row ->
            row.joinToString(",") { value ->
                var text = value?.toString().orEmpty()
                // Protect free text when the export is opened in a spreadsheet.
                if (value is String && text.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) text = "'$text"
                "\"${text.replace("\"", "\"\"")}\""
            }
        }
    }

    private fun recordJson(r: Measurement): JSONObject = JSONObject().apply {
        put("id", r.id); put("recordedAt", r.recordedAt.toString()); put("timeZone", r.timeZone)
        put("modules", JSONArray(r.modules.sorted())); put("soc", r.soc); put("phase", r.phase.name)
        put("voltageV", r.voltageV); put("currentA", r.currentA); put("powerW", r.powerW)
        put("temperatureC", r.temperatureC); put("chargeEnergyKwh", r.chargeEnergyKwh)
        put("dischargeEnergyKwh", r.dischargeEnergyKwh); put("socJump", r.socJump)
        put("notes", r.notes); put("stepId", r.stepId)
        r.bridge?.let { b -> put("bridge", JSONObject().apply {
            put("collectedAt", b.collectedAt?.toString()); put("fetchedAt", b.fetchedAt.toString())
            put("ageSeconds", b.ageSeconds); put("isFresh", b.isFresh); put("freshnessReason", b.freshnessReason)
            put("soc", b.soc); put("voltageV", b.voltageV); put("currentA", b.currentA); put("powerW", b.powerW)
            put("temperatureC", b.temperatureC); put("chargeEnergyKwh", b.chargeEnergyKwh)
            put("dischargeEnergyKwh", b.dischargeEnergyKwh); put("source", b.source); put("deviceId", b.deviceId)
        }) }
    }

    private fun readRecord(o: JSONObject) = Measurement(
        id = o.getString("id"), recordedAt = Instant.parse(o.getString("recordedAt")), timeZone = o.getString("timeZone"),
        modules = readModules(o.getJSONArray("modules")), soc = o.getDouble("soc"), phase = Phase.valueOf(o.getString("phase")),
        voltageV = o.number("voltageV"), currentA = o.number("currentA"), powerW = o.number("powerW"),
        temperatureC = o.number("temperatureC"), chargeEnergyKwh = o.number("chargeEnergyKwh"),
        dischargeEnergyKwh = o.number("dischargeEnergyKwh"), socJump = o.getBoolean("socJump"),
        notes = o.getString("notes"), stepId = o.string("stepId"), bridge = o.optJSONObject("bridge")?.let(::readBridge),
    )

    private fun readBridge(o: JSONObject) = BridgeReading(
        collectedAt = o.string("collectedAt")?.let(Instant::parse), fetchedAt = Instant.parse(o.getString("fetchedAt")),
        ageSeconds = o.number("ageSeconds"), isFresh = o.getBoolean("isFresh"), freshnessReason = o.getString("freshnessReason"),
        soc = o.number("soc"), voltageV = o.number("voltageV"), currentA = o.number("currentA"), powerW = o.number("powerW"),
        temperatureC = o.number("temperatureC"), chargeEnergyKwh = o.number("chargeEnergyKwh"),
        dischargeEnergyKwh = o.number("dischargeEnergyKwh"), source = o.string("source"), deviceId = o.getString("deviceId"),
    )

    private fun readModules(a: JSONArray): Set<Int> = (0 until a.length()).map { a.getInt(it) }.also {
        require(it.distinct().size == it.size) { "Duplicate module numbers" }
    }.toSet()
    private fun JSONObject.number(key: String): Double? = if (isNull(key)) null else getDouble(key).also {
        require(it.isFinite()) { "Invalid numeric value" }
    }
    private fun JSONObject.string(key: String): String? = if (isNull(key)) null else getString(key)
}
