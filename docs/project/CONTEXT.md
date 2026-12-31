# Aitken / Luna

Vocabulary for Aitken's recording pipeline and the Workbench. General programming
concepts don't belong here — only terms specific to this project.

## Language

**Session**:
One continuous recording run in Aitken, start to stop, possibly with pauses. Produces a
session bundle — sensor, GPS, segments, and labels files sharing a timestamp — in a folder
named `session_<yyyyMMdd_HHmmss>`, with `_<Start>-to-<Stop>` appended when the owner's
places file names both ends (see **Places file**).

**Pause**:
A deliberate break inside one session for a long stop (a petrol pump, meeting a friend):
nothing is recorded until the rider resumes, and each pause is a row of `pauses.csv`. Not
the calibrator's "paused" hint, which only means samples are being excluded while turning
or changing speed.

**Places file**:
`places.csv` in the root of the backup folder (`name,lat,lon[,radius_m]`), built by
`tools/places/build_places.py` from GeoNames plus the owner's own spots. The app names a
session folder by the nearest listed place to the ride's first and last good GPS fix,
offline. Private to the owner: never committed.

**Segment**:
A single, open-ended, hysteresis-detected disturbance interval in the vertical-
acceleration signal — the atomic unit Aitken measures and Colab calibrates against. No
fixed duration ceiling; can span tens of milliseconds or up to 20 minutes.
_Avoid_: Event, Candidate — Prototype 1's terms for its fixed-duration-window model,
retired along with that model.

**M (Magnitude)**:
The peak (and auxiliary RMS) vertical acceleration measured within a segment.

**D (Duration)**:
How long a segment lasts. Independent of M but physically coupled to it through
vehicle speed (see Aitken_Build_Guide.md §4).

**Tag**:
The rider's manual point or range annotation of a segment, applied retroactively via
backward lookback matching against an already-detected segment — never created at
tap-time.
_Avoid_: Label, as a distinct concept — same thing. `labels_*.csv` is the existing
filename; not a signal that "label" and "tag" mean different things here.

**Architecture invariant**:
A ratified, durable structural constraint every future design decision gets checked
against (see T2). Distinct from a `[CALIBRATE]` tunable constant — like an M/D scale
boundary — which is expected to move as real ride data accumulates. Always written in
full; never abbreviated to bare "invariant," which collides with this codebase's
existing DSP sense of the word (orientation invariance).

**SafStorageAdapter**:
The single adapter over a Storage Access Framework tree URI, granted once via a
folder picker and persisted. Both `BackupAgent` and `ClassifierConfigLoader` are
built on top of this one adapter rather than each independently wrapping SAF —
one seam for the whole "external synced folder" concern, not two.

**Reference spot**:
A place the PC-side analysis (Devdrop `fingerprint/`) wants the rider to photograph, ride over
again, or both, so the fingerprint can be scored against what the feature really is. Listed in
`reference_spots.csv` ([format](../application/REFERENCE_SPOTS_FORMAT.md)) and shown on the
field map as a ring. _Avoid_: marker, which is the map's drawing of a spot or a tagged place.

**Field folder**:
The second folder the rider grants in the app, synced both ways by Syncthing: the PC puts
`reference_spots.csv` in, the phone puts spot photos in `photos/`. Separate from the backup
folder, which carries sessions one way.

**Pass**:
One ride over a spot. Fingerprinting only learns from passes in the spot's main direction
(within ±60° of `heading_deg`).

## Detector v2 (added in tickets 28-29)

These supersede the "hysteresis-detected" wording of **Segment** above for sessions
whose `config.json` says `"detectorVersion": 2`. A segment is now opened by a plain
amplitude breach, not a rolling-std crossing. Sustained roughness is a separate,
parallel concept (below), no longer baked into segment detection.

**M threshold**:
Amplitude (m/s² of deviation from resting gravity, `abs(vertical - 9.81)`) at which a
segment opens — the instant a sample reaches it — and below which it must stay for
`endQuietMs` to close. Calibrated as (mean of the peaks of that deviation over the
clean calibration window) × Detection sensitivity (`stdFactor`).

**D (roughness)**:
In the live UI and detector v2: the sliding-window moving average of deviation from
resting gravity — the yellow line, the "hysteresis". **This overloads D (Duration)
above.** Duration is still D in the M/D/V model; the live readout is called D only
because that is what the rider's tuning vocabulary settled on. Treat "the D reading" /
"D threshold" as roughness, and "segment duration" as duration, wherever the two meet.

**D threshold**:
Roughness above which a rough patch can register. Calibrated as (highest sliding-window
mean seen over the clean calibration window) × Rough patch sensitivity
(`roughSensitivity`). Only valid for the window width it was measured with.

**Sliding window**:
Time-based (`rollingWindowMs`, 250 ms-5 s) moving average behind the D reading.

**Rough patch**:
A chain of roughness — segment breaches, or D at/above its threshold — whose internal
gaps are at most the patch distance (`roughPatchDistanceM`, logarithmic 1-100 m, default
2.5 m) of *travelled distance*, and which holds two or more segments or spans at least
the patch distance. Registered automatically; written to `patches.csv`, never to
`labels.csv`. Replaces tapping START/END on a "Rough stretch" button.
_Avoid_: Rough stretch for auto-registered patches — that is the manual tag label, kept
for old sessions.

**Dirty sample** (calibration):
A sample excluded from calibration because it falls within 500 ms of a turn or of a
GPS-speed change of ≥ 1 m/s². Clean time, not wall time, counts toward the calibration
duration.

**Calibration preset**:
A saved (M threshold, D threshold, sliding-window width) triple. Selecting one at start
skips calibration.

**Clipping**:
An accelerometer axis sitting at its saturation limit (`Sensor.getMaximumRange()`).
Anything above that on the graph is the *clipped spectrum* — real motion the sensor
could not report.

## Prototype Workbench

The vocabulary of the archived Workbench v2 (Journal, Edit, Review Item, Panel and so on) was
removed with it on 2026-12-30; it is in the `workbench-v2-final` tag. These two terms are live:

**Clean Bundle**:
What Review exports after a session has been checked: the raw files passed through, plus
Workbench-written `segments.csv` and `labels.csv`. Atlas prefers a clean bundle over the plain
recording of the same ride.

**Simulation**:
A non-destructive re-run of the detector over a session's vertical signal with user-chosen
Tunables (Review's "Simulate"), drawn as an overlay. It never changes the recorded segments.
Atlas suite 12 checks that it finds what the Kotlin detector finds.
