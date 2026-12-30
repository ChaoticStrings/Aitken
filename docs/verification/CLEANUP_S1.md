# Cleanup slice S1 — one detector, proven equal everywhere

Date 2026-12-30 · base `5bb14c6` (main after PR #4) · branch `claude/project-thread-k8j9m0`
· scope: roadmap slice S1 (`docs/CLEANUP_ROADMAP.md`)

## What was built

| Piece | Where |
|---|---|
| Golden file: what the Kotlin pipeline detects on the real fixture ride with default `Tunables` (calibration, 11 segments, 3 rough patches) | `fixtures/session_trimmed_90s/expected/detector.json` |
| Kotlin check that writes it (`-PupdateDetectorGolden=true`) and otherwise compares with it | `app/src/test/java/com/aitken/recording/DetectorParityTest.kt`, `app/build.gradle.kts` |
| Python check against it | `tools/replay/test_parity.py`; `detector_v2_replay.replay()` now returns full precision |
| Prototype check against it | `Prototype/atlas-tests/12-detector-parity.mjs` |
| Review's Simulate ported to detector v2 | `DSP MIRROR` → `simulateDetector` in `Prototype/workbench.html` |
| The four DSP unit tests ticket 01 claimed | `app/src/test/java/com/aitken/dsp/` (19 tests) |
| CI | Android CI now also runs on `fixtures/**`; Prototype CI runs on `tools/replay/**` and has a `replay` job |

How the recorded files are replayed is written once, in `DetectorParityTest`'s KDoc, and the
other two copies follow it: samples in file order; `turning` is `abs(gyro_z) >= 1.0 rad/s`; a
GPS fix is delivered before the first sample at or after its own timestamp and stamped with the
previous sample's time; the session is force-closed after the last sample.

## How it was checked

1. **All three copies agree on the fixture.** Kotlin wrote the file. Python reproduces every
   count and every timestamp to the nanosecond, and amplitudes to 2.2e-7 relative (float32 vs
   float64). The Prototype's 44 checks pass with the same margins.
2. **Changing one constant in Kotlin turns the checks red** (the roadmap's "done when"). The
   calibrator's internal `settleMs` was changed from 500 to 400 ms:
   - `DetectorParityTest` failed at once (M threshold 5.8277 became 5.8599, calibration ended
     796 ms earlier).
   - With the golden file regenerated from the changed Kotlin, `test_parity.py` failed
     (calibration `elapsedMs` 18278 vs 19074) and suite 12 failed (6 of 44 checks: every calibration amplitude, `elapsedMs`, and the panel's M).
   - The constant and the file were then restored, and all three passed again.
3. Full suites on this machine: Android 130 JVM tests and the debug APK (110 before, plus 20);
   Datasets 22; replay 4; Atlas all 12 suites green (376 checks; 11 skips itself without `ATLAS_DB`).

## What was found

- **The Prototype's simulation was a fourth, stale detector.** `DSP MIRROR` still ran the
  pre-ticket-28 trigger (20- and 3000-sample rolling std, a noise-mean baseline) and a 0.05
  floor, so Review's Simulate overlay disagreed with every V2 session. It now mirrors
  `NoiseFloorCalibrator` (turn and GPS-speed gating, commit lag, peak and roughness statistics)
  and `SegmentDetector`. Threshold lines moved with it: V2 sessions draw M at 9.81 ± M on the
  vertical view, V1.x sessions keep their recorded std lines on the rollStd view.
- **Two latent differences in the Python replay.** Kotlin compares whole milliseconds made by
  Long division in `LongitudinalMotionWatcher` (fix gap) and `RoughPatchTracker` (roughness
  memory); Python compared fractional milliseconds, which differs for gaps of 1000–1001 ms or
  1500–1501 ms. Neither occurs on the fixture, so no check could catch it; Python now truncates
  like Kotlin, and the JavaScript port does the same everywhere Kotlin does.
- **Recomputed vertical vs the phone's column:** 0.000585 m/s² at worst on this ride, because
  `sensor.csv` stores the accelerometer readings rounded to 3 decimals and the phone computed from
  unrounded ones. Ticket 28–29's note measured the same 0.0006. Suite 12 allows 0.0015.
- **DSP tests:** the code was already right; the tests were simply missing. They pin
  `GravityEstimator`'s default alpha 0.90, which the golden file and `LongitudinalMotionWatcher`'s
  reasoning both assume.
- The ride's own `segments.csv` (8 rows) came from the V1.1 detector; the current detector finds
  11 on the same data. That gap is expected and is why the golden file is separate.

## Not covered

- One ride. A logic difference that this ride never exercises (a turn during calibration, a GPS
  gap, a session shorter than calibration) can still hide. A second, synthetic fixture with those
  events would close it; it is not in this slice.
- Review does not simulate rough patches, so patches are checked in Kotlin and Python only.
- `recomputeJerk` in the Prototype uses measured dt on purpose and is not compared.
- Presets (calibration skipped) are not replayed.
