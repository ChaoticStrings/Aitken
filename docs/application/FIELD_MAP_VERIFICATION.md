# Field map: reference spots, ride warnings and spot photos — verification note

Date 2026-12-31 · branch `claude/project-thread-ghb2bx` · scope: new `field` and `map` packages,
the field map screen, the ride warning, photo attach · record: true when written

## What prompted this
The fingerprint v1 study (Devdrop `fingerprint/FINDINGS.md`) found that the next gain is clean
labels: 20 to 30 of the most-ridden spots where the owner records what each feature really is.
The owner asked for a map screen in the app that shows every tagged place, flags the spots to
capture early enough to slow down or stop, and lets them attach a photo by tapping the spot,
with photos coming back to the PC through Syncthing, named by place, time and session.

## What was built
- **`com.aitken.field`** (pure Kotlin, no Android): `ReferenceSpotsCsv` (the spot file,
  [format](REFERENCE_SPOTS_FORMAT.md)), `SessionFeatures` + `FeatureClusters` +
  `FieldCatalogue` (every POINT tag on the phone placed on the map), `SpotApproachTracker`
  (the ride warning), `SpotsToChase`, `SpotPhotoNaming`, `SpotPhotoLog`, `SpotPhotoFolder`.
- **`com.aitken.map`**: `SpotMapRenderer`, the map-rendering seam the architecture invariants
  allow, and `MapLibreSpotMapRenderer` (MapLibre Native OpenGL 13.9.0, OpenFreeMap dark style).
- **Screens**: `FieldMapScreen` (MAP on the idle screen, MAP in the header while recording),
  `SpotAlertBanner` (replaces the status line while a spot is ahead), `FieldPhotoIntake`
  (TAKE PHOTO through the camera app, ATTACH FILE through the picker).
- **Service**: reads the spot file on its own thread at session start, feeds each GPS fix to
  the tracker inside a `runCatching` after the pipeline has taken it, and beeps on the media
  stream (two short beeps ahead, one long tone on arrival).
- **Storage**: a second SAF grant (the field folder) under its own key, and
  `SafStorageAdapter.append`, which appends in place (`"wa"`) so the photo log is crash-safe.

## How the ride warning decides
Warning distance = max(50 m, speed × 8 s). At 40 km/h that is 89 m: 1.5 s to react (17 m),
25 m to stop at a gentle 2.5 m/s², and the rest to choose where. Direction of travel comes from
the fixes themselves, and only after 5 m of movement, so GPS wander at a signal can't aim the
45° "ahead" cone. A passes-only spot with a heading is silent when ridden the wrong way
(fingerprint v1 only learns from passes within ±60°). After a warning a spot stays quiet until
the rider is 50 m past the warning distance from it, so a U-turn for a second pass warns again.
A photo-only spot already photographed drops out; a "both" spot already photographed keeps
warning for passes.

## How it was checked
1. **Unit tests, written first** (`app/src/test/java/com/aitken/field/`, 53 tests): every bad
   row type in the spot file, BOM/CRLF/quoted commas, tag placement (matched, unmatched with the
   4 s look-back, GPS gaps), the greedy 20 m clustering, the warning geometry (hand-traced:
   10 m/s northbound, spot 111.2 m ahead, warns at 71.2 m and 7.12 s, arrives at 11.2 m, clears
   at 8.8 m past), wrong-way passes, U-turns, stop-light jitter, photo names with comma-decimal
   locales and place-name sessions, EXIF offsets, the 30-minute after-ride rule, the photo log.
   Run here with a standalone Kotlin/JUnit build over the same source files, because this
   container has no Android SDK; CI runs them inside `testDebugUnitTest`.
2. **Against real data, outside the repo** (the 50 synced rides' `labels`/`segments`/`gps`
   files and the 28-spot file, read in a scratch test that was not committed):
   - All 28 spots parse, none skipped (20 photo, 8 both; priorities 9/10/9).
   - 285 POINT tags from 50 rides land on 201 markers, none unlocated; 265 snap to a segment.
     Reading all 50 rides took 0.27 s on a desktop JVM (sensor files are never opened).
   - Against the PC catalogue (`road-profile/outputs/feature_catalog.csv`), the app puts each
     tag a median 1.5 m from where the PC puts it; 96 % within 10 m, the worst 1 % at 17 m.
     The PC uses the acceleration peak, the app the segment start, which comes first.
   - Each reference spot is a median 6 m from the nearest app marker; two are 23 m and 31 m
     away (their PC position comes from a different cluster centre).
   - **Replaying the warning over all 50 rides' GPS** with the 28 spots: 436 warnings and 331
     arrivals, about 9 warnings a ride. At the moment of warning the spot was 45 / 56 / 89 m
     away (10th / 50th / 90th percentile) and 6.6 / 7.5 / 11.8 s away.

## What this means on the road
- Expect a double beep and an amber banner about 7 to 8 s before a spot, and a long tone and
  a green banner when inside its 10 m radius. A photo-only spot stops warning once its photo
  is in the field folder.
- About 1 warning in 4 is not followed by an arrival: the spot was on a side road, the other
  carriageway, or the ride turned off first. That is the cost of warning early.
- 29 arrivals had no warning first: the ride turned onto the spot's road inside the warning
  distance. Only the arrival tone sounds then.
- The banner replaces the status line, not the tag buttons, and is hidden during the first
  seconds of calibration.

## First run on the phone (31 Dec 2026) and the redesign it led to
- Installed over the existing app (`adb install -r`, backup first). The map screen showed a
  beige box and nothing else. The data side was fine: the panel read 28 spots and "50 tags at
  45 places from 35 rides", and the field folder grant pointed at the synced `Field` folder.
- Cause: Android's per-app network policy had the app on `REJECT_ALL` (the phone's "network
  access" switch for the app was off, as it is for 56 other apps on that phone). The phone
  itself was online. MapLibre could not fetch the style, and because the marker layers were
  only added once the style loaded, the markers never drew either. The beige was MapLibre's
  default loading cover, which hides even its own logo.
- Fixes: if the style fails to load, the renderer switches to a built-in background-only style
  and draws the same markers (no roads, no spot labels, since labels need the glyph server),
  and the screen says "Map offline" and where to allow network. The loading cover is now the
  app's dark colour.
- Redesign asked for by the owner: the map fills the screen under the system bars; the top
  panel became a round bubble at the lower right (spots still wanted; orange "!" if the field
  folder is missing or the spot file is unreadable), which opens the summary, the legend and
  the folder choice; BACK is gone, Android's back closes the open card, then the bubble, then
  the map (before, back closed the whole app); MapLibre's attribution is lifted above the
  navigation bar; a GPS fix now re-sends only the rider dot instead of all ~200 markers.
- Checked in CI only (compile and unit tests); the layout itself is judged on the phone.

## Not checked yet
- The Compose screens, the camera hand-off and the SAF writes have no instrumented tests
  (they would install on the owner's daily phone); they are checked by using them.
- Whether OpenFreeMap's dark style ships the `Noto Sans Regular` glyphs the spot labels ask
  for. If not, the rings still draw, only their id labels are missing.
- Beep loudness through a helmet at speed.

## Pitfalls for whoever touches this next
- Session folders are found by their files, not their names: the session-naming change in
  progress elsewhere renames them at stop (`session_YYYYMMDD_HHMMSS_<Start>-to-<Stop>`). A
  photo taken mid-ride carries the name the folder had then, which is the stamp prefix of
  the final name, so join photos to rides by that prefix.
- PAUSE clears the banner and makes the tracker forget its direction (`restartCourse`), so the
  first fix after RESUME can't aim the warning cone from where the ride stopped (tested).
- The service reads the spot file once per session; a file synced mid-ride is used from the
  next START.
- A picked photo carries no GPS (Android strips it without `ACCESS_MEDIA_LOCATION`), which is
  why the spot centre is used.
- A phone can block one app's network while everything else works. A blank map with good
  signal means check the app's network permission in Android settings first; reinstalling or
  clearing data doesn't help and loses the folder grants and sessions.
- `INTERNET` is now in the manifest (MapLibre declared it anyway). Only the map screen fetches
  tiles; see `docs/development/DECISIONS.md`, "Field map".
