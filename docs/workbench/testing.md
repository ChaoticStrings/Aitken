# Atlas tests

Real-browser tests for **Atlas**, the multi-session map mode of `Prototype/workbench.html`.
They load the actual page in Chrome, drive it with real mouse/keyboard and CDP touch events, and check what is
drawn on the canvas, what is stored in SQLite, and what survives a close-and-reopen.

```
cd Prototype/atlas-tests
npm install
CHROME_PATH=/path/to/chrome npm test      # CHROME_PATH optional: defaults to system Chrome
npm test -- 04 05                         # only suites 04 and 05
npm run shots                             # screenshots into /tmp/atlas-shots (design review)
```

Needs Node 20+, Chrome/Chromium, and `python3` (stdlib `sqlite3` is used as an *independent*
reader to prove the exported file is a genuine SQLite database; suite 08 also runs `Datasets/tools/make_packs.py`).

| Suite | Covers |
|---|---|
| 01-formats | every recorder generation (V1.0 / V1.1 / V2 / clean bundle / future schema / BOM+CRLF / no GPS / multi-folder zip), the raw-signal peak-basis probe, dedupe + "clean replaces plain", cross-generation M equality |
| 02-interact | grouping by zoom, marked/unmarked, multi-select type filters (checked against what is *drawn*), min severity, theme + basemap, click-to-select opacity, region fly + tile warming |
| 03-paint-select | click-drag multi-select with edge auto-scroll (down, up, past the edge, paint-off), shift-click, keyboard |
| 04-persistence | refresh, full browser close/reopen, export/import fallback, independent `sqlite3` integrity check, erase |
| 05-sources | GeoJSON / WKT-CSV / pack / point imports through the mapping dialog, Overpass resolve (mocked), blue-vs-purple rules, ride evidence with direction, search, contractor focus, index |
| 06-file-db-and-review | database in a user-chosen file (real `FileSystemFileHandle` via OPFS), newer-file-wins, unlink; Review mode regression |
| 07-guards | second-tab warning, `javascript:` links and HTML in dataset fields are inert |
| 08-datasets | runs the real converter (`Datasets/tools/make_packs.py`) on its fictional fixtures and imports the packs: blue/purple split incl. `unlocated`, Index rows for every contractor on a multi-award road, award cards, focus, search, provenance (retrieved/notes), hostile and oversized awards, persistence across a reload |
| 09-mobile-atlas | 390×844 touch: sheet detents and scroll hand-off, flick-vs-tap and long-press paint selection, row action menu, card dismissal, uncovered-map fitting, real map pan/pinch, local search tap-vs-scroll; landscape and desktop restoration, A–Z navigation in both layouts, tablet portrait/light theme |
| 11-real-db-import | opt-in, skipped unless `ATLAS_DB=/path/to/aitken-atlas.sqlite`: imports a real Atlas database through the UI and reconciles it against an independent `sqlite3` read, a reload and an export round-trip. Never commit that file |
| 10-mobile-review | the real trimmed ride on touch: Items native scrolling on a short phone, sheet dragging and scroll hand-off, More/Signal scrims and Add popover, waveform pan/pinch without data edits, tap and long-press selection, phone rotation, tablet and desktop restoration |
| 12-detector-parity | Review's `DSP MIRROR` on the real trimmed ride against the Kotlin golden file `fixtures/session_trimmed_90s/expected/detector.json`: default tunables, recomputed vertical vs the on-device column, calibration, every segment (timings to the nanosecond, amplitudes to 1e-5), and the Simulate panel's summary |
| 13-section-map | no browser: every `/* ===` banner in `workbench.html` is named in the section map in `docs/workbench/README.md` |
| 14-import-preview | the import dialog's preview (counts, warnings, sample table, draft roads on the map, live re-mapping, Cancel), the owner's 2027-01-01 accident replayed with the fictional raw files (nested `awards` list → warning, nothing held leaks into a road record), the three drawing tiers and legend, overlap and replacement notices, editing a source after import (details, colour, hostile input), "Change mapping" from stored rows, persistence, `user_version` unchanged |

The mobile suites use Chromium's DevTools `Input.dispatchTouchEvent`, not synthetic DOM events.
They wait for compositor flings to settle before tapping, and only measure `content-visibility:auto`
row contents once visible. Search assertions use imported records; the external place-search option
is deliberately not treated as a local result. Console errors remain test failures.

Run just the mobile suites with `npm test -- 09 10`. Browser emulation does **not** validate iOS Safari,
real safe-area insets, an actual soft keyboard, high-refresh hardware, or native Android long-press
menus. Real-device checks and a large real-corpus performance benchmark are still necessary;
headless Chromium and generated rides cannot establish phone frame-rate or power improvements.

`PACKS=<folder> node check-packs.mjs` (not part of `npm test`) imports real packs made by `Datasets/tools/make_packs.py` and reconciles
what Atlas draws and stores with the converter's `MANIFEST.json`.

All "city" fixtures and contractor names are **fictional** and generated by `gen-fixtures.mjs`;
the only real data is the trimmed 90 s ride already committed under `fixtures/`.

Not testable here (needs the live internet or a native dialog): real OSM/CARTO tiles, a real
Overpass server, Nominatim, and the OS file picker UI itself.
