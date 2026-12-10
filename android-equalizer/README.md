# Jinko Equalizer

An offline Android journal for tracking battery module groups during the test sequence supplied by Jinko support. Android 8.0 or later. English and Ukrainian follow the phone language.

## Use

1. Number the physical modules consistently, then select the three original modules in Settings. The remaining three form the added group.
2. Confirm the test conditions with support and the installer. The Steps screen follows the supplied sequence for each group: charge to 100%, discharge to 10%, charge back to 100%, recording any SOC jumps. Confirm the discharge settings before beginning; the app does not adjust protection thresholds.
3. Record any combination of two to six modules, SOC, stage, date/time and notes. Optional fields include voltage, current, power, battery temperature and cumulative charge/discharge counters. Custom groups are journal entries, not additional procedures approved by the manufacturer.
4. To capture existing bridge readings, configure its HTTPS Prometheus metrics URL. Tap **Read from bridge**, review the sample and select **Use this reading**, then save. Module numbers always come from your selection. Samples older than three minutes or with failed inverter health cannot be applied. The app makes no inverter or logger requests.
5. Review and edit records in Journal. Export CSV for support or JSON for a complete backup. Restoring JSON replaces the current journal after confirmation. Uninstalling or clearing app data removes the local journal; Android cloud backup is disabled.

SOC belongs to the connected group. The app does not estimate individual module SOC from group percentages or declare a battery balanced or safe. Checkpoints require matching groups and chronological readings; deleting/editing a checkpoint updates progress. An SOC jump calls for review with support before recombining the groups. The support instructions call for qualified individual-module DC charging if their group test does not resolve the issue.

## Bridge data

The default `solar` metric prefix is supported. BMS SOC and voltage take precedence over inverter battery readings. Current uses the validated inverter battery measurement; power is positive for discharge and negative for charging. Battery temperature prefers BMS. Energy values are lifetime counters, not per-test totals.

Freshness uses the inverter's `solar_up` and `solar_last_update_timestamp_seconds`, matching its device/source labels. Independently collected Shelly data cannot refresh stale battery data. Missing measurements remain empty; zero is retained. Ambiguous inverter identities are rejected. The original bridge sample is preserved alongside manually editable values in JSON; CSV identifies bridge-assisted entries and their source time.

Only the configured HTTPS endpoint is contacted, on request. URLs with credentials, queries or fragments and redirects are rejected. There is no account, analytics, background polling, remote write or charge control.

## Build and check

Use JDK 17 and Android SDK Platform 37.2. The Gradle wrapper is checksum-pinned. Create an ignored `local.properties` with `sdk.dir` pointing to the local Android SDK. Optionally set `equalizer.defaultBridgeUrl` there to prefill the endpoint for a personal build; no endpoint is committed.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

On macOS/Linux use `bash gradlew` with the same tasks. The APK is `app/build/outputs/apk/debug/app-debug.apk`. This initial build uses the local Android debug signing key for sideloading; keep the same key for future in-place updates. It is not a Play Store release.

Unit tests exercise bridge parsing and freshness, record validation, chronological group checkpoints, JSON round trips, export escaping and URL validation. The app uses Android's atomic file replacement for storage and the system document picker for import/export; it does not request broad storage permissions.
