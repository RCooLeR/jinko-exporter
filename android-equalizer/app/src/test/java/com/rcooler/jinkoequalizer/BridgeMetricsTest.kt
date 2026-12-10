package com.rcooler.jinkoequalizer

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class BridgeMetricsTest {
    private val now = Instant.ofEpochSecond(1000)
    private fun metric(key: String, group: String, unit: String, value: String, device: String = "inv", source: String = ",source=\"jinko\"") =
        "solar_metric{device_sn=\"$device\"$source,group=\"$group\",key=\"$key\",unit=\"$unit\"} $value\n"
    private fun health(up: Int = 1, time: Long = 950, device: String = "inv", source: String = ",source=\"jinko\"") =
        "solar_up{device_sn=\"$device\"$source} $up\nsolar_last_update_timestamp_seconds{device_sn=\"$device\"$source} $time\n"

    @Test fun mapsCanonicalValuesAndPrefersBms() {
        val text = health() + metric("bms_soc", "bms", "%", "7.2e1") + metric("B_left_cap1", "battery", "%", "70") +
            metric("BMS_B_V1", "bms", "V", "52.1") + metric("B_V1", "battery", "V", "51") +
            metric("B_C1", "battery", "A", "-2") + metric("B_P1", "battery", "W", "100") +
            metric("BMST", "bms", "C", "25") + metric("t_cg_n1", "battery", "kWh", "0") + metric("t_dcg_n1", "battery", "kWh", "4")
        val r = BridgeMetrics.parse(text, now)
        assertTrue(r.isFresh); assertEquals(50.0, r.ageSeconds!!, 0.0)
        assertEquals(72.0, r.soc!!, 0.0); assertEquals(52.1, r.voltageV!!, 0.0)
        assertEquals(-2.0, r.currentA!!, 0.0); assertEquals(100.0, r.powerW!!, 0.0)
        assertEquals(25.0, r.temperatureC!!, 0.0); assertEquals(0.0, r.chargeEnergyKwh!!, 0.0)
        assertEquals(4.0, r.dischargeEnergyKwh!!, 0.0)
    }

    @Test fun failedPollAndStaleSyncCannotBeKeptFreshByShelly() {
        val value = metric("B_left_cap1", "battery", "%", "0")
        val shelly = "solar_grid_load_up{device_sn=\"inv\",source=\"jinko\"} 1\nsolar_grid_load_last_update_timestamp_seconds{device_sn=\"inv\",source=\"jinko\"} 1000\n"
        assertFalse(BridgeMetrics.parse(health(0) + value + shelly, now).isFresh)
        assertFalse(BridgeMetrics.parse(health(time = 500) + value + shelly, now).isFresh)
        assertFalse(BridgeMetrics.parse(value + shelly, now).isFresh)
    }

    @Test fun sourceLabelCanBeDroppedAndEscapesAreDecoded() {
        val r = BridgeMetrics.parse(health(device = "in\\\"v", source = "") + metric("B_V1", "battery", "V", "0", "in\\\"v", ""), now)
        assertEquals("in\"v", r.deviceId); assertNull(r.source); assertTrue(r.isFresh)
        assertEquals(0.0, r.voltageV!!, 0.0); assertNull(r.soc)
    }

    @Test fun ignoresNonfiniteValuesAndUnvalidatedCurrent() {
        val r = BridgeMetrics.parse(health() + metric("B_V1", "battery", "V", "0") + metric("BMS_SOC", "bms", "%", "NaN") + metric("BMS_B_C1", "bms", "A", "+Inf"), now)
        assertNull(r.soc); assertNull(r.currentA)
    }

    @Test fun rejectsAmbiguousDevicesAndUnusableInput() {
        for (text in listOf("hello", health() + metric("B_V1", "battery", "V", "1") + metric("B_V1", "battery", "V", "2", "other"))) {
            try { BridgeMetrics.parse(text, now); fail("Expected invalid response") } catch (_: IllegalArgumentException) { }
        }
    }

    @Test fun keepsBridgeNormalizedEnergyForBothFirmwareVersions() {
        for ((charged, discharged) in listOf(1230.2 to 1259.3, 1230.0 to 1260.0)) {
            val reading = BridgeMetrics.parse(health() + metric("BMS_SOC", "bms", "%", "56") +
                metric("t_cg_n1", "battery", "kWh", charged.toString()) +
                metric("t_dcg_n1", "battery", "kWh", discharged.toString()), now)
            assertTrue(reading.isFresh)
            assertEquals(charged, reading.chargeEnergyKwh!!, 0.0)
            assertEquals(discharged, reading.dischargeEnergyKwh!!, 0.0)
        }
    }

    @Test fun unavailableEnergyDoesNotHideFreshBatteryStateOrInventZero() {
        val reading = BridgeMetrics.parse(health() + metric("BMS_SOC", "bms", "%", "56") +
            metric("BMS_B_V1", "bms", "V", "594"), now)
        assertTrue(reading.isFresh)
        assertEquals(56.0, reading.soc!!, 0.0)
        assertEquals(594.0, reading.voltageV!!, 0.0)
        assertNull(reading.chargeEnergyKwh)
        assertNull(reading.dischargeEnergyKwh)
    }
}
