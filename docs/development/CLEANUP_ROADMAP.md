# Cleanup roadmap

**Goal (the owner's words, 2026-12-29):** the project should be understandable at a glance, and
any developer scanning it should find accessible, commented code written in one consistent style.

This file is the plan that survives between sessions. Tick items here as they land, and record
any choice that a later session would otherwise have to re-ask in `DECISIONS.md`.

## How the work is cut

The work is cut into **vertical slices**. Each slice takes one area end to end: tests, code
comments, the docs for that area, CI, and a short verification note. Doing it layer by layer
(all docs, then all code) is how the drift happened in the first place, because each layer gets
finished against assumptions that the next layer breaks. Only the mechanical sweeps (moves,
hygiene) are horizontal, because doing them slice by slice would multiply merge conflicts.

Each slice gets its own branch, its own commits (a move and an edit never share a commit),
every test suite green (Android, Atlas, Datasets, replay), and a note in `docs/development/CLEANUP_Sn.md`.

## Done: foundation (2026-12-30, branch `claude/project-thread-tvxj71`)

- [x] Gate 0 baselines: Android 111 unit tests and APK, Workbench v2 53, Datasets 22, Atlas 10 of 10 suites
- [x] Untracked `.idea/` and the logcat; added `.gitattributes`; removed template tests
- [x] Moved every Android dependency into the version catalog (resolved classpath is identical)
- [x] Moved Kotlin folders to match packages
- [x] Moved docs into `docs/` (no spaces in paths); fixed references; wrote the docs map
- [x] Took the CARTO key out of source (user-supplied, tested)
- [x] CI now covers the Prototype and Datasets, with duplicate runs removed
- [x] `CLAUDE.md` (root plus per-area), `DECISIONS.md`, this roadmap
- [x] Workbench v2 archived (owner confirmed): tag `workbench-v2-final`, real-ride fixture moved
  to `fixtures/`, `workbench/` and its CI removed; plan and tickets kept as a design record

## Waiting on the owner

- [ ] **Licence**, then a short "Contributing" section in the README.
- [x] **Phone details**: the daily device; sessions sync to a local folder (`DECISIONS.md`).
- [x] PR #3 (an Atlas A–Z scroll fix): merged.

## Slices

### S1 · One detector, proven equal everywhere (done 2026-12-30, branch `claude/project-thread-k8j9m0`)
The detector math exists in three places: Kotlin (`app/…/segment`, `…/dsp`), the Prototype's
`DSP MIRROR`, and `tools/replay/detector_v2_replay.py`. Note: [`CLEANUP_S1.md`](CLEANUP_S1.md).
- [x] A JVM test runs the real Kotlin pipeline on `fixtures/session_trimmed_90s` and writes a golden
  `expected/detector.json` (calibration, segments, rough patches). Kotlin is the reference.
- [x] The Prototype (Atlas suite 12) and the Python replay are each compared with that file. The
  Prototype's simulation turned out to be the pre-ticket-28 detector and was ported to v2.
- [x] Restore the four DSP unit tests (`GravityEstimator`, `Verticalizer`, `JerkFilter`,
  `RollingStats`). `TICKET_01_VERIFICATION.md` says they were ported, but they never reached the repo.
- [x] **Done when** changing one constant in Kotlin turns the parity checks red: verified with
  `NoiseFloorCalibrator.settleMs`.
- On hold (owner, 2026-12-30): a synthetic second fixture. It waits for the new detector.

### P · Pruning for a new detector (done 2026-12-30)
The owner is designing a new road-surface detector and asked for a clean project to try it in.
Note: [`CLEANUP_PRUNE.md`](CLEANUP_PRUNE.md).
- [x] Tag `detector-v2-final` as the way back to the current detector.
- [x] Delete finished, superseded and archived tickets, plans and patches; keep open and future
  work in one tracker, [`tickets/README.md`](tickets/README.md).
- [x] Drop stale build TODOs and the ticket 23 leftover (`confidenceLabel`) from the app.

### D · One docs tree by topic (2026-12-30)
The owner asked for every document in one tree, by topic, so it is obvious where to read
about anything. Recorded in `DECISIONS.md`. Note: [`CLEANUP_DOCS.md`](CLEANUP_DOCS.md).
- [x] Move every document under `docs/{project,detector,application,workbench,data,development}`,
  with the detector's notes in one folder per version (`v1/`, `v2/`).
- [x] One README per folder; code folders keep a short pointer README; every link fixed.

**What the new direction changes below:** work that only polishes the current detector is
dropped, because that detector is due to be replaced. Work on code every detector shares
stays.

### S2 · Shared detection plumbing readable (`dsp/`, `tagging/`) (done 2026-12-30)
KDoc on every public type, written to the comment standard in `CLAUDE.md` (why, units, edge
cases), in the vocabulary of `CONTEXT.md`. `segment/` is left as it is: the new detector will
replace most of it, and it gets its KDoc when it lands. Note: [`CLEANUP_S2.md`](CLEANUP_S2.md).
- [x] KDoc for `GravityEstimator`, `Verticalizer`, `JerkFilter`, `RollingStats`, `TagMatcher`.
- [x] `RollingStats` read low on smooth roads (float32 cancellation); fixed test first.

### S3 · Recording path and app UI (`recording/`, `app/`, `storage/`, `sensor/`, `location/`)
`AitkenSessionScreen.kt` (700 lines) and `SettingsScreen.kt` need splitting along their natural
seams. Check on the phone, after a session backup. Note: [`CLEANUP_S3.md`](CLEANUP_S3.md).
- [x] Split both screens (a pure move), `SettingsDraft` tested, dead `RecordingScreen` removed,
  stale comments fixed.
- [x] Looked at on the phone after a session backup; fixed START SESSION's overlapping lines.
  The recording screen waits for the owner's next ride.

### S4 · Prototype Review mode (done 2026-12-30)
Comment and tidy the Review `<script>` block section by section, and keep the section map in
`docs/workbench/README.md` true. No splitting into files (see `DECISIONS.md`).
Note: [`CLEANUP_S4.md`](CLEANUP_S4.md).
- [x] Every Review banner says what its section holds; metrics moved out of `DSP MIRROR`.
- [x] The section map lists every banner; suite 13 keeps it that way.

### S5 · Atlas and Datasets (done 2026-12-30)
Do the same for the Atlas `<script>` block. Rework `docs/data/datasets.md` so it reads top-down for
someone who has never seen the feasibility project (the owner called the current state "an
abomination"), and check it against `SOURCE_REGISTER.md` and `DATA_LEDGER.md`.
Note: [`CLEANUP_S5.md`](CLEANUP_S5.md).
- [x] Every Atlas banner says what its section holds; the block's layout map is complete.
- [x] `datasets.md` rewritten top-down; every pack number re-run on the real data.

### S6 · Docs tell the truth (done 2026-12-30)
Mark the `SPEC.md` sections that tickets 20–29 changed instead of rewriting them (the new
detector will change them again). Trim the root README's "In this repo" tree, and give the
verification notes a consistent header (date, base commit, scope).
Note: [`CLEANUP_S6.md`](CLEANUP_S6.md).
- [x] Ten **Changed** notes in `SPEC.md`; the README's detector section describes v2.
- [x] One header on every verification note; the convention is in `docs/README.md`.

## Acceptance checks (run at the end of every slice)

1. A fresh agent session, given only `CLAUDE.md`, can say where the detector lives, how to run
   every test suite, and which data must never be committed, without searching.
2. All suites (Android, Atlas, Datasets, replay) pass from a clean clone with the commands in `CLAUDE.md`.
3. `git grep` finds no space-containing doc paths and no hardcoded keys.
4. Every public Kotlin type in the slice has a KDoc that says *why*, not only *what*.
5. The slice's docs and its code agree (spot-check three claims).
6. The README of each `docs/` folder the slice touched lists every document it added or moved.
