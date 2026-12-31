# Aitken

A phone on a scooter's handlebars records what the road does to it. Luna (the Android app,
`app/`) detects disturbances, called **segments**, in the vertical acceleration and lets the
rider tag them late, after a bump, once both hands are free again. The Prototype Workbench
(`Prototype/workbench.html`) is for reviewing rides afterwards and putting many rides and road
datasets on one map ("Atlas"). Later phases (Aitken classification, Crater community map, Artemis
reporting to authorities) are design-only; don't build toward them unasked.

**Where things stand (2026-12-30):** still the Luna phase. The owner is designing a new
road-surface detector to replace the current one (v2). Until it lands, the current detector
stays on `main` and works; the `detector-v2-final` tag is the way back to it. Open work is in
`docs/development/tickets/README.md`.

The project has one maintainer. The docs call the owner "Vision". The repo is **public**.

## Repo map: what is live

| Path | What | Status |
|---|---|---|
| `app/` | Kotlin + Jetpack Compose recording app, package `com.aitken.*` | live, see `app/CLAUDE.md` |
| `Prototype/workbench.html` | Single-file Review + Atlas tool (6,500 lines, hand-edited) | **the** review tool, see `Prototype/CLAUDE.md` |
| `Prototype/atlas-tests/` | Real-Chrome test suites for the above | live |
| `Datasets/` | Python tools that turn contractor and road data into Atlas packs | live, see `Datasets/CLAUDE.md` |
| `tools/replay/` | Independent Python re-implementation of the detector, for forensic replay | live |
| `tools/places/` | Builds the owner's private `places.csv` that names session folders | live |
| `fixtures/` | The one trimmed real ride that the test suites share | live, see `docs/data/fixtures.md` |
| `docs/` | All documentation, one folder per topic: project, detector, application, workbench, data, development | start at `docs/README.md` |

## Commands

```bash
# Android: needs JDK 17+ to launch Gradle (it provisions JDK 25 for its daemon) and
# ANDROID_HOME (or local.properties). Machine-specific paths: CLAUDE.local.md.
./gradlew testDebugUnitTest            # ~130 JVM tests, no device
./gradlew :app:assembleDebug

# Prototype browser suites (01–10, 12, 13, plus opt-in 11 with ATLAS_DB=…): ~6 min, needs Chrome + python3
cd Prototype/atlas-tests && npm ci && npm test        # or: npm test -- 02 05

# Datasets
cd Datasets && python3 -m unittest discover -s tests

# Python detector replay vs the Kotlin golden file (from the repo root)
python3 -m unittest discover -s tools/replay
# places.csv builder (session folder names)
python3 -m unittest discover -s tools/places
```

CI (`.github/workflows/`) runs the same suites on PRs, for the paths they cover.

## Rules

- **Test first.** Write a failing test, then the code (`docs/project/map.md` makes this a standing
  rule). Tests check external behaviour with small hand-traced inputs; fake only the two Android
  seams (`GpsProvider`, `SafStorageAdapter`). Synthetic tests can't catch real-waveform bugs: the
  two worst bugs so far were found by riding the app and then replaying real data.
- **Finish every ticket or slice with a verification note** in the `docs/` topic folder of what
  it verifies (detector notes under the detector's version folder, cleanup slices in
  `docs/development/`): what you built, how you checked it, and what you found. Add it to that
  folder's README. Record repo-wide choices in `docs/development/DECISIONS.md` (with what was
  rejected and why). The cleanup plan is `docs/development/CLEANUP_ROADMAP.md`. Docs live only
  under `docs/`; code folders keep a short pointer README.
- **Use the project's words**, from `docs/project/CONTEXT.md`. Write "architecture invariant" in
  full, because a bare "invariant" means something else in the DSP code.
- **Architecture invariants** (`docs/project/decisions/T2-…`): only map rendering, location and
  classifier-config loading sit behind interfaces; every session file has its own
  `schema_version`; the recording path never needs the network; session writes are incremental
  and crash-safe; no data leaves the device except to a backup folder the owner picks, or by an
  explicit user action.
- **Git:** work on a branch, never push to `main`, and don't rewrite history or force-push
  without the owner's yes. Keep a move and an edit in separate commits. Don't mass-reformat.
- **Never commit ride data or generated packs.** Sessions are exact GPS traces, and packs name
  individuals. `.gitignore` covers them, so never `git add -f` past it. The only real ride in the
  repo is the trimmed 90 s fixture in `fixtures/`. The same goes for `places.csv` (it can name
  the owner's home) and for session names with a place suffix: in anything committed, refer to
  a session by its timestamp only.
- **No keys or tokens in source.** Keys belong to the user and are entered at runtime.

## Comment standard

Explain **why**: the reason, the units (m/s², ns, metres), the edge case, the real ride that
caused it. Don't narrate *what* the code does. Every public Kotlin type gets KDoc; every block
in `workbench.html` keeps its `/* ===` banner. Link the ticket or verification note when the
reasoning lives there. Quality is judged by reading samples, not by counting comment lines.

## Pitfalls

- **The detector exists in three copies:** Kotlin (`app/…/segment`, `…/dsp`, the reference),
  `DSP MIRROR` in `workbench.html`, and `tools/replay/detector_v2_replay.py`. Three parity checks
  hold them together through one golden file, `fixtures/session_trimmed_90s/expected/detector.json`:
  `DetectorParityTest` (JVM), `tools/replay/test_parity.py` and Atlas suite 12. Changing detection
  on purpose: regenerate the file with
  `./gradlew testDebugUnitTest -PupdateDetectorGolden=true --tests '*DetectorParityTest*'`, then make
  the other two copies pass again. Rough patches are checked in Kotlin and Python only (Review
  doesn't simulate them). See `docs/detector/README.md`.
  A fourth, stale TypeScript copy is archived in the `workbench-v2-final` tag; don't revive it.
- **Severity is measured as deviation from gravity**, `abs(vertical − 9.81)`, not as raw
  `abs(vertical)`. Recorder V1.0 used the raw value, so Atlas rescales V1.0 peaks.
- **Don't settle `peak_m` vs `rms_m`, or the M/D/V model, during cleanup.** Those are open
  research questions (ticket 26) and need a decision from the owner.
- **The phone is the owner's daily device.** Recorded sessions sync from it to a local folder via
  Syncthing (path in `CLAUDE.local.md`). Treat that folder as read-only, except `Field/reference_spots.csv`, which the PC writes for the
  field map (`docs/development/DECISIONS.md`, "Field map"). Never uninstall the app, clear its data or change `applicationId`
  (`com.chaotic.aitken`): any of these loses the sessions and the SAF folder grant. A debug
  keystore from a different machine makes the install fail, and the obvious fix is an uninstall,
  so stop and ask instead. Pull a backup with `adb` before any install.
- **Ticket status lives in `docs/development/tickets/README.md`**, which lists open and future
  work only. Finished tickets were deleted on 2026-12-30 (they are in the `detector-v2-final`
  tag); their verification notes, in the topic folders under `docs/`, are the record.
- **Path filters in CI** are only safe because no branch protection exists. If a check becomes
  required, remove its filters, or a skipped check will block merging.

## Working with the owner

Lead with high-level context, then the detail. For each choice, say which alternatives you
rejected and why, and call out pitfalls. Put questions at the end. Ask before anything you
can't undo: history rewrites, force pushes, anything on the phone, anything published.
