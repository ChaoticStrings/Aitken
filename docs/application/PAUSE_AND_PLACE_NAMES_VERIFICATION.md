# Pause/resume and place-named sessions: verification note (2026-12-31)

The owner asked for two things after a month of rides: session folders named by where a ride
started and stopped instead of a time serial, and a way to pause a ride during a long stop (a
petrol pump, meeting a friend) without ending it.

## What was built

### Pause and resume

- `RecordingPipeline.pause()` closes the open segment and rough patch (the rider has stopped,
  so whatever was open has ended) and then drops every sample and GPS fix until `resume()`.
  A late tap while paused still matches the segment just closed, stamped at the last sample:
  stopping is exactly when both hands are free.
- `resume()` resets the gravity estimate, the jerk and rolling filters and the D window,
  because the phone may have been taken off the mount and put back at another angle. Then a
  warm-up of `max(rollingWindowMs, 1 s)` (new phase RESUMING), then detection with the
  session's own calibrated thresholds. `config.json` is not rewritten: it describes the
  session, not a leg. A pause during calibration restarts calibration
  (`NoiseFloorCalibrator.reset()`), because the stop would otherwise count towards its 3×
  elapsed cap and the first post-pause sample would be judged next to a pre-pause one.
- `pauses.csv` (new, `schema_version,pause_ns,resume_ns,pause_epoch_ms,resume_epoch_ms`): one
  row per pause on both clocks, written when the first post-resume sample arrives, or at stop
  with blank resume cells. Flushed per row: a rider may kill the app during a long stop.
- The service switches sensors and GPS off while paused (a 20-minute chat would otherwise be
  ~120,000 rows of a parked scooter, and GPS is the main battery cost) and keeps the
  foreground notification ("Aitken is paused").
- Ride screen: the bottom row is now SETTINGS · PAUSE · STOP. PAUSE asks for confirmation,
  like STOP, because a handlebar knock that pauses unnoticed loses road; RESUME doesn't. While
  paused, a panel with a big RESUME replaces the graph, and the tag buttons stay live.
- `RecordingPipeline`'s entry points are `@Synchronized`. Samples arrive on the sensor thread,
  GPS fixes on the main looper and taps from the UI. Before this, a GPS fix could already race
  a sample inside the calibrator's interval list; pause and resume made it worse.

### Place-named session folders

- At stop, after every file is closed and before `BackupAgent` copies the folder, it is
  renamed `session_20261231_081500` → `session_20261231_081500_<Start>-to-<Stop>`. The backup
  folder (and so Syncthing) only ever sees the final name. A crash mid-ride leaves the
  timestamp name, which loads as before.
- Places come from the owner's `places.csv` in the root of the backup folder, copied to app
  storage at session start (`PlacesCache`, same pattern as `ClassifierConfigLoader`). The
  nearest place within its radius (default 3 km) to the first and last fix good to 50 m names
  each end (`PlaceIndex`, `RideEndpoints`, `SessionNamer`). One end unplaced gives
  `…_Kothrud-to-Unplaced`; both unplaced, or no file, keeps the plain timestamp name.
- `tools/places/build_places.py` builds `places.csv` from a GeoNames country dump (populated
  places within a radius, duplicates merged) plus the owner's own places, which win when
  nearer and can carry a small radius so "Home" doesn't swallow its neighbourhood.

## Why this shape (and what was rejected)

See `docs/development/DECISIONS.md`, D-2026-12-31. In short: no online geocoding (Android's
`Geocoder` sends coordinates to Google), no gazetteer in the public repo, the timestamp stays
first so Atlas keeps reading dates and short ids, and pauses get their own file so no
existing `schema_version` changes.

## How it was checked

- JVM tests first, red then green: 8 pipeline/recorder/calibrator tests for pause, 21 for
  places (parsing, lookup, radius, slugs, Atlas's own regexes on the new names, rename that
  never overwrites, the cache keeping its last good copy), 1 for endpoints ignoring paused
  fixes. 166 JVM tests pass in a standalone Kotlin 2.0.21 compile of the pure packages.
- `tools/places`: 8 unittest cases (GeoNames parsing, filtering, dedupe, the zip GeoNames
  publishes, own places, refusal to write inside a git checkout).
- Atlas suite 01: a new fixture `session_20261231_081500_Alphapur-to-Betaner.zip` (fictional
  places) with `pauses.csv` loads as v2, keeps its name, parses its date from the stamp and
  raises no warning about the extra file. 46/46 pass.
- On the owner's machine: `./gradlew testDebugUnitTest :app:assembleDebug`, and a dry run of
  the naming rule on recent real rides — results below.

## What was found

- **The Android build is clean.** On the owner's machine, `./gradlew testDebugUnitTest
  :app:assembleDebug` succeeded: 166 JVM tests in 27 suites, no failures, and the four
  Android files that the cloud compile could not reach (`PauseControls.kt`,
  `RecordingControls.kt`, `AitkenSessionScreen.kt`, `AitkenRecordingService.kt`) compile with
  no warnings. The APK keeps `applicationId` `com.chaotic.aitken`. Compiling is not running:
  the pause flow and the rename at stop have not been exercised on the phone yet.
- **The owner's rides sit in a small circle.** Over 74,423 fixes good to 50 m from 50 session
  folders, 95% lie within 7.8 km of their median point and the farthest is 35.9 km out, so a
  `places.csv` with a 40 km radius covers every ride recorded so far.
- **Syncthing will carry `places.csv` to the phone.** The synced folder is send-and-receive,
  so a file dropped in its root on the computer reaches the phone's backup folder root, which
  is where `PlacesCache` reads it from.
- **GeoNames alone names rides only roughly.** A dry run of the naming rule on the 15 newest
  real rides, with a `places.csv` built from the GeoNames country dump (86 places within 40 km):
  28 of 30 ends got a place, but typically 1.7–2.3 km from it, against the 3 km reach. In the
  owner's city GeoNames lists few neighbourhoods, misses several big ones (one exists only as a
  bus stop), and for one area holds an old, superseded name whose point lies nearer the rides
  than the modern one's, so almost every ride ended at the old name. One stop point recurs in
  9 of the 15 rides. Conclusion: GeoNames is a fallback; the owner's own places (small radius,
  `--own`) are what make names exact. Widening the 3 km reach would only remove the two
  Unplaced ends at the cost of vaguer names everywhere. (Place names are deliberately not
  quoted here: this repo is public.)
- **A pre-existing race, now closed.** GPS fixes (main looper) and sensor samples (sensor
  thread) could already interleave inside `NoiseFloorCalibrator.markMotion` and `push`, which
  share an `ArrayList`. Synchronizing the pipeline's entry points fixes it without a test,
  because a JVM test can't reproduce the timing reliably.
- **An odometer jump across a pause is harmless.** The odometer holds the last speed for up
  to 10 s, so the first sample after a pause can add up to ~100 m. Nothing sees it: the
  pause closes any rough patch and resume starts a fresh tracker, and patch lengths are
  differences inside one leg.

## Not done

- Not installed on the phone: that needs the owner's go-ahead and an `adb` backup first.
- Atlas still counts a pause inside a ride's duration; it could read `pauses.csv` later.
- Auto-pause (detect a long standstill) was not asked for; a manual pause is predictable.
