# Collected Data

The bridge normalizes source responses into one snapshot shape. Numeric telemetry becomes measurement metrics and Home Assistant metric sensors. Non-numeric metadata is kept as snapshot metadata and, when MQTT is enabled, as diagnostic entities. The six optional raw Modbus metadata fields below also have an explicitly allowlisted Prometheus info family; arbitrary metadata is not exported as labels.

## Snapshot Shape

The `fetch` command prints the normalized snapshot:

```json
{
  "source": "jinko",
  "device_sn": "SYNTHETIC_INV_001",
  "parent_sn": "LOGGER123",
  "device_id": "100000001",
  "site_id": "200000001",
  "collected_at": "2026-05-06T12:00:00Z",
  "metrics": [
    {
      "group": "grid",
      "key": "PG_Pt1",
      "name": "Total Grid Power",
      "unit": "W",
      "value": 1234
    }
  ],
  "meta": {
    "base_url": "https://globalapi.solarmanpv.com"
  }
}
```

## Metric Fields

| Field | Meaning |
| --- | --- |
| `group` | Logical metric group such as `grid`, `battery`, `electric`, or `alert`. |
| `key` | Stable source or canonical key. Metrics recognized by the shared Jinko dictionary use the same key across Jinko, Solarman, and local Modbus. |
| `name` | Human-readable metric name. Home Assistant uses this as the default sensor name. |
| `unit` | Source unit, normalized for common Home Assistant units. |
| `value` | Numeric value as `float64`. Non-numeric source fields are skipped. |

## Source Behavior

### Jinko

The Jinko parser reads:

- `deviceSn`
- `parDeviceSn`
- `deviceId`
- `siteId`
- `collectionTime`
- numeric values from `paramCategoryList[].fieldList[]`

For each field, the bridge prefers `orgValue`, falls back to `value`, parses the result as a number, and skips the field when parsing fails.

`collected_at` is the upstream `collectionTime`, never the time an HTTP response
arrived. Missing or invalid timestamps are rejected. Jinko fetches reject data
older than `JINKO_MAX_DATA_AGE` (default `15m`) or over one minute in the future.

Jinko metric keys are normalized this way:

- `storageName` is preferred as the metric `key`.
- If `storageName` is missing, the displayed field name is sanitized.
- Known Jinko keys and names are canonicalized into stable groups, names, and units.

### Solarman

The Solarman parser reads `dataList` from `/device/v1.0/currentData` and accepts common point fields:

- key: `key`, `dataKey`, `id`, or `sn`
- name: `name`, `dataName`, `title`, or `paramName`
- unit: `unit` or `dataUnit`
- value: `value` or `val`

The response must include a successful result, `collectionTime` as Unix seconds,
and `deviceState`. Online (`1`) and alarm (`2`) data can be accepted; offline (`3`),
missing, or unknown states are rejected. The bridge preserves `collectionTime`
as `collected_at` and rejects timestamps older than `SOLARMAN_MAX_DATA_AGE`
(default `15m`), missing/invalid timestamps, or timestamps over one minute in the
future. These fields are defined by the [Solarman currentData API](https://doc.solarmanpv.com/en/Device%20interface/3.3Real-time%20device%20data).

A successful HTTP response can contain the last cached readings of an inverter
that has been off for days. Such a response cannot refresh the bridge's last
successful update or MQTT state. Priority selection tries the next source after
a rejected snapshot. If every inverter source fails, inverter poll health
becomes `0` and readiness fails. MQTT inverter entities become unavailable;
independently polled Shelly entities can remain available. Prometheus retains the last accepted readings
with their original timestamp and an increasing `data_age_seconds`; on a cold
start with no accepted snapshot, no inverter readings are emitted. Identical
numeric values alone are not treated as stale: timestamps and device state
determine validity, so valid zero production at night remains valid.

Solarman groups are inferred from the key and name, but every point recognized by the shared Jinko metric dictionary is always canonicalized to that dictionary's key, group, name, and unit. Unrecognized Solarman-only points remain available in compatibility mode. `SOLARMAN_CANONICAL_JINKO_METRICS=true` is the legacy-named strict-surface switch: it filters those unknown points and keeps only metrics in the shared dictionary. If the option is not set, it defaults to `EXPORTER_METRICS_DROP_SOURCE_LABEL`.

For the two-MPPT PV surface, Jinko, known Solarman points, and local Modbus use the same canonical identities: `DP1`/`DP2` (`electric`, `DC Power PV1`/`DC Power PV2`, `W`), `DV1`/`DV2` (`electric`, `DC Voltage PV1`/`DC Voltage PV2`, `V`), `DC1`/`DC2` (`electric`, `DC Current PV1`/`DC Current PV2`, `A`), and `S_P_T` (`electric`, `Total Solar Power`, `W`). This shared key/group/name/unit contract is what lets one Home Assistant entity set and one Prometheus label set survive source failover.

For a source-independent priority deployment, set `EXPORTER_METRICS_DROP_SOURCE_LABEL=true`. Unless explicitly overridden, that setting also enables `EXPORTER_SOURCE_PROJECT_FAILOVER_METRICS` and strict shared-dictionary filtering through `SOLARMAN_CANONICAL_JINKO_METRICS`. After the primary surface has been learned, a matching fallback metric is published with the primary surface's group, key, name, and unit; fallback-only ordinary telemetry is omitted. Together, stable labels and removal of the `source` label prevent separate source-specific Prometheus series from appearing as duplicate lines in Grafana. Warning/alarm/fault metrics are not projected onto the primary telemetry surface and retain their source-local domains.

Home Assistant Discovery can persist the corresponding schema independently with `MQTT_DISCOVERY_STATE_FILE`. The configured first-priority source contributes a monotonic ordinary metric surface; a cold fallback cannot add fallback-only ordinary entities. Source-local warning/alarm/fault metrics and Shelly `grid_load` metrics form separate monotonic unions. Ordinary values missing from the current snapshot are explicitly `null`, and missing-safe templates make those entities `unknown` without treating absence as zero or producing template warnings. Alert entities instead combine global bridge availability with an exact manifest-derived source/key condition: a finite zero remains `0`/`OFF`, a non-zero value is active, and an inactive source, missing key, or non-finite value is `unavailable`. This persistence changes only retained MQTT entity ownership and state shaping; it does not change the normalized snapshot returned by `fetch` or the source-selection behavior used by Prometheus.

### Optional Raw Modbus Metadata

`MODBUS_METADATA_ENABLED` is **true by default** after the complete target
capture in Stage 31. Set false to omit these four cached FC03 reads. They add
six `Snapshot.Meta` strings, not numeric measurements:

| Metadata key | Source | Exact format |
| --- | --- | --- |
| `protocol_version_hex` | R2 | Four uppercase hexadecimal digits; leading zeros retained. |
| `control_firmware_words` | R14, R15 | `XXXX-XXXX`, raw words in register order. |
| `communication_firmware_words` | R16, R17, R18 | `XXXX-XXXX-XXXX`, raw words in register order. |
| `bootloader_version_hex` | R11 low byte | Two uppercase hexadecimal digits. |
| `assistant_version_hex` | R11 high byte | Two uppercase hexadecimal digits. |
| `battery_input_code` | R24 | Raw decimal code `0` through `4`; not an inferred battery count. |

The source never converts a version such as `0104` into decimal `104` or `260`,
nor manufactures a cloud `MAIN`/`HMI` value. A successful acquisition is cached
for the client lifetime and copied into each fresh snapshot. Core numeric
metric count is unaffected by these strings; the separately validated BMS
subset brings it to 97. Shelly enrichment remains independent.

MQTT preserves these exact strings, with stable diagnostic entity IDs.
Missing metadata on source fallback is absent/unknown, not zero or retained
as a fresh reading. Inverter-down availability still applies even if Shelly
is healthy. Existing cached MQTT metadata may remain in an offline payload;
that does not make the corresponding HA entity available.

Prometheus emits at most six samples per device in
`solar_device_metadata_info{source,device_sn,key,value}=1` (using the configured
prefix and omitting `source` when source labels are disabled). Only the six
exact keys and formats above are accepted. URLs, tokens, arbitrary `Meta`,
malformed values and missing fields are omitted. This info family is suppressed
when inverter poll health is down, including when an independent Shelly poll
succeeds. The numeric telemetry family's existing retention behavior is
unchanged.

### Lossless Jinko Cloud Metadata

The Jinko parser also preserves eight explicit string storage keys as separate
cloud metadata. It does not derive or alias the raw Modbus metadata above.

| Jinko storage key | Snapshot metadata key |
| --- | --- |
| `PTCv1` | `cloud_protocol_version` |
| `MAIN` | `cloud_main_firmware` |
| `HMI` | `cloud_hmi_firmware` |
| `CBAMSV` | `cloud_assistant_version` |
| `CBAVM` | `cloud_bootloader_version` |
| `L_B_H_V_N` | `cloud_battery_hardware_version` |
| `L_B_H_V_N2` | `cloud_battery2_hardware_version` |
| `BAT_FAC` | `cloud_battery_manufacturer` |

Nonempty `orgValue` takes precedence over `value`; accepted strings remain
byte-for-byte unchanged, including leading zeros and `FFFF`. No sentinel or
manufacturer meaning is inferred. Blank/control-containing/over-128-byte text
is omitted. Conflicting or invalid duplicate occurrences suppress that key for
the snapshot. Non-string JSON is not coerced. Existing numeric version metrics
are retained for compatibility; use the text metadata for the exact version.

These fields appear in normalized fetch output and MQTT diagnostic discovery
when the discovery ownership policy permits them (for example, Jinko primary).
Persisted Modbus-primary discovery still excludes cloud-only fallback metadata.
The Prometheus raw-Modbus info allowlist intentionally does not export them.

### Shelly `grid_load` Enrichment

Shelly Pro 3EM support is an optional independent meter, not an inverter-source
candidate. In `serve` mode, a separate polling loop reads `EM.GetStatus`,
`EMData.GetStatus`, and optional `Temperature.GetStatus?id=0` at
`EXPORTER_POLL_INTERVAL`. It continues while inverter
requests fail or wait for cloud request pacing, including cold starts with the
inverter off. Every available value below keeps group `grid_load`. Shelly
success cannot mark the inverter online or refresh its collection timestamp;
a Shelly failure cannot take a working inverter offline. Each stream has its
own health and freshness. The one-shot `fetch` command retains sequential
enrichment after a successful inverter snapshot.

| Surface | Keys | Maximum |
| --- | --- | ---: |
| Per-phase live values for `l1`, `l2`, and `l3` | `<phase>_voltage`, `<phase>_current`, `<phase>_power`, `<phase>_apparent_power`, `<phase>_power_factor`, `<phase>_frequency` | 18 |
| Whole-meter live values | `neutral_current`, `total_current`, `total_power`, `total_apparent_power` | 4 |
| Per-phase energy for `l1`, `l2`, and `l3` | `<phase>_energy_total`, `<phase>_returned_energy_total` | 6 |
| Whole-meter energy | `energy_total`, `returned_energy_total` | 2 |
| Internal device temperature | `internal_temperature` | 1 |

The maximum surface is 31 metrics. Shelly RPC fields are optional, so a valid
response can contain fewer; unavailable values are omitted rather than filled
with zero. Power is reported in `W`, apparent power in `VA`, voltage in `V`,
current in `A`, frequency in `Hz`, power factor with an empty unit, and Shelly
active/returned energy is converted from `Wh` to `kWh`.

Internal temperature uses the Celsius `tC` value from
[`Temperature.GetStatus`](https://shelly-api-docs.shelly.cloud/gen2/ComponentsAndServices/Temperature/)
for component `temperature:0`, independently of `SHELLY_GRID_LOAD_EM_ID`.
It measures the Shelly device, not ambient air or the inverter. A missing/null
value, sensor error, invalid response, unsupported RPC, or failed request omits
only this diagnostic metric; electrical readings remain available. Each poll
reads it afresh, without caching or substituting zero. The request uses the
same `SHELLY_GRID_LOAD_TIMEOUT` limit as the electrical RPC calls.

For compatibility, the displayed grid-load metrics keep the inverter identity. Consequently,
the Prometheus `source` label on a `grid_load` metric, when enabled, is
`modbus`, `jinko`, or `solarman`—it is **not** `shelly_grid_load`. The
`group="grid_load"` label is the stable marker that the value originated from
the configured Shelly. With `EXPORTER_METRICS_DROP_SOURCE_LABEL=true`, the
source label is absent as expected. Before the first inverter response, the
first configured source and a configured inverter serial (or `unknown`) seed
these labels; the Shelly IP is never substituted for an inverter serial.
Shelly metrics are not canonical fallback projections. Use
`solar_grid_load_up` and `solar_grid_load_data_age_seconds` to determine whether
they are current, not inverter `solar_up` or `solar_data_age_seconds`.

### Local Modbus

The target-locked local profile is intentionally smaller than the cloud sources. It uses only fixed FC03 read operations and field-specific validation of reviewed values. The BMS mirror bank R210-218 is marked R/W in the maps; the explicit Stage-31 exception permits its one fixed read, never any write. Evidence differs by range: most production fields have target-live validation, while repeated complete target fetches prove transport and narrow decoder acceptance for registers 551-552 without yet retaining their exact raw words or a simultaneous relay-state bracket. The exact evidence status and accepted domain for every range are recorded in the [Modbus validation ledger](./modbus-validation.md); hardware- and condition-dependent gaps are tracked in the [Modbus validation backlog](./modbus-backlog.md). Register numbers below are zero-based **decimal** addresses; hexadecimal equivalents are included to make the wire ranges unambiguous.

| Decimal register read | Hex register read | Metric key(s) | Conversion |
| --- | --- | --- |
| `133` | `0x0085` | none (generator zero-domain gate) | must equal the exact live-observed raw value `0x0000` to publish generator metrics; other values omit the generator group only; the mutable value is re-read and is not cached or emitted |
| `500-505` | `0x01F4-0x01F9` | `DEYE_MODBUS_R500_RUN_STATE` | only register 500 is emitted as a source-local group `status`, empty-unit U16 enum: 0 standby, 1 self-check, 2 normal, 3 alarm, 4 fault, 5 activating; codes above 5 reject the snapshot and registers 501-505 are ignored |
| `514-529` | `0x0202-0x0211` | `Etdy_cg1`, `Etdy_dcg1`, `t_cg_n1`, `t_dcg_n1`, `E_B_D`, `E_S_D`, `E_B_TO`, `E_S_TO`, `Etdy_use1`, `E_C_T`, `PV_D_P_G`, `Etdy_ge1` | daily U16 and lifetime U32 low-word-first counters, each multiplied by `0.1 kWh`; register 529 intentionally supplies both daily-PV canonical keys |
| `536-539` | `0x0218-0x021B` | `R_T_D`, `GEN_P_D`, `GEN_P_TO` | exact zero-domain only: all four raw words must remain zero and the three canonical values are emitted as zero; a nonzero word omits all eleven generator metrics before any scale or word-pairing interpretation; other validated measurements remain available |
| `540-541` | `0x021C-0x021D` | `T_DC`, `AC_T` | each documented read-only U16 uses `(raw - 1000) × 0.1 °C`; raw values above 3000 or decoded values outside `-100..100 °C` reject the whole snapshot |
| `551-552` | `0x0227-0x0228` | `DEYE_MODBUS_R551_POWER_SWITCH_STATE`, `AC` | register 551 emits only its documented low-nibble power-switch code (`0` off, `1` on) as a source-local group-`status` metric; codes 2-15 reject the snapshot and undefined upper bits are ignored. Register 552 is emitted unchanged as the canonical group-`status` raw U16 AC relay mask; all bits are preserved, including undefined or firmware-specific bits |
| `553-558` | `0x0229-0x022E` | `DEYE_MODBUS_R553_WARNING_WORD_1_RAW`, `DEYE_MODBUS_R554_WARNING_WORD_2_RAW`, `DEYE_MODBUS_R555_FAULT_WORD_1_RAW`, `DEYE_MODBUS_R556_FAULT_WORD_2_RAW`, `DEYE_MODBUS_R557_FAULT_WORD_3_RAW`, `DEYE_MODBUS_R558_FAULT_WORD_4_RAW` | six independent unsigned raw 16-bit words at scale 1, group `alert`, empty unit; no bit decoding or composite mask |
| `210-218` | `0x00D2-0x00DA` | `BMS_C_V`, `BMS_D_C_L`, `BMS_SOC`, `BMS_B_V1`, `BMST` | One FC03 read of the R/W BMS-mirror bank, never a write. R210/R215 are HV `raw × 0.1 V`; R213 is nonnegative whole amps; R214 is percent; R217 is `(raw - 1000) × 0.1 °C`. R211/212/216/218 are read but not interpreted or published. |
| `586` | `0x024A` | `B_T1` | `(unsigned raw - 1000) × 0.1 °C`, with documented and plausible-range validation; distinct from BMS temperature R217 |
| `587-588` | `0x024B-0x024C` | `B_V1`, `B_left_cap1` | voltage `raw × 0.1 V`; SOC `raw × 1%` and must be at most 100; distinct from BMS voltage/SOC R215/R214 |
| `590-591` | `0x024E-0x024F` | `B_P1`, `B_C1` | signed 16-bit power `× 10 W` and signed 16-bit current `× 0.01 A` |
| `598-600` | `0x0256-0x0258` | `G_V_L1`, `G_V_L2`, `G_V_L3` | unsigned register value multiplied by `0.1 V` |
| `604-607` and `700-703` | `0x025C-0x025F` and `0x02BC-0x02BF` | `GS_A`, `GS_B`, `GS_C`, `GS_T` | distinct internal active power, signed low-first 32-bit W; canonical `0000/FFFF` highs, conservative `-32767..32767 W` per-value coherence envelope, independent measured total; positive target correlation and outstanding negative-flow evidence recorded in Stage 27 |
| `609-619` | `0x0261-0x026B` | `PG_F1`, `G_C_L1`, `G_C_L2`, `G_C_L3` | register 609 is `U16 × 0.01 Hz` and internal currents 610-612 are `S16 × 0.01 A`, bounded to `0..100 Hz` and `±100 A`; external CT words in the same response are decoded separately below |
| `613-615` (within `609 x 11`) | `0x0265-0x0267` | `JINKO_MODBUS_R613_EXTERNAL_CT_L1_CURRENT`, `JINKO_MODBUS_R614_EXTERNAL_CT_L2_CURRENT`, `JINKO_MODBUS_R615_EXTERNAL_CT_L3_CURRENT` | separate source-local external CT currents, group `grid`, signed 16-bit `× 0.01 A`; full wire range `-327.68..327.67 A`, not a physical CT capacity rating or an alias for internal currents |
| `616-619` (within `609 x 11`) and `705-708` | `0x0268-0x026B` and `0x02C1-0x02C4` | `CT1_P_E`, `CT2_P_E`, `CT3_P_E`, `CT_T_E` | low-first signed 32-bit W; canonical `0000/FFFF` high words and conservative `-32767..32767 W` per-value coherence envelope; independent measured total, no phase-sum equality or absolute-value conversion; signed map-backed promotion with live evidence debt recorded in Stage 26 |
| `622-625` and `687-690` | `0x026E-0x0271` and `0x02AF-0x02B2` | `G_P_L1`, `G_P_L2`, `G_P_L3`, `PG_Pt1` | true signed 32-bit, low-word-first values in W; positive is import and negative is export; each high word must be `0x0000` or `0xFFFF`, the full joined value—not low-word bit 15—determines sign, every value must remain inside the conservative `-32767..32767 W` torn-pair coherence envelope, and the phase sum must equal the total |
| `627-638` and `691-695` | `0x0273-0x027E` and `0x02B3-0x02B7` | `AV1`, `AV2`, `AV3`, `AC1`, `AC2`, `AC3`, `A_Fo1`, `INV_O_P_L1`, `INV_O_P_L2`, `INV_O_P_L3`, `INV_O_P_T` | voltage is `U16 × 0.1 V`, current `S16 × 0.01 A`, and frequency `U16 × 0.01 Hz`; active words pair low-first as signed 32-bit values, require high words `0x0000` or `0xFFFF`, remain inside the conservative `-32767..32767 W` coherence envelope, and require the exact signed phase sum to equal the total; apparent candidate 637/695 is ignored |
| `640-646` and `696-699` | `0x0280-0x0286` and `0x02B8-0x02BB` | `C_P_L1`, `C_P_L2`, `C_P_L3`, `UPS_P`, `C_V_L1`, `C_V_L2`, `C_V_L3` | low-first unsigned 32-bit power pairs 640/696 through 643/699, accepted only with all four high words zero: independent phase/total values `0..65535 W`; the total keeps its existing `UPS_P` identity. Voltage registers 644-646 remain `U16 × 0.1 V`. Nonzero highs reject the complete snapshot; full-U32 range and atomic cross-block coherence are not validated (Stage 28) |
| `650-653` and `656-659` | `0x028A-0x028D` and `0x0290-0x0293` | `LPP_A`, `LPP_B`, `LPP_C`, `E_Puse_t1` | phase pairs 650/656 through 652/658 are low-first signed 32-bit W with canonical `0000/FFFF` sign extension and a conservative `-32767..32767 W` torn-pair coherence envelope; dedicated total 653/659 remains independently in the zero-high, numerically U16 `0..65535 W` subset of its documented signed wire pair; no phase-sum equality is imposed; separate UPS `C_P_L1..3` values come from 640/696 through 642/698, never aliases of these direct-load phases |
| `655-659` | `0x028F-0x0293` | `L_F` | register 655 is `U16 × 0.01 Hz`; registers 656-658 are additionally consumed as canonical signed phase high words, while dedicated-total high word 659 must remain zero |
| `661-671` | `0x0295-0x029F` | `GEN_P_L1`, `GEN_P_L2`, `GEN_P_L3`, `GEN_V_L1`, `GEN_V_L2`, `GEN_V_L3`, `EG_P_CT1`, `GEN_P_T` | exact zero-domain only: all eleven raw words must remain zero and the eight canonical values are emitted as zero; `EG_P_CT1` is a zero-only compatibility view of the same observed total as `GEN_P_T`, with no nonzero equivalence inferred |
| `672-679` | `0x02A0-0x02A7` | `DP1`, `DP2`, `DV1`, `DC1`, `DV2`, `DC2`, `S_P_T` | for gated type `0x0006`/2-MPPT: registers 672/673 are PV1/PV2 power at `10 W/count`, 676/678 are PV1/PV2 voltage at `0.1 V/count`, and 677/679 are PV1/PV2 current at `0.1 A/count`; registers 674-675 are the PV3/PV4 power words and must both remain zero; each channel and `S_P_T=(register 672 + register 673) × 10 W` are bounded to twice rated power, voltage to `1000 V`, and current to `100 A` |

Registers 553-558 are interpreted only as a six-word raw alert vector: a
complete valid Modbus snapshot with all six words equal to zero explicitly
reports no Modbus alert, while any non-zero word activates the Modbus alert
domain. The optional correlation worker sends the detected/recovered Home
Assistant notification and queries Jinko and Solarman only for bounded,
sanitized comparison evidence. Cloud results never clear the Modbus alert,
change the winning telemetry source, or assign unverified meanings to bits;
only a later complete Modbus snapshot containing six zeros resolves it.
For diagnosis, the opt-in worker includes exact zero-based active positions in
the detected push and structured `modbus_active_bits` log field. Original words
are preserved, including unknown/reserved bits. This assigns no semantic bit
names and adds no telemetry metrics or device requests.

Before telemetry, the client performs two profile gates together and caches them only after both succeed: decimal register `0` (`0x0000`) must contain device type `0x0006`, and decimal registers `20-22` (`0x0014-0x0016`) must decode to one official JKS-6/8/10/12/15/20H-EI rating (`6000`, `8000`, `10000`, `12000`, `15000`, or `20000 W`), exactly `2 MPPT`, `3 phases`, and raw register 22 `0x0203`. The 12 kW target is the only member with live-confirmed raw gate values; the other accepted ratings come from the official line specification and have not been individually live-correlated. The unvalidated 25 kW two-MPPT sibling is outside `jks-6-20h-ei-readonly-v1`; the structurally separate 29.9/30 kW BM3 three-MPPT variants also fail closed. Rated power is emitted as canonical `Pr1` in every snapshot and all three capabilities are retained in snapshot metadata. Registers `20-22` are read-only inherent properties; the unrelated R/W clock registers at decimal `62-64` are excluded. The device-type code is metadata, not Jinko `INV_MOD1`, because those fields use different code systems.

Every fetch opens one fresh short-lived TCP connection and runs all required fixed blocks sequentially under one shared absolute deadline. The default first fetch sends exactly 31 allowlisted FC03 requests: two cached profile gates, four cached raw-metadata reads and 25 every-fetch reads. With metadata disabled, the first count is 27. After profile/metadata acquisition is cached, later fetches send 25 requests. The first three every-fetch reads are the uncached generator zero-domain gate and its two telemetry blocks; the remaining twenty-two follow the fixed allowlisted order described here. Every request is sent once in the fixed allowlisted order. Transport, protocol, profile or unsupported-encoding errors abort the fetch, close the connection and return no snapshot; the documented generator, energy-scale and output-power coherence omissions preserve other validated measurements only after the full plan completes; there is no retry or reconnect within that fetch. The source has no arbitrary-register or Modbus-write API and never fills missing cloud metrics with guessed values. Output active low and high words come from the same `627 x 69` response; intervening registers are not promoted or reused for other metrics. Only the four active pairs are emitted and only inside the conservative signed coherence envelope; apparent candidate 637/695 remains excluded. The existing `672 x 8` PV response emits `DP1`, `DP2`, `DV1`, `DC1`, `DV2`, `DC2`, and aggregate `S_P_T`; no additional PV request was added, and `DP3`/`DP4` remain excluded behind the mandatory zero gate at registers 674-675. Promoting the six PV-channel metrics first grew the locked core snapshot from 52 to 58 metrics; the three direct-load phases and second canonical view of the already decoded SOC then brought the surface to 62. The eleven raw-backed generator zeros brought it to 73, and `INV_O_P_L1..3` plus `INV_O_P_T` brought it to 77. Historically, canonical `BMST` reused the validated register-586 temperature, while the new `551 x 2` status read adds source-local `DEYE_MODBUS_R551_POWER_SWITCH_STATE` and canonical `AC`, bringing the previous surface to 80 metrics. The three distinct CT currents and four canonical CT powers brought it to 87 metrics (76 canonical and 11 source-local), using only one additional `705 x 4` read after the existing `609 x 11` block. The subsequent `604 x 4` and `700 x 4` reads add four canonical internal-power measurements, bringing the surface to 91 metrics (80 canonical and 11 source-local). Stage 28 reuses the `640 x 7` block and replaces the redundant `643 x 1` request with `696 x 4`, sequence `0x1E`: three dedicated UPS phase measurements brought the Stage-28 core to 94 metrics (83 canonical and 11 source-local), without changing its 27/25 first/steady request counts or `UPS_P` identity. Stage 31 adds three BMS measurements and replaces the two BMS aliases with independent mirrors, giving up to 97 metrics (86 canonical and 11 source-local), or 86 when the unvalidated generator group is omitted. The BMS read runs every fetch; four newly validated metadata reads are cached, giving historical default 32/26 counts. Stage 37 combines the output reads, reducing the current default counts to 31/25 without changing the metric surface. Register 529 above is a separate documented daily energy counter. `MODBUS_DEVICE_SN` becomes `device_sn`; it is required in a mixed priority chain and must equal the inverter serial exposed by the cloud sources so Prometheus does not create a parallel identity series. The required logger serial remains separate as `parent_sn`.

The generator one-shot used one connection for exactly three sequential unit-1 FC03 reads, with no retry: `133 x 1` at sequence `0x16`, `536 x 4` at `0x17`, and `661 x 11` at `0x18`. It returned `R133=0` and every word in the two telemetry blocks equal to zero. This is consistent with previously observed cloud generator zeros, but no fresh cloud bracket was available because the bridge was stopped for the isolated read. Production therefore claims only the observed zero domain: it reads all three blocks every time, emits the eleven canonical metrics only after every word passes the zero gate, and omits all eleven generator metrics on any nonzero word while preserving all other independently validated measurements. No generator scale, sign, low/high pairing, or nonzero alias equivalence is inferred.

The six 553-558 values deliberately bypass the Jinko canonical schema. Every U16 value from `0` through `65535` is represented exactly by the bridge's `float64` metric value. The four fault words are never combined into a `uint64`/`float64` mask, because such a composite would exceed exact `float64` integer precision and lose forensic bits. The Jinko cloud keys `L_B_A_F`, `L_B_F_F`, `L_B_A_F2`, and `L_B_F_F2` remain lithium-BMS fields and are not aliases for these inverter-wide Deye words.

The run-state and register-551 power-switch metrics are deliberately source-local. Neither is emitted as `ST_PG1` or `INV_MOD1`: those Jinko keys use different upstream contracts. Registers 501-505 in the Deye run-state block failed the target cloud energy correlation and remain excluded. Register 551 likewise has no exact cloud alias: only its documented low nibble is emitted, while upper bits remain uninterpreted. Register 552 does have the exact shared canonical `AC` contract and is therefore emitted through that key without bit filtering.

For register 609, the two primary protocol maps establish the read-only address and grid-frequency meaning; the `0.01 Hz` scale comes from the maintained Deye P3 profile and the reviewed live/cloud correlation (`4995` raw against approximately `50.00 Hz`). Registers 610-612 are the documented internal grid-current triplet and correlated more closely than the external-CT triplet. External registers 613-619 do not affect those internal-current/frequency values, but now feed distinct CT metrics together with 705-708. The positive raw capture is corroborated by a ten-minute-older cloud sample; exact negative CT correlation and independently labelled CT-current comparison remain acceptance-evidence debt (Stage 26 / MB-006). CT currents missing from a cloud fallback are omitted, not aliased or filled with zero; persisted Home Assistant entities become `unknown`.

The direct-load decoder promotes the phase pairs 650/656, 651/657, and 652/658 as canonical `LPP_A/B/C`, plus dedicated total pair 653/659 as `E_Puse_t1`. An earlier reviewed positive sample had low words `19/34/248/301` and four zero high words. A later same-frame read produced a phase-word sum of `243 W` while dedicated total register 653 was `251 W`; that live counterexample proves phase-sum equality is not a valid production invariant, so all four values are independent and the sum is never a gate. A later production poll observed `R656=0xFFFF`, proving that phase-A sign extension occurs, although the error log did not retain the paired low word or the remaining high words. Production therefore accepts each phase only with canonical high `0x0000`/`0xFFFF` and a joined value inside `-32767..32767 W`. This symmetric phase envelope rejects both directions of an in-domain zero-crossing tear. Dedicated total remains deliberately narrower in meaning but wider in non-negative magnitude: R659 must be zero and R653 accepts `0..65535 W`. Thus no unverified signed-total contract or `Pr1`-derived cap is introduced, and pass-through total headroom is preserved. UPS phases `C_P_L1..3` are emitted from their own 640/696 through 642/698 pairs, not aliased from `LPP_A/B/C`. Register 588 supplies inverter SOC `B_left_cap1`, while R214 supplies BMS SOC `BMS_SOC`. Register 586 supplies inverter battery temperature `B_T1`, while R217 supplies `BMST`. These separate readings need not be equal and are never synthesized as zero.

UPS/backup phase powers now use the existing `640 x 7` response followed immediately by `696 x 4`, sequence `0x1E`; the separate `643 x 1` request is removed. The two maps define unsigned low-first 32-bit watts, but production accepts only the zero-high subset, preserving the full low-word range `0..65535 W` for each independent phase and total. Low-word bit 15 is not a sign bit. The phase values use `consumption/C_P_L1..3`; the dedicated total retains `ups/UPS_P` without being replaced by a phase sum. Any nonzero high rejects the whole snapshot. This zero-high policy does not establish full-U32 support or atomic coherence between the two requests.

The Stage-28 supervised capture at `2026-10-07T18:17:21Z` returned UPS phases `34/72/295 W` and total `401 W`, with all four high words zero. Solarman's `18:12:49Z` sample reported `34/71/292 W` and `397 W`; its identity matched and units were explicitly W, but the measurements were about 4 minutes 32 seconds older, not simultaneous. That cloud sample separately reported `LPP_A/B/C=35/84/298 W` and `E_Puse_t1=417 W`, supporting distinct UPS and direct-load surfaces rather than aliases. See [validation Stage 28](./modbus-validation.md) for evidence limits.

Output active power has a separate, stricter signed contract. The positive live pair was `879/883/1092/2854 W` in registers 633-636 with active high words 691-694 all zero, and the phase sum was exact. A later production failure recorded `R691=0xFFFF`, establishing that the target does enter the negative sign-extension domain; that log did not preserve the paired low words or the other active high words, so no exact negative magnitude is claimed from it. Production obtains both halves from one `627 x 69` response, joins active pairs low-word-first as signed 32-bit values, accepts high words only when they are `0x0000` or `0xFFFF`, limits every joined phase and total to `-32767..32767 W`, and requires the exact signed phase sum to equal the dedicated total. The symmetric `0x7FFF` guard is not a rated-power cap: it rejects inconsistent sign extension even inside a single device response. Unsupported encodings still reject the complete snapshot; range or sum failures omit all four output active powers while the remaining fixed plan must complete. The one-shot post-update target read in Stage 37 returned coherent `-58/-77/+111/-24 W`, including negative high words in the same response. Registers 637/695 remain ignored and `O_P` is not synthesized.

## Groups

| Group | Typical data |
| --- | --- |
| `basic` | Inverter type, rated power, basic electrical limits. |
| `version` | Firmware and protocol version numbers. |
| `electric` | PV strings, AC output, inverter output, production totals. |
| `grid` | Grid voltage, current, power, frequency, import/export energy. |
| `grid_load` | Optional Shelly Pro 3EM grid-load phase/total electrical and energy values. |
| `consumption` | Load voltage, load power, total consumption, daily consumption. |
| `battery` | Battery voltage, current, power, SOC, charge/discharge energy. |
| `bms` / `bms2` | BMS voltage, current, temperature, current limits, SOH, capacity. |
| `temperature` | Battery, DC, and AC temperatures. |
| `status` / `state` | Numeric status values. |
| `alert` | Alarm/fault flags and source-specific raw warning/fault words. |
| `generator` | Generator voltage, power, runtime, and production. |
| `ups` | UPS load power. |
| `inverter` | Solarman fallback group for generic inverter points. |

## Common Canonical Metrics

The exact set depends on the inverter, source, firmware, and upstream API response. These are the keys most commonly used by the bridge docs and cards.

| Key | Group | Name | Unit |
| --- | --- | --- | --- |
| `DV1` | `electric` | DC Voltage PV1 | `V` |
| `DC1` | `electric` | DC Current PV1 | `A` |
| `DP1` | `electric` | DC Power PV1 | `W` |
| `DV2` | `electric` | DC Voltage PV2 | `V` |
| `DC2` | `electric` | DC Current PV2 | `A` |
| `DP2` | `electric` | DC Power PV2 | `W` |
| `S_P_T` | `electric` | Total Solar Power | `W` |
| `Etdy_ge1` | `electric` | Daily Production (Active) | `kWh` |
| `Et_ge0` | `electric` | Cumulative Production (Active) | `kWh` |
| `INV_O_P_L1` | `electric` | Inverter Output Power L1 | `W` |
| `INV_O_P_L2` | `electric` | Inverter Output Power L2 | `W` |
| `INV_O_P_L3` | `electric` | Inverter Output Power L3 | `W` |
| `INV_O_P_T` | `electric` | Total Inverter Output Power | `W` |
| `G_V_L1` | `grid` | Grid Voltage L1 | `V` |
| `G_C_L1` | `grid` | Grid Current L1 | `A` |
| `G_P_L1` | `grid` | Grid Power L1 | `W` |
| `G_V_L2` | `grid` | Grid Voltage L2 | `V` |
| `G_C_L2` | `grid` | Grid Current L2 | `A` |
| `G_P_L2` | `grid` | Grid Power L2 | `W` |
| `G_V_L3` | `grid` | Grid Voltage L3 | `V` |
| `G_C_L3` | `grid` | Grid Current L3 | `A` |
| `G_P_L3` | `grid` | Grid Power L3 | `W` |
| `PG_F1` | `grid` | Grid Frequency | `Hz` |
| `PG_Pt1` | `grid` | Total Grid Power | `W` |
| `CT1_P_E` | `grid` | External CT1 Power | `W` |
| `CT2_P_E` | `grid` | External CT2 Power | `W` |
| `CT3_P_E` | `grid` | External CT3 Power | `W` |
| `CT_T_E` | `grid` | Total External CT Power | `W` |
| `GS_A` | `grid` | Internal L1 Power | `W` |
| `GS_B` | `grid` | Internal L2 Power | `W` |
| `GS_C` | `grid` | Internal L3 Power | `W` |
| `GS_T` | `grid` | Internal Power | `W` |
| `E_B_D` | `grid` | Daily Energy Buy | `kWh` |
| `E_S_D` | `grid` | Daily energy sell | `kWh` |
| `E_B_TO` | `grid` | Total Energy Buy | `kWh` |
| `E_S_TO` | `grid` | Total Energy Sell | `kWh` |
| `E_Puse_t1` | `consumption` | Total Consumption Power | `W` |
| `LPP_A` | `consumption` | Load phase power A | `W` |
| `LPP_B` | `consumption` | Load phase power B | `W` |
| `LPP_C` | `consumption` | Load phase power C | `W` |
| `Etdy_use1` | `consumption` | Daily Consumption | `kWh` |
| `E_C_T` | `consumption` | Total Consumption | `kWh` |
| `C_P_L1` | `consumption` | Load Power L1 | `W` |
| `C_P_L2` | `consumption` | Load Power L2 | `W` |
| `C_P_L3` | `consumption` | Load Power L3 | `W` |
| `C_V_L1` | `consumption` | Load Voltage L1 | `V` |
| `C_V_L2` | `consumption` | Load Voltage L2 | `V` |
| `C_V_L3` | `consumption` | Load Voltage L3 | `V` |
| `L_F` | `consumption` | Load Frequency | `Hz` |
| `B_V1` | `battery` | Battery Voltage | `V` |
| `B_C1` | `battery` | Battery Current | `A` |
| `B_P1` | `battery` | Battery Power | `W` |
| `B_left_cap1` | `battery` | SoC | `%` |
| `Etdy_cg1` | `battery` | Daily Charging Energy | `kWh` |
| `Etdy_dcg1` | `battery` | Daily Discharging Energy | `kWh` |
| `BMS_C_V` | `bms` | BMS Charge Voltage | `V` |
| `BMS_D_C_L` | `bms` | Discharge Current Limit | `A` |
| `BMS_B_V1` | `bms` | BMS Voltage | `V` |
| `BMS_SOC` | `bms` | BMS_SOC | `%` |
| `BMST` | `bms` | BMS Temperature | `C` |
| `Li_B_SOH` | `bms` | Lithium battery SOH | `%` |
| `T_DC` | `temperature` | DC Temperature | `C` |
| `AC_T` | `temperature` | AC Temperature | `C` |
| `AC` | `status` | AC side relay status | none |
| `L_B_A_F` | `alert` | Lithium battery alarm flag | none |
| `L_B_F_F` | `alert` | Lithium battery fault flag | none |
| `GEN_P_L1` | `generator` | Gen Power L1 | `W` |
| `GEN_P_L2` | `generator` | Gen Power L2 | `W` |
| `GEN_P_L3` | `generator` | Gen Power L3 | `W` |
| `GEN_V_L1` | `generator` | Gen Voltage L1 | `V` |
| `GEN_V_L2` | `generator` | Gen Voltage L2 | `V` |
| `GEN_V_L3` | `generator` | Gen Voltage L3 | `V` |
| `EG_P_CT1` | `generator` | Generator Active Power | `W` |
| `GEN_P_T` | `generator` | Total Gen Power | `W` |
| `GEN_P_D` | `generator` | Daily Production Generator | `kWh` |
| `GEN_P_TO` | `generator` | Total Production Generator | `kWh` |
| `R_T_D` | `generator` | Gen Daily Run Time | `h` |
| `UPS_P` | `ups` | UPS Load Power | `W` |

## Sanitization

Metric keys and Home Assistant state keys are sanitized to lowercase ASCII identifiers for MQTT JSON keys:

- lowercase
- non-ASCII and punctuation become `_`
- repeated separators collapse
- leading and trailing `_` are removed

Example:

```text
group = "grid"
key = "PG_Pt1"
state key = "grid_pg_pt1"
```

Home Assistant then creates entity IDs from the discovery name and device context. See [Home Assistant MQTT Discovery](./home-assistant.md) for the full naming pattern.
