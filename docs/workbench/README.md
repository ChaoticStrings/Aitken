# Prototype Workbench (`workbench.html`)

The tool that session review actually runs on today. One self-contained HTML file, no build
step, two modes behind the `REVIEW | ATLAS` switch in the toolbar:

- **Review**: open one recorded session (zip or folder), check and correct its segments and
  tags on the waveform, map and inspector, then export a clean bundle.
- **Atlas**: load many sessions (and contractor/road datasets from `Datasets/`) onto one map,
  stored in an in-browser SQLite database.

The code is [`Prototype/workbench.html`](../../Prototype/workbench.html). How to run it and what
each mode does is in the root [`README.md`](../../README.md#prototype-workbench).

## Documents here

| Document | What |
|---|---|
| this page | Why one file, the section map, pitfalls |
| [`testing.md`](testing.md) | The browser test suites (`Prototype/atlas-tests/`): what each covers, how to run them |
| [`PROTOTYPE_ATLAS_VERIFICATION.md`](PROTOTYPE_ATLAS_VERIFICATION.md) | Record: how Atlas was built and checked (2026-10) |
| [`PROTOTYPE_ATLAS_DATASETS_TRANSITION.md`](PROTOTYPE_ATLAS_DATASETS_TRANSITION.md) | Record: the standalone feasibility map folded into Atlas and `Datasets/` |
| [`ATLAS_IMPORT_PREVIEW_VERIFICATION.md`](ATLAS_IMPORT_PREVIEW_VERIFICATION.md) | Record: the import preview, editing sources after import, and faint roads for unknowns (2027-01-01) |

The detector copy inside this file (`DSP MIRROR`) is documented with the detector:
[`../detector/README.md`](../detector/README.md).

## Why one file

It is hand-edited, on purpose: it opens from any static server with nothing to install, which
is what a solo maintainer and a phone browser both need. There is no `atlas-src/` or build
script behind it. If the file is ever split into sources, `workbench.html` must stay a build
output that still works on its own.

## Finding your way around (6,600 lines)

Search for the banner text (`/* ===` followed by the name) rather than line numbers, which
drift. Every banner in the file is listed below; Atlas suite 13 fails if one is missing here.

| Block | Lines (approx.) | Banners |
|---|---|---|
| Boot `<script>` | 8–40 | (none) theme and mode before first paint |
| `<style>` | 48–997 | Review styles, then `ATLAS (multi-session map)`, `MOBILE / TOUCH`, `MOBILE / TOUCH -- ATLAS` |
| Markup | 997–1329 | Review panes, Atlas sidebar and cards, mobile sheets |
| Review `<script>` | 1329–4368 | see the next table |
| Atlas `<script>` | 4369–6376 | `ATLAS` (the block's own map of its sections), then `A. UTILITIES`, `B. RECORDER-FORMAT REGISTRY`, `C. TOLERANT PARSERS`, `D. SESSION BUILD / IMPORT`, `D2. SQLITE STORE`, `D3. SESSION / SOURCE DAO`, `E. CONTRACTOR SOURCES`, `F. MAP ENGINE`, `G. SIDEBAR UI`, `H. DETAIL CARDS`, `IMPORT FLOWS`, `MODES, DROP, BOOT`; exposes `window.AitkenAtlas` for the tests |
| Mobile shell `<script>` | 6377–6704 | `MOBILE SHELL`, `SHEETS`, `REVIEW` (dock, Add popover, sheets), `ATLAS` (bottom sheet) |

### Review `<script>`, in file order

Each banner opens with a sentence on what the section is for.

| Banner | What lives there |
|---|---|
| `CONSTANTS` | M-scale, severity and tag colours, fonts, touch/compact layout tests (the M-scale and colours are mirrored in the app's `MScale.kt` and `Severity.kt`) |
| `UTIL` | formatting, clamp, binary search on time arrays, ids, toast |
| `CSV PARSE / STRINGIFY` | session CSVs to typed arrays, edited segments and labels back to CSV |
| **`DSP MIRROR`** | the detector's JavaScript copy: recomputed vertical, jerk and rolling std, and `simulateDetector` for Simulate ([`../detector/`](../detector/README.md)) |
| `STANDARDS & METRICS` | the "Standards & metrics" channels: peak/RMS, VDV, crest factor, ISO 2631 running RMS, band-pass, hybrid. Display only |
| `STATE` | `S`, the one state object; undo/redo |
| `LOADING` | zip or folder into `S`; config.json; the tunables Simulate starts from |
| `REVIEW STATE` | the UNREVIEWED → IN REVIEW → REVIEWED → EXPORTED badge |
| `TREE PANEL` | the left-hand list of segments, tags and ranges |
| `SELECTION` | one selection kept in step across tree, inspector, waveform and map |
| `INSPECTOR` | the right-hand panel: session summary, item editor, bulk actions |
| `WAVEFORM CANVAS` | canvas sizing at the device pixel ratio |
| `RESIZABLE PANELS` | splitters between panes, persisted in `localStorage` |
| `WAVEFORM DRAWING` | channel series and `drawWave`; the min/max pyramid for long rides |
| `WAVEFORM INTERACTION` | hit testing, mouse and touch gestures, multi-select, hover tips |
| `DETECTION TUNABLES PANEL` | the Simulate panel |
| `METRIC TUNABLES PANEL` | settings for the selected metric channel |
| `MINIMAP` | the whole-ride envelope and the view window |
| `MAP (Leaflet)` | GPS track, markers, cursor |
| `ADD TAG MODAL` | choosing a hand-placed tag's label |
| `ADD-MODE TOOLBAR` | adding point tags, ranges and segments by hand |
| `EXPORT` | the clean bundle, verified by a read-back before EXPORTED is set |
| `FILE OPEN / DRAG-DROP` | open buttons and dropping a zip |
| `RENDER ALL` | redraw everything, then schedule the autosave |
| `PERSISTENCE (IndexedDB)` | autosave of the open session |
| `RECENT SESSIONS UI` | the Recent picker |
| `CLEAR WORKBENCH` | closing a session: export-then-clear, clear, or discard |

## Pitfalls

- **`DSP MIRROR` is one of three copies of the detector math** (Kotlin in `app/`, the reference;
  this file; `tools/replay/detector_v2_replay.py`). Review's "Simulate" overlay runs its
  `simulateDetector` (detector v2: motion-gated calibration, then amplitude segments; no rough
  patches). Suite 12 checks it against the golden file the Kotlin tests write, so a detection change
  in Kotlin turns that suite red until this copy follows.
- **External services**: Leaflet and JSZip load from cdnjs, sql.js from jsDelivr (unpkg as
  fallback), tiles from OpenStreetMap and optionally CARTO. The tests stub all of them.
- **CARTO dark needs the user's own key** (CARTO has refused keyless tiles since Sep 2026). It
  is pasted into Atlas → Data → Map and kept in this browser's `localStorage` only. Never
  hardcode a key here: the repository is public. Suite 02 fails if one appears.
- **OSM tile policy** forbids bulk prefetching; tile warming is deliberately limited to a ring
  around the viewport.
