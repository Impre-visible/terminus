# Data format (schemaVersion 3)

One folder per recording in Documents, named `yyyy-MM-dd_HH-mm-ss_<slug>` (phone's local time). The slug comes from the trip field: accents removed, lowercase, any character other than a letter or digit replaced by `-`, 40 characters maximum. The zip export contains this folder at its root.

The source of truth is the Kotlin `shared` module (`Samples.kt`, `SessionMeta.kt`, `SessionNaming.kt`). The iOS app produces each row by calling these functions.

## Common rules

- Comma-separated CSV, header on the first line, `\n` line endings, UTF-8, no quotes.
- `t`: Unix seconds, **3 decimals**, everywhere. Core Motion and altimeter timestamps (counted from phone boot) are converted with `Date().timeIntervalSince1970 - systemUptime`, measured when the recording starts.
- Numbers: decimal point, fixed number of decimals (given below), never scientific notation. Special values: `nan`, `inf`, `-inf`.
- Booleans: `1` or `0`.
- Invalid iOS values are kept as is: `-1` for an unknown accuracy, speed or course.

## locations.csv (CLLocationUpdate, `.otherNavigation` mode)

| Column | Unit | Decimals | Notes |
|---|---|---|---|
| t | Unix s | 3 | GPS fix timestamp |
| lat, lon | WGS84 degrees | 7 | |
| h_acc | m | 1 | negative if invalid |
| alt | m | 1 | altitude above sea level |
| v_acc | m | 1 | negative if invalid |
| speed | m/s | 2 | negative if unknown |
| speed_acc | m/s | 2 | negative if invalid |
| course | degrees | 1 | 0 = north, negative if unknown |
| course_acc | degrees | 1 | negative if invalid |
| stationary | 0/1 | | "stationary" according to iOS |

## motion.csv (Core Motion deviceMotion, 20 Hz, `.xArbitraryCorrectedZVertical` reference frame)

| Column | Unit | Decimals |
|---|---|---|
| t | Unix s | 3 |
| ax, ay, az | g (user acceleration, without gravity) | 4 |
| gx, gy, gz | g (gravity) | 4 |
| mx, my, mz | µT (calibrated magnetic field) | 2 |
| mag_acc | -1 uncalibrated, 0 low, 1 medium, 2 high | integer |

## activity.csv (CMMotionActivityManager)

`t, stationary, walking, running, automotive, cycling, unknown, confidence`. `t` is the start of the activity, the six flags are 0/1, `confidence` is 0 (low), 1 (medium) or 2 (high). One row per change reported by iOS.

## altitude.csv (CMAltimeter)

| Column | Unit | Decimals |
|---|---|---|
| t | Unix s | 3 |
| rel_alt_m | m, relative to the start | 2 |
| pressure_kpa | kPa | 4 |

## markers.csv

`t, kind, lat, lon, h_acc, mode`. `kind` is `monte`, `a_quai`, `repart` or `descendu` (labels in the app: Boarded, Stopped, Departing, Got off; `a_quai` keeps its historical code and also applies to a bus stop). `lat`, `lon` (7 decimals) and `h_acc` (1 decimal) come from the last GPS fix received, or are empty if no fix has been received yet. `mode` (`metro`, `tram`, `bus`, `train`) is only filled for `monte`: the vehicle being boarded, which describes trips with transfers (for example `monte` in `metro`, `descendu`, then `monte` in `tram`). Files from schemas 1 and 2 only have 5 columns and remain readable.

## battery.csv (every 60 s at most, and at start and stop)

`t, level_pct, state, low_power`. `level_pct` as an integer; iOS only reports the level **to the nearest 5%**, and `-100` means "unknown". `state`: 0 unknown, 1 on battery, 2 charging, 3 full. `low_power`: Low Power Mode.

## meta.json

```json
{
  "device": {
    "model": "iPhone",
    "system": "iOS 26.1"
  },
  "end": 1795850460.000,
  "locations": 120,
  "markers": 5,
  "mode": "metro",
  "note": "D vers Gare de Vénissieux",
  "schemaVersion": 3,
  "start": 1795850100.000
}
```

Sorted keys, 2-space indentation. `end` is absent until the recording has been stopped cleanly (app killed along the way). `start` and `end` are in Unix seconds with 3 decimals. `mode` is the transport mode chosen at start (`metro`, `tram`, `bus` or `train`); with transfers, the details are in `markers.csv`.

## History

- **3**: `mode` column in `markers.csv`, filled on each `monte` (transfers).
- **2**: `mode` added to meta.json. The CSVs are unchanged.
- **1**: prototype format plus `schemaVersion`. A meta.json without `schemaVersion` is read as version 1, without `mode`.

## Schema evolution

Any column or unit change increments `schemaVersion`. The JVM reader (`RecordingReader`) rejects an unexpected header rather than guessing.
