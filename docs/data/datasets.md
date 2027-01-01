# Datasets: road and contractor data for Atlas

## What this is, and why

Atlas (the map mode of `Prototype/workbench.html`) shows the potholes and rough patches your
rides found. This folder's tools let it also show **who built or maintains a road**: public
records of road-work contracts, joined to road geometry, so a bad stretch can be set beside
the award that covers it. That is the groundwork for Crater's community map and, much later,
for Artemis's reports to authorities. Nothing here is needed to record or review a ride.

The tools live in `Datasets/` (Python). They read public data that you download outside this
repository and write **packs**: JSON files in the `aitken-datasource` format that you drop
onto Atlas. Three exist today:

| Pack | What it shows | Roads | Blue (contractor named, road confirmed) | Awards listed | Contractors |
|---|---|---|---|---|---|
| `datasource_blr_awards.json` | Bengaluru road-work awards, matched to OSM roads by name | 308 | 193 | 569 | 247 |
| `datasource_nh_morth.json` | National highways with MoRTH contractor records | 451 (403 whole highways, 48 located sections) | 42 | 917 | 600 |
| `datasource_pune_osm_roads.json` | Pune's named roads, no contractor data: a baseline | 3,217 | 0 | 0 | 0 |
| `datasource_nh_nhai.json` | National highways with NHAI contractor records (status 01-Oct-2025) | 295 (270 whole highways, 25 located sections) | 23 | 811 | 444 |
| `datasource_nh_worldbank.json` | National highways with World Bank-funded works contracts | 15 (11 whole highways, 4 located sections) | 4 | 20 | 14 |

The first three are from a default run on the feasibility data, re-checked on 2026-12-30; the NHAI and World Bank
packs are from the register run of 2027-01-01 ([run note](REGISTER_RUN_2027-01-01.md)), built on the owner's PC; `MANIFEST.json`
next to the packs lists the same. Where the data comes from, and what else could be added, is
in [`SOURCE_REGISTER.md`](SOURCE_REGISTER.md). How the data was first found and checked, with
its funnel numbers, is in [`DATA_LEDGER.md`](DATA_LEDGER.md).

## Rules (read before running anything)

This repository is **public**, and contractor data names people.

- **Never commit downloads or packs.** `.gitignore` covers `Datasets/work/`, `Datasets/packs/`
  and `Datasets/raw/`; never `git add -f` past it. Only the tools, these docs and the
  *fictional* fixtures in `Datasets/tests/fixtures/` are committed.
- **Individuals are held by default.** Two thirds of the Bengaluru awards (1,090 of 1,659) go to
  names that don't look like firms. A name without a firm marker (constructions, infra,
  enterprises, Pvt, Ltd, JV, …) is left out of the pack and counted in the road's
  `awards held`; `Person ( FIRM )` is shown as the firm. It is a keyword test, so it wrongly
  holds some firms and never wrongly shows a person. `--keep-individuals` turns it off, for
  analysis on your own machine only. Whether showing such names is lawful (India's DPDP Act
  2023) is unanswered.
- **Name no company in public until a falsifiable, archived match exists** (an Artemis rule).
  Nothing is archived yet (register rank 26).
- **A match is a candidate, not a fact.** A Bengaluru match means "the OSM road name is unique
  in the extract and appears verbatim in the tender title". The award is real; the link to the
  road is not verified. The pack notes and the road card say so.
- **Licences travel with the pack** (`source.license`). Vonter's data and OpenStreetMap are
  ODbL: share-alike on derived databases, attribution required. The MoRTH terms have not been
  read.
- `overpass_pune.py` calls a public API and needs `DATASETS_CONTACT` set to an address you
  watch (it goes in the User-Agent, as the register requires). Set it yourself; never commit it.

## Getting the packs

### From the Crater Feasibility folder (a second, no downloads)

The owner has the feasibility project's output (`crater-feasibility.zip`). From the repo root:

```bash
python3 Datasets/tools/make_packs.py --feasibility ~/crater-feasibility --out ~/atlas-packs
```

Then open `Prototype/workbench.html`, switch to **Atlas**, and drop the three
`datasource_*.json` files on the map (or use **+ Add source**). Each opens the import dialog
beside the map: it draws the roads as a draft and says how many will name a contractor. Press
**Import**. Importing a regenerated pack replaces the old copy, and the dialog says so first (a
source is known by the pack's own name plus the file name, so renaming it in Atlas doesn't
break this).

Drop the **packs**, not the feasibility folder's `public/data/*.geojson`. Those raw files keep
their contractors in a nested list that Atlas does not read, so they import with "0 named"
(the dialog warns), and they don't hold back private individuals' names.

### Rebuilding from the upstream repositories

What the feasibility project did; needs `pip install pandas pyarrow numpy shapely`. The ported
scripts reproduced all eight feasibility outputs byte-for-byte when re-run on 2026-10-20.

```bash
git clone --depth 1 https://github.com/coding-parrot/pothole-reporter  ~/up/pothole-reporter
git clone --depth 1 https://github.com/Vonter/blr-tenders-bids          ~/up/blr-tenders-bids
git clone --depth 1 https://github.com/mraxays/india-states.geojson    ~/up/india-states
cd Datasets/tools
python3 build_data.py ~/up/pothole-reporter
python3 compile_contracts.py ~/up/pothole-reporter ~/up/blr-tenders-bids
python3 match_blr.py
python3 build_highways.py ~/up/pothole-reporter ~/up/india-states/states_india.geojson
python3 make_packs.py                      # reads Datasets/work/data, writes Datasets/packs
```

`DATASETS_WORK=/some/dir` moves `work/` elsewhere.

### The highway packs from the owner's data folder (MoRTH, NHAI, World Bank)

The register run of 2027-01-01 keeps everything in a data folder outside the repository (on the
owner's PC, `~/Documents/Aitken-data`): `raw/` for downloads, with the upstream clones in
`raw/upstream/`, `work/` for intermediates, `packs/` for output, and `receipts/` for what was
fetched, when, and its sha256. Needs `pip install -r Datasets/requirements.txt`.

```bash
Datasets/tools/run_highway_packs.sh ~/Documents/Aitken-data     # PY=/path/to/venv/python to pick the interpreter
```

It clears the old intermediates, stops at the first error (a crashed importer once left a stale
contracts file that later steps quietly used), refuses a work folder inside the repository, and
calls `make_packs.py` once, so `MANIFEST.json` lists all three packs. A newer NHAI edition: set
`NHAI_PDF`, `NHAI_EDITION` and `NHAI_STATUS`, and update the `nhai` entry in `make_packs.py`'s
`SOURCES`.

## How the pipeline fits together

```
upstream repos (outside this repo) ──► tools/*.py ──► work/ (ignored) ──► tools/make_packs.py ──► packs/ (ignored) ──► Atlas
 pothole-reporter, Vonter/blr-…,         build_data, compile_contracts,     compiled/ + data/                        datasource_*.json     drop on the map
 india-states.geojson                    match_blr, build_highways
```

| Tool (`Datasets/tools/`) | Does |
|---|---|
| `build_data.py` | Decodes pothole-reporter's OSM street tiles: Pune's named roads (`pune.geojson`) and every Bengaluru road (`blr_roads_all.geojson`) for matching |
| `compile_contracts.py` | Bengaluru awards (Vonter) and MoRTH records into one contracts file |
| `match_blr.py` | Bengaluru awards to OSM roads: the road's name must be unique in the area and appear in the tender title (`blr.geojson`) |
| `build_highways.py` | National-highway lines per state, and the 48 sections located by a falsifiable check: both end places within 3 km of the highway and as far apart as the chainage allows. `--contracts FILE --tag NAME` runs it on another source's records |
| `contracts.py` | Shared parsing for importers: chainage (km+metres, points, negative km, lengths left out), NH refs, state cells, dates. Stdlib |
| `nhai_pdf.py` | NHAI project-status PDF to contract records (pdfplumber; the parsing itself is stdlib) |
| `worldbank_awards.py` | World Bank DS01137 CSV to contract records: road works only, JV partners merged. Stdlib |
| `run_highway_packs.sh` | The whole highway chain, from the data folder, in one go |
| `overpass_pune.py` | Real OSM way ids for Pune (optional; calls the Overpass API) |
| `make_packs.py` | Everything above into Atlas packs and `MANIFEST.json`. Standard library only: keep it that way |

### What `make_packs.py` decides

- **One road, many awards.** A Bengaluru road has up to 112 awards and a highway-in-state line
  up to 23; one row per award would copy the 117,000 highway points 2.4 times over.
- **Names are normalised here, not in Atlas**: case, `M/s`, punctuation, `&` and `and`,
  `Pvt`/`Private`, `Ltd`/`Limited`. The most common published spelling becomes the display
  name, and each award keeps `as_published` when it differs. Joint ventures stay distinct. On
  the real data, 54 firms appear under more than one spelling (111 in all) and become one
  Index row each.
- **Blue is earned** only by geometry that came with the data (`supplied`) or one unambiguous
  OSM match (`unique`), the rule Atlas was built on
  ([Atlas verification, section 2](../workbench/PROTOTYPE_ATLAS_VERIFICATION.md)). Bengaluru is
  `unique`; located highway sections are `supplied`; the other 403 highway lines are
  `unlocated`, drawn dashed purple.
- **Region** (Pune, Bengaluru) is detected by Atlas from the geometry; the highways have none.

## Pack format (`aitken-datasource`, version 1)

Version 1 as Atlas has always read it, plus optional fields that older builds ignore (marked
*new*, added 2026-10-20).

| Where | Field | Meaning |
|---|---|---|
| `source` | `name`, `license`, `url`, `sample` | `url` must be http(s) or no link is shown |
| `source` | `retrieved` *(new)* | Date of the data, as given (≤ 40 chars). Without it Atlas shows the import date |
| `source` | `notes` *(new)* | Caveats, shown on the source card and under the road's Source (≤ 600 chars) |
| road | `id`, `name`, `ref`, `geometry` (Line/MultiLineString), `props` | `props` values should be strings; keys starting `__` are dropped |
| road | `contractor` | The primary contractor: drives colour, Index and focus. Defaults to the first award's |
| road | `match` | `supplied` or `unique`: blue when a contractor is named. `unlocated` *(new)*: the award is real but its stretch isn't located, so the whole road is drawn dashed purple and the contractor shown as unconfirmed |
| road | `match_note` | Shown on the card under the contractor |
| road | `awards` *(new)* | Up to 200 `{contractor, ref, work, year, cost, status, office, note, as_published}`, all text. Every contractor listed is indexed, searchable and focusable; the card lists up to 30. Stored in `props_json.__awards`, so no schema migration |

## Adding a source

1. Find it in [`SOURCE_REGISTER.md`](SOURCE_REGISTER.md) and follow its handling rules:
   robots.txt, terms, rate limit, a real User-Agent contact, no CAPTCHA, no login.
2. Write a tool in `Datasets/tools/` that reads the raw file from outside the repo, drops
   contact fields, and writes `work/data/<name>.geojson` in the shape `make_packs.py` reads, or
   emits a pack directly. Keep geometry honest: if it didn't come with the data, the match is
   `unique` or `unlocated`, never `supplied`.
3. Add a builder and a `SOURCES` entry (licence, retrieval date, notes) to `make_packs.py`, a
   fictional fixture and a test.
4. Update the "Atlas status" table at the top of `SOURCE_REGISTER.md`, and the Doc it was
   copied from.

## Tests

```bash
cd Datasets && python3 -m unittest discover -s tests -v   # converter and importers: names, hold policy, match values, chainage, states (60 tests)
cd Prototype/atlas-tests && npm test -- 08                # Atlas: runs the converter on the fixtures and imports the packs
```

A change to the pack format needs both.

## Known limits

- The sidebar's "N named" counts records that name a contractor; the header chip and line
  colour count confirmed ones. For the highways that reads "415 named" beside "42" blue.
- Some Bengaluru "road works" aren't (water-line contracts name a road in their title). The
  work text is on the card, so it shows.
- The Pune baseline adds 3,217 roads. They are drawn as faint lines under everything else; untick
  the source when even that is in the way.
- The three highway packs (MoRTH, NHAI, World Bank) share 97 highway lines by id (MoRTH and NHAI
  share 87), so those lines are drawn once per pack. The import dialog names the overlap.
- 403 highway lines show a whole highway for a contract covering tens of kilometres. That is
  the honest reading of the data; locating them needs kilometre markers. Toll plazas (rank 21)
  were tried on 2027-01-01 and placed 3 of 1,122; OSM kilometre stones (rank 22) are unchecked.
- Point jobs (an underpass at one km) can never pass the place-name check, which compares a
  straight line with a chainage length. That is why none of NHAI's 14 NH-48 jobs near Pune is
  placed.
- `FIRM_WORDS` misses firms with unusual wording and holds them; extend it when you see one.

## History: where the retired feasibility map's features went

Atlas replaced the standalone Crater Feasibility test page on 2026-10-20
([transition record](../workbench/PROTOTYPE_ATLAS_DATASETS_TRANSITION.md)).

| Feasibility page | Atlas |
|---|---|
| Pune / Bengaluru / Highways tabs | Three sources in the sidebar, each toggled; region chips (Pune, Bengaluru, India) |
| Tap a road → contractor card | The road card: contractor, awards with tender ref, date, amount, office, work text, match basis |
| "CANDIDATE – not verified" tag | `match_note` on the card, source `notes` under Source |
| "section located" tag with end places and km check | The located-section card (`supplied`, blue) lists end places and straight-line vs chainage |
| Highway line "unverified segment" | `unlocated`: purple, "Unconfirmed" |
| Contractor profile by name | Index → Contractors, search, and the focus button on every award row |
| "No public award record" (Pune) | The Pune baseline: "This road is in the dataset, but the record names nobody" |
| "Feasibility evidence" counts (GePNIC notices, PMGSY agreements) | Not carried: findings, kept in the ledger and the register (rank 23) |
| `npx serve public` and vendored Leaflet | Not needed: Atlas is one HTML file |
