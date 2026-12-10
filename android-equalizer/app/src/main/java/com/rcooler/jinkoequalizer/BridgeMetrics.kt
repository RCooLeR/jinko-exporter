package com.rcooler.jinkoequalizer

import java.time.Instant
import java.util.Locale

data class BridgeReading(
    val collectedAt: Instant?, val fetchedAt: Instant, val ageSeconds: Double?,
    val isFresh: Boolean, val freshnessReason: String, val soc: Double?,
    val voltageV: Double?, val currentA: Double?, val powerW: Double?,
    val temperatureC: Double?, val chargeEnergyKwh: Double?, val dischargeEnergyKwh: Double?,
    val source: String?, val deviceId: String,
)

object BridgeMetrics {
    private data class Sample(val name: String, val labels: Map<String, String>, val value: Double)
    private val wanted = setOf("BMS_SOC", "B_LEFT_CAP1", "BMS_B_V1", "B_V1", "B_C1", "B_P1", "BMST", "B_T1", "T_CG_N1", "T_DCG_N1")

    fun parse(text: String, fetchedAt: Instant = Instant.now(), maxAgeSeconds: Double = 180.0): BridgeReading {
        require(text.length <= 2_000_000) { "Metrics response is too large" }
        require(maxAgeSeconds.isFinite() && maxAgeSeconds >= 0) { "Invalid freshness limit" }
        val samples = text.lineSequence().mapNotNull(::parseLine).toList()
        val values = samples.filter { it.name == "solar_metric" && it.labels["key"]?.uppercase(Locale.ROOT) in wanted && it.labels["group"]?.lowercase(Locale.ROOT) in setOf("battery", "bms", "temperature") }
        require(values.isNotEmpty()) { "No usable battery metrics found" }
        val identities = values.map { (it.labels["device_sn"] ?: "") to it.labels["source"] }.toSet()
        require(identities.size == 1 && identities.first().first.isNotBlank()) { "Battery metrics have missing or ambiguous inverter identity" }
        val (device, source) = identities.first()
        fun matching(sample: Sample): Boolean = sample.labels["device_sn"] == device && sample.labels["source"] == source
        fun health(name: String): Double? {
            val matches = samples.filter { it.name == name && matching(it) }
            require(matches.size <= 1) { "Duplicate inverter health metrics" }
            return matches.singleOrNull()?.value
        }
        fun metric(key: String, group: String, unit: String): Double? {
            val matches = values.filter { it.labels["key"]?.equals(key, true) == true && it.labels["group"]?.equals(group, true) == true && it.labels["unit"]?.equals(unit, true) == true }
            require(matches.size <= 1) { "Duplicate battery metric" }
            return matches.singleOrNull()?.value
        }
        val timestamp = health("solar_last_update_timestamp_seconds")
        val collectedAt = timestamp?.takeIf { it > 0 && it < 253402300800.0 }?.let {
            try { Instant.ofEpochSecond(it.toLong(), ((it - it.toLong()) * 1_000_000_000).toLong()) } catch (_: Exception) { null }
        }
        val age = collectedAt?.let { (fetchedAt.epochSecond - it.epochSecond).toDouble() + (fetchedAt.nano - it.nano) / 1e9 }
        val up = health("solar_up")
        val reason = when {
            up != 1.0 -> "Inverter poll is not successful"
            age == null -> "Inverter source sync time is unavailable"
            age < 0 -> "Inverter source sync time is in the future"
            age > maxAgeSeconds -> "Inverter data is stale"
            else -> "Inverter data is fresh"
        }
        return BridgeReading(collectedAt, fetchedAt, age, reason == "Inverter data is fresh", reason,
            metric("BMS_SOC", "bms", "%") ?: metric("B_left_cap1", "battery", "%"),
            metric("BMS_B_V1", "bms", "V") ?: metric("B_V1", "battery", "V"),
            metric("B_C1", "battery", "A"), metric("B_P1", "battery", "W"),
            metric("BMST", "bms", "C") ?: metric("B_T1", "temperature", "C"),
            metric("t_cg_n1", "battery", "kWh"), metric("t_dcg_n1", "battery", "kWh"), source, device)
    }

    private fun parseLine(line: String): Sample? {
        val s = line.trim()
        if (s.isEmpty() || s.startsWith('#')) return null
        val nameEnd = s.indexOfFirst { it == '{' || it.isWhitespace() }
        if (nameEnd < 0) return null
        val name = s.substring(0, nameEnd)
        if (name !in setOf("solar_metric", "solar_up", "solar_last_update_timestamp_seconds")) return null
        var i = nameEnd
        val labels = mutableMapOf<String, String>()
        if (s[i] == '{') {
            i++
            while (true) {
                while (i < s.length && (s[i].isWhitespace() || s[i] == ',')) i++
                require(i < s.length) { "Malformed metric labels" }
                if (s[i] == '}') { i++; break }
                val start = i
                while (i < s.length && (s[i].isLetterOrDigit() || s[i] == '_')) i++
                require(i > start) { "Malformed metric labels" }
                val key = s.substring(start, i)
                while (i < s.length && s[i].isWhitespace()) i++
                require(i < s.length && s[i++] == '=') { "Malformed metric labels" }
                while (i < s.length && s[i].isWhitespace()) i++
                require(i < s.length && s[i++] == '"') { "Malformed metric labels" }
                val value = StringBuilder()
                var closed = false
                while (i < s.length) {
                    val c = s[i++]
                    if (c == '"') { closed = true; break }
                    if (c == '\\') {
                        require(i < s.length) { "Malformed metric labels" }
                        value.append(when (s[i++]) { 'n' -> '\n'; '\\' -> '\\'; '"' -> '"'; else -> throw IllegalArgumentException("Malformed metric label escape") })
                    } else value.append(c)
                }
                require(closed && labels.put(key, value.toString()) == null) { "Malformed metric labels" }
                while (i < s.length && s[i].isWhitespace()) i++
                require(i < s.length && (s[i] == ',' || s[i] == '}')) { "Malformed metric labels" }
            }
        }
        val number = s.substring(i).trim().substringBefore(' ').substringBefore('\t').toDoubleOrNull() ?: return null
        if (!number.isFinite()) return null
        return Sample(name, labels, number)
    }
}
