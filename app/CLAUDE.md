# app/ — Luna, the Android recording app

Kotlin + Jetpack Compose, minSdk 29, package `com.aitken.*`. `applicationId` and `namespace` stay
`com.chaotic.aitken`: never change them.

## How a ride flows through the code

```
sensor/ SensorStream ──► dsp/ GravityEstimator → Verticalizer → JerkFilter, RollingStats
                                   │
location/ GpsProvider ──┐          ▼
                        │   segment/ NoiseFloorCalibrator (session start) → SegmentDetector
                        │            (+ LongitudinalMotionWatcher, Odometer, RoughPatchTracker)
                        ▼          │
             recording/ RecordingPipeline ◄── tagging/ TagMatcher (late taps snap back)
                        │
             recording/ SessionRecorder ──► storage/ SafStorageAdapter ──► backup/ BackupAgent
                        ▲
             recording/ AitkenRecordingService (foreground service; owns the pipeline)
             places/ PlacesCache, PlaceIndex, RideEndpoints → SessionNamer (folder name at stop)
             app/ MainActivity, AitkenSessionScreen (+ IdleControls, MdGraph, RecordingControls,
                  PauseControls, SpotAlertBanner), FieldMapScreen (+ FieldPhotoIntake, map/ renderer),
                  SettingsScreen (+ SettingsDraft, BigSlider), Tunables (UI and settings)
```

| Package | Role | Android-coupled? |
|---|---|---|
| `dsp`, `segment`, `tagging` | Pure signal logic: the core of the project | no, fully unit-tested |
| `recording` | Pipeline wiring, session files, foreground service | `RecordingPipeline`/`SessionRecorder` no; service yes |
| `location`, `storage`, `sensor` | Seams over Android APIs, each with a fake under `src/test` | the `Android*` classes |
| `places` | Offline place lookup and session folder naming | no, fully unit-tested |
| `classifier`, `backup` | Classifier-config loading (loaded, not read yet: waits for auto-tagging) and backup | thin |
| `field` | Reference spots, tags placed on the map, the ride warning, photo names (`docs/application/FIELD_MAP_VERIFICATION.md`) | no, fully unit-tested |
| `map` | `SpotMapRenderer`, the map-rendering seam, and its MapLibre implementation | yes |
| `app` | Activity, Compose screens, scales, settings | yes |

## Session files (written by `SessionRecorder`)

`sensor.csv`, `gps.csv`, `segments.csv`, `labels.csv`, `patches.csv`, `pauses.csv`, plus
`config.json`. The folder is `session_<yyyyMMdd_HHmmss>`, renamed at stop to add
`_<Start>-to-<Stop>` when the owner's `places.csv` names the ends (`places/`). Every
CSV row starts with its own `schema_version`. **Bump that version whenever a file's columns
change**, and teach the Prototype's recorder-format registry (`B. RECORDER-FORMAT REGISTRY` in
`workbench.html`) to read the new version. Old sessions must keep loading.

## Rules for this folder

- Test first, with JVM tests in `src/test/java/com/aitken/<package>/`. Fake only `GpsProvider`
  and `SafStorageAdapter` (and `SafFolderGrant`); everything else is tested as pure logic.
- Units go in names or KDoc: m/s², nanoseconds (`…Ns`), metres, m/s.
- Changing detection maths? `DetectorParityTest` goes red. Regenerate its golden file
  (`-PupdateDetectorGolden=true`, see the test's KDoc), then the Prototype's `DSP MIRROR` and
  `tools/replay/` must change until their parity checks pass again (see the root `CLAUDE.md`).
- `Tunables` are rider-adjustable and recorded into `config.json`. A new tunable needs a
  default, a field in `SettingsDraft` (tested by `SettingsDraftTest`) and a slider, a key in
  `SettingsStore`, and a `config.json` field.

## Pitfalls

- Peaks are measured as **deviation from gravity**, not raw magnitude; this was a real bug in 25% of segments.
- Calibration runs during the first seconds of a session and is motion-gated (ticket 29). A
  window recorded while moving once swung segment counts from 12 to 132.
- `turning` stops a *new* segment from opening but never closes an open one.
- Keep each screen file to one job. `AitkenSessionScreen.kt` was split in S3 (screen, idle
  controls, graph, ride controls); add a new part as its own file rather than growing one.
- `RecordingPipeline` entry points are `@Synchronized`: samples, GPS fixes and taps arrive on
  three different threads. Keep any new entry point synchronized too.
- No instrumented tests exist. `connectedAndroidTest` would install on the real phone, so ask first.
