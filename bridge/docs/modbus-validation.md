# Local Modbus Validation Ledger

The local Modbus source grows through fixed, documented FC03 blocks. A normal
scaled numeric promotion is not added to production polling until all of these
gates pass:

1. The same register meaning and read-only status are confirmed in at least
   two compatible Deye protocol maps.
2. The exact Solarman V5 request, Modbus CRC, outer checksum, and parser are
   covered by offline golden tests.
3. A separate one-shot tool reads the block once without retry or polling.
4. Raw values, scale, sign, and word order are compared with vendor-cloud or
   inverter-display values.
5. Only the confirmed fields are promoted into the production allowlist.

A narrower raw-status or same-register canonical-alias stage may be admitted
without a new target read only when a later section explicitly records the
missing evidence, two compatible read-only maps agree on the exact field, the
existing canonical schema has the same raw contract, and production does not
decode undocumented bits. That exception applies only to Stage 21 below; its
offline promotion did not claim a target read. Stage 25 later records repeated
complete target-fetch acceptance while preserving the narrower outstanding
raw-word and relay-state correlation task.

The generator zero-domain stage below is deliberately narrower than a normal
numeric promotion: its exact local words were all zero, consistent with older
cloud zeros, but there was no fresh simultaneous cloud bracket. Production
therefore accepts and emits only zero. Any nonzero word omits the entire
eleven-metric generator group while preserving the other 86 independently
validated measurements. No scale, sign, word pairing, or nonzero alias semantics
are inferred. Transport errors and invalid core measurements still reject the
complete snapshot; the fixed read plan is unchanged.

There is no raw-register option and no sequential scan of undocumented,
reserved, configuration, or control addresses.

Stage 26 records a separate, owner-accepted bounded CT promotion: two-map signed
semantics, a successful complete positive capture, and nearby but non-synchronous
cloud values support publication. Exact negative-flow and independent CT-current
live correlation remain explicit acceptance-evidence debt, not completed gates.
Stage 27 separately records positive internal-power correlation and bounded
map-backed signed handling, with exact negative-flow correlation still open.
Neither exception extends to other fields or wider power domains.

This ledger records completed or explicitly bounded production evidence. See
the [Modbus validation backlog](./modbus-backlog.md) for open acceptance reads,
hardware-dependent domains, intentionally excluded candidates, and the gates
required before any of them can be promoted.

## Validation Status

| Registers | Status | Purpose |
| --- | --- | --- |
| `0x0000 x 1` | Live verified, production canary | Device type must be `0x0006`. |
| `0x0256 x 3` | Live verified, production | Grid L1/L2/L3 voltage. |
| `0x0283 x 1` (`643`) | Historical verified scalar; retired in Stage 28 | The redundant scalar request is no longer allowlisted. `UPS_P` keeps its identity and unsigned range, now using 643 from `640 x 7` paired with 699. |
| `0x01F4 x 6` (`500-505`) | Live verified; register 500 production, registers 501-505 excluded | Run state is promoted source-locally; the energy/time meanings remain rejected after failing cloud correlation. |
| `0x024B x 2` (`587-588`) | Live verified, production | Battery-1 voltage and SOC; the validated SOC is exposed as both canonical `B_left_cap1` and `BMS_SOC`. |
| `0x024A x 1` (`586`) | Live verified, production | Battery-1 temperature; one decoded value supplies canonical `B_T1` and `BMST`. |
| `0x02A0 x 8` (`672-679`) | Live/protocol verified, production | Emits PV1/PV2 `DP1`, `DP2`, `DV1`, `DC1`, `DV2`, `DC2`, and aggregate `S_P_T` for the gated 2-MPPT target; PV3/PV4 power words must remain zero. |
| `0x0202 x 16` (`514-529`) | Live verified, production | Battery/grid/load/PV energy counters. |
| `0x021C x 2` (`540-541`) | Bracket live/cloud verified, production | DC and AC temperatures; both rows are documented read-only. |
| `0x0227 x 2` (`551-552`) | Two-map/schema verified; repeated complete target fetches prove transport/decoder acceptance; exact raw/cloud bracket pending | Register 551 low-nibble power switch code and register 552 full raw AC relay mask. |
| `0x0229 x 6` (`553-558`) | Live zero verified, production raw-only | Warning words 1-2 and fault words 1-4; exact U16 words only, no per-bit interpretation. |
| `0x0014 x 3` (`20-22`) | 12 kW target live verified; JKS-6/8/10/12/15/20H-EI line specification-gated | Rated power must be one of 6/8/10/12/15/20 kW with exactly 2 MPPT, 3 phases, and raw22 `0x0203`; the unvalidated 25 kW two-MPPT sibling and the separate 29.9/30 kW BM3 three-MPPT variants are rejected. |
| `0x0085 x 1` (`133`) | Live zero verified, production zero-domain gate | Mutable generator-port mode/configuration word; must be exactly zero to publish generator metrics and is re-read on every fetch. |
| `0x0218 x 4` (`536-539`) | Live zero verified, production zero-domain only | Emits generator daily runtime, daily energy, and total energy only as raw-backed zeros; any nonzero word omits the generator group only. |
| `0x0295 x 11` (`661-671`) | Live zero verified, production zero-domain only | Emits generator phase voltage/power and total-power canonical keys only as raw-backed zeros; any nonzero word omits the generator group only. |
| `0x024E x 2` (`590-591`) | Live verified, production | Battery power and Battery-1 current. |
| `0x0261 x 11` (`609-619`) | Frequency/internal currents live verified; external CT bounded promotion, Stage 26 | `PG_F1`, `G_C_L1..3`, separate external currents 613-615, and CT active-power low words 616-619 paired with 705-708. |
| `0x02C1 x 4` (`705-708`) | Positive raw capture verified; signed map-backed production, Stage 26 | External CT power high words; canonical sign extension and conservative `-32767..32767 W` per-value coherence envelope, independent total. Exact export/current correlation remains MB-006. |
| `0x025C x 4` (`604-607`) and `0x02BC x 4` (`700-703`) | Positive target/cloud correlation; bounded signed map-backed production, Stage 27 | Internal active power `GS_A/B/C/T`, signed low-first W, canonical sign extension, `-32767..32767 W` per-value coherence envelope and independent total. Exact negative-flow capture remains MB-007. |
| `0x026E x 4` (`622-625`) | Live verified, conservative signed production with `687-690` | Selected grid phase/total power low words; paired values must remain inside the `-32767..32767 W` torn-read coherence envelope. |
| `0x02AF x 4` (`687-690`) | Live verified, conservative signed production with `622-625` | Selected grid phase/total power high words; signed import/export is confirmed and only canonical sign extension is accepted. |
| `0x0273 x 12` (`627-638`) | Scalars live verified; active power conservative signed production with `691-694` | Output voltage/current/frequency and gated active-power low words are promoted; apparent candidate 637 remains ignored. |
| `0x02B3 x 5` (`691-695`) | Positive pairing live correlated; `R691=0xFFFF` later observed; conservative signed production | Active highs 691-694 must be `0x0000` or `0xFFFF` and pair with 633-636 inside the signed coherence envelope; apparent candidate 695 remains ignored. |
| `0x0280 x 7` (`640-646`) | Load-voltage scalars verified; UPS phase/total power promoted in Stage 28 | 644-646 emit load voltage; 640-643 pair with 696-699 as unsigned UPS power, only with zero high words. |
| `0x02B8 x 4` (`696-699`) | Complete zero-high target capture and nearby cloud correlation, Stage 28 | UPS high words immediately follow `640 x 7`. All must be zero; each phase and independent total accepts `0..65535 W`. Nonzero highs remain MB-003. |
| `0x028A x 4` (`650-653`) | Positive live/cloud correlation; `R656=0xFFFF` later observed; conservative signed phases with `656-658` | Low phase words emit canonical signed `LPP_A/B/C` inside the `±32767 W` coherence domain; dedicated total low word emits independent non-negative `E_Puse_t1`. |
| `0x028F x 5` (`655-659`) | Load frequency and direct-load high-word pairing production | Register 655 emits frequency; phase highs 656-658 must be canonical `0000/FFFF`, while total high 659 must remain zero. |

## Stage 1: Registers 500-505

The following definitions agree across the inspected Deye three-phase
protocol maps. Every register is marked `R` in the FC03 real-time area.

| Register | Documented field | Raw interpretation before live validation |
| --- | --- | --- |
| `500` | Run state | U16 enum: 0 standby, 1 self-check, 2 normal, 3 alarm, 4 fault, 5 activating. |
| `501` | Grid-side active generation today | Signed 16-bit range, `0.1 kWh` per count. |
| `502` | Grid-side reactive generation today | Signed 16-bit range, `0.1 kVArh` per count. |
| `503` | Grid connection time today | U16 seconds. |
| `504` | Grid-side total active generation, low word | Low 16 bits. |
| `505` | Grid-side total active generation, high word | High 16 bits. |

For registers 504-505, the documented low-word-first reconstruction is:

```text
raw = (uint32(register_505) << 16) | uint32(register_504)
kWh = raw * 0.1
```

Stage 1 deliberately reports the six raw words first. Register 501 and the
504-505 pair must not be labelled as PV yield until their live values are
compared: the same map defines separate PV counters and separate grid
buy/sell counters elsewhere.

### Live result: 2026-08-15

Exactly one reviewed FC03 request returned a valid 44-byte Solarman V5 frame
with a valid Modbus CRC and these raw words:

```text
500=0x0002  501=0x0000  502=0x0000
503=0x0000  504=0x0000  505=0x0000
```

Register 500 is consistent with the documented `Normal` state. The energy
fields are not promoted: the stored Jinko cloud fixture contains non-zero
`Etdy_ge1` and `Et_ge0` values while registers 501 and 504-505 returned zero.
This OEM therefore cannot be assumed to expose the cloud counters at the
standard Deye addresses. At this Stage 1 checkpoint no field was added to
production polling. Stage 13 later promotes only the independently documented
register-500 run-state enum while preserving the exclusion of registers
501-505.

References:

- [Deye Modbus RTU V105.1, printed pages 28-29](https://github.com/user-attachments/files/16798469/MODBUS.RTU.V105.1-20231006.pdf)
- [Deye three-phase HV protocol V104-2, printed page 28](https://hybrydaplus.pl/wp-content/uploads/2024/09/MODBUS.RTU_3PLV_HV_Protocol_V104-2.pdf)
- [Later Deye three-phase protocol map, printed pages 27-28](https://tpenergy.com.vn/wp-content/uploads/2025/10/Triple-Phase-Inverter-Modbus-RTU-Protocol.pdf)

## Stage 2A: Registers 587-588

The next candidate deliberately reads only two adjacent registers. Both are
marked `R` in the documented FC03 real-time area; no configuration or control
register is included.

| Register | Documented field | Candidate interpretation |
| --- | --- | --- |
| `587` (`0x024B`) | Battery-1 voltage | For the already verified HV device type `0x0006`: U16, `raw * 0.1 V`. |
| `588` (`0x024C`) | Battery-1 state of charge | U16, `raw * 1%`, documented range `0-100`. |

The reviewed inner request is fixed to unit `1`, FC03, start `587`, quantity
`2`. It does not include register 586 (temperature-offset ambiguity), register
589 (Battery-2 SOC), or signed power/current registers 590-591. The isolated
one-shot tool reports raw words only and stops on the first timeout, exception,
or validation error without reconnecting or retrying.

### Live result: 2026-08-15

Exactly one reviewed FC03 request returned a valid 36-byte Solarman V5 frame.
The V5 length, checksum, control, sequence, logger identity, type and status all
validated; the nested Modbus response also had the expected unit, FC03 byte
count and CRC. No retry or second request was made.

```text
587=0x1781 (6017)  588=0x0064 (100)
```

For the already verified HV device type `0x0006`, the documented candidates are
`601.7 V` and `100% SOC`. The old Jinko cloud fixture contains `614.00 V` and
`100%`; the voltage difference is plausible at different collection times and
strongly supports the HV scale over the LV alternative (`60.17 V`). A later
public read-only cloud snapshot reported `604.2 V` and `100%`. The voltage
differs by only `2.5 V` (about `0.4%`) despite collection lag, while SOC matches
exactly. This closes the target-specific scale and semantic correlation gate.

References:

- [Deye SG01-HP3-AM2 protocol V104.3.1, printed pages 4 and 32](https://forum.iobroker.net/assets/uploads/files/1706097675773-modbusrtu%E4%B8%89%E7%9B%B8%E9%AB%98%E5%8E%8B%E5%82%A8%E8%83%BD%E9%80%9A%E4%BF%A1%E8%A7%84%E7%BA%A6v104-%E9%AB%98%E5%8E%8B-3-1-1111_sg01-hp3-am2.pdf)
- [Deye Modbus RTU V105.1, printed pages 4 and 32-33](https://github.com/user-attachments/files/16798469/MODBUS.RTU.V105.1-20231006.pdf)
- [Maintained `deye_p3.yaml` implementation profile](https://github.com/davidrapan/ha-solarman/blob/main/custom_components/solarman/inverter_definitions/deye_p3.yaml)

## Stage 4: Energy Registers 514-529

All sixteen registers are documented `R` values in the P3 FC03 real-time
area. Daily counters are U16 values; lifetime counters are U32 pairs with the
low word first. The firmware captured in this stage uses `0.1 kWh` per count;
the firmware-specific compatibility rule in Stage 34 supersedes applying that
scale unconditionally.

### Live result: 2026-08-15

Exactly one reviewed FC03 request returned a valid 64-byte Solarman V5 frame.
The V5 identity, control, sequence, length and checksum passed, as did the
nested unit, FC03 byte count and Modbus CRC. No retry or second request was
made.

| Registers | Canonical metric | Decoded value |
| --- | --- | ---: |
| `514` | `Etdy_cg1` | `1.2 kWh` |
| `515` | `Etdy_dcg1` | `0.8 kWh` |
| `516-517` | `t_cg_n1` | `1038.7 kWh` |
| `518-519` | `t_dcg_n1` | `1059.4 kWh` |
| `520` | `E_B_D` | `3.5 kWh` |
| `521` | `E_S_D` | `57.4 kWh` |
| `522-523` | `E_B_TO` | `2504.3 kWh` |
| `524-525` | `E_S_TO` | `16770.4 kWh` |
| `526` | `Etdy_use1` | `6.2 kWh` |
| `527-528` | `E_C_T` | `2769.7 kWh` |
| `529` | daily PV (`PV_D_P_G` / `Etdy_ge1`) | `67.1 kWh` |

The non-zero high word at register 525 makes the documented low-word-first
order unambiguous on this target. All five lifetime totals exceed the older
2026-04-02 Jinko cloud fixture, while the daily PV and grid-sell values are
mutually plausible. A fresh public cloud snapshot then matched most counters
exactly and differed by only one `0.1 kWh` count for counters that advanced
between reads: local/cloud total grid buy was `2504.3/2504.4`, total load was
`2769.7/2769.8`, and battery total charge/discharge matched exactly at
`1038.7/1059.4`. This closes the target-specific address, scale and word-order
correlation gate.

Bytes 21-24 of this V5 response decode like an old timestamp even though all
lifetime counters are newer than the historical fixture. They are therefore
treated as stale or opaque logger metadata and are not used as `CollectedAt`;
the connector keeps the local response-receipt time.

## Stage 5: Capability Registers 20-22

The Deye P3 inherent-property area `0-59` is read-only and uses FC03. Decimal
registers `20-22` are distinct from the R/W RTC registers at decimal `62-64`:

| Registers | Meaning | Decode |
| --- | --- | --- |
| `20-21` | Rated power, low word first | `((high << 16) | low) * 0.1 W` |
| `22` | MPPT and phase count | MPPT=`(raw >> 8) & 0x0F`; phases=`raw & 0x0F` |

One reviewed request returned a valid 38-byte V5/FC03 response without retry:

```text
20=0xD4C0  21=0x0001  22=0x0203
```

The result is exactly `12000.0 W`, `2 MPPT`, and `3 phases`. Rated power matches
the fresh cloud `Pr1=12000 W`, while the phase count matches the already
verified three-phase HV type. This is the live target fingerprint and also
establishes that zero PV3/PV4 words do not represent physical MPPTs on this
inverter.

The official JKS-6/8/10/12/15/20H-EI line lists 2-MPPT, three-phase models at
ratings `6000/8000/10000/12000/15000/20000 W`. Production accepts exactly
those six rated-power values together with device type `0x0006` and raw22
`0x0203`. Only the 12 kW target has live-confirmed raw gate values and telemetry;
the other five ratings are admitted from the official line specification. For
those five ratings, requiring type `0x0006` and raw22 `0x0203` is a conservative
reuse of the 12 kW live fingerprint, not a claim that their raw values have
been observed or are stated by the datasheet. The unvalidated 25 kW two-MPPT
sibling is deliberately outside `jks-6-20h-ei-readonly-v1`. The structurally
separate 29.9/30 kW BM3 three-MPPT variants also remain fail-closed and require
another profile. Published revisions/table layouts show model-dependent 40 A
or 80 A pass-through, but do not support a safe per-model split here;
pass-through is therefore not inferred from `Pr1`.

Family-scope references:

- [Jinko JKS-6-20H-EI-A7-2 datasheet](https://jinkosolar.eu/wp-content/uploads/2024/11/JKS-6-20H-EI-A7-2.pdf)
- [Deye SUN-(5-25)K-SG01HP3-EU datasheet](https://www.deyeinverter.com/deyeinverter/2023/06/27/datasheet_sun-%285-25%29k-sg01hp3-eu_230626_en.pdf)
- [Deye SUN-29.9-50K-SG01HP3-EU-BM3/BM4 separate-family datasheet](https://www.deyeinverter.com/deyeinverter/2024/07/16/sun-29.9-50k-sg01hp3-eu-bm4-1.pdf)

## Stage 6: Battery Flow Registers 590-591

Both registers are documented `R` in the FC03 real-time area. Register 590 is
signed Battery output power; verified HV type `0x0006` uses `10 W/count`.
Register 591 is signed Battery-1 current at `0.01 A/count`. The primary table
does not define direction labels, so the one-shot initially reported raw words
only.

One reviewed request returned a valid 36-byte V5/FC03 response without retry:

```text
590=0x0009  591=0x0010
```

This decodes to `+90 W` and `+0.16 A`. The immediately preceding public cloud
snapshot reported `+100 W`, `+0.17 A`, and `603.1 V`: the values have identical
signs and differ by exactly one native quantum. The physical cross-check gives
`603.1 V * 0.16 A = 96.5 W`, only `6.5 W` from the Modbus power value. This
strongly validates address, signed encoding, HV scale, magnitude and the
Modbus-to-cloud sign orientation. Naming positive as discharge remains based
on the maintained Deye profile because the primary table does not spell out
the direction convention.

## Stage 7: Grid Registers 609-619

This contiguous block is entirely documented `R` in the FC03 real-time area:
609 is grid frequency; 610-612 and 613-615 are internal and external CT
currents; 616-619 are the low words of external CT phase/total active power.
The complete power values require high words 705-708 and are therefore not yet
eligible for production decoding.

One reviewed request returned a valid 54-byte V5/FC03 response without retry:

```text
frequency:          4995
internal currents:  53, 66, 155
external currents:  53, 63, 157
external powers:    100, 102, 120, 322
```

The maintained-profile frequency scale gives `49.95 Hz`, versus fresh cloud
`50.00 Hz`. Internal currents decode to `0.53/0.66/1.55 A`, versus cloud
`0.53/0.65/1.54 A`; the external triplet is `0.53/0.63/1.57 A`. This sample
strongly favors internal registers 610-612 for canonical `G_C_L1..3`.
External CT low-word powers were `100/102/120/322 W`, versus fresh cloud
`102/101/121/324 W`, and the three local phases sum exactly to the local total.
These checks validate frequency/current scales and low-word power addresses,
but the signed power metrics remain blocked until high words 705-708 are read.

## Stage 8: Selected Grid Power Low Words 622-625

Registers 622-625 are documented `R` values in the FC03 real-time area. They
are the low words of selected grid phase A/B/C and total active power; their
corresponding high words are registers 687-690. The one-shot therefore
reported raw U16 words only and did not infer signedness or import/export
direction.

One reviewed request returned a valid 40-byte V5/FC03 response without retry:

```text
622=0x0065 (101)  623=0x0062 (98)
624=0x0075 (117)  625=0x013C (316)
```

The same-frame phase sum is exact: `101 + 98 + 117 = 316`. The immediately
preceding cloud snapshot reported `99/101/118 W` and total `318 W`; the
per-phase differences are only `+2/-3/-1 W`, with a total difference of
`-2 W`. This strongly validates the addresses, phase/total structure and
`1 W/count` low-word scale despite the non-atomic collection times.

The separately reviewed high-word request then returned a second valid
40-byte V5/FC03 response without retry:

```text
687=0x0000  688=0x0000  689=0x0000  690=0x0000
```

Joining the two reviewed blocks low-word first produces
`101/98/117/316 W`. High-word-first joining would produce implausible
multi-megawatt values, so the word order and positive quadrant are strongly
validated. Fresh cloud values were `99/102/117/318 W`; phase sums were exact
in both sources. Cloud also satisfied `grid 318 W + inverter output -5 W =
load 313 W`, establishing that positive grid power on this target is import.

On 2026-08-16, natural export provided the missing negative-quadrant check.
Without changing inverter state, the same two reviewed reads returned:

```text
low:  FCF7 / FCF4 / FCFA / F6E5
high: FFFF / FFFF / FFFF / FFFF
```

Low-first signed 32-bit joining gives `-777/-780/-774 W`, total `-2331 W`;
the three phases sum exactly to the total. The nearby cloud snapshot was
`-704/-704/-702 W`, total `-2110 W`, also with an exact phase sum. The uniform
difference is consistent with cloud lag while morning export was increasing.
Together with the prior positive/import sample, this confirms two's-complement
sign extension, low-first pairing, `1 W/count`, positive import and negative
export. Registers 622-625 plus 687-690 are production-promoted as one validated
logical value set read through two fixed FC03 blocks.

The production decoder joins the complete low-first 32-bit word before
interpreting the sign and accepts only canonical high words `0x0000` or
`0xFFFF`. Stage 23 supersedes the original broad value envelope after a
production zero-crossing exposed the two-read coherence risk. Every phase and
total is now constrained to the conservative `-32767..32767 W` envelope,
followed by an exact signed phase-sum check. The symmetric boundary is a
torn-pair guard, not an inverter-rating or pass-through cap.

## Stage 9: Output Registers 627-638 and 691-695

Both ranges are documented `R` values in the FC03 real-time area. Registers
627-629 are output phase voltages, 630-632 phase currents, 633-637 power low
words, and 638 output frequency. Registers 691-695 are the corresponding
power high words. The two ranges were read separately to avoid unrelated
registers between them.

The first night-time sample confirmed mixed signed scalar values and low-word
mapping. A daytime pair then returned:

```text
voltage: 238.9 / 240.9 / 236.2 V
current: +3.80 / +3.80 / +4.60 A
frequency: 49.95 Hz
active low words: 879 / 883 / 1092 / 2854
apparent candidate low word: 2854
high words 691-695: 0000 / 0000 / 0000 / 0000 / 0000
```

The active phase sum is exactly `2854 W`. The nearby cloud snapshot was
`795/836/1004 W`, total `2635 W`; all values rose coherently while generation
was ramping. Voltages, currents and frequency also closely matched cloud, and
same-frame `V*I` values were physically consistent with the power magnitude.
Therefore output voltages 627-629 (`0.1 V`), signed currents 630-632
(`0.01 A`) and frequency 638 (`0.01 Hz`) are production-promoted through the
historical `627 x 12` read. Active powers 633-636 were promoted with the
immediately following `691 x 5` read in a conservative signed domain. Stage 37
replaces both requests with one `627 x 69` response containing both halves.
Each low/high pair is joined low-word-first and interpreted as two's-complement
signed 32-bit. Every active high must be the canonical sign extension
`0x0000` or `0xFFFF`, every joined value must remain in
`-0x7FFF..0x7FFF W`, and the exact signed sum of the three phases must equal the
dedicated total. These gates emit `INV_O_P_L1..3` and `INV_O_P_T` atomically.
Stage 36 narrows range and phase-sum failures to omission of this group;
unsupported encodings and protocol failures still reject the entire snapshot.

The symmetric `0x7FFF` boundary is deliberately narrower than the wire type.
For example, low words encoding `-100/+20/+30/-50 W` are
`65436/20/30/65486`; if a later high-word read had already changed to all zero,
the unsigned phase sum would still match and could publish roughly 65 kW.
Joining that torn pair first yields values outside `-32767..32767 W`, so the envelope
rejects it. The inverse positive-to-negative tear is rejected the same way.
Inside this envelope the high word carries only sign extension, so an unchanged
sign cannot tear the magnitude across the two reads. This is an encoding
coherence guard, not an inverter-rated-power or pass-through cap.

A later production log observed `R691=0xFFFF`, confirming that the target
enters the negative sign-extension domain. It did not retain registers 633-636
or the other high words, so this evidence does not establish an exact negative
magnitude or a simultaneous Modbus/cloud correlation. Register 637+695 joins
to `2.854 kVA` in the earlier positive sample if divided by 1000 and is close
to cloud `2.64 kVA`, but it equals active power exactly at near-unity power
factor. Because the primary unit wording is ambiguous and the maintained
profile omits this pair, both words remain ignored and `O_P` remains excluded
until a materially non-unity-PF sample distinguishes apparent power from an
alias.

## Stage 2B: Register 586

Register `586` (`0x024A`) is documented as Battery-1 temperature, `R`, one
16-bit value in the FC03 real-time area. The inspected P3 tables specify a raw
range of `0-3000` and a `0.1 °C` resolution, but do not explicitly document an
offset or signed encoding.

The maintained `deye_p3.yaml` profile treats the value as unsigned, subtracts
an offset of 1000, and then applies the 0.1 scale:

```text
temperature_C = (uint16(raw) - 1000) * 0.1
```

Before the live read below, that offset was only an implementation-backed
candidate for this Jinko OEM. The stored historical `B_T1=13.00 °C` would
correspond to `raw=1130` with the offset model or `raw=130` without it, making a
single raw read strongly discriminating. A fresh, closely timed cloud/display
comparison was therefore the required production-promotion gate.

The isolated one-shot is fixed to unit `1`, FC03, start `586`, quantity `1`.
It reports only the raw word and stops on the first timeout, exception, framing
error, checksum failure or CRC failure.

### Live result: 2026-08-15

Exactly one reviewed FC03 request returned a valid 34-byte Solarman V5 frame.
The outer length, checksum, control, sequence, identity, type and status all
validated, as did the nested Modbus unit, FC03 byte count and CRC. No retry or
second request was made.

```text
586=0x0500 (1280)
```

The maintained-profile candidate decodes this as `(1280 - 1000) * 0.1 =
28.0 °C`. A literal no-offset interpretation would produce `128.0 °C`, which
is physically implausible for normally operating battery equipment and exceeds
the maintained profile's validation maximum. This strongly validates the
`+1000` wire offset on this target. The historical Jinko `B_T1=13.00 °C`
fixture is from a different season and collection time. A later public
read-only cloud snapshot reported both `B_T1=28 °C` and `BMST=28 °C`, exactly
matching the offset decode. This closes the target-specific temperature
correlation gate; no additional Modbus read is required solely to establish
the offset.

References:

- [Deye SG01-HP3-AM2 protocol V104.3.1, printed page 32](https://forum.iobroker.net/assets/uploads/files/1706097675773-modbusrtu%E4%B8%89%E7%9B%B8%E9%AB%98%E5%8E%8B%E5%82%A8%E8%83%BD%E9%80%9A%E4%BF%A1%E8%A7%84%E7%BA%A6v104-%E9%AB%98%E5%8E%8B-3-1-1111_sg01-hp3-am2.pdf)
- [Deye Modbus RTU V105.1, printed page 32](https://github.com/user-attachments/files/16798469/MODBUS.RTU.V105.1-20231006.pdf)
- [Maintained `deye_p3.yaml` implementation profile](https://github.com/davidrapan/ha-solarman/blob/main/custom_components/solarman/inverter_definitions/deye_p3.yaml)
- [Current parser offset-before-scale implementation](https://github.com/davidrapan/ha-solarman/blob/main/custom_components/solarman/parser.py)

## Stage 3: PV Registers 672-679

All eight registers are documented `R` values in the FC03 real-time area. For
the verified HV type `0x0006`, registers 672-675 use `10 W/count`; registers
676/678 use `0.1 V/count`; registers 677/679 use `0.1 A/count`. They represent
DC PV inputs/MPPT channels, not AC phases.

### Live result: 2026-08-15

Exactly one reviewed FC03 request returned a valid 48-byte Solarman V5 frame.
The outer length, checksum, control, sequence, identity, type and status all
validated, as did the nested unit, FC03 byte count and CRC. No retry or second
request was made.

```text
672=0x0003  673=0x0004  674=0x0000  675=0x0000
676=0x04F4  677=0x0002  678=0x0514  679=0x0003
```

Candidate decode at approximately 20:45:25 Europe/Kyiv:

```text
PV1: 30 W, 126.8 V, 0.2 A   (V*I = 25.36 W)
PV2: 40 W, 130.0 V, 0.3 A   (V*I = 39.00 W)
PV3: 0 W
PV4: 0 W
```

The same-frame `V*I` results closely match the independently reported power at
the documented `0.1 A` and `10 W` resolutions, strongly validating the address
map and scales during weak generation. A later separately reviewed exact read
again returned zero in registers 674-675 and its two-channel sum correlated
with fresh cloud aggregate solar power. The compatible read-only protocol maps
and maintained implementation profile establish the register meanings and
scales. The [stored Jinko detail fixture](../testdata/jinko_detail_response.json)
independently carries the `DP1`/`DP2`, `DV1`/`DV2`, and `DC1`/`DC2`
storage-name, display-name, and unit tuples; it supplies label provenance, not
a claim that its values were sampled in the same Modbus frame. The
[shared canonical dictionary](../internal/source/jinko/schema.go) applies those
same key/group/name/unit identities to Jinko, local Modbus, and every recognized
Solarman point:

| Register or expression | Decode | Canonical metric |
| --- | --- | --- |
| `672` | `U16 × 10 W` | `electric/DP1`, `DC Power PV1`, `W` |
| `673` | `U16 × 10 W` | `electric/DP2`, `DC Power PV2`, `W` |
| `676` | `U16 × 0.1 V` | `electric/DV1`, `DC Voltage PV1`, `V` |
| `677` | `U16 × 0.1 A` | `electric/DC1`, `DC Current PV1`, `A` |
| `678` | `U16 × 0.1 V` | `electric/DV2`, `DC Voltage PV2`, `V` |
| `679` | `U16 × 0.1 A` | `electric/DC2`, `DC Current PV2`, `A` |
| `(672 + 673) × 10 W` | validated two-channel sum | `electric/S_P_T`, `Total Solar Power`, `W` |

### Production promotion: 2026-08-16

Together with the independently gated `2 MPPT` capability, production emits
all seven metrics from this one already-approved response. Registers 674 and
675 remain the PV3/PV4 power words and must both equal zero; either becoming
non-zero rejects the whole snapshot. The aggregate remains capped at twice the
current profile-gated per-model AC rating, and the same limit is applied to
each channel independently. PV voltage is bounded to `1000 V` and PV current
to `100 A`. No extra FC03 block was added by this stage, so the first/later
fetch plans remained 19/17 requests at that checkpoint. Promoting the six per-channel
metrics increased the locked snapshot at that stage from 52 to 58 metrics.

References:

- [Deye SG01-HP3-AM2 protocol V104.3.1](https://forum.iobroker.net/assets/uploads/files/1706097675773-modbusrtu%E4%B8%89%E7%9B%B8%E9%AB%98%E5%8E%8B%E5%82%A8%E8%83%BD%E9%80%9A%E4%BF%A1%E8%A7%84%E7%BA%A6v104-%E9%AB%98%E5%8E%8B-3-1-1111_sg01-hp3-am2.pdf)
- [Deye Modbus RTU V105.1, printed page 37](https://github.com/user-attachments/files/16798469/MODBUS.RTU.V105.1-20231006.pdf)
- [Maintained `deye_p3.yaml` implementation profile](https://github.com/davidrapan/ha-solarman/blob/main/custom_components/solarman/inverter_definitions/deye_p3.yaml)

## Stage 10: Load-Side Scalars in Registers 640-646 and 655-659

The inspected compatible Deye P3 maps mark all registers in both fixed blocks
as `R` in the FC03 real-time area. Exact separately reviewed one-shot reads
validated the Solarman V5 envelope, nested FC03 response and CRC before the
selected scalars were compared with fresh cloud/display values.

- The `640 x 7` read emits only registers 644-646 as `C_V_L1`, `C_V_L2`, and
  `C_V_L3` at `0.1 V/count`. Registers 640-643 are ignored by this block's
  voltage decoder. Register 643 is also read independently by the existing
  `643 x 1` request and emitted as the narrow unsigned-U16 `UPS_P`; possible
  full phase/total pairing with high words 696-699 was not implemented at
  this stage. Stage 28 supersedes that boundary with distinct UPS phase/total
  publication in the bounded zero-high unsigned domain.
- The `655 x 5` read emits only register 655 as `L_F` at `0.01 Hz/count`.
  At this Stage 10 checkpoint, registers 656-659 were retained but not yet
  paired with their direct-load power low words.

Zero volts or zero frequency is accepted because it can represent an outage or
inactive load side. The production decoder applies upper validation bounds of
`500 V` per phase and `100 Hz`, but does not impose fragile non-zero minimums
or cross-frame equality checks. No direct-load phase/total power metric was
promoted at this checkpoint. Stage 15 later adds the separately live-tested
650-653 low words and first promotes the positive-domain total; Stage 17 adds
the independently decoded canonical phases from those same responses.

## Stage 11: DC and AC Temperatures in Registers 540-541

Both compatible Deye P3 protocol maps mark registers 540 and 541 as `R` in
the FC03 real-time area. They define the DC and AC temperatures as unsigned
words with the same offset scale already verified for the battery temperature:

```text
temperature_C = (raw - 1000) / 10
```

One exact `540 x 2` read was performed between two fresh cloud snapshots. It
returned raw values `1250` and `1440`, decoding to `25.0 °C` and `44.0 °C`.
The before/local/after bracket was:

| Metric | Cloud before | Local FC03 | Cloud after |
| --- | ---: | ---: | ---: |
| `T_DC` | `25.0 °C` | `25.0 °C` | `25.0 °C` |
| `AC_T` | `43.6 °C` | `44.0 °C` | `44.1 °C` |

The unchanged DC value and smoothly bracketed AC value validate both address
order and scale without assuming simultaneous cloud collection. Production
therefore emits only canonical `T_DC` and `AC_T`. It requires exactly two
words, rejects either raw word above `3000`, applies the plausible range
`-100..100 °C`, and returns no partial snapshot on any failure. The request is
fixed FC03/read-only and adds no configuration or write-function path.

## Stage 12: Raw Warning/Fault Words in Registers 553-558

The inspected compatible Deye P3 V104.3.1 and V105.1 protocol maps place all
six contiguous registers in the read-only FC03 real-time area:

| Register | Documented field | Production representation |
| --- | --- | --- |
| `553` | Warning message word 1 | Independent raw U16. |
| `554` | Warning message word 2 | Independent raw U16. |
| `555` | Fault information word 1 | Independent raw U16. |
| `556` | Fault information word 2 | Independent raw U16. |
| `557` | Fault information word 3 | Independent raw U16. |
| `558` | Fault information word 4 | Independent raw U16. |

The exact one-shot request was fixed to unit `1`, FC03, start `553`, quantity
`6`, and Solarman V5 sequence `0x14`. It used one connection, one application
request, and no retry.

### Live result: 2026-08-16

The 44-byte V5 response length, control, sequence, type, status, checksum, and
nested Modbus unit, FC03 byte count, and CRC all validated. The six returned
words were:

```text
553=0x0000  554=0x0000  555=0x0000
556=0x0000  557=0x0000  558=0x0000
```

This all-clear sample validates the exact transport, address order, response
shape, and zero state on the target. It does not validate individual bit names
or severities, including reserved or firmware-specific bits. Production
therefore emits the six independent raw U16 values only. It does not combine
them, decode bits, or map them to the Jinko lithium-BMS alert keys. Any failure
of this warning/fault read rejects the whole snapshot without retry.

References:

- [Deye SG01-HP3-AM2 protocol V104.3.1](https://forum.iobroker.net/assets/uploads/files/1706097675773-modbusrtu%E4%B8%89%E7%9B%B8%E9%AB%98%E5%8E%8B%E5%82%A8%E8%83%BD%E9%80%9A%E4%BF%A1%E8%A7%84%E7%BA%A6v104-%E9%AB%98%E5%8E%8B-3-1-1111_sg01-hp3-am2.pdf)
- [Deye Modbus RTU V105.1](https://github.com/user-attachments/files/16798469/MODBUS.RTU.V105.1-20231006.pdf)

## Stage 13: Source-Local Run State from Register 500

Stage 1 already performed the exact live `500 x 6` FC03 read and returned
`500=0x0002`, matching the documented `Normal` state. No additional live read
was needed for this promotion. The production request is fixed to unit `1`,
FC03, start register `500` (`0x01F4`), quantity `6`, and Solarman V5 sequence
`0x04`. It is appended after the sequence-`0x14` warning/fault read; sequence
bytes are request identities and are intentionally not monotonic execution
counters.

Only register 500 is decoded:

| Code | Meaning |
| ---: | --- |
| `0` | Standby |
| `1` | Self-check |
| `2` | Normal |
| `3` | Alarm |
| `4` | Fault |
| `5` | Activating |

Codes above `5` reject the whole snapshot. Registers 501-505 are accepted as
arbitrary U16 trailing words but are neither interpreted nor emitted: their
documented energy/time meanings did not correlate on this target. Production
emits one source-local, unitless group-`status` metric named
`DEYE_MODBUS_R500_RUN_STATE`. It does not synthesize the Jinko `ST_PG1` or
`INV_MOD1` aliases and the numeric status metric has no automatic alert
semantics.

The block is one exact request in the fixed sequential stream on the fetch's
single connection and shared absolute deadline. It has no retry or write path,
and any transport, protocol, exception, length, checksum, CRC, or enum failure
aborts the fetch, closes the connection without reconnecting, and returns no
partial snapshot.

## Stage 14: Grid Frequency and Internal Currents from Registers 609-612

Stage 7 already performed the exact live `609 x 11` FC03 read and correlated
the returned frequency and both current triplets with fresh cloud data. No new
live read was needed for this promotion. The production request is fixed to
unit `1`, FC03, start register `609` (`0x0261`), quantity `11`, and Solarman V5
sequence `0x0B`. It is appended after the sequence-`0x04` run-state read;
sequence bytes are fixed request identities rather than execution counters.

Production emits only these fields:

| Register | Canonical metric | Decode and guard |
| ---: | --- | --- |
| `609` | `PG_F1` | unsigned raw divided by 100; `0..100 Hz` |
| `610` | `G_C_L1` | signed 16-bit raw divided by 100; absolute value at most `100 A` |
| `611` | `G_C_L2` | signed 16-bit raw divided by 100; absolute value at most `100 A` |
| `612` | `G_C_L3` | signed 16-bit raw divided by 100; absolute value at most `100 A` |

The primary maps establish the read-only FC03 address and field identity. The
frequency divisor is sourced from the maintained Deye P3 definition and is
additionally supported by the reviewed `4995` raw versus approximately
`50.00 Hz` cloud sample; it is not claimed as an independently printed scale
in both primary tables. The internal-current triplet decoded as
`0.53/0.66/1.55 A`, closely bracketing the cloud `0.53/0.65/1.54 A` sample.

Registers 613-619 are accepted as arbitrary U16 trailing words but are never
decoded or emitted. In particular, registers 616-619 are only external-CT
power low words; their complete signed values would require high words
705-708. Mutating any ignored word cannot affect the four promoted metrics.
The block remains one exact request in the fixed sequential stream on the
fetch's single connection and shared absolute deadline, with no retry or write
path. Any transport, protocol, exception, length, checksum, CRC,
frequency-range, or current-range failure aborts the fetch, closes the
connection without reconnecting, and returns no partial snapshot. At this
Stage 14 checkpoint the first fetch performed 18 fixed requests on one
connection and a later fetch performed 16 on a fresh connection; two successful
fetches therefore used two connections and 34 requests after the two profile
gates were cached by their first joint success. Stage 15 below adds one earlier
fixed telemetry read and updates the current counts.

## Stage 15: Positive-Domain Direct-Load Total from Registers 650-653 and 656-659

An exact read-only one-shot used unit `1`, FC03, start register `650`
(`0x028A`), quantity `4`, and fixed Solarman V5 sequence `0x12`. It returned
the low words `19/34/248/301 W`. The immediately following already validated
`655 x 5`, sequence-`0x13`, response returned all four high words 656-659 as
`0x0000`. The local phase words therefore summed exactly:

```text
19 + 34 + 248 = 301 W
```

The immediate cloud bracket was `LPP_A/B/C=18/33/249 W`, whose sum was
`300 W`, and canonical `E_Puse_t1=300 W`. The local total differed by only
`1 W`. This supports the direct-load address, pair ordering, and
positive-domain magnitude without assuming perfectly atomic cloud collection.
A later live same-frame counterexample described below proves that the exact
phase/total equality in this sample was incidental rather than universal.

At this historical checkpoint, production placed the fixed sequence-`0x12`
read immediately before the sequence-`0x13` read and emitted canonical phases
`LPP_A/B/C` plus dedicated total `E_Puse_t1`. The decoder required exactly four
low words and exactly five frequency/high words, then applied all of these
fail-closed gates:

- every phase/total high word 656-659 must equal `0x0000`;
- all four low-first pairs are decoded independently, with no phase-sum gate;
- zero and the full U16 boundary `65535 W` are accepted for every pair.

This first promotion is deliberately limited to the verified non-negative
domain. Any nonzero high word, including `0xFFFF` negative sign extension, is
rejected until a negative value is independently validated. There is no
`Pr1`-derived cap: official model-dependent pass-through is a separate limit,
and the 40 A/80 A revision/table-layout ambiguity is not safe to encode as a
per-model rule here. Alternative phase aliases `C_P_L1..3` and all
inverter-output power aliases remain excluded.

Stage 24 supersedes this historical phase value-domain gate after production
observed `R656=0xFFFF`. It does not change this stage's positive correlation or
the dedicated-total contract.

The combined production stage opens one fresh short-lived connection per fetch
and sends one exact request per fixed block sequentially under one shared
absolute deadline, with no retry or write path. A transport, exception, count,
checksum, CRC, or direct-load high-word failure aborts the fetch, closes the connection
without reconnecting, and returns no partial snapshot. At this historical
checkpoint, the first fetch sent 19 requests on one connection and each later
fetch sent 17 on a fresh connection after the profile gates were cached. Two
successful fetches therefore used two connections and 36 requests.

## Stage 16: One-Connection Transport and Direct-Load Invariant Correction

A controlled production `fetch` opened one fresh TCP connection and
successfully exchanged the two profile gates plus UPS, load-voltage,
direct-load-low, and load-frequency/high responses sequentially on that same
socket. The sixth response completed with valid V5 and Modbus integrity, which
demonstrates that the logger accepts multiple strict request/response cycles on
one connection without pipelining.

The fetch then stopped fail-closed during decode: the three direct-load phase
low words summed to `243 W`, while dedicated total register 653 was `251 W`.
No retry, reconnect, cloud fallback, partial snapshot, or lingering TCP session
occurred. Because all four low words were returned atomically in the same FC03
response, timing between the low/high reads cannot explain the mismatch. This
is direct target evidence that `650+651+652=653` is not a valid production
invariant.

At this historical checkpoint, production treated 653/659 as the independent
canonical `E_Puse_t1` pair and did not compare it with the phase sum. The phase
pairs 650/656, 651/657, and 652/658 were independently exposed as `LPP_A/B/C`.
All four high words had to remain zero for the verified non-negative domain.
Regression tests retained a sanitized `243 W` versus `251 W` mismatch and
proved that arbitrary phase/total mismatch was accepted without changing the
dedicated total.

Stage 24 later changes only the phase sign/coherence domain. The independent
total and no-phase-sum conclusion remain unchanged.

After that correction, one separately authorized Modbus-only verification
fetch completed the entire locked first-fetch plan: one fresh TCP connection,
all 19 sequential request/response exchanges, and the then-current 52-metric
snapshot. This is the historical pre-string-metric live result. Six values
from the same already-captured `672 x 8` response first grew production to 58
metrics; the three phase values already captured by the direct-load reads and
the second canonical view of register-588 SOC brought the Stage 17 contract to
62 metrics, without adding a request. The later generator zero-domain stage
raised that checkpoint to 73 metrics, and the staged output-active-power
promotion raised the Stage 19 contract to 77 metrics. The
process exited successfully only after the session's exact-plan completion
check. A redacting verification wrapper confirmed the `modbus` source, locked
profile/function/device-type metadata, that historical unique 52-key surface,
finite values, and the grid, daily-PV, run-state, frequency, and PV-bound
invariants. Cloud fallback and retry were disabled, and an immediate post-run
check found no lingering target socket.

The wrapper initially labelled its own post-processing as failed only because
PowerShell had already materialized `collected_at` as a `DateTime` and the
wrapper attempted to parse that value a second time as a locale-formatted
string. All snapshot-content checks had already passed, the production process
had exited with code zero, and an immediate UTC comparison placed the captured
time within 24 seconds. No additional device request was made for that harness
issue.

## Stage 17: Canonical Direct-Load Phase and BMS SOC Surface

The Stage 15 live frame already contained all four low-first direct-load pairs,
and its immediate cloud bracket independently reported `LPP_A/B/C` with the
same phase order and magnitude. At this historical checkpoint, production
therefore exposed pairs 650/656, 651/657, and 652/658 as the shared canonical
`consumption/LPP_A`, `LPP_B`, and
`LPP_C` metrics. It retained the Stage 16 correction: the phase sum need not
equal dedicated total 653/659. Each of the four pairs is limited to the exact
live-verified non-negative domain by requiring its high word to be zero; a
nonzero word rejects the complete snapshot. Offline tests cover zero, the
`65535 W` boundary, low-word sign-bit values, arbitrary phase/total mismatch,
every high-word rejection, and the canonical group/name/unit tuples.

Stage 24 supersedes the historical phase-only `0..65535 W` value domain with
canonical signed phases inside `-32767..32767 W`; the total remains in its
verified zero-high non-negative subset.

Register 588 was already decoded and range-checked as SOC `0..100%`. The cloud
contract exposes that same stored value through both `battery/B_left_cap1`
(`SoC`) and `bms/BMS_SOC` (`BMS_SOC`), so Modbus now emits both canonical keys
with one identical register-derived value. This is an alias of observed data,
not a synthetic zero. These four additional metrics reuse existing responses:
at this checkpoint the read order remained 19 requests on the first connection
and 17 on later connections, and the locked core surface was 62 metrics.

## Stage 18: Generator Zero-Domain Surface

The isolated generator probe ran while the bridge was stopped. It opened one
TCP connection and sent exactly three unit-1 FC03 requests sequentially, with
one response before the next request and no retry or reconnect:

1. register `133 x 1` (`0x0085`), sequence `0x16`;
2. registers `536 x 4` (`0x0218-0x021B`), sequence `0x17`;
3. registers `661 x 11` (`0x0295-0x029F`), sequence `0x18`.

All V5 framing, sequence, logger identity, lengths, checksums, Modbus headers,
byte counts, and CRCs passed. The raw result was `R133=0` and every word from
536-539 and 661-671 equal to zero. These local values are consistent with
previously observed Jinko generator zeros, but they were not freshly bracketed
because the regular bridge was stopped for exclusive logger access.

Production consequently implements an exact zero-domain contract, not a full
generator decoder. Register 133 is mutable and is re-read before both generator
telemetry blocks on every fetch. All sixteen raw words must equal zero. Only
after that gate passes does Modbus emit the eleven shared canonical metrics
`GEN_P_L1..3`, `GEN_V_L1..3`, `R_T_D`, `EG_P_CT1`, `GEN_P_T`, `GEN_P_D`, and
`GEN_P_TO`, each with value zero and the Jinko dictionary's group/name/unit.
`EG_P_CT1` is a compatibility view of the same observed zero total as
`GEN_P_T`; no nonzero equivalence is claimed. The original Stage 18 policy
aborted the entire snapshot on a nonzero word. The current policy omits only
the complete generator group and preserves independently validated measurements. No generator
scale, sign, low/high pairing, phase-sum invariant, or nonzero alias is encoded.

At the Stage 18 checkpoint, the immutable production plan placed these three reads immediately after the
two cached physical profile gates and before the previous seventeen telemetry
reads. The first fetch therefore uses one connection and 22 sequential
requests; later fetches use one fresh connection and 20 requests because only
the two physical gates are cached. The Modbus surface is 73 unique metrics.
Golden-frame/hash tests cover sequences `0x16-0x18`; decoder tests mutate every
generator word away from zero; Stage 18 tests covered exact order, 22/20 counts,
canonical labels, and fail-closed no-partial-snapshot behavior.

The compatible primary maps and maintained profile establish the read-only
address/field layout used to choose these three blocks. They do not widen the
production value domain: their documented scales and low/high pairings remain
unimplemented until a nonzero target capture is independently correlated.

References:

- [Deye three-phase Modbus address list](https://badenergy.dk/wp-content/uploads/2025/01/Deye_3p_modbus_address_list.pdf)
- [Deye Modbus RTU V105.1](https://github.com/user-attachments/files/16798469/MODBUS.RTU.V105.1-20231006.pdf)
- [Maintained `deye_p3.yaml` implementation profile](https://github.com/davidrapan/ha-solarman/blob/main/custom_components/solarman/inverter_definitions/deye_p3.yaml)

## Stage 19: Positive-Only Output Active Power

At this historical checkpoint, the reviewed Stage 9 pair was promoted only in
the live-verified nonnegative domain. Production appended one compile-time FC03
block, registers `691 x 5` (`0x02B3-0x02B7`) at sequence `0x0F`, immediately
after `627 x 12` at sequence `0x0E`. The two requests ran back-to-back on the
same existing fetch connection with no intervening device read. Only active
pairs 633/691, 634/692, 635/693, and 636/694 were interpreted; apparent
candidate 637/695 was deliberately ignored.

Stage 19 required every active high word to equal `0x0000`, accepted each
joined phase and total only in the then-verified `0..32767 W` domain, and
required the exact phase sum to equal the dedicated total. A nonzero high word,
out-of-domain value, or sum mismatch was terminal for that Modbus fetch: no
partial snapshot, retry, or reconnect was allowed, and a configured priority
chain could continue with Jinko or Solarman. This stage did **not** claim or
accept negative output.

The four emitted canonical tuples were `electric/INV_O_P_L1/Inverter Output
Power L1/W`, the corresponding L2 and L3 tuples, and
`electric/INV_O_P_T/Total Inverter Output Power/W`. The extra read raised the
Stage 19 checkpoint to 23 requests on the first connection and 21 on later
fresh connections; that checkpoint's Modbus surface was 77 metrics. Golden
request tests locked the sequence/range and synthetic frame SHA-256
`667ee1799c7734fb9ea8f2b3a2b9f470c3a0167e3bb7ab277cfe62add6e944d3`.
Decoder and end-to-end tests covered the positive live sample, zero, upper
positive boundary and rejection, nonzero active highs, exact sum failure,
ignored 637/695 mutations, one-connection order, and fail-closed fallback.

Production later observed `R691=0xFFFF`, exposing the limit of this
positive-only gate. Stage 22 supersedes the Stage 19 value-domain contract with
canonical signed extension and a symmetric coherence guard; it does not change
the request introduced here or add apparent-power support.

## Stage 20: 2026-08-16 Production Acceptance

On 2026-08-16, one supervised Modbus-only production fetch completed the
then-current immutable plan without retry: one connection, 23 sequential requests,
23 valid responses, source `modbus`, and exactly 77 unique metrics. The
container had cloud sources, Shelly enrichment, MQTT publishing, and alerts
disabled for the acceptance run.

The staged output-active-power gate accepted phase values `85 W`, `83 W`, and
`278 W` with the dedicated total `446 W`; the phase sum exactly matched the
total. The two PV powers were `340 W` and `450 W`, with total `790 W`. All
eleven generator metrics passed the zero-domain gate and were emitted as zero.
This acceptance confirms the positive quadrant of the output contract and the
77-metric surface. It did not provide a correlated negative magnitude and does
not widen the nonzero-generator contract described above.

## Stage 21: BMS Temperature Alias and Relay Status

Register 586 was already live/read-only verified and bracketed against the
cloud in Stage 2B. The same cloud snapshot exposed identical `B_T1=28 °C` and
`BMST=28 °C` values. Production therefore emits the one decoded and
range-checked register-586 value through both canonical definitions:
`temperature/B_T1/Temperature- Battery/C` and
`bms/BMST/BMS Temperature/C`. This alias adds no Modbus request and does not
invent a value.

Two compatible Deye read-only maps define decimal registers 551-552 in the
FC03 real-time area. Register 551 is the turn-off/on status: its low nibble is
`0` for off or `1` for on. Production ignores its undefined upper bits,
rejects low-nibble codes 2-15, and emits the accepted code as the source-local
`status/DEYE_MODBUS_R551_POWER_SWITCH_STATE/Deye Inverter Power Switch State`
metric. No `ST_PG1` or `INV_MOD1` alias is synthesized because neither has the
same upstream contract.

Register 552 is the AC relay status mask. The documented meanings include bit
0 inverter relay, bit 2 grid relay, bit 3 generator relay, bit 4 grid-supply
relay, and bits 7-8 dry contacts; bit 1 is listed as reserved/undefined. The
retained Jinko fixture exposes the exact canonical `status/AC/AC side relay
status` value `7`, which includes bit 1. Production consequently preserves and
emits the complete register-552 U16 without filtering or rejecting any bit.
It does not turn the read into relay control and exposes no Modbus write path.

The immutable request is unit 1, FC03, start `551` (`0x0227`), quantity `2`,
sequence `0x19`. It runs after `514 x 16` energy and before the existing,
unchanged `553 x 6` warning/fault request. Its sanitized request SHA-256 is
`6ca3776bb36eade99c93a97ee34386f44951674e297b181ed6eaa043b989ac36`;
the synthetic `R551=1, R552=7` response fixture SHA-256 is
`509c179e86d3fb18fd6cd2073097e193492bee72267704bf81ef46d3e8101c89`,
and its FC03-exception fixture SHA-256 is
`40950ff784256db70daae36f6320b126f4917ff649f6bb996ec5982f80306ad0`.
Tests lock the bytes, range, order, one-connection behavior, full-U16 relay
preservation, and no-partial-snapshot failure path.

This offline promotion deliberately does not claim a new target read or a
simultaneous Modbus/cloud relay bracket. The exact address and raw semantics
come from the compatible maps and existing canonical schema/fixture; a first
supervised target read remains pending. The production code contract is now
24 sequential requests on the first fresh connection and 22 on later fresh
connections after the two physical gates are cached. `BMST`, the source-local
register-551 state, and canonical `AC` raise the exact Modbus surface from 77
to 80 unique metrics. Any status-read transport/protocol failure or invalid
register-551 low nibble rejects the complete snapshot without retry or
reconnect so configured cloud fallback can run.

## Stage 22: Signed Output and Torn-Pair Guard (Supersedes Stage 19)

At `2026-08-16T17:16:33Z`, the Stage 19 positive-only decoder caused the
production priority chain to reject a Modbus snapshot because output high-word
register 691 was `0xFFFF`, then continue to the Jinko source as designed. This
is direct target evidence that the output
register family enters the negative sign-extension domain. The application log
did not include registers 633-636, registers 692-694, or the resulting Jinko
phase values, so it is not recorded as an exact negative magnitude correlation.

This stage supersedes only Stage 19's accepted high-word and value domain. The
output decoder consequently uses the compatible-map low/high pairing while
retaining a conservative, mechanically safe value domain. It joins 633/691
through 636/694 low-word-first, converts the full word to signed 32-bit, accepts
only high words `0x0000` and `0xFFFF`, requires every joined value to remain in
`-32767..32767 W`, and compares the three-phase sum to the total in signed
`int64`. Register 637/695 remains ignored.

The symmetric bound is what makes the two separate reads safe across a zero
crossing. A negative low word paired with a later `0x0000` high decodes above
`32767 W`; a nonnegative low word paired with a later `0xFFFF` high decodes
below `-32767 W`. Both fail before the phase-sum gate, including constructed
cases where an unsigned or naively signed sum could otherwise still match.
Within the envelope, the high word contains sign extension only, so ordinary
magnitude changes with an unchanged sign cannot tear the value. The boundary
is not derived from inverter rated power or AC pass-through current.

This promotion changes neither the fixed read plan nor the canonical surface:
the first fetch remains 24 requests, later fetches remain 22, and a successful
core snapshot remains 80 metrics. Unit tests cover both signed boundaries,
mixed and all-negative values, both torn-crossing directions, invalid high
words, exact signed-sum failure, and ignored apparent power. End-to-end client
tests cover successful signed publication plus fail-closed no-partial-snapshot
behavior. The independent synthetic signed-high protocol fixture is locked by
SHA-256 `c7f948fb86ca8dda4365843fc9840bf705574e599056b6dbf91f4b4f4bd420b2`.

## Stage 23: 2026-08-19 Grid-Power Torn-Pair Guard

At `2026-08-19T04:36:31Z`, the production priority chain rejected one Modbus
snapshot with this decoder error:

```text
decode grid powers: grid power L1 -65536W exceeds 65535W JKS family validation maximum
```

Both grid-power FC03 responses had therefore already passed framing, length,
sequence, identity, byte-count, checksum, and CRC validation. The signed join
can equal exactly `-65536` only when low register 622 from the first response is
`0x0000` and high register 687 from the immediately following response is
`0xFFFF`. No single value in the old accepted `-65535..65535 W` domain has
that representation: zero uses high `0x0000`, while an in-domain negative
value uses high `0xFFFF` and a nonzero low word. The evidence does not retain
the other six words or device-side update timestamps, so it cannot distinguish
an inter-request zero crossing from a non-atomic internal register-map update.
It does establish that the two accepted response blocks did not describe one
coherent in-domain L1 value. Jinko fallback succeeded for that poll and the
next Modbus poll succeeded, confirming the intended fail-closed priority path.

The old `±65535 W` check was not a complete coherence guard. A sign change can
produce a torn value that remains inside that envelope, and even the exact
phase-sum gate need not detect it. The regression fixtures preserve the phase
sum while exercising both directions:

```text
positive lows  0001 / 000A / 0014 / 001F
later highs     FFFF / 0000 / 0000 / FFFF
torn values   -65535 /   10 /   20 / -65505

negative lows  FFE1 / 000A / 0014 / FFFF
later highs     0000 / 0000 / 0000 / 0000
torn values    65505 /   10 /   20 /  65535
```

Production now uses the same symmetric signed coherence envelope as output
active power: every joined grid phase and total must be in
`-32767..32767 W`. If a nonnegative in-domain low word is paired with stale
`0xFFFF` sign extension, the result is at most `-32769 W`; if a negative
in-domain low word is paired with stale `0x0000`, the result is at least
`32769 W`. Both fail before the phase-sum check. Exact `+32767 W` and
`-32767 W` remain accepted; `+32768 W` and `-32768 W` fail closed.

This correction changes no address, sequence, request order, connection count,
metric identity, or metric count. A first fetch still performs 24 fixed reads
on one connection, later fetches perform 22, and there is no retry or reconnect
inside a fetch. The bound is an acquisition-coherence contract, not a claim
about rated power or AC pass-through. A future wider grid-power domain requires
new evidence and a pairing strategy that preserves sign coherence; widening
the numeric constant alone is not acceptable.

## Stage 24: 2026-08-19 Direct-Load Signed-Phase Coherence Guard

At `2026-08-19T08:50:31Z`, the production priority chain rejected one Modbus
snapshot with this decoder error:

```text
decode direct-load powers: direct-load phase A high word register 656 is 0xFFFF; only verified non-negative zero-high-word values are accepted
```

The exact low-word response `650 x 4` and immediately following
frequency/high-word response `655 x 5` had already passed framing, sequence,
logger identity, length, checksum, Modbus byte-count, and CRC checks. The error
establishes that target register 656 entered the canonical negative sign-word
shape. It does not retain paired low register 650, the other three high words,
or a simultaneous cloud value, so this evidence alone does not claim an exact
negative magnitude. Jinko fallback completed the poll, and the next Modbus poll
succeeded.

The primary V105.1 map identifies all four low/high pairs 650-653 and 656-659
as signed halves. The maintained Deye P3 profile has also long decoded all four
with its signed low-first 32-bit rule. Production now admits that documented
signed domain only for the three phase metrics `LPP_A/B/C`, under a symmetric
coherence guard:

- phase high words 656-658 must be canonical `0x0000` or `0xFFFF`;
- each joined phase must remain inside `-32767..32767 W`;
- exact `+32767 W` and `-32767 W` are accepted, while both `±32768 W` encodings
  fail closed;
- the phases remain independent and are never compared with the dedicated
  total, because Stage 16 disproved that equality.

For any real phase inside that domain, a low word sampled before a sign change
and an opposite sign word sampled afterward decodes outside the accepted
range. The exact synthetic edge `R650=0x0000/R656=0xFFFF` becomes `-65536 W`,
while the inverse `R650=0xFFFF/R656=0x0000` becomes `+65535 W`; both are
rejected. A coherent synthetic `R650=0xFFF6/R656=0xFFFF` decodes as `-10 W`
and is accepted. This envelope is an acquisition-coherence rule, not an
inverter or pass-through rating.

Dedicated total pair 653/659 deliberately stays in the previously verified
zero-high non-negative subset. Register 659 must remain `0x0000`, and register
653 retains the full `0..65535 W` range. The maps describe the wire pair as
signed, but no target evidence establishes a negative total; keeping the wider
positive subset also preserves three-phase pass-through headroom. A future
signed or more strongly coherent total contract needs new raw evidence and an
acquisition design recorded under MB-009.

An exhaustive production-code inventory found only three emitted telemetry
families that join halves from separate FC03 responses: direct load, grid
active power, and inverter output active power. All three phase decoders now
require canonical sign extension plus the same symmetric `±32767 W` coherence
domain. Grid and output additionally retain their independently validated exact
phase-sum gates. Capability words and five lifetime energy counters join halves
inside one FC03 response; generator production remains zero-only; incomplete
UPS, CT, and apparent-power pairs are ignored and cannot affect published
metrics.

This correction changes no address, sequence, request order, connection count,
metric identity, or metric count. The first fetch remains 24 fixed requests on
one connection, later fetches remain 22, and the core snapshot remains 80
metrics. Tests cover mixed and all-negative phases, every phase sign word,
`±32767` boundaries, `±32768`, both torn directions, noncanonical sign words,
independent phase/total mismatch, total `65535`, total-negative rejection,
successful signed publication, and fail-closed no-partial/no-retry behavior.

## Stage 25: 2026-08-19 Register 551-552 Operational Acceptance

Production logs recorded repeated successful Modbus polls with
`metric_count=109` before and after isolated failover events. For the deployed
configuration that count is the locked 80-metric core plus 29 optional Shelly
`grid_load` metrics. A core snapshot is returned only after all 22 steady-state
FC03 reads on one connection complete and every response passes framing,
sequence, logger identity, checksum, CRC, length, and decoder validation.
Therefore each of those successful polls necessarily completed the fixed
sequence-`0x19` `551 x 2` read and emitted both its source-local register-551
state and canonical raw `AC` metric.

This closes the Stage-21 first-target transport/decoder acceptance debt. It
does not reconstruct the exact raw R551/R552 words from aggregate poll logs,
does not expose register-551 upper bits that production intentionally ignores,
and does not correlate register 552 with a simultaneous cloud or physical
relay state. Those narrower evidence tasks remain MB-001. No named bit meaning
or automatic relay action is promoted from this operational acceptance.

One nearby poll exhausted the shared fetch deadline while the `551 x 2` block
was current and then fell back successfully to Jinko; the following Modbus poll
succeeded. Because the deadline covers connection setup and every preceding
request, that log cannot attribute the delay specifically to either register.
It changes neither the allowlist nor the no-retry/no-partial-snapshot policy.

## Stage 26: 2026-10-07 External CT Current and Signed Power

The owner confirmed the native CTs are connected directly to the inverter and
stopped the normal bridge before the supervised read. A separate, offline-tested
probe sent exactly unit-1 FC03 `613 x 7`, then `705 x 4`, on one connection under
one six-second absolute deadline. Both responses passed V5 framing, sequence,
identity, status, checksum, byte-count and Modbus CRC checks. No retry, reconnect,
scan, control request, container restart, or inverter-setting change occurred.

The capture ran from `2026-10-07T17:10:30.486342Z` to
`2026-10-07T17:10:30.7214029Z`. Identity-bearing full frames remain private;
the complete telemetry words are retained here without logger identity:

```text
613=0039 614=003E 615=0064
616=0065 617=0062 618=00AC 619=0173
705=0000 706=0000 707=0000 708=0000
```

Two compatible protocol maps mark these addresses read-only and agree on
external currents as signed 16-bit `0.01 A/count`, and external active power as
signed 32-bit `1 W/count`, with low words 616-619 paired respectively with
high words 705-708. Thus the capture decodes to currents `0.57/0.62/1.00 A`
and powers `101/98/172 W`, with independent total `371 W`.

The owner-supplied browser detail export had collection time
`2026-10-07T17:00:26Z` and matching inverter/logger identities. Its external CT
powers were `103/99/170 W`, total `372 W`; selected grid powers matched those
CT values, while internal powers were `99/86/164 W`, total `349 W`. This is
useful positive-flow corroboration, **not a synchronous bracket**: the cloud
sample is ten minutes and four seconds older. It contains no separately named
CT-current points; generic `G_C_L1..3` must not be used as independent proof of
613-615. Display ordering fields in that export are not register addresses.

The owner explicitly confirmed that negative CT power is valid and requested
publication without waiting for an export sample. Production therefore accepts
the documented signed contract with a conservative acquisition bound. This is
an explicit acceptance-evidence exception: all live high words here were zero,
and neither a negative raw CT pair nor independent CT-current calibration was
observed. Those checks remain MB-006. Synthetic negative vectors prove code
behavior, not an additional live observation.

Production reuses 613-619 from the existing `609 x 11` response and appends only
the fixed sequence-`0x1A` `705 x 4` request immediately afterward. Each high word
must be `0000` or `FFFF`; the joined signed value must be within
`-32767..32767 W`. This symmetric coherence envelope rejects mismatched halves
across a zero crossing, not legitimate negative power; it is not an inverter
rating or CT capacity. Wider values reject the whole snapshot and invoke the
configured fallback. CT total is read independently: the observed phase sum
does not establish a universal equality rule. No absolute-value conversion,
zero replacement, voltage alias, or calculated total is introduced.

The four powers retain canonical keys `CT1_P_E`, `CT2_P_E`, `CT3_P_E`, and
`CT_T_E`. Currents retain the documented S16 wire range at `0.01 A/count`, with
source-local keys `JINKO_MODBUS_R613_EXTERNAL_CT_L1_CURRENT`,
`JINKO_MODBUS_R614_EXTERNAL_CT_L2_CURRENT`, and
`JINKO_MODBUS_R615_EXTERNAL_CT_L3_CURRENT`, group `grid`, unit `A`.
The internal-current keys `G_C_L1..3` and all existing entities remain unchanged.

The core now contains **87 metrics: 76 canonical and 11 source-local**. The
first fetch sends **25** fixed FC03 requests; subsequent fetches send **23**,
with one connection and one absolute deadline each. Offline tests lock exact
new frames, order/counts, signed boundaries, zero-crossing tears, independent
total, no partial snapshot, and downstream signed publication/fallback behavior.

References:

- [Three-phase LV/HV V104-2, printed pages 33 and 37-38](https://hybrydaplus.pl/wp-content/uploads/2024/09/MODBUS.RTU_3PLV_HV_Protocol_V104-2.pdf)
- [SG01-HP3-AM2 HV V104.3.1, printed pages 33 and 38](https://forum.iobroker.net/assets/uploads/files/1706097675773-modbusrtu%E4%B8%89%E7%9B%B8%E9%AB%98%E5%8E%8B%E5%82%A8%E8%83%BD%E9%80%9A%E4%BF%A1%E8%A7%84%E7%BA%A6v104-%E9%AB%98%E5%8E%8B-3-1-1111_sg01-hp3-am2.pdf)

## Stage 27: 2026-10-07 Internal Grid Active Power

Following the CT expansion, the owner requested the next group, refreshed the
browser detail export, and reported that the load was practically unchanged.
The two maps cited in Stage 26 agree on internal active-power low words 604-607
and high words 700-703 (V104-2 printed pages 32/37; HV map pages 33/38): four
read-only signed low-first 32-bit pairs, `1 W/count`. Register 700 is the first
high word; neither reserved apparent-power word 608 nor 704 is included.

With the normal bridge still stopped, the offline-tested and independently
reviewed probe sent exactly unit-1 FC03 `604 x 4` (sequence `1B`), then
`700 x 4` (sequence `1C`) on one connection under one six-second absolute
deadline. Both complete 40-byte responses passed V5 framing, identity, sequence,
status, checksum, nested Modbus byte count and CRC validation. No retry,
reconnect, scan, settings write, or service restart occurred.

Capture interval: `2026-10-07T17:36:54.5475214Z` to
`2026-10-07T17:36:54.7889831Z`. Identity-bearing frames remain private; complete
redacted telemetry words are:

```text
604=0062 605=0056 606=0094 607=014C
700=0000 701=0000 702=0000 703=0000
```

| Canonical key | Local power (W) | Cloud power (W) |
| --- | ---: | ---: |
| `GS_A` | 98 | 98 |
| `GS_B` | 86 | 84 |
| `GS_C` | 148 | 148 |
| `GS_T` | 332 | 330 |

The matching-identity cloud sample was collected at `17:31:27Z`, five minutes
and 27 seconds earlier. Only L2 and total differ, by `2 W`. The owner confirmed
a stable load, but this is still a non-atomic comparison, not simultaneous
sampling. That same cloud sample had external CT powers `102/98/154 W`, total
`354 W`, independently supporting the distinction between internal and CT
surfaces. Internal currents remain their existing 610-612 fields.

Production adds only these two fixed reads after the existing CT high-word
read and emits canonical `grid/GS_A`, `GS_B`, `GS_C`, and `GS_T` in W. Each
power preserves the documented sign and accepts only canonical `0000/FFFF`
high words and joined values inside `-32767..32767 W`. This is an acquisition
coherence guard, not an inverter or pass-through rating. Total remains an
independent measurement: no equality gate or calculated replacement is added.
A bad pair or response rejects the entire snapshot for configured fallback.

Positive address/scale/phase/total correlation is supported by this capture.
Signed extension is map-backed and offline-tested; a live negative pair was
not observed. That narrower acceptance-evidence debt remains MB-007, together
with any future wider-domain acquisition work. It is not a claim that reactive
power, apparent power, or all operating conditions have been validated.

The complete core now contains **91 metrics: 80 canonical and 11 source-local**.
The first fetch sends **27** fixed requests, subsequent fetches **25**, still
one connection and one absolute deadline each. Golden protocol, signed-boundary,
independent-total, exact read-order/count, terminal-failure and downstream
publication tests cover the new group.

## Stage 28: 2026-10-07 UPS/Backup Phase and Total Power

The next requested group was UPS/backup load. Both compatible maps agree on
read-only low words 640-643 and high words 696-699, ordered A/B/C/total at
`1 W/count`. Unlike the signed CT and internal-grid pairs, both maps mark
these UPS halves **U16**. The documented joined format is unsigned low-first
U32; production deliberately accepts only the zero-high subset below.

References, visually inspected at the relevant complete pages:

- [Three-phase LV/HV V104-2, printed pages 34 and 37](https://hybrydaplus.pl/wp-content/uploads/2024/09/MODBUS.RTU_3PLV_HV_Protocol_V104-2.pdf)
- [SG01-HP3-AM2 HV V104.3.1, printed pages 35 and 37-38](https://forum.iobroker.net/assets/uploads/files/1706097675773-modbusrtu%E4%B8%89%E7%9B%B8%E9%AB%98%E5%8E%8B%E5%82%A8%E8%83%BD%E9%80%9A%E4%BF%A1%E8%A7%84%E7%BA%A6v104-%E9%AB%98%E5%8E%8B-3-1-1111_sg01-hp3-am2.pdf)

With the normal bridge still owner-stopped, an offline-tested and independently
reviewed probe sent exactly unit-1 FC03 `640 x 4`, sequence `1D`, followed by
`696 x 4`, sequence `1E`, on one connection with one absolute six-second
deadline. Both complete 40-byte responses passed all V5 and nested Modbus
framing, identity, sequence, status, checksum, count, and CRC checks. No retry,
reconnect, scan, acknowledgement, settings write, or service restart occurred.

Capture interval: `2026-10-07T18:17:21.2050275Z` to
`2026-10-07T18:17:21.5108766Z`. Complete identity-bearing frames remain private;
the redacted telemetry words are:

```text
640=0022 641=0048 642=0127 643=0191
696=0000 697=0000 698=0000 699=0000
```

| Canonical key | Local UPS power (W) | Solarman UPS power (W) |
| --- | ---: | ---: |
| `C_P_L1` | 34 | 34 |
| `C_P_L2` | 72 | 71 |
| `C_P_L3` | 295 | 292 |
| `UPS_P` | 401 | 397 |

The reference was fetched separately using exactly one Solarman token request
and one `currentData` request, with verified TLS and no retry, redirect,
discovery, Jinko authentication, token-state write, or logger connection.
The request interval was `18:17:03.4316761Z` to `18:17:03.9625381Z`; its
upstream collection time was **18:12:49Z**, four minutes and 32 seconds before
the hardware read. The response echoed the matching device identity and all
power fields explicitly used W. This is nearby, non-synchronous correlation,
not an atomic cloud/local measurement. The owner had reported a practically
stable load; the phase differences here are `0/1/3 W`, total `4 W`.

The same cloud sample contained distinct direct-load `LPP_A/B/C` values
`35/84/298 W` and `E_Puse_t1=417 W`. Those keys are not substitutes for UPS
phases/total. Neither matching totals in this capture nor nearby cloud values
establish a universal phase-sum equality rule.

Production reuses 640-643 from the existing sequence-`10` `640 x 7` block;
644-646 continue to provide the unchanged phase voltages. The immediately
following sequence-`1E` `696 x 4` read replaces the old sequence-`02`
`643 x 1` request, which is removed from the closed allowlist. Each UPS pair
requires high word `0000` and retains the entire unsigned low-word
`0..65535 W` range. There is no signed cast, absolute-value conversion,
phase-sum equality gate, derived total, or alias to another power surface.
Any nonzero high word or invalid response rejects the complete snapshot.

This accepts only a bounded subset of the documented U32 format. Nonzero
high-word behavior, rollover coherence, and atomic low/high acquisition are
**not** claimed as live-validated. The retained `65535 W` software boundary is
not an inverter/pass-through rating. Wider-domain work remains MB-003.
Registers 647-649 remain excluded (the maps mark those currents unused).
No new BMS, apparent/reactive power, PF, energy, or status interpretation is
implied by this UPS stage.

The core now contains **94 metrics: 83 canonical and 11 source-local**.
Only `consumption/C_P_L1`, `C_P_L2`, and `C_P_L3` are new; `ups/UPS_P` keeps
its existing identity. The request count remains **27 first / 25 subsequent**,
with one connection and one absolute deadline per fetch. Offline regressions
cover the exact replacement frame, order/counts, zero and unsigned boundaries,
nonzero-high rejection, independent totals, terminal failures with no partial
snapshot, stable HA/Prometheus identity, missing-value behavior, and fallback
timestamps. Synthetic boundary vectors are tests, not additional live captures.

## Stage 29: 2026-10-07 Remaining-Surface Audit (No Promotion)

The owner requested continuation across all remaining missing register groups.
The BMS, energy/DC-bus, firmware/status, apparent-power/PF and reactive-power
tables were audited in parallel, with complete relevant PDF pages visually
checked. Findings are recorded under MB-004/005/007/008/015/017 in the
[backlog](./modbus-backlog.md). Hardware-dependent nonzero, export, additional
battery/MPPT, generator/AUX, fault-bit and wider-coherence items remain explicit
exclusions; no operating conditions or settings were changed to manufacture
evidence.

The owner's current detail export is collected at `2026-10-07T18:43:51Z`.
Its category fields use `storageName` as the canonical key; display `key`
and `serialNumber` are not register addresses. Only selected telemetry was
inspected; Stage 29 did not modify, stage or commit the user-owned export or
fixture, including the fixture's pre-existing working-tree changes.

The two Stage-26 protocol maps agree on the BMS mirror meanings but not the
LV/HV scales. Their firmware tables agree on a small exact read set, while
their lifetime-PV rows are reserved and their DC-bus candidates conflict.
The HV PF row additionally mixes `R` and `R/W` access labels; it cannot be
assumed to be a measured power factor. These findings prevent blindly copying
cloud values or widening contiguous register ranges. The newer map's incomplete
reactive table is not a replacement for target evidence.

Prepared private, Git-ignored diagnostics retain the previous one-shot safety
contract: immutable FC03 requests, offline golden/mutation/failure tests,
exact ordered send budgets, one connection with one six-second deadline, and
no retry, reconnect, scan, acknowledgement or write function. The BMS plan is
only `210 x 9`; the metadata plan is `2 x 1`, `11 x 1`, `14 x 5`, `24 x 1`.
The output/relay evidence plan is exactly `551 x 2`, `627 x 12`, `691 x 5`,
`620 x 1`, `709 x 1`: it reuses existing approved ranges and separately reads
documented external-grid apparent candidates, excluding ambiguous PF word 621.
Synthetic response vectors are deliberately labelled synthetic, not captures.
All three helpers passed offline tests and vet checks and received independent
review; only the first two were attempted in no-argument dry mode below.

The bounded Solarman reference helper was also extended with an explicit
numeric allowlist for these comparisons. Field-specific units, missing values,
signed values, source identity and collection age remain checked. Offline
tests and independent review passed; the extended helper was not invoked live
during Stage 29.
There is still no Jinko token refresh or token-state mutation.

Live validation is **blocked by startup of these new diagnostic executables**,
not by a confirmed Modbus exception: no-argument runs stalled before their
first plan output with zero CPU usage. Their offline Go tests and vet checks
passed, but this does not establish that the live programs can execute.
Only the exact owned dry-run process trees were stopped; no live-mode flag
was supplied and no inverter request was sent. Relevant Windows event checks
did not identify a matching Defender event, so antivirus involvement is only
a hypothesis, not a diagnosed cause. No security setting was changed and no
alternate execution mechanism was used to bypass the startup issue.

The public bridge endpoint still returned HTTP 502, consistent with the
owner-stopped bridge, but that HTTP result alone is not proof of process state.
No container was started, rebuilt or deployed. No new register group is
promoted by this stage: the production contract remains **94 core metrics,
27 first / 25 subsequent fixed reads**. Resume from the prepared, reviewed
one-shots only after executable startup works and the stopped-bridge condition
and fresh reference are rechecked. Do not label the remaining backlog complete.

## Stage 30: 2026-10-08 Raw Metadata Implementation (Default-Off)

The owner requested actual code completion while retaining manual container
rebuilds. The two compatible metadata maps' complete relevant pages were
visually rechecked. Their agreement supports an experimental raw-text path,
not a new numeric measurement or a claim of target validation.

`MODBUS_METADATA_ENABLED` / `--modbus-metadata-enabled` defaults to false.
Opting in inserts exactly four FC03 requests after the two profile gates:
`2 x 1` (sequence `1F`), `11 x 1` (`20`), `14 x 5` (`21`), and
`24 x 1` (`22`). Conflicting words 12/13 remain excluded. There is still one
connection, one absolute deadline, strict response validation, and no retry,
reconnect, write or arbitrary range. Default counts remain **27/25**; enabled
counts are **31/25** after complete profile/metadata acquisition is cached.
Metadata failures/cancellation leave neither a partial metadata vector nor
cached profile gates. Each returned snapshot owns a fresh metadata map.

The six strings and their exact raw representations are documented in
[collected data](./collected-data.md#optional-raw-modbus-metadata). Leading zeros,
word order and hexadecimal digits survive unchanged. R24 accepts only raw
codes 0..4 and is not interpreted as a battery count. No `MAIN`/`HMI` alias,
BMS scale/sign assumption, or numeric metric is added: the core stays **94**.

MQTT/HA uses existing diagnostic discovery with stable IDs and source-current
values. Missing fallback fields do not inherit previous Modbus strings, and
healthy Shelly data cannot make inverter metadata available. Prometheus adds
a bounded six-key `device_metadata_info` family, gated on inverter poll health;
arbitrary/private metadata is excluded. Existing numeric retention is unchanged.

Offline tests lock independently assembled synthetic request/response vectors,
exact request plans, write/range mutation rejection, raw formatting, unsupported
codes, every metadata-block failure, cancellation, cache ownership, source
fallback/recovery, HA availability and both Prometheus label modes. These
vectors are explicitly not live captures. Independent code review found no
actionable issue. `go build ./...` and `go vet ./...` passed. The sequential
`go test -work -p 1 -count=1 -timeout=45s ./...` passed all eleven runnable test
packages; Windows blocked creation of `solarman.test.exe` as a virus or
potentially unwanted software, so the full suite did **not** pass. Two earlier
parallel-run local-HTTP timeouts in app/Shelly tests did not recur in three
isolated repetitions or the sequential package run; no timeout was relaxed.

A no-argument BMS diagnostic still stalled before first output and was stopped
without any live-mode flag or device request. No security setting or execution
method was changed to bypass this. No hardware/cloud request, deployment,
container rebuild/start, or inverter setting change occurred in this stage.
MB-017 target acceptance and the other equipment/mapping-dependent backlog
items remain open; an ordinary rebuild must not enable this opt-in.

## Stage 31: 2026-10-08 BMS Subset and Raw Metadata Target Capture

Normal no-argument dry runs now completed without changing code execution
methods or security settings. The earlier startup cause remains undiagnosed.
The owner freshly confirmed that JinkoBridge and other logger pollers were
stopped and explicitly approved the exact BMS and metadata one-shots.
Exactly five FC03 application requests were sent: one `210 x 9` exchange on
one connection, then the four metadata exchanges on a second connection.
Each plan had one six-second absolute deadline and no retry, reconnect, scan,
acknowledgement, Modbus write, configuration change or container restart.
Complete identity-bearing captures are retained privately in ignored tools.

The BMS exchange ran from `06:01:07.809728Z` to `06:01:07.9443022Z`:

```text
210=1950 211=0000 212=0000 213=0016 214=0064
215=1808 216=0001 217=04C4 218=0000
```

The separate bounded Solarman helper made one HTTPS token request and one
currentData request, from `06:03:33.4885079Z` to `06:03:33.9289256Z`, with no
retry, redirect or token-state write. Its echoed identity matched the pinned
device. Collection time was `06:02:38Z` (about 90 seconds after the BMS capture,
55.93 seconds before the cloud response). The owner's updated detail export
independently has that same collection time and values. This is nearby
correlation, not an atomic simultaneous sample.

| Register | HV interpretation | Cloud value | Publication decision |
| --- | --- | --- | --- |
| 210 | 648 V | 648 V charge voltage | `BMS_C_V` |
| 211 | 0 V | 0 V discharge voltage | Defer: zero-only evidence |
| 212 | 0 A | 0 A charge-current limit | Defer: zero-only evidence |
| 213 | 22 A | 22 A discharge-current limit | `BMS_D_C_L` |
| 214 | 100% | 100% SOC | Independent `BMS_SOC` |
| 215 | 615.2 V | 615.2 V BMS voltage | `BMS_B_V1` |
| 216 | +0.1 A under HV scale | +0.1 A BMS current | Defer: negative encoding/sentinels unproven |
| 217 | 22 C | 22 C BMS temperature | Independent `BMST` |
| 218 | 0 A | 0 A maximum charge current | Defer: zero-only evidence |

The maps agree on field meanings but the HV table explicitly selects 0.1 V
and 0.1 A instead of the LV table's 0.01 V and 1 A. The nonzero target/cloud
values resolve that difference for this named HV profile; this stage does not
claim identical LV/HV scales or infer support for other hardware. The bank is
marked R/W; only the explicitly approved FC03 read is implemented. No R219 or
other adjacent field is added. The production sequence is `0x23`, distinct from
the metadata sequences; offline wire goldens use a synthetic identity.

Five fields are accepted, adding three canonical keys and replacing two
aliases. R210/R215 retain the existing 0..1000 V validation envelope, R214
requires 0..100%, and R217 uses `(raw-1000)/10` within -100..100 C. R213 is a
nonnegative U16 whole-amp limit; its wire range is not a battery rating or a
claim that numeric extremes have been observed. Inverter `B_V1`, `B_T1` and
`B_left_cap1` remain independent, with no equality gate against BMS readings.
In this sample inverter `B_V1=615.6 V` and `B_C1=-0.02 A` differ from their BMS
counterparts. They must not supply missing BMS values.

Negative BMS current is normal and was explicitly confirmed by the owner.
That does not determine its exact register encoding. The observed positive
word is not used to invent signed or sentinel behavior: R216 is ignored for
now, with no absolute-value conversion, zero substitution or rejection of
otherwise valid snapshots. R211/R212/R218 are likewise ignored. Tests prove
that nonzero/FFFF values in all four positions leave the published subset
unchanged. A failed FC03 response or invalid published field still rejects the
complete snapshot for ordinary priority fallback. Remaining BMS work is MB-008.

The four metadata reads ran from `06:01:25.5299573Z` to `06:01:25.9868958Z`:

```text
2=0104 11=1C08 14=3001 15=1087 16=0000 17=2002 18=2017 24=0001
```

All framing/CRC/identity checks passed. The refreshed detail export reports
PTCv1 `0104`, MAIN `3001-1087-1C08`, HMI `2002-2017`, bootloader `08`, assistant
`1C`, and a one-way battery-input display. Only the exact raw strings are
promoted: R16 stays present as `0000`, R24 stays raw `1`, and no cloud-composite
or enum alias is introduced. Sanitized complete responses retain RTU payloads,
CRC and transport fields; only logger identity/outer checksum were changed in
the regression fixtures. Metadata is now enabled by default; an explicit
`MODBUS_METADATA_ENABLED=false` remains an opt-out.

The core is **97 numeric metrics (86 canonical, 11 source-local)**, plus six
raw metadata strings. Default counts are **32 first / 26 subsequent**; disabling
metadata gives **28/26**. Only metadata/profile properties are cached: BMS
mirrors are read on every fetch. Two-success tests lock one connection per
fetch, exact budgets, distinct BMS/inverter values, no duplicate keys, decoder
boundaries, terminal failures, cancellation and absent-field fallback behavior.

Separately, the Jinko parser now preserves eight allowlisted cloud text fields
instead of losing firmware strings or their leading zeros. These `cloud_*`
fields remain separate from raw Modbus metadata and existing numeric metrics
are retained for compatibility. Malformed/ambiguous text is omitted. MQTT's
existing primary ownership policy is unchanged, as is the six-key Prometheus
raw metadata allowlist; cloud-only metadata does not silently expand either.

Fresh noncached tests passed for all eleven runnable bridge test packages;
`go vet ./...`, `go build ./...` and the private probe offline tests passed.
The full suite remains blocked because Windows rejects creation of the
unchanged Solarman test executable as potentially unwanted software. No
security bypass was attempted. No deployment/NAS files, user-owned reference
files, container state, inverter settings or wiring were changed.

## Stage 32: 2026-10-08 Selected Scope and Exact Alert-Bit Evidence

The owner selected BMS, DC-link voltages, and status/fault interpretation,
and explicitly excluded reactive power. The backlog records that scope;
reactive support is not a completion condition or a pending diagnostic plan.
Existing cloud passthrough and existing entity identities are unchanged.

The owner refreshed the private detail export, whose collection time is
`2026-10-08T06:28:29Z` (09:28:29 Europe/Kyiv). Its identity matches the pinned
target. It still reports BMS current `+0.10 A`, charge voltage `648 V`, BMS
voltage `615.20 V`, temperature `22 C`, SOC `100%`, discharge-current limit
`22 A`, and zero discharge voltage/charge-current limit/max-charge current.
This is not the negative-current or nonzero-limit evidence needed for MB-008.
No new device or cloud diagnostic request was made. The existing fixed raw
`210 x 9` helper gained offline high-bit preservation tests and a precise
negative-sample checklist; this did not change its single-request plan.

Visual reinspection of HV printed pages 31-33 and V104-2 pages 31-32 confirms
that no accepted DC-link address is available from the 601/602 candidates.
HV describes grid line voltage, including a reserved 601; V104-2 describes
battery negative currents despite voltage units. Cloud `HV_V=737 V` and
`BN_V=368 V` do not identify a Modbus address. R33 is voltage-class metadata,
not live DC voltage. MB-015 remains blocked on a compatible source definition;
no read, scale inference, or new production metric is added.

For MB-016 the code now provides exact diagnostic bit positions without
inventing semantic labels. `ModbusAlertSignature.ActiveBits()` returns a fresh
ordered list of `{register, bit}` pairs for all six raw words, including every
reserved/unknown bit. Bits are zero-based; an inactive signature serializes as
`[]`. Existing opt-in correlation logs add `modbus_active_bits` alongside
their original raw words. The detected HA push appends references such as
`R553.b1`, explicitly labelled with unverified fault names/meanings. All 96
possible positions fit in the notification without truncation. Recovery text,
signatures, cooldowns, alert counts, source selection and request plans are
unchanged. No automatic acknowledgement, new cloud job, additional sensor,
or named warning/fault mapping is introduced.

Tests cover every single bit in every word, mixed/all-zero/all-one vectors,
ordering, slice independence, JSON arrays, all correlation log paths, original
word/ID/metric preservation, notification size, and recovery behavior. Fresh
source/app/Modbus/HA/Prometheus/alert package tests, `go vet ./...`, and
`go build ./...` passed. The previously recorded Windows block on the Solarman
test executable remains unresolved; a fully green suite is not claimed.
The numeric core remains 97 and default request counts remain 32/26.

Named bit meanings still require a known event and firmware-compatible
mapping; relay-state correlation (MB-001) is also not closed. No deployment,
container operation, live read, inverter setting or wiring change occurred.

## Stage 33: 2026-10-08 Passive Bounded BMS/Status Evidence

The owner requested autonomous progress without repeated continuation prompts.
To collect naturally occurring conditions without repeated one-shot requests,
`MODBUS_VALIDATION_EVIDENCE_ENABLED` adds an explicitly opt-in observer of
already-approved production reads. It is disabled by default, requires Modbus
first in source priority, and requires INFO-capable logging (`trace`, `debug`,
or `info`). It does not start a worker, fetch a cloud source, expand the read
plan, retry, send a notification, or change any device setting.

The Modbus client copies raw BMS 210-218, power/relay 551-552, warning/fault
553-558, and run-state 500 only into a complete successful snapshot. Every
block retains UTC start/end timestamps and a whole-fetch window. These are
sequential acquisitions, not an atomic snapshot. Full R551 upper bits and
ignored BMS words are preserved without interpreting them. A fixed-size
internal sidecar owns these values and is excluded from public snapshot JSON,
HA discovery/state, Prometheus, numeric metrics, and metadata.

Only a primary Modbus snapshot accepted by Priority while its context is not
canceled reaches the observer. It validates acquisition windows and parity
with all six public raw alert words before consuming any budget. Failed,
malformed, canceled, rejected, or cloud-fallback samples do not become evidence.
The record contains no serials, addresses, credentials, frames, or arbitrary
metadata, and uses the existing INFO log sink with no separate file writer.

Nine once-per-process milestones cover the first accepted sample; first
nonzero and first nonzero/non-FFFF values for each of R211/R212/R218; and first
high-bit and first high-bit/non-FFFF R216. High-bit does not mean proven
negative current, and FFFF is not silently treated as either a value or a
sentinel. Power/relay/alert/run-state changes have a separate 64-record budget
and one-minute minimum interval. Comparison uses the last emitted vector, so
a settled throttled change can be retained on a later poll. The final
transition record marks exhaustion. Simultaneous reasons coalesce; the upper
bound is 73 records per process, with independent BMS milestones still eligible
after the status budget is exhausted. Restart resets these bounded budgets.
Logging is best effort and normal container log retention/rotation still applies.

Regression tests lock byte-identical request plans with the option on/off,
32/26 default and 28/26 metadata-disabled counts, 97 numeric metrics, ignored
BMS bit-pattern preservation, fresh array ownership, complete windows, every
late-read failure, cancellation, fallback/acceptance boundaries, deduplication,
rate limiting, budget exhaustion/restart, log privacy and public serialization.
Independent HA and Prometheus tests retain their exact published surface when
an internal sidecar is present. All eleven runnable package test suites passed
fresh, as did `go vet ./...` and `go build ./...`. The previously recorded
Windows block on creation of the unchanged Solarman test executable remains;
a fully green suite is not claimed and no security bypass was attempted.

This is evidence-collection infrastructure, not new mapping evidence. MB-008
still needs independent negative-current/nonzero-limit correlation; MB-001 and
MB-016 still need observed states and compatible meanings. DC-link MB-015 has
no accepted address, and reactive power remains explicitly out of scope. No
new live device/cloud request, deployment, container operation, inverter
setting, or wiring change was made while implementing and testing this stage.

## Stage 34: Firmware-Specific Energy Units

The metadata and energy capture after the vendor firmware update requires a
different divisor for registers 514-529. The old firmware keeps its existing
tenths-of-kWh decoding; the updated firmware uses whole kWh. The decoder selects
only these two recorded protocol/control/communication tuples:

| Capture | Protocol | Control | Communication | kWh/count |
| --- | --- | --- | --- | --- |
| 2026-10-08 | `0104` | `3001-1087` | `0000-2002-2017` | `0.1` |
| 2026-11-30 | `0105` | `3001-1133` | `0000-2001-C048` | `1` |

The newer capture used one owner-authorized production read plan while the
bridge was stopped, from `2026-11-30T16:00:29Z` to `16:00:37Z`. All 32 approved
FC03 responses passed existing transport and decoder gates. No write,
additional register range, retry or cloud request was made. Energy words were:

```text
514-529 = [9,10,1230,0,1260,0,34,0,3338,0,18527,0,33,3701,0,2]
```

Earlier same-day recorded totals, before this firmware capture, were
1230.2 kWh charged, 1259.3 kWh discharged, 3337.9 kWh imported and
18527.7 kWh exported. Keeping the old divisor on the new words incorrectly
produces 123, 126, 333.8 and 1852.7 kWh. The updated tuple instead produces
1230, 1260, 3338 and 18527 kWh. Whole-count resolution can lose the prior
fractional part; the bridge does not invent missing tenths or rewrite history.

This is an explicit compatibility decision for the observed target tuple,
supported by counter continuity and upstream reports of the same energy-unit
change ([ha-solarman issue 782](https://github.com/davidrapan/ha-solarman/issues/782),
[evcc change 33074](https://github.com/evcc-io/evcc/pull/33074)). A contemporaneous
independent Solarman/display comparison of the new firmware remains pending;
the available private export is still from October 8. These sources do not
justify applying the scale to every protocol-0105 device or a numeric firmware
threshold. Nonzero PV/grid operation was not present in this capture and is
not newly validated by it. No previously unvalidated BMS or fault word is
promoted, and the nonzero phantom generator counter remains omitted.

The scale is cached with successful profile/metadata acquisition. The default
request budget remains 32 on the first fetch and 26 thereafter. Metadata-disabled
operation still uses 28/26 requests, but now omits all twelve energy metrics.
An unknown tuple also omits those metrics and warns at profile acquisition;
other validated measurements remain available. This leaves 85 metrics, or 74
when the eleven unvalidated generator metrics are also omitted. A recognized
tuple retains the 97-metric maximum, or 86 without generator telemetry.
Restart the bridge after a firmware update to refresh the cached tuple.

Regression coverage includes both tuples, all twelve energy keys, U32
low-word-first counters, legacy fractions, missing/changed metadata, invalid
divisors, failed metadata acquisition, unchanged non-energy values and exact
first/subsequent request bytes. The Android parser consumes normalized kWh
unchanged for both versions and leaves absent energy unknown while retaining
fresh battery readings. Metric names, MQTT discovery identities, kWh units
and the Home Assistant card contract are unchanged.

## Stage 35: Bounded V5 Heartbeat Handling

Operator logs reported `refusing V5 response length 14` at several different
approved register blocks. The former envelope reader rejected the declared
length after reading only `A5 01 00`, so those logs do not establish the control
code, checksum or identity of the incoming frame. They establish a framing
failure before any Modbus payload or register value was decoded.

The [pysolarmanv5 protocol documentation](https://github.com/jmccrohan/pysolarmanv5/blob/main/docs/solarmanv5_protocol.rst)
defines control `0x4710` as heartbeat traffic. Actual captures in
[upstream issue 19](https://github.com/jmccrohan/pysolarmanv5/issues/19) show a
14-byte envelope with a one-byte zero payload, including heartbeats interleaved
with normal Modbus replies. This is protocol evidence for a narrowly accepted
service envelope, not a live capture from this installation.

The transport reads complete length-delimited envelopes within its existing
128-byte allocation cap. It consumes only this exact heartbeat shape after
validating the start/end markers, declared length, checksum and configured
logger identity. Heartbeat sequence bytes belong to the logger and are not
treated as the outstanding FC03 response sequence. A maximum of four heartbeats
is accepted across one fetch; the fifth aborts the session. The original
absolute deadline, one approved FC03 send per read, response sequence checks,
RTU CRC and register decoders remain unchanged. No heartbeat acknowledgement,
clock update, retry, reconnect or extra register read is sent.

Offline regression coverage exercises heartbeats before and between replies,
fragmented/coalesced streams, malformed service envelopes, wrong logger
identity, stale Modbus responses, session-wide limits and missing replies.
An accepted service envelope emits an informational heartbeat message without
raw bytes or the logger serial. A subsequent successful local poll after an
operator rebuild is still needed to confirm recovery on the target logger.

## Stage 36: Isolated Output-Power Coherence Failures

An operator log reported output pair 633/691 decoding to `65479 W` after the
heartbeat update. Given the decoder's validated high-word domain, this means
low `0xFFC7` and high `0x0000`; a coherent signed `-57 W` would require high
`0xFFFF`. The log establishes an incoherent pair, not an actual `-57 W`
measurement or a collision with cloud polling. It cannot distinguish a sign
change between the two requests from a non-atomic firmware register update.

The signed domain and exact phase-sum gates remain unchanged. A range or sum
failure now omits all four `INV_O_P_L1..3`/`INV_O_P_T` metrics for that fetch,
instead of discarding separately validated battery measurements. Every active
high word is checked for supported encoding before this classification, so an
early incoherent phase cannot conceal an unsupported later high word. Wrong
word counts, unsupported high words, transport/CRC failures and invalid
remaining measurements still abort the entire fetch.

The client must complete the original fixed plan under the same absolute
deadline before publishing the remaining metrics and an omission warning.
There is no sign repair, zero substitution, stale-value reuse, extra read,
retry or reconnect. The next coherent poll restores all four powers. A
recognized firmware tuple yields 93 rather than 97 metrics on an otherwise
valid poll, or 82 rather than 86 when generator telemetry is also omitted.

Offline regressions cover the reported pair, both sign-tear directions, sum
mismatch, later invalid encodings/measurements, retained SOC, exact request
budgets and recovery on the next coherent poll. This changes error isolation,
not the evidence supporting register meanings or the accepted value domain.

## Stage 37: Single-Response Output Acquisition

The owner authorized validation and deployment of one FC03 block `627 x 69`
after a production output pair decoded to `65479 W`. The V104.2 and HV
V104.3.1 maps place 627-695 in the read-only real-time area and retain the
existing output scalar and low/high-word meanings. This is a specific block
acquisition change, not a generic read or discovery scan. Intervening words,
including reserved entries, are transferred but never interpreted or emitted;
the other approved measurements retain their own reads and validation.

With the operator confirming that local pollers were stopped, one exact
request ran from `2026-12-04T16:18:10.4894206Z` to
`2026-12-04T16:18:10.7362195Z`. The target returned all 69 words in one
170-byte V5 frame through the production transport/parser, with valid logger
identity, sequence, outer checksum, FC03 byte count and RTU CRC. The probe
used one connection, one send, an eight-second absolute deadline and an
exclusive attempt marker; no retry, reconnect, acknowledgement or write was
performed. No simultaneous cloud request or independent display reading was
taken. The selected raw output fields were:

```text
R627-638: 2328 2307 2350 65526 65516 60 65478 65459 111 65512 270 5004
R691-695: 65535 65535 0 65535 0
phase/total power: -58 / -77 / +111 / -24 W
voltage: 232.8 / 230.7 / 235.0 V
current: -0.10 / -0.20 / +0.60 A
frequency: 50.04 Hz
```

The signed phase sum is exactly the dedicated total. This establishes that
the post-update target accepts the combined range and can supply coherent
negative high words in the same response. It does not establish an independent
power calibration or prove that every previous mismatch came from request
timing. Compatibility on older firmware is covered by protocol/decoder tests
and the compatible maps, not a new live read of an older-firmware device.

Production replaces the old sequences `0x0E`/`0x0F` with one fixed sequence
`0x24`. Old short output replies cannot satisfy that request. The frame cap is
raised from 128 to exactly 170 bytes, the size of the largest approved reply;
oversized frames remain rejected before allocation. The plan is now 31 reads
on the default first fetch and 25 thereafter, or 27/25 with metadata disabled.
Canonical metrics, units and firmware-specific energy decoding are unchanged.

This removes the client's inter-request output sign-change window. A single
FC03 response does not guarantee atomic device-side register updates, so the
existing encoding/range/sum gates and Stage-36 omission safeguard remain.
There is no fallback to separate output reads or guessed sign correction.
Offline coverage includes an independent full-size wire oracle, the captured
negative payload, sign transitions across polls, ignored intervening words,
fragmented responses with heartbeats, retired request/reply rejection, exact
read budgets, malformed packets and preservation of validated battery data.
