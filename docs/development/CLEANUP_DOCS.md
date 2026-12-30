# Cleanup step D — one docs tree, by topic

Date 2026-12-30 · base `3cfedd0` (main after PR #6) · branch `claude/project-thread-k8j9m0`
· scope: roadmap step D (`CLEANUP_ROADMAP.md`)

## What was done

- Every document moved under `docs/`, one folder per topic: `project/`, `detector/` (`v1/`,
  `v2/`), `application/`, `workbench/`, `data/`, `development/`. That includes the READMEs that
  sat next to the code (`Prototype/`, `Prototype/atlas-tests/`, `Datasets/`, `fixtures/`) and the
  Datasets source register and ledger.
- The moves are one commit of pure renames (36 files, every one a 100 % rename in git); the
  link fixes, new READMEs and pointer READMEs are a second commit.
- New: a README per topic folder, `docs/detector/README.md` as the single place for the current
  detector, its three copies, the parity check, how a new detector plugs in and the way back.
  The tickets README now links there instead of repeating it.
- Code folders keep a short README that points to their docs folder. `CLAUDE.md` says where a
  verification note goes.

## How it was checked

- A script resolved every relative Markdown link in every `.md` file: 0 broken.
- `git grep` for the old paths (`docs/spec`, `docs/verification`, `docs/notes`, `docs/analysis`,
  `docs/tickets`, `Datasets/docs`) finds them only in records that describe the past
  (`DECISIONS.md` history, two Prototype notes, the S1 and pruning notes), which stay as written.
- Code comments that name a doc (`RoughPatchTracker`, `VerticalizerTest`, `DetectorParityTest`,
  `test_parity.py`, suite 12, `make_packs.py`, `overpass_pune.py`) point at the new paths.
  `make_packs.py` writes the ledger path into each pack's notes; suite 08 only matches
  `DATA_LEDGER`, so it still passes.
- Datasets tests, replay tests, Atlas suites 08 and 12, and the Android unit tests pass.

## What was found

- `docs/README.md` already pointed out of `docs/` for four topics, so a reader had two trees to
  search. Now there is one.
- The Datasets README was the only Datasets doc not under a `docs` folder, while the ledger was
  in `Datasets/docs/`. All three now sit together in `docs/data/`; the rewrite of
  `datasets.md` itself is slice S5.
