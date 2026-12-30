# Documentation map

Start with the root [`README.md`](../README.md) for what the project is. This page says which
document answers which question, and whether it is **current** (kept true) or a **record**
(true when written, kept for the reasoning, not updated).

## Read these first

| Document | Answers | Status |
|---|---|---|
| [`spec/CONTEXT.md`](spec/CONTEXT.md) | What do the project's words mean (segment, tag, M/D/V, calibration…)? Which old terms to avoid? | current |
| [`spec/SPEC.md`](spec/SPEC.md) | What is Luna supposed to do? 30 user stories, module decisions, testing philosophy | current, with known drift (see below) |
| [`../CLAUDE.md`](../CLAUDE.md) | How to work in this repo: commands, rules, pitfalls | current |
| [`DECISIONS.md`](DECISIONS.md) | What has the owner decided about repo-wide questions, and why? | current |
| [`CLEANUP_ROADMAP.md`](CLEANUP_ROADMAP.md) | What is left of the cleanup, in what order? | current |

## Design records

| Document | What |
|---|---|
| [`spec/map.md`](spec/map.md) | The Luna wayfinder map: destination, resolved fog, what was deliberately not specified |
| [`spec/decisions/T1`…`T7`](spec/decisions/) | The seven planning decisions behind SPEC.md: stack (T1), **architecture invariants (T2)**, map rendering (T3), background location (T4), pipeline modules (T5), Workbench modules (T6), app frontend (T7) |
| [`notes/ROUGH_PATCH_NOTES.md`](notes/ROUGH_PATCH_NOTES.md) | How distance-based rough patches behave, known gaps, parked ideas |
| [`analysis/ride-data-analysis.md`](analysis/ride-data-analysis.md) | Forensic replay of the first two real rides (Sep 2026) |

## Tickets

[`tickets/README.md`](tickets/README.md) lists open and future work only (26: the M/D/V data
model; 09 and 13: auto-tagging), says where the project stands, and how to get back to the
current detector (`detector-v2-final` tag). Finished tickets were deleted on 2026-12-30; their
verification notes below are the record, and the files themselves are in that tag.

## Verification notes

[`verification/`](verification/) holds one note per finished ticket: what was built, how it
was checked, and what was found on the way. They are the evidence trail that the commit
history and SPEC.md point at. Naming: `TICKET_NN_VERIFICATION.md` for the Android app,
`PROTOTYPE_…` for the single-file Prototype,
`CLEANUP_Sn.md` for the cleanup slices ([`CLEANUP_S1.md`](verification/CLEANUP_S1.md): the three
detector copies and the golden file that proves they agree; [`CLEANUP_PRUNE.md`](verification/CLEANUP_PRUNE.md):
what was deleted for the new detector, and why).

## Elsewhere in the repo

| Path | What |
|---|---|
| [`../Prototype/README.md`](../Prototype/README.md) | The single-file Workbench: section map and pitfalls |
| [`../Prototype/atlas-tests/README.md`](../Prototype/atlas-tests/README.md) | Its browser test suites |
| [`../Datasets/README.md`](../Datasets/README.md) | Contractor and road data for Atlas, and the rules for what may be committed |
| [`../fixtures/`](../fixtures/README.md) | The trimmed real ride the test suites share |
| [`../tools/replay/`](../tools/replay/) | Independent Python re-implementation of the detector, for forensic replay of real rides; `test_parity.py` checks it against the Kotlin golden file |

## Known drift between SPEC.md and the code

- The Workbench described in SPEC.md (Luna tickets 14–18) was built as the single-file
  Prototype instead, and goes further than the spec in places.
- `SPEC.md` predates tickets 20–29; the verification notes for those tickets describe what
  changed (notably the gravity-deviation fix and the motion-gated calibration).
