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

The detector copy inside this file (`DSP MIRROR`) is documented with the detector:
[`../detector/README.md`](../detector/README.md).

## Why one file

It is hand-edited, on purpose: it opens from any static server with nothing to install, which
is what a solo maintainer and a phone browser both need. There is no `atlas-src/` or build
script behind it. If the file is ever split into sources, `workbench.html` must stay a build
output that still works on its own.

## Finding your way around (6,500 lines)

Search for the banner text (`/* ===` followed by the name) rather than line numbers, which drift.

| Block | Lines (approx.) | What |
|---|---|---|
| Boot `<script>` | 8–40 | theme and mode before first paint |
| `<style>` | 48–997 | Review styles, then `ATLAS`, `MOBILE / TOUCH`, `MOBILE / TOUCH -- ATLAS` |
| Markup | 997–1329 | Review panes, Atlas sidebar and cards, mobile sheets |
| Review `<script>` | 1329–4212 | `CONSTANTS` · `UTIL` · `CSV PARSE` · **`DSP MIRROR`** · `STATE` · `LOADING` · `TREE PANEL` · `INSPECTOR` · `WAVEFORM CANVAS` · `DETECTION TUNABLES PANEL` (simulation) · `MAP (Leaflet)` · `EXPORT` · `PERSISTENCE (IndexedDB)` |
| Atlas `<script>` | 4213–6217 | lettered sections `A. UTILITIES` to `H. DETAIL CARDS`, then `IMPORT FLOWS`, `MODES, DROP, BOOT`; exposes `window.AitkenAtlas` for the tests |
| Mobile shell `<script>` | 6218–6545 | `MOBILE SHELL`, `SHEETS`, the Review dock and the Atlas bottom sheet |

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
