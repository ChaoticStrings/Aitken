# Detector

The detector turns the phone's accelerometer into **segments** (single disturbances) and
**rough patches** (stretches of rough road). Words used here are defined in
[`../project/CONTEXT.md`](../project/CONTEXT.md).

## Current version: v2 (tickets 28–29)

1. **DSP chain** (`app/…/dsp/`, unchanged since v1): `GravityEstimator` → `Verticalizer` gives
   vertical acceleration in m/s²; `JerkFilter` and `RollingStats` feed the live graph.
2. **Calibration** (`NoiseFloorCalibrator`): during the first seconds of the ride, only while
   moving in a straight line (GPS speed and gyro gated), it measures the road's noise and sets
   **M**, the segment threshold, and **D**, the roughness threshold, in m/s² of deviation from
   gravity.
3. **Segments** (`SegmentDetector`): open when `abs(vertical − 9.81) ≥ M`, close after 500 ms of
   quiet.
4. **Rough patches** (`RoughPatchTracker`): distance-based, from a sliding mean of the deviation
   against D.

`RecordingPipeline` (`app/…/recording/`) wires these together for the app.

## Three copies, one golden file

| Copy | Where | Used for |
|---|---|---|
| Kotlin, **the reference** | `app/src/main/java/com/aitken/{dsp,segment}/` | the app |
| JavaScript | `DSP MIRROR` in `Prototype/workbench.html` (`simulateDetector`) | Review's Simulate |
| Python | `tools/replay/detector_v2_replay.py` | forensic replay of real rides |

`DetectorParityTest` (JVM) runs the Kotlin pipeline over the real fixture ride and writes
`fixtures/session_trimmed_90s/expected/detector.json`. `tools/replay/test_parity.py` and Atlas
suite 12 check the other two copies against that file: timings to the nanosecond, amplitudes to
1e-5 relative. How the files are replayed, and why, is in
[`../development/CLEANUP_S1.md`](../development/CLEANUP_S1.md).

To change detection on purpose: change the Kotlin, regenerate the golden file with
`./gradlew testDebugUnitTest -PupdateDetectorGolden=true --tests '*DetectorParityTest*'`, then
change the other two copies until their checks pass. Never edit the file by hand.

## A new detector

The owner is designing a new road-surface detector to replace v2. It gets its own folder here
(after `v1/` and `v2/`) for its notes, and plugs into the same harness: it regenerates the
golden file from its Kotlin pipeline and brings its own JavaScript and Python copies, or drops
the copies it doesn't need along with their checks. Whether a segment carries a peak or an RMS,
and the M/D/V model, are still open ([ticket 26](../development/tickets/26-mdv-data-model-decision.md)).

**The way back to v2:** the `detector-v2-final` tag is main with all three v2 copies proven
equal. If the new detector doesn't work out, restore `app/src/main/java/com/aitken/{dsp,segment}`,
the `DSP MIRROR` section of `workbench.html` and `tools/replay/` from that tag.

## Records, by version

| Version | Note | What |
|---|---|---|
| v1 | [`v1/TICKET_01_VERIFICATION.md`](v1/TICKET_01_VERIFICATION.md) | The DSP chain, ported from the Crater repo (still live) |
| v1 | [`v1/TICKET_04_VERIFICATION.md`](v1/TICKET_04_VERIFICATION.md) | The first `SegmentDetector`: a rolling-std trigger |
| v1 | [`v1/TICKET_19_VERIFICATION.md`](v1/TICKET_19_VERIFICATION.md) | The first `NoiseFloorCalibrator` |
| v1 | [`v1/ride-data-analysis.md`](v1/ride-data-analysis.md) | Forensic replay of the first two real rides (Sep 2026), which led to v2 |
| v1 | *the 4 Sep 2026 ride analysis* (not in the repo) | The follow-up on sessions 124056 and 125553 (the 12-vs-132 segment swing, a 311 s stuck segment). Never committed; code comments cite it by section, and what it found is written next to each fix it led to: the `config.json` sidecar (§4), gravity-deviation severity (§5), the STOP confirmation (§3) and the long-segment warning (fix #5) |
| v2 | [`v2/TICKET_28_29_VERIFICATION.md`](v2/TICKET_28_29_VERIFICATION.md) | Gravity-deviation peaks, motion-gated calibration, amplitude segments, distance-based rough patches |
| v2 | [`v2/ROUGH_PATCH_NOTES.md`](v2/ROUGH_PATCH_NOTES.md) | How rough patches behave, known gaps, parked ideas |
