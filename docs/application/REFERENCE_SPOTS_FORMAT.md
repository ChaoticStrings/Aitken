# Field folder formats: `reference_spots.csv` and `photos/`

The field folder is `Field/` inside the existing Syncthing share (send-and-receive both ends;
the PC path is in `CLAUDE.local.md`). On the phone the rider grants that `Field` subfolder in
the app (map screen: the round button at the lower right, then CHOOSE FIELD FOLDER). The PC writes the spot list into it; the phone
writes photos back. Read by `ReferenceSpotsCsv` and written by `SpotPhotoFolder`
(`app/src/main/java/com/aitken/field/`).

```
<field folder>/
├── reference_spots.csv      PC → phone   (written by Devdrop reference-spots/; the only PC write into the share)
└── photos/                  phone → PC
    ├── photos.csv           one row per photo, appended
    └── C015_18.565762_73.782565_20261231-142530_session_20261231_141002.jpg
```

Neither file is ride data in the repo's sense, but both hold exact positions on the owner's
routes. Like sessions, they never go into the repository.

## `reference_spots.csv` (schema 1)

UTF-8, comma-separated, header first, RFC 4180 quoting (pandas `to_csv(index=False)` is fine).
Columns are found by name, so their order doesn't matter. A BOM, CRLF line ends and blank lines
are accepted.

```
schema_version,spot_id,latitude,longitude,radius_m,heading_deg,current_guess,needs,passes_wanted,priority,note
1,C015,18.565762,73.782565,10,179,Speedbreaker,photo,0,1,tags split Speedbreaker/Pothole
1,C149,18.540187,73.831758,10,129,Speedbreaker,both,4,1,"model says Bump, tags Speedbreaker"
```

| Column | Required | Type | Meaning | If bad |
|---|---|---|---|---|
| `schema_version` | yes | int | `1` | row skipped |
| `spot_id` | yes | `[A-Za-z0-9_-]{1,16}` | Stable id. Goes into photo names, so keep it stable when the file is regenerated | row skipped; a repeated id keeps the first row |
| `latitude`, `longitude` | yes | WGS84 degrees, 6 decimals | Spot centre (the hit, not the tap) | row skipped if missing or out of range |
| `needs` | yes | `photo` / `passes` / `both` (any case) | What to collect | row skipped |
| `radius_m` | no | number > 0 | How far a pass may miss and still count | blank → 15; ≤ 0 → row skipped |
| `heading_deg` | no | 0–360 | Main travel direction of the passes that count, clockwise from north | blank → any direction; out of range → row skipped |
| `current_guess` | no | `Pothole` / `Bump` / `Speedbreaker` / `Unknown` | Best current type | blank → `Unknown`; other text shown as is |
| `passes_wanted` | no | int | More same-direction passes wanted | blank or negative → 0 |
| `priority` | no | 1 (most wanted) to 3 | Ring size on the map | blank → 2; clamped to 1–3 |
| `note` | no | text | Shown on the spot card and the ride warning | cut to 80 characters |

Each skipped row is reported on the map's top line with its line number and reason. A file
missing a required column is rejected whole. The rule behind this: be forgiving where a guess
is harmless, strict where a wrong value would put a spot in the wrong place on the road.

## `photos/` and `photos/photos.csv` (schema 1)

Photo name: `<spot_id>_<lat>_<lon>_<yyyyMMdd-HHmmss>_<session>.<ext>`

- **lat, lon**: the phone's GPS fix when the photo was taken with TAKE PHOTO during a recording
  and the fix is within 150 m of the spot; otherwise the spot's own centre. Android removes GPS
  from photos handed over by the gallery, so a picked photo always gets the spot's centre.
- **time**: local time on the phone. TAKE PHOTO uses the moment of the shot; ATTACH FILE uses
  the photo's EXIF capture time (with its offset when the camera wrote one), else the file's
  modified time, else the moment of attaching.
- **session**: the ride being recorded, or the ride the photo time falls in, or one that ended
  up to 30 minutes before it; else `nosession`. Rides are matched by their GPS file's time
  span, not by folder name. Characters outside `[A-Za-z0-9_-]` become `-`, cut to 40.
- A clash gets `_2`, `_3`… Nothing is overwritten.

`photos.csv` columns: `schema_version, file, spot_id, latitude, longitude, location_source
(fix|spot), taken_epoch_ms, time_source (camera|exif|file|attach), session, attached_epoch_ms,
needs, current_guess, note`. One row is appended per photo; the header is written once.
