# Application (Luna, the Android app)

How the code is laid out, and how a ride flows through it, is in [`app/CLAUDE.md`](../../app/CLAUDE.md),
next to the code. The detector inside the app is documented in [`../detector/`](../detector/README.md).

## Records

One verification note per finished ticket: what was built, how it was checked, what was found.

| Note | What it covers |
|---|---|
| [`TICKET_02_VERIFICATION.md`](TICKET_02_VERIFICATION.md) | `GpsProvider`, the location seam, and its fake |
| [`TICKET_03_VERIFICATION.md`](TICKET_03_VERIFICATION.md) | `SafStorageAdapter`, the storage seam over the folder the rider picks |
| [`TICKET_05_06_VERIFICATION.md`](TICKET_05_06_VERIFICATION.md) | `SessionRecorder` (the session files) and `TagMatcher` (late taps snap back to a segment) |
| [`TICKET_07_08_VERIFICATION.md`](TICKET_07_08_VERIFICATION.md) | `ClassifierConfigLoader` and `BackupAgent` |
| [`TICKET_10_VERIFICATION.md`](TICKET_10_VERIFICATION.md) | The continuous recording session and the foreground service |
| [`TICKET_20_VERIFICATION.md`](TICKET_20_VERIFICATION.md) | `MainActivity` and the first screens: the app became something you can open |
| [`FIELD_MAP_VERIFICATION.md`](FIELD_MAP_VERIFICATION.md) | The field map: reference spots, the ride warning ahead of a spot, spot photos |
| [`PAUSE_AND_PLACE_NAMES_VERIFICATION.md`](PAUSE_AND_PLACE_NAMES_VERIFICATION.md) | Pausing a ride during a long stop, and session folders named by start and stop place |

## Formats

| Doc | What |
|---|---|
| [`REFERENCE_SPOTS_FORMAT.md`](REFERENCE_SPOTS_FORMAT.md) | The field folder: `reference_spots.csv` (PC → phone) and `photos/` (phone → PC) |

The original tickets are in the `detector-v2-final` tag.
