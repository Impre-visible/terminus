# Architecture

## Overview

```
shared/          Kotlin Multiplatform: models, CSV schema, meta.json, naming
  commonMain     pure code, no expect/actual
  jvmMain        recording reader (zip or folder), tools on Arch
  ios*           compiled into a static "Shared" XCFramework (macOS CI only)
tools/inspect/   JVM CLI that checks a recording
apps/ios/         XcodeGen project for the iOS apps (native SwiftUI)
  Recorder/      Terminus Recorder: sensors, markers, file writing
  Terminus/      the final app (trips, alerts)
apps/android/     native Android apps (Kotlin, Jetpack Compose, Material 3)
  terminus/      Terminus
  recorder/      Terminus Recorder (foreground service)
data/networks/    networks converted from official GTFS feeds
tools/gtfs/       GTFS to compact network conversion
i18n/             UI strings (JSON), source for the generated native files
.github/         CI: jvm (Linux) + ios (macOS); release on tag v*
```

## Choices and reasons

**Battery first.** Sensors, location and notifications go through the native iOS APIs (Core Location, Core Motion, `CLBackgroundActivitySession`), which know how to put the hardware to sleep. No JavaScript engine or interpretation layer: Swift and Kotlin/Native are compiled to arm64 machine code.

**Kotlin Multiplatform for shared logic.** The data format, then the detection engine (GTFS map matching, counting stops underground), must be written once and run identically on iOS, on Android later, and on the JVM for tests and replaying recordings on Arch. KMP compiles natively for iOS, with no embedded virtual machine.

**Swift/SwiftUI for everything iOS.** UI, permissions, sensors and background modes stay native: that is what gives an app that behaves as expected on iOS and the best control over power consumption.

**CSV schema in Kotlin, single source of truth.** The app calls `LocationSample(...).toCsvRow()` and similar for each row; headers also come from Kotlin. The cost of a Kotlin/Native call from Swift at 20 Hz is negligible (a few string allocations per row). If a real-world measurement shows otherwise, formatting will move back to Swift with a parity test.

**Number formatting.** `Fmt.num` reproduces the prototype's `String(format: "%.Nf")` (fixed number of decimals, decimal point, `nan`/`inf`). Rounding is to nearest on the shortest decimal representation of the `Double`; in rare cases of an exact tie on the last digit, it may differ from printf by one unit in the last decimal, which has no effect on sensor measurements.

**Static XCFramework.** The Kotlin framework is linked into the app binary (`isStatic = true`): nothing separate to embed or sign, faster startup, and no issue with an unsigned dynamic framework in a sideloaded IPA.

**CI is the only iOS compiler.** Development happens on Arch, without Xcode. Kotlin/Native does not compile iOS targets on Linux: `kotlin.native.ignoreDisabledTargets=true` lets `./gradlew :shared:jvmTest` pass locally, and the `ios` job (runner `macos-26`, Xcode 26.6 pinned) builds the XCFramework, generates the project with XcodeGen, compiles an unsigned IPA and checks it (arm64 binary, `UIBackgroundModes`, versions). The `.xcodeproj` is never committed.

**Swift 6.** The project compiles in Swift 6 language mode (strict concurrency). Key points: `Recorder` is `@MainActor`; Core Motion handlers are built in `nonisolated` functions because they run on a background `OperationQueue`; `RecordingSession` is `Sendable` (immutable properties) and `CSVWriter` is `@unchecked Sendable` (state touched only from its serial queue).

**Signing.** The IPA comes out unsigned; SideStore signs it on the iPhone with the free Apple account. The SideStore source is a JSON file published as an asset of each Release, at the stable address `releases/latest/download/sidestore-source.json`: no GitHub Pages to configure, SideStore follows redirects.

## Localization

- `i18n/<lang>/<namespace>.json` (namespaces `common`, `terminus`, `recorder`) is the source of truth for every UI string. English is the source language, French the first translation.
- `python3 scripts/i18n.py` validates keys and placeholders, then generates the committed native files: a String Catalog per iOS app (`Localizable.xcstrings`, `InfoPlist.xcstrings`) with typed accessors in `L10n.swift`, and `res/values[-fr]/strings.xml` plus `I18n.kt` on Android. CI runs it with `--check` to catch stale generated files.
- No text is hard-coded in Swift or Kotlin. Language selection is native and per app: iOS Settings, and the per-app language setting on Android 13+.
- Adding a language means adding `i18n/<lang>/*.json`.

## CI costs

Public repository: macOS minutes are free. The iOS job only runs if `shared/`, `apps/ios/`, Gradle or the scripts change (`dorny/paths-filter`), stale runs on the same branch are cancelled (`concurrency`), and `~/.konan` and the Gradle cache are kept between runs.

## Roadmap

1. **Phase 1 (current)**: Recorder, data schema, `inspect` tool, CI and installation through SideStore.
2. **GTFS pipeline**: download from transport.data.gouv.fr, conversion to a compact SQLite per network, hosting as static files. Then Mobility Database and Transitland for Europe and the world.
3. **Detection engine** (shared Kotlin): map matching on GTFS shapes, line and direction detection, counting stops underground using the accelerometer and timetables, alert at stop N-1. Tested by replaying Terminus Recorder recordings on the JVM.
4. **Terminus final app** (UI done, free with in-app donations: `docs/donations.md`): plug in the engine, `CLMonitor` monitoring (20 regions maximum), Time Sensitive notifications, Live Activity.
5. **Android**: new `androidTarget()` target in `shared` and a native `androidApp/` module (Jetpack Compose).
6. Free release on the App Store (Apple Developer account) and the Play Store, with donations as in-app purchases.

## Itineraries

`ItineraryPlanner` (shared Kotlin) searches itineraries without timetables, in successive rounds in the style of RAPTOR: round 0 = direct lines, round k = k transfers, with walking allowed between stations less than 250 m apart. It keeps the minimum number of transfers and, as variants, one more; itineraries without buses come first. A trip stores its variants (`Variant` = sequence of legs: line, boarding, alighting); detection will recognise the one taken that day.

## Android

Native apps in Kotlin and Jetpack Compose (Material 3, the phone's dynamic colors), which use the `shared` module directly (JVM target, bytecode 17): same models, same file format, same stop search as on iPhone.

- AGP 9.5 with its built-in Kotlin, `compileSdk` 37.1 (required by Compose 1.13), `minSdk` 26.
- The Android modules are only included in the build if an SDK is configured: `./gradlew :shared:jvmTest` stays usable without an SDK.
- Android Recorder: foreground service of type `location`, GPS at 1 Hz (`LocationManager`, without Google services), linear acceleration, gravity and magnetic field at 20 Hz, barometer, battery. Accelerations are converted to g and sensor timestamps to Unix seconds to stay comparable with the iPhone. Known differences: `activity.csv` stays empty (no equivalent of CMMotionActivity without Google services) and `stationary` is always 0.
- Test APKs are signed with the debug key so they install directly; publishing on the Play Store will require a dedicated release key.

## Trip in progress (background)

"Try the alert" runs the same path a detected trip will take, so it works with the app in the background and the screen off.

- **iOS**: `LiveTripController` (main actor) advances the trip. A `CLBackgroundActivitySession` plus a `CLLocationUpdate.liveUpdates` loop keeps the app alive while locked. Every alert (before the end of each leg and before the destination) is scheduled up front as a time-sensitive local notification, so it fires even if iOS suspends the app. The trip is mirrored in a Live Activity (`TripActivityAttributes` in `apps/ios/Common`, UI in the `TerminusWidgets` extension): lock screen banner, and a Dynamic Island showing the line and the number of stops left.
- **Android**: `LiveTrip` holds the state, `LiveTripService` (foreground service, `specialUse` type) advances it. The notification is a Live Update on Android 16+ (`setRequestPromotedOngoing`, `ProgressStyle` with one segment per leg in the line color, status bar chip with the stops left through `setShortCriticalText`); older versions show it as a plain ongoing notification.
