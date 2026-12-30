# Cleanup · pruning for a new detector

Date 2026-12-30 · base `03d95c0` (main after PR #5) · branch `claude/project-thread-k8j9m0`
· scope: the owner's request to clear out what is outdated or not immediately useful, so the
project is clean for a new detector.

## The owner's direction

The owner is designing a new road-surface detector to replace today's v2. Their asks: discard what isn't
immediately useful to the working project or is outdated; keep broad future scopes; drop tickets
off the natural path that the Crater and Artemis brainstorms describe; keep a way back to the
current detector; hold the two S1 questions (V1.x simulation, a synthetic fixture). Luna is still
the phase. Crater needs a solid detector and data model first, and Artemis is further off still.

## What was done

| Change | Why |
|---|---|
| Annotated tag `detector-v2-final` on `03d95c0`, pushed | The way back: main with all three detector copies proven equal (S1) |
| Deleted Workbench v2 plan, tickets 01–18 and verification notes 01–03 | Code archived in `workbench-v2-final`; nothing live uses them |
| Deleted `docs/archive/tickets-21-22-23-24-12.diff` | A patch that was applied long ago |
| Deleted Luna tickets 01–08, 10–12, 14–19 and field-feedback 21–24 | Finished or superseded; their verification notes stay as the record |
| Deleted tickets 25 (tag-match overlay) and 27 (MDV meter prototype) | Both existed to tune the current detector, which is due to be replaced |
| Kept 26 in `docs/tickets/`, with one tracker README | 26 is the M/D/V data model any detector needs |
| Deleted 09 (`ClassifierRunner`) and 13 (auto-tagging integration) after the owner's answer | Auto-tagging is still the next natural step, but only after a satisfying detector and not in the shape those tickets describe; the tracker keeps it as a future scope |
| Removed Workbench v2 vocabulary from `CONTEXT.md`, kept *Clean Bundle* and *Simulation* | Only the live Prototype uses those two |
| Removed three stale `TODO [build]` notes and the commented-out `confidenceLabel` | They asked for things already done, or kept dead UI for a ticket that will add its own |
| Rescoped the roadmap: S2 skips `segment/`; S6 marks SPEC.md sections instead of rewriting them | Polishing the detector that is about to be replaced is wasted work |
| Fixed `map.md`'s links to T1–T7 | They pointed at an `issues/` folder that hasn't existed since the docs move |

Kept on purpose: the current detector, its three copies and the parity harness (the app must
keep working, and a new detector plugs into the same harness); `SPEC.md`, `map.md`, T1–T7, the ride
analysis and `ROUGH_PATCH_NOTES.md` (they explain why the live code is the way it is);
`classifier/` (an architecture-invariant seam that future auto-tagging will read); `Datasets/` (contractor
data, which Crater's road profiles will need); Atlas's V1.0 peak rescaling (old sessions still
load through it).

## How it was checked

- `git grep` finds no link to a deleted path.
- Android: 130 JVM tests pass and the debug APK builds; the app change is comments only.
- Atlas: all 12 suites pass locally (11 skips itself without `ATLAS_DB`). Datasets and the
  replay parity check pass. CI runs the same suites on the PR.

## What was found

- `map.md` had six dead links since the docs move (T1–T7 sat under `issues/` in the old layout).
- Ticket 26's description of `SegmentDetector` (std trigger, 30 s window) predates tickets
  28–29. It was kept unedited, with a note in the tracker, because its open questions are the
  ones the new detector has to answer.
- The roadmap still listed PR #3 and the phone details as waiting on the owner; both were
  settled earlier the same day.
