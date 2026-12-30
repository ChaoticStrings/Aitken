# Cleanup slice S4 — Prototype Review mode

Date 2026-12-30 · base `ee24ff0` (S3) · branch `claude/project-thread-k8j9m0`
· scope: roadmap slice S4 (the Review `<script>` block of `Prototype/workbench.html`)

## What was done

- **Moved, unchanged** (its own commit): the ride-comfort metric functions sat in the middle of
  `DSP MIRROR`, between the recompute functions and the detector simulation. They now follow
  it, under their own banner, so `DSP MIRROR` holds only detector code. They are all function
  declarations, so hoisting keeps every caller working.
- **Every Review banner says what its section is for**, in a sentence or two, and the banners
  now match where sections really start: two new ones, `WAVEFORM DRAWING` and
  `WAVEFORM INTERACTION`, cover 800 lines that sat under `RESIZABLE PANELS`;
  `STANDARDS & METRICS` replaces a sub-heading. References to the deleted Workbench plan's
  "Part D" and "Part E" are gone, and `DSP MIRROR` points to `docs/detector/`.
- **The section map in `docs/workbench/README.md` lists every banner** in the file, Review ones
  with a line each. Its line ranges were already off by 150 lines.
- **New Atlas suite 13** (no browser): fails if a banner in `workbench.html` is missing from the
  map. CI runs it when the map changes too.
- Small fixes: the review-state comment now lists EXPORTED; two banner claims were corrected
  after checking the code (CLEAR WORKBENCH offers three choices, the Simulate lane sits above
  the recorded segments).

## How it was checked

- All Atlas suites pass (01–10, 12, 13; 11 skips itself without `ATLAS_DB`), including the Review
  regressions in 06 and 10 and the detector parity in 12, after the move and after the edits.
- Suite 13 was seen to fail when one banner name was removed from the map.
- Every new banner sentence was checked against the code it describes; two were wrong on the
  first draft and were fixed (listed above).

## What was found

- **The M-scale's floor may predate the gravity-deviation fix.** `CONSTANTS` (and the app's
  `MScale.kt`) put M0 at a 10 m/s² peak, commented "near gravity/noise". That reads like a raw
  `abs(vertical)` floor; since peaks became deviations from gravity, 10 m/s² is a real jolt,
  not noise. Not changed: the M-scale is part of the open M/D/V question (ticket 26), for the
  owner to decide.
- The rolling std that Review recomputes uses float64 running sums, so it never had the float32
  problem S2 fixed in the app.

## Not covered

- Splitting the file: ruled out (`DECISIONS.md`). The Atlas and mobile blocks are S5.
