# Cleanup slice S6 — docs tell the truth

Date 2026-12-30 · base `e0c4c4c` (S5) · branch `claude/project-thread-k8j9m0`
· scope: roadmap slice S6 (`docs/project/SPEC.md`, the root README, every verification note's header)

## What was done

- **`SPEC.md` marked, not rewritten.** A note at the top says the spec predates tickets 20–29
  and that the code wins. Each section that the build changed carries a short **Changed** note
  saying what is true now and where to read it: the Solution (no auto-tagging, no Colab, the
  Workbench is the Prototype), `SegmentDetector` (amplitude trigger, rough patches),
  `SessionRecorder` (`patches.csv`, `config.json`), `ClassifierRunner` (not built),
  `ClassifierConfigLoader` (loaded, not read), the Workbench modules, the front-end, testing,
  and the verification harness. Ten notes in all.
- **The root README described the v1 detector as current**: two rolling-std windows, a
  30-second long window, and a code sample that no longer exists. "How a ride becomes a
  segment" and "Why the detector has no fixed event length" now describe v2 (calibration, the
  amplitude trigger, rough patches) and say a new detector is coming. "What gets recorded"
  listed five files and missed `patches.csv`. The four-stage diagram and Status say Luna's
  detector is being replaced, not tuned. The "In this repo" tree was already trimmed in the
  docs-tree step.
- **One header for every verification note**: date, base commit (or the commit that added it,
  for the eleven notes older than the habit, whose base was never recorded), scope, and for the
  older ones a reminder that they are records. The convention is in `docs/README.md`.

## How it was checked

- Each **Changed** note and each README claim was checked against the code, not other docs:
  `endQuietMs = 500`, `gravityBaselineMs2 = 9.81f` and the open/extend/close logic in
  `SegmentDetector.kt`; `patches.csv`'s columns in `SessionRecorder.kt`; the 2.5 m
  `roughPatchDistanceM` default in `Tunables.kt`; `ClassifierConfigLoader.checkForUpdate()` as
  the only caller in `AitkenRecordingService.kt`.
- The "added in" commits come from `git log --follow --diff-filter=A`, so they survive the
  moves of the docs-tree step.
- A link check over every Markdown file in the repo: no broken relative links. No tracked path
  contains a space; no key-shaped strings are tracked.

## What was found

- The README's detector section was the most visible stale text in the repo: anyone reading the
  project page saw a detector that hasn't run since October.
- Ticket notes from August name no base commit, and the history purge of 2026-12-30 rewrote
  their SHAs, so "added in" is the closest honest anchor.
