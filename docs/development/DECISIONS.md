# Decisions log

Repo-wide decisions: what was decided, why, and what was rejected. Design decisions about the
product itself live in `docs/project/decisions/T1`…`T7` and the verification notes; this file covers
how the repository and its work are run.

Each entry is **confirmed** (the owner said so) or **default** (proposed by an agent and in
force until the owner says otherwise). Newest first. Add an entry whenever a choice would
otherwise be re-asked in a later session.

---

## D-2027-01-01 · Source register run

### The repo's `SOURCE_REGISTER.md` is the master; the Claude Doc is frozen at rev 6 · confirmed
Every thread reads the repo, and the repo keeps history. The Doc had not changed since October
while the repo's Atlas table had. **Rejected:** keeping both live (that is how they drifted)
and making the Doc the master (threads working in the repo can't see its edits). Because the
repo is public, the register must never hold personal data; it holds sources, not records.
This is likely what the lost handoff decision D15 asked; its text didn't survive.

### Fetching runs on the owner's PC, not in the cloud · confirmed
The .gov.in sites are reached from an Indian home connection, through a Remote Control session,
with a monitored contact in the User-Agent (`DATASETS_CONTACT`, kept outside the repo). All
downloads stay in the owner's data folder, outside the repository. **Rejected:** the cloud
workspace for Indian government sites (some may refuse foreign cloud addresses, untested), and
for Wayback (web.archive.org can't be allowed there).

### One contract-record format for every highway source · default
Importers write the fields `build_highways.py` already read from MoRTH, so one geometry and
place-name check serves MoRTH, NHAI and the World Bank. **Rejected:** a geometry step per
source (three copies of the falsifiable check, which would drift).

### Toll plazas are not used as kilometre anchors · default
The bar set with the owner: keep it only if it placed more than the 48 that the place-name
check places. It placed 3 of 1,122 ([run note](../data/REGISTER_RUN_2027-01-01.md)).

### World Bank joint-venture partners are one record · default
The Bank lists each partner as a row under one contract number. Merged, the partners show as
"A + B (JV)" with the amount once, or each amount as published when they differ. Individuals
are held per partner. **Rejected:** one record per partner (one contract drawn twice, the amount
counted twice).

### A challenge page is a block · default
ADB's data site answered with a Cloudflare challenge; it was left alone, as the register's
no-CAPTCHA rule says. The same goes for certificate errors: NHIDCL's TLS failure was not
bypassed, because turning off certificate checks lets any server pass as the site.

## D-2026-12-31 · Session names and pauses

### Session folders are named by place from a places file the owner syncs · confirmed (decision card)
`session_<stamp>_<Start>-to-<Stop>`, looked up offline in `places.csv`, which the owner builds
with `tools/places/build_places.py` and drops in the backup folder. **Rejected:** Android's
`Geocoder` (it sends every ride's start and end to Google: breaks the no-egress architecture
invariant); a gazetteer bundled in the APK (the public repo would show which region the owner
rides in, and it adds 1–2 MB); grid codes such as geohashes (no data needed, but unreadable).

### The timestamp stays first in the name · default
Atlas reads the ride's date and short id from `session_yyyyMMdd_HHmmss`, folders sort by time,
and names can't collide; the places are a suffix, so every existing reader keeps working.
**Rejected:** place-only names (collide on repeat rides, break Atlas's date) and putting the
places in `config.json` only (the folder list is what the owner reads).

### Committed text names sessions by timestamp only · default
A place name next to a time reveals a routine. In docs, tests and notes, write
`session_20261231_081500`, never the place suffix. Test fixtures use fictional places.

### Pauses are a file of their own · default
`pauses.csv`, not rows in `labels.csv` (that is the human tag corpus the classifier will learn
from) and not new columns (which would bump every file's `schema_version`). Loaders ignore
files they don't know, so paused sessions load everywhere unchanged.

## D-2026-12-30 · One docs tree, by topic

### Every document lives under `docs/`, in one topic folder · confirmed (the owner asked for it)
Folders: `project/` (glossary, spec, planning decisions), `detector/` (one subfolder per detector
version), `application/`, `workbench/`, `data/`, `development/` (decisions, roadmap, tickets,
cleanup notes). Each has a README that lists what is in it. Code folders keep only a short
README or `CLAUDE.md` pointing back. A verification note goes in the folder of what it verifies.
**Why:** the owner wants to know where to read about something without guessing between
files and folders, and a new detector needs a place for its notes next to the old one's.
**Rejected:** keeping one `verification/` folder for every note (by kind, not topic, so a
detector question meant reading ticket numbers); keeping READMEs next to the code as the full
docs (two places to look, and the Datasets one was the hardest to read); renumbering or renaming
files on the way (names people remember keep working with `find`, and the move stays a pure
rename in git).

## D-2026-12-30 · Pruning for a new detector

### The current detector is tagged `detector-v2-final` · default (the owner asked for a way back)
The owner is designing a new road-surface detector and wants a way back to today's if it
fails. The annotated tag `detector-v2-final` marks `main` right after S1 (commit `03d95c0`), with
all three detector copies proven equal. The current detector stays on `main` until a
replacement lands. **Rejected:** a long-lived branch (it drifts and needs merging; a tag is
fixed and free); deleting the current detector now (the app would stop working before its
replacement exists).

### Only open and future work stays in the tickets folder · default (the owner asked for the pruning)
The owner asked to discard anything not immediately useful or outdated, keeping broad future
scopes. Deleted: finished and superseded tickets (verification notes are the record), the
Workbench v2 plan, tickets and notes, the applied patch in `docs/archive/`, and tickets 25 and 27,
which served the current detector's tuning. Kept: 26 (the M/D/V data model, which any new
detector needs) and the T1–T7 decision records,
`SPEC.md`, `map.md` and the ride analysis, which still explain why the live code is the way it
is. **Rejected:** moving deleted files into an archive folder in the tree (the tag already keeps
them, and an archive folder is exactly the clutter being removed).

### Auto-tagging stays a scope, not tickets · confirmed
The owner: auto-tagging is still the next natural step, but only once a detector separates road
features to their satisfaction, and not in the shape tickets 09 (`ClassifierRunner`) and 13
described. Both were deleted; the tickets README keeps auto-tagging as a future scope.
`ClassifierConfigLoader` stays: it is a T2 seam and costs nothing while unread.

### The owner's open questions from S1 are on hold · confirmed
Keeping V1.x simulation in Review, and a synthetic second parity fixture: both wait for the
new detector. Building either for the current one would be wasted.

## D-2026-12-30 · Slice S1: one detector, proven equal everywhere

### Detector parity runs through one golden file that Kotlin writes · default
`DetectorParityTest` replays `fixtures/session_trimmed_90s` through the real `RecordingPipeline`
and compares with the committed `expected/detector.json`; the Python replay and Atlas suite 12
compare themselves with the same file. **Why:** Kotlin is the reference, so the expected values
must come from it, and a committed file makes a Kotlin change fail in Kotlin first (the file is
only rewritten on purpose, with `-PupdateDetectorGolden=true`). **Rejected:** regenerating the file
in every test run (the Kotlin check could then never fail, and with CI path filters a Kotlin-only PR
would not run the other two); comparing Python and JavaScript with each other (two wrong copies can
agree); compiling the Kotlin to JavaScript for the Prototype (a build step, against the single-file
decision); merging the Python replay into shared code (it is independent on purpose, a second opinion).

### Each copy runs on its own defaults and checks them against the file · default
The golden file lists its parameters, but Python and the Prototype do not read them: they assert
their own defaults are equal. **Why:** otherwise a default changed only in Kotlin would be copied
silently and the checks would stay green.

### What "equal" means · default
Counts, calibration time, and every segment and patch timestamp must match to the nanosecond: a
sample either breaches a threshold or not, so any timing gap is a logic difference. Amplitudes may
differ by 1e-5 relative, because Kotlin computes in 32-bit floats and the other copies in doubles
(measured gap on the fixture: 2.2e-7). **Rejected:** emulating 32-bit floats in Python and
JavaScript, which would make both copies harder to read for no visible gain.

### Review's Simulate runs detector v2 · default
`DSP MIRROR` simulated the pre-ticket-28 detector (two rolling-std windows), so S1 ported the v2
calibrator and segment detector into it. Old V1.x sessions now simulate with v2 too, which is the
point of the tool (tuning today's detector), and their recorded std thresholds are still drawn.
Rough patches are not simulated in Review (it never drew them); Kotlin and Python cover them.
**Rejected:** keeping the old simulation beside the new one, which would leave a fourth detector
copy that nothing checks.

## D-2026-12-30 · Cleanup session (first Claude Code session on this machine)

Built on the 2026-12-29 cleanup plan, whose detailed handoff files were lost; only its summary
survived.

### Docs live in `docs/`, with no spaces in any path · default
`Documentation/Core Docs`, `Progress Docs`, `Other Docs/Aitken Repo Fork Verification Artifacts`
and the hidden `.scratch/` tracker became `docs/spec`, `docs/verification`, `docs/tickets`, and so on
(regrouped by topic on 2026-12-30, see above)
(see `docs/README.md`). **Why:** paths with spaces break unquoted shell commands and agent
tools, and a tracker inside `.scratch/` looked disposable. **Rejected:** merging documents
together, because the verification notes are an evidence trail and work better as one note per ticket.
`Prototype/` and `Datasets/` keep their names, because renaming them would cost too much churn for
little gain.

### Kotlin folders follow package names; ids unchanged · default
Files were moved from `com/chaotic/*` to `com/aitken/*` to match their `package` lines.
`applicationId` and `namespace` stay `com.chaotic.aitken`. **Why:** Kotlin doesn't require it,
but every reader expects it. **Rejected:** renaming the packages to `com.chaotic.*`, which would edit
every file, the manifest and the tests, and contradict SPEC.md. **Never** change
`applicationId`: it installs a second app with no data and no folder grant.

### `Prototype/workbench.html` stays one hand-edited file · default
No `atlas-src/` or build script exists (searched the whole home folder). **Why:** it runs from any
static server with nothing installed. **Rejected for now:** splitting it into sources with a
bundler, which is worth revisiting only if the file keeps growing. Navigation comes from
`docs/workbench/README.md` and the existing section banners.

### CARTO key is user-supplied, kept in localStorage · default
**Why:** CARTO has refused keyless raster tiles since Sep 2026, so simply deleting the key would
have killed the dark basemap. A browser tile key is visible in every request anyway, so the
problem was having it in a public repo, not that the key is secret. **Rejected:** dropping CARTO
(it would lose a feature the owner set up), and storing the key in Atlas Prefs (it would land in
SQLite exports). Rotating the old key in the CARTO dashboard is optional and only protects quota.

### CI covers what is live · default
New `prototype-ci.yml` runs the Datasets tests and all Atlas/Review browser suites. Android CI
runs only on Android/Gradle changes, on pushes to `main` and on PRs. **Why:** the tool that
review actually runs on had no CI, while every docs edit triggered an APK build twice.
**Caveat:** path filters are safe only because no branch protection exists. If a check becomes
required, drop its filters.

### Workbench v2 archived · confirmed
The owner said "Yes, remove from main" on 2026-12-30. The code is kept in the annotated tag
`workbench-v2-final` (commit `79b850b`; `795c9d0` before the history purge). `docs/plans/WORKBENCH_PLAN.md` and
`docs/tickets/workbench-v2/` stayed as a design record until the pruning above deleted them. The real-ride fixture moved to `fixtures/`
first, because the Atlas suites and the replay depend on it. **Why:** the single-file Prototype
overtook the rewrite. Keeping two review tools meant keeping two detector mirrors. **Rejected:**
deleting it without a tag, which would lose a cheap restore path; keeping it on `main` as
"paused", which keeps paying for CI and confuses newcomers.
Restore with `git checkout workbench-v2-final -- workbench`.

### Targeted history purge: logcat and old CARTO key · confirmed
The owner first chose to leave history alone. They then left it to the agent's judgement, "If
you deem it necessary … remove it with that force push", because the test phone is their daily
device. Done on 2026-12-30. **Why:** the logcat held hardware identifiers for the phone and
the network it was on. Identifiers like these can be linked to a person and a place, and a
public repository keeps them permanently. **How:** `git filter-branch`
removed the logcat from every commit and replaced the old key with `REMOVED`. Nothing else
changed: commit messages, authors and dates are intact, and every tip tree is identical apart
from those two items. `main`, `genspark_ai_developer`, this branch and the archive tag were
force-pushed, and the merged `Update-android-ci.yml-to-use-'tools'-package` branch was
deleted. Hashes cited in docs were updated; commit messages still quote the old ones.
**Rejected:** squashing the history (it would destroy the TDD and verification record) and
leaving it (a public, permanent link to a home location).
**Limits:** GitHub keeps the old commits reachable through the read-only refs of PRs #1–#3 and
by direct SHA until GitHub Support purges them. The one existing fork keeps its own copy. The owner has a local
backup of the old history outside the repo (see `CLAUDE.local.md`); never push it.
Old-to-new hashes for the commits the docs cite: `795c9d0`→`79b850b`, `a25bd60`→`7a0f27b`,
`67bc71d`→`f4eb4fb`.

### Secret scanning and push protection on · default
Turned on 2026-12-30 (free for public repos), so GitHub blocks a push that contains a known key
format.

### The phone and where sessions live · confirmed
The USB phone is the owner's daily device. Recorded sessions sync automatically from the phone
to a local folder on the owner's computer through Syncthing (path in `CLAUDE.local.md`, which is
not committed). That folder is read-only input for analysis and replay: never move files
out of it, edit them, or copy them into the repo. The one exception is `Field/` (see "Field
map"): the PC writes `Field/reference_spots.csv` there.

### Agents push branches; the owner merges · default
Agents work on a branch and never push to `main`. Whether agents also open PRs is the owner's
call each time.

### Field map: MapLibre + OpenFreeMap, a separate field folder · default
Added 2026-12-31 for the reference-spot map ([verification](../application/FIELD_MAP_VERIFICATION.md)).
**Map:** MapLibre Native, OpenGL build, drawing OpenFreeMap's dark vector style, behind the
`SpotMapRenderer` seam. No key, no request limit, a disk cache for roads already seen, and a
dark style for night riding. **Rejected:** Google Maps (its SDK takes the key from the manifest
at build time, against "keys are entered at runtime"); osmdroid (archived, and raster OSM
tiles come with a strict usage policy); MapLibre's default build (it marks Vulkan 1.0 as a
required feature); drawing tiles by hand on a Canvas (gestures, caching and attribution would
all be ours to maintain).
**Network:** this adds the `INTERNET` permission. Only the map screen fetches tiles, and a tile
request tells the tile server which area is on screen; no ride, tag or photo data is sent. The
recording path and the ride warning stay offline. **Rejected:** offline-only tiles (a download
step and storage cost before the screen is useful at all). Revisit if location privacy toward
the tile server matters more than convenience.
**Folder:** the field folder is `Field/` inside the existing Syncthing share (`Shared` in
`CLAUDE.local.md`), which is already send-and-receive on both ends. The owner chose this on
2026-12-31 over a second share: one share to manage, and the backup and places files sit
beside it without clashing (`BackupAgent` writes `session_*/`, `places.csv` is read from the
root). This narrows the "Shared is read-only" rule below: the PC may write
`Field/reference_spots.csv` and nothing else; the phone writes `Field/photos/`. Each file has
one writer, so Syncthing conflicts can't arise from normal use. In the app it is still its own
SAF grant (the rider picks the `Field` subfolder), so the code would not change if it moved.
**Rejected:** a separate two-way share (another folder to set up and keep paired for no gain).

### Atlas import: preview first, edit after, faint roads for unknowns · default (owner's recommended answers pending)
Added 2027-01-01 after the owner imported the raw feasibility files and got 3,976 roads with
"0 named", all full-strength purple ([verification](../workbench/ATLAS_IMPORT_PREVIEW_VERIFICATION.md)).
**Preview:** the import dialog docks beside the map, draws the would-be roads as a draft and
counts them by how they will be drawn, with warnings, before anything is saved.
**Rejected:** a summary without the draft on the map (it would not show a flood coming).
**Editing after import:** a source's name, licence, link, data date, notes, region and colour,
and, for mapped files (GeoJSON, CSV), its column mapping, from rows kept in the database.
**Rejected:** editing single roads (a hand-typed contractor would break "blue comes only from
the data" and need a new trust level).
**Drawing:** confirmed roads stay bold blue; a real award whose stretch isn't located is dashed;
a road that names nobody is a thin, faint line underneath. A source colour paints only its
not-confirmed roads. **Rejected:** hiding baseline roads by default (the owner would not see
what was imported).
**Nested lists** (`awards`, `contracts` in the feasibility files) are found and warned about, not
read: reading them would be a second, JavaScript copy of `make_packs.py`'s rule that holds back
private individuals' names. The dialog points at the pack instead.

### Atlas database: new tables are additive, not a version bump · default
`Prototype/` is served straight from the git checkout that every thread works in, and an older
Workbench refuses a database whose `user_version` is higher than it knows. A bump would lock
the owner out of Atlas whenever a branch without it is checked out. So a table that older
builds never read (the first is `source_raw`, 2027-01-01) is created on every open and
`SCHEMA_VERSION` stays 1. Bump it only for a change older builds would misread.
**Rejected:** `SCHEMA_VERSION = 2` with a migration (the lock-out above).

### Pending owner answers
- **Licence**: the repo has none, so nobody can legally contribute yet.
