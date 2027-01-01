# Atlas import: preview, editing after import, faint roads for unknowns — verification note

Date 2027-01-01 · branch `claude/project-thread-9v7vto` (base `192770c`) · scope: section E,
F (dataset roads), H (source card) and the import dialog of `Prototype/workbench.html`; new
suite 14 · record: true when written

## What prompted this

The owner imported the three files in the Crater feasibility folder's `public/data/`
(`blr.geojson`, `nh.geojson`, `pune.geojson`) rather than the packs. Atlas showed 3,976 dataset
roads, "0 named" on all three sources, and purple over every city and highway. The owner's
words: the import flow is "contextless", with no preview and no way to edit afterwards.

What actually happened, read from a copy of the owner's browser database (not the repo):

- The feasibility files keep contractors in a **nested list** on each road (`awards` in
  `blr.geojson`, 1,659 entries; `contracts` in `nh.geojson`, 1,027). The dialog maps flat
  columns only. It guessed `name` and found no contractor column, so every road was stored
  with `contractor = ''`.
- Every road without a confirmed contractor was drawn full-weight purple (opacity 0.52, same
  weight as blue), so 3,976 roads looked like one layer.
- `buildRoads` copied the nested list into each road's `props`, so the database held the
  award records, **including names of private individuals** (for example, a Bengaluru award
  to a person) that `make_packs.py` holds back by default. They stayed in the browser, but
  they were there.

## What was built

- **Preview before import** (`previewImport`, E). It does the import without saving: it
  returns the roads, counts by how they will be drawn (confirmed, unconfirmed, ambiguous,
  baseline, no geometry), the detected region, and warnings in plain words: nested list found
  (points to the pack), no contractor mapped or the column is empty, no geometry, skipped
  polygons, "replaces" an existing source, and overlap by road id with another source.
- **The dialog docks beside the map** and draws the would-be roads as a draft
  (`drawDraft`, F) in the same styles they will have. Changing a column re-runs the preview and
  redraws the draft. Cancel removes the draft and saves nothing. The map is fitted with room
  for the panel.
- **Editing after import** (source card → Edit details): name, licence, link, data date,
  notes and colour, cleaned the way import cleans them (text only, http(s) links only, a
  colour from a fixed list). The colour paints only that source's not-confirmed roads; blue
  keeps meaning "confirmed" in every source.
- **Change mapping** for GeoJSON and CSV sources: the rows as read are kept in a new
  `source_raw` table, and the card reopens the same dialog with the saved mapping. Import then
  replaces the source in place (same id, no duplicate). Packs have no columns, so no button.
- **Three drawing tiers** (`roadTier`, E; `TIER_DRAW`, F): confirmed roads bold blue; a real
  award whose stretch isn't located dashed and lighter; a road that names nobody thin and
  faint (opacity 0.22, 45% width, a thin casing). Confirmed roads are brought to the front
  across sources. The legend names all three.
- **Nested values never go into a road record**: they are kept as "N entries (a nested list;
  Atlas does not read it)".
- A source's id now comes from the file's own name plus the file name (`sourceIdFor`), so a
  regenerated pack still replaces its source after you rename it in Atlas.

Rejected: reading nested lists in JavaScript (a second copy of the individuals rule); editing
single roads (a typed contractor would need a new trust level); a schema version bump for
`source_raw` (see DECISIONS, "new tables are additive").

## How it was checked

- **Suite 14** (`Prototype/atlas-tests/14-import-preview.mjs`, 42 checks), written first and
  run red (`previewImport is not a function`), then green. It replays the accident with the
  *fictional* raw fixtures in `Datasets/tests/fixtures/`, then the packs `make_packs.py`
  builds from them, a flat GeoJSON, a geometry-less CSV, hostile input on the edit form, a
  reload, and removal.
- **Suites 04 and 08 updated**: 04 now checks that `user_version` stays 1 and `source_raw`
  exists; 08 expects whole-highway lines dashed (they were solid).
- **All 14 suites pass** (`npm test`, about 6 minutes). Suite 01 first failed on a missing
  fixture zip: the local `zips/` folder predated a fixture added on `main`; `node
  gen-fixtures.mjs` fixed it. Not caused by this change.
- **The owner's real database** (a read-only copy, kept outside the repo): the three raw
  sources removed and the five packs imported through the new dialog in headless Chrome. What
  each preview said, before Import:

| Pack | Roads | Name a contractor | Blue | Drawn dashed | Drawn faint | Notices |
|---|---|---|---|---|---|---|
| Bengaluru awards | 308 | 193 | 193 | 0 | 115 | none |
| Pune baseline | 3,217 | 0 | 0 | 0 | 3,217 | "a baseline, drawn faint" |
| MoRTH highways | 451 | 415 | 42 | 373 | 36 | none |
| NHAI highways | 295 | 281 | 23 | 258 | 14 | 87 roads also in MoRTH |
| World Bank highways | 15 | 11 | 4 | 7 | 4 | 8 in MoRTH, 2 in NHAI |

  The result has 48 sessions, 4,286 dataset roads and 262 blue, passes `integrity_check`, has
  `user_version` 1, and no road record holds a nested award list (it was 759 roads before).

## What you will see

- Pune: your rides and potholes sit on a faint grid of streets, with dashed highway lines
  through it. No blue yet: Pune has no contractor data.
- Bengaluru: 193 blue road pieces stand out; the outer highways are dashed purple. Where
  MoRTH and NHAI both have a line, the two dash patterns overlap and can read as solid.
- India: 69 blue located sections and about 640 dashed whole-highway lines.

## Follow-up the same day: "Import .sqlite" did nothing in Zen

The owner tried to load the merged database through Data → Import .sqlite, and nothing happened
after the file picker closed: no confirm prompt and no import. The bug was older than this
change. The click handler calls `$('#atDbFile').click()` and then `renderData()`, which rewrites
the Data box, and the file input lived inside that box. The input that opened the picker was
replaced, so its `change` event fired on a detached node and never reached the page's listener.
Suite 04 missed it because `setInputFiles('#atDbFile')` finds the new input. It now presses the
button and answers Playwright's `filechooser` with the Data tab re-rendered in between. That
test failed (sessions 0 instead of 6) and passed once the input moved to static markup, next to
`#atSrcInput`. Suites 04, 06, 07, 09 and 14 pass.

## Known limits

- The NHAI and World Bank packs come from PR 18's importers, not yet merged.
- The draft is fitted beside the panel on desktop only; on a phone the panel is a bottom sheet
  over the lower 62% and the fit does not allow for it.
- Overlap is found by road id only. Two packs that name the same highway with different ids
  are not reported.
