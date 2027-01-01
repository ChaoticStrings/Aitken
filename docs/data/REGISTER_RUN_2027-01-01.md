# Register run, 2027-01-01: fetch, verify, import NHAI and World Bank

Verification note for the first source-register session run from the owner's own network. It
covers what was fetched and how, the two new importers, what they produce, and what didn't work.
The register itself is [`SOURCE_REGISTER.md`](SOURCE_REGISTER.md). From this run on, that file
is the master copy and the Claude Doc is frozen at rev 6.

## What the owner chose (2027-01-01)

- Fetch and verify first, then build importers: NHAI's project-status PDFs and World Bank awards.
- Highways first, because they return the most links. Pune's city roads go through RTI in
  parallel; the owner files those requests, and the drafts are kept in the project files, not
  this repository.
- The .gov.in fetches ran on the owner's PC, over a home connection, through a Remote Control
  session. Sites outside India would have gone through the cloud workspace, but none was fetched
  there: the World Bank CSV sits on a host the workspace can't reach, and web.archive.org can't
  be allowed there at all. So everything went through the PC.
- The User-Agent carried a monitored contact (`DATASETS_CONTACT`), kept in a file outside the
  repository.
- Toll-plaza chainage placement (rank 21) was to be kept only if it placed more sections than
  today's place-name check (48 of 1,122). It didn't (see below).

## Fetching

Every request went out one at a time, at least 5 s apart per host and 20 s apart for Wayback
saves. The run was capped at 40 source requests and used 14, plus 10 Save Page Now calls. It
sent only GET requests: no logins, forms, CAPTCHAs, browser User-Agents or retries. Each file has
a receipt (URL, time, status, sha256) in the owner's data folder, not here.

| What | Result |
|---|---|
| Tailnet | No exit node in use; the default route goes over the home Wi-Fi. No outside IP-lookup service was called |
| robots.txt | nhai.gov.in and kppp.karnataka.gov.in return 404, so nothing is disallowed. www.nhidcl.com failed TLS certificate validation from the PC; the check was not bypassed. omms.nic.in does not resolve in public DNS |
| NHAI terms | The footer links terms, copyright, hyperlinking and disclaimer pages, but their text arrives only through an encrypted API. Decoding it would be working around the site, so it was not read. **NHAI's re-use terms are unconfirmed**; the owner is saving those pages from a browser |
| NHAI listing | No plain listing page exists (the encrypted API builds it). Two public JSON feeds the site loads, `get_ui_projects.json` (647 projects) and `get_om_projects.json` (422), have stages and UPC codes but **no contractor names**. The newest PDF, `Under_construction_oct2025.pdf` (status 01-Oct-2025), was found through the Wayback index. No separate "completed" or "awarded" PDF was found |
| World Bank | The CSV (35,604 rows, as of 2026-12-31) downloaded in one request from financesonefiles.worldbank.org |
| ADB | Its data site answered the cloud workspace with a Cloudflare challenge. Under the register's rules that is a block, so ADB was left alone |
| Wayback | 6 of 10 URLs were archived: the NHIDCL PDF, the Open Contracting page, the Pune Pulse article, NHAI's Oct-2025 PDF (an existing copy from 14 Oct 2026) and both NHAI JSON feeds. 4 failed: the World Bank page (saved as a 404), ADB (520), the Cambridge appendix, and NHAI's Jan-2025 PDF (archived as a 404 although it downloads). The owner's copy is the only record of the Jan-2025 PDF |

## The importers

Both write one intermediate format: a contracts JSON whose records have the fields that
`build_highways.py` already read from pothole-reporter's MoRTH snapshot. `build_highways.py`
now takes `--contracts FILE --tag NAME`, so each highway source goes through the same geometry
and place-name check. `make_packs.py` builds the new packs with the MoRTH builder
(`--only nh,nhai,wb`). `run_highway_packs.sh` runs the whole chain.

| Tool | Reads | Rules that came from the real files |
|---|---|---|
| `contracts.py` | (shared) | Chainage is km+metres (`865+350` = 865.35, `-0+342` = −0.342). Only numbers after `Km` or `Ch` count, so blackspot ids like `MH-04-27` aren't read as km. A point job (`SVUP at Ch. 863.200`) is a zero-length span. `length km 140.350` is a length, not a km. State names wrap inside a cell (`Himachal\nPradesh`); a name cut off mid-word (`Haryan\na`, `Maharashtr`) is not guessed |
| `nhai_pdf.py` | NHAI status PDF (pdfplumber) | Columns are found by header name, because the Jan-2025 and Oct-2025 editions differ. Each page has a banner row above its header. A project "in Myanmar" is left out, but a road to the Nepal border is kept. A row spanning two states becomes one record per state |
| `worldbank_awards.py` | DS01137 CSV (stdlib) | The sector never says "road" ("Transportation"), so filter on the description: road, highway, bridge or an NH number. JV partners come as separate rows under one contract number (525 rows merged). Equal amounts are shown once; different ones are shown as published, not summed |

The hold rule still applies: `make_packs.py` resolves each JV partner separately, so a joined
"FIRM + PERSON" string never shows the person.

## How it was checked

- **Tests first**: 60 stdlib tests (`python3 -m unittest discover -s Datasets/tests`) on
  fictional rows shaped like the real files. Every rule in the table above has one. Five of them
  started as crashes or misparses on the real files, found by running on the owner's PC: the
  banner rows, the wrapped state names, negative km in both notations, JV duplicate ids and
  lengths read as km. Each was fixed test-first on the branch.
- **MoRTH is unchanged**: the default `build_highways.py` run still gives 48 located sections
  and 403 highway-in-state groups, as the ledger records.
- **Counts reconcile**: the importer reads 1,003 numbered rows, the same as counted by eye in
  the PDF (numbered 1–1,003, with no gaps).
- **Spot check**: 10 random NHAI records (seed 1) were compared by eye with their titles. One
  misparse (a negative km) was fixed. Two records mislead without misparsing: one names km
  marks on old NH numbers, not on its own NH, and one project is in Myanmar (now left out).

## Results (final run, branch commit 0bde8b0)

`run_highway_packs.sh` on the owner's PC, exit 0. Upstream: pothole-reporter `36cfbf3`, india-states `7daa94f`.

| | NHAI (Oct-2025 PDF) | World Bank (as of 2026-12-31) | MoRTH (unchanged) |
|---|---|---|---|
| Source rows | 1,003 projects (1 dropped: a state name broken mid-word; 1 in Myanmar) | 35,604 rows; 525 JV partner rows merged; 1,248 road works records | 1,122 records |
| Records with a contractor | 1,024 (24 rows span two states) | 1,248, of which 33 name an NH | 1,122 |
| Located as their own section | 25 | 4 | 48 |
| Highway-in-state lines | 270 | 11 | 403 |
| Pack: roads, blue, awards, contractors | 295, 23, 811, 444 | 15, 4, 20, 14 | 451, 42, 917, 600 |
| Awards held (individuals) | 56 | 6 | 104 |

Why NHAI records were not located: places not in the gazetteer 382, no place names parsed 250,
places too far from the highway 127, NH not in the OSM tiles 114, chord inconsistent with
chainage 60, NH mapped only in another state 45, no NH number 21.

**Maharashtra:** 100 NHAI records, 74 with a chainage, 1 located: a 49.4 km package on NH-965
whose end places are 52.8 km apart in a straight line, about 60 km south of Pune.
**NH-48 in Maharashtra:** 14 contracts (13 shown, 1 held), among them the Pune–Satara jobs at
km 725–865: blackspots, FOBs, underpasses and service roads. None is located.

**What you will see in Atlas:** drop `datasource_nh_nhai.json` on the map and NH-48 across
Maharashtra turns purple. Tap it and 13 NHAI awards are listed, each with its km text in the
note ("km 842.68; section not located: places not in gazetteer"). No line marks which stretch is
whose. Elsewhere in India, 23 NHAI sections show as their own blue lines.

**Names are shared across the three packs.** `make_packs.py` picks one display spelling per
firm from every pack built in the same call. Building MoRTH together with NHAI and the World Bank
changed the MoRTH pack by 499 bytes (same counts) compared with building it alone. This is the
likely cause, not confirmed line by line; it is intended: one firm keeps one name in Atlas's Index.

Data, receipts and packs (with sha256) are in the owner's data folder, not in this repository.

## Toll-plaza chainage placement: tried, not kept

The idea was to use toll plazas (ForceGT/india-toll-plazas, 1,674 plazas, dated 7 Jul 2026) as
kilometre anchors on OSM NH geometry. Adjacent anchors were accepted only if the road distance
between them matched their km difference within 15%. A contract section was placed only if it
lay within an accepted run of anchors, with 2 km of slack.

- 286 of 1,674 plazas were usable anchors. 651 give no point km, only a section range; 465 are
  state plazas; 127 lie more than 500 m from their NH.
- Of 147 adjacent pairs, 53 passed. 49 failed the distance check and 42 had no connected path in
  the OSM ways. The failures are likely from renumbered highways (old-NH km on a new NH number)
  and design km vs existing km, but that wasn't confirmed.
- **3 of 1,122 MoRTH records were placed (0.3%), none in Maharashtra.** With the bounds
  loosened (distance within −25%/+30%, 15 km slack), 7 were placed. The place-name check places 48.

**Don't rebuild this expecting a different answer.** Placing the single-km NH-48 jobs near Pune
needs real kilometre markers on the geometry. The next thing to look at is OSM's kilometre-stone
points (register rank 22, never checked). The toll file also carries personal data (contractor
names, in-charge names and phone numbers), which any importer would have to drop.

## Known limits

- **NH-48 near Pune: 14 contracts, none placed.** Most are point jobs (FOB, underpass,
  blackspot), and the place-name check compares a straight line with a chainage length. A point
  has no length, so it can never pass. On the map they are listed on the whole of NH-48 in
  Maharashtra (purple), each award's note giving its km.
- The NHAI PDF gives only a start date, not the contract's end; the "completed" and "awarded"
  editions weren't found.
- `nhai:<edition>:<Sr>` ids change between editions, because Sr. numbers are re-assigned.
  Only 134 of the 647 JSON projects match an Oct-2025 row by exact name, so the UPC codes can't
  yet serve as a stable id.
- The World Bank yields little on the map: most road contracts are rural roads that name no NH,
  and none are in Maharashtra.
