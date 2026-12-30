# Cleanup slice S2 — shared detection plumbing readable

Date 2026-12-30 · base `6ff00ba` (the docs tree, PR #7) · branch `claude/project-thread-k8j9m0`
· scope: roadmap slice S2 (`dsp/`, `tagging/`; `segment/` left for the new detector)

## What was done

- KDoc rewritten for every public type and member in `dsp/` (`GravityEstimator`,
  `Verticalizer`, `JerkFilter`, `RollingStats`) and filled in for `tagging/TagMatcher`: why each
  exists, units (m/s², m/s³, ns, ms), edge cases, which session column it fills, and which
  detector reads it.
- **`RollingStats` fixed** (test first): it now recomputes mean and deviation from its 20-sample
  window in two passes, in double precision, instead of keeping float32 running sums.

## How it was checked

- New test `a quiet road after an hour of riding still reads its true deviation`: one hour of
  simulated 100 Hz vertical near 9.81 m/s², alternating rough (0.3) and quiet (0.05) stretches.
  Red before the fix (read 0.0265 for a true 0.0465 m/s²), green after.
- Android: 131 JVM tests pass (130 before, plus the new one), debug APK builds.
  `DetectorParityTest` is unchanged and green: the v2 detector never reads `RollingStats`.
- Claims in the new KDoc checked against the code and data, not assumed:
  - `GravityEstimator.isWarmed` and `magnitude()` are read by nothing in the app (the pipeline
    waits a fixed `MIN_WARMUP_MS`). They are documented as such, not deleted, since tests use them.
  - Review's recomputed jerk divides by real timestamps, the phone's by a nominal 0.01 s. The
    fixture ride runs at 100.45 Hz (median interval 9.945 ms), so the nominal rate holds for the
    owner's phone.

## What was found

- **`roll_std_dev` read low on smooth roads.** `sumSq/n − mean²` in float32 cancels two numbers
  near 96 to find a variance near 0.0025, and an hour of add-and-subtract drifts the sums
  further. A Python float32 simulation of two hours read 0.012 for a true 0.048 m/s². Sessions
  recorded before this fix carry that error in their `roll_std_dev` column, on quiet stretches
  only; rough stretches were within a few per cent. Review's own recomputed series was always
  right (float64). Detection was never affected: v1 triggered on this std but read it from the
  same short window early in the ride, and v2 doesn't use it.
- `Tunables`' KDoc still says `SegmentDetector` triggers on a rolling std, which stopped being
  true in ticket 29. That file is in S3's scope and is fixed there.

## Not covered

- `segment/` (calibrator, segment detector, rough patches, odometer): deliberately skipped, as
  the owner's new detector replaces most of it. Its KDoc is written when that lands.
